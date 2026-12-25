package sk.realms.elite.architect;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

/** Správy Architekta mysle. Klient posiela len želania; čo je v cudzej hlave, dostane len Architekt. */
public final class ArchitectNetwork {
    public static final Gson GSON = new Gson();
    private static final int MAX_VIEW = 1 << 16, SEEN = 64;
    public static Consumer<Fx> onFx = f -> { };
    public static Consumer<Hud> onHud = h -> { };
    public static Consumer<Signs> onSigns = s -> { };
    public static Consumer<Sight> onSight = s -> { };

    public enum Action { USE, SELECT, OPEN, CHOOSE, TUNE_UP, TUNE_DOWN, LOCK, UNLOCK, PLANT, COMMAND, DREAM, LAY, CITY, FORGET }

    /** Vstup do hlavy, príkaz, úder, uspatie, prebudenie a sen. */
    public enum Effect { ENTER, ORDER, STRIKE, SLEEP, FREE, DREAM }

    private ArchitectNetwork() {
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    /** {@code entity} 0 = kresba patrí miestu; {@code other} = odkiaľ vychádza. */
    public record Fx(int effect, int entity, int other, Vec3 at, int ticks) implements CustomPacketPayload {
        public static final Type<Fx> TYPE = new Type<>(id("architect_fx"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Fx> CODEC = StreamCodec.of((b, f) -> {
            b.writeVarInt(f.effect).writeVarInt(f.entity).writeVarInt(f.other);
            Vec3.STREAM_CODEC.encode(b, f.at);
            b.writeVarInt(f.ticks);
        }, b -> new Fx(b.readVarInt(), b.readVarInt(), b.readVarInt(), Vec3.STREAM_CODEC.decode(b), b.readVarInt()));

        static Fx on(Effect e, Entity on, Entity from, int ticks) { return new Fx(e.ordinal(), on.getId(), from.getId(), on.position(), ticks); }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Vybraná moc (−1 = hráč Architektom nie je), čakanie a trvanie v tikoch, vybraný príkaz. */
    public record Hud(int selected, List<Integer> waits, List<Integer> lasts, int command) implements CustomPacketPayload {
        public static final Type<Hud> TYPE = new Type<>(id("architect_hud"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Hud> CODEC = StreamCodec.of((b, h) -> {
            b.writeVarInt(h.selected + 1);
            b.writeCollection(h.waits, (x, w) -> x.writeVarInt(w));
            b.writeCollection(h.lasts, (x, w) -> x.writeVarInt(w));
            b.writeVarInt(h.command);
        }, b -> new Hud(b.readVarInt() - 1, b.readCollection(ArrayList::new, x -> x.readVarInt()), b.readCollection(ArrayList::new, x -> x.readVarInt()), b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Postava → čo sa deje s jej mysľou. {@link #TOUCHED} vidí len Architekt. */
    public record Signs(Map<Integer, Integer> on) implements CustomPacketPayload {
        public static final int ORDERED = 1, ASLEEP = 2, DAZED = 4, SHIELD = 8, TOUCHED = 16;
        public static final Type<Signs> TYPE = new Type<>(id("architect_signs"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Signs> CODEC = StreamCodec.of(
                (b, s) -> b.writeMap(s.on, (x, k) -> x.writeVarInt(k), (x, v) -> x.writeVarInt(v)), b -> new Signs(b.readMap(HashMap::new, x -> x.readVarInt(), x -> x.readVarInt())));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Jedna videná myseľ; {@code emotion} −1 = nič výrazné. */
    public record Seen(int entity, String name, int emotion, int level, int resistance) {
    }

    /** Mentálny zrak: na koho sa Architekt pozerá (číslo v zozname, −1 = na nikoho) a koho okolo seba vníma. */
    public record Sight(int aim, List<Seen> minds) implements CustomPacketPayload {
        public static final Type<Sight> TYPE = new Type<>(id("architect_sight"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sight> CODEC = StreamCodec.of((b, s) -> {
            b.writeVarInt(s.aim + 1);
            b.writeCollection(s.minds, (x, m) -> x.writeVarInt(m.entity).writeUtf(m.name, 256).writeVarInt(m.emotion + 1).writeVarInt(m.level).writeVarInt(m.resistance));
        }, b -> new Sight(b.readVarInt() - 1, b.readCollection(ArrayList::new, x -> new Seen(x.readVarInt(), x.readUtf(256), x.readVarInt() - 1, x.readVarInt(), x.readVarInt()))));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Snapshot(int containerId, String json) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(id("architect_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC = StreamCodec.of(
                (b, s) -> b.writeVarInt(s.containerId).writeUtf(s.json, MAX_VIEW), b -> new Snapshot(b.readVarInt(), b.readUtf(MAX_VIEW)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Želanie; {@code containerId} −1 = mimo okna. */
    public record Request(int containerId, int action, int number, String text) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(id("architect_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (b, r) -> b.writeVarInt(r.containerId + 1).writeVarInt(r.action).writeVarInt(r.number).writeUtf(r.text, 64),
                b -> new Request(b.readVarInt() - 1, b.readVarInt(), b.readVarInt(), b.readUtf(64)));

        public static Request of(Action action, int number) { return new Request(-1, action.ordinal(), number, ""); }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void send(ServerPlayer sp, CustomPacketPayload payload) {
        if (sp.connection != null && sp.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(sp, payload);
    }

    static void around(ServerLevel level, Vec3 at, CustomPacketPayload payload) {
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(at) < SEEN * SEEN) send(p, payload);
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Fx.TYPE, Fx.CODEC, (p, c) -> onFx.accept(p));
        registrar.playToClient(Hud.TYPE, Hud.CODEC, (p, c) -> onHud.accept(p));
        registrar.playToClient(Signs.TYPE, Signs.CODEC, (p, c) -> onSigns.accept(p));
        registrar.playToClient(Sight.TYPE, Sight.CODEC, (p, c) -> onSight.accept(p));
        registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC, (p, c) -> {
            if (c.player().containerMenu instanceof ArchitectMenu menu && menu.containerId == p.containerId()) menu.setView(GSON.fromJson(p.json(), ArchitectMenu.View.class));
        });
        registrar.playToServer(Request.TYPE, Request.CODEC, (p, c) -> {
            Action[] actions = Action.values();
            if (!(c.player() instanceof ServerPlayer sp) || p.action() < 0 || p.action() >= actions.length || !ArchitectService.is(sp)) return;
            Action a = actions[p.action()];
            if (p.containerId() >= 0) {
                if (sp.containerMenu instanceof ArchitectMenu menu && menu.containerId == p.containerId()) menu.handle(sp, a, p.number(), p.text());
                return;
            }
            switch (a) {
                case USE -> Psyche.use(sp, p.number() != 0);
                case SELECT -> Psyche.select(sp, p.number());
                case OPEN -> ArchitectMenu.open(sp);
                default -> { }
            }
        });
    }
}
