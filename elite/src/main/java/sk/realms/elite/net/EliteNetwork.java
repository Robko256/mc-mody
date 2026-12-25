package sk.realms.elite.net;

import com.google.gson.Gson;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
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
    private static final int MAX_VIEW = 1 << 16;
    /** Naplní klient (client/EliteClient); na serveri ostávajú prázdne. */
    public static IntConsumer onSwarm = id -> { };
    public static BiConsumer<UUID, Integer> onLook = (who, look) -> { };
    public static java.util.function.Consumer<UUID> onShift = who -> { };
    public static BiConsumer<PressPage, java.util.List<Component>> onPage = (page, extra) -> { };

    public enum Action { CHANGE, LOOK, CANE, RELEASE, CALM, FEAR, VOTE_YES, VOTE_NO, ASTRAL, MANOR, INK, HEADLINE }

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

    /** Podoba hráča: číslo magickej podoby −1 pre civil alebo −2 pre projekciu, ktorú tento hráč nevidí. */
    public record Look(UUID who, int look) implements CustomPacketPayload {
        public static final Type<Look> TYPE = new Type<>(id("look"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Look> CODEC = StreamCodec.of(
                (b, l) -> { UUIDUtil.STREAM_CODEC.encode(b, l.who); b.writeVarInt(l.look + 2); }, b -> new Look(UUIDUtil.STREAM_CODEC.decode(b), b.readVarInt() - 2));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Ďalšia zmena podoby tohto hráča je premena člena: klient ju prehrá, namiesto toho, aby podobu len vymenil. */
    public record Shift(UUID who) implements CustomPacketPayload {
        public static final Type<Shift> TYPE = new Type<>(id("shift"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Shift> CODEC = StreamCodec.of((b, s) -> UUIDUtil.STREAM_CODEC.encode(b, s.who), b -> new Shift(UUIDUtil.STREAM_CODEC.decode(b)));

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

    /** Tajná strana EliNews. Dostane ju len člen Elity; kto z nej odíde, dostane zatvorenú. */
    public record Page(String json, java.util.List<Component> extra) implements CustomPacketPayload {
        private static final StreamCodec<RegistryFriendlyByteBuf, java.util.List<Component>> LINES = ComponentSerialization.TRUSTED_STREAM_CODEC.apply(ByteBufCodecs.list());
        public static final Type<Page> TYPE = new Type<>(id("page"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Page> CODEC = StreamCodec.of(
                (b, p) -> { b.writeUtf(p.json, MAX_VIEW); LINES.encode(b, p.extra); }, b -> new Page(b.readUtf(MAX_VIEW), LINES.decode(b)));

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

    /** Volať tesne pred zmenou podoby člena, ktorú má byť vidieť ako premenu. Nikdy nie pri zakladateľovej vlastnej podobe. */
    public static void shift(ServerPlayer sp) { around(sp, new Shift(sp.getUUID())); }

    public static void lookTo(ServerPlayer watcher, ServerPlayer seen, int look) { lookTo(watcher, seen.getUUID(), look); }

    public static void lookTo(ServerPlayer watcher, UUID seen, int look) {
        if (watcher.connection != null && watcher.connection.hasChannel(Look.TYPE)) PacketDistributor.sendToPlayer(watcher, new Look(seen, look));
    }

    /** Pošle správu všetkým, ktorí vidia túto postavu. */
    public static void near(net.minecraft.world.entity.Entity at, CustomPacketPayload payload) {
        if (!(at.level() instanceof net.minecraft.server.level.ServerLevel level)) return;
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(at) < 96 * 96 && p.connection != null && p.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(p, payload);
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Swarm.TYPE, Swarm.CODEC, (payload, context) -> onSwarm.accept(payload.entity()));
        registrar.playToClient(Look.TYPE, Look.CODEC, (payload, context) -> onLook.accept(payload.who(), payload.look()));
        registrar.playToClient(Shift.TYPE, Shift.CODEC, (payload, context) -> onShift.accept(payload.who()));
        registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof EliteMenu menu && menu.containerId == payload.containerId()) menu.setView(GSON.fromJson(payload.json(), EliteView.class));
        });
        sk.realms.elite.astral.MeetingMenu.register(registrar);
        sk.realms.elite.reign.ReignMenu.register(registrar);
        sk.realms.elite.reign.PlumeNetwork.register(registrar);
        registrar.playToClient(Page.TYPE, Page.CODEC, (payload, context) -> onPage.accept(GSON.fromJson(payload.json(), PressPage.class), payload.extra()));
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
