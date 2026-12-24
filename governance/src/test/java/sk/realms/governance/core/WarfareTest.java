package sk.realms.governance.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.governance.core.FiscalTest.World;
import sk.realms.governance.core.Realm.Refusal;

/** Mapa, provincie, vojsko a vojna: územie sa mení len mierom, záberom a odtrhnutím a peniaze stále sedia. */
class WarfareTest {
    private static final java.util.UUID ME = FiscalTest.ME;

    private static World world(int money) {
        World w = new World(Form.DICTATORSHIP, s -> { });
        w.s.constitution.initiative = false;
        w.ledger.transfer(TxType.OPERATOR, Ledger.ISSUANCE, w.s.account(), money, "", null, w.day, 0);
        return w;
    }

    private static void run(World w, int days) {
        for (int i = 0; i < days; i++) {
            w.run(1);
            w.realm.worldDay(w.day, s -> w.env());
            assertEquals(0, w.ledger.checksum());
        }
    }

    private static String me(World w) { return Diplomacy.key(w.s); }

    private static int sectors(World w, String who) { return Atlas.of(w.realm, who).size(); }

    @Test
    void foundingGivesLandAndNeighbours() {
        World w = world(0);
        assertEquals(16, sectors(w, me(w)));
        assertEquals(17, sectors(w, "port"));
        assertEquals(19, sectors(w, "high"));
        assertEquals(12, Atlas.of(w.realm, me(w)).stream().filter(s -> !s.core).count());
        assertFalse(Atlas.touch(w.realm, me(w), "port"));
        assertTrue(Warfare.men(w.realm, "port") > 20);
        assertEquals(w.s, w.realm.at(-128, 127));
        assertNull(w.realm.at(129, 0));
    }

    @Test
    void claimingFreeLand() {
        World w = world(200_000);
        assertEquals(Refusal.FAR, w.realm.claim(w.s, ME, 4, 0, w.env()));
        assertEquals(Refusal.TAKEN, w.realm.claim(w.s, ME, 1, 0, w.env()));
        assertEquals(Refusal.NOT_HEAD, w.realm.claim(w.s, FiscalTest.OTHER, 2, 0, w.env()));
        long had = w.ledger.balance(w.s.account()), cost = Atlas.claimCost(w.s);
        assertEquals(Refusal.NONE, w.realm.claim(w.s, ME, 2, 0, w.env()));
        assertEquals(had - cost, w.ledger.balance(w.s.account()));
        assertEquals(w.s, w.realm.at(2 * 64 + 5, 3));
        assertEquals(Refusal.TOO_SOON, w.realm.claim(w.s, ME, 3, 0, w.env()));
        assertTrue(Atlas.claimCost(w.s) > cost);
        assertEquals(0, w.ledger.checksum());
    }

    @Test
    void provincesHaveRulesAndCanLeave() {
        World w = world(50_000);
        assertEquals(Refusal.CORE, w.realm.province(w.s, ME, "Juh", 0, 0, w.day));
        assertEquals(Refusal.NONE, w.realm.province(w.s, ME, "Juh", 1, 1, w.day));
        Province p = w.s.provinces.getFirst();
        assertEquals(Refusal.NONE, w.realm.assign(w.s, ME, p.id, 0, 1));
        assertEquals(2, Atlas.size(w.realm, w.s, p.id));
        assertEquals(Refusal.NONE, w.realm.rule(w.s, ME, p.id, Province.Rule.AUTONOMY, w.day));
        run(w, 28);
        assertTrue(p.loyalty > 60, "vernosť " + p.loyalty);
        p.resist = 90;
        p.from = "";
        int had = sectors(w, me(w));
        run(w, 30);
        assertTrue(w.s.provinces.isEmpty(), "vernosť " + p.loyalty + " hnev " + p.angry);
        assertEquals(had - 2, sectors(w, me(w)));
    }

    @Test
    void peacefulStateIsLeftInPeace() {
        World w = world(200_000);
        run(w, 112);
        assertTrue(w.realm.wars.isEmpty());
        assertEquals(16, sectors(w, me(w)));
    }

    @Test
    void treatiesAndTruceBarWar() {
        World w = world(200_000);
        Treaty t = Diplomacy.offer(w.realm, me(w), "port", Treaty.Kind.PACT, w.day);
        t.status = Treaty.Status.ACTIVE;
        assertEquals(Refusal.PACT, w.realm.war(w.s, ME, "port", War.Aim.LAND, w.day));
        t.status = Treaty.Status.ENDED;
        assertEquals(Refusal.NONE, w.realm.war(w.s, ME, "port", War.Aim.LAND, w.day));
        assertTrue(Warfare.enemies(w.realm, me(w), "port"));
        assertTrue(Diplomacy.closed(w.realm, w.s, "port"));
        assertEquals(Refusal.AT_WAR, w.realm.war(w.s, ME, "port", War.Aim.LAND, w.day));
        assertEquals(Refusal.NONE, w.realm.peace(w.s, ME, w.realm.wars.getLast().id, War.Peace.YIELD, w.env()));
        long had = w.ledger.balance(w.s.account());
        run(w, 1);
        assertEquals(War.Peace.YIELD, w.realm.wars.getLast().result);
        assertTrue(w.ledger.balance(w.s.account()) < had);
        assertEquals(Refusal.TRUCE, w.realm.war(w.s, ME, "port", War.Aim.LAND, w.day));
    }

    @Test
    void armyNeedsPeopleAndPay() {
        World w = world(100_000);
        assertEquals(Refusal.MEN, w.realm.recruit(w.s, ME, Corps.Kind.INFANTRY, 19, w.env()));
        assertEquals(Refusal.NONE, w.realm.recruit(w.s, ME, Corps.Kind.INFANTRY, 18, w.env()));
        Corps c = Warfare.army(w.realm, me(w)).getFirst();
        run(w, 10);
        assertEquals(40, c.training);
        assertEquals(Refusal.FAR, w.realm.march(w.s, ME, c.id, 9, 1));
        assertEquals(Refusal.NONE, w.realm.march(w.s, ME, c.id, 5, 0));
        run(w, 3);
        assertEquals(5, c.x);
        w.ledger.transfer(TxType.TRANSFER, w.s.account(), "player:" + ME, w.ledger.balance(w.s.account()), "", null, w.day, 0);
        for (Tax t : Tax.values()) w.s.taxes.put(t, 0);
        run(w, 12);
        assertTrue(c.men < 18 && c.morale < 40, c.men + " " + c.morale);
    }

    /** Silný štát dobyje Prístavné a mierom získa provinciu; bez vojny sa vlastník nezmení. */
    @Test
    void conquestEndsWithProvince() {
        World w = world(900_000);
        w.s.laws.put(Law.SERVICE, 2);
        assertEquals(Refusal.NONE, w.realm.recruit(w.s, ME, Corps.Kind.INFANTRY, 60, w.env()));
        assertEquals(Refusal.NONE, w.realm.recruit(w.s, ME, Corps.Kind.CAVALRY, 20, w.env()));
        assertEquals(Refusal.NONE, w.realm.recruit(w.s, ME, Corps.Kind.SIEGE, 10, w.env()));
        run(w, 20);
        assertEquals(Refusal.NONE, w.realm.war(w.s, ME, "port", War.Aim.LAND, w.day));
        War war = w.realm.wars.getLast();
        StringBuilder log = new StringBuilder();
        int days = 0;
        while (war.open() && days < 60) {
            List<Sector> goals = Atlas.of(w.realm, "port").stream().filter(s -> s.held == null).toList();
            for (Corps c : List.copyOf(Warfare.army(w.realm, me(w)))) if (!c.moving() && !goals.isEmpty()) {
                Sector to = goals.stream().min(java.util.Comparator.comparingInt(s -> (s.core ? 50 : 0) + s.distance(c.x, c.z))).orElseThrow();
                w.realm.march(w.s, ME, c.id, to.x, to.z);
            }
            if (!war.offers.containsKey(me(w)) && Warfare.gains(w.realm, war, me(w)) >= 6) w.realm.peace(w.s, ME, war.id, War.Peace.LAND, w.env());
            run(w, 1);
            days++;
            if (days % 4 == 0) log.append(days).append(": ").append(Warfare.score(w.realm, war, me(w))).append('/').append(Warfare.men(w.realm, me(w))).append('/').append(Warfare.men(w.realm, "port")).append("  ");
        }
        System.out.println("VOJNA dobytie za " + days + " dní, mier " + war.result + ", bitky " + war.log.size() + ", " + log + " provincie " + w.s.provinces.stream().map(p -> p.name + " " + p.loyalty).toList() + " nálada " + w.s.mood);
        assertFalse(war.open());
        assertEquals(War.Peace.LAND, war.result);
        assertEquals("@port", w.s.provinces.getFirst().name);
        assertTrue(sectors(w, me(w)) > 16 && sectors(w, "port") >= Atlas.CORE);
        assertTrue(w.realm.land.values().stream().allMatch(s -> s.held == null));
        assertNotNull(w.realm.at(0, 0));
    }

    /** Slabý štát bez vojska vojnu prehrá, ale srdce krajiny mu ostane. */
    @Test
    void weakStateSurvivesWithItsHeart() {
        World w = world(50_000);
        Warfare.start(w.realm, "high", me(w), War.Aim.LAND, w.day);
        War war = w.realm.wars.getLast();
        int days = 0;
        while (war.open() && days < 120) {
            run(w, 1);
            days++;
        }
        System.out.println("VOJNA bez obrany za " + days + " dní, mier " + war.result + " víťaz " + war.winner + ", ostalo " + sectors(w, me(w)) + " sektorov, nálada " + w.s.mood + " napätie " + w.s.unrest);
        assertFalse(war.open());
        assertTrue(sectors(w, me(w)) >= Atlas.CORE);
        assertEquals("high", war.winner);
    }

    /** Vyrovnaná vojna: štát s bežným vojskom sa ubráni. */
    @Test
    void defendedStateHolds() {
        World w = world(900_000);
        w.s.laws.put(Law.SERVICE, 1);
        w.realm.recruit(w.s, ME, Corps.Kind.INFANTRY, 40, w.env());
        run(w, 20);
        Warfare.start(w.realm, "high", me(w), War.Aim.LAND, w.day);
        War war = w.realm.wars.getLast();
        int days = 0;
        while (war.open() && days < 90) {
            run(w, 1);
            days++;
        }
        System.out.println("VOJNA s obranou za " + days + " dní, mier " + war.result + " víťaz " + war.winner + ", ostalo " + sectors(w, me(w)) + ", bitky " + war.log.stream().map(b -> b.day() - war.day + ":" + (b.winner().equals("high") ? "H" : "S") + b.lost() + "/" + b.foe()).toList());
        assertTrue(sectors(w, me(w)) >= 14);
    }
}
