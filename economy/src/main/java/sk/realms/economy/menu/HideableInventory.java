package sk.realms.economy.menu;

/**
 * Menu, ktorého sloty inventára hráča sa dajú na klientovi skryť. Jednotný rámec UI ukazuje inventár
 * len v záložkách, ktoré pracujú s predmetmi; skrytý slot sa nekreslí ani sa naň nedá kliknúť.
 * Na serveri sú sloty vždy aktívne.
 */
public interface HideableInventory {
    void setInventoryShown(boolean shown);
}
