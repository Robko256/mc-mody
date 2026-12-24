package sk.realms.economy.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Klient → server: otvoriť podnikateľský zápisník alebo okno, ktoré je v ňom. Čo hráč smie otvoriť, rozhoduje server. */
public record HubRequest(int target, String id) implements CustomPacketPayload {
    public static final Type<HubRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "hub_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HubRequest> STREAM_CODEC = StreamCodec.of(
            (buf, r) -> {
                buf.writeVarInt(r.target);
                buf.writeUtf(r.id, 128);
            },
            buf -> new HubRequest(buf.readVarInt(), buf.readUtf(128)));

    @Override
    public Type<HubRequest> type() { return TYPE; }
}
