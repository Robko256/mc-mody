package sk.realms.economy.core.company;

/** Kto firmu vlastní. NPC firmy (16) a firmy hráčov sú rovnaké záznamy v jednom registri. */
public enum OwnerKind {
    /** Vlastník = UUID hráča. */
    PLAYER,
    /** Vlastník = ID NPC subjektu (napr. NPC magnát, mesto), ktoré určuje NPC ekonomika. */
    NPC
}
