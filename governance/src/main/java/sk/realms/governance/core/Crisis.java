package sk.realms.governance.core;

import org.jspecify.annotations.Nullable;

/** Jedna kríza štátu: kto sa búri, čo žiada a akú má silu. Naraz beží najviac jedna. */
public final class Crisis {
    public enum Kind {
        /** Robotníci nerobia, firmy vyrábajú menej. */
        STRIKE,
        /** Ľudia v uliciach žiadajú voľnejší zákon alebo nové voľby. */
        PROTEST,
        /** Povstanie: ak ho nikto nezastaví do týždňa, zmení vládu. */
        REVOLT,
        /** Prevrat: rozhodne sa do druhého dňa. */
        COUP
    }

    public enum Status { OPEN, SETTLED, CRUSHED, FADED, WON }

    public enum Want { TAX, LAW, BUDGET, ELECTION, POWER }

    public int id;
    public Kind kind = Kind.PROTEST;
    public Status status = Status.OPEN;
    public Want want = Want.ELECTION;
    public @Nullable Tax tax;
    public @Nullable Law law;
    /** Nová sadzba, znenie zákona alebo podiel dávok v rozpočte. */
    public int option;
    public long day, ended;
    /** Sila v %; pri štrajku o časť z nej klesne výroba. */
    public int strength;
    /** Kto krízu vedie; pri prevrate budúci vládca. */
    public String leader = "", leaderId = "";
    /** Rod, ktorý stojí za prevratom, 0 = žiadny. */
    public int house;
    /** Návrh, ktorým štát na požiadavku odpovedal; 0 = žiadny. */
    public int motion;
    /** Kedy sa naposledy vyjednávalo, platilo a zasahovalo; −1 = ešte nie. */
    public long talked = -1, paid = -1, crushed = -1;

    public boolean open() { return status == Status.OPEN; }
}
