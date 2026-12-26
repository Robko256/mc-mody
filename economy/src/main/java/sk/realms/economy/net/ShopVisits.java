package sk.realms.economy.net;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Server → klient: skutoční zákazníci, ktorí práve prišli k jednému pultu. {@code why} je poradie {@code ShopLive.Why}. */
public record ShopVisits(BlockPos pos, List<Visit> visits) implements CustomPacketPayload {
    public static final int MAX = 8;

    public record Visit(int who, String item, long price, int why, long usual) {
        static final StreamCodec<RegistryFriendlyByteBuf, Visit> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT.cast(), Visit::who, ByteBufCodecs.stringUtf8(96).cast(), Visit::item, ByteBufCodecs.VAR_LONG.cast(), Visit::price,
                ByteBufCodecs.VAR_INT.cast(), Visit::why, ByteBufCodecs.VAR_LONG.cast(), Visit::usual, Visit::new);
    }

    public static final Type<ShopVisits> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "shop_visits"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShopVisits> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC.cast(), ShopVisits::pos, Visit.CODEC.apply(ByteBufCodecs.list(MAX)), ShopVisits::visits, ShopVisits::new);

    @Override
    public Type<ShopVisits> type() { return TYPE; }
}
