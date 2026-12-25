package sk.realms.elite.dimen;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import sk.realms.elite.RealmsElite;

/** Správy Dimenzionistu. Klient posiela len želania; cieľ, dosah aj čakanie počíta server. */
public final class DimenNetwork {
    public static final Gson GSON = new Gson();
    private static final int MAX_VIEW = 1 << 14, SIGHT = 80;
    public static Consumer<Fx> onFx = f -> { };
    public static Consumer<Hud> onHud = h -> { };

    public enum Action { USE, SELECT, OPEN, ACCESS, TOLL, RENAME, TOGGLE, REMOVE, ASTROLABE }

    /** Čo sa má nakresliť. {@code STOP} ukončí kresby viazané na bytosť alebo miesto. */
    public enum Effect { BLINK, FIELD, CHARGE, CUT, CRUSH, BLAST, HOLD, PIN, CAGE, DEFLECT, SHUT, STOP }

    private DimenNetwork() {
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    /** {@code entity} 0 = kresba patrí miestu. {@code to} je druhý bod alebo smer. */
    public record Fx(int effect, int entity, Vec3 at, Vec3 to, int ticks) implements CustomPacketPayload {
        public static final Type<Fx> TYPE = new Type<>(id("dimen_fx"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Fx> CODEC = StreamCodec.of((b, f) -> {
            b.writeVarInt(f.effect).writeVarInt(f.entity);
            Vec3.STREAM_CODEC.encode(b, f.at);
            Vec3.STREAM_CODEC.encode(b, f.to);
            b.writeVarInt(f.ticks);
        }, b -> new Fx(b.readVarInt(), b.readVarInt(), Vec3.STREAM_CODEC.decode(b), Vec3.STREAM_CODEC.decode(b), b.readVarInt()));

        static Fx at(Effect e, Vec3 at, int ticks) { return new Fx(e.ordinal(), 0, at, Vec3.ZERO, ticks); }

        static Fx on(Effect e, Entity on, Vec3 at, int ticks) { return new Fx(e.ordinal(), on.getId(), at, Vec3.ZERO, ticks); }

        static Fx path(Effect e, Entity by, Vec3 from, Vec3 to, int ticks) { return new Fx(e.ordinal(), by.getId(), from, to, ticks); }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Vybraná moc (−1 = hráč Dimenzionistom nie je), čakanie mocí v tikoch a zaťaženie siete. */
    public record Hud(int selected, List<Integer> waits, int load) implements CustomPacketPayload {
        public static final Type<Hud> TYPE = new Type<>(id("dimen_hud"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Hud> CODEC = StreamCodec.of((b, h) -> {
            b.writeVarInt(h.selected + 1);
            b.writeCollection(h.waits, (x, w) -> x.writeVarInt(w));
            b.writeVarInt(h.load);
        }, b -> new Hud(b.readVarInt() - 1, b.readCollection(ArrayList::new, x -> x.readVarInt()), b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Snapshot(int containerId, String json) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(id("dimen_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC = StreamCodec.of(
                (b, s) -> b.writeVarInt(s.containerId).writeUtf(s.json, MAX_VIEW), b -> new Snapshot(b.readVarInt(), b.readUtf(MAX_VIEW)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Želanie; {@code containerId} −1 = mimo okna. */
    public record Request(int containerId, int action, int gate, long number, String text) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(id("dimen_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (b, r) -> b.writeVarInt(r.containerId + 1).writeVarInt(r.action).writeVarInt(r.gate).writeVarLong(r.number).writeUtf(r.text, 64),
                b -> new Request(b.readVarInt() - 1, b.readVarInt(), b.readVarInt(), b.readVarLong(), b.readUtf(64)));

        public static Request of(Action action, long number) { return new Request(-1, action.ordinal(), 0, number, ""); }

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
        registrar.playToClient(Fx.TYPE, Fx.CODEC, (p, c) -> onFx.accept(p));
        registrar.playToClient(Hud.TYPE, Hud.CODEC, (p, c) -> onHud.accept(p));
        registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC, (p, c) -> {
            if (c.player().containerMenu instanceof DimenMenu menu && menu.containerId == p.containerId()) menu.setView(GSON.fromJson(p.json(), DimenMenu.View.class));
        });
        registrar.playToServer(Request.TYPE, Request.CODEC, (p, c) -> {
            Action[] actions = Action.values();
            if (!(c.player() instanceof ServerPlayer sp) || p.action() < 0 || p.action() >= actions.length || !DimenService.is(sp)) return;
            Action a = actions[p.action()];
            if (p.containerId() >= 0) {
                if (sp.containerMenu instanceof DimenMenu menu && menu.containerId == p.containerId()) menu.handle(sp, a, p.gate(), p.number(), p.text());
            } else if (a == Action.USE) Powers.use(sp, p.number() == 1);
            else if (a == Action.SELECT) Powers.select(sp, (int) p.number());
            else if (a == Action.OPEN) DimenMenu.open(sp);
        });
    }
}
