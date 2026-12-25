package sk.realms.elite.net;

import java.util.ArrayList;
import java.util.List;

/** Čo okno zakladateľa ukazuje. Posiela sa len zakladateľovi. */
public final class EliteView {
    /** Dom vo svete ľudí: 0 nestojí, 1 stavia sa, 2 stojí. */
    public int manor;
    public boolean founder, magic, changing, astral;
    public int look, spirit, capacity;
    public List<Integer> cane = new ArrayList<>();
    /** Zbierka druhov (core/Order.Member.seen). */
    public int seen;
    /** Mená členov podľa pozície; prázdne = voľná. */
    public List<String> seats = new ArrayList<>();
    public int changed;
    public String message = "";
    public boolean ok;

    /** Miesto sveta: {@code id} je skrátený odtlačok kľúča, {@code kind} vplyvu −1 = žiadny. */
    public static final class Place {
        public int id, people, content, fear, kind, days;
        public String type = "", name = "";
        public List<Vote> votes = new ArrayList<>();
    }

    /** Otvorený návrh v štáte. */
    public static final class Vote {
        public int id, yes, needed, sway;
        public String kind = "";
    }

    /** Firma zakladateľa a či má výsadné meno finančného domu. */
    public static final class Firm {
        public String name = "", type = "";
        public boolean finance;
    }

    public List<Place> places = new ArrayList<>();
    public List<Firm> firms = new ArrayList<>();

    /** Noviny zakladateľa: {@code name} prázdne = vydavateľstvo s lisom ešte nemá. Podiely čitateľov v %. */
    public static final class Paper {
        public String name = "", rival = "";
        public int no, days, reach, rivalReach, trust, copies, adverts, ink = -1, inked = -1, people;
        public long profit, headline;
        /** Firmu vydavateľstva už má, chýba jej len lis. */
        public boolean firm;
        public List<sk.realms.economy.power.PressBook.Story> stories = new ArrayList<>();
    }

    public Paper paper = new Paper();

    /** Nesie palica moru alebo motýľa? */
    public boolean has(int kind) { return cane.stream().anyMatch(p -> sk.realms.elite.core.Order.kind(p) == kind); }
}
