package sk.realms.governance.net;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.governance.RealmsGovernance;
import sk.realms.governance.menu.GovMenu;

/** Správy medzi oknom štátu a serverom. Klient posiela len želania; o všetkom rozhodne server. */
public final class GovNetwork {
    public static final Gson GSON = new Gson();
    private static final int MAX_VIEW = 1 << 18, MAX_TEXT = 2048;

    public enum Action { FOUND, RENAME, FLAG, AMEND, CHANCELLOR, JUDGE, WITHDRAW, FORCE }

    private GovNetwork() {
    }

    public record Snapshot(int containerId, String json) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsGovernance.MODID, "snapshot"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC = StreamCodec.of(
                (b, s) -> b.writeVarInt(s.containerId).writeUtf(s.json, MAX_VIEW), b -> new Snapshot(b.readVarInt(), b.readUtf(MAX_VIEW)));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Request(int containerId, int action, int number, String text) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsGovernance.MODID, "request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
                (b, r) -> b.writeVarInt(r.containerId).writeVarInt(r.action).writeVarInt(r.number).writeUtf(r.text, MAX_TEXT),
                b -> new Request(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readUtf(MAX_TEXT)));

        public static Request of(int containerId, Action action, int number, String text) { return new Request(containerId, action.ordinal(), number, text); }

        public GovView.@Nullable Draft draft() {
            try {
                return GSON.fromJson(text, GovView.Draft.class);
            } catch (JsonParseException bad) {
                return null;
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Snapshot.TYPE, Snapshot.CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof GovMenu menu && menu.containerId == payload.containerId()) menu.setView(GSON.fromJson(payload.json(), GovView.class));
        });
        registrar.playToServer(Request.TYPE, Request.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer sp && sp.containerMenu instanceof GovMenu menu && menu.containerId == payload.containerId()) menu.handle(sp, payload);
        });
    }
}
