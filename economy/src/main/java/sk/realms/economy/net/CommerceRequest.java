package sk.realms.economy.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/**
 * Klient → server: žiadosť predajne, trhoviska, dodávky vopred alebo zmluvného stola. Význam polí určuje akcia; miesto
 * (pult, bránu, stôl) pozná server z otvoreného okna.
 */
public record CommerceRequest(int containerId, int action, String id, int a, int b, long amount) implements CustomPacketPayload {
    // predajňa
    public static final int OPEN_SHOP = 0, PRICE = 1, PUT = 2, TAKE = 3, REFILL = 4, REMOVE_LINE = 5, MATERIALS = 6, ADVERT = 7, UPGRADE = 8, BUY = 9;
    /** Nové okno podniku: ranný počet, ľudia ({@code a}) a ich mzda, účtovník, terminál, pobočka, spôsob práce, zatvorenie, nová vec v ponuke, stiahnutie z ponuky. */
    public static final int DAILY = 10, STAFF = 11, ACCOUNTANT = 12, TERMINAL = 13, BRANCH = 14, WAY = 15, CLOSE = 16, OFFER = 17, DROP = 18, AUDIT = 19;
    // otvorenie podniku ({@code a} = typ, {@code id} = meno) a pokus z večernej karty ({@code a} = poradie)
    public static final int FOUND = 50, TRY = 51;
    /** Impérium: riaditeľ s cieľom ({@code a} = cieľ + 1, 0 = prepustiť), povolenie toho, čo si vypýtal, a otvorenie podniku. */
    public static final int DIRECT = 52, GRANT = 53, GO = 54;
    // trhovisko
    public static final int OPEN_PLACE = 20, FEE = 21, RENT = 22, STORAGE = 23, ACCESS = 24, INVITE = 25;
    // dodávka vopred
    public static final int POST = 30, SIGN = 31, WITHDRAW = 32, DELIVER = 33;
    // zmluvný stôl
    public static final int MONEY = 40, GOOD = 41, SHARES = 42, FIRM = 43, SEAL = 44, UNSEAL = 45, LEAVE = 46;

    public static final Type<CommerceRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "commerce_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CommerceRequest> STREAM_CODEC = StreamCodec.of(
            (buf, r) -> {
                buf.writeVarInt(r.containerId);
                buf.writeVarInt(r.action);
                buf.writeUtf(r.id, 96);
                buf.writeVarInt(r.a);
                buf.writeVarInt(r.b);
                buf.writeVarLong(r.amount);
            },
            buf -> new CommerceRequest(buf.readVarInt(), buf.readVarInt(), buf.readUtf(96), buf.readVarInt(), buf.readVarInt(), buf.readVarLong()));

    public boolean valid() { return action >= 0 && action <= GO && a >= 0 && b >= 0 && amount >= 0 && amount <= AmountRequest.MAX; }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
