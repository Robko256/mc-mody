package sk.realms.elite.arts;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import sk.realms.elite.RealmsElite;

/** Správy spoločných činov: klient pošle len to, čo stlačil, a dostane obraz, ktorý má nakresliť. O cieľoch a ranách rozhoduje server. */
public final class ArtsNetwork {
    private static final int SIGHT = 80;
    /** Naplní klient; na serveri ostávajú prázdne. */
    public static Consumer<Hud> onHud = h -> { };
    public static Consumer<Fx> onFx = f -> { };

    /** Obrazy. {@code from} je väčšinou člen, {@code on} ten, koho sa to týka. */
    /** Znaky, ktoré členovia nechávajú nad tvormi namiesto prachu. */
    public enum Emblem { SKULL, SEAL, MASK, PAW, CLAW, FLAME, EYE }

    public enum Show {
        /** Architekt: myšlienka drží moba, hlava sa otvorí na kocky, bábka na vláknach, schody pod nohami. */
        LIFT, MIND, THREADS, STEPS,
        /** Sudca: reťaz, spútaný na kolenách, kladivo z neba. */
        CHAIN, KNEEL, HAMMER,
        /** Prízrak: maska na tvári, zrkadlo s dvojníkom. */
        MASKED, MIRROR,
        /** Nekromant: oblúk Kosy, ruky z hrobu, Kolos z vojakov, prepadnutie do zeme. */
        SWEEP, HANDS, COLOSSUS, SINK,
        /** Vládca svorky: pazúry, rev, beh po štyroch. */
        CLAWS, ROAR, RUN,
        /** Dimenzionista: rozrezané telo, obrátený priestor okolo neho, okno pred útočníkom, zloženie do kocky a späť, stopa skoku. */
        SLASH, WARD, WINDOW, FOLD, UNFOLD, TRAIL,
        /** Smrť pod rukou člena: telo zanikne jeho spôsobom ({@code arg} = pozícia). */
        DIE,
        /** Znak z kociek nad miestom alebo tvorom: {@code arg} = {@link Emblem} v poradí, +100 = na konci sa rozlomí. */
        EMBLEM,
        /** Vlna v zemi: bloky nadskočia od stredu do {@code arg} blokov, {@code more} = farba hrebeňa. */
        WAVE    }

    private ArtsNetwork() {
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    /** Pozícia člena (−1 = nie je ním) a čakanie štyroch činov v tikoch. */
    public record Hud(int seat, List<Integer> waits) implements CustomPacketPayload {
        public static final Type<Hud> TYPE = new Type<>(id("arts_hud"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Hud> CODEC = StreamCodec.of((b, h) -> {
            b.writeVarInt(h.seat + 1);
            b.writeCollection(h.waits, (x, w) -> x.writeVarInt(w));
        }, b -> new Hud(b.readVarInt() - 1, b.readCollection(ArrayList::new, x -> x.readVarInt())));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Fx(int show, int from, int on, Vec3 at, Vec3 to, int ticks, int arg, List<Integer> more) implements CustomPacketPayload {
        public static final Type<Fx> TYPE = new Type<>(id("arts_fx"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Fx> CODEC = StreamCodec.of((b, f) -> {
            b.writeVarInt(f.show).writeVarInt(f.from).writeVarInt(f.on);
            Vec3.STREAM_CODEC.encode(b, f.at);
            Vec3.STREAM_CODEC.encode(b, f.to);
            b.writeVarInt(f.ticks).writeVarInt(f.arg);
            b.writeCollection(f.more, (x, w) -> x.writeVarInt(w));
        }, b -> new Fx(b.readVarInt(), b.readVarInt(), b.readVarInt(), Vec3.STREAM_CODEC.decode(b), Vec3.STREAM_CODEC.decode(b), b.readVarInt(), b.readVarInt(), b.readCollection(ArrayList::new, x -> x.readVarInt())));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Stlačený kláves: číslo činu ({@link Act}). */
    public record Request(int act) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(id("arts_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of((b, r) -> b.writeVarInt(r.act), b -> new Request(b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void send(ServerPlayer sp, CustomPacketPayload payload) {
        if (sp.connection != null && sp.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(sp, payload);
    }

    static void around(ServerLevel level, Vec3 at, Fx fx) {
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(at) < SIGHT * SIGHT) send(p, fx);
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Hud.TYPE, Hud.CODEC, (p, c) -> onHud.accept(p));
        registrar.playToClient(Fx.TYPE, Fx.CODEC, (p, c) -> onFx.accept(p));
        registrar.playToServer(Request.TYPE, Request.CODEC, (p, c) -> {
            Act[] acts = Act.values();
            if (c.player() instanceof ServerPlayer sp && p.act() >= 0 && p.act() < acts.length) Arts.use(sp, acts[p.act()]);
        });
    }
}
