package sk.realms.governance.core;

import java.util.ArrayList;
import java.util.List;

/** Jeden korupčný obchod. Peniaze sú v účtovnej knihe, tu je len to, kto, komu a koľko dôkazov sa už nazbieralo. */
public final class Deal {
    public enum Kind {
        /** Kúpené hlasy v rade alebo vláde. {@code rate} = koľko % dôkazov pribudne za deň v bežnom štáte. */
        BRIBE(2),
        /** Kúpený sudca. */
        JUDGE(3),
        /** Štátna zákazka pre vlastnú firmu. */
        CONTRACT(1.5),
        /** Peniaze z pokladnice do vlastného vrecka. */
        SKIM(3.5),
        /** Krytie skupiny podsvetia za podiel. */
        GANG(1.2),
        /** Tajná služba proti domácej strane. */
        SMEAR(1.5),
        /** Hlasy kúpené od voličov. */
        VOTES(2),
        /** Sfalšované sčítanie hlasov. */
        RIG(2.5);

        public final double rate;

        Kind(double rate) { this.rate = rate; }
    }

    public enum Status {
        /** Nikto nič netuší. */
        HIDDEN,
        /** Píšu o tom noviny. */
        RUMOUR,
        /** Vec je na súde. */
        CHARGED, PUNISHED, CLEARED,
        /** Páchateľ sa priznal a vrátil peniaze. */
        CONFESSED
    }

    public int id;
    public Kind kind = Kind.BRIBE;
    public Status status = Status.HIDDEN;
    /** Páchateľ: meno, UUID hráča (prázdne = NPC) a účet, na ktorom má výhodu. */
    public String by = "", byId = "", account = "";
    /** S kým: kancelár, sudca, firma alebo prázdne. */
    public String with = "";
    /** Ľudia z rady, ktorí vzali peniaze. */
    public List<String> heads = new ArrayList<>();
    public long amount, gain, day;
    /** Nazbierané dôkazy v %; pri {@link Graft#RUMOUR} píšu noviny, pri 100 ide vec na súd. */
    public double evidence;
    /** Koľkokrát páchateľ stopy zametal; každé zametanie ich neskôr zrýchli. */
    public int covers;
    /** Páchateľ mal v tej chvíli moc v štáte. */
    public boolean ruler;
    public int suit;

    public boolean active() { return status == Status.HIDDEN || status == Status.RUMOUR; }
}
