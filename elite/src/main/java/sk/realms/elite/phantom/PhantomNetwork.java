package sk.realms.elite.phantom;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.UUIDUtil;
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

/** Správy Prízraka. Klient posiela len želania a dostáva len obraz; oklamaný klient sa nikdy nedozvie, že ide o klam. */
public final class PhantomNetwork {
    public static final Gson GSON = new Gson();
    private static final int MAX_VIEW = 1 << 14, SIGHT = 80;
    public static Consumer<Fx> onFx = f -> { };
    public static Consumer<Hud> onHud = h -> { };
    public static Consumer<Mask> onMask = m -> { };

    public enum Action { USE, SELECT, OPEN, CHOOSE, WEAR, CREATE, RENAME, LOOK, STAGE, GARB, BURN }

    /** Nasadenie a zloženie masky, obláčik po prelude, pramienok dymu a hmla nástupu armády. */
    public enum Effect { DON, DROP, PUFF, WISP, FOG }

    private PhantomNetwork() {
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    /** Ako má tento klient vidieť Prízraka; {@code flags} 0 = tak, ako je. */
    public record Mask(UUID who, int flags, String name, int look, int stage, String garb) implements CustomPacketPayload {
        public static final int FACE = 1, HIDDEN = 2, TRUTH = 4;
        public static final Type<Mask> TYPE = new Type<>(id("phantom_mask"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Mask> CODEC = StreamCodec.of((b, m) -> {
            UUIDUtil.STREAM_CODEC.encode(b, m.who);
            b.writeVarInt(m.flags).writeUtf(m.name, 256).writeVarInt(m.look).writeVarInt(m.stage).writeUtf(m.garb, 128);
        }, b -> new Mask(UUIDUtil.STREAM_CODEC.decode(b), b.readVarInt(), b.readUtf(256), b.readVarInt(), b.readVarInt(), b.readUtf(128)));

        public boolean face() { return (flags & FACE) != 0; }

        public boolean hidden() { return (flags & HIDDEN) != 0; }

        public boolean truth() { return (flags & TRUTH) != 0; }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** {@code entity} 0 = kresba patrí miestu. */
    public record Fx(int effect, int entity, Vec3 at, int ticks) implements CustomPacketPayload {
        public static final Type<Fx> TYPE = new Type<>(id("phantom_fx"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Fx> CODEC = StreamCodec.of((b, f) -> {
            b.writeVarInt(f.effect).writeVarInt(f.entity);
            Vec3.STREAM_CODEC.encode(b, f.at);
            b.writeVarInt(f.ticks);
        }, b -> new Fx(b.readVarInt(), b.readVarInt(), Vec3.STREAM_CODEC.decode(b), b.readVarInt()));

        static Fx at(Effect e, Vec3 at, int ticks) { return new Fx(e.ordinal(), 0, at, ticks); }

        static Fx on(Effect e, Entity on, int ticks) { return new Fx(e.ordinal(), on.getId(), on.position(), ticks); }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Vybraný klam (−1 = hráč Prízrakom nie je), čakanie (−1 = až zajtra) a trvanie v tikoch, meno nasadenej tváre. */
    public record Hud(int selected, List<Integer> waits, List<Integer> lasts, String face) implements CustomPacketPayload {
        public static final Type<Hud> TYPE = new Type<>(id("phantom_hud"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Hud> CODEC = StreamCodec.of((b, h) -> {
            b.writeVarInt(h.selected + 1);
            b.writeCollection(h.waits, (x, w) -> x.writeVarInt(w + 1));
            b.writeCollection(h.lasts, (x, w) -> x.writeVarInt(w));
            b.writeUtf(h.face, 256);
        }, b -> new Hud(b.readVarInt() - 1, b.readCollection(ArrayList::new, x -> x.readVarInt() - 1), b.readCollection(ArrayList::new, x -> x.readVarInt()), b.readUtf(256)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Snapshot(int containerId, String json) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(id("phantom_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC = StreamCodec.of(
                (b, s) -> b.writeVarInt(s.containerId).writeUtf(s.json, MAX_VIEW), b -> new Snapshot(b.readVarInt(), b.readUtf(MAX_VIEW)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Želanie; {@code containerId} −1 = mimo okna. */
    public record Request(int containerId, int action, int face, long number, String text) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(id("phantom_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (b, r) -> b.writeVarInt(r.containerId + 1).writeVarInt(r.action).writeVarInt(r.face).writeVarLong(r.number).writeUtf(r.text, 64),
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
        registrar.playToClient(Mask.TYPE, Mask.CODEC, (p, c) -> onMask.accept(p));
        registrar.playToClient(Fx.TYPE, Fx.CODEC, (p, c) -> onFx.accept(p));
        registrar.playToClient(Hud.TYPE, Hud.CODEC, (p, c) -> onHud.accept(p));
        registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC, (p, c) -> {
            if (c.player().containerMenu instanceof PhantomMenu menu && menu.containerId == p.containerId()) menu.setView(GSON.fromJson(p.json(), PhantomMenu.View.class));
        });
        registrar.playToServer(Request.TYPE, Request.CODEC, (p, c) -> {
            Action[] actions = Action.values();
            if (!(c.player() instanceof ServerPlayer sp) || p.action() < 0 || p.action() >= actions.length || !PhantomService.is(sp)) return;
            Action a = actions[p.action()];
            if (p.containerId() >= 0) {
                if (sp.containerMenu instanceof PhantomMenu menu && menu.containerId == p.containerId()) menu.handle(sp, a, p.face(), p.number(), p.text());
            } else if (a == Action.USE) Guile.use(sp, p.number() == 1);
            else if (a == Action.SELECT) Guile.select(sp, (int) p.number());
            else if (a == Action.OPEN) PhantomMenu.open(sp);
        });
    }
}
