package sk.realms.governance.core;

/** Hráč v štáte: dni pobytu, občianstvo, členstvo v strane a jeho hlas. NPC občanov zastupuje počet obyvateľov. */
public final class Citizen {
    public String name = "";
    /** Koľko herných dní bol na území. */
    public int days;
    /** Od ktorého dňa je občan; −1 = ešte nie je. */
    public long since = -1;
    /** Strana, 0 = žiadna. */
    public int party;
    /** Hlas v najbližších voľbách do rady a hlavy štátu; −1 = nevybral si a hlasuje za vlastnú stranu. */
    public int vote = -1, headVote = -1;

    /** Do ktorého dňa platí zákaz úradu a zákaz podnikania; 0 = žiadny. */
    public long officeBan, businessBan;

    /** Kedy si naposledy zaplatil vyšetrovateľa a koľko vecí ten našiel. */
    public long probe;
    public int probed;

    public boolean citizen() { return since >= 0; }
}
