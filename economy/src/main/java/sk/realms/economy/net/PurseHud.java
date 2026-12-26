package sk.realms.economy.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Server → klient: peniaze, ktoré má hráč stále na obrazovke: účet a o koľko sa dnes zmenil. */
public record PurseHud(long balance, long today) implements CustomPacketPayload {
    public static final Type<PurseHud> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "purse_hud"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PurseHud> STREAM_CODEC = StreamCodec.of(
            (b, h) -> {
                b.writeLong(h.balance);
                b.writeLong(h.today);
            },
            b -> new PurseHud(b.readLong(), b.readLong()));

    @Override
    public Type<PurseHud> type() { return TYPE; }
}
