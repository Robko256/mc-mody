package sk.realms.economy.client;

import net.minecraft.client.Minecraft;

/** Volania z paketov na klientovi (trieda sa načíta len tam). */
public final class EconomyClientHooks {
    private EconomyClientHooks() {
    }

    /** Prišiel nový prehľad okna míľnika 2. */
    public static void financeUpdated() {
        if (Minecraft.getInstance().screen instanceof FinanceScreen screen) screen.refreshView();
    }

    /** Prišiel nový prehľad predajne, trhoviska, dodávky vopred alebo zmluvného stola. */
    public static void commerceUpdated() {
        if (Minecraft.getInstance().screen instanceof CommerceScreen screen) CommerceScreen.updated(screen);
    }

    /** Prišiel nový prehľad stola, recepcie alebo kancelárie kasína. */
    public static void casinoUpdated() {
        if (Minecraft.getInstance().screen instanceof CasinoScreen screen) screen.refreshView();
    }

    /** Prišiel nový prehľad novín, ponuky, šachového stola alebo pečate. */
    public static void powerUpdated() {
        if (Minecraft.getInstance().screen instanceof PowerScreen screen) screen.refreshView();
    }

    /** Prišiel nový prehľad veľkého fondu alebo úradného stola. */
    public static void capitalUpdated() {
        if (Minecraft.getInstance().screen instanceof CapitalScreen screen) screen.refreshView();
    }

    /** Prišiel nový prehľad burzy: prekresli otvorenú obrazovku. */
    public static void exchangeUpdated() {
        if (Minecraft.getInstance().screen instanceof ExchangeScreen screen) screen.refreshView();
        if (Minecraft.getInstance().screen instanceof FundDeskScreen screen) screen.updated();
    }
}
