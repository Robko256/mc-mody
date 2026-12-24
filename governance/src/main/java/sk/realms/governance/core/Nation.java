package sk.realms.governance.core;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/** Cudzí štát, ktorý riadia NPC. Mesto a účet má v Economy ({@code TradeBook.City}); tu je jeho politika. */
public final class Nation {
    /** Kľúč mesta v Economy: {@code port} alebo {@code high}. */
    public String id = "";
    public int city;
    public Form form = Form.MERCHANT_REPUBLIC;
    public Person ruler = new Person();
    /** 0 = sloboda, 100 = pevná ruka; 0 = štát riadi hospodárstvo, 100 = voľný trh. */
    public int order = 50, market = 50;
    public Flag flag = new Flag();
    /** Clo pre krajiny bez zmluvy v %. */
    public int duty;
    public int people;
    public long rulerUntil;
    /** Krajiny, ktorým zavrel hranicu. */
    public Set<String> embargo = new HashSet<>();
    /** Hlavné mesto na mape (sektor); platí, keď je krajina na mape. */
    public boolean landed;
    public int x, z;

    public String account() { return "trade:" + id; }

    /** Meno do záznamov: kľúč prekladu so zavináčom. */
    public String word() { return "@" + id; }

    /** Nový vládca posunie politiku krajiny svojím smerom. */
    void crown(Random r, long day) {
        ruler = Person.random(r, day);
        order = (order + Politics.clamp(ruler.order, 10, 90)) / 2;
        market = (market + Politics.clamp(ruler.market, 10, 90)) / 2;
        rulerUntil = day + 56 + r.nextInt(57);
    }

    static Nation port() {
        Nation n = new Nation();
        n.id = "port";
        n.form = Form.MERCHANT_REPUBLIC;
        n.order = 34;
        n.market = 84;
        n.flag = Flag.of(Flag.Layout.STRIPES, 8, 0, 8, Flag.Emblem.ANCHOR, 2);
        n.duty = 5;
        n.people = 900;
        n.ruler = Person.random(new Random(4), 0);
        n.rulerUntil = 84;
        return n;
    }

    static Nation high() {
        Nation n = new Nation();
        n.id = "high";
        n.city = 1;
        n.form = Form.ABSOLUTE_MONARCHY;
        n.order = 72;
        n.market = 42;
        n.flag = Flag.of(Flag.Layout.CHEVRON, 9, 2, 1, Flag.Emblem.CROWN, 4);
        n.duty = 15;
        n.people = 1_200;
        n.ruler = Person.random(new Random(11), 0);
        n.rulerUntil = 112;
        return n;
    }
}
