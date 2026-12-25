package sk.realms.elite.beast;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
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

/** Správy Vládcu svorky. Klient posiela len želania; stopy a oči zvieraťa dostane len Vládca. */
public final class BeastNetwork {
    public static final Gson GSON = new Gson();
    private static final int MAX_VIEW = 1 << 16, SEEN = 64;
    public static Consumer<Fx> onFx = f -> { };
    public static Consumer<Hud> onHud = h -> { };
    public static Consumer<Sight> onSight = s -> { };
    public static Consumer<Prints> onPrints = p -> { };
    public static Consumer<Edge> onEdge = e -> { };

    public enum Action { USE, SELECT, OPEN, STEER, CHOOSE, CALL, SEND, RELEASE, COMMAND, ASPECT }

    public enum Effect { ROAR, GATE }

    private BeastNetwork() {
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    /** {@code entity} 0 = kresba patrí miestu. */
    public record Fx(int effect, int entity, Vec3 at, int ticks, float yaw) implements CustomPacketPayload {
        public static final Type<Fx> TYPE = new Type<>(id("beast_fx"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Fx> CODEC = StreamCodec.of((b, f) -> {
            b.writeVarInt(f.effect).writeVarInt(f.entity);
            Vec3.STREAM_CODEC.encode(b, f.at);
            b.writeVarInt(f.ticks).writeFloat(f.yaw);
        }, b -> new Fx(b.readVarInt(), b.readVarInt(), Vec3.STREAM_CODEC.decode(b), b.readVarInt(), b.readFloat()));

        static Fx at(Effect e, Entity on, int ticks) { return new Fx(e.ordinal(), on.getId(), on.position(), ticks, on.getYRot()); }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Vybraná moc (−1 = hráč Vládcom nie je), čakanie a trvanie v tikoch, rozkaz, aspekt, body a počet vo svete. */
    public record Hud(int selected, List<Integer> waits, List<Integer> lasts, int command, int aspect, int points, int count) implements CustomPacketPayload {
        public static final Type<Hud> TYPE = new Type<>(id("beast_hud"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Hud> CODEC = StreamCodec.of((b, h) -> {
            b.writeVarInt(h.selected + 1);
            b.writeCollection(h.waits, (x, w) -> x.writeVarInt(w));
            b.writeCollection(h.lasts, (x, w) -> x.writeVarInt(w));
            b.writeVarInt(h.command).writeVarInt(h.aspect).writeVarInt(h.points).writeVarInt(h.count);
        }, b -> new Hud(b.readVarInt() - 1, b.readCollection(ArrayList::new, x -> x.readVarInt()), b.readCollection(ArrayList::new, x -> x.readVarInt()), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Čími očami sa Vládca pozerá; 0 = vlastnými. */
    public record Sight(int entity) implements CustomPacketPayload {
        public static final Type<Sight> TYPE = new Type<>(id("beast_sight"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sight> CODEC = StreamCodec.of((b, s) -> b.writeVarInt(s.entity), b -> new Sight(b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Jedna stopa; {@code age} v % herného dňa. */
    public record Print(float x, float y, float z, float yaw, int age) {
    }

    public record Prints(List<Print> all) implements CustomPacketPayload {
        public static final Type<Prints> TYPE = new Type<>(id("beast_prints"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Prints> CODEC = StreamCodec.of(
                (b, p) -> b.writeCollection(p.all, (x, t) -> x.writeFloat(t.x).writeFloat(t.y).writeFloat(t.z).writeFloat(t.yaw).writeByte(t.age)),
                b -> new Prints(b.readCollection(ArrayList::new, x -> new Print(x.readFloat(), x.readFloat(), x.readFloat(), x.readFloat(), x.readByte()))));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Územie divočiny; prázdny svet = žiadne nie je. Vidí ho každý. */
    public record Edge(String world, BlockPos at) implements CustomPacketPayload {
        public static final Type<Edge> TYPE = new Type<>(id("beast_edge"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Edge> CODEC = StreamCodec.of((b, e) -> b.writeUtf(e.world).writeBlockPos(e.at), b -> new Edge(b.readUtf(), b.readBlockPos()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Snapshot(int containerId, String json) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(id("beast_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC = StreamCodec.of(
                (b, s) -> b.writeVarInt(s.containerId).writeUtf(s.json, MAX_VIEW), b -> new Snapshot(b.readVarInt(), b.readUtf(MAX_VIEW)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Želanie; {@code containerId} −1 = mimo okna. */
    public record Request(int containerId, int action, int number) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(id("beast_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (b, r) -> b.writeVarInt(r.containerId + 1).writeVarInt(r.action).writeVarInt(r.number), b -> new Request(b.readVarInt() - 1, b.readVarInt(), b.readVarInt()));

        public static Request of(Action action, int number) { return new Request(-1, action.ordinal(), number); }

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
        registrar.playToClient(Sight.TYPE, Sight.CODEC, (p, c) -> onSight.accept(p));
        registrar.playToClient(Prints.TYPE, Prints.CODEC, (p, c) -> onPrints.accept(p));
        registrar.playToClient(Edge.TYPE, Edge.CODEC, (p, c) -> onEdge.accept(p));
        registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC, (p, c) -> {
            if (c.player().containerMenu instanceof BeastMenu menu && menu.containerId == p.containerId()) menu.setView(GSON.fromJson(p.json(), BeastMenu.View.class));
        });
        registrar.playToServer(Request.TYPE, Request.CODEC, (p, c) -> {
            Action[] actions = Action.values();
            if (!(c.player() instanceof ServerPlayer sp) || p.action() < 0 || p.action() >= actions.length || !BeastService.is(sp)) return;
            Action a = actions[p.action()];
            if (p.containerId() >= 0) {
                if (sp.containerMenu instanceof BeastMenu menu && menu.containerId == p.containerId()) menu.handle(sp, a, p.number());
                return;
            }
            switch (a) {
                case USE -> Wild.use(sp, p.number() != 0);
                case SELECT -> Wild.select(sp, p.number());
                case STEER -> Wild.steer(sp, p.number());
                case OPEN -> BeastMenu.open(sp);
                default -> { }
            }
        });
    }
}
