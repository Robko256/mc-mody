package sk.realms.civilization.dev;

import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.content.SubstanceItem;
import sk.realms.civilization.core.Admin;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Habits;
import sk.realms.civilization.core.House;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Lab;
import sk.realms.civilization.core.Purses;
import sk.realms.civilization.core.Ring;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Substance;
import sk.realms.civilization.menu.CivMenu;
import sk.realms.civilization.menu.Place;
import sk.realms.civilization.net.CivAction;
import sk.realms.civilization.net.CivSnapshot;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.MoneyService;
import sk.realms.civilization.world.PlayerHabits;
import sk.realms.civilization.world.RingService;

/** GameTesty podsvetia P3: várka, razia, peniaze, odvykačka, vojna, práva cudzieho hráča a záťaž. */
final class RingGameTests {
    private RingGameTests() {
    }

    static void add(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("civ_ring_batch", () -> WorkGameTests.loud(RingGameTests::batch));
        tests.register("civ_ring_raid", () -> WorkGameTests.loud(RingGameTests::raid));
        tests.register("civ_ring_money", () -> WorkGameTests.loud(RingGameTests::money));
        tests.register("civ_ring_rehab", () -> WorkGameTests.loud(RingGameTests::rehab));
        tests.register("civ_ring_children", () -> WorkGameTests.loud(RingGameTests::children));
        tests.register("civ_ring_war", () -> WorkGameTests.loud(RingGameTests::war));
        tests.register("civ_ring_save", () -> WorkGameTests.loud(RingGameTests::save));
        tests.register("civ_ring_rights", () -> WorkGameTests.loud(RingGameTests::rights));
        tests.register("civ_ring_player", () -> WorkGameTests.loud(RingGameTests::player));
        tests.register("civ_ring_thousand", () -> WorkGameTests.loud(RingGameTests::thousand));
    }

    // ------------------------------------------------------------------ pomocné

    private static final Lab.Lot GOODS = new Lab.Lot(Substance.MIST, Substance.Grade.CLEAN, 0, 0, 40);

    /** Osada s palácom, bylinkárňou a dvoma bylinkármi. */
    private static Settlement town(GameTestHelper h, UUID owner, int people) {
        Settlement s = DenGameTests.town(h, owner, people);
        Site x = WorkGameTests.place(h, s, Blueprint.Kind.HERBARY);
        for (int i = 10; i < 12; i++) {
            Citizen c = WorkGameTests.state(h).citizensOf(s).get(i);
            c.setJob(Job.HERBALIST);
            x.workplace().staff.add(c);
        }
        return s;
    }

    private static Site herbary(GameTestHelper h, Settlement s) { return RingService.herbary(WorkGameTests.state(h), s); }
    private static Lab lab(GameTestHelper h, Settlement s) { return herbary(h, s).workplace().lab(); }
    private static Site infirmary(GameTestHelper h, Settlement s) {
        Site x = WorkGameTests.place(h, s, Blueprint.Kind.INFIRMARY);
        Citizen c = WorkGameTests.state(h).citizensOf(s).get(14);
        c.setJob(Job.HEALER);
        c.setChosen(true);
        c.setWork(x.id());
        x.workplace().staff.add(c);
        s.careBeds = List.of(x.origin(), x.origin().above(), x.origin().above(2));
        return x;
    }

    private static long day(GameTestHelper h) { return CivilizationService.day(DenGameTests.server(h)); }

    // ------------------------------------------------------------------ testy

    /** Várka zje suroviny zo skladu raz, hotový tovar je raz v zázname a ako predmet už v ňom nie je; výbuch nezničí blok. */
    private static void batch(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, owner.getUUID(), 20);
        Lab l = lab(h, s);
        CivMenu m = new CivMenu(1, owner.getInventory(), s.id(), Place.LAB, null);
        h.assertTrue(m.act(owner, DenGameTests.act(CivAction.Kind.LAB, null, Substance.MIST.ordinal(), "what")) && l.what == Substance.MIST, "Tovar sa nevybral");
        l.cover = 0;
        ItemStackTemplate raw = new ItemStackTemplate(Substance.MIST.raw());
        WorkGameTests.store(s, Substance.MIST.raw(), l.size());
        for (int i = 0; i < 400 && l.count() == 0; i++) RingService.devLabor(h.getLevel(), s, herbary(h, s), 400, 80, day(h));
        int made = l.count();
        h.assertTrue(made > 0 && made <= Lab.most(l.size(), l.dilution) && s.stock().count(raw) == 0 && l.made == made, "Várka: kusov " + made + ", surovín ostalo " + s.stock().count(raw));
        // Bez surovín v sklade ich musí bylinkár najprv nazbierať, tovar nevznikne hneď.
        RingService.devLabor(h.getLevel(), s, herbary(h, s), 400, 80, day(h));
        h.assertTrue(l.count() == made && l.batch != null && l.batch.stage == Lab.Stage.GATHER, "Bez surovín vznikol tovar");
        h.assertTrue(m.act(owner, DenGameTests.act(CivAction.Kind.LAB, null, 3, "take")), "Tovar sa nevzal");
        int held = 0;
        for (int i = 0; i < owner.getInventory().getContainerSize(); i++) {
            ItemStack q = owner.getInventory().getItem(i);
            if (SubstanceItem.lot(q) != null) held += q.getCount();
        }
        h.assertTrue(held == Math.min(3, made) && l.count() == made - held, "V ruke " + held + ", v skrýši " + l.count() + " z " + made);
        h.assertTrue(m.act(owner, DenGameTests.act(CivAction.Kind.LAB, null, 0, "put")) && l.count() == made, "Vrátený tovar nesedí");
        // Nehoda: bloky v okolí ostanú, človek ochorie, nezomrie.
        BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
        Site y = new Site(UUID.randomUUID(), s.id(), herbary(h, s).plan(), at, net.minecraft.core.Direction.SOUTH);
        y.setState(Site.State.DONE);
        Citizen worker = herbary(h, s).workplace().staff.getFirst();
        y.workplace().staff.add(worker);
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-2, 0, -2), at.offset(2, 2, 2))) h.getLevel().setBlock(p, Blocks.GLASS.defaultBlockState(), 2);
        for (Lab.Mishap k : Lab.Mishap.values()) if (k != Lab.Mishap.NONE) RingService.devMishap(h.getLevel(), s, y, k);
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-2, 0, -2), at.offset(2, 2, 2))) h.assertTrue(h.getLevel().getBlockState(p).is(Blocks.GLASS), "Nehoda zničila blok " + p);
        h.assertTrue(worker.sick > 0 && worker.health > 0, "Nehoda človeka nezranila");
        WorkGameTests.done(h, s);
    }

    /** Razia berie len záznam dielne a pokutu; veci v inventári a v sklade nechá tak. Každá odpoveď má iný koniec. */
    private static void raid(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, owner.getUUID(), 20);
        owner.getInventory().setItem(3, new ItemStack(Items.DIAMOND, 7));
        owner.getInventory().setItem(4, SubstanceItem.stack(GOODS.count(5)));
        CivMenu m = new CivMenu(1, owner.getInventory(), s.id(), Place.LAB, null);
        h.assertTrue(!m.act(owner, DenGameTests.act(CivAction.Kind.RAID, null, 0, "")), "Dalo sa odpovedať bez razie");
        Site x = herbary(h, s);
        Lab l = lab(h, s);
        long supply = DenGameTests.ledger(h).moneySupply();
        long bread = s.stock().count(new ItemStackTemplate(Items.BREAD));
        long[] fines = new long[4];
        for (Ring.Answer a : Ring.Answer.values()) {
            l.stash.clear();
            l.put(GOODS);
            l.heat = 70;
            l.shut = -1;
            RingService.devKnock(h.getLevel(), s, x);
            h.assertTrue(m.buildSnapshot(owner).ring().raid() == Ring.RAID_SECONDS && m.buildSnapshot(owner).ring().raidLab(), "Obrazovka o razii nevie");
            long before = DenGameTests.ledger(h).balance(Purses.treasury(s));
            h.assertTrue(m.act(owner, DenGameTests.act(CivAction.Kind.RAID, null, a.ordinal(), "")) && s.admin().ring().raid == null, "Razia sa neskončila: " + a);
            fines[a.ordinal()] = before - DenGameTests.ledger(h).balance(Purses.treasury(s));
            switch (a) {
                case HIDE -> h.assertTrue(l.count() > 0 && l.count() < 40 && l.shut >= day(h) + 1, "Schovať: ostalo " + l.count());
                case BURN -> h.assertTrue(l.count() == 0 && fines[a.ordinal()] == 0, "Spáliť: pokuta " + fines[a.ordinal()]);
                case PAY -> h.assertTrue(fines[a.ordinal()] >= MoneyService.cityWage(DenGameTests.server(h)) * 12, "Úplatok: " + fines[a.ordinal()]);
                case OPEN -> h.assertTrue(l.count() == 0 && fines[a.ordinal()] > 0, "Otvoriť: pokuta " + fines[a.ordinal()]);
            }
        }
        h.assertTrue(owner.getInventory().getItem(3).getCount() == 7 && owner.getInventory().getItem(4).getCount() == 5 && s.stock().count(new ItemStackTemplate(Items.BREAD)) == bread, "Razia vzala nesúvisiace veci");
        // Kým je zákon mierny, stráž nepríde, nech je pozornosť akákoľvek.
        s.admin().substances = Admin.Law.ALLOWED;
        for (int i = 1; i < 20; i++) {
            l.heat = 100;
            l.shut = -1;
            l.put(GOODS);
            CivilizationService.runDay(h.getLevel(), s, day(h) + i);
            h.assertTrue(l.shut < 0 && s.admin().ring().raid == null, "Povolené látky zlákali raziu");
        }
        DenGameTests.check(h, s, supply);
        WorkGameTests.done(h, s);
    }

    /** Predaj, pranie, výpalné, vozy a priekupníci len presúvajú peniaze; pranie nad tržbu nechá stopu. */
    private static void money(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, owner.getUUID(), 40);
        Ring g = s.admin().ring();
        Lab l = lab(h, s);
        l.what = Substance.HONEY;
        l.cover = 50;
        long supply = DenGameTests.ledger(h).moneySupply(), day = day(h);
        for (int i = 0; i < 4; i++) RingService.ring(owner, s, "dealer+", i);
        RingService.ring(owner, s, "protect", 0);
        RingService.ring(owner, s, "smuggle", 0);
        RingService.ring(owner, s, "bribe", 0);
        RingService.ring(owner, s, "wash", 100);
        h.assertTrue(g.dealers() == 4 && g.protect && g.smuggle && g.bribe > 0, "Nastavenie siete");
        long sold = 0;
        for (int i = 1; i <= 12; i++) {
            l.put(GOODS.count(20));
            l.herbs = 30;
            l.heat = 0;
            // Posledný deň sa neperie: pri plnom praní a úplatkoch kasa končí tesne okolo nuly.
            if (i == 12) RingService.ring(owner, s, "wash", 0);
            CivilizationService.runDay(h.getLevel(), s, day + i);
            sold += g.sold.values().stream().mapToInt(Integer::intValue).sum();
            DenGameTests.check(h, s, supply);
        }
        h.assertTrue(sold > 0 && RingService.blackMoney(DenGameTests.server(h), s) > 0, "Predané " + sold + ", čierna kasa " + RingService.blackMoney(DenGameTests.server(h), s));
        h.assertTrue(g.dirt == 0, "Čisté pranie nechalo stopu " + g.dirt);
        RingService.ring(owner, s, "wash", 300);
        // Jediná bylina: poctivá tržba je taká malá, že ju prevýši aj kasa, ktorú náhodné úplatky a predaj nechali takmer prázdnu.
        l.herbs = 1;
        l.put(GOODS);
        CivilizationService.runDay(h.getLevel(), s, day + 13);
        h.assertTrue(g.washed > 0 && g.dirt > 0, "Pranie nad tržbu: vyprané " + g.washed + ", stopa " + g.dirt);
        // Pranie nad tržbu môže kasu vyprázdniť do dna, preto sa pred výberom deň predáva bez prania.
        RingService.ring(owner, s, "wash", 0);
        l.put(GOODS.count(20));
        l.herbs = 30;
        l.heat = 0;
        CivilizationService.runDay(h.getLevel(), s, day + 14);
        long black = RingService.blackMoney(DenGameTests.server(h), s), dirt = g.dirt;
        String mine = sk.realms.economy.world.EconomyService.account(owner).id();
        long before = DenGameTests.ledger(h).balance(mine);
        String cash = black > 0 ? RingService.ring(owner, s, "cash", 0) : "prázdna kasa";
        long got = DenGameTests.ledger(h).balance(mine) - before, trace = g.dirt - dirt;
        h.assertTrue(black > 0 && cash.isEmpty() && got == black && trace == black && !RingService.ring(owner, s, "cash", 0).isEmpty(),
                "Výber z čiernej kasy: v kase " + black + ", odpoveď '" + cash + "', na účet prišlo " + got + ", stopa " + trace);
        for (Ring.Rival v : Ring.Rival.values()) {
            g.anger[v.ordinal()] = 60;
            h.assertTrue(RingService.rival(DenGameTests.server(h), s, v.ordinal(), 0).isEmpty() && g.anger[v.ordinal()] == 0, "Mier " + v);
        }
        DenGameTests.check(h, s, supply);
        WorkGameTests.done(h, s);
    }

    /** Odvykačka trvá presne tri dni, aj keď sa svet medzitým uloží a hráč nie je prítomný. */
    private static void rehab(GameTestHelper h) {
        Settlement s = town(h, UUID.randomUUID(), 30);
        infirmary(h, s);
        Citizen c = WorkGameTests.state(h).citizensOf(s).get(20);
        c.habit.level = 90;
        c.habit.what = Substance.SPARK;
        c.setJob(Job.FARMER);
        h.assertTrue(RingService.freeBeds(WorkGameTests.state(h), s) > 0, "Ošetrovňa nemá lôžka");
        s.admin().ring().rehab = 101;
        h.assertTrue(RingService.admit(DenGameTests.server(h), s, c.id()).isEmpty() && c.habit.detox == Habits.DETOX_DAYS && c.laid(), "Neprijali na liečbu");
        var ops = h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        long day = day(h);
        for (int i = 1; i <= 3; i++) {
            Citizen back = Citizen.CODEC.parse(ops, Citizen.CODEC.encodeStart(ops, c).getOrThrow()).getOrThrow();
            h.assertTrue(back.habit.detox == c.habit.detox && back.habit.level == c.habit.level && back.habit.what == Substance.SPARK, "Liečba sa neuložila");
            CivilizationService.runDay(h.getLevel(), s, day + i);
            h.assertTrue(i < 3 ? c.habit.detox == 3 - i : c.habit.detox == 0 && c.habit.level == 0 && c.habit.risk > 0, "Po " + i + " dňoch: ostáva " + c.habit.detox + ", návyk " + c.habit.level);
        }
        h.assertTrue(!c.laid() || c.sick > 0, "Vyliečený stále leží");
        WorkGameTests.done(h, s);
    }

    /** Dieťa nikdy: ani návyk, ani bitka, ani práca v bylinkárni, ani dlh v paláci. */
    private static void children(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, owner.getUUID(), 40);
        List<Citizen> all = WorkGameTests.state(h).citizensOf(s), kids = all.subList(20, 40);
        CivMenu m = new CivMenu(1, owner.getInventory(), s.id(), Place.HALL, null);
        for (int i = 0; i < kids.size(); i++) kids.get(i).years = 3 + i % 15;
        for (Citizen k : kids) if (k.years < 15) h.assertTrue(!m.act(owner, DenGameTests.act(CivAction.Kind.JOB, k.id(), Job.HERBALIST.ordinal(), "")) || k.job() != Job.HERBALIST, "Dieťa v bylinkárni");
        Ring g = s.admin().ring();
        g.war = new Ring.War(Ring.Rival.KOLAR, day(h), 0, 0, 8);
        Lab l = lab(h, s);
        for (Ring.District d : g.districts) d.dealers = 3;
        int hooked = 0;
        for (int i = 1; i <= 25; i++) {
            l.put(GOODS);
            l.heat = 0;
            for (Citizen k : kids) k.years = Math.min(k.years, 17);
            CivilizationService.runDay(h.getLevel(), s, day(h) + i);
            for (Citizen c : WorkGameTests.state(h).citizensOf(s)) {
                if (c.years < House.MIN_AGE) h.assertTrue(c.habit.empty(), "Neplnoletý má návyk: " + c.years);
                else if (c.habit.level > 0) hooked++;
            }
        }
        h.assertTrue(hooked > 0, "Predaj nemá v osade následky");
        for (Citizen k : kids) h.assertTrue(WorkGameTests.state(h).citizen(k.id()) != null || !g.log.toString().contains(k.fullName()), "V bitke zomrelo dieťa");
        WorkGameTests.done(h, s);
    }

    /** Vojna sa skončí v lehote a mŕtvych nie je viac, než dovoľuje veľkosť osady; mier ju ukončí hneď. */
    private static void war(GameTestHelper h) {
        Settlement s = town(h, UUID.randomUUID(), 60);
        Ring g = s.admin().ring();
        long day = day(h);
        for (int round = 0; round < 6; round++) {
            for (Ring.District d : g.districts) d.dealers = 3;
            g.war = new Ring.War(Ring.Rival.values()[round % 3], day, 0, 0, Ring.War.cap(60));
            int dead = 0;
            for (int i = 1; i <= Ring.WAR_DAYS + 1 && g.war != null; i++) {
                CivilizationService.runDay(h.getLevel(), s, day + i);
                if (g.war != null) dead = g.war.dead();
                h.assertTrue(dead <= Ring.War.cap(60), "Mŕtvych " + dead);
            }
            h.assertTrue(g.war == null, "Vojna trvá pridlho");
            day += Ring.WAR_DAYS + 2;
        }
        DenGameTests.fund(h, Purses.treasury(s), 50_000);
        g.war = new Ring.War(Ring.Rival.HAVRAN, day, 0, 0, 2);
        h.assertTrue(RingService.rival(DenGameTests.server(h), s, Ring.Rival.HAVRAN.ordinal(), 0).isEmpty() && g.war == null, "Mier vojnu neukončil");
        WorkGameTests.done(h, s);
    }

    private static void save(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, owner.getUUID(), 20);
        Lab l = lab(h, s);
        l.what = Substance.HONEY;
        l.level = 2;
        l.vent = true;
        l.start(12, 5L);
        l.put(GOODS);
        Ring g = s.admin().ring();
        g.districts[1].dealers = 2;
        g.raid = new Ring.Raid(herbary(h, s).id(), 33);
        g.war = new Ring.War(Ring.Rival.MAGDA, 4, 1, 2, 3);
        g.write(5, "ring.peace", "@1", "");
        s.admin().alcohol = Admin.Law.TAXED;
        s.admin().substances = Admin.Law.TAXED;
        WorkGameTests.state(h).citizensOf(s).get(5).habit.level = 44;
        House house = DenGameTests.house(h, s);
        house.tabs.put(WorkGameTests.state(h).citizensOf(s).get(6).id(), new House.Debt(90, 2, true));
        var ops = h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        for (Site x : List.of(herbary(h, s), sk.realms.civilization.world.HouseService.palace(WorkGameTests.state(h), s))) {
            var one = Site.CODEC.encodeStart(ops, x).getOrThrow();
            h.assertTrue(one.equals(Site.CODEC.encodeStart(ops, Site.CODEC.parse(ops, one).getOrThrow()).getOrThrow()), "Budova sa po uložení zmenila");
        }
        var two = Settlement.CODEC.encodeStart(ops, s).getOrThrow();
        Settlement back = Settlement.CODEC.parse(ops, two).getOrThrow();
        h.assertTrue(two.equals(Settlement.CODEC.encodeStart(ops, back).getOrThrow()) && back.admin().ring().war != null && back.admin().ring().raid.left() == 33 && back.admin().alcohol == Admin.Law.TAXED && back.admin().substances == Admin.Law.TAXED, "Podsvetie sa neuložilo");
        CivSnapshot snap = new CivMenu(1, owner.getInventory(), s.id(), Place.LAB, null).buildSnapshot(owner);
        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess());
        CivSnapshot.STREAM_CODEC.encode(buf, snap);
        var seen = CivSnapshot.STREAM_CODEC.decode(buf).ring();
        h.assertTrue(seen.equals(snap.ring()) && seen.batch().isPresent() && seen.war().isPresent() && seen.lots().size() == 1 && seen.debtors().size() == 1 && seen.patients().size() == 1 && !seen.holdings().isEmpty(), "Kniha podsvetia sa cestou zmenila");
        WorkGameTests.done(h, s);
    }

    /** Cudzí hráč nič nevidí ani neriadi; vypýtať odvar si smie. */
    private static void rights(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel(), other = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, owner.getUUID(), 20);
        infirmary(h, s);
        Lab l = lab(h, s);
        l.what = Substance.MIST;
        l.put(GOODS);
        l.heat = 77;
        s.admin().ring().raid = new Ring.Raid(herbary(h, s).id(), 40);
        Citizen c = WorkGameTests.state(h).citizensOf(s).get(5);
        c.habit.level = 50;
        CivMenu guest = new CivMenu(1, other.getInventory(), s.id(), Place.LAB, null);
        var seen = guest.buildSnapshot(other).ring();
        h.assertTrue(seen.lab().what() == -1 && seen.lots().isEmpty() && seen.raid() == 0 && seen.patients().isEmpty() && seen.rivals().isEmpty() && seen.holdings().isEmpty() && seen.net().black() == 0, "Cudzí hráč vidí do dielne");
        for (CivAction.Kind k : new CivAction.Kind[]{CivAction.Kind.LAB, CivAction.Kind.RING, CivAction.Kind.RIVAL, CivAction.Kind.RAID, CivAction.Kind.DEBTOR, CivAction.Kind.REHAB}) h.assertTrue(!guest.act(other, DenGameTests.act(k, c.id(), 1, "take")), "Cudzí hráč riadi podsvetie: " + k);
        h.assertTrue(l.count() == 40 && s.admin().ring().raid != null && c.habit.detox == 0, "Cudzí hráč niečo zmenil");
        CivMenu mine = new CivMenu(1, owner.getInventory(), s.id(), Place.LAB, null);
        for (String bad : new String[]{"", "x", "Take"}) h.assertTrue(!mine.act(owner, DenGameTests.act(CivAction.Kind.LAB, null, 1, bad)) && !mine.act(owner, DenGameTests.act(CivAction.Kind.RING, null, 1, bad)), "Prešla nezmyselná žiadosť");
        mine.act(owner, DenGameTests.act(CivAction.Kind.LAB, null, Integer.MAX_VALUE, "cover"));
        mine.act(owner, DenGameTests.act(CivAction.Kind.RING, null, Integer.MIN_VALUE, "bulk"));
        h.assertTrue(l.cover == 100 && s.admin().ring().bulk == 0 && !mine.act(owner, DenGameTests.act(CivAction.Kind.RING, null, 99, "dealer+")) && !mine.act(owner, DenGameTests.act(CivAction.Kind.RIVAL, null, -1, "peace")), "Hodnoty mimo rozsahu");
        WorkGameTests.done(h, s);
    }

    /** Návyk hráča: stúpa užitím, odvar tri dni po sebe ho vždy vylieči, užitie liečbu preruší. */
    private static void player(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, UUID.randomUUID(), 20);
        CivMenu m = new CivMenu(1, p.getInventory(), s.id(), Place.REHAB, null);
        for (int i = 0; i < 6; i++) PlayerHabits.take(p, Substance.HONEY, new SubstanceItem.Pack(1, 0, 0));
        Habits.Habit q = PlayerHabits.of(p);
        int level = q.level;
        h.assertTrue(level >= 6 * Substance.HONEY.hook() && q.crash > 0, "Návyk " + level);
        h.assertTrue(!m.act(p, DenGameTests.act(CivAction.Kind.BREW, null, 0, "")), "Odvar bez liečiteľa");
        infirmary(h, s);
        h.assertTrue(m.act(p, DenGameTests.act(CivAction.Kind.BREW, null, 0, "")) && q.detox == 2 && !m.act(p, DenGameTests.act(CivAction.Kind.BREW, null, 0, "")) && q.detox == 2, "Prvý odvar: ostáva " + q.detox);
        PlayerHabits.take(p, Substance.MIST, new SubstanceItem.Pack(0, 50, 0));
        h.assertTrue(q.detox == 0 && q.level > level, "Užitie liečbu neprerušilo");
        long day = day(h) + 5;
        h.assertTrue(q.brew(day) == 2 && q.brew(day) < 0 && q.brew(day + 1) == 1 && q.brew(day + 2) == 0 && q.level == 0, "Tri odvary nevyliečili");
        WorkGameTests.done(h, s);
    }

    /** Tisíc obyvateľov, päť dielní a päť palácov: celý deň do 50 ms. */
    private static void thousand(GameTestHelper h) {
        Settlement[] all = new Settlement[5];
        Random r = new Random(1);
        for (int i = 0; i < 5; i++) {
            all[i] = town(h, UUID.randomUUID(), 200);
            DenGameTests.staff(h, all[i]);
            Lab l = lab(h, all[i]);
            l.what = Substance.values()[i % 3];
            for (Ring.District d : all[i].admin().ring().districts) d.dealers = 3;
            for (Citizen c : WorkGameTests.state(h).citizensOf(all[i])) if (House.mayEnter(c)) c.habit.level = r.nextInt(80);
        }
        long day = day(h), start = 0;
        for (int d = 1; d < 14; d++) {
            if (d == 4) start = System.nanoTime();
            for (Settlement s : all) {
                lab(h, s).put(GOODS);
                lab(h, s).heat = 0;
                CivilizationService.runDay(h.getLevel(), s, day + d);
            }
        }
        double daily = (System.nanoTime() - start) / 1e6 / 10;
        RealmsCivilization.LOGGER.info("[p3] 1000 obyvateľov, 5 dielní: deň {} ms", String.format("%.2f", daily));
        h.assertTrue(daily < 50, "Deň trvá " + daily + " ms");
        for (Settlement s : all) CivilizationService.removeSettlement(h.getLevel(), s);
        h.succeed();
    }
}
