package sk.realms.religion.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import sk.realms.economy.mind.Emotion;
import sk.realms.religion.core.Cult.Rank;
import sk.realms.religion.core.Cult.Refusal;

/** Pravidlá spoločné pre všetky kulty; vnútorný poriadok zakladateľa skúša InnerTest. */
class CultTest {
    private static String id(int i) { return new UUID(7, i).toString(); }

    /** Kult s pápežom a hotovou pivnicou. */
    private static Cult cult() {
        Cult c = Cult.of(God.NECROMANCER);
        assertEquals(Refusal.NONE, c.found(id(99), 10));
        c.site = new Cult.Site();
        c.site.built = 1;
        assertEquals(Refusal.NONE, c.join(id(1000), "Prvý veriaci", 10));
        return c;
    }

    private static Cult second() {
        Cult c = cult();
        c.take(id(20), "Prvý", Emotion.ANGER, 100, "", 0, 10);
        c.dawn(11);
        c.dawn(12);
        assertEquals(Refusal.NONE, c.claim(id(20), 12));
        c.grant(5_000, true, 12);
        c.site.built = 2;
        return c;
    }

    @Test
    void levelNeedsCryptAndClaimedPerson() {
        Cult c = Cult.of(God.NECROMANCER);
        assertEquals(Refusal.NO_POPE, c.ready());
        c.found(id(99), 10);
        assertEquals(1, c.level);
        assertEquals(Refusal.NO_CRYPT, c.ready());
        c.site = new Cult.Site();
        assertEquals(Refusal.BUILDING, c.ready());
        c.site.built = 1;
        assertEquals(Refusal.FEW, c.ready());
        c.join(id(1000), "Prvý veriaci", 10);
        assertEquals(Refusal.NO_DEED, c.ready());
        assertEquals(2, second().level);
        assertEquals(Refusal.NO_DEED, full(second(), 7).ready());
        assertEquals(Refusal.MAX, full(5).ready());
    }

    private static Cult full(Cult c, int people) {
        for (int i = 1; c.members.size() < people; i++) c.join(id(i), "Č" + i, 12 + i);
        return c;
    }

    /** Kult na 3. úrovni s plným počtom ľudí, ešte bez obchodu v meste. */
    private static Cult third() {
        Cult c = full(second(), 7);
        c.taken = 3;
        assertEquals(Refusal.NONE, c.ready());
        c.grant(20_000, true, 40);
        c.site.built = 3;
        return full(c, 20);
    }

    @Test
    void priestBecomesBishopAndTownSeatOpensThirdOrder() {
        Cult c = third();
        assertEquals(1, c.count(Rank.BISHOP));
        assertEquals(2, c.count(Rank.PRIEST));
        assertEquals(4, c.count(Rank.FANATIC));
        assertEquals(12, c.count(Rank.BELIEVER));
        assertEquals(id(1), c.members.get(1).id);
        assertEquals(2, c.hands());
        c.city = new Cult.Site();
        assertEquals(2, c.hands());
        c.city.built = 1;
        assertEquals(3, c.hands());
        // Keď biskup zomrie, nastúpi po ňom kňaz a kult hľadá nového kňaza.
        c.lost(id(1), 41);
        assertEquals(1, c.count(Rank.BISHOP));
        assertEquals(Rank.PRIEST, c.vacancy());
        assertEquals(3, c.hands());
        assertEquals(4, c.slots());
    }

    @Test
    void noBishopBelowThirdLevel() {
        Cult c = full(second(), 7);
        Cult.Member priest = c.members.stream().filter(m -> m.rank == Rank.PRIEST).findFirst().orElseThrow();
        assertEquals(Refusal.MAX, c.promote(priest.id));
        assertEquals(0, c.count(Rank.BISHOP));
    }

    @Test
    void knownSecretHalvesTheOrder() {
        Cult c = third();
        int full = c.length(Cult.Task.FAVOUR);
        assertEquals(full, c.length(Cult.Task.FAVOUR, id(500)));
        c.learn(id(500));
        assertEquals(Math.ceilDiv(full, 2), c.length(Cult.Task.FAVOUR, id(500)));
        assertFalse(full(second(), 7).knows(id(500)));
    }

    @Test
    void priceIsHigherOfSumAndShare() {
        assertEquals(5_000, Cult.price(2, 40_000, x -> x));
        assertEquals(50_000, Cult.price(2, 1_000_000, x -> x));
        assertEquals(5_000, Cult.price(2, -300, x -> x));
    }

    @Test
    void strongerFeelingRipensSoonerAndNothingIsRandom() {
        Cult c = cult();
        assertTrue(c.prepare(80, 50) < c.prepare(20, 50));
        assertTrue(c.prepare(40, 90) > c.prepare(40, 10));
        c.take(id(1), "A", Emotion.ENVY, 60, "", 50, 10);
        int days = c.subject(id(1)).days;
        for (int d = 1; d < days; d++) c.dawn(10 + d);
        assertFalse(c.subject(id(1)).ripe());
        assertEquals(Refusal.NOT_READY, c.claim(id(1), 10 + days));
        assertEquals(1, c.dawn(10 + days).ripe.size());
    }

    @Test
    void newspaperSpeedsUpOnlyItsOwnFeeling() {
        Cult c = cult();
        c.printed(Emotion.ANGER, 2, 60, 10);
        assertEquals(60, c.press(Emotion.ANGER, 11));
        assertEquals(0, c.press(Emotion.ENVY, 11));
        assertEquals(0, c.press(Emotion.ANGER, 12));
    }

    @Test
    void withoutMoneyItFadesButNeverFalls() {
        Cult c = second();
        for (int i = 1; i <= 5; i++) assertEquals(Refusal.NONE, c.join(id(i), "Č" + i, 12));
        assertNull(c.vacancy());
        for (long d = 13; d < 12 + Cult.GRACE; d++) assertFalse(c.dawn(d).faded);
        assertTrue(c.dawn(12 + Cult.GRACE).faded);
        assertEquals(90, c.influence);
        for (long d = 13 + Cult.GRACE; d < 400; d++) c.dawn(d);
        assertEquals(Cult.FLOOR, c.influence);
        assertEquals(2, c.level);
        assertFalse(c.pope().silent);
        assertEquals(6, c.members.stream().filter(m -> m.silent).count());
        c.grant(1_000, false, 400);
        assertEquals(100, c.influence);
        assertTrue(c.members.stream().noneMatch(m -> m.silent));
    }

    @Test
    void ranksFillFromTheTopAndPopeNeverDies() {
        Cult c = second();
        for (int i = 1; i <= 5; i++) c.join(id(i), "Č" + i, 12);
        assertEquals(1, c.count(Rank.PRIEST));
        assertEquals(2, c.count(Rank.FANATIC));
        assertEquals(3, c.count(Rank.BELIEVER));
        assertEquals(Refusal.FULL, c.join(id(9), "Navyše", 12));
        assertEquals(Refusal.NONE, c.promote(id(5)));
        assertEquals(Rank.FANATIC, c.member(id(5)).rank);
        assertEquals(2, c.count(Rank.FANATIC));
        c.lost(Cult.popeId(4), 13);
        assertEquals(Cult.popeId(4), c.pope().id);
        c.lost(id(1), 13);
        assertEquals(Rank.PRIEST, c.vacancy());
    }

    @Test
    void usedPersonRestsForAMonth() {
        Cult c = second();
        assertNotNull(c.release(id(20), true, 12));
        assertEquals(Refusal.TIRED, c.take(id(20), "Prvý", Emotion.ANGER, 50, "", 50, 30));
        assertEquals(Refusal.NONE, c.take(id(20), "Prvý", Emotion.ANGER, 50, "", 50, 12 + Cult.REST));
    }

    @Test
    void oneOrderAtFirstLevelTwoAtSecond() {
        Cult c = cult();
        c.order(Cult.Task.CALM, id(30), "X", 500);
        assertEquals(Refusal.FULL, c.mayOrder(id(31)));
        assertEquals(0, c.dawn(11).finished.size());
        assertEquals(1, c.dawn(12).finished.size());
        Cult d = second();
        d.join(id(41), "Druhý", 14);
        d.order(Cult.Task.CALM, id(30), "X", 500);
        assertEquals(Refusal.ALREADY, d.mayOrder(id(30)));
        assertEquals(Refusal.NONE, d.mayOrder(id(31)));
    }

    @Test
    void popeSendsOthersAndWorkWaitsWithoutThem() {
        Cult c = Cult.of(God.NECROMANCER);
        c.found(id(99), 10);
        assertEquals(Refusal.HANDS, c.mayOrder(id(30)));
        c.join(id(1), "A", 10);
        assertEquals(Refusal.NONE, c.mayOrder(id(30)));
        c.order(Cult.Task.CALM, id(30), "X", 500);
        assertTrue(c.busy(id(1)));
        c.expel(id(1));
        for (int d = 11; d < 20; d++) assertEquals(0, c.dawn(d).finished.size());
        c.join(id(2), "B", 20);
        assertEquals(0, c.dawn(21).finished.size());
        assertEquals("B", c.orders.getFirst().doerName);
        assertEquals(1, c.dawn(22).finished.size());
    }

    @Test
    void fourGiftsPayOneGrantAndQuietPeopleGiveLess() {
        Cult c = second();
        c.join(id(41), "Druhý", 14);
        c.born = true;
        c.granted = c.gifted = 100;
        assertFalse(c.gift(106));
        assertTrue(c.gift(107));
        assertEquals(c.upkeep(x -> x), 4 * c.giftSum(x -> x));
        c.members.getLast().silent = true;
        assertEquals(c.upkeep(x -> x), 8 * c.giftSum(x -> x));
        c.influence = 50;
        assertEquals(c.upkeep(x -> x), 16 * c.giftSum(x -> x), 8);
        c.members.forEach(m -> m.silent = true);
        assertFalse(c.gift(107));
    }

    @Test
    void candlesOfChosenBurnOutAndNewestStay() {
        Cult c = second();
        c.candles.clear();
        for (int i = 0; i < 8; i++) {
            c.subjects.clear();
            c.take(id(50 + i), "V" + i, Emotion.ANGER, 50, "", 50, 100 + i);
            c.subjects.getFirst().ready = 100;
            assertEquals(Refusal.NONE, c.claim(id(50 + i), 100 + i));
        }
        assertEquals(Cult.CANDLES, c.candles.size());
        assertEquals("V7", c.candles.getFirst().name);
        c.dawn(104 + Cult.BURN);
        assertEquals(3, c.candles.size());
    }

    @Test
    void gatheringCostsInfluenceAndStopsAtFloor() {
        Cult c = cult();
        for (int i = 0; i < 5; i++) {
            assertEquals(Refusal.NONE, c.mayGather(20 + 7 * i));
            c.gather(20 + 7 * i);
            assertEquals(90 - 10 * i, c.influence);
            assertEquals(Refusal.GATHERED, c.mayGather(26 + 7 * i));
        }
        assertEquals(Refusal.WEAK, c.mayGather(100));
    }

    @Test
    void confessionsGoAroundEveryone() {
        Cult c = cult();
        java.util.List<String> all = java.util.List.of("a", "b", "c");
        assertEquals("a", c.confess(all));
        assertEquals("b", c.confess(all));
        assertEquals("c", c.confess(all));
        assertEquals("a", c.confess(all));
        assertNull(c.confess(java.util.List.of()));
    }

    @Test
    void riteOnceAWeekAndSurvivesSaving() {
        Cult c = cult();
        c.take(id(1), "A", Emotion.ENVY, 20, "", 50, 10);
        assertEquals(Refusal.NONE, c.rite(20));
        assertEquals(15, c.subject(id(1)).ready);
        assertEquals(Refusal.EARLY, c.rite(26));
        Cult back = new Gson().fromJson(new Gson().toJson(c), Cult.class).sane();
        assertEquals(15, back.subject(id(1)).ready);
        assertEquals(Cult.popeName(4), back.pope().name);
    }

    /** Plný kult na danej úrovni bez krypty. */
    private static Cult full(int level) {
        Cult c = Cult.of(God.NECROMANCER);
        c.found("god", 0);
        c.level = level;
        for (int i = 0; c.vacancy() != null; i++) c.join("m" + i, "M" + i, i);
        return c;
    }

    @Test
    void highRanksRiseFromBelowAndRefill() {
        Cult c = full(5);
        assertEquals(28, c.members.size());
        for (Rank r : new Rank[]{Rank.ARCHCARDINAL, Rank.CARDINAL, Rank.BISHOP}) assertEquals(1, c.count(r), r.name());
        assertEquals(3, c.count(Rank.PRIEST));
        String cardinal = c.members.get(2).id;
        c.lost(c.members.get(1).id, 40);
        assertEquals(cardinal, c.members.get(1).id);
        for (Rank r : new Rank[]{Rank.ARCHCARDINAL, Rank.CARDINAL, Rank.BISHOP}) assertEquals(1, c.count(r), r.name());
        assertEquals(Rank.PRIEST, c.vacancy());
    }

    @Test
    void cardinalHoldsOnePowerForAWeek() {
        Cult c = full(4);
        long gift = c.giftSum(x -> x), quiet = c.quiet(0);
        int days = c.length(Cult.Task.FAVOUR, "x", true);
        assertEquals(Cult.Refusal.NONE, c.wield(Cult.Power.MONEY, 0));
        assertEquals(gift * 3 / 2, c.giftSum(x -> x));
        assertEquals(Cult.Refusal.WAIT, c.wield(Cult.Power.LAW, 6));
        assertEquals(Cult.Refusal.NONE, c.wield(Cult.Power.LAW, 7));
        assertEquals(gift, c.giftSum(x -> x));
        assertEquals(quiet + 14, c.quiet(0));
        c.wield(Cult.Power.POLITICS, 14);
        assertEquals((days + 1) / 2, c.length(Cult.Task.FAVOUR, "x", true));
        assertEquals(days, c.length(Cult.Task.FAVOUR, "x", false));
        assertEquals(0, c.wide());
        assertEquals(Cult.WIDE, full(5).wide());
        assertEquals(Cult.Refusal.NO_CARDINAL, full(3).wield(Cult.Power.LAW, 0));
    }

    @Test
    void necromancerReapsSoulsAndPledgeOutlivesTheVisit() {
        Cult c = Cult.of(God.NECROMANCER);
        assertEquals(4, c.seat);
        assertEquals(6, c.pledge("a", "A", 20));
        assertEquals(9, c.pledge("b", "B", 95));
        assertEquals(Cult.FUNERAL + 12, c.funeral(12));
        assertEquals(3, c.console(12));
        assertEquals(Cult.FLOCK, c.console(400));
        assertEquals(6 + 9 + 20 + 3 + 10, c.souls);
        assertEquals(java.util.Set.of("a", "b"), c.pledged.keySet());
        for (God g : God.values()) assertEquals(4, g.tasks.size(), g.name());
    }
}
