package sk.realms.economy.client;

import net.minecraft.client.Minecraft;

/** Volania z paketov na klientovi (trieda sa načíta len tam). */
public final class EconomyClientHooks {
    private EconomyClientHooks() {
    }

    /** Prišiel nový prehľad burzy: prekresli otvorenú obrazovku. */
    public static void exchangeUpdated() {
        if (Minecraft.getInstance().screen instanceof ExchangeScreen screen) screen.refreshView();
    }
}
