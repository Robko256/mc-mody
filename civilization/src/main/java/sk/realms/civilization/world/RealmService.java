package sk.realms.civilization.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.core.Budget;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Haul;
import sk.realms.civilization.core.Housing;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.LifeEvent;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.MigrationMode;
import sk.realms.civilization.core.Moving;
import sk.realms.civilization.core.Names;
import sk.realms.civilization.core.Outlook;
import sk.realms.civilization.core.People;
import sk.realms.civilization.core.Purses;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.SettlementKind;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Stock;

/**
 * Viac sídiel jedného hráča (docs/civilization/25): zakladanie, spoločný trh práce so sťahovaním rodín, vozy s tovarom,
 * dotácie z hlavného sídla a výpravy do Netheru. Všetko sú záznamy, takže beží aj ďaleko od hráča.
 */
public final class RealmService {
    /** Najviac sídiel jedného hráča a ľudia, ktorých musí mať sídlo pred vyslaním osadníkov. */
    public static final int MAX_SETTLEMENTS = 12, SETTLERS_FROM = 10;
    /** Vozy jedného sídla naraz na ceste. */
    public static final int MAX_HAULS = 6;
    public static final int PARTY = 4, PARTY_IRON = 8;
    private static final long DAY = CivilizationService.TICKS_PER_DAY;

    private RealmService() {
    }

    // ------------------------------------------------------------------ nové sídlo

    /** Sídlo, ktoré má vystrojených osadníkov, alebo {@code null}. */
    static Settlement chartered(CivilizationState state, UUID player) {
        for (Settlement s : state.realm(player)) if (s.outlook().charter != null) return s;
        return null;
    }

    /** Čo bráni vystrojiť osadníkov; prázdny text = nič. */
    public static String outfitProblem(CivilizationState state, Settlement s, SettlementKind kind) {
        if (chartered(state, s.owner()) != null) return "realms_civilization.charter.already";
        if (state.realm(s.owner()).size() >= MAX_SETTLEMENTS) return "realms_civilization.charter.many";
        if (s.citizens().size() < SETTLERS_FROM) return "realms_civilization.charter.people";
        if (s.stock().units(Material.WOOD) < (long) kind.wood * Material.UNITS || s.stock().units(Material.STONE) < (long) kind.stone * Material.UNITS || CivilizationService.food(s) < kind.food)
            return "realms_civilization.charter.goods";
        return "";
    }

    /** Vystrojí osadníkov: náklad odíde zo skladu a počká na položenie radnice. */
    public static String outfit(MinecraftServer server, Settlement s, SettlementKind kind) {
        String problem = outfitProblem(CivilizationService.state(server), s, kind);
        if (!problem.isEmpty()) return problem;
        long day = CivilizationService.day(server);
        List<Outlook.Load> load = new ArrayList<>();
        s.stock().takeUnits(Material.WOOD, kind.wood * Material.UNITS, day);
        s.stock().takeUnits(Material.STONE, kind.stone * Material.UNITS, day);
        load.add(new Outlook.Load(new ItemStackTemplate(Material.WOOD.item()), kind.wood));
        load.add(new Outlook.Load(new ItemStackTemplate(Material.STONE.item()), kind.stone));
        load.addAll(takeFood(s, kind.food, Stock.Reason.SENT, day));
        s.outlook().charter = new Outlook.Charter(kind, List.copyOf(load));
        CivilizationService.dirty(server);
        return "";
    }

    /** Osadníci ostávajú doma, náklad sa vráti do skladu. */
    public static String dismiss(MinecraftServer server, Settlement s) {
        Outlook.Charter c = s.outlook().charter;
        if (c == null) return "realms_civilization.charter.none";
        unload(s, c.load(), Stock.Reason.RECEIVED, CivilizationService.day(server));
        s.outlook().charter = null;
        CivilizationService.dirty(server);
        return "";
    }

    private static void unload(Settlement s, List<Outlook.Load> load, Stock.Reason why, long day) {
        for (Outlook.Load l : load) s.stock().add(l.item(), l.count(), why, day);
    }

    /** Vezme zo skladu jedlo aspoň za {@code nutrition}; volajúci vopred overí, že ho je dosť. */
    private static List<Outlook.Load> takeFood(Settlement s, long nutrition, Stock.Reason why, long day) {
        List<Outlook.Load> out = new ArrayList<>();
        for (Stock.Line l : List.copyOf(s.stock().lines())) {
            int each = CivilizationService.nutrition(l.item());
            if (each <= 0 || nutrition <= 0) continue;
            int n = (int) s.stock().take(l.item(), Math.min(l.count(), (nutrition + each - 1) / each), why, day);
            if (n > 0) out.add(new Outlook.Load(l.item(), n));
            nutrition -= (long) n * each;
        }
        return out;
    }

    /** Osadníci dorazili: nové sídlo s nákladom, prvá rodina z materského sídla a spoločný účet. */
    public static Settlement found(ServerPlayer player, BlockPos pos) {
        ServerLevel level = player.level();
        MinecraftServer server = level.getServer();
        CivilizationState state = CivilizationService.state(server);
        Settlement mother = chartered(state, player.getUUID());
        Outlook.Charter charter = mother.outlook().charter;
        long day = CivilizationService.day(server);
        Settlement s = new Settlement(UUID.randomUUID(), "", player.getUUID(), player.getGameProfile().name(), pos, charter.kind().radius(CivilizationConfig.territoryRadius()), day);
        Random rng = new Random(s.id().getLeastSignificantBits());
        s.setName(Names.place(rng, state.realm(player.getUUID()).stream().map(Settlement::name).toList()));
        s.outlook().kind = charter.kind();
        s.setFocus(mother.focus());
        s.setRoadStyle(mother.roadStyle());
        state.addSettlement(s);
        mother.outlook().charter = null;
        unload(s, charter.load(), Stock.Reason.RECEIVED, day);
        if (mother.budget().open) MoneyService.open(server, s);
        List<Citizen> settlers = volunteers(state, mother, Integer.MAX_VALUE);
        if (settlers.isEmpty()) {
            boolean female = rng.nextBoolean();
            String surname = Names.surname(rng, false);
            Citizen a = CivilizationService.addCitizen(server, s, rng, female, Role.FOUNDER, surname, 22 + rng.nextInt(12)), b = CivilizationService.addCitizen(server, s, rng, !female, Role.FOUNDER, surname, 22 + rng.nextInt(12));
            People.marry(a, b);
        } else {
            move(level, settlers, mother, s, day);
            for (Citizen c : settlers) if (!c.child()) c.setRole(Role.FOUNDER);
        }
        CivilizationService.rescan(level, s);
        CivilizationService.ensureBodies(level, s);
        CivilizationService.dirty(server);
        player.sendSystemMessage(Component.translatable("realms_civilization.charter.founded", CivilizationService.displayName(s), Component.translatable(charter.kind().translationKey()), s.citizens().size()));
        return s;
    }

    public static String promoteProblem(Settlement s) {
        if (s.outlook().kind == SettlementKind.TOWN) return "realms_civilization.promote.town";
        if (s.citizens().size() < SettlementKind.TOWN_PEOPLE) return "realms_civilization.promote.people";
        if (s.stock().units(Material.WOOD) < 128L * Material.UNITS || s.stock().units(Material.STONE) < 128L * Material.UNITS) return "realms_civilization.promote.goods";
        return "";
    }

    /** Dedina, osada alebo základňa sa stane mestom: stratí strop ľudí aj prirážku odboru. */
    public static String promote(MinecraftServer server, Settlement s) {
        String problem = promoteProblem(s);
        if (!problem.isEmpty()) return problem;
        long day = CivilizationService.day(server);
        s.stock().takeUnits(Material.WOOD, 128 * Material.UNITS, day);
        s.stock().takeUnits(Material.STONE, 128 * Material.UNITS, day);
        s.outlook().kind = SettlementKind.TOWN;
        CivilizationService.dirty(server);
        return "";
    }

    // ------------------------------------------------------------------ denná dávka

    /** Raz za herný deň po dávkach všetkých sídiel. */
    public static void day(ServerLevel level, CivilizationState state, long day) {
        Map<UUID, List<Settlement>> realms = new LinkedHashMap<>();
        for (Settlement s : state.settlements()) realms.computeIfAbsent(s.owner(), k -> new ArrayList<>()).add(s);
        for (List<Settlement> realm : realms.values()) day(level, state, realm, day);
    }

    public static void day(ServerLevel level, CivilizationState state, List<Settlement> realm, long day) {
        MinecraftServer server = level.getServer();
        for (Settlement s : realm) {
            Outlook o = s.outlook();
            // Kto sa z výpravy nemá odkiaľ vrátiť (obnova zo zálohy), je doma.
            if (o.expedition == null) for (Citizen c : state.citizensOf(s)) c.away = LivesService.travels(server, c);
            if (o.standing && o.expedition == null) expedition(level, s);
        }
        if (realm.size() < 2) return;
        subsidies(server, state, realm, day);
        supplies(server, state, realm);
        migrate(level, state, realm, day);
        CivilizationService.dirty(server);
    }

    /** Hlavné sídlo dorovná pokladnicu na tri dni miezd, najviac však z polovice svojich peňazí. */
    private static void subsidies(MinecraftServer server, CivilizationState state, List<Settlement> realm, long day) {
        Settlement capital = realm.getFirst();
        if (!capital.budget().open) return;
        long city = MoneyService.cityWage(server);
        for (Settlement s : realm.subList(1, realm.size())) {
            if (!s.outlook().subsidy || !s.budget().open) continue;
            long wages = 0;
            for (Citizen c : state.citizensOf(s)) if (!c.child() && c.job() != Job.NONE && c.job() != Job.HOST) wages += s.budget().wage(city, c);
            long have = MoneyService.balance(server, s);
            if (wages <= 0 || have >= wages) continue;
            MoneyService.grant(server, capital, s, Math.min(wages * 3 - have, MoneyService.balance(server, capital) / 2), day);
        }
    }

    // ------------------------------------------------------------------ vozy

    /** Koľko vozov zo sídla je práve na ceste. */
    public static int hauls(CivilizationState state, Settlement s) { return (int) state.hauls().stream().filter(h -> h.from().equals(s.id())).count(); }

    /** Pošle tovar do iného vlastného sídla. */
    public static String send(MinecraftServer server, Settlement from, Settlement to, ItemStackTemplate item, int count) {
        CivilizationState state = CivilizationService.state(server);
        if (to == null || to == from || !to.owner().equals(from.owner()) || count <= 0) return "realms_civilization.haul.nowhere";
        if (from.warehouses().isEmpty()) return "realms_civilization.problem.no_warehouse";
        if (hauls(state, from) >= MAX_HAULS) return "realms_civilization.haul.many";
        long time = CivilizationService.time(server);
        int n = (int) from.stock().take(item, Math.min(count, InstitutionService.load(state, from, to)), Stock.Reason.SENT, CivilizationService.day(server));
        if (n <= 0) return "realms_civilization.haul.empty";
        state.hauls().add(new Haul(UUID.randomUUID(), from.id(), to.id(), item, n, time, time + InstitutionService.travel(server, state, from, to)));
        CivilizationService.dirty(server);
        return "";
    }

    /** Stále zásobovanie sídla {@code to}; nula ho zruší. */
    public static String order(MinecraftServer server, Settlement from, Settlement to, ItemStackTemplate item, int keep) {
        if (to == null || to == from || !to.owner().equals(from.owner()) || keep < 0 || keep > 9999) return "realms_civilization.haul.nowhere";
        List<Outlook.Order> orders = to.outlook().orders;
        boolean had = orders.removeIf(o -> o.item().equals(item) && o.from().equals(from.id()));
        if (keep > 0) {
            if (!had && orders.size() >= Outlook.MAX_ORDERS) return "realms_civilization.haul.orders";
            orders.add(new Outlook.Order(item, keep, from.id()));
        }
        CivilizationService.dirty(server);
        return "";
    }

    private static void supplies(MinecraftServer server, CivilizationState state, List<Settlement> realm) {
        for (Settlement to : realm) for (Outlook.Order o : to.outlook().orders) {
            Settlement from = state.settlement(o.from());
            if (from == null) continue;
            long coming = 0;
            for (Haul h : state.hauls()) if (h.to().equals(to.id()) && h.item().equals(o.item())) coming += h.count();
            long want = o.keep() - to.stock().count(o.item()) - coming;
            // Zdroj si vždy nechá polovicu.
            long n = Math.min(want, from.stock().count(o.item()) / 2);
            if (n > 0) send(server, from, to, o.item(), (int) Math.min(n, Haul.SHIP));
        }
    }

    /** Vozy, ktoré už dorazili. Do plného skladu sa vykladá, koľko sa zmestí; zvyšok čaká pri bráne. */
    public static void arrivals(MinecraftServer server, CivilizationState state, long time) {
        if (state.hauls().isEmpty()) return;
        long day = CivilizationService.day(server);
        for (Haul h : List.copyOf(state.hauls())) {
            if (h.arrive() > time) continue;
            Settlement to = state.settlement(h.to());
            // Cieľ medzitým zanikol: voz sa vráti domov.
            if (to == null) to = state.settlement(h.from());
            int n = to == null ? h.count() : (int) Math.min(h.count(), to.stock().room(h.item().create(), CivilizationService.capacity(to)));
            if (n <= 0) continue;
            if (to != null) to.stock().add(h.item(), n, Stock.Reason.RECEIVED, day);
            int i = state.hauls().indexOf(h);
            if (n == h.count()) state.hauls().remove(i);
            else state.hauls().set(i, new Haul(h.id(), h.from(), h.to(), h.item(), h.count() - n, h.depart(), h.arrive()));
            CivilizationService.dirty(server);
        }
    }

    // ------------------------------------------------------------------ spoločný trh práce

    /** Voľné miesta, na ktoré radnica naozaj niekoho zamestná, bez tých, čo obsadia domáci bez práce. */
    public static int vacancies(CivilizationState state, Settlement s, List<Citizen> people) {
        if (!s.autoJobs()) return 0;
        Map<UUID, Integer> staff = new HashMap<>();
        int idle = 0, open = 0;
        for (Citizen c : people) {
            if (c.work() != null) staff.merge(c.work(), 1, Integer::sum);
            else if (c.job() == Job.NONE && c.worker() && !c.chosen()) idle++;
        }
        for (Site x : state.sitesOf(s.id())) {
            if (!x.working()) continue;
            Blueprint.Kind k = x.kind();
            // Služby sa obsadzujú podľa počtu ľudí, nie podľa počtu stoličiek; rátajú sa len miesta, ktoré určil hráč.
            boolean service = k == Blueprint.Kind.SCHOOL || k == Blueprint.Kind.INFIRMARY || k == Blueprint.Kind.WAREHOUSE || k == Blueprint.Kind.BUILDER || k == Blueprint.Kind.GUARDHOUSE || k == Blueprint.Kind.CHURCH || k == Blueprint.Kind.ACADEMY || k == Blueprint.Kind.OFFICE || k == Blueprint.Kind.BATHS || k == Blueprint.Kind.ARENA;
            if (!service || x.workplace().wanted >= 0) open += Math.max(0, x.wanted() - staff.getOrDefault(x.id(), 0));
        }
        return Math.max(0, open - idle);
    }

    private static Moving.Offer offer(CivilizationState state, Settlement s) {
        List<Citizen> people = state.citizensOf(s);
        int mood = (int) people.stream().mapToInt(c -> c.mood).average().orElse(50);
        int beds = Math.min(Housing.freeBeds(s, people.size()), CivilizationService.cap(s) - people.size());
        return new Moving.Offer(beds, vacancies(state, s, people), mood, wage(s));
    }

    private static int wage(Settlement s) { return s.budget().open ? s.budget().rate(Budget.Rate.WAGE) : 0; }

    /** Rodina, ktorej nič nebráni odísť: žiadny zakladateľ, chorý, správca, vlastník domu ani človek s dlhom v paláci. */
    private static boolean mayMove(CivilizationState state, Settlement s, List<Citizen> family) {
        if (family.stream().allMatch(Citizen::child)) return false;
        for (Citizen c : family) {
            if (c.role() == Role.FOUNDER || c.laid() || c.away || c.grief > 0 || c.job() == Job.HOST) return false;
            if (s.admin().stewards.values().stream().anyMatch(x -> x.who().equals(c.id())) || s.budget().deeds.values().stream().anyMatch(d -> d.owner().equals(c.id()))) return false;
            for (Site x : state.sitesOf(s.id())) if (x.kind() == Blueprint.Kind.PALACE && (x.workplace().house().workers.containsKey(c.id()) || x.workplace().house().tabs.containsKey(c.id()))) return false;
        }
        return true;
    }

    /** Rodina, ktorá pôjde najradšej: komu je doma najhoršie; prázdny zoznam = nikto. */
    private static List<Citizen> volunteers(CivilizationState state, Settlement s, int beds) {
        return Purses.families(state.citizensOf(s)).stream().filter(f -> f.size() <= beds && mayMove(state, s, f)).min(Comparator.comparingInt(Moving::here)).orElse(List.of());
    }

    private static void migrate(ServerLevel level, CivilizationState state, List<Settlement> realm, long day) {
        Map<Settlement, Moving.Offer> offers = new LinkedHashMap<>();
        for (Settlement s : realm) if (s.townHall() && s.migration() != MigrationMode.CLOSED && !s.warehouses().isEmpty()) offers.put(s, offer(state, s));
        if (offers.isEmpty()) return;
        int per = CivilizationConfig.nutritionPerDay();
        // Kto dnes prišiel, dnes už nikam nejde.
        List<UUID> moved = new ArrayList<>();
        for (Settlement from : realm) {
            int left = Moving.perDay(from.citizens().size());
            for (List<Citizen> family : Purses.families(state.citizensOf(from))) {
                if (left <= 0) break;
                int home = Moving.here(family);
                if (100 + 15 - home < Moving.INERTIA) continue;
                Settlement best = null;
                int most = home + Moving.INERTIA;
                for (var e : offers.entrySet()) {
                    if (e.getKey() == from) continue;
                    int there = Moving.there(family, e.getValue(), wage(from));
                    if (there < most) continue;
                    best = e.getKey();
                    most = there + 1;
                }
                if (best == null || family.stream().anyMatch(c -> c.chosen() || moved.contains(c.id())) || !mayMove(state, from, family)) continue;
                if (CivilizationService.food(best) < (CivilizationService.need(state.citizensOf(best), per) + CivilizationService.need(family, per)) * CivilizationConfig.foodReserveDays()) continue;
                Moving.Offer o = offers.get(best);
                int workers = (int) family.stream().filter(Citizen::worker).count();
                if (!move(level, family, from, best, day)) continue;
                offers.put(best, new Moving.Offer(o.beds() - family.size(), Math.max(0, o.jobs() - workers), o.mood(), o.wage()));
                for (Citizen c : family) moved.add(c.id());
                left--;
            }
        }
    }

    /** Hráč pošle jednu rodinu; vyberie sa tá, ktorej je doma najhoršie. */
    public static String sendFamily(ServerLevel level, Settlement from, UUID target) {
        CivilizationState state = CivilizationService.state(level.getServer());
        Settlement to = state.settlement(target);
        if (to == null || to == from || !to.owner().equals(from.owner())) return "realms_civilization.haul.nowhere";
        int beds = offer(state, to).beds();
        if (beds <= 0) return "realms_civilization.move.no_beds";
        List<Citizen> family = volunteers(state, from, beds);
        if (family.isEmpty() || !move(level, family, from, to, CivilizationService.day(level.getServer()))) return "realms_civilization.move.nobody";
        return "";
    }

    /** Presunie celú rodinu: ten istý záznam, tie isté peniaze, len iné sídlo. {@code false} = nič sa nezmenilo. */
    static boolean move(ServerLevel level, List<Citizen> family, Settlement from, Settlement to, long day) {
        MinecraftServer server = level.getServer();
        CivilizationState state = CivilizationService.state(server);
        if (!MoneyService.moved(server, from, to, family)) return false;
        for (Citizen c : family) {
            CivilizationService.discardBody(level, c);
            c.setJob(Job.NONE);
            c.setWork(null);
            c.setChosen(false);
            c.setHome(null);
            c.site = c.homeSite = null;
            c.careBed = null;
            c.ownHome = false;
            c.gloom = 0;
            state.moveCitizen(c, to);
            Hooks.citizen(server, c, sk.realms.civilization.api.CitizenEvent.Kind.MOVED);
        }
        Citizen head = family.stream().filter(c -> !c.child()).findFirst().orElse(family.getFirst());
        from.record(new LifeEvent(day, LifeEvent.Kind.MOVED_OUT, head.fullName(), label(to), family.size()));
        to.record(new LifeEvent(day, LifeEvent.Kind.MOVED_IN, head.fullName(), label(from), family.size()));
        CivilizationService.house(server, from);
        CivilizationService.house(server, to);
        CivilizationService.tell(server, from, Component.translatable("realms_civilization.move.done", head.fullName(), family.size(), CivilizationService.displayName(from), CivilizationService.displayName(to)));
        CivilizationService.dirty(server);
        return true;
    }

    /** Meno sídla do kroniky; bez vlastného mena zastúpi meno vlastníka. */
    static String label(Settlement s) { return s.name().isEmpty() ? s.ownerName() : s.name(); }

    // ------------------------------------------------------------------ Nether

    /** Zapamätá si portál na území; hľadá len v načítaných chunkoch. */
    static void findPortal(ServerLevel level, Settlement s) {
        Outlook o = s.outlook();
        if (o.portal != null && level.isLoaded(o.portal) && !level.getBlockState(o.portal).is(Blocks.NETHER_PORTAL)) o.portal = null;
        if (o.portal != null || !level.isLoaded(s.center())) return;
        level.getPoiManager().getInSquare(t -> t.is(PoiTypes.NETHER_PORTAL), s.center(), s.radius(), PoiManager.Occupancy.ANY)
                .map(p -> p.getPos()).filter(p -> level.isLoaded(p) && level.getBlockState(p).is(Blocks.NETHER_PORTAL)).findFirst().ifPresent(p -> o.portal = p.immutable());
    }

    public static long partyFood() { return (long) PARTY * CivilizationConfig.nutritionPerDay() * 3; }

    /** Kto pôjde: najprv jeden strážnik, potom ľudia bez práce a napokon ostatní; z jedného páru najviac jeden. */
    private static List<Citizen> party(CivilizationState state, Settlement s) {
        List<Citizen> out = new ArrayList<>();
        List<Citizen> all = state.citizensOf(s).stream().filter(c -> c.worker() && !c.elder() && c.years >= 18 && c.role() != Role.FOUNDER && c.job() != Job.HOST && c.job() != Job.STEWARD && c.grief == 0).toList();
        all.stream().filter(c -> c.job() == Job.GUARD).max(Comparator.comparingInt(c -> c.skill(Job.GUARD))).ifPresent(out::add);
        for (Citizen c : all.stream().sorted(Comparator.comparingInt(c -> c.job() == Job.NONE ? 0 : 1)).toList()) {
            if (out.size() >= PARTY) break;
            if (!out.contains(c) && out.stream().noneMatch(o -> o.id().equals(c.partner))) out.add(c);
        }
        return out;
    }

    public static String expeditionProblem(CivilizationState state, Settlement s) {
        if (s.outlook().expedition != null) return "realms_civilization.nether.away";
        if (s.outlook().portal == null) return "realms_civilization.nether.no_portal";
        if (party(state, s).size() < PARTY) return "realms_civilization.nether.people";
        if (CivilizationService.food(s) < partyFood() || s.stock().units(Material.IRON) < (long) PARTY_IRON * Material.UNITS) return "realms_civilization.nether.goods";
        return "";
    }

    /** Vyšle štyroch ľudí na tri dni; stanica to zvládne za dva. */
    public static String expedition(ServerLevel level, Settlement s) {
        MinecraftServer server = level.getServer();
        CivilizationState state = CivilizationService.state(server);
        String problem = expeditionProblem(state, s);
        if (!problem.isEmpty()) return problem;
        long day = CivilizationService.day(server), time = CivilizationService.time(server);
        List<Citizen> party = party(state, s);
        takeFood(s, partyFood(), Stock.Reason.EXPEDITION, day);
        s.stock().takeUnits(Material.IRON, PARTY_IRON * Material.UNITS, day);
        for (Citizen c : party) {
            CivilizationService.discardBody(level, c);
            c.away = true;
            c.setHungry(false);
        }
        s.outlook().expedition = new Outlook.Expedition(party.stream().map(Citizen::id).toList(), time, time + (s.outlook().kind == SettlementKind.OUTPOST ? 2 : 3) * DAY);
        CivilizationService.dirty(server);
        return "";
    }

    private record Find(Item item, int from, int to) {
    }

    /** Čo môže priniesť jeden človek. Diamanty, smaragdy ani staroveké trosky nenosia. */
    private static final List<Find> FINDS = List.of(new Find(Items.QUARTZ, 10, 24), new Find(Items.NETHERRACK, 8, 16), new Find(Items.GLOWSTONE_DUST, 6, 14), new Find(Items.GOLD_NUGGET, 6, 18),
            new Find(Items.SOUL_SAND, 2, 8), new Find(Items.BLACKSTONE, 8, 16), new Find(Items.NETHER_WART, 0, 4), new Find(Items.MAGMA_CREAM, 0, 1));

    static void second(ServerLevel level, Settlement s) { second(level, s, CivilizationService.time(level.getServer())); }

    /** Návrat výpravy: nález do skladu, ľudia domov, zranení na lôžko. */
    public static void second(ServerLevel level, Settlement s, long time) {
        Outlook o = s.outlook();
        if (o.expedition == null || time < o.expedition.arrive()) return;
        MinecraftServer server = level.getServer();
        CivilizationState state = CivilizationService.state(server);
        long day = CivilizationService.day(server);
        List<Citizen> party = new ArrayList<>();
        for (UUID id : o.expedition.members()) {
            Citizen c = state.citizen(id);
            if (c != null && c.settlement().equals(s.id())) party.add(c);
        }
        Random rng = new Random(s.id().getLeastSignificantBits() ^ o.expedition.depart() * 0x9E3779B97F4A7C15L);
        o.expedition = null;
        o.trips++;
        o.found.clear();
        o.hurt = 0;
        for (Find f : FINDS) {
            int n = 0;
            for (int i = 0; i < party.size(); i++) n += f.from + rng.nextInt(f.to - f.from + 1);
            if (s.outlook().kind == SettlementKind.OUTPOST) n = n * SettlementKind.BONUS / 100;
            if (n > 0) o.found.add(new Outlook.Load(new ItemStackTemplate(f.item), n));
        }
        unload(s, o.found, Stock.Reason.EXPEDITION, day);
        boolean guarded = party.stream().anyMatch(c -> c.job() == Job.GUARD || c.skill(Job.GUARD) >= 30);
        for (Citizen c : party) {
            c.away = false;
            if (rng.nextInt(100) >= (guarded ? 10 : 25)) continue;
            c.sick = Math.max(c.sick, 3);
            c.health = Math.max(10, c.health - 15);
            o.hurt++;
        }
        if (!party.isEmpty()) s.record(new LifeEvent(day, LifeEvent.Kind.EXPEDITION, party.getFirst().fullName(), "", party.size()));
        CivilizationService.tell(server, s, Component.translatable("realms_civilization.nether.back", CivilizationService.displayName(s), o.found.stream().mapToInt(Outlook.Load::count).sum(), o.hurt));
        CivilizationService.dirty(server);
    }
}
