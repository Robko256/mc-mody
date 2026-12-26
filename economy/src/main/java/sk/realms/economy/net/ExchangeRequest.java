package sk.realms.economy.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.invest.InvestMarket;

/**
 * Klient → server: žiadosť na burze (obchod, fond, správa firmy a fondov). Server overí okno, vlastníka, zostatky
 * aj rozsahy; klient nič nepočíta.
 *
 * @param id     firma alebo fond podľa akcie
 * @param target pri {@link #PICK} časť fondu (druh majetku alebo firma), {@code amount} je jej podiel v %
 * @param a      typ fondu ({@link #CREATE_FUND}) alebo pole nastavenia ({@link #SET_FUND})
 * @param amount počet akcií, suma, číslo pokynu alebo hodnota nastavenia
 */
public record ExchangeRequest(int containerId, int action, String id, String target, int a, long amount) implements CustomPacketPayload {
    public static final int BUY = 0, SELL = 1, INVEST = 2, REDEEM = 3, LIST = 4, DIVIDEND = 5, DELIST = 6,
            CREATE_FUND = 7, SET_FUND = 8, PICK = 9, BROKER = 10, CANCEL_ORDER = 11, BROKER_FEE = 12, PAYOUT = 13,
            ALLY = 14, TENDER = 15,
            /** Dlhopisy: {@code a} = úrok v bázických bodoch · 1000 + dni; otázka na záujem nič nemení. */
            BOND_ASK = 16, BOND_ISSUE = 17, BOND_BUY = 18, AUDIT = 19,
            /** Emisná služba investičnej spoločnosti: {@code amount} = provízia v bázických bodoch alebo najhoršia prijatá známka. */
            DESK_FEE = 20, DESK_WORST = 21,
            /** Pobočka v cudzom meste: {@code a} = mesto. Vlastné peniaze spoločnosti: {@code a} = druh fondu + 1, 0 = nikam. */
            BRANCH_OPEN = 22, BRANCH_CLOSE = 23, KEEP = 24,
            /** Koľko klientov by prišlo pri písanom poplatku; nič sa neuloží. {@code target} = fund, broker alebo desk, {@code a} = pole. */
            PREVIEW = 25;

    public static final Type<ExchangeRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "exchange_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ExchangeRequest> STREAM_CODEC = StreamCodec.of(
            (buf, r) -> {
                buf.writeVarInt(r.containerId);
                buf.writeVarInt(r.action);
                buf.writeUtf(r.id, 96);
                buf.writeUtf(r.target, 96);
                buf.writeVarInt(r.a);
                buf.writeVarLong(r.amount);
            },
            buf -> new ExchangeRequest(buf.readVarInt(), buf.readVarInt(), buf.readUtf(96), buf.readUtf(96), buf.readVarInt(), buf.readVarLong()));

    /** Poplatky smú byť aj záporné. */
    private boolean fee() { return action == PREVIEW || action == BROKER_FEE || action == DESK_FEE || action == SET_FUND && a < 4; }

    public boolean valid() {
        return action >= BUY && action <= PREVIEW && a >= 0 && amount >= (fee() ? -InvestMarket.FEE_HARD : -1) && amount <= AmountRequest.MAX;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
