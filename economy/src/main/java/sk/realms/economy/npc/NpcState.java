package sk.realms.economy.npc;

/**
 * Uložený stav NPC ekonomiky (Fáza 1: jedno mesto). Drží ho {@code NpcSavedData}; peniaze sú v účtovnej knihe
 * ({@code EconomyState}), tu len záznamy domácností, bánk a firiem.
 */
public final class NpcState {
    private final NpcEconomy city;

    public NpcState(NpcEconomy city) {
        this.city = city;
    }

    public static NpcState fresh(NpcRules rules) {
        return new NpcState(NpcEconomy.create(rules));
    }

    public NpcEconomy city() { return city; }
}
