package sk.realms.religion.net;

import com.google.gson.Gson;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import sk.realms.religion.RealmsReligion;
import sk.realms.religion.church.ChurchMenu;
import sk.realms.religion.menu.CultMenu;
import sk.realms.religion.world.CultService;

/** Správy okna kultu. Klient posiela len želanie a ID človeka; cenu, čas aj výsledok počíta server. */
public final class CultNetwork {
    public static final Gson GSON = new Gson();
    private static final int MAX_VIEW = 1 << 17;

    public enum Action { FOUND, SEAL, GRANT, LEVEL, FREEDOM, RITE, PROMOTE, EXPEL, TAKE, DROP, CLAIM, SEND, FREE, ORDER, INK, GATHER, POWER, CALL, PICK,
        /** Len kult zakladateľa. */
        ORDAIN, RECALL, WRAP, BURN, MERCY, MOOD, OMEN }

    private CultNetwork() {
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsReligion.MODID, path); }

    public record Snapshot(int containerId, String json) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(id("view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC = StreamCodec.of(
                (b, s) -> b.writeVarInt(s.containerId).writeUtf(s.json, MAX_VIEW), b -> new Snapshot(b.readVarInt(), b.readUtf(MAX_VIEW)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Request(int containerId, int action, int number, String person) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(id("request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (b, r) -> b.writeVarInt(r.containerId).writeVarInt(r.action).writeVarInt(r.number).writeUtf(r.person, 36),
                b -> new Request(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readUtf(36)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Klik na tróne: tajný východ. Či na ňom boh naozaj sedí, overí server. */
    public record Leave() implements CustomPacketPayload {
        public static final Type<Leave> TYPE = new Type<>(id("leave"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Leave> CODEC = StreamCodec.unit(new Leave());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Kláves „Hlas kultu“: boh hovorí so svojimi ľuďmi, nech je kdekoľvek. */
    public record Voice() implements CustomPacketPayload {
        public static final Type<Voice> TYPE = new Type<>(id("voice"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Voice> CODEC = StreamCodec.unit(new Voice());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record ChurchSnapshot(int containerId, String json) implements CustomPacketPayload {
        public static final Type<ChurchSnapshot> TYPE = new Type<>(id("church_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ChurchSnapshot> CODEC = StreamCodec.of(
                (b, s) -> b.writeVarInt(s.containerId).writeUtf(s.json, MAX_VIEW), b -> new ChurchSnapshot(b.readVarInt(), b.readUtf(MAX_VIEW)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record ChurchRequest(int containerId, int action, int number) implements CustomPacketPayload {
        public static final Type<ChurchRequest> TYPE = new Type<>(id("church_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ChurchRequest> CODEC = StreamCodec.of(
                (b, r) -> b.writeVarInt(r.containerId).writeVarInt(r.action).writeVarInt(r.number),
                b -> new ChurchRequest(b.readVarInt(), b.readVarInt(), b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void send(ServerPlayer sp, CustomPacketPayload payload) {
        if (sp.connection != null && sp.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(sp, payload);
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC, (p, c) -> {
            if (c.player().containerMenu instanceof CultMenu menu && menu.containerId == p.containerId()) menu.setView(GSON.fromJson(p.json(), CultMenu.View.class));
        });
        registrar.playToClient(ChurchSnapshot.TYPE, ChurchSnapshot.CODEC, (p, c) -> {
            if (c.player().containerMenu instanceof ChurchMenu menu && menu.containerId == p.containerId()) menu.setView(GSON.fromJson(p.json(), ChurchMenu.View.class));
        });
        registrar.playToServer(ChurchRequest.TYPE, ChurchRequest.CODEC, (p, c) -> {
            ChurchMenu.Action[] all = ChurchMenu.Action.values();
            if (p.action() < 0 || p.action() >= all.length || !(c.player() instanceof ServerPlayer sp)) return;
            if (sp.containerMenu instanceof ChurchMenu menu && menu.containerId == p.containerId()) menu.handle(sp, all[p.action()], p.number());
        });
        registrar.playToServer(Voice.TYPE, Voice.CODEC, (p, c) -> {
            if (c.player() instanceof ServerPlayer sp && CultService.god(sp) && CultService.cult(sp) != null) CultMenu.open(sp, CultMenu.PEOPLE);
        });
        registrar.playToServer(Leave.TYPE, Leave.CODEC, (p, c) -> {
            if (c.player() instanceof ServerPlayer sp) CultService.leave(sp);
        });
        registrar.playToServer(Request.TYPE, Request.CODEC, (p, c) -> {
            Action[] all = Action.values();
            if (p.action() < 0 || p.action() >= all.length || !(c.player() instanceof ServerPlayer sp) || !CultService.god(sp)) return;
            if (sp.containerMenu instanceof CultMenu menu && menu.containerId == p.containerId()) menu.handle(sp, all[p.action()], p.number(), p.person());
        });
    }
}
