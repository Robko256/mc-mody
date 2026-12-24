package sk.realms.civilization.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.core.Budget;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.LifeEvent;
import sk.realms.civilization.core.Parcel;
import sk.realms.civilization.core.Purses;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Stock;
import sk.realms.civilization.net.CivSnapshot;
import sk.realms.civilization.net.MoneySnapshot;
import sk.realms.economy.config.NpcConfig;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.MarketRules;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.world.EconomySavedData;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.MarketService;
import sk.realms.economy.world.NpcService;

/** Peniaze osady na serveri: účet, denná dávka, obchod s mestským trhom, parcely a firmy. Peniaze vedie výlučne Economy. */
public final class MoneyService {
    /** Koľko kusov za deň vybaví jeden bežne zručný obchodník. */
    public static final int LOAD = 96;
    /** Prebytok sa nepredá pod 60 % a chýbajúce sa nekúpi nad 150 % bežnej ceny. */
    static final int LOWEST = 60, HIGHEST = 150;
    /** Koľko dní mzdy si ľudia nechajú bokom, kým začnú míňať na trhu. */
    static final int RESERVE_DAYS = 5;

    private MoneyService() {
    }

    // ------------------------------------------------------------------ účet

    private static Ledger ledger(MinecraftServer server) { return EconomyService.state(server).ledger(); }

    /** Bežná denná mzda mesta; mzdy osady sú jej podielom. */
    public static long cityWage(MinecraftServer server) { return Math.max(1, Math.round(NpcService.city(server).baseWage(NpcConfig.rules()))); }

    public static Purses.Bank bank(MinecraftServer server) { return bank(server, CivilizationService.day(server)); }

    private static Purses.Bank bank(MinecraftServer server, long day) {
        return new Purses.Bank(ledger(server), cityWage(server), day, CivilizationService.time(server));
    }

    public static long balance(MinecraftServer server, Settlement s) { return ledger(server).balance(Purses.treasury(s)); }

    private static void dirty(MinecraftServer server) {
        EconomySavedData.get(server).setDirty();
        CivilizationService.dirty(server);
    }

    public static void open(MinecraftServer server, Settlement s) {
        Purses.open(bank(server), s);
        // Prvá výplata je až na ďalší deň.
        if (s.budget().lastDay < 0) s.budget().lastDay = CivilizationService.day(server);
        dirty(server);
    }

    /** Vklad vlastníka do pokladnice (kladná suma) alebo výber z nej. Vráti dôvod odmietnutia, alebo prázdny text. */
    public static String move(ServerPlayer player, Settlement s, long amount) {
        MinecraftServer server = player.level().getServer();
        if (!s.budget().open || amount == 0) return "realms_civilization.money.no_account";
        Account own = EconomyService.account(player);
        boolean in = amount > 0;
        long sum = Math.abs(amount), day = CivilizationService.day(server);
        var tx = ledger(server).transfer(TxType.TRANSFER, in ? own.id() : Purses.treasury(s), in ? Purses.treasury(s) : own.id(), sum, "realms_civilization.tx.treasury", null, day, CivilizationService.time(server));
        if (!tx.ok()) return in ? "realms_civilization.money.player_short" : "realms_civilization.money.treasury_short";
        s.budget().book(day, in ? Budget.Flow.DEPOSIT : Budget.Flow.WITHDRAWAL, sum);
        dirty(server);
        return "";
    }

    // ------------------------------------------------------------------ denná dávka

    static void day(ServerLevel level, Settlement s, long day) {
        Budget b = s.budget();
        if (!b.open || b.lastDay >= day) return;
        MinecraftServer server = level.getServer();
        CivilizationState state = CivilizationService.state(server);
        List<Citizen> people = state.citizensOf(s);
        List<Site> sites = state.sitesOf(s.id());
        Purses.Bank bank = bank(server, day);
        Purses.open(bank, s);
        for (Citizen c : people) c.treated = false;
        int hands = hands(sites, people);
        sell(server, s, hands, day);
        Map<UUID, String> employer = new HashMap<>();
        List<Purses.Home> homes = new ArrayList<>();
        for (Site x : sites) {
            if (!x.done() || x.kind() == null) continue;
            if (!x.workplace().company.isEmpty()) {
                Company co = company(server, s, x.workplace().company);
                if (co == null) x.workplace().company = "";
                else employer.put(x.id(), co.accountId());
            }
            if (x.kind().home()) homes.add(new Purses.Home(x.id(), Blueprint.get(x.plan()).beds()));
        }
        b.deeds.keySet().removeIf(id -> state.site(id) == null);
        int owned = b.deeds.size();
        Purses.day(bank, s, people, employer, homes);
        if (b.deeds.size() > owned) for (Budget.Deed d : b.deeds.values()) if (d.day() == day) CivilizationService.tell(server, s, Component.translatable("realms_civilization.home.bought", d.name(), d.price()));
        leases(server, s, day);
        buy(server, s, hands, day);
        shop(server, s, people, hands, day);
        b.day(day).balance = balance(server, s);
        payday(s, sites, people);
        dirty(server);
    }

    /** Výplata pri pokladnici: pár ľudí si po ňu príde, ostatní ju dostanú v práci. */
    private static void payday(Settlement s, List<Site> sites, List<Citizen> people) {
        List<UUID> who = people.stream().filter(c -> c.paid > 0 && c.sick == 0).limit(10).map(Citizen::id).toList();
        if (who.isEmpty() || !s.gatherings.isEmpty()) return;
        BlockPos at = s.hall();
        for (Site x : sites) if (x.done() && x.kind() == Blueprint.Kind.TREASURY) at = x.desk();
        s.gatherings.add(new Settlement.Gathering(LifeEvent.Kind.PAYDAY, who, at, 60));
    }

    // ------------------------------------------------------------------ obchod s mestom

    /** Koľko kusov dnes obchodníci tržníc vybavia. */
    public static int hands(List<Site> sites, List<Citizen> people) {
        int sum = 0;
        for (Site x : sites) if (x.working() && x.kind() == Blueprint.Kind.MARKET) for (Citizen c : people) if (x.id().equals(c.work())) sum += LOAD * c.output() / 100;
        return sum;
    }

    private static String owner(Settlement s) { return Purses.treasury(s); }

    private static ItemStackTemplate item(String good) {
        Item i = BuiltInRegistries.ITEM.getValue(Identifier.parse(good));
        return new ItemStackTemplate(i);
    }

    private static CityMarket.Ctx market(MinecraftServer server, long day) {
        return EconomyService.state(server).marketCtx(MarketService.rules(), day, CivilizationService.time(server));
    }

    /** Predá prebytky nad určenú zásobu. Čo trh nevezme, ostane v sklade. */
    private static void sell(MinecraftServer server, Settlement s, int hands, long day) {
        CityMarket market = EconomyService.state(server).market();
        CityMarket.Ctx c = market(server, day);
        for (var e : List.copyOf(s.budget().deals.entrySet())) {
            Budget.Deal d = e.getValue().done(0, 0);
            MarketGood g = c.rules().good(e.getKey());
            if (g != null && d.trade().sells() && hands > 0) {
                ItemStackTemplate item = item(g.id());
                long many = Math.min(hands, s.stock().count(item) - d.keep());
                if (many > 0) {
                    market.addToWarehouse(owner(s), g.id(), many);
                    CityMarket.Result r = market.sellNow(c, owner(s), Purses.treasury(s), g.id(), many, g.basePrice() * LOWEST / 100);
                    long sold = r.ok() ? r.units() : 0;
                    market.takeFromWarehouse(owner(s), g.id(), many - sold);
                    s.stock().take(item, sold, Stock.Reason.SOLD, day);
                    if (r.ok()) s.budget().book(day, Budget.Flow.SALES, r.amount());
                    hands -= (int) sold;
                    d = d.done((int) sold, r.ok() ? r.amount() : 0);
                }
            }
            s.budget().deals.put(e.getKey(), d);
        }
    }

    /** Dokúpi, čo chýba do určenej zásoby, najviac za polovicu peňazí v pokladnici. */
    private static void buy(MinecraftServer server, Settlement s, int hands, long day) {
        CityMarket market = EconomyService.state(server).market();
        CityMarket.Ctx c = market(server, day);
        long budget = balance(server, s) / 2;
        for (var e : List.copyOf(s.budget().deals.entrySet())) {
            Budget.Deal d = e.getValue();
            MarketGood g = c.rules().good(e.getKey());
            if (g == null || !d.trade().buys() || hands <= 0 || budget <= 0) continue;
            ItemStackTemplate item = item(g.id());
            long want = Math.min(Math.min(hands, d.keep() - s.stock().count(item)), s.stock().room(item.create(), CivilizationService.capacity(s)));
            long[] got = purchase(market, c, owner(s), Purses.treasury(s), g, want, budget);
            if (got[0] <= 0) continue;
            s.stock().add(item, got[0], Stock.Reason.BOUGHT, day);
            s.budget().book(day, Budget.Flow.PURCHASES, got[1]);
            s.budget().deals.put(e.getKey(), d.done((int) got[0], -got[1]));
            budget -= got[1];
        }
    }

    /** Kúpi najviac {@code want} kusov za najviac {@code money}; tovar vydá zo skladu trhu. Vráti kusy a sumu. */
    private static long[] purchase(CityMarket market, CityMarket.Ctx c, String owner, String account, MarketGood g, long want, long money) {
        while (want > 0 && market.quoteBuy(g.id(), want, c.rules()).amount() > money) want = want * 3 / 4;
        // Ponuky hráčov môžu byť drahšie než cenník mesta: limit ceny drží nákup pod sumou, ktorú smie minúť.
        long limit = want <= 0 ? 0 : Math.min(g.basePrice() * HIGHEST / 100, money * 100 / want);
        if (want <= 0 || limit <= 0) return new long[2];
        CityMarket.Result r = market.buyNow(c, owner, account, g.id(), want, limit);
        if (!r.ok()) return new long[2];
        return new long[]{market.takeFromWarehouse(owner, g.id(), r.units()), r.amount()};
    }

    /** Nákup vopred za tajnú informáciu: kým dohoda o cene začne platiť, osada si tovar vezme do skladu. */
    static String ahead(MinecraftServer server, Settlement s, String good, int units) {
        long day = CivilizationService.day(server);
        CityMarket.Ctx c = market(server, day);
        MarketGood g = c.rules().good(good);
        if (g == null) return "realms_civilization.den.gone";
        ItemStackTemplate item = item(good);
        long[] got = purchase(EconomyService.state(server).market(), c, owner(s), Purses.treasury(s), g, Math.min(units, s.stock().room(item.create(), CivilizationService.capacity(s))), balance(server, s) / 2);
        if (got[0] <= 0) return "realms_civilization.den.short";
        s.stock().add(item, got[0], Stock.Reason.BOUGHT, day);
        s.budget().book(day, Budget.Flow.PURCHASES, got[1]);
        dirty(server);
        return "";
    }

    /** Ľudia s úsporami si v tržnici kúpia veci do domácnosti: peniaze sa vracajú do mesta, tovar sa spotrebuje. */
    private static void shop(MinecraftServer server, Settlement s, List<Citizen> people, int hands, long day) {
        Budget b = s.budget();
        long wage = b.wage(cityWage(server)), reserve = wage * RESERVE_DAYS;
        if (hands <= 0 || wage <= 0) return;
        Map<Citizen, Long> wishes = new LinkedHashMap<>();
        long pot = 0;
        for (Citizen c : people) {
            // Kto šetrí na dom, míňa menej.
            boolean saving = b.sellHomes && c.homeSite != null && !b.deeds.containsKey(c.homeSite);
            long wish = Math.min(wage, (c.purse() - reserve) * (saving ? 10 : 40) / 100);
            if (wish <= 0) continue;
            wishes.put(c, wish);
            pot += wish;
        }
        if (pot <= 0) return;
        CityMarket market = EconomyService.state(server).market();
        CityMarket.Ctx c = market(server, day);
        List<MarketGood> goods = c.rules().goods().stream().filter(g -> g.category() == MarketGood.Category.CRAFT).toList();
        long spent = 0;
        for (int i = 0; i < Math.min(3, goods.size()) && spent < pot; i++) {
            MarketGood g = goods.get((int) Math.floorMod(day + i, (long) goods.size()));
            spent += purchase(market, c, Purses.people(s), Purses.people(s), g, Math.min(hands, Math.max(2, g.dailyConsumption() / 2)), pot - spent)[1];
        }
        Purses.spent(wishes, spent);
    }

    /** Obchoduje mestský trh s týmto tovarom? */
    public static boolean tradable(String good) { return MarketService.rules().good(good) != null; }

    /** Prehľad peňazí osady pre obrazovku. */
    public static MoneySnapshot snapshot(ServerPlayer player, Settlement s, List<Site> sites, List<Citizen> people, long cityWage) {
        MinecraftServer server = player.level().getServer();
        Budget b = s.budget();
        List<Integer> rates = new ArrayList<>(), pay = new ArrayList<>();
        for (Budget.Rate r : Budget.Rate.values()) rates.add(b.rate(r));
        for (Job j : Job.values()) pay.add(b.pay(j));
        long need = 0;
        int unpaid = 0;
        for (Citizen c : people) {
            if (c.child()) continue;
            need += c.job() == Job.NONE ? b.support(cityWage) : b.wage(cityWage, c);
            if (b.open && c.paid >= 0 && c.paid < 100) unpaid++;
        }
        List<MoneySnapshot.DayLine> days = b.days.stream().map(d -> new MoneySnapshot.DayLine(d.day, java.util.Arrays.stream(Budget.Flow.values()).map(d::of).toList(), d.balance)).toList();
        List<MoneySnapshot.DealLine> deals = new ArrayList<>();
        for (MarketGood g : MarketService.rules().goods()) {
            Budget.Deal d = b.deal(g.id());
            long[] price = price(server, g.id());
            deals.add(new MoneySnapshot.DealLine(g.id(), d.trade().ordinal(), d.keep(), s.stock().count(item(g.id())), price[0], price[1], d.units(), d.money()));
        }
        return new MoneySnapshot(b.open, b.open ? balance(server, s) : 0, ledger(server).balance(EconomyService.account(player).id()), cityWage, b.open ? ledger(server).balance(Purses.people(s)) : 0, need, unpaid,
                hands(sites, people), b.sellHomes, rates, pay, days, deals,
                b.deeds.entrySet().stream().map(e -> new MoneySnapshot.DeedLine(e.getKey(), e.getValue().name(), e.getValue().price())).toList(),
                b.parcels.stream().map(p -> new MoneySnapshot.ParcelLine(p.id, p.x0, p.z0, p.x1, p.z1, p.lease, p.price, p.holder == null ? CivSnapshot.NONE : p.holder, p.holderName, p.owes)).toList(),
                companies(server, s).stream().map(c -> new MoneySnapshot.CompanyLine(c.id(), c.name())).toList());
    }

    /** Cena kusu v stotinách: koľko mesto dnes dá a koľko pýta. */
    public static long[] price(MinecraftServer server, String good) {
        MarketRules r = MarketService.rules();
        CityMarket m = EconomyService.state(server).market();
        return new long[]{m.bid(good, r), m.ask(good, r)};
    }

    // ------------------------------------------------------------------ parcely

    /** Dôvod, prečo sa parcela nedá vytýčiť, alebo prázdny text. */
    public static String parcelProblem(CivilizationState state, Settlement s, Parcel p) {
        long w = (long) p.x1 - p.x0 + 1, d = (long) p.z1 - p.z0 + 1;
        if (w < Parcel.MIN || d < Parcel.MIN) return "realms_civilization.parcel.small";
        if (w > Parcel.MAX || d > Parcel.MAX) return "realms_civilization.parcel.big";
        if (!s.contains(new BlockPos(p.x0, 0, p.z0)) || !s.contains(new BlockPos(p.x1, 0, p.z1))) return "realms_civilization.land.outside";
        if (s.budget().parcels.size() >= Parcel.MAX_COUNT) return "realms_civilization.parcel.many";
        if (p.price < 1 || p.price > Parcel.MAX_PRICE) return "realms_civilization.parcel.price";
        for (Parcel o : s.budget().parcels) if (o.overlaps(p.x0, p.z0, p.x1, p.z1)) return "realms_civilization.parcel.overlap";
        for (Site x : state.sitesOf(s.id())) {
            var b = x.box();
            if (b != null && p.overlaps(b.minX(), b.minZ(), b.maxX(), b.maxZ())) return "realms_civilization.parcel.building";
            for (var z : x.workplace().zones) if (z.overlaps(p.x0, p.z0, p.x1, p.z1)) return "realms_civilization.parcel.field";
        }
        for (var r : s.roads()) for (BlockPos o : r.line) if (p.contains(o.getX(), o.getZ())) return "realms_civilization.parcel.road";
        return "";
    }

    /** Hráč kúpi alebo prenajme parcelu; pri prenájme hneď zaplatí prvý deň. */
    public static String take(ServerPlayer player, Settlement s, UUID id) {
        Parcel p = s.budget().parcel(id);
        if (p == null || p.holder != null) return "realms_civilization.parcel.taken";
        if (!s.budget().open) return "realms_civilization.money.no_account";
        MinecraftServer server = player.level().getServer();
        long day = CivilizationService.day(server);
        if (!ledger(server).transfer(TxType.TRANSFER, EconomyService.account(player).id(), Purses.treasury(s), p.price, "realms_civilization.tx.parcel", null, day, CivilizationService.time(server)).ok())
            return "realms_civilization.money.player_short";
        p.holder = player.getUUID();
        p.holderName = player.getGameProfile().name();
        p.owes = 0;
        s.budget().book(day, Budget.Flow.PARCELS, p.price);
        CivilizationService.tell(server, s, Component.translatable(p.lease ? "realms_civilization.parcel.leased" : "realms_civilization.parcel.sold", p.holderName, p.price));
        dirty(server);
        return "";
    }

    /** Držiteľ sa parcely vzdá; stavby na nej ostanú. */
    public static boolean leave(ServerPlayer player, Settlement s, UUID id) {
        Parcel p = s.budget().parcel(id);
        if (p == null || !player.getUUID().equals(p.holder)) return false;
        p.holder = null;
        p.holderName = "";
        dirty(player.level().getServer());
        return true;
    }

    /** Denný nájom parciel; po troch nezaplatených dňoch nájom zaniká. */
    private static void leases(MinecraftServer server, Settlement s, long day) {
        for (Parcel p : s.budget().parcels) {
            if (!p.lease || p.holder == null) continue;
            if (ledger(server).transfer(TxType.TRANSFER, Ledger.playerAccountId(p.holder), Purses.treasury(s), p.price, "realms_civilization.tx.parcel", "civ:" + p.id + ":" + day, day, CivilizationService.time(server)).ok()) {
                p.owes = 0;
                s.budget().book(day, Budget.Flow.PARCELS, p.price);
            } else if (++p.owes >= Parcel.GRACE) {
                CivilizationService.tell(server, s, Component.translatable("realms_civilization.parcel.ended", p.holderName));
                p.holder = null;
                p.holderName = "";
                p.owes = 0;
            }
        }
    }

    /** Smie hráč stavať a búrať na tomto mieste? Obsadená parcela patrí svojmu držiteľovi, aj voči vlastníkovi osady. */
    public static boolean mayBuild(ServerPlayer player, BlockPos pos) {
        if (player.level().dimension() != Level.OVERWORLD) return true;
        Settlement s = CivilizationService.state(player.level().getServer()).at(pos).orElse(null);
        Parcel p = s == null ? null : s.budget().parcelAt(pos.getX(), pos.getZ());
        return p == null || p.holder == null || p.holder.equals(player.getUUID())
                || player.isCreative() && player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
    }

    // ------------------------------------------------------------------ firmy

    /** Činné firmy vlastníka osady, ktorým môže zveriť pracovisko. */
    public static List<Company> companies(MinecraftServer server, Settlement s) {
        return EconomyService.state(server).companies().ownedBy(OwnerKind.PLAYER, s.owner().toString()).stream().filter(Company::active).toList();
    }

    public static Company company(MinecraftServer server, Settlement s, String id) {
        for (Company c : companies(server, s)) if (c.id().equals(id)) return c;
        return null;
    }

    // ------------------------------------------------------------------ ľudia prichádzajú a odchádzajú

    /** Účet mestských domácností, odkiaľ prisťahovalci prichádzajú a kam sa ľudia vracajú. */
    private static String town(MinecraftServer server) {
        var groups = NpcService.city(server).groups();
        return groups.isEmpty() ? "" : groups.getFirst().accountId();
    }

    /** Človek už v osade nie je; musí sa volať, kým jeho záznam ešte existuje. */
    static void gone(MinecraftServer server, Settlement s, Citizen c, boolean died) {
        if (!s.budget().open) return;
        List<Citizen> living = new ArrayList<>(CivilizationService.state(server).citizensOf(s));
        living.remove(c);
        Purses.settle(bank(server), s, c, living, died ? null : town(server));
        dirty(server);
    }

    /** Rodina sa sťahuje aj s úsporami. {@code false} = kniha prevod odmietla a nič sa nezmenilo. */
    static boolean moved(MinecraftServer server, Settlement from, Settlement to, List<Citizen> family) {
        if (!from.budget().open) return true;
        if (!to.budget().open) open(server, to);
        Purses.Bank b = bank(server);
        List<Citizen> done = new ArrayList<>();
        for (Citizen c : family) {
            if (!Purses.carry(b, from, to, c)) {
                for (Citizen back : done) Purses.carry(b, to, from, back);
                return false;
            }
            done.add(c);
        }
        dirty(server);
        return true;
    }

    /** Dotácia z hlavného sídla. */
    static void grant(MinecraftServer server, Settlement from, Settlement to, long amount, long day) {
        if (amount <= 0) return;
        if (!ledger(server).transfer(TxType.TRANSFER, Purses.treasury(from), Purses.treasury(to), amount, "realms_civilization.tx.subsidy", null, day, CivilizationService.time(server)).ok()) return;
        from.budget().book(day, Budget.Flow.GRANTS, amount);
        to.budget().book(day, Budget.Flow.SUBSIDY, amount);
        dirty(server);
    }

    static void arrived(MinecraftServer server, Settlement s, Citizen c) {
        if (!s.budget().open || c.child()) return;
        Purses.Bank b = bank(server);
        Purses.bring(b, s, c, town(server), s.budget().wage(b.cityWage()) * 3);
        dirty(server);
    }

    /** Zbúranie domu, ktorý patrí rodine, znamená jeho výkup. */
    public static String evict(MinecraftServer server, Settlement s, Site x) {
        Budget.Deed d = s.budget().deeds.get(x.id());
        if (d == null) return "";
        if (!Purses.buyBack(bank(server), s, CivilizationService.state(server).citizen(d.owner()), x.id())) return "realms_civilization.home.buyback";
        dirty(server);
        return "";
    }

    /**
     * Opitému hráčovi niekto z osady vytiahne z vrecka bankovky, najviac pätinu hotovosti. Bankovky zaniknú a suma
     * pribudne na účte ľudí, takže peňazí je rovnako.
     */
    public static long rob(ServerPlayer player, Settlement s) {
        if (!s.budget().open) return 0;
        MinecraftServer server = player.level().getServer();
        List<Citizen> adults = CivilizationService.state(server).citizensOf(s).stream().filter(c -> !c.child()).toList();
        long cash = 0;
        for (ItemStack st : player.getInventory().getNonEquipmentItems()) cash += EconomyService.cashValue(st);
        long most = cash / 5, taken = 0;
        if (adults.isEmpty() || most <= 0) return 0;
        Map<ItemStack, Integer> notes = new java.util.IdentityHashMap<>();
        for (ItemStack st : player.getInventory().getNonEquipmentItems()) {
            long value = EconomyService.cashValue(st) / Math.max(1, st.getCount());
            if (value <= 0) continue;
            int n = (int) Math.min(st.getCount(), (most - taken) / value);
            if (n <= 0) continue;
            notes.put(st, n);
            taken += n * value;
        }
        if (taken <= 0 || !Purses.gain(bank(server), s, adults.get(player.getRandom().nextInt(adults.size())), Ledger.CASH, TxType.CASH_DEPOSIT, taken, "realms_civilization.tx.found")) return 0;
        notes.forEach(ItemStack::shrink);
        player.getInventory().setChanged();
        dirty(server);
        return taken;
    }
}
