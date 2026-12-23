package sk.realms.economy.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Server → klient: cenová hladina mesta, podľa ktorej sa prepočítavajú pevné sumy (docs/economy/40). */
public record PriceLevelPayload(int bps) implements CustomPacketPayload {
    public static final Type<PriceLevelPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "price_level"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PriceLevelPayload> STREAM_CODEC =
            StreamCodec.of((buf, p) -> buf.writeVarInt(p.bps), buf -> new PriceLevelPayload(buf.readVarInt()));

    @Override
    public Type<PriceLevelPayload> type() { return TYPE; }

    /** Pošle hladinu hráčovi; testovací hráč bez klienta kanál nemá. */
    public static void send(net.minecraft.server.level.ServerPlayer p, int bps) {
        if (p.connection == null || !p.connection.hasChannel(TYPE)) return;
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new PriceLevelPayload(bps));
    }
}
