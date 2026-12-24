package sk.realms.civilization.world;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.content.LabBlock;
import sk.realms.civilization.content.SubstanceItem;
import sk.realms.civilization.core.Admin;
import sk.realms.civilization.core.Budget;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Habits;
import sk.realms.civilization.core.House;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Lab;
import sk.realms.civilization.core.Purses;
import sk.realms.civilization.core.Ring;
import sk.realms.civilization.core.Secret;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Stock;
import sk.realms.civilization.core.Substance;
import sk.realms.civilization.core.Workplace;
import sk.realms.civilization.menu.Place;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.world.EconomyService;

/**
 * Dielňa látok, predaj v štvrtiach, razie, gangy a návyk na serveri. Pravidlá sú v {@link Lab}, {@link Ring} a {@link Habits},
 * peniaze vedie kniha Economy. Bloky sveta sa tu nikdy neničia a razia berie len to, čo je v zázname dielne.
 */
public final class RingService {
    /** Najviac misiek bylín, ktoré mesto denne kúpi. */
    private static final int HERBS_SOLD = 60;
    private static final int NEAR = 96;

    private RingService() {
    }

    // ------------------------------------------------------------------ účty

    /** Bylinkáreň osady: krytie a dielňa v jej pivnici. */
    public static Site herbary(CivilizationState state, Settlement s) {
        for (Site x : state.sitesOf(s.id())) if (x.working() && x.kind() == Blueprint.Kind.HERBARY) return x;
        return null;
    }

    private static Ledger ledger(MinecraftServer server) { return HouseService.ledger(server); }

    /** Účet krytia: firma, ktorej bylinkáreň patrí, inak pokladnica osady. */
    public static String cover(MinecraftServer server, Settlement s, Site x) {
        Company c = x == null || x.workplace().company.isEmpty() ? null : MoneyService.company(server, s, x.workplace().company);
        return c == null ? Purses.treasury(s) : c.accountId();
    }

    /** Čierna kasa: skutočný účet v knihe, z ktorého sa peniaze dostanú len cez krytie. */
    public static String black(Settlement s) { return "black:" + s.id(); }

    private static void open(MinecraftServer server, Settlement s) {
        ledger(server).openAccount(black(s), AccountKind.HOUSEHOLD, s.id().toString(), "realms_civilization.account.black", CivilizationService.day(server));
    }

    public static long blackMoney(MinecraftServer server, Settlement s) { return ledger(server).hasAccount(black(s)) ? ledger(server).balance(black(s)) : 0; }

    private static boolean move(MinecraftServer server, Settlement s, String from, String to, long sum, String memo) {
        if (!HouseService.transfer(server, from, to, sum, memo)) return false;
        long day = CivilizationService.day(server);
        if (to.equals(Purses.treasury(s))) s.budget().book(day, Budget.Flow.LAB, sum);
        if (from.equals(Purses.treasury(s))) s.budget().book(day, Budget.Flow.LAB_COSTS, sum);
        return true;
    }

    /** Kam ide tržba z látok: pri zákaze do čiernej kasy, inak rovno na účet dielne. */
    private static String till(MinecraftServer server, Settlement s, Site x) {
        if (s.admin().substances != Admin.Law.BANNED) return cover(server, s, x);
        open(server, s);
        return black(s);
    }

    public static boolean substances() { return CivilizationConfig.substances(); }

    // ------------------------------------------------------------------ práca

    /** Zručnosť najlepšieho človeka dielne: ten vedie várku. */
    static int skill(Workplace w) {
        int best = 0;
        for (Citizen c : w.staff) if (!c.laid()) best = Math.max(best, c.skill(Job.HERBALIST));
        return best;
    }

    static void work(ServerLevel level, Settlement s, Site x, boolean open, long day, long time) {
        Workplace w = x.workplace();
        Lab l = w.lab();
        w.status = l.shut >= day ? Workplace.Status.SHUT_LAB : w.staff.isEmpty() ? Workplace.Status.NO_STAFF : !open ? Workplace.Status.REST : l.idle >= day && l.what != null ? Workplace.Status.MISHAP : Workplace.Status.WORKING;
        w.today = l.herbs;
        int p = w.points;
        w.points = 0;
        if (p <= 0 || l.shut >= day) return;
        labor(level, s, x, p, skill(w), day);
        if (time % 60 < 20) w.spot(place(level, x, l, (int) (time / 60)), time);
    }

    /** Rozdelí prácu medzi byliny a várku. */
    private static void labor(ServerLevel level, Settlement s, Site x, int points, int skill, long day) {
        Lab l = x.workplace().lab();
        boolean dark = l.what != null && l.idle < day && substances();
        int herbs = dark ? points * l.cover / 100 : points;
        if (herbs > 0) l.grow(herbs);
        if (dark && points > herbs) brew(level, s, x, points - herbs, skill, day);
    }

    private static void brew(ServerLevel level, Settlement s, Site x, int points, int skill, long day) {
        Lab l = x.workplace().lab();
        if (l.batch == null) {
            ItemStackTemplate raw = new ItemStackTemplate(l.what.raw());
            int have = (int) Math.min(l.size(), s.stock().count(raw));
            l.start(have < 4 ? 0 : (int) s.stock().take(raw, have, Stock.Reason.LAB, day), level.getRandom().nextLong());
        }
        Lab.Mishap m = l.work(points, skill);
        if (m != Lab.Mishap.NONE) mishap(level, s, x, l, m, day);
    }

    /** Nehoda zasiahne várku a človeka, nikdy bloky. */
    private static void mishap(ServerLevel level, Settlement s, Site x, Lab l, Lab.Mishap m, long day) {
        BlockPos at = spot(level, x, m == Lab.Mishap.BLAST ? LabBlock.Use.MILL : m == Lab.Mishap.SWARM ? LabBlock.Use.HIVE : LabBlock.Use.RACK, x.desk() == null ? x.origin() : x.desk());
        Citizen hurt = m == Lab.Mishap.MOULD ? null : x.workplace().staff.stream().filter(c -> !c.laid()).findFirst().orElse(null);
        if (hurt != null) {
            hurt.sick = m == Lab.Mishap.BLAST ? 4 : 2;
            hurt.health = Math.max(5, hurt.health - 20);
        }
        l.idle = day + (m == Lab.Mishap.SWARM ? 2 : m == Lab.Mishap.BLAST ? 1 : 0);
        if (m == Lab.Mishap.MOULD) l.idle = -1;
        l.heat = Math.min(100, l.heat + (m == Lab.Mishap.BLAST ? 15 : 5));
        double px = at.getX() + 0.5, py = at.getY() + 0.8, pz = at.getZ() + 0.5;
        if (m == Lab.Mishap.BLAST) {
            level.playSound(null, at, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.2F, 1.3F);
            level.sendParticles(ParticleTypes.EXPLOSION, px, py, pz, 2, 0.4, 0.3, 0.4, 0);
            level.sendParticles(ParticleTypes.LAVA, px, py, pz, 14, 0.3, 0.3, 0.3, 0);
        } else {
            level.playSound(null, at, m == Lab.Mishap.SWARM ? SoundEvents.BEE_LOOP_AGGRESSIVE : SoundEvents.SLIME_BLOCK_BREAK, SoundSource.BLOCKS, 1, 1);
            level.sendParticles(ParticleTypes.SMOKE, px, py, pz, 20, 0.4, 0.4, 0.4, 0);
        }
        String key = "realms_civilization.lab.mishap." + m.name().toLowerCase(java.util.Locale.ROOT);
        s.admin().ring().write(day, "lab.mishap." + m.name().toLowerCase(java.util.Locale.ROOT), hurt == null ? "" : hurt.fullName(), "");
        CivilizationService.tell(level.getServer(), s, Component.translatable(key, hurt == null ? "" : hurt.fullName()));
        CivilizationService.dirty(level.getServer());
    }

    /** Blok dielne daného druhu, alebo {@code or}. */
    private static BlockPos spot(ServerLevel level, Site x, LabBlock.Use use, BlockPos or) {
        List<BlockPos> all = spots(level, x, use);
        return all.isEmpty() ? or : all.getFirst();
    }

    private static List<BlockPos> spots(ServerLevel level, Site x, LabBlock.Use use) {
        List<BlockPos> out = new ArrayList<>();
        if (Blueprint.own(x.plan())) {
            var b = x.box();
            if (b != null && b.getXSpan() * b.getZSpan() <= 4096) for (BlockPos p : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ())) {
                if (level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof LabBlock k && k.use() == use) out.add(p.immutable());
            }
            return out;
        }
        for (Blueprint.Part p : Blueprint.get(x.plan()).layout(x.facing())) if (p.state().getBlock() instanceof LabBlock k && k.use() == use) out.add(x.origin().offset(p.at()));
        return out;
    }

    /** Kam sa má dnes stáť: pri pulte alebo pri stroji, na ktorom je várka. */
    private static BlockPos place(ServerLevel level, Site x, Lab l, int n) {
        BlockPos desk = x.desk() == null ? x.origin() : x.desk();
        if (l.batch == null || n % 100 < l.cover) return desk;
        return spot(level, x, LabBlock.Use.of(l.batch), desk);
    }

    /** Hráč priloží ruku k stroju dielne. Vráti kľúč správy, prázdny = práca sa pohla. */
    public static String hand(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.level();
        CivilizationState state = CivilizationService.state(level.getServer());
        Settlement s = level.getServer().overworld() != level ? null : state.at(pos).orElse(null);
        Site x = s == null ? null : herbary(state, s);
        if (x == null || x.box() == null || !x.box().isInside(pos) || !s.owner().equals(player.getUUID())) return "realms_civilization.lab.not_here";
        long day = CivilizationService.day(level.getServer());
        Lab l = x.workplace().lab();
        if (!substances()) return "realms_civilization.lab.off";
        if (l.what == null) return "realms_civilization.lab.pick_first";
        if (l.shut >= day) return "realms_civilization.lab.shut";
        if (l.idle >= day) return "realms_civilization.lab.idle";
        // Skúsený hráč drží stroj ako učeň; lepšie to vie len majster.
        brew(level, s, x, 300, Math.max(40, skill(x.workplace())), day);
        CivilizationService.dirty(level.getServer());
        return "";
    }

    // ------------------------------------------------------------------ deň

    static void day(ServerLevel level, Settlement s, long day) {
        MinecraftServer server = level.getServer();
        CivilizationState state = CivilizationService.state(server);
        Ring g = s.admin().ring();
        Random r = new Random(s.id().getLeastSignificantBits() ^ day * 0xD1B54A32D192ED03L);
        Site x = herbary(state, s);
        Lab l = x == null ? null : x.workplace().lab();
        g.sold.clear();
        g.income = g.washed = 0;
        if (!s.budget().open || !CivilizationConfig.underworld()) {
            heal(level, s, day, Map.of(), 0, r);
            return;
        }
        Map<Substance, Integer> sold = new EnumMap<>(Substance.class);
        int thin = 0;
        if (l != null) {
            herbs(server, s, x, l);
            thin = l.stash.isEmpty() ? 0 : l.stash.getFirst().dilution();
        }
        List<Sale> sales = l == null || l.shut >= day || !substances() ? List.of() : trade(server, s, l, day);
        int pieces = sales.stream().mapToInt(Sale::count).sum();
        for (Sale q : sales) sold.merge(q.lot.what(), q.count(), Integer::sum);
        g.sold.putAll(sold);
        // Zo všetkého predaného ide medzi ľudí osady najviac štvrtina; ostatok kúpi mesto. Látky má aj Havran.
        Map<Substance, Integer> street = new EnumMap<>(Substance.class);
        sold.forEach((w, n) -> street.put(w, (n + 3) / 4));
        int adults = (int) state.citizensOf(s).stream().filter(House::mayEnter).count();
        boolean own = pieces > 0;
        if (substances() && !own && adults >= 20) street.merge(Substance.MIST, Math.max(1, adults / (s.admin().substances == Admin.Law.BANNED ? 40 : 20)), Integer::sum);
        long wage = MoneyService.cityWage(server);
        long price = own ? sales.getFirst().price : Substance.MIST.street(wage, Substance.Grade.ROUGH, 0, s.admin().substances);
        int used = heal(level, s, day, street, thin, r, own ? till(server, s, x) : HouseService.town(server), price);
        if (own) income(server, s, x, g, sales, Math.min(used, pieces));
        business(server, s, x, g, wage, day, r);
        if (l != null) {
            wash(server, s, x, l, g);
            l.day(s.admin().substances == Admin.Law.BANNED);
            raids(level, s, x, l, g, day, r);
        }
        gangs(level, s, g, day, r);
        CivilizationService.dirty(server);
    }

    /** Poctivá časť: byliny kúpi mesto a peniaze idú na účet krytia. */
    private static void herbs(MinecraftServer server, Settlement s, Site x, Lab l) {
        long price = Math.max(1, MoneyService.cityWage(server) * 8 / 100);
        String town = HouseService.town(server);
        move(server, s, town, cover(server, s, x), Math.min(ledger(server).balance(town) / 10, Math.min(l.herbs, HERBS_SOLD) * price), "herbs");
    }

    private record Sale(Lab.Lot lot, long price, int count) {
    }

    /** Vyberie zo skrýše, čo sa dnes predá: Havranovi, v paláci a v štvrtiach. */
    private static List<Sale> trade(MinecraftServer server, Settlement s, Lab l, long day) {
        Ring g = s.admin().ring();
        long wage = MoneyService.cityWage(server), left = ledger(server).balance(HouseService.town(server)) / 10;
        Admin.Law law = s.admin().substances;
        List<Sale> out = new ArrayList<>();
        int bulk = l.count() * g.bulk / 100;
        for (Lab.Lot lot : l.take(bulk)) out.add(new Sale(lot, Math.max(1, lot.what().street(wage, lot.grade(), lot.dilution(), law) * 55 / 100), lot.count()));
        if (bulk > 0) g.anger(Ring.Rival.HAVRAN, -4);
        Site palace = g.house ? HouseService.palace(CivilizationService.state(server), s) : null;
        House h = palace == null ? null : palace.workplace().house();
        if (h != null && !h.nights.isEmpty() && h.nights.getFirst().day() == day - 1) {
            for (Lab.Lot lot : l.take(h.nights.getFirst().guests() / 3)) out.add(new Sale(lot, lot.what().street(wage, lot.grade(), lot.dilution(), law) * 120 / 100, lot.count()));
            if (law == Admin.Law.BANNED && !out.isEmpty()) h.heat = Math.min(100, h.heat + 3);
        }
        for (Ring.District d : g.districts) {
            int n = 0;
            for (Lab.Lot lot : l.take(g.demand(d, l.name))) {
                out.add(new Sale(lot, lot.what().street(wage, lot.grade(), lot.dilution(), law), lot.count()));
                n += lot.count();
            }
            g.sell(d, n, l.name);
            if (n > 0 && law == Admin.Law.BANNED) l.heat = Math.min(100, l.heat + d.dealers);
        }
        // Mesto nikdy neminie viac, než má: čo nezaplatí, vráti sa do skrýše.
        List<Sale> paid = new ArrayList<>();
        for (Sale q : out) {
            int n = (int) Math.min(q.count, left / q.price);
            left -= n * q.price;
            if (n > 0) paid.add(new Sale(q.lot, q.price, n));
            if (n < q.count) l.put(q.lot.count(q.count - n));
        }
        return paid;
    }

    /** Peniaze za tovar okrem kusov, ktoré už zaplatili ľudia osady. */
    private static void income(MinecraftServer server, Settlement s, Site x, Ring g, List<Sale> sales, int residents) {
        long sum = 0;
        for (Sale q : sales) {
            int skip = Math.min(residents, q.count);
            residents -= skip;
            sum += (q.count - skip) * q.price;
        }
        String to = till(server, s, x);
        if (!move(server, s, HouseService.town(server), to, sum, "substances")) return;
        g.income += sum;
        if (s.admin().substances == Admin.Law.TAXED && !to.equals(Purses.treasury(s))) move(server, s, to, Purses.treasury(s), sum * Admin.Law.TAX / 100, "house_tax");
    }

    /** Priekupníci, výpalné, vozy mimo cla a úplatok. */
    private static void business(MinecraftServer server, Settlement s, Site x, Ring g, long wage, long day, Random r) {
        String town = HouseService.town(server), to = x == null ? Purses.treasury(s) : till(server, s, x);
        for (int i = 0; i < Ring.DISTRICTS; i++) {
            Ring.District d = g.districts[i];
            long pay = wage * 35 / 100 * d.dealers;
            if (d.dealers == 0 || pay(server, s, x, town, pay, "dealers")) continue;
            d.dealers--;
            g.write(day, "ring.dealer_left", i, "");
        }
        if (g.protect && g.influence() > 0) {
            open(server, s);
            long sum = Math.min(ledger(server).balance(town) / 50, wage * g.influence() / 12);
            if (HouseService.transfer(server, town, black(s), sum, "protection")) g.income += sum;
            g.anger(Ring.Rival.KOLAR, 4);
            if (x != null) x.workplace().lab().heat = Math.min(100, x.workplace().lab().heat + 3);
        }
        if (g.cart > 0) {
            open(server, s);
            if (r.nextInt(100) < (g.bribe > 0 ? 4 : 12)) g.write(day, "ring.cart_lost", g.cart, "");
            else if (HouseService.transfer(server, town, black(s), Math.min(g.cart * 135 / 100, ledger(server).balance(town) / 10), "smuggling")) g.income += g.cart * 135 / 100;
            g.cart = 0;
        }
        if (g.smuggle && pay(server, s, x, town, wage * 4, "smuggling")) {
            g.cart = wage * 4;
            g.anger(Ring.Rival.KOLAR, 3);
        }
        if (g.bribe > 0) {
            // Podplatený strážnik postupne chce viac; keď prestane dostávať, prehovorí.
            if (pay(server, s, x, town, Math.max(1, wage * g.bribe / 100), "bribe")) {
                if (day % 5 == 0) g.bribe = Math.min(400, g.bribe + 10);
            } else {
                g.bribe = 0;
                if (x != null) x.workplace().lab().heat = Math.min(100, x.workplace().lab().heat + 25);
                if (s.admin().letter == null) HouseService.letter(server, s, Secret.Kind.DEAL, wage * 6, "");
                g.write(day, "ring.guard_talked", "", "");
            }
        }
        if (g.dirt > 0 && s.admin().letter == null && r.nextInt(100) < 3) HouseService.letter(server, s, Secret.Kind.TILL, Math.clamp(g.dirt / 5, wage, wage * 20), "");
    }

    /** Výdavok podsvetia: najprv čierna kasa, potom účet krytia. */
    private static boolean pay(MinecraftServer server, Settlement s, Site x, String to, long sum, String memo) {
        if (sum <= 0) return true;
        return blackMoney(server, s) >= sum && HouseService.transfer(server, black(s), to, sum, memo) || move(server, s, cover(server, s, x), to, sum, memo);
    }

    /** Pranie: čo unesie tržba krytia, prejde čisto; všetko nad ňu ostane ako stopa. */
    private static void wash(MinecraftServer server, Settlement s, Site x, Lab l, Ring g) {
        long clean = Math.min(l.herbs, HERBS_SOLD) * Math.max(1, MoneyService.cityWage(server) * 8 / 100), sum = Math.min(blackMoney(server, s), clean * g.wash / 100);
        if (sum <= 0 || !move(server, s, black(s), cover(server, s, x), sum, "herbs")) return;
        g.washed = sum;
        if (sum > clean) dirty(l, g, sum - clean);
    }

    private static void dirty(Lab l, Ring g, long sum) {
        g.dirt += sum;
        if (l != null) l.heat = Math.min(100, l.heat + 8);
    }

    // ------------------------------------------------------------------ návyk obyvateľov

    private static void heal(ServerLevel level, Settlement s, long day, Map<Substance, Integer> street, int thin, Random r) { heal(level, s, day, street, thin, r, "", 0); }

    /** Denný výpočet návyku; vráti, koľko kusov si kúpili ľudia osady. */
    private static int heal(ServerLevel level, Settlement s, long day, Map<Substance, Integer> street, int thin, Random r, String to, long price) {
        MinecraftServer server = level.getServer();
        CivilizationState state = CivilizationService.state(server);
        List<Citizen> all = state.citizensOf(s);
        Ring g = s.admin().ring();
        Habits.Day d = Habits.day(all, new Habits.Town(all.size(), street, thin, FamilyService.detoxBeds(state, s), g.rehab, CivilizationConfig.death(), price), r);
        Map<Citizen, Long> dues = new HashMap<>();
        d.spent.forEach((c, v) -> {
            long can = Math.min(v, c.purse());
            if (can > 0) dues.put(c, can);
        });
        if (!to.isEmpty() && !dues.isEmpty() && Purses.collect(MoneyService.bank(server), s, to, TxType.TRANSFER, dues, "realms_civilization.tx.substances")) {
            long sum = dues.values().stream().mapToLong(Long::longValue).sum();
            if (to.equals(Purses.treasury(s))) s.budget().book(day, Budget.Flow.LAB, sum);
            if (!to.equals(HouseService.town(server))) g.income += sum;
        }
        for (Citizen c : d.ill) c.sick = 3;
        for (Citizen c : d.fired) {
            c.setJob(Job.NONE);
            c.setChosen(false);
            g.write(day, "ring.fired", c.fullName(), "");
        }
        if (d.stolen > 0) steal(s, d.stolen, day);
        long wage = MoneyService.cityWage(server);
        // Mesto platí odvar a starostlivosť; keď nemá z čoho, liečba pobeží aj tak.
        long beds = all.stream().filter(c -> c.habit.detox > 0).count();
        if (beds > 0) {
            long cost = Math.min(ledger(server).balance(Purses.treasury(s)), beds * Math.max(1, wage / 5));
            if (s.budget().open && HouseService.transfer(server, Purses.treasury(s), HouseService.town(server), cost, "rehab")) s.budget().book(day, Budget.Flow.SUPPORT, cost);
        }
        for (Citizen c : d.cured) {
            g.write(day, "ring.cured", c.fullName(), "");
            CivilizationService.tell(server, s, Component.translatable("realms_civilization.rehab.cured", c.fullName()));
        }
        for (Citizen c : d.left) g.write(day, "ring.left_rehab", c.fullName(), "");
        for (Citizen c : d.dead) {
            g.write(day, "ring.overdose", c.fullName(), "");
            CivilizationService.tell(server, s, Component.translatable("realms_civilization.ring.overdose", c.fullName(), ""));
            FamilyService.bury(level, s, c, day);
        }
        boolean uneasy = g.war != null || Habits.share(state.citizensOf(s)) >= 15;
        for (Citizen c : state.citizensOf(s)) c.streets = uneasy;
        FamilyService.patients(state, s);
        CivilizationService.dirty(server);
        return d.spent.size();
    }

    /** Závislí odnesú zo skladu jedlo, nikdy nie iné veci. */
    private static void steal(Settlement s, int n, long day) {
        for (Stock.Line line : List.copyOf(s.stock().lines())) {
            if (n <= 0) return;
            if (!line.item().create().has(net.minecraft.core.component.DataComponents.FOOD)) continue;
            n -= (int) s.stock().take(line.item(), n, Stock.Reason.STOLEN, day);
        }
    }

    // ------------------------------------------------------------------ razia

    private static void raids(ServerLevel level, Settlement s, Site x, Lab l, Ring g, long day, Random r) {
        if (s.admin().substances != Admin.Law.BANNED || l.count() == 0 && l.batch == null || g.raid != null || l.shut >= day) return;
        if (g.warned == day) {
            g.warned = -1;
            knock(level, s, x, day);
        } else if (g.warned < day && Ring.raids(l.heat, r)) {
            if (g.bribe == 0) {
                knock(level, s, x, day);
                return;
            }
            g.warned = day + 1;
            g.write(day, "ring.warned", "", "");
            CivilizationService.tell(level.getServer(), s, Component.translatable("realms_civilization.ring.warned", "", ""));
        }
    }

    /** Stráž zabúcha. Keď je majiteľ nablízku, má minútu; inak rozhodne správca domu podľa toho, čo sa dá schovať. */
    public static void knock(ServerLevel level, Settlement s, Site x, long day) {
        Ring g = s.admin().ring();
        if (g.raid != null) return;
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(s.owner());
        if (owner == null || owner.level() != level || owner.blockPosition().distSqr(x.origin()) > NEAR * NEAR) {
            answer(level, s, x, x.kind() == Blueprint.Kind.HERBARY && x.workplace().lab().hiding() > 0 ? Ring.Answer.HIDE : Ring.Answer.OPEN, null);
            return;
        }
        g.raid = new Ring.Raid(x.id(), Ring.RAID_SECONDS);
        BlockPos door = Blueprint.get(x.plan()).entrance(x.origin(), x.facing());
        level.playSound(null, door, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2, 0.8F);
        owner.sendSystemMessage(Component.translatable("realms_civilization.raid.knock", Ring.RAID_SECONDS));
        if (owner.containerMenu == owner.inventoryMenu) CivilizationService.openBlock(owner, x.desk() == null ? x.origin() : x.desk(), x.kind() == Blueprint.Kind.HERBARY ? Place.LAB : Place.DEN);
        CivilizationService.dirty(level.getServer());
    }

    /** Raz za sekundu: búchanie na dvere a odpočet. */
    static void second(ServerLevel level, Settlement s) {
        Ring g = s.admin().ring();
        if (g.raid == null) return;
        Site x = CivilizationService.state(level.getServer()).site(g.raid.site());
        if (x == null || x.workplace() == null) {
            g.raid = null;
            return;
        }
        int left = g.raid.left() - 1;
        if (left <= 0) {
            answer(level, s, x, Ring.Answer.OPEN, null);
            return;
        }
        g.raid = new Ring.Raid(g.raid.site(), left);
        if (left % 3 == 0) level.playSound(null, Blueprint.get(x.plan()).entrance(x.origin(), x.facing()), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 0.7F, 0.8F);
    }

    /** Hráč sa rozhodol v obrazovke. */
    public static String answer(ServerPlayer player, Settlement s, int what) {
        Ring g = s.admin().ring();
        Site x = g.raid == null ? null : CivilizationService.state(player.level().getServer()).site(g.raid.site());
        if (x == null || what < 0 || what >= Ring.Answer.values().length) return "realms_civilization.den.gone";
        return answer(player.level().getServer().overworld(), s, x, Ring.Answer.values()[what], player);
    }

    private static String answer(ServerLevel level, Settlement s, Site x, Ring.Answer what, ServerPlayer player) {
        MinecraftServer server = level.getServer();
        Ring g = s.admin().ring();
        long day = CivilizationService.day(server), wage = MoneyService.cityWage(server), fine = 0;
        Random r = new Random(x.id().getLeastSignificantBits() ^ day * 31 ^ what.ordinal());
        boolean lab = x.kind() == Blueprint.Kind.HERBARY;
        Lab l = lab ? x.workplace().lab() : null;
        House h = lab ? null : x.workplace().house();
        String result = "raid.done." + what.name().toLowerCase(java.util.Locale.ROOT);
        int lost = 0;
        if (what == Ring.Answer.PAY) {
            if (!pay(server, s, x, HouseService.town(server), wage * 12, "bribe")) return "realms_civilization.den.short";
            if (r.nextInt(100) < (g.bribe > 0 ? 85 : 60)) {
                if (lab) l.heat = 35;
                else h.heat = 35;
                h = null;
                l = null;
            } else result = "raid.done.refused";
        }
        if (l != null) {
            int all = l.count(), keep = what == Ring.Answer.HIDE ? all * l.hiding() / 100 : 0;
            List<Lab.Lot> hidden = l.take(keep);
            lost = l.count();
            l.stash.clear();
            hidden.forEach(l::put);
            l.batch = null;
            // Kto stihol spáliť všetko, nemá proti sebe dôkaz; kto otvoril, zaplatí polovicu.
            int share = what == Ring.Answer.BURN ? 0 : what == Ring.Answer.OPEN ? 50 : lost == 0 ? 25 : 100;
            fine = Math.min(ledger(server).balance(cover(server, s, x)), (wage * 4 + lost * wage / 10) * share / 100);
            if (fine > 0 && !move(server, s, cover(server, s, x), HouseService.cityTreasury(server), fine, "house_fine")) fine = 0;
            l.heat = what == Ring.Answer.OPEN ? 10 : 30;
            if (what != Ring.Answer.BURN) l.shut = day + (what == Ring.Answer.OPEN ? 1 : Lab.SHUT_DAYS);
        } else if (h != null) {
            if (what == Ring.Answer.BURN) {
                h.secrets.clear();
                h.tabs.clear();
                h.till = 0;
            }
            fine = HouseService.searched(level, s, x, day, what == Ring.Answer.BURN ? 0 : what == Ring.Answer.OPEN ? 50 : what == Ring.Answer.HIDE ? 60 : 100, what == Ring.Answer.BURN || what == Ring.Answer.OPEN ? 1 : Lab.SHUT_DAYS);
        }
        g.raid = null;
        g.write(day, result, lost, fine);
        CivilizationService.tell(server, s, Component.translatable("realms_civilization." + result, lost, fine));
        CivilizationService.dirty(server);
        return "";
    }

    // ------------------------------------------------------------------ gangy

    private static void gangs(ServerLevel level, Settlement s, Ring g, long day, Random r) {
        MinecraftServer server = level.getServer();
        CivilizationState state = CivilizationService.state(server);
        List<Citizen> all = state.citizensOf(s), fighters = new ArrayList<>(), passers = new ArrayList<>();
        Site palace = HouseService.palace(state, s);
        for (Citizen c : all) {
            if (!House.mayEnter(c) || c.laid()) continue;
            House.Worker w = c.job() == Job.HOST && palace != null ? palace.workplace().house().workers.get(c.id()) : null;
            (c.job() == Job.GUARD || w != null && w.post == House.Post.BOUNCER ? fighters : passers).add(c);
        }
        Ring.Day d = g.day(day, fighters, passers, all.size(), CivilizationConfig.death(), r);
        if (d.started != null) say(server, s, g, day, "ring.war_started", d.started);
        if (d.extortion != null) {
            // Výpalné: keď sa nezaplatí, rozbijú sálu.
            Site x = herbary(state, s);
            if (pay(server, s, x, HouseService.town(server), MoneyService.cityWage(server) * 3, "extortion")) {
                g.anger(d.extortion, -20);
                say(server, s, g, day, "ring.extorted", d.extortion);
            } else {
                if (palace != null) palace.workplace().house().fame = Math.max(0, palace.workplace().house().fame - 10);
                say(server, s, g, day, "ring.smashed", d.extortion);
            }
        }
        if (g.war != null && g.war.rival() == Ring.Rival.MAGDA && palace != null && !palace.workplace().house().secrets.isEmpty() && r.nextInt(100) < 20) {
            palace.workplace().house().secrets.removeFirst();
            say(server, s, g, day, "ring.stolen", Ring.Rival.MAGDA);
        }
        for (Citizen c : d.hurt) {
            c.sick = 4;
            g.write(day, "ring.hurt", c.fullName(), "");
        }
        for (Citizen c : d.dead) {
            g.write(day, "ring.dead", c.fullName(), "");
            CivilizationService.tell(server, s, Component.translatable("realms_civilization.ring.dead", c.fullName(), ""));
            if (palace != null) palace.workplace().house().workers.remove(c.id());
            FamilyService.bury(level, s, c, day);
        }
        if (d.ended != null) say(server, s, g, day, d.won ? "ring.war_won" : "ring.war_lost", d.ended);
    }

    /** Správa o súperovi: v denníku ostane jeho poradie, text ho pomenuje. */
    private static void say(MinecraftServer server, Settlement s, Ring g, long day, String key, Ring.Rival who) {
        g.write(day, key, "@" + who.ordinal(), "");
        CivilizationService.tell(server, s, Component.translatable("realms_civilization." + key, Component.translatable(who.translationKey()), ""));
    }

    /** Čo so súperom: 0 rokovať a zaplatiť mier, 1 udať stráži. */
    public static String rival(MinecraftServer server, Settlement s, int who, int what) {
        if (who < 0 || who >= Ring.Rival.values().length) return "realms_civilization.den.gone";
        Ring g = s.admin().ring();
        Ring.Rival v = Ring.Rival.values()[who];
        Site x = herbary(CivilizationService.state(server), s);
        if (what == 0) {
            if (!pay(server, s, x, HouseService.town(server), peace(server, g, v), "peace")) return "realms_civilization.den.short";
            if (g.war != null && g.war.rival() == v) g.war = null;
            g.anger[who] = 0;
            say(server, s, g, CivilizationService.day(server), "ring.peace", v);
        } else {
            if (g.anger[who] >= 80 || g.influence(v) == 0) return "realms_civilization.ring.too_hot";
            // Stráž súpera zatlačí, on vie, kto prehovoril, a stráž si všimne aj teba.
            for (Ring.District d : g.districts) d.report(v);
            g.anger(v, 30);
            if (x != null) x.workplace().lab().heat = Math.min(100, x.workplace().lab().heat + 8);
            say(server, s, g, CivilizationService.day(server), "ring.reported", v);
        }
        CivilizationService.dirty(server);
        return "";
    }

    /** Cena mieru: rastie s hnevom, počas vojny je trojnásobná. */
    public static long peace(MinecraftServer server, Ring g, Ring.Rival v) {
        return MoneyService.cityWage(server) * (4 + g.anger[v.ordinal()] / 10) * (g.war != null && g.war.rival() == v ? 3 : 1);
    }

    // ------------------------------------------------------------------ nastavenie z obrazovky

    /** Nastavenie dielne. */
    public static String lab(ServerPlayer player, Settlement s, String what, int value) {
        MinecraftServer server = player.level().getServer();
        Site x = herbary(CivilizationService.state(server), s);
        if (x == null) return "realms_civilization.den.gone";
        Lab l = x.workplace().lab();
        switch (what) {
            case "what" -> {
                Substance next = value < 0 || value >= Substance.values().length ? null : Substance.values()[value];
                if (next != null && !substances()) return "realms_civilization.lab.off";
                if (next == l.what) return "";
                // Rozrobená várka sa zahodí, surovina sa nevracia.
                l.what = next;
                l.batch = null;
            }
            case "cover" -> l.cover = Math.clamp(value, 0, 100);
            case "control" -> {
                l.control = Math.clamp(value, 0, 100);
                l.master = false;
            }
            case "master" -> l.master = !l.master;
            case "dilution" -> l.dilution = Math.clamp(value, 0, 100);
            case "seal" -> {
                int seal = Math.floorMod(value, Lab.SEALS);
                if (seal != l.seal) l.name = Math.min(l.name, 30);
                l.seal = seal;
            }
            case "vent" -> {
                if (l.vent) return "";
                if (!pay(server, s, x, HouseService.town(server), MoneyService.cityWage(server) * 6, "vent")) return "realms_civilization.den.short";
                l.vent = true;
            }
            case "book" -> {
                if (l.level >= Lab.MAX_LEVEL || l.made < l.practice()) return "realms_civilization.lab.no_practice";
                if (!pay(server, s, x, HouseService.town(server), MoneyService.cityWage(server) * l.book(), "book")) return "realms_civilization.den.short";
                l.level++;
            }
            case "take" -> {
                // Najprv zmizne zo záznamu, až potom vznikne predmet.
                for (Lab.Lot lot : l.take(Math.clamp(value, 1, 16))) {
                    ItemStack stack = SubstanceItem.stack(lot);
                    if (!player.getInventory().add(stack)) player.drop(stack, false);
                }
            }
            case "put" -> {
                for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                    ItemStack stack = player.getInventory().getItem(i);
                    Lab.Lot lot = SubstanceItem.lot(stack);
                    if (lot == null) continue;
                    player.getInventory().setItem(i, ItemStack.EMPTY);
                    l.put(lot);
                }
            }
            default -> { return "realms_civilization.den.gone"; }
        }
        CivilizationService.dirty(server);
        return "";
    }

    /** Nastavenie siete: priekupníci, Havran, palác, pranie, výpalné, vozy, úplatok, liečba. */
    public static String ring(ServerPlayer player, Settlement s, String what, int value) {
        MinecraftServer server = player.level().getServer();
        Ring g = s.admin().ring();
        Site x = herbary(CivilizationService.state(server), s);
        switch (what) {
            case "rehab" -> g.rehab = value > 100 ? 101 : Math.clamp(value, Habits.OPEN, Habits.LOST);
            case "bulk" -> g.bulk = Math.clamp(value, 0, 100);
            case "house" -> g.house = !g.house;
            case "wash" -> g.wash = Math.clamp(value, 0, 300);
            case "protect" -> g.protect = !g.protect;
            case "smuggle" -> g.smuggle = !g.smuggle;
            case "bribe" -> g.bribe = g.bribe > 0 ? 0 : 50;
            case "dealer+", "dealer-" -> {
                if (value < 0 || value >= Ring.DISTRICTS || x == null) return "realms_civilization.den.gone";
                Ring.District d = g.districts[value];
                d.dealers = Math.clamp(d.dealers + (what.endsWith("+") ? 1 : -1), 0, Ring.MAX_DEALERS);
            }
            case "cash" -> {
                // Hotovosť z čiernej kasy priamo hráčovi: ostane po nej stopa.
                long sum = blackMoney(server, s);
                if (sum <= 0 || !HouseService.transfer(server, black(s), EconomyService.account(player).id(), sum, "black")) return "realms_civilization.den.short";
                dirty(x == null ? null : x.workplace().lab(), g, sum);
            }
            default -> { return "realms_civilization.den.gone"; }
        }
        CivilizationService.dirty(server);
        return "";
    }

    /** Voľné lôžka na odvykanie. */
    public static int freeBeds(CivilizationState state, Settlement s) {
        return Math.max(0, FamilyService.detoxBeds(state, s) - (int) state.citizensOf(s).stream().filter(c -> c.habit.detox > 0).count());
    }

    /** Vyžiada odvykačku pre obyvateľa hneď, ak je voľné lôžko. */
    public static String admit(MinecraftServer server, Settlement s, UUID who) {
        CivilizationState state = CivilizationService.state(server);
        Citizen c = state.citizen(who);
        if (c == null || !c.settlement().equals(s.id()) || c.habit.level == 0) return "realms_civilization.den.gone";
        if (c.habit.detox > 0) return "";
        if (freeBeds(state, s) == 0) return "realms_civilization.rehab.no_bed";
        c.habit.detox = Habits.DETOX_DAYS;
        FamilyService.patients(state, s);
        CivilizationService.dirty(server);
        return "";
    }

    // ------------------------------------------------------------------ vývoj a testy

    public static void devKnock(ServerLevel level, Settlement s, Site x) { s.admin().ring().raid = new Ring.Raid(x.id(), Ring.RAID_SECONDS); }
    public static void devMishap(ServerLevel level, Settlement s, Site x, Lab.Mishap m) { mishap(level, s, x, x.workplace().lab(), m, CivilizationService.day(level.getServer())); }
    public static void devLabor(ServerLevel level, Settlement s, Site x, int points, int skill, long day) { labor(level, s, x, points, skill, day); }
    public static String devAnswer(ServerLevel level, Settlement s, Site x, Ring.Answer a) { return answer(level, s, x, a, null); }
}
