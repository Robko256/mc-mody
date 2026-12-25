package sk.realms.elite.trial;

import com.google.gson.Gson;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import sk.realms.elite.RealmsElite;

/** Správy okna výberu členov. Klient posiela len želania; hráča, ktorý zakladateľom nie je, server ignoruje. */
public final class TrialNetwork {
    private static final Gson GSON = new Gson();
    private static final int MAX = 1 << 12;

    public enum Action { OPEN, PLAY, COLOR, WINDOW }

    private TrialNetwork() {
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    public record Snapshot(int containerId, String json) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(id("members"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC = StreamCodec.of(
                (b, s) -> b.writeVarInt(s.containerId).writeUtf(s.json, MAX), b -> new Snapshot(b.readVarInt(), b.readUtf(MAX)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Request(int action, int number) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(id("members_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (b, r) -> b.writeVarInt(r.action).writeVarInt(r.number), b -> new Request(b.readVarInt(), b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void send(ServerPlayer sp, int containerId, TrialMenu.View view) {
        if (sp.connection != null && sp.connection.hasChannel(Snapshot.TYPE)) PacketDistributor.sendToPlayer(sp, new Snapshot(containerId, GSON.toJson(view)));
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof TrialMenu menu && menu.containerId == payload.containerId()) menu.setView(GSON.fromJson(payload.json(), TrialMenu.View.class));
        });
        registrar.playToServer(Request.TYPE, Request.CODEC, (payload, context) -> {
            Action[] all = Action.values();
            if (!(context.player() instanceof ServerPlayer sp) || payload.action() < 0 || payload.action() >= all.length) return;
            if (all[payload.action()] == Action.OPEN) TrialMenu.open(sp);
            else if (sp.containerMenu instanceof TrialMenu menu) menu.handle(sp, all[payload.action()], payload.number());
        });
    }
}
