package sk.realms.economy.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Klient → server: „ukáž prehľad ekonomiky mesta“. Server odpovie {@link CitySnapshot}; nič nemení. */
public record CityRequest() implements CustomPacketPayload {
    public static final Type<CityRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "city_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CityRequest> STREAM_CODEC = StreamCodec.unit(new CityRequest());

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
