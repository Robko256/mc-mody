package sk.realms.elite.judge;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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

/** Správy Sudcu. Klient posiela len želania; kruhy, znaky a prísahy dostáva hotové. */
public final class JudgeNetwork {
    public static final Gson GSON = new Gson();
    private static final int MAX_VIEW = 1 << 16, SIGHT = 80, SHIFT = 64;
    public static Consumer<Fx> onFx = f -> { };
    public static Consumer<Hud> onHud = h -> { };
    public static Consumer<Rings> onRings = r -> { };
    public static Consumer<Signs> onSigns = s -> { };

    /** USE a SELECT z kolesa; KIND až PROPOSE píšu novú prísahu; YES, NO, FULFIL a RELEASE smie aj obyčajný účastník. */
    public enum Action {
        USE, SELECT, OPEN, KIND, FIRST, SECOND, SWAP, DAYS, GOAL, BAIL, ITEM, PENALTY, PROPOSE, RULE, YES, NO, FULFIL, RELEASE;

        boolean anyone() { return this == OPEN || ordinal() >= YES.ordinal(); }
    }

    /** Zapečatenie (reťaz medzi stranami), porušenie, splnenie, odraz ochrany a reťaz pod nohami. */
    public enum Effect { SEAL, BREAK, KEPT, WARD, STRIKE }

    private JudgeNetwork() {
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    /** {@code other} 0 = kresba patrí jednej bytosti. */
    public record Fx(int effect, int entity, int other, Vec3 at, int ticks) implements CustomPacketPayload {
        public static final Type<Fx> TYPE = new Type<>(id("judge_fx"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Fx> CODEC = StreamCodec.of((b, f) -> {
            b.writeVarInt(f.effect).writeVarInt(f.entity).writeVarInt(f.other);
            Vec3.STREAM_CODEC.encode(b, f.at);
            b.writeVarInt(f.ticks);
        }, b -> new Fx(b.readVarInt(), b.readVarInt(), b.readVarInt(), Vec3.STREAM_CODEC.decode(b), b.readVarInt()));

        static Fx on(Effect e, Entity on, int ticks) { return new Fx(e.ordinal(), on.getId(), 0, on.position(), ticks); }

        static Fx between(Effect e, Entity a, Entity b, int ticks) { return new Fx(e.ordinal(), a.getId(), b.getId(), a.position(), ticks); }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Platný kruh: druh = moc, zvyšok v tikoch, pri tribunáli aj jeho pravidlá (bity). */
    public record Ring(int power, Vec3 at, int radius, int left, int rules) {
    }

    public record Rings(List<Ring> rings) implements CustomPacketPayload {
        public static final Type<Rings> TYPE = new Type<>(id("judge_rings"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Rings> CODEC = StreamCodec.of((b, r) -> b.writeCollection(r.rings, (x, c) -> {
            x.writeVarInt(c.power);
            Vec3.STREAM_CODEC.encode((RegistryFriendlyByteBuf) x, c.at);
            x.writeVarInt(c.radius).writeVarInt(c.left).writeVarInt(c.rules);
        }), b -> new Rings(b.readCollection(ArrayList::new, x -> new Ring(x.readVarInt(), Vec3.STREAM_CODEC.decode((RegistryFriendlyByteBuf) x), x.readVarInt(), x.readVarInt(), x.readVarInt()))));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Bytosti v okolí: bit 1 = znak porušenia, bit 2 = pod ochranou. */
    public record Signs(Map<Integer, Integer> on) implements CustomPacketPayload {
        public static final Type<Signs> TYPE = new Type<>(id("judge_signs"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Signs> CODEC = StreamCodec.of(
                (b, s) -> b.writeMap(s.on, (x, k) -> x.writeVarInt(k), (x, v) -> x.writeVarInt(v)),
                b -> new Signs(b.readMap(LinkedHashMap::new, x -> x.readVarInt(), x -> x.readVarInt())));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Vybraná moc (−1 = hráč Sudcom nie je), čakanie v tikoch (záporné = počet herných dní), trvanie a počet živých prísah. */
    public record Hud(int selected, List<Integer> waits, List<Integer> lasts, int oaths) implements CustomPacketPayload {
        public static final Type<Hud> TYPE = new Type<>(id("judge_hud"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Hud> CODEC = StreamCodec.of((b, h) -> {
            b.writeVarInt(h.selected + 1);
            b.writeCollection(h.waits, (x, w) -> x.writeVarInt(w + SHIFT));
            b.writeCollection(h.lasts, (x, w) -> x.writeVarInt(w));
            b.writeVarInt(h.oaths);
        }, b -> new Hud(b.readVarInt() - 1, b.readCollection(ArrayList::new, x -> x.readVarInt() - SHIFT), b.readCollection(ArrayList::new, x -> x.readVarInt()), b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Snapshot(int containerId, String json) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(id("judge_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC = StreamCodec.of(
                (b, s) -> b.writeVarInt(s.containerId).writeUtf(s.json, MAX_VIEW), b -> new Snapshot(b.readVarInt(), b.readUtf(MAX_VIEW)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Želanie; {@code containerId} −1 = mimo okna. */
    public record Request(int containerId, int action, long number, String text) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(id("judge_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (b, r) -> b.writeVarInt(r.containerId + 1).writeVarInt(r.action).writeVarLong(r.number).writeUtf(r.text, 64),
                b -> new Request(b.readVarInt() - 1, b.readVarInt(), b.readVarLong(), b.readUtf(64)));

        public static Request of(Action action, long number) { return new Request(-1, action.ordinal(), number, ""); }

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
        registrar.playToClient(Rings.TYPE, Rings.CODEC, (p, c) -> onRings.accept(p));
        registrar.playToClient(Signs.TYPE, Signs.CODEC, (p, c) -> onSigns.accept(p));
        registrar.playToClient(Hud.TYPE, Hud.CODEC, (p, c) -> onHud.accept(p));
        registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC, (p, c) -> {
            if (c.player().containerMenu instanceof JudgeMenu menu && menu.containerId == p.containerId()) menu.setView(GSON.fromJson(p.json(), JudgeMenu.View.class));
        });
        registrar.playToServer(Request.TYPE, Request.CODEC, (p, c) -> {
            Action[] actions = Action.values();
            if (!(c.player() instanceof ServerPlayer sp) || p.action() < 0 || p.action() >= actions.length) return;
            Action a = actions[p.action()];
            if (!a.anyone() && !JudgeService.is(sp)) return;
            if (p.containerId() >= 0) {
                if (sp.containerMenu instanceof JudgeMenu menu && menu.containerId == p.containerId()) menu.handle(sp, a, p.number(), p.text());
            } else if (a == Action.USE) Edict.use(sp, p.number() == 1);
            else if (a == Action.SELECT) Edict.select(sp, (int) p.number());
            else if (a == Action.OPEN) JudgeMenu.open(sp);
        });
    }
}
