package sk.realms.governance.core;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** Ústava štátu: jeden verziovaný záznam. Zmena je vždy nový záznam, starý ostáva v histórii. */
public final class Constitution {
    public static final int MAX_TITLE = 24;

    public Form form = Form.ABSOLUTE_MONARCHY;
    public Model model = Model.MIXED;
    public Regime regime = Regime.SOVEREIGN;
    public Choice choice = Choice.INHERIT;
    /** Vlastné názvy; prázdne = názov podľa formy vlády. */
    public String headTitle = "";
    public String councilName = "";
    public boolean council;
    public Map<Power, Holder> powers = new EnumMap<>(Power.class);
    public int version = 1;
    public long since;

    public static Constitution of(Form form) {
        Constitution c = new Constitution();
        c.form = form;
        c.choice = form.choice;
        c.council = form.council;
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

    /** Koľko právomocí má v rukách hlava štátu. */
    public int headPowers() { return (int) java.util.Arrays.stream(Power.values()).filter(p -> holder(p) == Holder.HEAD).count(); }

    /** Rovnaký obsah bez ohľadu na verziu a deň. */
    public boolean same(Constitution o) {
        return form == o.form && model == o.model && regime == o.regime && choice == o.choice && council == o.council
                && Objects.equals(headTitle, o.headTitle) && Objects.equals(councilName, o.councilName) && powers.equals(o.powers);
    }
}
