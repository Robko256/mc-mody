package sk.realms.economy.npc;

/**
 * Ponuka banky pre NPC domácnosti a firmy (docs/economy/12, bod 2: cena, sieť, reputácia, vernosť). Teraz ju
 * implementujú dve NPC banky; banka hráča (ďalší míľnik) sa pripojí tým istým rozhraním.
 */
public interface BankOffer {
    String id();

    /** Účet banky (vlastný kapitál) v účtovnej knihe. */
    String accountId();

    /** Kľúč prekladu názvu banky. */
    String nameKey();

    /** Úrok z vkladov za 7 herných dní v bázických bodoch. */
    int depositRateBps();

    /** Úrok z úverov firmám za 7 herných dní v bázických bodoch. */
    int loanRateBps();

    /** Sieť: počet pobočiek a bankomatov v meste. */
    int network();

    /** Reputácia 0–100. */
    int reputation();
}
