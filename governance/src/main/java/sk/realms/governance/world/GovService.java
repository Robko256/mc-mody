package sk.realms.governance.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.api.BusinessBan;
import sk.realms.economy.config.CapitalConfig;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.EventVisibility;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.TradeBook;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.world.CapitalService;
import sk.realms.economy.world.EconomySavedData;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.FinanceService;
import sk.realms.economy.world.NpcService;
import sk.realms.governance.api.GovernanceApi;
import sk.realms.governance.config.GovernanceConfig;
import sk.realms.governance.content.GovBlock;
import sk.realms.governance.content.GovContent;
import sk.realms.governance.core.Agency;
import sk.realms.governance.core.Agents;
import sk.realms.governance.core.Citizen;
import sk.realms.governance.core.Corps;
import sk.realms.governance.core.Crisis;
import sk.realms.governance.core.Deal;
import sk.realms.governance.core.Diplomacy;
import sk.realms.governance.core.Fiscal;
import sk.realms.governance.core.Gang;
import sk.realms.governance.core.Graft;
import sk.realms.governance.core.Law;
import sk.realms.governance.core.Mob;
import sk.realms.governance.core.Motion;
import sk.realms.governance.core.Nation;
import sk.realms.governance.core.Nobles;
import sk.realms.governance.core.Person;
import sk.realms.governance.core.Plot;
import sk.realms.governance.core.Politics;
import sk.realms.governance.core.Power;
import sk.realms.governance.core.Province;
import sk.realms.governance.core.Realm;
import sk.realms.governance.core.Regime;
import sk.realms.governance.core.Spend;
import sk.realms.governance.core.State;
import sk.realms.governance.core.Suit;
import sk.realms.governance.core.Tax;
import sk.realms.governance.core.Treaty;
import sk.realms.governance.core.Unrest;
import sk.realms.governance.core.Voting;
import sk.realms.governance.core.War;
import sk.realms.governance.menu.GovMenu;
import sk.realms.governance.menu.Place;
import sk.realms.governance.menu.Window;
import sk.realms.governance.net.GovNetwork;
import sk.realms.governance.net.GovView;

/** Štáty vo svete: založenie, denná dávka, územie, súd a okno štátu. Všetko len na serveri. */
public final class GovService {
    /** Na území ktorého štátu hráč naposledy bol; len na oznámenie pri prechode hranice. */
    private static final Map<UUID, String> LAST = new HashMap<>();

    private static @Nullable MinecraftServer wired;

    private GovService() {
    }

    public static Realm realm(MinecraftServer server) { return GovSavedData.get(server).realm(); }

    public static long day(MinecraftServer server) { return EconomyService.day(server); }

    public static void reset() {
        LAST.clear();
        Garrison.reset();
        wired = null;
    }

    public static @Nullable State at(Level level, BlockPos pos) {
        return level.dimension() == Level.OVERWORLD && level.getServer() != null ? realm(level.getServer()).at(pos.getX(), pos.getZ()) : null;
    }

    // ------------------------------------------------------------------ čas

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0) return;
        if (wired != server) {
            wire(server);
            wired = server;
        }
        advance(server, day(server));
        Garrison.tick(server, realm(server));
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            border(sp);
            if (sp.containerMenu instanceof GovMenu m) m.refresh(sp);
        }
    }

    /** Raz za herný deň; vynechané dni sa nedobiehajú, lebo pri vypnutej hre herný čas stojí. */
    public static void advance(MinecraftServer server, long day) {
        Realm realm = realm(server);
        if (realm.lastDay >= day) return;
        realm.lastDay = day;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            State here = at(sp.level(), sp.blockPosition());
            if (here != null) realm.resident(here, sp.getUUID(), sp.getGameProfile().name());
        }
        for (State s : List.copyOf(realm.states)) {
            s.towns = towns(server, s);
            PeopleLink.day(server, s, () -> realm.newDay(s, population(server, s), day, pulse(server, s), env(server, s)));
            if (Politics.active(s) && s.electionDay - day == Politics.CAMPAIGN) notice(server, s, "campaign", "");
            StateProperty.day(server, s);
        }
        realm.worldDay(day, s -> env(server, s));
        deliver(server, realm);
        EconomySavedData.get(server).setDirty();
        GovSavedData.get(server).setDirty();
    }

    /** Ekonomika sveta pre štát; mesto z Economy patrí najstaršiemu štátu. */
    private static Fiscal.Env env(MinecraftServer server, State s) {
        EconomyState eco = EconomyService.state(server);
        boolean city = realm(server).states.getFirst() == s;
        var source = GovernanceApi.townSource();
        List<Fiscal.Town> towns = new java.util.ArrayList<>();
        if (source != null) {
            try {
                for (GovernanceApi.Town t : source.towns(server, GovernanceApi.info(s))) if (t.people() > 0) towns.add(new Fiscal.Town(t.treasury(), t.people()));
            } catch (RuntimeException bad) {
                towns.clear();
            }
        }
        return new Fiscal.Env(eco.ledger(), NpcService.city(server), eco.companies(), day(server), city, towns, city ? Math.max(0, population(server, s) - settlersOf(server, s)) : 0);
    }

    private static int settlersOf(MinecraftServer server, State s) {
        var source = GovernanceApi.populationSource();
        return source == null ? 0 : Math.max(0, source.applyAsInt(server, GovernanceApi.info(s)));
    }

    public static long takeGrant(String account) {
        Long v = Fiscal.GRANTS.remove(account);
        return v == null ? 0 : v;
    }

    /** Pokladnica osady hráča, ak z nej smie zaplatiť vklad štátu a má na to. */
    private static @Nullable String purse(MinecraftServer server, UUID player, long cost) {
        var p = GovernanceApi.purse();
        if (p == null) return null;
        try {
            String account = p.account(server, player);
            Ledger ledger = EconomyService.state(server).ledger();
            return account != null && ledger.hasAccount(account) && ledger.balance(account) >= cost ? account : null;
        } catch (RuntimeException bad) {
            return null;
        }
    }

    /** Daň z predaja v cenách firiem mesta a zákaz podnikania od súdu; napojí sa pri štarte sveta. */
    public static void wire(MinecraftServer server) {
        NpcService.city(server).setSalesTax(f -> {
            Realm realm = realm(server);
            return realm.states.isEmpty() ? 0 : Fiscal.salesBps(realm.states.getFirst(), f.sector());
        });
        // Clá a embargá najstaršieho štátu platia pre obchod mesta s cudzinou.
        FinanceService.state(server).trade.setCustoms(new TradeBook.Customs() {
            private @Nullable State city() { return realm(server).states.isEmpty() ? null : realm(server).states.getFirst(); }

            private static String land(TradeBook.City c) { return c.name().toLowerCase(java.util.Locale.ROOT); }

            @Override
            public int dutyBps(TradeBook.City c, boolean export) {
                State s = city();
                Nation n = realm(server).nation(land(c));
                return s == null || n == null ? 0 : 100 * Diplomacy.duty(realm(server), s, n, export);
            }

            @Override
            public boolean closed(TradeBook.City c) { return city() != null && Diplomacy.closed(realm(server), city(), land(c)); }

            @Override
            public String account() { return city() == null ? "" : city().account(); }
        });
        realm(server).terrain = (x, z) -> StateMap.terrain(server.overworld(), x, z);
        realm(server).prepare();
        // Štrajk alebo obsadená zem v najstaršom štáte zníži výrobu mestských firiem.
        NpcService.city(server).setWorkStop(() -> realm(server).states.isEmpty() ? 0 : 100 * Math.min(90, Unrest.stopped(realm(server).states.getFirst()) + realm(server).states.getFirst().ruin));
        BusinessBan.setSource((srv, player) -> realm(srv).states.stream().anyMatch(s -> s.citizens.containsKey(player) && s.citizens.get(player).businessBan > 0));
    }

    /** Obyvatelia osád z Civilization na území štátu; mesto z Economy patrí najstaršiemu štátu. */
    public static int population(MinecraftServer server, @Nullable State s) {
        var source = GovernanceApi.populationSource();
        int settlers = source == null || s == null ? 0 : Math.max(0, source.applyAsInt(server, GovernanceApi.info(s)));
        Realm realm = realm(server);
        if (!realm.states.isEmpty() && realm.states.getFirst() != s) return settlers;
        long households = 0;
        for (var c : NpcService.snapshot(server).classes()) households += c.households();
        return settlers + (int) (households * GovernanceConfig.peoplePerHousehold());
    }

    /** Spokojnosť osád: 55 je bežný život, každé tri body sú bod nálady štátu, najviac 12. */
    private static int towns(MinecraftServer server, State s) {
        var source = GovernanceApi.moodSource();
        int mood = source == null ? -1 : source.applyAsInt(server, GovernanceApi.info(s));
        return mood < 0 ? 0 : Math.max(-12, Math.min(12, (mood - 55) / 3));
    }

    public static long townTax(MinecraftServer server, UUID state, String account, long wages, int collected) {
        State s = realm(server).byId(state);
        if (s == null || wages <= 0) return 0;
        long paid = Fiscal.town(s, env(server, s), account, wages, collected);
        EconomySavedData.get(server).setDirty();
        GovSavedData.get(server).setDirty();
        return paid;
    }

    /** Stav mesta z Economy, ktorý cítia občania najstaršieho štátu; ostatné štáty zatiaľ vlastné hospodárstvo nemajú. */
    private static Politics.@Nullable Pulse pulse(MinecraftServer server, State s) {
        if (realm(server).states.getFirst() != s) return null;
        var history = NpcService.snapshot(server).history();
        return history.isEmpty() ? null : new Politics.Pulse(history.getLast().fulfilledBps() / 100, history.getLast().employmentBps() / 100);
    }

    /** Správy z pravidiel idú na nástenku a do novín. Cenzúra pustí len tie, ktoré vláde neškodia. */
    private static void deliver(MinecraftServer server, Realm realm) {
        realm.news.forEach((s, all) -> {
            for (Realm.News n : all) {
                if (n.friendly() || s.law(Law.PRESS) < 2) news(server, n.type(), s, n.who(), n.amount());
                if (!n.type().equals("state_law") && !n.type().equals("state_constitution")) notice(server, s, n.type().substring(6), n.who());
            }
        });
        realm.news.clear();
    }

    /** Krátka správa hráčom, ktorí sú občanmi štátu a hrajú. */
    private static void notice(MinecraftServer server, State s, String key, String who) {
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) if (s.isCitizen(sp.getUUID())) sp.sendSystemMessage(Component.translatable("realms_governance.notice." + key, s.name, key.startsWith("tax") ? Component.translatable("realms_governance.tax." + who) : word(who)));
    }

    /** Meno krajiny alebo mestskej firmy zo záznamu ako text, ktorý preloží klient. */
    private static Component word(String who) {
        if (who.startsWith("@")) return Component.translatable("realms_economy.trade.city." + who.substring(1));
        return who.startsWith("#") ? Component.translatable(who.substring(1)) : Component.literal(who);
    }

    private static void border(ServerPlayer sp) {
        State s = at(sp.level(), sp.blockPosition());
        String now = s == null ? "" : s.id.toString(), was = LAST.put(sp.getUUID(), now);
        if (was == null || was.equals(now)) return;
        State old = was.isEmpty() ? null : realm(sp.level().getServer()).byId(UUID.fromString(was));
        if (s != null) sp.sendOverlayMessage(Component.translatable("realms_governance.border.enter", s.name));
        else if (old != null) sp.sendOverlayMessage(Component.translatable("realms_governance.border.leave", old.name));
    }

    // ------------------------------------------------------------------ bloky

    public static String flagAt(ServerLevel level, BlockPos pos) {
        State s = at(level, pos);
        return s == null ? "-" : s.flag.code();
    }

    public static void courtPlaced(ServerPlayer sp, BlockPos pos) {
        State s = at(sp.level(), pos);
        if (s == null || !s.isHead(sp.getUUID())) {
            sp.sendOverlayMessage(Component.translatable("realms_governance.court.outside"));
            return;
        }
        s.courtX = pos.getX();
        s.courtY = pos.getY();
        s.courtZ = pos.getZ();
        s.record(day(sp.level().getServer()), "court");
        GovSavedData.get(sp.level().getServer()).setDirty();
        sp.sendOverlayMessage(Component.translatable("realms_governance.court.placed", s.name));
    }

    /** Štátne bloky na území štátu smie rozbiť len jeho hlava (a hráč v tvorivom režime). */
    public static boolean mayBreak(ServerPlayer sp, BlockPos pos) {
        State s = at(sp.level(), pos);
        return s == null || s.isHead(sp.getUUID()) || sp.gameMode.isCreative();
    }

    /** Rozbitý sudcovský stolec: súd zasadá zasa pri štátnom stole. */
    private static void checkCourt(MinecraftServer server, State s) {
        if (s.courtX == null || s.courtY == null || s.courtZ == null) return;
        BlockPos p = new BlockPos(s.courtX, s.courtY, s.courtZ);
        if (!server.overworld().isLoaded(p) || server.overworld().getBlockState(p).getBlock() instanceof GovBlock b && b.place() == Place.COURT) return;
        s.courtX = s.courtY = s.courtZ = null;
        GovSavedData.get(server).setDirty();
    }

    public static void openBlock(ServerPlayer sp, BlockPos pos, Place place) {
        if (sp.level().dimension() != Level.OVERWORLD) {
            sp.sendOverlayMessage(Component.translatable("realms_governance.open.overworld"));
            return;
        }
        State here = at(sp.level(), pos);
        if (here == null && (place != Place.DESK || realm(sp.level().getServer()).ofHead(sp.getUUID()) != null)) {
            sp.sendOverlayMessage(Component.translatable(place == Place.DESK ? "realms_governance.open.outside" : "realms_governance.open.no_state"));
            return;
        }
        GovMenu.open(sp, place, here == null ? null : here.id, pos, here == null ? Window.STATE : place == Place.BALLOT ? Window.POLITICS : place == Place.TREASURY || place == Place.COURT ? Window.FINANCE : place == Place.ARCHIVE ? Window.SHADOW : place == Place.GLOBE ? Window.WORLD : place == Place.BELL ? Window.UNREST : place == Place.MAP ? Window.MAP : Window.STATE);
    }

    public static void openSeal(ServerPlayer sp) {
        Realm realm = realm(sp.level().getServer());
        State own = realm.ofHead(sp.getUUID());
        // Kto vládu stratil, otvorí pečaťou štát, ktorý založil.
        if (own == null) own = realm.states.stream().filter(s -> s.founder.equals(sp.getUUID())).findFirst().orElse(null);
        if (own == null) sp.sendOverlayMessage(Component.translatable("realms_governance.open.seal_empty"));
        else GovMenu.open(sp, Place.SEAL, own.id, null, Window.STATE);
    }

    // ------------------------------------------------------------------ okno

    public static GovView view(ServerPlayer sp, GovMenu menu) {
        MinecraftServer server = sp.level().getServer();
        GovView v = new GovView();
        State s = realm(server).byId(menu.state());
        v.place = menu.place();
        v.day = day(server);
        v.cost = GovernanceConfig.foundingDeposit();
        v.radius = GovernanceConfig.radius();
        v.population = population(server, s);
        v.funds = EconomyService.account(sp).balance();
        // Kto nemá vklad na účte, zaplatí ho z pokladnice svojej osady.
        if (s == null && v.funds < v.cost && purse(server, sp.getUUID(), v.cost) != null) {
            v.purse = true;
            v.funds = EconomyService.state(server).ledger().balance(purse(server, sp.getUUID(), v.cost));
        }
        if (s == null) return v;
        checkCourt(server, s);
        v.state = s;
        v.head = s.isHead(sp.getUUID());
        v.sovereign = s.founder.equals(sp.getUUID()) && s.constitution.regime == Regime.SOVEREIGN;
        v.treasury = EconomyService.state(server).ledger().balance(s.account());
        for (Motion m : s.motions) if (m.status == Motion.Status.OPEN) v.estimates.put(m.id, Realm.estimate(s, m).percent());
        v.me = s.citizens.getOrDefault(sp.getUUID(), v.me);
        v.propose = Realm.mayPropose(s, sp.getUUID());
        if (Politics.active(s)) v.poll = Politics.poll(s, false);
        if (s.headContested()) {
            v.runners = Politics.runners(s);
            v.headPoll = Politics.poll(s, true);
        }
        for (Citizen c : s.citizens.values()) if (c.party > 0) v.members.merge(c.party, 1, Integer::sum);
        s.citizens.forEach((id, c) -> {
            if (id.equals(sp.getUUID())) return;
            long debt = s.debts.stream().filter(d -> d.who.equals(id.toString()) && d.to.equals(s.account())).mapToLong(d -> d.left).sum();
            v.people.add(new GovView.Who(id.toString(), c.name, c.officeBan, c.businessBan, debt));
        });
        if (realm(server).states.getFirst() == s) v.hoard = Fiscal.hoard(env(server, s), s);
        shadow(v, s, sp);
        if (menu.window() == Window.UNREST) unrest(v, s, sp);
        if (menu.window() == Window.MAP) v.chart = StateMap.view(server, realm(server), s, s.isHead(sp.getUUID()) || s.isCitizen(sp.getUUID()));
        v.league = Diplomacy.league(realm(server), Diplomacy.key(s));
        if (menu.window() == Window.WORLD) StateProperty.view(v, realm(server), s, sp);
        else for (String other : Diplomacy.others(realm(server), s)) {
            // Ostatné okná potrebujú len mená krajín v návrhoch.
            State x = Diplomacy.state(realm(server), other);
            v.lands.add(new GovView.Land(other, x == null ? "@" + other : x.name, x == null, s.constitution.form, "", "", 0, 0, Map.of(), 0, 0, false, "", Map.of(), Map.of()));
        }
        v.imperator = s.founder.equals(sp.getUUID()) && GovernanceConfig.imperator();
        return v;
    }

    /** Zákulisie: vlastné obchody vidí hráč celé, cudzie až od chvíle, keď o nich píšu noviny. */
    private static void shadow(GovView v, State s, ServerPlayer sp) {
        UUID who = sp.getUUID();
        String me = who.toString();
        for (Motion m : s.motions) {
            if (m.status != Motion.Status.OPEN) continue;
            List<Long> prices = new ArrayList<>();
            List<Integer> trails = new ArrayList<>();
            List<Person> all = m.bought.isEmpty() ? Graft.buyable(s, m) : List.of();
            long sum = 0;
            for (int i = 0; i < all.size(); i++) {
                prices.add(sum += Graft.price(all.get(i)));
                trails.add(Graft.trail(all.subList(0, i + 1)));
            }
            boolean mine = s.deals.stream().anyMatch(d -> d.byId.equals(me) && d.kind == Deal.Kind.BRIBE && !d.heads.isEmpty() && m.bought.containsKey(d.heads.getFirst()));
            v.offers.put(m.id, new GovView.Offer(Graft.points(s, m.lobbyFor), Graft.points(s, m.lobbyAgainst), mine, prices, trails));
        }
        if (s.judge != null && s.judge.player == null) for (Suit x : s.suits)
            if (x.status == Suit.Status.OPEN && x.lean == 0 && (x.plaintiffId.equals(me) || x.defendantId.equals(me))) v.judges.put(x.id, Graft.judgePrice(s.judge));
        for (var c : EconomyService.state(sp.level().getServer()).companies().ownedBy(OwnerKind.PLAYER, me)) if (c.active()) v.firms.add(new GovView.Firm(c.id(), c.name()));
        v.spends = who.equals(Realm.decidingPlayer(s, Realm.decider(s, Power.BUDGET)));
        v.keys = s.isHead(who) || s.chancellorIs(who);
        v.probeCost = Graft.probeCost();
        v.probeWait = v.me.probe == 0 ? 0 : Math.max(0, v.me.probe + Graft.PROBE_WAIT - v.day);
        for (Deal d : s.deals.reversed()) {
            boolean mine = d.byId.equals(me), open = d.status != Deal.Status.HIDDEN && d.status != Deal.Status.RUMOUR;
            if (!mine && d.status == Deal.Status.HIDDEN) continue;
            boolean all = mine || open;
            v.cases.add(new GovView.Case(d.id, d.kind, d.status, d.by, all ? d.with : "", all ? d.amount : 0, all ? d.gain : 0, d.day, (int) Math.min(100, d.evidence),
                    mine && d.active() ? Graft.daysLeft(s, d) : -1, d.covers, mine, mine ? Graft.coverCost(d) : 0, mine ? Graft.confessCost(d) : 0));
        }
    }

    /** Stabilita: sprisahanie vidí jeho vodca a po odhalení štát, tajnú službu len vláda, krytie podsvetia len ten, kto kryje. */
    private static void unrest(GovView v, State s, ServerPlayer sp) {
        String me = sp.getUUID().toString();
        Crisis c = Unrest.open(s);
        if (c != null) v.crisis = new GovView.Calm(Unrest.talkChance(s, c), Unrest.crushChance(s, c), Unrest.payCost(s, c), Unrest.stopped(s),
                c.talked < 0 ? 0 : Math.max(0, c.talked + 3 - v.day), c.paid < 0 ? 0 : Math.max(0, c.paid + 3 - v.day), c.crushed == v.day);
        for (Plot p : s.plots) {
            boolean mine = p.leaderId.equals(me);
            if (mine || p.known) v.schemes.add(new GovView.Scheme(p.id, p.leader, s.house(p.house) == null ? "" : s.house(p.house).name, p.support, p.trace, mine));
        }
        v.defence = Unrest.defence(s);
        if (v.keys) {
            v.agency = s.agency;
            for (Agency.Mission m : Agency.Mission.values()) {
                v.chances.add(Agents.chance(s, m));
                v.costs.add(Agents.cost(m));
            }
        }
        for (Gang g : s.gangs) v.gangs.add(new GovView.Band(g.id, g.name, g.kind, g.strength, Mob.weekly(g), g.taken, Mob.raidChance(s, g), Mob.raidCost(), g.raid < 0 ? 0 : Math.max(0, g.raid + Mob.RAID_WAIT - v.day), Mob.patronCost(g), g.patron.equals(me)));
        v.agencyCost = Agents.founding();
        v.houseCost = Nobles.foundCost();
        v.plotUnit = Unrest.unit();
        v.feastUnit = Nobles.unit();
    }

    private static @Nullable UUID uuid(String text) {
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException bad) {
            return null;
        }
    }

    /** Hráč vloží peniaze do pokladnice zo svojho účtu. */
    private static Realm.Refusal deposit(ServerPlayer sp, State s, int amount) {
        MinecraftServer server = sp.level().getServer();
        Ledger ledger = EconomyService.state(server).ledger();
        String from = EconomyService.account(sp).id();
        if (amount <= 0) return Realm.Refusal.AMOUNT;
        if (ledger.balance(from) < amount || !ledger.transfer(TxType.TRANSFER, from, s.account(), amount, "state", null, day(server), EconomyService.time(server)).ok()) return Realm.Refusal.MONEY;
        s.record(day(server), "deposit", sp.getGameProfile().name(), Integer.toString(amount));
        return Realm.Refusal.NONE;
    }

    /** Political Imperator: nové peniaze vydá centrálna banka ako pri cisárskej pečati Economy. */
    private static Realm.Refusal mint(ServerPlayer sp, State s, int amount) {
        MinecraftServer server = sp.level().getServer();
        if (!s.founder.equals(sp.getUUID())) return Realm.Refusal.NOT_HEAD;
        if (!s.imperator.on || !GovernanceConfig.imperator()) return Realm.Refusal.CHEATS_OFF;
        if (amount <= 0 || !EconomyService.state(server).ledger().transfer(TxType.OPERATOR, Ledger.ISSUANCE, s.account(), amount, "imperator", null, day(server), EconomyService.time(server)).ok()) return Realm.Refusal.AMOUNT;
        s.record(day(server), "cheat.mint", Integer.toString(amount));
        return Realm.Refusal.NONE;
    }

    public static void handle(ServerPlayer sp, GovMenu menu, GovNetwork.Action action, GovNetwork.Request r) {
        MinecraftServer server = sp.level().getServer();
        if (action == GovNetwork.Action.FOUND) {
            GovView.Draft d = r.draft();
            if (menu.state() != null || menu.pos() == null || d == null || d.constitution == null || d.flag == null) return;
            tell(menu, found(sp, menu, d), "founded");
            return;
        }
        Realm realm = realm(server);
        State s = realm.byId(menu.state());
        if (s == null) return;
        UUID who = sp.getUUID();
        long day = day(server);
        Realm.Refusal out = PeopleLink.around(server, s, () -> switch (action) {
            case RENAME -> realm.rename(s, who, r.text());
            case FLAG -> {
                GovView.Draft d = r.draft();
                yield d == null || d.flag == null ? Realm.Refusal.NOT_FOUND : realm.setFlag(s, who, d.flag, day);
            }
            case AMEND -> {
                GovView.Draft d = r.draft();
                yield d == null || d.constitution == null ? Realm.Refusal.NOT_FOUND : realm.amend(s, who, d.constitution, day);
            }
            case CHANCELLOR -> realm.appoint(s, who, Motion.Kind.CHANCELLOR, r.number(), day);
            case JUDGE -> realm.appoint(s, who, Motion.Kind.JUDGE, r.number(), day);
            case WITHDRAW -> realm.withdraw(s, who, r.number());
            case FORCE -> realm.force(s, who, r.number(), day);
            case CITIZEN -> realm.citizenship(s, who, sp.getGameProfile().name(), day);
            case PARTY -> {
                GovView.Draft d = r.draft();
                yield d == null ? Realm.Refusal.NOT_FOUND : realm.foundParty(s, who, d.name, d.color, d.order, d.market, day);
            }
            case JOIN -> realm.joinParty(s, who, r.number(), day);
            case LEAVE -> realm.leaveParty(s, who, day);
            case PROGRAM -> {
                GovView.Draft d = r.draft();
                yield d == null ? Realm.Refusal.NOT_FOUND : realm.program(s, who, d.order, d.market, day);
            }
            case CAMPAIGN -> campaign(sp, realm, s, r.number(), day);
            case VOTE -> realm.vote(s, who, r.number(), false);
            case VOTE_HEAD -> realm.vote(s, who, r.number(), true);
            case LAW -> r.number() < 0 || r.number() / 10 >= Law.values().length ? Realm.Refusal.NOT_FOUND : realm.law(s, who, Law.values()[r.number() / 10], r.number() % 10, day);
            case LINE -> realm.line(s, who, r.number(), r.text().equals("yes"), day);
            case CONFIDENCE -> realm.confidence(s, who, day);
            case COALITION -> realm.coalition(s, who, r.number(), day);
            case CALL -> realm.call(s, who, day);
            case TAX -> r.number() < 0 || r.number() / 100 >= Tax.values().length ? Realm.Refusal.NOT_FOUND : realm.tax(s, who, Tax.values()[r.number() / 100], r.number() % 100, day);
            case BUDGET -> {
                Map<Spend, Integer> parts = new java.util.EnumMap<>(Spend.class);
                String[] all = r.text().split(",");
                boolean bad = all.length != Spend.values().length;
                for (int i = 0; !bad && i < all.length; i++) {
                    if (all[i].matches("\\d{1,3}")) parts.put(Spend.values()[i], Integer.parseInt(all[i]));
                    else bad = true;
                }
                yield bad ? Realm.Refusal.NOT_FOUND : realm.budget(s, who, parts, day);
            }
            case GRANT -> {
                Spend to = java.util.Arrays.stream(Spend.values()).filter(x -> x.name().equals(r.text())).findFirst().orElse(null);
                yield to == null || realm.states.getFirst() != s ? Realm.Refusal.NOT_FOUND : realm.grant(s, who, to, r.number(), env(server, s));
            }
            case DEPOSIT -> deposit(sp, s, r.number());
            case SUE -> uuid(r.text()) == null ? Realm.Refusal.NOT_FOUND : realm.sue(s, who, uuid(r.text()), r.number(), env(server, s));
            case ANSWER -> realm.answer(s, who, r.number(), r.text().equals("yes"));
            case PARDON -> uuid(r.text()) == null ? Realm.Refusal.NOT_FOUND : realm.pardon(s, who, uuid(r.text()), day);
            case CHEAT -> {
                Realm.Cheat c = java.util.Arrays.stream(Realm.Cheat.values()).filter(x -> x.name().equals(r.text())).findFirst().orElse(null);
                yield c == null ? Realm.Refusal.NOT_FOUND : !GovernanceConfig.imperator() ? Realm.Refusal.CHEATS_OFF : realm.cheat(s, who, c, r.number(), day);
            }
            case MINT -> mint(sp, s, r.number());
            case LOBBY -> {
                String[] t = r.text().split(",");
                yield t.length != 2 || !t[0].matches("\\d{1,9}") ? Realm.Refusal.NOT_FOUND : realm.lobby(s, who, Integer.parseInt(t[0]), t[1].equals("yes"), r.number(), env(server, s));
            }
            case BRIBE -> {
                String[] t = r.text().split(",");
                yield t.length != 2 || !t[0].matches("\\d{1,9}") ? Realm.Refusal.NOT_FOUND : realm.bribe(s, who, Integer.parseInt(t[0]), t[1].equals("yes"), r.number(), env(server, s));
            }
            case BRIBE_JUDGE -> realm.bribeJudge(s, who, r.number(), env(server, s));
            case CONTRACT -> {
                String[] t = r.text().split(",");
                yield t.length != 2 || !t[1].matches("\\d{1,3}") ? Realm.Refusal.NOT_FOUND : realm.contract(s, who, t[0], r.number(), Integer.parseInt(t[1]), env(server, s));
            }
            case SKIM -> realm.skim(s, who, r.number(), env(server, s));
            case COVER -> realm.cover(s, who, r.number(), env(server, s));
            case CONFESS -> realm.confess(s, who, r.number(), env(server, s));
            case PROBE -> realm.probe(s, who, env(server, s));
            case TREATY -> {
                String[] t = r.text().split(",");
                Treaty.Kind kind = t.length != 2 ? null : java.util.Arrays.stream(Treaty.Kind.values()).filter(x -> x.name().equals(t[1])).findFirst().orElse(null);
                yield kind == null ? Realm.Refusal.NOT_FOUND : realm.treaty(s, who, t[0], kind, r.number(), day);
            }
            case DUTY -> realm.duty(s, who, r.text(), r.number(), day);
            case EMBARGO -> realm.embargo(s, who, r.text(), r.number() == 1, day);
            case LEAGUE -> realm.league(s, who, r.number(), r.text(), day);
            case GIFT -> realm.gift(s, who, r.text(), r.number(), env(server, s));
            case SHARES -> realm.states.getFirst() != s ? Realm.Refusal.NOT_FOUND : StateProperty.shares(FinanceService.ctx(server), s, who, r.text(), r.number());
            case SEIZE -> realm.states.getFirst() != s ? Realm.Refusal.NOT_FOUND : StateProperty.seize(FinanceService.ctx(server), realm, s, who, r.text(), r.number());
            case TRUST -> realm.states.getFirst() != s ? Realm.Refusal.NOT_FOUND : StateProperty.trust(FinanceService.ctx(server), s, who, r.text(), r.number());
            case BOND -> {
                String[] t = r.text().split(",");
                yield realm.states.getFirst() != s || t.length != 2 || !t[0].matches("\\d{1,4}") || !t[1].matches("\\d{1,3}") ? Realm.Refusal.NOT_FOUND
                        : StateProperty.bond(FinanceService.ctx(server), CapitalConfig.rules(), CapitalService.state(server), s, who, r.number(), Integer.parseInt(t[0]), Integer.parseInt(t[1]));
            }
            case ACCEPT -> realm.accept(s, who, day);
            case TALK -> realm.talk(s, who, day);
            case APPEASE -> realm.appease(s, who, env(server, s));
            case CRUSH -> realm.crush(s, who, day);
            case RALLY -> realm.rally(s, who, r.number(), env(server, s));
            case LAUNCH -> realm.launch(s, who, day);
            case ARREST -> realm.arrest(s, who, r.number(), day);
            case AGENCY -> realm.agency(s, who, r.number(), env(server, s));
            case MISSION -> r.number() < 0 || r.number() >= Agency.Mission.values().length ? Realm.Refusal.NOT_FOUND : realm.mission(s, who, Agency.Mission.values()[r.number()], r.text(), env(server, s));
            case RAID -> realm.raid(s, who, r.number(), env(server, s));
            case PATRON -> realm.patron(s, who, r.number(), env(server, s));
            case TITLE -> realm.title(s, who, r.number(), r.text().equals("up"), day);
            case HOUSE -> realm.foundHouse(s, who, r.text(), env(server, s));
            case FEAST -> realm.feast(s, who, r.number(), env(server, s));
            case WED -> realm.wed(s, who, r.number(), day);
            case HAND_OVER -> realm.handOver(s, who, day);
            case CLAIM -> StateMap.at(r.text()) == null ? Realm.Refusal.NOT_FOUND : realm.claim(s, who, StateMap.at(r.text())[0], StateMap.at(r.text())[1], env(server, s));
            case PROVINCE -> {
                String[] t = r.text().split(",", 3);
                int[] at = t.length != 3 ? null : StateMap.at(t[0] + "," + t[1]);
                yield at == null ? Realm.Refusal.NOT_FOUND : realm.province(s, who, t[2], at[0], at[1], day);
            }
            case ASSIGN -> StateMap.at(r.text()) == null ? Realm.Refusal.NOT_FOUND : realm.assign(s, who, r.number(), StateMap.at(r.text())[0], StateMap.at(r.text())[1]);
            case RULE -> r.number() < 0 || r.number() % 10 >= Province.Rule.values().length ? Realm.Refusal.NOT_FOUND : realm.rule(s, who, r.number() / 10, Province.Rule.values()[r.number() % 10], day);
            case GOVERNOR -> realm.governor(s, who, r.number(), day);
            case RECRUIT -> {
                Corps.Kind kind = java.util.Arrays.stream(Corps.Kind.values()).filter(x -> x.name().equals(r.text())).findFirst().orElse(null);
                yield kind == null ? Realm.Refusal.NOT_FOUND : realm.recruit(s, who, kind, r.number(), env(server, s));
            }
            case MARCH -> StateMap.at(r.text()) == null ? Realm.Refusal.NOT_FOUND : realm.march(s, who, r.number(), StateMap.at(r.text())[0], StateMap.at(r.text())[1]);
            case DISBAND -> realm.disband(s, who, r.number(), day);
            case WAR -> r.number() < 0 || r.number() >= War.Aim.values().length ? Realm.Refusal.NOT_FOUND : realm.war(s, who, r.text(), War.Aim.values()[r.number()], day);
            case PEACE -> r.number() < 0 || r.number() % 10 >= War.Peace.values().length ? Realm.Refusal.NOT_FOUND : realm.peace(s, who, r.number() / 10, War.Peace.values()[r.number() % 10], env(server, s));
            case ANSWER_PEACE -> realm.answerPeace(s, who, r.number(), r.text().equals("yes"), env(server, s));
            case FOUND, SWITCH -> Realm.Refusal.NOT_FOUND;
        });
        boolean waits = switch (action) {
            case AMEND, CHANCELLOR, JUDGE, LAW, TAX, BUDGET, TREATY, DUTY, EMBARGO, LEAGUE, WAR -> out == Realm.Refusal.NONE && s.motions.getLast().status == Motion.Status.OPEN;
            default -> false;
        };
        tell(menu, out, waits ? "proposed" : action.name().toLowerCase(java.util.Locale.ROOT));
        // Poctivý sudca úplatok ohlási, márne vyšetrovanie či neúspešný zásah niečo stáli; aj to treba uložiť.
        if (out != Realm.Refusal.NONE && out != Realm.Refusal.HONEST && out != Realm.Refusal.CLEAN && out != Realm.Refusal.FAILED) return;
        deliver(server, realm);
        switch (action) {
            case SHARES, SEIZE, TRUST, BOND -> CapitalService.changed(server);
            default -> EconomySavedData.get(server).setDirty();
        }
        GovSavedData.get(server).setDirty();
    }

    /** Kampaň platí hráč zo svojho účtu ľuďom v meste (tlačiari, pomocníci); peniaze nezaniknú. */
    private static Realm.Refusal campaign(ServerPlayer sp, Realm realm, State s, int amount, long day) {
        MinecraftServer server = sp.level().getServer();
        Realm.Refusal no = realm.mayCampaign(s, sp.getUUID(), amount, day);
        if (no != Realm.Refusal.NONE) return no;
        EconomyState eco = EconomyService.state(server);
        String to = NpcService.city(server).groupsOf(HouseholdClass.MIDDLE).stream().map(HouseholdGroup::accountId).filter(eco.ledger()::hasAccount).findFirst().orElse(Ledger.TREASURY);
        String from = EconomyService.account(sp).id();
        if (eco.ledger().balance(from) < amount || !eco.ledger().transfer(TxType.TRANSFER, from, to, amount, "campaign", null, day, EconomyService.time(server)).ok()) return Realm.Refusal.MONEY;
        realm.campaign(s, sp.getUUID(), amount);
        EconomySavedData.get(server).setDirty();
        return Realm.Refusal.NONE;
    }

    private static void tell(GovMenu menu, Realm.Refusal out, String done) {
        boolean ok = out == Realm.Refusal.NONE;
        menu.say("realms_governance." + (ok ? "done." + done : "refusal." + out.name().toLowerCase(java.util.Locale.ROOT)), ok);
    }

    /** Založenie: najprv sa overia pravidlá, potom vklad prejde do pokladnice a až potom vznikne štát. */
    private static Realm.Refusal found(ServerPlayer sp, GovMenu menu, GovView.Draft d) {
        MinecraftServer server = sp.level().getServer();
        BlockPos pos = menu.pos();
        Realm realm = realm(server);
        int radius = GovernanceConfig.radius(), cost = GovernanceConfig.foundingDeposit();
        Realm.Refusal no = realm.check(sp.getUUID(), d.name, pos.getX(), pos.getZ(), radius);
        if (no != Realm.Refusal.NONE) return no;
        String from = EconomyService.account(sp).id();
        EconomyState eco = EconomyService.state(server);
        if (eco.ledger().balance(from) < cost) {
            String town = purse(server, sp.getUUID(), cost);
            if (town == null) return Realm.Refusal.MONEY;
            from = town;
        }
        long day = day(server);
        State s = PeopleLink.founding(server, pos.getX(), pos.getZ(), radius, () -> realm.found(sp.getUUID(), sp.getGameProfile().name(), d.name, d.constitution, d.flag, pos.getX(), pos.getY(), pos.getZ(), radius, population(server, null), day));
        eco.ledger().openAccount(s.account(), AccountKind.CITY, sp.getUUID().toString(), s.name, day);
        if (cost > 0 && !eco.ledger().transfer(TxType.TRANSFER, from, s.account(), cost, "state", null, day, EconomyService.time(server)).ok()) {
            realm.states.remove(s);
            return Realm.Refusal.MONEY;
        }
        menu.founded(s.id);
        news(server, "state_founded", s, "", 0);
        EconomySavedData.get(server).setDirty();
        GovSavedData.get(server).setDirty();
        return Realm.Refusal.NONE;
    }

    /** Verejná správa do denníka udalostí; odtiaľ ju berie nástenka a noviny. */
    private static void news(MinecraftServer server, String type, State s, String who, long amount) {
        EconomyService.state(server).events().record(day(server), type, EventVisibility.PUBLIC, s.account(), amount, Map.of("name", s.name, "who", who));
        EconomySavedData.get(server).setDirty();
    }
}
