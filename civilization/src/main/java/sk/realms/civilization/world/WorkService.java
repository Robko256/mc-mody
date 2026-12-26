package sk.realms.civilization.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Drink;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.Priority;
import sk.realms.civilization.core.Recipe;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Stock;
import sk.realms.civilization.core.Workplace;
import sk.realms.civilization.core.Workplace.Status;
import sk.realms.civilization.core.Zone;
import sk.realms.civilization.core.ZoneUse;

/**
 * Práca osady raz za sekundu: rozdelenie ľudí na pracoviská, polia, pastviny, lesy, kuchyňa, krčma a pivovar. Pravdou sú
 * záznamy (zamestnanci, odpracované body, pozemky), preto osada robí aj bez hráča a bez postáv; postavy sú len obraz.
 * Výnos vždy vzniká na jedinom mieste a ide rovno do evidencie skladu.
 */
public final class WorkService {
    /** Jeden bod = jeden bežný človek jednu sekundu. Ráta sa v stotinách. */
    private static final int POINT = 100;
    static final int MORNING = 6_000, NOON_END = 7_000, EVENING = 10_500, NIGHT = 12_500;
    static final int CELL_WORK = 12, FELL = 40, PLANT = 10, ANIMAL = 20, COOK = 5, BREW = 60, BOTTLE = 30;
    public static final int MAX_ZONES = 4, VATS = 8, FUEL = 16, SERVED = 40;
    /** Zásoba, na ktorú kuchyňa varí dopredu (dni). */
    static final int COOK_DAYS = 5;
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private WorkService() {
    }

    // ------------------------------------------------------------------ denný rytmus

    /** Čas dňa 0–23999 (0 = úsvit). */
    public static int clock(ServerLevel level) { return (int) Math.floorMod(level.getOverworldClockTime(), 24_000L); }

    public static boolean workTime(int clock) { return clock < MORNING || clock >= NOON_END && clock < EVENING; }
    public static boolean lunch(int clock) { return clock >= MORNING && clock < NOON_END; }
    public static boolean evening(int clock) { return clock >= EVENING && clock < NIGHT; }

    // ------------------------------------------------------------------ sekunda osady

    public static void second(ServerLevel level, Settlement s) { second(level, s, clock(level), CivilizationService.time(level.getServer())); }

    /** {@code clock} (čas dňa) a {@code time} (čas osád) sú parametre kvôli testom a simulácii bez čakania. */
    public static void second(ServerLevel level, Settlement s, int clock, long time) {
        CivilizationState state = CivilizationService.state(level.getServer());
        List<Site> all = state.sitesOf(s.id());
        List<Site> places = all.stream().filter(Site::working).toList();
        List<Citizen> people = state.citizensOf(s);
        for (Citizen c : people) c.grow(time);
        assign(s, all, places, people);
        if (places.isEmpty()) return;
        long day = CivilizationService.day(level.getServer());
        s.today = day;
        SupplyService.second(s, all, places, workTime(clock), day, time);
        Map<Material, Integer> reserve = reserve(all, places);
        for (Site x : ordered(places)) {
            Workplace w = x.workplace();
            boolean open = x.kind() == Blueprint.Kind.GUARDHOUSE || (x.kind() == Blueprint.Kind.TAVERN ? evening(clock) : workTime(clock) || (x.kind() == Blueprint.Kind.BATHS || LeisureService.playing(x, day, clock)) && evening(clock));
            if (open && !w.staff.isEmpty()) {
                int sum = 0;
                for (Citizen c : w.staff) sum += c.output();
                // Nazbierané body sa nehromadia: kto nemá z čoho robiť, prácu si neodloží na neskôr.
                // Kto si tovar nemusí nosiť sám, urobí o 15 % viac.
                if (s.couriers && x.kind() != Blueprint.Kind.WAREHOUSE) sum = sum * 115 / 100;
                sum = sum * x.fitness() / 100 * s.outlook().kind.work(x.kind()) / 100;
                w.points = Math.min(w.points + sum * CivilizationConfig.workSpeed() / 100, 60 * POINT + sum);
            }
            Status before = w.status;
            int left = w.points;
            Work work = new Work(level, s, x, w, all, people, day, clock, time, reserve);
            if (InstitutionService.replaced(x.kind())) work.lead();
            else switch (x.kind()) {
                case FARM -> work.farm();
                case FORESTER -> work.forest();
                case KITCHEN -> work.kitchen();
                case TAVERN -> work.tavern();
                case BREWERY -> work.brewery();
                case SCHOOL -> work.care(Citizen::pupil, Status.TEACHING, Status.NO_PUPILS);
                case INFIRMARY -> work.care(Citizen::laid, Status.HEALING, Status.NO_PATIENTS);
                case SAWMILL, SMITHY, MASONRY, BAKERY, MINE, SHIPYARD -> work.craft();
                case PORT -> work.fish();
                case CHURCH -> work.serve(Status.SERVICE);
                case ACADEMY -> work.serve(Status.LECTURE);
                case OFFICE -> work.serve(Status.CLERKS);
                case BATHS -> {
                    if (open && !w.staff.isEmpty()) LeisureService.baths(level, s, x, people.size(), day);
                    work.serve(w.fuel > 0 ? Status.BATHING : Status.COLD);
                }
                case ARENA -> work.serve(LeisureService.playing(x, day, clock) ? Status.GAMES : Status.TRAINING);
                case MARKET -> work.market();
                case BUILDER -> work.upkeep();
                case GUARDHOUSE -> work.guard();
                case HERBARY -> RingService.work(level, s, x, open, day, time);
                case PALACE -> HouseService.second(level, s, x, clock, day);
                case WAREHOUSE -> w.status = w.shipments.isEmpty() ? Status.WAITING : Status.WORKING;
                default -> { }
            }
            if (x.kind() == Blueprint.Kind.PALACE || x.kind() == Blueprint.Kind.HERBARY) {
                if (w.points < left) CivilizationService.dirty(level.getServer());
                continue;
            }
            if (w.staff.isEmpty()) w.status = x.kind() == Blueprint.Kind.BREWERY && w.status == Status.FERMENTING ? Status.FERMENTING : Status.NO_STAFF;
            else if (!open) w.status = Status.REST;
            else if (s.warehouses().isEmpty()) w.status = Status.NO_STORE;
            if (w.points < left) for (Citizen c : w.staff) c.worked = true;
            if (before != w.status || w.points != left) CivilizationService.dirty(level.getServer());
        }
    }

    // ------------------------------------------------------------------ kto kde robí

    /** Poradie, v akom sa obsadzujú pracoviská: najprv jedlo. */
    private static final List<Blueprint.Kind> PRIORITY = List.of(Blueprint.Kind.FARM, Blueprint.Kind.KITCHEN, Blueprint.Kind.FORESTER, Blueprint.Kind.INFIRMARY, Blueprint.Kind.SCHOOL, Blueprint.Kind.MINE, Blueprint.Kind.SMITHY, Blueprint.Kind.SAWMILL, Blueprint.Kind.MASONRY, Blueprint.Kind.BAKERY, Blueprint.Kind.BREWERY, Blueprint.Kind.TAVERN, Blueprint.Kind.GUARDHOUSE, Blueprint.Kind.WAREHOUSE, Blueprint.Kind.MARKET, Blueprint.Kind.HERBARY, Blueprint.Kind.PORT, Blueprint.Kind.SHIPYARD, Blueprint.Kind.OFFICE, Blueprint.Kind.CHURCH, Blueprint.Kind.ACADEMY, Blueprint.Kind.BATHS, Blueprint.Kind.ARENA, Blueprint.Kind.BUILDER);

    /** Dôležitejšie pracoviská berú suroviny prvé; pri rovnakej dôležitosti ostáva poradie stavieb. */
    private static List<Site> ordered(List<Site> places) {
        if (places.stream().allMatch(x -> x.workplace().priority == Priority.NORMAL)) return places;
        return places.stream().sorted(java.util.Comparator.comparing(x -> x.workplace().priority)).toList();
    }

    /** Suroviny, ktoré ešte spotrebujú rozostavané stavby (kusy): dielne ich nechajú staviteľom. */
    private static Map<Material, Integer> reserve(List<Site> all, List<Site> places) {
        if (places.stream().noneMatch(x -> x.kind().workshop())) return Map.of();
        Map<Material, Integer> units = new java.util.EnumMap<>(Material.class);
        for (Site x : all) if (x.state() == Site.State.BUILDING) x.need.forEach((m, n) -> units.merge(m, n, Integer::sum));
        units.replaceAll((m, n) -> Material.pieces(n));
        return units;
    }

    static void assign(Settlement s, List<Site> all, List<Site> places, List<Citizen> people) {
        Map<UUID, Site> byId = new HashMap<>();
        for (Site x : places) {
            byId.put(x.id(), x);
            x.workplace().staff.clear();
        }
        StewardService.clean(s, people);
        List<Citizen> free = new ArrayList<>();
        int builders = 0;
        for (Citizen c : people) {
            if (c.job() != Job.NONE && (c.child() || c.elder() && !c.chosen())) {
                // Dieťa nepracuje a senior ide do dôchodku, ak ho v práci výslovne nenechal hráč.
                c.setJob(Job.NONE);
                c.setChosen(false);
            }
            if (c.job() == Job.BUILDER) builders++;
            if (c.job().workplace()) {
                Site x = c.work() == null ? null : byId.get(c.work());
                if (x != null && x.kind().job() == c.job() && x.workplace().staff.size() < x.wanted()) {
                    x.workplace().staff.add(c);
                    continue;
                }
                // Pracovisko zaniklo alebo má menej miest: skús rovnaké povolanie inde, inak je voľný.
                Site other = vacancy(places, c.job());
                if (other != null) {
                    employ(c, other);
                    continue;
                }
                c.setJob(Job.NONE);
                c.setChosen(false);
            }
            if (c.job() == Job.NONE && !c.chosen() && c.worker()) free.add(c);
        }
        if (!s.autoJobs()) return;
        int active = 0;
        for (Site x : all) if (!x.done()) active++;
        int want = active == 0 ? 0 : Math.min(active * CivilizationConfig.crew(), 1 + people.size() / 6);
        if (active == 0 && !places.isEmpty()) {
            // Nie je čo stavať: stavitelia, ktorých nevybral hráč, idú robiť inam.
            for (Citizen c : people) if (c.job() == Job.BUILDER && !c.chosen()) {
                if (places.stream().noneMatch(x -> x.workplace().staff.size() < x.wanted())) break;
                c.setJob(Job.NONE);
                free.add(c);
            }
        } else if (active > 0 && !places.isEmpty()) {
            while (builders < want && !free.isEmpty()) {
                free.removeLast().setJob(Job.BUILDER);
                builders++;
            }
            if (builders == 0) for (int k = PRIORITY.size() - 1; k >= 0 && builders == 0; k--) for (Site x : places) {
                Citizen c = x.kind() != PRIORITY.get(k) ? null : x.workplace().staff.stream().filter(p -> !p.chosen()).findFirst().orElse(null);
                if (c == null) continue;
                x.workplace().staff.remove(c);
                c.setJob(Job.BUILDER);
                builders++;
                break;
            }
        }
        if (free.isEmpty()) return;
        Map<Blueprint.Kind, Integer> limits = Map.of(Blueprint.Kind.SCHOOL, useful(Blueprint.Kind.SCHOOL, people), Blueprint.Kind.INFIRMARY, useful(Blueprint.Kind.INFIRMARY, people),
                Blueprint.Kind.WAREHOUSE, SupplyService.useful(places), Blueprint.Kind.BUILDER, TownService.keepers(all), Blueprint.Kind.GUARDHOUSE, 1 + people.size() / TownService.PER_GUARD,
                Blueprint.Kind.CHURCH, 1 + people.size() / Blueprint.Kind.CHURCH.care(), Blueprint.Kind.OFFICE, 1 + people.size() / Blueprint.Kind.OFFICE.care(), Blueprint.Kind.ACADEMY, 1 + people.size() / 60);
        // Po jednom človeku všade, potom druhý, tretí… Kto remeslo vie, dostane ho prednostne.
        for (int round = 0; round < 8 && !free.isEmpty(); round++) for (Priority p : Priority.values()) for (Blueprint.Kind k : PRIORITY) for (Site x : places) {
            if (free.isEmpty()) return;
            if (x.kind() != k || x.workplace().priority != p || x.workplace().staff.size() != round || round >= x.wanted() 
                    || x.workplace().wanted < 0 && round >= limits.getOrDefault(k, Integer.MAX_VALUE)) continue; // počet, ktorý zadal hráč, platí vždy
            Citizen best = free.getFirst();
            for (Citizen c : free) if (c.skill(k.job()) > best.skill(k.job())) best = c;
            free.remove(best);
            employ(best, x);
        }
    }

    /** Koľko učiteľov a liečiteľov má pri dnešnom počte ľudí zmysel; ostatné remeslá neobmedzuje. */
    private static int useful(Blueprint.Kind k, List<Citizen> people) {
        if (k == Blueprint.Kind.SCHOOL) return ((int) people.stream().filter(Citizen::pupil).count() + k.care() - 1) / k.care();
        return k == Blueprint.Kind.INFIRMARY ? 1 + people.size() / 60 : Integer.MAX_VALUE;
    }

    private static Site vacancy(List<Site> places, Job job) {
        for (Site x : places) if (x.kind().job() == job && x.workplace().staff.size() < x.wanted()) return x;
        return null;
    }

    private static void employ(Citizen c, Site x) {
        c.setJob(x.kind().job());
        c.setWork(x.id());
        x.workplace().staff.add(c);
    }

    /** Hráč pridelí prácu. Vráti {@code false}, ak na ňu nie je voľné miesto. */
    public static boolean choose(CivilizationState state, Settlement s, Citizen c, Job job) {
        if (c.child()) return false;
        // Do paláca prijíma len jeho majiteľ na obrazovke domu.
        if (job == Job.HOST) return false;
        if (!job.workplace()) {
            c.setJob(job);
            c.setChosen(true);
            return true;
        }
        if (c.job() == job) {
            c.setChosen(true);
            return true;
        }
        List<Citizen> people = state.citizensOf(s);
        Site first = null;
        for (Site x : state.sitesOf(s.id())) {
            if (!x.working() || x.kind().job() != job || x.wanted() == 0) continue;
            long staff = people.stream().filter(p -> x.id().equals(p.work())).count();
            if (staff < x.wanted()) {
                c.setJob(job);
                c.setWork(x.id());
                c.setChosen(true);
                return true;
            }
            if (first == null) first = x;
        }
        if (first == null) return false;
        // Plno: miesto uvoľní človek, ktorého nevybral hráč.
        for (Citizen p : people) if (p.job() == job && !p.chosen()) {
            c.setJob(job);
            c.setWork(p.work());
            c.setChosen(true);
            p.setJob(Job.NONE);
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ jedlo

    /** Surovina, z ktorej kuchyňa urobí výživnejšie jedlo. */
    public static Item cooked(Item raw) {
        if (raw == Items.POTATO) return Items.BAKED_POTATO;
        if (raw == Items.BEEF) return Items.COOKED_BEEF;
        if (raw == Items.PORKCHOP) return Items.COOKED_PORKCHOP;
        if (raw == Items.MUTTON) return Items.COOKED_MUTTON;
        if (raw == Items.CHICKEN) return Items.COOKED_CHICKEN;
        if (raw == Items.RABBIT) return Items.COOKED_RABBIT;
        if (raw == Items.COD) return Items.COOKED_COD;
        if (raw == Items.SALMON) return Items.COOKED_SALMON;
        return null;
    }

    static final List<Item> RAW = List.of(Items.BEEF, Items.PORKCHOP, Items.MUTTON, Items.CHICKEN, Items.RABBIT, Items.COD, Items.SALMON, Items.POTATO);

    private static ItemStackTemplate t(Item item) { return new ItemStackTemplate(item); }

    /** Jeden úkon pracoviska v danej sekunde. */
    private record Work(ServerLevel level, Settlement s, Site site, Workplace w, List<Site> all, List<Citizen> people, long day, int clock, long time, Map<Material, Integer> reserve) {

        private boolean pay(int points) {
            if (w.points < points * POINT) return false;
            w.points -= points * POINT;
            return true;
        }

        private long count(Item item) { return s.stock().count(t(item)); }

        /** Vojde sa tovar do skladu a nemá ho osada už dosť? Jeden druh tovaru zaberie najviac štvrtinu skladu. */
        private Status storable(Item item, int n) {
            int cap = CivilizationService.capacity(s);
            if (cap == 0) return Status.NO_STORE;
            if (s.stock().room(new ItemStack(item), cap) < n) return Status.STORE_FULL;
            return Stock.slots(t(item), count(item) + s.way.getOrDefault(item, 0L) + n) > Math.max(4, cap / 4) ? Status.ENOUGH : null;
        }

        private void produce(Item item, int n, Stock.Reason reason) {
            if (n <= 0) return;
            if (!s.couriers || !SupplyService.pack(w, t(item), n, reason)) s.stock().add(t(item), n, reason, day);
            else s.way.merge(item, (long) n, Long::sum);
            w.today += n;
        }

        private void sound(BlockPos p, SoundEvent e, float volume) { level.playSound(null, p, e, SoundSource.BLOCKS, volume, 0.9F + level.getRandom().nextFloat() * 0.2F); }

        private boolean loaded(Zone z) { return !z.away && level.hasChunksAt(z.x0, z.z0, z.x1, z.z1); }

        private boolean built(int x, int z) {
            for (Site o : all) if (o.box() != null && x >= o.box().minX() && x <= o.box().maxX() && z >= o.box().minZ() && z <= o.box().maxZ()) return true;
            return false;
        }

        // -------------------------------------------------------------- dielne a baňa

        /** Koľko kusov suroviny smie dielňa minúť: stavbám ostane, čo potrebujú (okrem kritickej dielne). */
        private long available(Recipe.Input in) {
            Material m = in.material();
            if (m == null) for (Material o : Material.values()) if (o.accepts(t(in.item()))) m = o;
            long have = in.material() == null ? count(in.item()) : pieces(m);
            if (m == null || w.priority == Priority.CRITICAL || !reserve.containsKey(m)) return have;
            return Math.max(0, Math.min(have, s.stock().units(m) / Material.UNITS - reserve.get(m)));
        }

        private long pieces(Material m) {
            long n = 0;
            for (Stock.Line l : s.stock().lines()) if (m.accepts(l.item())) n += l.count();
            return n;
        }

        private void use(Recipe.Input in) {
            if (in.material() == null) {
                s.stock().take(t(in.item()), in.count(), Stock.Reason.CRAFTED, day);
                return;
            }
            int need = in.count();
            for (Stock.Line l : s.stock().lines()) if (need > 0 && in.material().accepts(l.item())) need -= (int) s.stock().take(l.item(), need, Stock.Reason.CRAFTED, day);
        }

        /** Vyrába to, čoho je oproti cieľu najmenej a na čo sú suroviny. Baňa má navyše dennú hranicu ložiska. */
        void craft() {
            if (dig()) return;
            long seed = site.origin().asLong();
            boolean mine = site.kind() == Blueprint.Kind.MINE;
            while (true) {
                Recipe best = null;
                long low = Long.MAX_VALUE;
                boolean input = false, ore = false;
                for (Recipe r : Recipe.of(site.kind().job())) {
                    int goal = w.goal(r, people.size());
                    long have = count(r.out) + s.way.getOrDefault(r.out, 0L);
                    if (goal <= 0 || have >= goal || mine && Recipe.quality(r, seed) == 0) continue;
                    if (mine && w.mined.getOrDefault(r, 0) >= r.limit(seed, w.level)) {
                        ore = true;
                        continue;
                    }
                    if (r.inputs.stream().anyMatch(in -> available(in) < in.count())) {
                        input = true;
                        continue;
                    }
                    if (have * 10_000 / goal < low) {
                        low = have * 10_000 / goal;
                        best = r;
                    }
                }
                if (best == null) {
                    w.status = input ? Status.NO_INPUT : ore ? Status.NO_ORE : Status.ENOUGH;
                    return;
                }
                if (s.stock().room(new ItemStack(best.out), CivilizationService.capacity(s)) < best.yield) {
                    w.status = Status.STORE_FULL;
                    return;
                }
                if (best.fuel && w.fuel <= 0 && !fuel()) {
                    w.status = Status.NO_FUEL;
                    return;
                }
                w.status = Status.WORKING;
                if (!pay(best.work)) return;
                if (best.fuel) w.fuel--;
                for (Recipe.Input in : best.inputs) use(in);
                if (mine) w.mined.merge(best, 1, Integer::sum);
                produce(best.out, best.yield, mine ? Stock.Reason.MINED : Stock.Reason.CRAFTED);
                w.spot(site.desk(), time);
            }
        }

        /** Razenie ďalšej štôlne má prednosť pred ťažbou. */
        private boolean dig() {
            if (w.digging <= 0) return false;
            w.status = Status.WORKING;
            int done = Math.min(w.digging, w.points / POINT);
            w.points -= done * POINT;
            w.digging -= done;
            if (w.digging == 0) w.level++;
            if (done > 0) w.spot(site.desk(), time);
            return true;
        }

        // -------------------------------------------------------------- škola a ošetrovňa

        /** Učenie a liečenie počíta denná dávka ({@code People}); tu sa len ukazuje, o koľkých sa práve stará. */
        void care(java.util.function.Predicate<Citizen> who, Status busy, Status idle) {
            int n = (int) people.stream().filter(who).count();
            w.today = Math.max(w.today, Math.min(n, w.staff.size() * site.kind().care()));
            w.status = n == 0 ? idle : busy;
            w.points = 0;
            if (n > 0) for (Citizen c : w.staff) c.worked = c.sick == 0;
        }

        /** Rybári: koľko vody je okolo prístavu, toľko rýb sa v ňom za deň dá nachytať. */
        void fish() {
            w.water = InstitutionService.water(level, site, w.water);
            int limit = InstitutionService.catchLimit(w.water);
            Item fish = w.today % 4 == 3 ? Items.SALMON : Items.COD;
            if (limit == 0) w.status = Status.NO_WATER;
            else if (w.today >= limit) w.status = Status.NO_FISH;
            else {
                Status stop = storable(fish, 1);
                w.status = stop == null ? Status.FISHING : stop;
                if (stop == null && pay(InstitutionService.FISH_WORK)) {
                    produce(fish, 1, Stock.Reason.CAUGHT);
                    w.spot(site.desk(), time);
                }
            }
        }

        /** Budovu vedie ďalší mod: ľudia sú v práci, výsledok určia jeho pravidlá. */
        void lead() {
            w.status = Status.SERVICE;
            w.points = 0;
            for (Citizen c : w.staff) c.worked = c.sick == 0;
        }

        /** Kostol, fakulta a úrad: ľudí obslúžia, účinok rozdelí denná dávka ({@link InstitutionService}). */
        void serve(Status busy) {
            int n = InstitutionService.clients(site.kind(), people);
            w.today = Math.max(w.today, Math.min(n, w.staff.size() * site.kind().care()));
            w.status = busy;
            w.points = 0;
            for (Citizen c : w.staff) c.worked = c.sick == 0;
        }

        /** Obchodníci cez deň balia tovar; samotný obchod s mestom je v dennej dávke. */
        void market() {
            boolean deals = s.budget().open && s.budget().deals.values().stream().anyMatch(d -> d.trade() != sk.realms.civilization.core.Budget.Trade.NONE);
            w.status = !s.budget().open ? Status.NO_ACCOUNT : deals ? Status.TRADING : Status.NO_DEALS;
            w.points = 0;
            if (deals) for (Citizen c : w.staff) c.worked = c.sick == 0;
        }

        // -------------------------------------------------------------- údržba a stráže

        /** Údržbári: najprv diery po výbuchoch blok po bloku, potom najzanedbanejšia budova po percentách. */
        void upkeep() {
            for (int n = 0; n < 8; n++) {
                Site x = TownService.worst(level, all);
                if (x == null) {
                    w.status = Status.UPKEPT;
                    w.points = 0;
                    return;
                }
                w.status = Status.REPAIRING;
                if (!x.broken.isEmpty() && level.isLoaded(x.broken.getFirst())) {
                    BlockPos at = x.broken.getFirst();
                    if (w.points < 3 * POINT) return;
                    Boolean ok = TownService.mend(level, s, x);
                    if (ok == null) {
                        w.status = Status.NO_INPUT;
                        return;
                    }
                    if (ok) {
                        pay(3);
                        w.today++;
                        w.spot(at, time);
                    }
                    continue;
                }
                if (w.points < 20 * POINT) return;
                var cost = TownService.repairCost(x);
                if (!s.stock().takeUnits(cost.getKey(), cost.getValue(), day)) {
                    w.status = Status.NO_INPUT;
                    return;
                }
                pay(20);
                x.condition = Math.min(Site.FULL, x.condition + Site.FULL / 100);
                w.today++;
                BlockPos front = Blueprint.get(x.plan()).entrance(x.origin(), x.facing());
                w.spot(front, time);
                TownService.sparks(level, front);
            }
        }

        /** Stráže hliadkujú; samotný boj vedú postavy pri hráčovi, inde niet nestvôr. */
        void guard() {
            w.status = Status.PATROL;
            w.points = 0;
            boolean dark = clock >= NIGHT;
            for (Citizen c : w.staff) if (c.sick == 0 && TownService.onDuty(site, c, dark)) c.worked = true;
        }

        // -------------------------------------------------------------- statok

        void farm() {
            if (w.zones.isEmpty()) {
                w.status = Status.NO_ZONE;
                return;
            }
            Status status = null;
            for (Zone z : w.zones) {
                boolean here = loaded(z);
                if (z.use == ZoneUse.PASTURE) {
                    pasture(z, here);
                } else {
                    if (here) prepare(z);
                    else z.soil = null;
                    if (!z.working) {
                        z.growth += 20;
                        if (here && z.growth % 1200 == 0) grow(z);
                        if (z.growth >= z.full(speed(z))) {
                            z.ripen();
                            if (here) {
                                age(z, CropBlock.MAX_AGE, 0);
                                z.show();
                            }
                        }
                    }
                    field(z, here);
                }
                status = better(status, z.blocked != null ? z.blocked : z.working ? Status.WORKING : Status.GROWING);
            }
            w.status = status;
        }

        /** Z viacerých pozemkov rozhoduje ten, kde sa robí; potom problém, až potom čakanie na rast. */
        private Status better(Status a, Status b) {
            if (a == null || b == Status.WORKING) return b;
            if (a == Status.WORKING) return a;
            return a.trouble() ? a : b.trouble() ? b : a;
        }

        private int speed(Zone z) { return CivilizationConfig.growthSpeed() * (z.helper && z.use.field() ? 115 : 100) / 100; }

        /** Prehľadá pôdu poľa a po návrate hráča zosúladí svet so záznamom. */
        private void prepare(Zone z) {
            if (z.soil == null || --z.scanIn <= 0) {
                z.scanIn = 60;
                scanSoil(z);
            }
            if (z.stale()) {
                if (z.cycle == z.shownCycle && z.working && z.shownWorking) {
                    for (int i = z.shownCursor; i < Math.min(z.cursor, z.soil.size()); i++) plant(z, z.soil.get(i), 0);
                    int keep = z.ripe;
                    for (int i = z.cursor; i < z.soil.size(); i++) if (mature(z, z.soil.get(i)) && --keep < 0) plant(z, z.soil.get(i), 0);
                } else {
                    int now = z.working ? 0 : (int) Math.min(7, z.growth * 8L / Math.max(1, z.full(speed(z))));
                    int ripe = z.ripe;
                    for (int i = 0; i < z.soil.size(); i++) plant(z, z.soil.get(i), z.working && i >= z.cursor && ripe-- > 0 ? CropBlock.MAX_AGE : now);
                }
                z.show();
            }
            if (z.working) {
                int ripe = 0;
                for (int i = z.cursor; i < z.soil.size(); i++) if (mature(z, z.soil.get(i))) ripe++;
                z.ripe = ripe;
            }
        }

        private void scanSoil(Zone z) {
            List<BlockPos> soil = new ArrayList<>();
            z.helper = false;
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int row = 0; row < z.depth(); row++) {
                for (int col = 0; col < z.width(); col++) {
                    // Hadom po riadkoch, nech roľník nechodí naprázdno.
                    int x = row % 2 == 0 ? z.x0 + col : z.x1 - col, zz = z.z0 + row;
                    if (built(x, zz)) continue;
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, zz) - 1;
                    BlockState ground = level.getBlockState(p.set(x, y, zz));
                    if (ground.is(CivContent.SCARECROW.get())) z.helper = true;
                    if (!(ground.is(BlockTags.DIRT) || ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.FARMLAND) || ground.is(Blocks.COARSE_DIRT) || ground.is(Blocks.PODZOL))) continue;
                    BlockState above = level.getBlockState(p.set(x, y + 1, zz));
                    if (above.isAir() || above.getBlock() instanceof CropBlock || above.getFluidState().isEmpty() && above.canBeReplaced() || above.is(BlockTags.FLOWERS)) soil.add(new BlockPos(x, y, zz));
                }
            }
            // Zmena terénu počas práce: hotová časť ostáva hotová.
            z.soil = soil;
            z.cells = soil.size();
            z.cursor = Math.min(z.cursor, z.cells);
        }

        private boolean mature(Zone z, BlockPos soil) {
            BlockState c = level.getBlockState(soil.above());
            return c.is(z.use.plant()) && c.getBlock() instanceof CropBlock crop && crop.isMaxAge(c);
        }

        private void plant(Zone z, BlockPos soil, int age) {
            BlockPos at = soil.above();
            BlockState now = level.getBlockState(at);
            if (!now.isAir() && !(now.getBlock() instanceof CropBlock) && !now.canBeReplaced() && !now.is(BlockTags.FLOWERS)) return;
            BlockState crop = ((CropBlock) z.use.plant()).getStateForAge(age);
            if (now == crop) return;
            BlockState ground = level.getBlockState(soil);
            if (!ground.is(Blocks.FARMLAND)) {
                if (!(ground.is(BlockTags.DIRT) || ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.COARSE_DIRT) || ground.is(Blocks.PODZOL))) return;
                if (!now.isAir()) level.setBlock(at, Blocks.AIR.defaultBlockState(), QUIET);
                level.setBlock(soil, Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7), QUIET);
            }
            level.setBlock(at, crop, QUIET);
        }

        /** Obraz rastu: zasiate rastliny (nie prázdne políčka) dostanú vek podľa záznamu. */
        private void grow(Zone z) { age(z, (int) Math.min(6, z.growth * 7L / Math.max(1, z.full(speed(z)))), 0); }

        private void age(Zone z, int age, int from) {
            for (int i = from; i < z.soil.size(); i++) {
                BlockPos at = z.soil.get(i).above();
                BlockState c = level.getBlockState(at);
                if (c.is(z.use.plant()) && c.getBlock() instanceof CropBlock crop && crop.getAge(c) < age) level.setBlock(at, crop.getStateForAge(age), QUIET);
            }
        }

        private void field(Zone z, boolean here) {
            z.blocked = z.cells == 0 ? Status.NO_SOIL : null;
            if (!z.working || z.blocked != null) return;
            Item product = z.use.product();
            z.blocked = storable(product, z.use.yield());
            if (z.blocked != null) return;
            while (z.cursor < z.cells && pay(CELL_WORK)) {
                if (here) {
                    BlockPos soil = z.soil.get(z.cursor);
                    if (mature(z, soil)) {
                        produce(product, z.use.yield(), Stock.Reason.FARMED);
                        z.ripe = Math.max(0, z.ripe - 1);
                    }
                    plant(z, soil, 0);
                    w.spot(soil.above(), time);
                    sound(soil, SoundEvents.CROP_PLANTED, 0.6F);
                } else if (z.ripe > 0) {
                    z.ripe--;
                    produce(product, z.use.yield(), Stock.Reason.FARMED);
                }
                z.cursor++;
            }
            if (z.cursor >= z.cells) z.startGrowing();
            if (here) z.show();
        }

        // -------------------------------------------------------------- pastvina

        private static final List<Class<? extends Animal>> HERD = List.of(Cow.class, Pig.class, Sheep.class, Chicken.class);

        private List<Animal> animals(Zone z) {
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (z.x0 + z.x1) / 2, (z.z0 + z.z1) / 2);
            return level.getEntitiesOfClass(Animal.class, new AABB(z.x0, y - 12, z.z0, z.x1 + 1, y + 12, z.z1 + 1), a -> a.isAlive() && kind(a) >= 0);
        }

        private static int kind(Animal a) {
            for (int i = 0; i < HERD.size(); i++) if (HERD.get(i).isInstance(a)) return i;
            return -1;
        }

        private void pasture(Zone z, boolean here) {
            if (here && --z.scanIn <= 0) {
                z.scanIn = 10;
                int[] herd = new int[4];
                BlockPos c = z.center(0);
                for (Animal a : animals(z)) {
                    if (!a.isBaby()) herd[kind(a)]++;
                    // Stádo sa drží pastviny aj bez plota.
                    if (!a.hasHome() && !a.isLeashed()) a.setHomeTo(c.atY(a.getBlockY()), Math.max(2, Math.min(z.width(), z.depth()) / 2 - 1));
                }
                System.arraycopy(herd, 0, z.herd, 0, 4);
                z.helper = false;
                for (int x = z.x0; x <= z.x1 && !z.helper; x++) for (int zz = z.z0; zz <= z.z1; zz++) {
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, zz) - 1;
                    if (level.getBlockState(new BlockPos(x, y, zz)).is(CivContent.FEEDER.get())) {
                        z.helper = true;
                        break;
                    }
                }
            }
            int total = z.herd[0] + z.herd[1] + z.herd[2] + z.herd[3];
            z.blocked = !z.helper ? Status.NO_FEEDER : total == 0 ? Status.NO_ANIMALS : null;
            if (z.blocked != null) return;
            z.cells = total;
            if (!z.working) {
                z.growth += 20;
                if (z.growth < z.full(100)) return;
                z.ripen();
            }
            if (z.cursor >= total) {
                z.startGrowing();
                return;
            }
            while (z.cursor < total) {
                int kind = 0, n = z.cursor;
                while (n >= z.herd[kind]) n -= z.herd[kind++];
                Item main = List.of(Items.BEEF, Items.PORKCHOP, Items.MUTTON, Items.CHICKEN).get(kind);
                Item extra = List.of(Items.LEATHER, Items.PORKCHOP, Items.WHITE_WOOL, Items.FEATHER).get(kind);
                z.blocked = storable(main, 2);
                if (z.blocked == null && count(Items.WHEAT) < 2) z.blocked = Status.NO_FEED;
                if (z.blocked != null || !pay(ANIMAL)) return;
                s.stock().take(t(Items.WHEAT), 2, Stock.Reason.FEED, day);
                produce(main, 1, Stock.Reason.FARMED);
                produce(extra, 1, Stock.Reason.FARMED);
                z.cursor++;
                if (here) {
                    List<Animal> herd = animals(z);
                    if (!herd.isEmpty()) w.spot(herd.get(level.getRandom().nextInt(herd.size())).blockPosition(), time);
                }
            }
            if (here) birth(z, total);
            z.startGrowing();
        }

        /** Raz za kolo pribudne jedno mláďa z páru, kým je na pastvine miesto (zviera na 16 blokov). */
        private void birth(Zone z, int total) {
            if (total >= z.area() / 16) return;
            for (Animal a : animals(z)) {
                if (a.isBaby() || z.herd[kind(a)] < 2) continue;
                Animal mate = animals(z).stream().filter(o -> o != a && kind(o) == kind(a) && !o.isBaby()).findFirst().orElse(null);
                if (mate == null || !(a.getBreedOffspring(level, mate) instanceof Animal child)) continue;
                child.setBaby(true);
                child.snapTo(a.getX(), a.getY(), a.getZ(), 0F, 0F);
                level.addFreshEntity(child);
                return;
            }
        }

        // -------------------------------------------------------------- les

        void forest() {
            if (w.zones.isEmpty()) {
                w.status = Status.NO_ZONE;
                return;
            }
            Status status = null;
            for (Zone z : w.zones) {
                boolean here = loaded(z);
                if (here && --z.scanIn <= 0) {
                    z.scanIn = 120;
                    scanTrees(z);
                }
                int full = z.full(CivilizationConfig.growthSpeed());
                Zone.Tree fell = null, plant = null;
                boolean growing = false;
                for (Zone.Tree tree : List.copyOf(z.trees)) {
                    if (here) sync(z, tree, full);
                    if (tree.growth >= 0 && tree.growth < full) {
                        tree.growth += 20;
                        growing = true;
                    }
                    if (tree.growth >= full && (!here || tree.shown == 2) && fell == null) fell = tree;
                    if (tree.growth < 0 && plant == null) plant = tree;
                }
                z.blocked = z.trees.isEmpty() ? Status.NO_SOIL : null;
                boolean busy = false;
                if (fell != null) {
                    z.blocked = storable(z.use.product(), z.use.yield());
                    if (z.blocked == null) {
                        busy = true;
                        if (here) w.spot(fell.at, time - 100);
                        if (pay(FELL)) fell(z, fell, here);
                    }
                }
                if (!busy && plant != null) {
                    z.blocked = null;
                    busy = true;
                    if (pay(PLANT)) {
                        plant.growth = 0;
                        if (here) {
                            show(z, plant, full);
                            w.spot(plant.at, time);
                        }
                    }
                }
                status = better(status, busy ? Status.WORKING : z.blocked != null ? z.blocked : growing ? Status.GROWING : Status.WORKING);
            }
            w.status = status;
        }

        private boolean soil(BlockPos at) {
            BlockState g = level.getBlockState(at.below());
            return g.is(BlockTags.DIRT) || g.is(Blocks.GRASS_BLOCK) || g.is(Blocks.PODZOL) || g.is(Blocks.COARSE_DIRT);
        }

        /** Miesta na stromy: rastúce stromy, ktoré v lese už stoja, a mriežka po štyroch blokoch medzi nimi. */
        private void scanTrees(Zone z) {
            int full = z.full(CivilizationConfig.growthSpeed());
            for (int x = z.x0; x <= z.x1; x++) for (int zz = z.z0; zz <= z.z1; zz++) {
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, zz) - 1;
                BlockPos p = new BlockPos(x, y, zz);
                if (!level.getBlockState(p).is(BlockTags.LOGS) || built(x, zz)) continue;
                while (level.getBlockState(p.below()).is(BlockTags.LOGS)) p = p.below();
                BlockPos base = p;
                if (z.trees.stream().anyMatch(t -> flat(t.at, base) <= 4) || !soil(base) || logs(base).isEmpty()) continue;
                z.trees.add(new Zone.Tree(base, full, 2));
            }
            for (int x = z.x0 + 1; x <= z.x1 - 1; x += 4) for (int zz = z.z0 + 1; zz <= z.z1 - 1; zz += 4) {
                BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, zz), zz);
                if (built(x, zz) || !soil(at) || !level.getBlockState(at).canBeReplaced() || !level.getFluidState(at).isEmpty()) continue;
                if (z.trees.stream().noneMatch(t -> flat(t.at, at) < 9)) z.trees.add(new Zone.Tree(at, -1, 0));
            }
            z.cells = z.trees.size();
        }

        private static int flat(BlockPos a, BlockPos b) {
            int dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
            return dx * dx + dz * dz;
        }

        /** Zosúladí jeden strom: čo zoberie hráč, to už v zázname nie je; čo narástlo bez neho, sa ukáže. */
        private void sync(Zone z, Zone.Tree tree, int full) {
            BlockState now = level.getBlockState(tree.at);
            if (tree.shown == 1 && now.is(BlockTags.LOGS)) {
                tree.shown = 2;
                tree.growth = Math.max(tree.growth, full);
            } else if (tree.shown == 1 && !now.is(BlockTags.SAPLINGS) || tree.shown == 2 && !now.is(BlockTags.LOGS)) {
                tree.shown = 0;
                tree.growth = -1;
            }
            int want = tree.growth < 0 ? 0 : tree.growth < full ? 1 : 2;
            if (tree.shown == want) return;
            if (tree.shown == 2) for (BlockPos p : logs(tree.at)) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            show(z, tree, full);
        }

        private void show(Zone z, Zone.Tree tree, int full) {
            BlockState now = level.getBlockState(tree.at);
            if (tree.growth < 0) {
                tree.shown = 0;
                return;
            }
            if (!now.is(BlockTags.SAPLINGS)) {
                if (!now.canBeReplaced() && !now.is(BlockTags.FLOWERS) || !soil(tree.at)) {
                    tree.growth = -1;
                    tree.shown = 0;
                    z.trees.remove(tree);
                    return;
                }
                level.setBlock(tree.at, z.use.plant().defaultBlockState(), QUIET);
                sound(tree.at, SoundEvents.GRASS_PLACE, 0.8F);
            }
            tree.shown = 1;
            if (tree.growth < full) return;
            // Strom, ktorý nemá miesto, to skúša len občas.
            if (time / 20 % 5 != Math.floorMod(tree.at.hashCode(), 5)) return;
            BlockState sapling = level.getBlockState(tree.at);
            for (int i = 0; i < 4 && sapling.getBlock() instanceof SaplingBlock b; i++) {
                b.advanceTree(level, tree.at, sapling, level.getRandom());
                sapling = level.getBlockState(tree.at);
            }
            if (sapling.is(BlockTags.LOGS)) tree.shown = 2;
        }

        private void fell(Zone z, Zone.Tree tree, boolean here) {
            if (!here) {
                produce(z.use.product(), z.use.yield(), Stock.Reason.FELLED);
            } else {
                List<BlockPos> logs = logs(tree.at);
                if (logs.isEmpty()) {
                    z.trees.remove(tree);
                    return;
                }
                for (BlockPos p : logs) {
                    Item log = level.getBlockState(p).getBlock().asItem();
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
                    produce(log, 1, Stock.Reason.FELLED);
                }
                w.spot(tree.at, time);
                sound(tree.at, SoundEvents.WOOD_BREAK, 1F);
            }
            if (z.use == ZoneUse.OAK && level.getRandom().nextInt(3) == 0) produce(Items.APPLE, 1, Stock.Reason.FELLED);
            tree.growth = -1;
            tree.shown = 0;
        }

        /** Kmene jedného stromu. Prázdne, ak to nie je strom, ale stavba (chýba prirodzené lístie). */
        private List<BlockPos> logs(BlockPos base) {
            List<BlockPos> out = new ArrayList<>();
            Set<BlockPos> seen = new HashSet<>();
            ArrayDeque<BlockPos> todo = new ArrayDeque<>(List.of(base));
            Block kind = level.getBlockState(base).getBlock();
            int leaves = 0;
            while (!todo.isEmpty() && out.size() < 200) {
                BlockPos p = todo.removeFirst();
                if (!seen.add(p)) continue;
                BlockState b = level.getBlockState(p);
                if (b.getBlock() instanceof LeavesBlock && !b.getValue(LeavesBlock.PERSISTENT)) leaves++;
                if (!b.is(BlockTags.LOGS) || b.getBlock() != kind || Math.abs(p.getX() - base.getX()) > 6 || Math.abs(p.getZ() - base.getZ()) > 6) continue;
                out.add(p);
                for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) if (dy >= 0 || p.getY() > base.getY()) todo.add(p.offset(dx, dy, dz));
            }
            return leaves < 4 ? List.of() : out;
        }

        // -------------------------------------------------------------- kuchyňa

        void kitchen() {
            long target = (long) people.size() * CivilizationConfig.nutritionPerDay() * COOK_DAYS, ready = 0;
            for (Stock.Line l : s.stock().lines()) {
                Item item = l.item().create().getItem();
                if (cooked(item) == null) ready += CivilizationService.nutrition(l.item()) * l.count();
            }
            if (ready >= target) {
                w.status = Status.ENOUGH;
                return;
            }
            w.status = Status.WORKING;
            while (true) {
                Item raw = null;
                for (Item i : RAW) if (count(i) > 0) {
                    raw = i;
                    break;
                }
                boolean bread = raw == null && count(Items.WHEAT) >= 3;
                if (raw == null && !bread) {
                    w.status = Status.NO_INPUT;
                    return;
                }
                Item made = bread ? Items.BREAD : cooked(raw);
                if (s.stock().room(new ItemStack(made), CivilizationService.capacity(s)) < 1) {
                    w.status = Status.STORE_FULL;
                    return;
                }
                if (w.fuel <= 0 && !fuel()) {
                    w.status = Status.NO_FUEL;
                    return;
                }
                if (!pay(COOK)) return;
                w.fuel--;
                s.stock().take(t(bread ? Items.WHEAT : raw), bread ? 3 : 1, Stock.Reason.COOKED, day);
                produce(made, 1, Stock.Reason.COOKED);
                w.spot(site.desk(), time);
            }
        }

        private boolean fuel() {
            for (Material m : new Material[]{Material.COAL, Material.WOOD}) for (Stock.Line l : s.stock().lines()) {
                if (m.accepts(l.item()) && s.stock().take(l.item(), 1, Stock.Reason.FUEL, day) > 0) {
                    w.fuel = FUEL;
                    return true;
                }
            }
            return false;
        }

        // -------------------------------------------------------------- krčma

        void tavern() {
            w.status = Status.REST;
            if (!evening(clock) || w.staff.isEmpty()) return;
            if (s.admin().alcohol == sk.realms.civilization.core.Admin.Law.BANNED) {
                w.status = Status.NO_DRINKS;
                return;
            }
            w.status = Status.SERVING;
            int limit = w.staff.size() * SERVED, burst = Math.max(1, limit * 20 / (NIGHT - EVENING - 400));
            for (Citizen c : people) {
                if (burst <= 0 || w.today >= limit) return;
                if (c.drank) continue;
                Drink best = null;
                for (Drink d : Drink.values()) if (count(d.item()) > 0 && (best == null || count(d.item()) > count(best.item()))) best = d;
                if (best == null) {
                    w.status = Status.NO_DRINKS;
                    return;
                }
                s.stock().take(t(best.item()), 1, Stock.Reason.SERVED, day);
                c.drank = true;
                w.today++;
                burst--;
                w.points = Math.max(0, w.points - POINT);
                w.spot(site.desk(), time);
            }
        }

        // -------------------------------------------------------------- pivovar

        void brewery() {
            w.status = w.batches.isEmpty() ? Status.WORKING : Status.FERMENTING;
            if (!w.staff.isEmpty()) for (Workplace.Batch b : List.copyOf(w.batches)) {
                if (b.ready() > time) continue;
                if (s.stock().room(new ItemStack(b.drink().item()), CivilizationService.capacity(s)) < b.count()) {
                    w.status = Status.STORE_FULL;
                    return;
                }
                w.status = Status.WORKING;
                if (!pay(BOTTLE)) return;
                w.batches.remove(b);
                produce(b.drink().item(), b.count(), Stock.Reason.BREWED);
                w.spot(site.desk(), time);
            }
            if (w.batches.size() >= VATS) return;
            Drink d = w.drink;
            long planned = count(d.item());
            for (Workplace.Batch b : w.batches) if (b.drink() == d) planned += b.count();
            if (planned >= people.size() * 2L + 16) {
                if (w.batches.isEmpty()) w.status = Status.ENOUGH;
                return;
            }
            long have = 0;
            for (Item i : d.inputs()) have += count(i);
            // Z obilia a zemiakov sa pálenka a pivo varia až vtedy, keď osada nehladuje.
            boolean scarce = d != Drink.WINE && CivilizationService.food(s) + count(Items.WHEAT) * 5 / 3 < (long) people.size() * CivilizationConfig.nutritionPerDay() * 2;
            if (have < Drink.INPUT || scarce) {
                if (w.batches.isEmpty()) w.status = Status.NO_INPUT;
                return;
            }
            w.status = Status.WORKING;
            if (!pay(BREW)) return;
            int need = Drink.INPUT;
            for (Item i : d.inputs()) need -= (int) s.stock().take(t(i), need, Stock.Reason.BREWED, day);
            w.batches.add(new Workplace.Batch(d, d.yield(), time + d.days() * CivilizationService.TICKS_PER_DAY));
            w.spot(site.desk(), time);
        }
    }

    /** Večerná uzávierka: denné počítadlá, prax a nálada na ďalší deň. */
    public static void newDay(CivilizationState state, Settlement s, long day) {
        for (Site x : state.sitesOf(s.id())) if (x.working()) {
            Workplace w = x.workplace();
            w.yesterday = w.today;
            w.today = 0;
            w.mined.clear();
        }
        for (Citizen c : state.citizensOf(s)) {
            if (c.worked) {
                c.practice();
                tool(s, c, day);
            }
            c.worked = false;
            c.setCheer(c.drank);
            c.drank = false;
        }
    }

    /** Železný nástroj vydrží 20 odpracovaných dní; potom si človek vezme zo skladu nový. */
    private static void tool(Settlement s, Citizen c, long day) {
        Item item = c.job().tool();
        if (item == null) return;
        if (c.tool > 0) c.tool--;
        if (c.tool == 0 && s.stock().take(t(item), 1, Stock.Reason.TOOL, day) > 0) c.tool = Citizen.TOOL_DAYS;
    }

    public static final int MAX_LEVEL = 5;

    /** Cena ďalšej štôlne v kusoch: drevo na výstuž, kameň a železo na koľaje. */
    public static Map<Material, Integer> digCost(int level) { return Map.of(Material.WOOD, 32 * level, Material.STONE, 48 * level, Material.IRON, 6 * level); }

    /** Začne raziť ďalšiu štôlňu; vráti dôvod odmietnutia, alebo prázdny text. */
    public static String deepen(Settlement s, Site x, long day) {
        Workplace w = x.workplace();
        if (x.kind() != Blueprint.Kind.MINE || !x.working() || w.digging > 0 || w.level >= MAX_LEVEL) return "realms_civilization.mine.not_now";
        Map<Material, Integer> cost = digCost(w.level);
        for (var e : cost.entrySet()) if (s.stock().units(e.getKey()) < (long) e.getValue() * Material.UNITS) return "realms_civilization.mine.material";
        cost.forEach((m, n) -> s.stock().takeUnits(m, n * Material.UNITS, day));
        w.digging = 1500 * w.level;
        return "";
    }

    // ------------------------------------------------------------------ pozemky

    /** Dôvod, prečo sa pozemok nedá prideliť, alebo prázdny text. */
    public static String zoneProblem(CivilizationState state, Settlement s, Site x, ZoneUse use, int ax, int az, int bx, int bz) {
        int x0 = Math.min(ax, bx), x1 = Math.max(ax, bx), z0 = Math.min(az, bz), z1 = Math.max(az, bz);
        if (!x.working()) return "realms_civilization.land.unfinished";
        if (!x.kind().land() || use.job() != x.kind().job()) return "realms_civilization.land.wrong";
        if (x.workplace().zones.size() >= MAX_ZONES) return "realms_civilization.land.many";
        long w = (long) x1 - x0 + 1, d = (long) z1 - z0 + 1;
        if (w < Zone.MIN || d < Zone.MIN) return "realms_civilization.land.small";
        if (w > Zone.MAX || d > Zone.MAX) return "realms_civilization.land.big";
        if (!s.contains(new BlockPos(x0, 0, z0)) || !s.contains(new BlockPos(x1, 0, z1))) return "realms_civilization.land.outside";
        for (Site o : state.sitesOf(s.id())) for (Zone z : o.workplace().zones) if (z.overlaps(x0, z0, x1, z1)) return "realms_civilization.land.overlap";
        for (var p : s.budget().parcels) if (p.overlaps(x0, z0, x1, z1)) return "realms_civilization.place.parcel";
        return "";
    }

}
