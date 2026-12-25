package sk.realms.economy.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Klient → server: zmena v správe budovy. Právo a hodnoty overuje server. */
public record BuildingRequest(int containerId, int action, String text) implements CustomPacketPayload {
    public static final int HOURS = 0, LIGHTS = 1, PIN = 2, ADD = 3, REMOVE = 4, ALARM = 5, CLEAR_LOG = 6, SENSOR = 7, CLOSE = 8, MEASURE = 9;

    public static final Type<BuildingRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "building_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BuildingRequest> STREAM_CODEC = StreamCodec.of(
            (buf, r) -> {
                buf.writeVarInt(r.containerId);
                buf.writeVarInt(r.action);
                buf.writeUtf(r.text, 32);
            },
            buf -> new BuildingRequest(buf.readVarInt(), buf.readVarInt(), buf.readUtf(32)));

    @Override
    public Type<BuildingRequest> type() { return TYPE; }
}
