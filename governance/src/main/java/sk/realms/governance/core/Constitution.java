package sk.realms.governance.core;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** Ústava štátu: jeden verziovaný záznam. Zmena je vždy nový záznam, starý ostáva v histórii. */
public final class Constitution {
    public static final int MAX_TITLE = 24;
    /** Povolené hodnoty číselných článkov. */
    public static final int[] WAITS = {0, 7, 14, 28, 56, 112}, AGES = {16, 18, 21, 25, 30}, TERMS = {14, 28, 56, 112}, THRESHOLDS = {0, 3, 5, 10};

    public Form form = Form.ABSOLUTE_MONARCHY;
    public Model model = Model.MIXED;
    public Regime regime = Regime.SOVEREIGN;
    public Choice choice = Choice.INHERIT;
    /** Vlastné názvy; prázdne = názov podľa formy vlády. */
    public String headTitle = "";
    public String councilName = "";
    public boolean council;
    public Map<Power, Holder> powers = new EnumMap<>(Power.class);
    /** Ako sa obsadzuje rada a kto smie voliť. */
    public Seating seating = Seating.ELECTION;
    public Suffrage suffrage = Suffrage.ALL;
    /** Dni pobytu do občianstva, vek voliča, dĺžka volebného obdobia v dňoch a hranica pre vstup strany do rady v %. */
    public int wait = 28, age = 18, term = 28, threshold;
    /** Smú NPC strany samy podávať návrhy. */
    public boolean initiative = true;
    public int version = 1;
    public long since;

    public static Constitution of(Form form) {
        Constitution c = new Constitution();
        c.form = form;
        c.choice = form.choice;
        c.council = form.council;
        c.seating = form.seating;
        if (form == Form.MERCHANT_REPUBLIC) c.suffrage = Suffrage.OWNERS;
        for (Power p : Power.values()) c.powers.put(p, form.holder(p));
        return c;
    }

    public Holder holder(Power p) { return powers.getOrDefault(p, Holder.HEAD); }

    public Constitution copy() {
        Constitution c = new Constitution();
        c.form = form;
        c.model = model;
        c.regime = regime;
        c.choice = choice;
        c.headTitle = headTitle;
        c.councilName = councilName;
        c.council = council;
        c.seating = seating;
        c.suffrage = suffrage;
        c.wait = wait;
        c.age = age;
        c.term = term;
        c.threshold = threshold;
        c.initiative = initiative;
        c.powers = new EnumMap<>(Power.class);
        c.powers.putAll(powers);
        c.version = version;
        c.since = since;
        return c;
    }

    /** Opraví neúplný alebo podvrhnutý návrh: bez rady nemôže rada nič držať, texty sú očistené. */
    public Constitution clean() {
        if (form == null) form = Form.ABSOLUTE_MONARCHY;
        if (model == null) model = Model.MIXED;
        if (regime == null) regime = Regime.SOVEREIGN;
        if (choice == null) choice = form.choice;
        if (seating == null) seating = form.seating;
        if (suffrage == null) suffrage = Suffrage.ALL;
        wait = nearest(WAITS, wait);
        age = nearest(AGES, age);
        term = nearest(TERMS, term);
        threshold = nearest(THRESHOLDS, threshold);
        headTitle = Text.clean(headTitle, MAX_TITLE);
        councilName = Text.clean(councilName, MAX_TITLE);
        Map<Power, Holder> old = powers == null ? Map.of() : powers;
        powers = new EnumMap<>(Power.class);
        for (Power p : Power.values()) {
            Holder h = old.get(p);
            powers.put(p, h == null || h == Holder.COUNCIL && !council ? Holder.HEAD : h);
        }
        if (!council && choice == Choice.COUNCIL) choice = Choice.INHERIT;
        return this;
    }

    private static int nearest(int[] allowed, int value) {
        int best = allowed[0];
        for (int a : allowed) if (Math.abs((long) a - value) < Math.abs((long) best - value)) best = a;
        return best;
    }

    /** Rada vzíde z volieb. */
    public boolean elected() { return council && seating == Seating.ELECTION; }

    /** Hlavu štátu vyberajú voľby alebo rada; v suverénnom režime ostáva zakladateľ. */
    public boolean headContested() { return regime == Regime.SANDBOX && (choice == Choice.PEOPLE || choice == Choice.COUNCIL && council); }

    /** Vláda vzíde z väčšiny v rade; inak kancelára vyberá hlava štátu z uchádzačov. */
    public boolean parliamentary() { return elected() && holder(Power.APPOINT) != Holder.HEAD; }

    /** Koľko právomocí má v rukách hlava štátu. */
    public int headPowers() { return (int) java.util.Arrays.stream(Power.values()).filter(p -> holder(p) == Holder.HEAD).count(); }

    /** Rovnaký obsah bez ohľadu na verziu a deň. */
    public boolean same(Constitution o) {
        return form == o.form && model == o.model && regime == o.regime && choice == o.choice && council == o.council && seating == o.seating && suffrage == o.suffrage
                && wait == o.wait && age == o.age && term == o.term && threshold == o.threshold && initiative == o.initiative
                && Objects.equals(headTitle, o.headTitle) && Objects.equals(councilName, o.councilName) && powers.equals(o.powers);
    }
}
