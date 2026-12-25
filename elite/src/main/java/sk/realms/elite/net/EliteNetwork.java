package sk.realms.elite.net;

import com.google.gson.Gson;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.menu.EliteMenu;
import sk.realms.elite.world.EliteService;

/** Správy medzi klientom a serverom. Klient posiela len želania; o všetkom rozhodne server. */
public final class EliteNetwork {
    public static final Gson GSON = new Gson();
    private static final int MAX_VIEW = 1 << 14;
    /** Naplní klient (client/EliteClient); na serveri ostávajú prázdne. */
    public static IntConsumer onSwarm = id -> { };
    public static BiConsumer<UUID, Integer> onLook = (who, look) -> { };

    public enum Action { CHANGE, LOOK, CANE, RELEASE, CALM, FEAR, VOTE_YES, VOTE_NO, ASTRAL, MANOR }

    private EliteNetwork() {
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    /** Kŕdeľ okolo hráča: klient prehrá premenu. */
    public record Swarm(int entity) implements CustomPacketPayload {
        public static final Type<Swarm> TYPE = new Type<>(id("swarm"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Swarm> CODEC = StreamCodec.of((b, s) -> b.writeVarInt(s.entity), b -> new Swarm(b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Podoba hráča: číslo magickej podoby alebo −1 pre civil. */
    public record Look(UUID who, int look) implements CustomPacketPayload {
        public static final Type<Look> TYPE = new Type<>(id("look"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Look> CODEC = StreamCodec.of(
                (b, l) -> { UUIDUtil.STREAM_CODEC.encode(b, l.who); b.writeVarInt(l.look + 1); }, b -> new Look(UUIDUtil.STREAM_CODEC.decode(b), b.readVarInt() - 1));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Snapshot(int containerId, String json) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(id("snapshot"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC = StreamCodec.of(
                (b, s) -> b.writeVarInt(s.containerId).writeUtf(s.json, MAX_VIEW), b -> new Snapshot(b.readVarInt(), b.readUtf(MAX_VIEW)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Želanie z okna ({@code containerId} ≥ 0) alebo z klávesu (−1, len premena). */
    public record Request(int containerId, int action, int number) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(id("request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (b, r) -> b.writeVarInt(r.containerId + 1).writeVarInt(r.action).writeVarInt(r.number), b -> new Request(b.readVarInt() - 1, b.readVarInt(), b.readVarInt()));

        public static Request of(int containerId, Action action, int number) { return new Request(containerId, action.ordinal(), number); }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Pošle správu hráčovi a všetkým v jeho okolí, ktorí mod majú (skúšobný hráč bez spojenia ju nedostane). */
    public static void around(ServerPlayer sp, CustomPacketPayload payload) {
        for (ServerPlayer other : sp.level().getServer().getPlayerList().getPlayers())
            if (other != sp && other.level() == sp.level() && other.distanceToSqr(sp) < 96 * 96 && other.connection != null && other.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(other, payload);
        if (sp.connection != null && sp.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(sp, payload);
    }

    /** Podobu hráča pošle všetkým, čo ho vidia, aj jemu. */
    public static void look(ServerPlayer sp, int look) { around(sp, new Look(sp.getUUID(), look)); }

    public static void lookTo(ServerPlayer watcher, ServerPlayer seen, int look) {
        if (watcher.connection != null && watcher.connection.hasChannel(Look.TYPE)) PacketDistributor.sendToPlayer(watcher, new Look(seen.getUUID(), look));
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Swarm.TYPE, Swarm.CODEC, (payload, context) -> onSwarm.accept(payload.entity()));
        registrar.playToClient(Look.TYPE, Look.CODEC, (payload, context) -> onLook.accept(payload.who(), payload.look()));
        registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof EliteMenu menu && menu.containerId == payload.containerId()) menu.setView(GSON.fromJson(payload.json(), EliteView.class));
        });
        sk.realms.elite.astral.MeetingMenu.register(registrar);
        registrar.playToServer(Request.TYPE, Request.CODEC, (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer sp)) return;
            Action[] actions = Action.values();
            if (payload.action() < 0 || payload.action() >= actions.length) return;
            if (payload.containerId() < 0) {
                if (actions[payload.action()] == Action.CHANGE) EliteService.change(sp);
            } else if (sp.containerMenu instanceof EliteMenu menu && menu.containerId == payload.containerId()) menu.handle(sp, actions[payload.action()], payload.number());
        });
    }
}
