package sk.realms.civilization.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;

/** Peniaze osady nad skutočnou knihou Economy: žiadne euro nevznikne, nestratí sa a nevyplatí sa dvakrát. */
class PursesTest {
    private static final long CITY = 240;
    private final Ledger ledger = new Ledger();
    private final Settlement s = new Settlement(new UUID(7, 7), "", new UUID(1, 1), "test", BlockPos.ZERO, 48, 0);

    PursesTest() {
        ledger.ensureSystemAccounts();
        for (String id : new String[]{"player", "town", "firm"}) ledger.openAccount(id, id.equals("town") ? AccountKind.HOUSEHOLD : AccountKind.PLAYER, id, id, 0);
        fund("town", 100_000);
    }

    private Purses.Bank bank(long day) { return new Purses.Bank(ledger, CITY, day, day * 24_000); }

    private void fund(String to, long amount) { assertTrue(ledger.transfer(TxType.NPC_SEED, Ledger.ISSUANCE, to, amount, "", null, 0, 0).ok()); }

    private Citizen person(int i, int age, Job job) {
        Citizen c = new Citizen(new UUID(5, i), s.id(), "Meno" + i, "Test", i % 2 == 0, i, age, 0, Role.SETTLER);
        c.years = age;
        c.setHome(new BlockPos(i, 64, 0));
        c.setJob(job);
        return c;
    }

    private List<Citizen> village() {
        List<Citizen> all = new ArrayList<>();
        for (int i = 0; i < 12; i++) all.add(person(i, 30, i < 9 ? Job.FARMER : Job.NONE));
        for (int i = 0; i < 4; i++) {
            Citizen kid = person(20 + i, 5, Job.NONE);
            kid.parents.add(all.get(i).id());
            all.add(kid);
        }
        all.get(0).partner = all.get(1).id();
        all.get(1).partner = all.get(0).id();
        return all;
    }

    private void check(List<Citizen> all) {
        long sum = 0;
        for (Citizen c : all) {
            assertTrue(c.purse >= 0, "Záporné úspory");
            sum += c.purse;
        }
        assertEquals(ledger.balance(Purses.people(s)), sum, "Podiely ľudí nesedia s účtom");
        assertEquals(0, ledger.checksum(), "Kniha nie je vyrovnaná");
    }

    @Test
    void weeksOfPayAndRentKeepEveryEuro() {
        List<Citizen> all = village();
        Purses.open(bank(0), s);
        fund(Purses.treasury(s), 50_000);
        long before = ledger.moneySupply();
        for (long day = 1; day <= 60; day++) {
            Purses.day(bank(day), s, all, Map.of(), List.of());
            check(all);
        }
        assertEquals(before, ledger.moneySupply());
        assertEquals(100, all.getFirst().paid, "Mzda sa má vyplatiť celá");
        assertTrue(all.get(5).purse > 0, "Pracujúci si nič neušetril");
        Budget.Day d = s.budget().days.getLast();
        assertTrue(d.of(Budget.Flow.WAGES) == 9 * 60 && d.of(Budget.Flow.SUPPORT) == 3 * 42 && d.of(Budget.Flow.RENT) > 0 && d.of(Budget.Flow.FOOD) > 0, "Rozpočet nesedí: " + d.sums);
    }

    @Test
    void sameDayPaysOnce() {
        List<Citizen> all = village();
        Purses.open(bank(0), s);
        fund(Purses.treasury(s), 5_000);
        Purses.day(bank(1), s, all, Map.of(), List.of());
        long left = ledger.balance(Purses.treasury(s));
        Purses.day(bank(1), s, all, Map.of(), List.of());
        // Starý záznam osady po páde servera: kniha platbu s rovnakým číslom druhýkrát neurobí.
        s.budget().lastDay = 0;
        long wages = s.budget().day(1).of(Budget.Flow.WAGES);
        Purses.day(bank(1), s, all, Map.of(), List.of());
        assertEquals(wages, s.budget().day(1).of(Budget.Flow.WAGES), "Mzda sa vyplatila dvakrát");
        assertTrue(ledger.balance(Purses.treasury(s)) >= left);
        check(all);
    }

    @Test
    void shortTreasuryPaysEqualShare() {
        List<Citizen> all = village();
        Purses.open(bank(0), s);
        fund(Purses.treasury(s), 270);
        Purses.day(bank(1), s, all, Map.of(), List.of());
        check(all);
        for (int i = 0; i < 9; i++) assertEquals(50, all.get(i).paid, "Všetci majú dostať polovicu");
        assertTrue(ledger.balance(Purses.treasury(s)) >= 0);
        Purses.day(bank(2), s, all, Map.of(), List.of());
        check(all);
    }

    @Test
    void companyPaysItsWorkers() {
        List<Citizen> all = village();
        UUID mill = new UUID(9, 9);
        for (int i = 0; i < 3; i++) all.get(i).setWork(mill);
        all.get(0).worked = all.get(1).worked = true;
        Purses.open(bank(0), s);
        fund(Purses.treasury(s), 5_000);
        fund("firm", 1_000);
        Purses.day(bank(1), s, all, Map.of(mill, "firm"), List.of());
        check(all);
        assertEquals(1_000 + 2 * 72 - 3 * 60, ledger.balance("firm"), "Firma má dostať 120 % za dvoch a zaplatiť troch");
        assertEquals(6 * 60, s.budget().day(1).of(Budget.Flow.WAGES));
    }

    @Test
    void homesAreBoughtInheritedAndBoughtBack() {
        List<Citizen> all = village();
        UUID house = new UUID(8, 8);
        for (int i = 0; i < 2; i++) all.get(i).homeSite = house;
        Purses.open(bank(0), s);
        fund(Purses.treasury(s), 5_000);
        s.budget().sellHomes = true;
        Citizen a = all.get(0), b = all.get(1);
        long price = s.budget().homePrice(CITY, 2);
        assertTrue(Purses.gain(bank(0), s, a, "town", TxType.TRANSFER, price + 100, "x"));
        Purses.day(bank(1), s, all, Map.of(), List.of(new Purses.Home(house, 2)));
        check(all);
        Budget.Deed d = s.budget().deeds.get(house);
        assertTrue(d != null && d.price() == price, "Rodina si dom nekúpila");
        Citizen owner = d.owner().equals(a.id()) ? a : b, other = owner == a ? b : a;
        long both = a.purse + b.purse;
        all.remove(owner);
        Purses.settle(bank(1), s, owner, all, null);
        check(all);
        assertEquals(both, other.purse, "Partner má zdediť všetko");
        assertEquals(other.id(), s.budget().deeds.get(house).owner());
        assertTrue(Purses.buyBack(bank(1), s, other, house));
        check(all);
        assertFalse(s.budget().deeds.containsKey(house));
    }

    @Test
    void leaversTakeMoneyAndHeirlessLeaveItToTown() {
        List<Citizen> all = village();
        Purses.open(bank(0), s);
        Citizen gone = all.get(5), dead = all.get(6);
        assertTrue(Purses.gain(bank(0), s, gone, "town", TxType.TRANSFER, 300, "x") && Purses.gain(bank(0), s, dead, "town", TxType.TRANSFER, 200, "x"));
        long town = ledger.balance("town");
        all.remove(gone);
        Purses.settle(bank(1), s, gone, all, "town");
        all.remove(dead);
        Purses.settle(bank(1), s, dead, all, null);
        check(all);
        assertEquals(town + 300, ledger.balance("town"));
        assertEquals(200, ledger.balance(Purses.treasury(s)));
    }

    @Test
    void budgetSurvivesSaving() {
        Budget b = s.budget();
        b.open = true;
        b.lastDay = 9;
        b.setRate(Budget.Rate.RENT, 45);
        b.setPay(Job.SMITH, 140);
        b.sellHomes = true;
        b.deals.put("minecraft:wheat", new Budget.Deal(Budget.Trade.BOTH, 200, 12, -40));
        b.deeds.put(new UUID(1, 2), new Budget.Deed(new UUID(3, 4), "Eva", 500, 3));
        Parcel p = new Parcel(new UUID(5, 6), 10, 20, 1, 2, true, 70);
        p.holder = new UUID(7, 8);
        p.holderName = "Sused";
        p.owes = 2;
        b.parcels.add(p);
        b.book(9, Budget.Flow.SALES, 77);
        var json = Budget.CODEC.encodeStart(JsonOps.INSTANCE, b).getOrThrow();
        Budget c = Budget.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(json, Budget.CODEC.encodeStart(JsonOps.INSTANCE, c).getOrThrow());
        assertTrue(c.open && c.rate(Budget.Rate.RENT) == 45 && c.pay(Job.SMITH) == 140 && c.parcelAt(5, 5).owes == 2 && c.day(9).of(Budget.Flow.SALES) == 77 && c.deal("minecraft:wheat").trade().sells());
    }

    @Test
    void spendingTakesExactlyWhatWasPaid() {
        List<Citizen> all = village();
        Purses.open(bank(0), s);
        Map<Citizen, Long> wishes = new HashMap<>();
        for (int i = 0; i < 3; i++) {
            Purses.gain(bank(0), s, all.get(i), "town", TxType.TRANSFER, 100, "x");
            wishes.put(all.get(i), 10L);
        }
        assertTrue(ledger.transfer(TxType.TRANSFER, Purses.people(s), "firm", 31, "", null, 1, 1).ok());
        Purses.spent(wishes, 31);
        check(all);
    }
}
