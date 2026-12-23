package sk.realms.economy.npc;

import java.util.Map;

/** Dlhopisy očami NPC ekonomiky (docs/economy/41): koľko firmy dlhujú a čo z požičaných peňazí ešte neinvestovali. */
public interface BondPort {
    /** Mesto bez dlhopisov. */
    BondPort NONE = new BondPort() {
        @Override public Map<String, Long> debts() { return Map.of(); }
        @Override public Map<String, Long> unspent() { return Map.of(); }
        @Override public Map<String, Long> close(String account, long money) { return Map.of(); }
    };

    /** Účet firmy → nesplatené dlhopisy. */
    Map<String, Long> debts();

    /** Účet firmy → peniaze z dlhopisov určené na investície, ktoré ešte neminula. */
    Map<String, Long> unspent();

    /**
     * Firma zaniká a po banke jej ostalo {@code money}. Vráti, koľko z toho patrí ktorému investorovi; zvyšok dlhu je strata investorov.
     * Peniaze presunie volajúci.
     */
    Map<String, Long> close(String account, long money);
}
