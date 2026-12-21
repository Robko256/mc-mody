package sk.realms.economy.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.core.CityMarket;

/**
 * Klient → server: hráč na trhovisku napísal množstvo (a cenu) a stlačil tlačidlo. Len požiadavka – tovar, peniaze,
 * limit objednávok aj ceny overí server ({@link sk.realms.economy.world.MarketService}).
 *
 * @param price cena za kus v stotinách eura (0 = okamžitý obchod bez limitu)
 */
public record MarketRequest(int containerId, int action, long units, long price) implements CustomPacketPayload {
    public static final int BUY = 0;
    public static final int SELL = 1;
    public static final int ORDER_BUY = 2;
    public static final int ORDER_SELL = 3;

    public static final Type<MarketRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "market_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MarketRequest> STREAM_CODEC = StreamCodec.of(
            (buf, r) -> {
                buf.writeVarInt(r.containerId);
                buf.writeVarInt(r.action);
                buf.writeVarLong(r.units);
                buf.writeVarLong(r.price);
            },
            buf -> new MarketRequest(buf.readVarInt(), buf.readVarInt(), buf.readVarLong(), buf.readVarLong()));

    public boolean valid() {
        return action >= BUY && action <= ORDER_SELL && units > 0 && units <= CityMarket.MAX_UNITS && price >= 0 && price <= CityMarket.MAX_PRICE;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
