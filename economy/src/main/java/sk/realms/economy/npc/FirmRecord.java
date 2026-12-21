package sk.realms.economy.npc;

/**
 * Dočasné rozhranie firmy, kým nie je hotové spoločné API firiem (vlákno „Firmy“). NPC ekonomika pracuje s firmami
 * len cez tieto údaje; po zlúčení API firiem sa {@link NpcFirm} napojí naň a toto rozhranie zanikne.
 */
public interface FirmRecord {
    String id();

    /** Účet firmy v jednej účtovnej knihe. */
    String accountId();

    Sector sector();

    /** Banka, v ktorej má firma účet a úver. */
    String bankId();

    boolean active();
}
