package sk.realms.economy.core.company;

/**
 * Pracovný pomer: firma platí každý herný deň mzdu na účet zamestnanca (10: mzdy denne).
 * Zamestnanec je hráč (UUID) alebo NPC (napr. skupina domácností z NPC ekonomiky); peniaze idú vždy na
 * {@code payeeAccountId}, takže register firiem nemusí poznať vnútro NPC ekonomiky.
 *
 * @param employeeId     hráč: UUID; NPC: ID, ktoré určí NPC ekonomika (napr. {@code household:city:none_cautious})
 * @param payeeAccountId účet, na ktorý ide mzda (hráč: {@code player:<uuid>}, NPC: účet domácnosti)
 * @param headcount      počet ľudí za týmto záznamom (hráč 1; NPC skupina môže dať viac pracovníkov)
 * @param dailyWage      mzda za herný deň za jedného človeka (zl.)
 * @param hiredDay       deň nástupu
 * @param level          stupeň práce NPC ľudí (0 bez vzdelania … 3 odborník); −1 = neurčený, zručnosť sa odhadne zo mzdy
 */
public record Employment(String employeeId, String payeeAccountId, boolean npc, int headcount, long dailyWage,
                         long hiredDay, int level) {
    /** Platený účtovník: nepracuje vo výrobe ani v predajni, len denne kontroluje účet firmy. */
    public static final String ACCOUNTANT = "npc:accountant";

    public Employment(String employeeId, String payeeAccountId, boolean npc, int headcount, long dailyWage, long hiredDay) {
        this(employeeId, payeeAccountId, npc, headcount, dailyWage, hiredDay, -1);
    }

    public Employment {
        if (headcount <= 0) throw new IllegalArgumentException("headcount");
        if (dailyWage < 0) throw new IllegalArgumentException("dailyWage");
    }

    public boolean accountant() { return ACCOUNTANT.equals(employeeId); }

    /** Celková denná mzda za tento záznam. */
    public long dailyCost() {
        return Math.multiplyExact(dailyWage, (long) headcount);
    }
}
