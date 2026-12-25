package sk.realms.elite.necro;

import com.google.gson.Gson;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import sk.realms.elite.RealmsElite;

/** Správy Nekromanta. Klient posiela len želania, o dosahu, dušiach aj strope rozhodne server. Duše vidí len Nekromant. */
public final class NecroNetwork {
    public static final Gson GSON = new Gson();
    private static final int MAX_VIEW = 1 << 14;
    /** Naplní klient; na serveri ostávajú prázdne. */
    public static Consumer<Soul> onSoul = s -> { };
    public static IntConsumer onTaken = id -> { }, onLost = id -> { };
    public static Consumer<Hud> onHud = h -> { };

    /** Kosa: klik, klik v zakrádaní, rozkaz a návrat armády. Okno: farba, privolanie Kosy, rozpustenie duše, vojaci. */
    public enum Action { CLICK, SNEAK_CLICK, COMMAND, RECALL, COLOR, SCYTHE, DISSOLVE, SEND, BACK, WAKE, OPEN }

    private NecroNetwork() {
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    /** Nová duša vo svete. {@code kind} −1 = nedá sa vzkriesiť ako vojak. */
    public record Soul(int id, double x, double y, double z, boolean rare, int kind, int ticks, int color) implements CustomPacketPayload {
        public static final Type<Soul> TYPE = new Type<>(NecroNetwork.id("soul"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Soul> CODEC = StreamCodec.of(
                (b, s) -> b.writeVarInt(s.id).writeDouble(s.x).writeDouble(s.y).writeDouble(s.z).writeBoolean(s.rare).writeVarInt(s.kind + 1).writeVarInt(s.ticks).writeVarInt(s.color),
                b -> new Soul(b.readVarInt(), b.readDouble(), b.readDouble(), b.readDouble(), b.readBoolean(), b.readVarInt() - 1, b.readVarInt(), b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Duša zmizla: Nekromant ju vzal, alebo odišla. */
    public record Gone(int id, boolean taken) implements CustomPacketPayload {
        public static final Type<Gone> TYPE = new Type<>(NecroNetwork.id("soul_gone"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Gone> CODEC = StreamCodec.of((b, g) -> b.writeVarInt(g.id).writeBoolean(g.taken), b -> new Gone(b.readVarInt(), b.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Riadok pri Kose. {@code command} −1 = hráč Nekromantom nie je. */
    public record Hud(int command, int color, int souls, int points, int limit, int cage) implements CustomPacketPayload {
        public static final Type<Hud> TYPE = new Type<>(NecroNetwork.id("necro_hud"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Hud> CODEC = StreamCodec.of(
                (b, h) -> b.writeVarInt(h.command + 1).writeVarInt(h.color).writeVarInt(h.souls).writeVarInt(h.points).writeVarInt(h.limit).writeVarInt(h.cage),
                b -> new Hud(b.readVarInt() - 1, b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Snapshot(int containerId, String json) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(NecroNetwork.id("necro_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC = StreamCodec.of(
                (b, s) -> b.writeVarInt(s.containerId).writeUtf(s.json, MAX_VIEW), b -> new Snapshot(b.readVarInt(), b.readUtf(MAX_VIEW)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Želanie z Kosy ({@code containerId} −1) alebo z okna. */
    public record Request(int containerId, int action, int number) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(NecroNetwork.id("necro_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (b, r) -> b.writeVarInt(r.containerId + 1).writeVarInt(r.action).writeVarInt(r.number), b -> new Request(b.readVarInt() - 1, b.readVarInt(), b.readVarInt()));

        public static Request of(int containerId, Action action, int number) { return new Request(containerId, action.ordinal(), number); }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void send(ServerPlayer sp, CustomPacketPayload payload) {
        if (sp.connection != null && sp.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(sp, payload);
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Soul.TYPE, Soul.CODEC, (p, c) -> onSoul.accept(p));
        registrar.playToClient(Gone.TYPE, Gone.CODEC, (p, c) -> (p.taken() ? onTaken : onLost).accept(p.id()));
        registrar.playToClient(Hud.TYPE, Hud.CODEC, (p, c) -> onHud.accept(p));
        registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC, (p, c) -> {
            if (c.player().containerMenu instanceof NecroMenu menu && menu.containerId == p.containerId()) menu.setView(GSON.fromJson(p.json(), NecroMenu.View.class));
        });
        registrar.playToServer(Request.TYPE, Request.CODEC, (p, c) -> {
            Action[] actions = Action.values();
            if (!(c.player() instanceof ServerPlayer sp) || p.action() < 0 || p.action() >= actions.length) return;
            if (p.containerId() < 0) NecroService.wield(sp, actions[p.action()], p.number());
            else if (sp.containerMenu instanceof NecroMenu menu && menu.containerId == p.containerId()) menu.handle(sp, actions[p.action()], p.number());
        });
    }
}
