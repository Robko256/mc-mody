package sk.realms.civilization.world;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.content.DenBlock;
import sk.realms.civilization.core.Act;
import sk.realms.civilization.core.Admin;
import sk.realms.civilization.core.Budget;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Drink;
import sk.realms.civilization.core.House;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Look;
import sk.realms.civilization.core.Names;
import sk.realms.civilization.core.Purses;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Secret;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Stock;
import sk.realms.civilization.core.Workplace;
import sk.realms.economy.capital.BondBook;
import sk.realms.economy.capital.TraceBook;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Loan;
import sk.realms.economy.world.CapitalService;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.FinanceService;
import sk.realms.economy.world.NpcService;

/**
 * Kamenný palác na serveri: večer, hostia, mzdy a dlhy ľudí domu, reči zo skutočných faktov hry, schôdzky v pivnici a nátlak.
 * Pravidlá sú v {@link House}, peniaze vedie výlučne kniha Economy. Dovnútra smie len ten, kto má osemnásť.
 */
public final class HouseService {
    /** Dom je otvorený od konca práce do polnoci. */
    static final int FROM = WorkService.EVENING, TO = 18_000;
    /** Koľko hostí z mesta dostane postavu. */
    private static final int SHOWN = 10;
    private static final int MEETING_EVERY = 3, OFFER_DAYS = 4, LETTER_DAYS = 3, SHUT_DAYS = 3;
    private static final int LIMIT = 85;

    private HouseService() {
    }

    // ------------------------------------------------------------------ dom

    /** Palác osady; druhý sa stavať nedá. */
    public static Site palace(CivilizationState state, Settlement s) {
        for (Site x : state.sitesOf(s.id())) if (x.working() && x.kind() == Blueprint.Kind.PALACE) return x;
        return null;
    }

    static Ledger ledger(MinecraftServer server) { return EconomyService.state(server).ledger(); }

    /** Účet, na ktorý ide tržba: firma typu nevestinec, inak pokladnica osady. */
    public static String account(MinecraftServer server, Settlement s, Site x) {
        Company c = x.workplace().company.isEmpty() ? null : MoneyService.company(server, s, x.workplace().company);
        return c == null || c.type() != CompanyType.BROTHEL ? Purses.treasury(s) : c.accountId();
    }

    static boolean transfer(MinecraftServer server, String from, String to, long sum, String memo) {
        return sum > 0 && !from.equals(to) && ledger(server).transfer(TxType.TRANSFER, from, to, sum, "realms_civilization.tx." + memo, null, CivilizationService.day(server), CivilizationService.time(server)).ok();
    }

    /** Domácnosti mesta, ktoré majú z čoho minúť; prvá je najbohatšia. */
    static String town(MinecraftServer server) {
        return NpcService.city(server).groups().stream().map(g -> g.accountId()).max(Comparator.comparingLong(a -> ledger(server).balance(a))).orElse("");
    }

    static String cityTreasury(MinecraftServer server) { return FinanceService.ctx(server).cityTreasury(); }

    /** Prečo dom dnes neotvorí; prázdne = otvorí. */
    public static String closedWhy(MinecraftServer server, Settlement s, Site x) {
        House h = x.workplace().house();
        if (!CivilizationConfig.underworld()) return "realms_civilization.den.off";
        if (!s.budget().open) return "realms_civilization.money.no_account";
        if (h.shut >= CivilizationService.day(server)) return "realms_civilization.den.shut";
        if (h.workers.isEmpty()) return "realms_civilization.den.nobody";
        return h.open ? "" : "realms_civilization.den.dark";
    }

    /** Klik na lampáš: majiteľ dom otvorí alebo zavrie. {@code false} = lampáš nepatrí palácu tohto hráča. */
    public static boolean lantern(ServerPlayer player, BlockPos pos) {
        MinecraftServer server = player.level().getServer();
        CivilizationState state = CivilizationService.state(server);
        Settlement s = player.level() != server.overworld() ? null : state.at(pos).orElse(null);
        Site x = s == null ? null : palace(state, s);
        var box = x == null ? null : x.box();
        if (box == null || !box.isInside(pos) || !s.owner().equals(player.getUUID())) return false;
        String problem = toggle(server, s, x);
        player.sendSystemMessage(Component.translatable(problem.isEmpty() ? x.workplace().house().open ? "realms_civilization.den.opened" : "realms_civilization.den.closed" : problem));
        return true;
    }

    private static String toggle(MinecraftServer server, Settlement s, Site x) {
        House h = x.workplace().house();
        h.open = !h.open;
        String why = h.open ? closedWhy(server, s, x) : "";
        if (!why.isEmpty()) h.open = false;
        lamps(server.overworld(), x);
        CivilizationService.dirty(server);
        return why;
    }

    // ------------------------------------------------------------------ priestor

    /** Miesta v pláne paláca: poloha voči počiatku a strana, na ktorú je blok otočený. */
    private record Place(BlockPos at, Direction face) {
    }

    private record Hall(List<Place> stage, List<Place> bar, List<Place> seats, List<BlockPos> lamps, BlockPos book) {
    }

    private static final Map<String, Hall> HALLS = new ConcurrentHashMap<>();

    private static Hall hall(Site x) {
        return HALLS.computeIfAbsent(x.plan() + x.facing(), k -> {
            Hall h = new Hall(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), Blueprint.get(x.plan()).desk(BlockPos.ZERO, x.facing()));
            for (Blueprint.Part p : Blueprint.get(x.plan()).layout(x.facing())) {
                BlockState b = p.state();
                if (!b.hasProperty(HorizontalDirectionalBlock.FACING)) continue;
                Place at = new Place(p.at(), b.getValue(HorizontalDirectionalBlock.FACING));
                if (b.is(CivContent.STAGE.get())) h.stage.add(at);
                else if (b.is(CivContent.DEN_BAR.get())) h.bar.add(at);
                else if (b.is(CivContent.RED_LANTERN.get())) h.lamps.add(p.at());
                else if (p.at().getY() == 1 && net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath().equals("biz_seat")) h.seats.add(at);
            }
            return h;
        });
    }

    private static BlockPos centre(Site x) {
        int a = 0, c = 0;
        List<Place> stage = hall(x).stage;
        for (Place p : stage) {
            a += p.at.getX();
            c += p.at.getZ();
        }
        return x.origin().offset(Math.round((float) a / stage.size()), 1, Math.round((float) c / stage.size()));
    }

    /** Stred pódia vo svete (pre scenár snímok). */
    public static BlockPos stage(Site x) { return centre(x); }

    /** Strana, na ktorú je pódium otočené k sále. */
    public static Direction stageFace(Site x) { return hall(x).stage.getFirst().face; }

    /** Lampáše svietia, len kým je otvorené. */
    private static void lamps(ServerLevel level, Site x) {
        if (Blueprint.own(x.plan())) return;
        boolean lit = x.workplace().house().open;
        for (BlockPos p : hall(x).lamps) {
            BlockPos at = x.origin().offset(p);
            if (!level.isLoaded(at)) continue;
            BlockState b = level.getBlockState(at);
            if (b.is(CivContent.RED_LANTERN.get()) && b.getValue(DenBlock.OPEN) != lit) level.setBlock(at, b.setValue(DenBlock.OPEN, lit), 3);
        }
    }

    private static boolean free(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP);
    }

    private static BlockPos near(ServerLevel level, BlockPos at, int range, java.util.Collection<BlockPos> taken) {
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-range, 0, -range), at.offset(range, 0, range))) {
            if ((best == null || p.distSqr(at) < best.distSqr(at)) && !taken.contains(p) && free(level, p)) best = p.immutable();
        }
        return best;
    }

    /** Rozmiestni ľudí domu a hostí. Beží len pri hráčovi, inak večer ostáva záznamom. */
    private static void arrange(ServerLevel level, Settlement s, Site x) {
        House h = x.workplace().house();
        Hall hall = hall(x);
        if (hall.stage.isEmpty() || !level.isLoaded(centre(x))) return;
        BlockPos o = x.origin(), centre = centre(x);
        Direction front = hall.stage.getFirst().face;
        BlockPos crowd = centre.relative(front, 7);
        List<BlockPos> taken = new ArrayList<>();
        CivilizationState state = CivilizationService.state(level.getServer());
        List<UUID> dancers = new ArrayList<>(), companions = new ArrayList<>();
        int music = 0, bar = 0;
        Direction side = front.getClockWise();
        for (var e : h.workers.entrySet()) {
            if (state.citizen(e.getKey()) == null) continue;
            switch (e.getValue().post) {
                case DANCER -> dancers.add(e.getKey());
                case COMPANION -> companions.add(e.getKey());
                case MUSICIAN -> {
                    BlockPos at = centre.relative(front, -1).relative(side, music % 2 == 0 ? 3 : -3);
                    if (music < 2) put(h, taken, e.getKey(), at, crowd, music == 0 ? Act.LUTE : Act.DRUM, false);
                    music++;
                }
                case BARTENDER -> {
                    if (bar < hall.bar.size()) {
                        Place p = hall.bar.get((bar * 2 + 1) % hall.bar.size());
                        BlockPos at = o.offset(p.at).relative(p.face.getOpposite());
                        put(h, taken, e.getKey(), free(level, at) ? at : near(level, at, 2, taken), o.offset(p.at).relative(p.face), Act.POUR, false);
                    }
                    bar++;
                }
                case BOUNCER -> {
                    BlockPos door = Blueprint.get(x.plan()).entrance(o, x.facing()).relative(x.facing().getOpposite(), 3).relative(x.facing().getClockWise(), 2);
                    put(h, taken, e.getKey(), near(level, door.atY(o.getY() + 1), 2, taken), door.relative(x.facing(), 3), Act.STAND_GUARD, false);
                }
                case MANAGER -> put(h, taken, e.getKey(), near(level, o.offset(hall.book), 2, taken), o.offset(hall.book), Act.WRITE, false);
            }
        }
        int n = dancers.size();
        for (int i = 0; i < Math.min(n, 5); i++) {
            boolean pair = n >= 4 && i < 2 || n == 2;
            BlockPos at = pair ? centre.relative(side, i == 0 ? -1 : 0) : centre.relative(front).relative(side, n == 3 ? (i - 1) * 2 : 0);
            if (n >= 4 && !pair) at = centre.relative(front).relative(side, i == 2 ? -3 : i == 3 ? 2 : 3);
            put(h, taken, dancers.get(i), at, pair ? centre.relative(side, i == 0 ? 0 : -1) : crowd, pair ? i == 0 ? Act.PAIR_LEAD : Act.PAIR_FOLLOW : Act.DANCE_WAVE, false);
        }
        List<Place> seats = new ArrayList<>(hall.seats);
        seats.sort(Comparator.comparingDouble(p -> o.offset(p.at).distSqr(centre)));
        List<UUID> guests = new ArrayList<>();
        for (Citizen c : s.visitors) guests.add(c.id());
        for (UUID id : h.present) guests.add(id);
        Collections.shuffle(guests, new Random(x.id().getLeastSignificantBits()));
        int seat = 0;
        for (UUID id : guests) {
            // Každý tretí stojí, inak by sála sedela ako v divadle.
            if (seat < seats.size() && Math.floorMod(id.hashCode(), 3) != 0) {
                Place p = seats.get(seat++);
                put(h, taken, id, o.offset(p.at), o.offset(p.at).relative(p.face, 3), Act.SWAY, true);
            } else put(h, taken, id, near(level, centre.relative(front, 4 + Math.floorMod(id.hashCode(), 3)).relative(side, Math.floorMod(id.hashCode() >> 4, 7) - 3), 3, taken), centre, Act.SWAY, false);
        }
        for (UUID id : companions) {
            BlockPos at = seat > 0 ? o.offset(seats.get(Math.floorMod(id.hashCode(), seat)).at) : crowd;
            put(h, taken, id, near(level, at, 2, taken), at, Act.TALK, false);
        }
    }

    private static void put(House h, List<BlockPos> taken, UUID who, BlockPos at, BlockPos face, Act act, boolean seat) {
        if (at == null) return;
        taken.add(at);
        h.floor.put(who, new House.Spot(at, face, act, seat));
    }

    /** Kde má byť tento človek dnes večer v paláci; {@code null} = nikde. */
    static House.Spot spot(CivilizationState state, Settlement s, UUID who) {
        Site x = palace(state, s);
        return x == null || x.workplace().house == null ? null : x.workplace().house.floor.get(who);
    }

    /** Čo má práve predvádzať. */
    static Act act(CivilizationState state, Settlement s, UUID who, long time) {
        Site x = palace(state, s);
        House.Spot at = x == null ? null : x.workplace().house().floor.get(who);
        if (at == null) return Act.NONE;
        House h = x.workplace().house();
        House.Worker w = h.workers.get(who);
        return Act.now(at.act(), time / 20, Math.floorMod(who.hashCode(), 1000), h.nights.isEmpty() ? 50 : h.nights.getFirst().mood(), w == null ? 0 : w.misery);
    }

    // ------------------------------------------------------------------ sekunda

    static void second(ServerLevel level, Settlement s, Site x, int clock, long day) {
        MinecraftServer server = level.getServer();
        Workplace w = x.workplace();
        House h = w.house();
        sync(CivilizationService.state(server), s, x);
        boolean open = closedWhy(server, s, x).isEmpty();
        w.status = open ? Workplace.Status.OPEN_HOUSE : Workplace.Status.SHUT_HOUSE;
        if (server.getTickCount() % 100 < 20) lamps(level, x);
        if (!open || clock < FROM || clock >= TO) {
            clear(level, s, h);
            return;
        }
        if (h.nights.isEmpty() || h.nights.getFirst().day() < day) evening(level, s, x, day);
        if (Blueprint.own(x.plan())) return;
        if (h.floor.isEmpty() && level.players().stream().anyMatch(p -> p.blockPosition().distSqr(x.origin()) < 64 * 64)) arrange(level, s, x);
        if (!h.floor.isEmpty() && h.count(House.Post.MUSICIAN) > 0) music(level, centre(x), level.getGameTime());
    }

    private static void clear(ServerLevel level, Settlement s, House h) {
        if (h.floor.isEmpty() && s.visitors.isEmpty() && h.present.isEmpty()) return;
        h.floor.clear();
        h.present.clear();
        for (Citizen c : s.visitors) CivilizationService.discardBody(level, c);
        s.visitors.clear();
    }

    /** Ľudia domu a ich povolanie musia sedieť; kto z osady odišiel, v dome nie je. */
    private static void sync(CivilizationState state, Settlement s, Site x) {
        House h = x.workplace().house();
        h.workers.keySet().removeIf(id -> {
            Citizen c = state.citizen(id);
            return c == null || !c.settlement().equals(s.id()) || !House.mayEnter(c);
        });
        for (UUID id : h.workers.keySet()) {
            Citizen c = state.citizen(id);
            if (c.job() == Job.HOST && x.id().equals(c.work())) continue;
            if (c.job() != Job.NONE && h.workers.get(id).bond == null && c.chosen()) continue;
            c.setJob(Job.HOST);
            c.setWork(x.id());
            c.setChosen(true);
        }
        h.workers.entrySet().removeIf(e -> state.citizen(e.getKey()).job() != Job.HOST);
        for (Citizen c : state.citizensOf(s)) if (c.job() == Job.HOST && !h.workers.containsKey(c.id())) {
            c.setJob(Job.NONE);
            c.setChosen(false);
        }
    }

    /** Pesnička v rytme 120 úderov za minútu: basa, akordy a melódia. */
    private static final int[] BASS = {0, 0, 5, 5, 7, 7, 3, 3}, TUNE = {12, 15, 19, 17, 15, 12, 10, 12, 15, 19, 22, 19, 17, 15, 14, 10};

    private static void music(ServerLevel level, BlockPos at, long time) {
        // Volá sa raz za sekundu, takže naraz naplánuje dva údery; druhý zahrá nižší hlas.
        int bar = (int) (time / 20 % 16);
        float up = (float) Math.pow(2, (TUNE[bar] - 12) / 12.0), low = (float) Math.pow(2, (BASS[bar / 2] - 12) / 12.0);
        level.playSound(null, at, SoundEvents.NOTE_BLOCK_GUITAR.value(), SoundSource.RECORDS, 1.1F, up);
        level.playSound(null, at, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.RECORDS, 1.0F, low * 2);
        level.playSound(null, at, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.RECORDS, 0.6F, 1);
        if (bar % 4 == 1) level.sendParticles(ParticleTypes.NOTE, at.getX() + 0.5, at.getY() + 2.4, at.getZ() + 0.5, 1, 1.5, 0.2, 1.5, 0.5);
    }

    // ------------------------------------------------------------------ večer

    private static List<ItemStackTemplate> drinks() {
        List<ItemStackTemplate> out = new ArrayList<>();
        for (Drink d : Drink.values()) out.add(new ItemStackTemplate(d.item()));
        return out;
    }

    /** Večer sa počíta naraz: kto prišiel, čo minul a čo dom začul. Druhý raz za deň nič nespraví. */
    public static void evening(ServerLevel level, Settlement s, Site x, long day) {
        MinecraftServer server = level.getServer();
        House h = x.workplace().house();
        if (!closedWhy(server, s, x).isEmpty() || !h.nights.isEmpty() && h.nights.getFirst().day() >= day) return;
        CivilizationState state = CivilizationService.state(server);
        Random r = new Random(x.id().getLeastSignificantBits() ^ day * 0x9E3779B97F4A7C15L);
        long wage = MoneyService.cityWage(server);
        Purses.Bank bank = MoneyService.bank(server);
        List<Citizen> people = state.citizensOf(s);
        Purses.reconcile(bank, s, people);
        List<House.Guest> guests = new ArrayList<>();
        for (Citizen c : people) {
            if (!House.mayEnter(c) || c.laid() || c.job() == Job.HOST || c.job() == Job.GUARD || r.nextInt(100) >= 35) continue;
            guests.add(new House.Guest(c.fullName(), Math.min(wage, c.purse() / 4), c.id()));
        }
        // Z mesta príde, koho mesto uživí: dokopy nikdy viac, než tam na účte je.
        String town = town(server);
        long left = ledger(server).balance(town) / 4;
        Map<String, Citizen> faces = new HashMap<>();
        for (int i = 0; i < House.SEATS; i++) {
            boolean female = r.nextInt(3) == 0;
            Citizen c = new Citizen(new UUID(r.nextLong(), r.nextLong()), s.id(), Names.first(r, female), Names.surname(r, female), female, Look.random(r, female), 22 + r.nextInt(36), CivilizationService.time(level.getServer()), Role.GUEST);
            long money = Math.min(left, wage * (30 + r.nextInt(170)) / 100);
            left -= money;
            faces.put(c.fullName(), c);
            guests.add(new House.Guest(c.fullName(), money, null));
        }
        Collections.shuffle(guests, r);
        long stock = 0;
        for (ItemStackTemplate d : drinks()) stock += s.stock().count(d);
        House.Evening e = h.evening(guests, (int) Math.min(stock, 10_000), wage, day, r);
        long pour = e.night().drinks();
        for (ItemStackTemplate d : drinks()) pour -= s.stock().take(d, (int) Math.min(pour, s.stock().count(d)), Stock.Reason.SERVED, day);
        x.workplace().today = e.night().drinks();
        clear(level, s, h);
        String to = account(server, s, x);
        Map<Citizen, Long> dues = new LinkedHashMap<>();
        long city = 0, taken = 0;
        for (House.Tab t : e.tabs()) {
            if (t.guest().resident() == null) {
                city += t.pays();
                if (s.visitors.size() < SHOWN) s.visitors.add(faces.get(t.guest().name()));
            } else {
                dues.merge(state.citizen(t.guest().resident()), t.pays(), Long::sum);
                h.present.add(t.guest().resident());
            }
        }
        if (transfer(server, town, to, city, "house")) taken += city;
        long own = dues.values().stream().mapToLong(Long::longValue).sum();
        if (own > 0 && Purses.collect(bank, s, to, TxType.TRANSFER, dues, "realms_civilization.tx.house")) taken += own;
        // Zatajená časť skončí u majiteľa; v knihe domu po nej ostane len rozdiel medzi výčapom a tržbou.
        // Kto si nemá z čoho dať, pije na dlh, kým mu dom verí.
        for (Citizen c : people) if (House.mayEnter(c) && !c.laid() && c.job() != Job.HOST && c.job() != Job.GUARD && c.purse() < wage / 2 && (c.mood < 45 || c.habit.level >= sk.realms.civilization.core.Habits.OPEN) && r.nextInt(100) < 25) {
            for (ItemStackTemplate d : drinks()) if (s.stock().count(d) > 0 && h.credit(c.id(), Math.max(1, wage * 9 / 100), wage * 3, day)) {
                s.stock().take(d, 1, Stock.Reason.SERVED, day);
                break;
            }
        }
        long hidden = Math.min(taken, e.night().hidden());
        String owner = Ledger.playerAccountId(s.owner());
        if (hidden > 0 && ledger(server).hasAccount(owner) && transfer(server, to, owner, hidden, "house_till")) taken -= hidden;
        if (to.equals(Purses.treasury(s))) s.budget().book(day, Budget.Flow.HOUSE, taken);
        else if (s.admin().houses == Admin.Law.TAXED) {
            long tax = taken * Admin.Law.TAX / 100;
            if (transfer(server, to, Purses.treasury(s), tax, "house_tax")) s.budget().book(day, Budget.Flow.HOUSE, tax);
        }
        List<Secret> heard = h.listen(facts(server, s), e.tabs(), day, r);
        if (!heard.isEmpty()) CivilizationService.tell(server, s, Component.translatable("realms_civilization.den.heard", heard.size()));
        CivilizationService.dirty(server);
    }

    // ------------------------------------------------------------------ skutočné fakty hry

    private static Company company(MinecraftServer server, String id) { return EconomyService.state(server).companies().company(id).orElse(null); }

    /** Patrí účet skutočnému hráčovi (jemu alebo jeho firme)? */
    private static String playerOf(MinecraftServer server, String account) {
        if (account.startsWith("player:")) return account.substring(7);
        Company c = account.startsWith(Company.ACCOUNT_PREFIX) ? company(server, account.substring(Company.ACCOUNT_PREFIX.length())) : null;
        return c != null && c.ownerKind() == OwnerKind.PLAYER ? c.owner() : "";
    }

    private static void fact(MinecraftServer server, String owner, List<Secret.Fact> out, String key, Secret.Kind kind, String account, long amount) {
        String player = playerOf(server, account);
        if (player.equals(owner) || !player.isEmpty() && !CivilizationConfig.pressPlayers()) return;
        Company c = account.startsWith(Company.ACCOUNT_PREFIX) ? company(server, account.substring(Company.ACCOUNT_PREFIX.length())) : null;
        String name = c != null ? c.name() : ledger(server).hasAccount(account) ? ledger(server).account(account).name() : "";
        if (!name.isEmpty() && !name.startsWith("realms_")) out.add(new Secret.Fact(key, kind, account, name, Math.max(1, amount)));
    }

    /** Všetko, čo dnes v hre naozaj platí a dá sa o tom hovoriť. O majiteľovi domu dom nehovorí. */
    public static List<Secret.Fact> facts(MinecraftServer server, Settlement s) {
        List<Secret.Fact> out = new ArrayList<>();
        String owner = s.owner().toString();
        for (Loan l : FinanceService.state(server).credit.loans) if (l.open() && (l.lateSince >= 0 || l.status == Loan.RECOVERY)) fact(server, owner, out, "loan:" + l.id, Secret.Kind.DEBT, l.borrower, l.left);
        for (TraceBook.Trace t : CapitalService.state(server).traces.traces) {
            if (t.kind != TraceBook.Kind.HIDE) fact(server, owner, out, "trace:" + t.kind + ":" + t.company + ":" + t.day, t.kind == TraceBook.Kind.BOOKS ? Secret.Kind.BOOKS : Secret.Kind.BRIBE, Company.accountId(t.company), t.gain);
        }
        for (BondBook.Bond b : CapitalService.state(server).bonds.bonds) if (b.status == BondBook.DEFAULT || b.lateSince >= 0) fact(server, owner, out, "bond:" + b.id, Secret.Kind.RUIN, b.issuer, b.left());
        // Domy iných hráčov: zatajená tržba a ľudia držaní pre dlh.
        CivilizationState state = CivilizationService.state(server);
        for (Settlement o : state.settlements()) {
            Site x = o.owner().equals(s.owner()) ? null : palace(state, o);
            if (x == null) continue;
            House h = x.workplace().house();
            if (h.till > 0) fact(server, owner, out, "till:" + o.id() + ":" + h.till / 5_000, Secret.Kind.TILL, Ledger.playerAccountId(o.owner()), h.till);
            if (h.forced() > 0) fact(server, owner, out, "bonds:" + o.id(), Secret.Kind.BONDS, Ledger.playerAccountId(o.owner()), MoneyService.cityWage(server) * 40);
        }
        return out;
    }

    // ------------------------------------------------------------------ deň

    static void day(ServerLevel level, Settlement s, long day) {
        MinecraftServer server = level.getServer();
        CivilizationState state = CivilizationService.state(server);
        letters(server, s, day);
        Site x = palace(state, s);
        if (x == null) return;
        House h = x.workplace().house();
        // Večer, ktorý nikto nevidel (hráč spal alebo bol preč), sa dopočíta.
        evening(level, s, x, day - 1);
        clear(level, s, h);
        sync(state, s, x);
        if (!s.budget().open || !CivilizationConfig.underworld()) return;
        Random r = new Random(x.id().getMostSignificantBits() ^ day * 0x9E3779B97F4A7C15L);
        long wage = MoneyService.cityWage(server);
        pay(server, s, x, wage, day);
        h.day(House.houseWage(wage), r).forEach((who, fate) -> {
            Citizen c = state.citizen(who);
            if (c == null) return;
            CivilizationService.tell(server, s, Component.translatable("realms_civilization.den.fate." + fate.name().toLowerCase(java.util.Locale.ROOT), c.fullName()));
            if (fate != House.Fate.FLED) return;
            if (c.role() == Role.FOUNDER) {
                c.setJob(Job.NONE);
                c.setChosen(false);
                return;
            }
            CivilizationService.discardBody(level, c);
            MoneyService.gone(server, s, c, false);
            state.removeCitizen(who);
            Hooks.citizen(server, c, sk.realms.civilization.api.CitizenEvent.Kind.LEFT);
        });
        collect(server, s, x, day);
        law(level, s, x, day, r);
        threaten(server, s, h, day, r);
        h.offers.removeIf(o -> o.until() < day);
        if (h.open && h.offers.size() < 2 && r.nextInt(100) < 30) h.offers.add(offer(r, wage, day));
        if (h.meeting != null && day - h.meeting.day() > 3) h.meeting = null;
        if (h.open && h.meeting == null && day - h.lastMeeting >= MEETING_EVERY) meet(server, s, h, day, r);
        CivilizationService.dirty(server);
    }

    /** Mzdy ľudí domu; za tých, čo nič nedostanú, zaplatí dom izbu a stravu. */
    private static void pay(MinecraftServer server, Settlement s, Site x, long wage, long day) {
        CivilizationState state = CivilizationService.state(server);
        House h = x.workplace().house();
        String from = account(server, s, x);
        Map<Citizen, Long> claims = new LinkedHashMap<>();
        long keep = 0, full = House.houseWage(wage);
        for (var e : h.workers.entrySet()) {
            House.Worker w = e.getValue();
            Citizen c = state.citizen(e.getKey());
            c.paid = -1;
            if (w.forced()) keep += House.cost(w, wage);
            // Kto spláca, dostane na ruku polovicu; druhá polovica mu znižuje dlh.
            else claims.put(c, w.bond == null ? full : Math.max(1, full / 2));
        }
        long spent = 0, owed = claims.values().stream().mapToLong(Long::longValue).sum();
        keep = Math.min(keep, ledger(server).balance(from));
        if (transfer(server, from, town(server), keep, "house_keep")) spent += keep;
        long paid = owed == 0 ? 0 : Purses.pay(MoneyService.bank(server), s, from, TxType.WAGE, claims, "realms_civilization.tx.wages", "civ:" + x.id() + ":" + day + ":house");
        spent += paid;
        for (Citizen c : claims.keySet()) {
            c.paid = (int) (paid * 100 / owed);
            House.Worker w = h.workers.get(c.id());
            if (paid >= owed) continue;
            w.loyalty = Math.max(0, w.loyalty - 8);
            if (w.bond != null || w.loyalty > 10) continue;
            h.workers.remove(c.id());
            c.setJob(Job.NONE);
            c.setChosen(false);
            CivilizationService.tell(server, s, Component.translatable("realms_civilization.den.quit", c.fullName()));
        }
        if (from.equals(Purses.treasury(s))) s.budget().book(day, Budget.Flow.HOUSE_COSTS, spent);
    }

    private static House.Offer offer(Random r, long wage, long day) {
        boolean female = r.nextInt(3) != 0;
        return new House.Offer(new UUID(r.nextLong(), r.nextLong()), Names.first(r, female), Names.surname(r, female), female, 19 + r.nextInt(24), Look.random(r, female), wage * (8 + r.nextInt(18)), r.nextInt(House.STORIES), day + OFFER_DAYS);
    }

    /** Kde je dom zakázaný alebo v ňom držia ľudí, stráž raz príde. Pri majiteľovi zabúcha a počká na odpoveď. */
    private static void law(ServerLevel level, Settlement s, Site x, long day, Random r) {
        House h = x.workplace().house();
        if (h.open && s.admin().houses == Admin.Law.BANNED) h.heat = Math.min(100, h.heat + 6);
        if (h.open && s.admin().alcohol == Admin.Law.BANNED) h.heat = Math.min(100, h.heat + 4);
        if (h.heat < LIMIT || h.shut >= day || h.forced() == 0 && h.till == 0 && s.admin().houses != Admin.Law.BANNED && s.admin().alcohol != Admin.Law.BANNED || r.nextInt(100) >= 40) return;
        RingService.knock(level, s, x, day);
    }

    /** Stráž vošla: {@code fine} % pokuty, zatvorenie na {@code shut} dní a voľnosť pre každého, koho tu drží dlh. */
    static long searched(ServerLevel level, Settlement s, Site x, long day, int fine, int shut) {
        House h = x.workplace().house();
        MinecraftServer server = level.getServer();
        String from = account(server, s, x);
        long sum = Math.min(ledger(server).balance(from), (h.nights.stream().limit(3).mapToLong(House.Night::takings).sum() + h.till / 2) * fine / 100);
        transfer(server, from, cityTreasury(server), sum, "house_fine");
        if (from.equals(Purses.treasury(s))) s.budget().book(day, Budget.Flow.HOUSE_COSTS, sum);
        for (UUID id : List.copyOf(h.workers.keySet())) h.free(id);
        h.till = 0;
        h.heat = 30;
        h.fame = Math.max(0, h.fame - 15);
        if (shut > 0) {
            h.open = false;
            h.shut = day + shut;
            lamps(level, x);
        }
        return sum;
    }

    // ------------------------------------------------------------------ pitie na dlh

    /** Dom si dlh denne strháva, najviac štvrtinu úspor; kto dlhuje a nič nemá, nič nezaplatí. */
    private static void collect(MinecraftServer server, Settlement s, Site x, long day) {
        CivilizationState state = CivilizationService.state(server);
        House h = x.workplace().house();
        h.tabs.keySet().removeIf(id -> state.citizen(id) == null || !state.citizen(id).settlement().equals(s.id()));
        String to = account(server, s, x);
        for (UUID id : List.copyOf(h.tabs.keySet())) {
            House.Debt d = h.tabs.get(id);
            Citizen c = state.citizen(id);
            long sum = d.collect() ? Math.min(d.sum(), c.purse() / 4) : 0;
            if (sum <= 0 || !Purses.collect(MoneyService.bank(server), s, to, TxType.TRANSFER, Map.of(c, sum), "realms_civilization.tx.house_tab")) continue;
            if (to.equals(Purses.treasury(s))) s.budget().book(day, Budget.Flow.HOUSE, sum);
            c.mood = Math.max(0, c.mood - 5);
            if (d.sum() <= sum) h.tabs.remove(id);
            else h.tabs.put(id, new House.Debt(d.sum() - sum, d.since(), true));
        }
    }

    /** Dlžník: 0 odpustiť, 1 začať alebo prestať vymáhať, 2 nech si dlh odrobí v dome za mzdu. */
    public static String debtor(MinecraftServer server, Settlement s, UUID who, int what) {
        CivilizationState state = CivilizationService.state(server);
        Site x = palace(state, s);
        House h = x == null ? null : x.workplace().house();
        House.Debt d = h == null ? null : h.tabs.get(who);
        Citizen c = state.citizen(who);
        if (d == null || c == null) return "realms_civilization.den.gone";
        switch (what) {
            case 0 -> {
                h.tabs.remove(who);
                c.mood = Math.min(100, c.mood + 10);
                h.fame = Math.min(100, h.fame + 1);
            }
            case 1 -> h.tabs.put(who, new House.Debt(d.sum(), d.since(), !d.collect()));
            case 2 -> {
                String problem = post(server, s, who, House.Post.BARTENDER.ordinal());
                if (!problem.isEmpty()) return problem;
                // Dostáva mzdu a polovicou z nej spláca, presne to, čo dlhuje.
                h.workers.get(who).bond = new House.Bond(d.sum(), 0, CivilizationService.day(server), House.Terms.WAGE);
                h.tabs.remove(who);
            }
            default -> { return "realms_civilization.den.gone"; }
        }
        CivilizationService.dirty(server);
        return "";
    }

    // ------------------------------------------------------------------ listy majiteľovi

    /** Kto vie o druhej kase, dlžných zmluvách alebo dohodách z pivnice, raz napíše. */
    private static void threaten(MinecraftServer server, Settlement s, House h, long day, Random r) {
        if (s.admin().letter != null) return;
        List<Secret.Kind> known = new ArrayList<>();
        if (h.till > 0) known.add(Secret.Kind.TILL);
        if (h.forced() > 0) known.add(Secret.Kind.BONDS);
        if (h.deals > 0) known.add(Secret.Kind.DEAL);
        if (known.isEmpty() || r.nextInt(100) >= 3 + h.heat / 10) return;
        letter(server, s, known.get(r.nextInt(known.size())), MoneyService.cityWage(server) * (3 + r.nextInt(8)), "");
    }

    static void letter(MinecraftServer server, Settlement s, Secret.Kind about, long demand, String from) {
        s.admin().letter = new House.Letter(UUID.randomUUID(), about, demand, CivilizationService.day(server) + LETTER_DAYS, false, from);
        CivilizationService.tell(server, s, Component.translatable("realms_civilization.den.letter", demand));
    }

    /** Nezodpovedaný list sa po termíne naplní. */
    private static void letters(MinecraftServer server, Settlement s, long day) {
        House.Letter l = s.admin().letter;
        if (l == null || l.until() >= day) return;
        s.admin().letter = null;
        Site x = palace(CivilizationService.state(server), s);
        if (x != null) {
            House h = x.workplace().house();
            h.heat = Math.min(100, h.heat + 30);
            h.fame = Math.max(0, h.fame - 8);
        }
        CivilizationService.tell(server, s, Component.translatable("realms_civilization.den.letter_out"));
    }

    /** Odpoveď na list: 0 zaplatiť, 1 priznať sa, 2 pátrať, kto ho poslal. */
    public static String answer(ServerPlayer player, Settlement s, int choice) {
        MinecraftServer server = player.level().getServer();
        House.Letter l = s.admin().letter;
        if (l == null) return "realms_civilization.den.gone";
        String own = EconomyService.account(player).id();
        Site x = palace(CivilizationService.state(server), s);
        House h = x == null ? new House() : x.workplace().house();
        switch (choice) {
            case 0 -> {
                if (!transfer(server, own, l.from().isEmpty() || !ledger(server).hasAccount(l.from()) ? town(server) : l.from(), l.demand(), "press")) return "realms_civilization.money.player_short";
                s.admin().letter = null;
            }
            case 1 -> {
                if (!transfer(server, own, cityTreasury(server), Math.max(1, l.demand() / 2), "house_fine")) return "realms_civilization.money.player_short";
                s.admin().letter = null;
                h.heat = Math.max(0, h.heat - 25);
                if (l.about() == Secret.Kind.TILL) h.till = 0;
                if (l.about() == Secret.Kind.DEAL) h.deals = 0;
                if (l.about() == Secret.Kind.BONDS) for (UUID id : List.copyOf(h.workers.keySet())) h.free(id);
            }
            case 2 -> {
                if (l.traced()) return "realms_civilization.den.traced";
                if (!transfer(server, own, town(server), MoneyService.cityWage(server) * 2, "house_keep")) return "realms_civilization.money.player_short";
                // Kto je vypátraný, nepíše znova; inak ostane menej času.
                if (new Random(l.id().getLeastSignificantBits()).nextInt(100) < 55) {
                    s.admin().letter = null;
                    CivilizationService.tell(server, s, Component.translatable("realms_civilization.den.found_writer"));
                } else s.admin().letter = new House.Letter(l.id(), l.about(), l.demand(), l.until() - 1, true, l.from());
            }
            default -> { return "realms_civilization.den.gone"; }
        }
        CivilizationService.dirty(server);
        return "";
    }

    // ------------------------------------------------------------------ schôdzky v pivnici

    /** Tovar, ktorý je na trhu výrazne nad bežnou cenou; dohoda o cene sa inak neuzavrie. */
    private static String dear(MinecraftServer server) {
        String best = "";
        long high = 115;
        for (var g : sk.realms.economy.world.MarketService.rules().goods()) {
            long now = MoneyService.price(server, g.id())[0] * 100 / Math.max(1, g.basePrice());
            if (now > high) {
                high = now;
                best = g.id();
            }
        }
        return best;
    }

    /** Vyberie schôdzku, na ktorú je dnes v hre skutočný dôvod. */
    static void meet(MinecraftServer server, Settlement s, House h, long day, Random r) {
        List<House.Meeting> can = new ArrayList<>();
        for (Secret.Fact f : facts(server, s)) if (f.kind() == Secret.Kind.BRIBE && !h.spent.contains(f.key())) can.add(new House.Meeting(UUID.randomUUID(), House.Meeting.Kind.BRIBE, f, day));
        for (Secret x : h.secrets) if (x.stage != Secret.Stage.RUMOUR) can.add(new House.Meeting(UUID.randomUUID(), House.Meeting.Kind.AUCTION, x.fact, day));
        String good = dear(server);
        if (!good.isEmpty()) can.add(new House.Meeting(UUID.randomUUID(), House.Meeting.Kind.CARTEL, new Secret.Fact("cartel:" + good + ":" + day, Secret.Kind.DEAL, "", good, MoneyService.cityWage(server) * 60), day));
        if (h.till > 0) can.add(new House.Meeting(UUID.randomUUID(), House.Meeting.Kind.LEDGER, new Secret.Fact("ledger:" + day, Secret.Kind.TILL, "", "", h.till), day));
        if (!h.offers.isEmpty()) {
            House.Offer o = h.offers.getFirst();
            can.add(new House.Meeting(UUID.randomUUID(), House.Meeting.Kind.CONTRACTS, new Secret.Fact(o.id().toString(), Secret.Kind.BONDS, "", o.first() + " " + o.last(), o.debt()), day));
        }
        if (can.isEmpty()) return;
        h.meeting = can.get(r.nextInt(can.size()));
        h.lastMeeting = day;
        CivilizationService.tell(server, s, Component.translatable("realms_civilization.den.meeting", Component.translatable(h.meeting.kind().translationKey())));
    }

    /** Hráč pri okrúhlom stole rozhodne; každá schôdzka má tri možnosti. */
    public static String decide(ServerPlayer player, Settlement s, UUID id, int choice) {
        MinecraftServer server = player.level().getServer();
        Site x = palace(CivilizationService.state(server), s);
        House h = x == null ? null : x.workplace().house();
        if (h == null || h.meeting == null || !h.meeting.id().equals(id) || choice < 0 || choice > 2) return "realms_civilization.den.gone";
        House.Meeting m = h.meeting;
        long day = CivilizationService.day(server), wage = MoneyService.cityWage(server);
        String house = account(server, s, x), problem = "";
        Random r = new Random(m.id().getLeastSignificantBits());
        switch (m.kind()) {
            case BRIBE -> {
                if (choice == 0) {
                    income(server, s, x, town(server), Math.clamp(m.fact().amount() / 10, wage, wage * 20), "house_deal");
                    heat(h, 8);
                    h.deals++;
                } else if (choice == 1) proof(h, m.fact(), day, r);
                else {
                    heat(h, -10);
                    h.fame = Math.max(0, h.fame - 3);
                    denounce(server, m.fact());
                }
            }
            case AUCTION -> {
                Secret x0 = h.secret(m.fact().key());
                if (x0 == null) {
                    h.meeting = null;
                    return "realms_civilization.den.gone";
                }
                long base = x0.price(wage, day), sum = choice == 0 ? base * 130 / 100 : choice == 1 ? base * (70 + r.nextInt(180)) / 100 : base * 60 / 100;
                if (!income(server, s, x, town(server), sum, "secret")) return "realms_civilization.den.no_buyer";
                if (choice == 2) h.fame = Math.max(0, h.fame - 6);
                else x0.knowers++;
                heat(h, 3);
            }
            case CARTEL -> {
                if (choice == 0) {
                    income(server, s, x, town(server), wage * 6, "house_deal");
                    heat(h, 10);
                    h.deals++;
                } else if (choice == 1) {
                    heat(h, -15);
                    h.fame = Math.max(0, h.fame - 5);
                } else problem = MoneyService.ahead(server, s, m.fact().name(), 64);
            }
            case LEDGER -> {
                if (choice == 0) {
                    if (!expense(server, s, x, town(server), Math.max(1, h.till / 5), "house_keep")) return "realms_civilization.den.short";
                    heat(h, -8);
                } else if (choice == 1) {
                    if (!expense(server, s, x, cityTreasury(server), Math.max(1, h.till * 3 / 10), "house_tax")) return "realms_civilization.den.short";
                    heat(h, -25);
                } else {
                    heat(h, 6);
                    if (r.nextInt(100) < 30 && s.admin().letter == null) letter(server, s, Secret.Kind.TILL, Math.clamp(h.till / 5, wage, wage * 20), "");
                }
                h.till = 0;
            }
            case CONTRACTS -> {
                House.Offer o = h.offers.stream().filter(y -> y.id().toString().equals(m.fact().key())).findFirst().orElse(null);
                if (o == null) problem = "realms_civilization.den.gone";
                else if (choice == 0) problem = take(server.overworld(), s, x, o, true);
                else if (choice == 1) h.offers.remove(o);
                else {
                    h.offers.clear();
                    heat(h, -20);
                    if (r.nextInt(100) < 35 && s.admin().letter == null) letter(server, s, h.deals > 0 ? Secret.Kind.DEAL : Secret.Kind.BONDS, wage * 5, "");
                }
            }
        }
        if (!problem.isEmpty()) return problem;
        h.meeting = null;
        CivilizationService.dirty(server);
        return "";
    }

    private static void heat(House h, int by) { h.heat = Math.clamp(h.heat + by, 0, 100); }

    private static boolean income(MinecraftServer server, Settlement s, Site x, String from, long sum, String memo) {
        String to = account(server, s, x);
        if (!transfer(server, from, to, Math.min(sum, ledger(server).balance(from)), memo)) return false;
        if (to.equals(Purses.treasury(s))) s.budget().book(CivilizationService.day(server), Budget.Flow.HOUSE, sum);
        return true;
    }

    private static boolean expense(MinecraftServer server, Settlement s, Site x, String to, long sum, String memo) {
        String from = account(server, s, x);
        if (!transfer(server, from, to, sum, memo)) return false;
        if (from.equals(Purses.treasury(s))) s.budget().book(CivilizationService.day(server), Budget.Flow.HOUSE_COSTS, sum);
        return true;
    }

    /** Kto sedel pri stole, má dôkaz. */
    private static void proof(House h, Secret.Fact f, long day, Random r) {
        Secret old = h.secret(f.key());
        if (old != null) old.stage = Secret.Stage.PROOF;
        else if (h.secrets.size() < House.MAX_SECRETS) h.secrets.add(new Secret(new UUID(r.nextLong(), r.nextLong()), f, Secret.Stage.PROOF, "", day, 1, 0));
    }

    /** Stráž dostala podnet: stopa po podvode zosilnie a jej zakrytie už neplatí. */
    private static boolean denounce(MinecraftServer server, Secret.Fact f) {
        for (TraceBook.Trace t : CapitalService.state(server).traces.traces) if (f.key().equals("trace:" + t.kind + ":" + t.company + ":" + t.day)) {
            t.weight += 40;
            t.hidden = -1;
            sk.realms.economy.world.CapitalSavedData.get(server).setDirty();
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ tajomstvá

    /** Overiť, predať, vydierať ({@code percent} plnej ceny), odovzdať stráži alebo spáliť. Vráti dôvod odmietnutia alebo odpoveď obete. */
    public static String secret(ServerPlayer player, Settlement s, UUID id, String what, int percent) {
        MinecraftServer server = player.level().getServer();
        CivilizationState state = CivilizationService.state(server);
        Site x = palace(state, s);
        House h = x == null ? null : x.workplace().house();
        Secret k = h == null ? null : h.secret(id);
        if (k == null) return "realms_civilization.den.gone";
        long day = CivilizationService.day(server), wage = MoneyService.cityWage(server);
        Random r = new Random(id.getLeastSignificantBits() ^ k.demands * 31L ^ day);
        String out = "";
        switch (what) {
            case "check" -> {
                if (k.stage != Secret.Stage.RUMOUR) return "realms_civilization.den.checked";
                if (!expense(server, s, x, town(server), wage * 2, "house_keep")) return "realms_civilization.den.short";
                k.stage = Secret.Stage.CHECKED;
            }
            case "sell" -> {
                if (!income(server, s, x, town(server), k.price(wage, day), "secret")) return "realms_civilization.den.no_buyer";
                k.knowers++;
                heat(h, 2);
                if (k.knowers > 4) h.drop(k);
            }
            case "press" -> {
                if (percent < 10 || percent > 300) return "realms_civilization.den.gone";
                long demand = Math.max(1, Secret.full(k.fact, wage) * percent / 100);
                String victim = playerOf(server, k.fact.account());
                if (!victim.isEmpty()) {
                    // Hráčovi peniaze nikto nevezme; dostane list a rozhodne sa sám.
                    Settlement his = state.ownedBy(UUID.fromString(victim)).orElse(null);
                    if (his == null || his.admin().letter != null) return "realms_civilization.den.no_address";
                    letter(server, his, k.fact.kind(), demand, account(server, s, x));
                    k.demands++;
                    heat(h, 5);
                    out = "realms_civilization.answer.sent";
                    break;
                }
                long have = ledger(server).hasAccount(k.fact.account()) ? ledger(server).balance(k.fact.account()) : 0;
                House.Answer a = h.press(k, demand, have, wage, r);
                if (a.money()) income(server, s, x, k.fact.account(), Math.min(a == House.Answer.HAGGLES ? demand / 2 : demand, have / 2), "press");
                else if (a == House.Answer.CONFESSES) {
                    denounce(server, k.fact);
                    h.drop(k);
                } else if (a == House.Answer.REPORTS) heat(h, 20);
                else if (s.admin().letter == null) letter(server, s, Secret.Kind.DEAL, wage * 6, k.fact.account());
                h.deals++;
                out = a.translationKey();
            }
            case "hand" -> {
                denounce(server, k.fact);
                h.drop(k);
                heat(h, -20);
            }
            case "burn" -> {
                h.drop(k);
                heat(h, -3);
            }
            default -> { return "realms_civilization.den.gone"; }
        }
        CivilizationService.dirty(server);
        return out;
    }

    // ------------------------------------------------------------------ ľudia domu

    /** Dá človeku miesto v dome alebo ho prepustí ({@code post} −1). */
    public static String post(MinecraftServer server, Settlement s, UUID who, int post) {
        CivilizationState state = CivilizationService.state(server);
        Site x = palace(state, s);
        Citizen c = state.citizen(who);
        if (x == null || c == null || !c.settlement().equals(s.id())) return "realms_civilization.den.gone";
        House h = x.workplace().house();
        if (post < 0) {
            House.Worker w = h.workers.get(who);
            if (w == null) return "realms_civilization.den.gone";
            // Kto odchádza, odchádza bez dlhu: zmluva sa nedá použiť mimo domu.
            h.workers.remove(who);
            c.setJob(Job.NONE);
            c.setChosen(false);
        } else {
            if (post >= House.Post.values().length) return "realms_civilization.den.gone";
            if (!House.mayEnter(c)) return "realms_civilization.den.child";
            if (!h.workers.containsKey(who) && h.workers.size() >= House.STAFF) return "realms_civilization.den.full";
            h.hire(c, House.Post.values()[post]);
            c.setJob(Job.HOST);
            c.setWork(x.id());
            c.setChosen(true);
        }
        h.floor.clear();
        CivilizationService.dirty(server);
        return "";
    }

    /** Zmení, čo sa deje s dlhom; 3 = spáliť zmluvu. */
    public static String terms(MinecraftServer server, Settlement s, UUID who, int terms) {
        Site x = palace(CivilizationService.state(server), s);
        House.Worker w = x == null ? null : x.workplace().house().workers.get(who);
        if (w == null || w.bond == null || terms < 0 || terms > House.Terms.values().length) return "realms_civilization.den.gone";
        if (terms == House.Terms.values().length) x.workplace().house().free(who);
        else w.bond = w.bond.terms(House.Terms.values()[terms]);
        CivilizationService.dirty(server);
        return "";
    }

    /** Ktokoľvek môže človeka vykúpiť: zaplatí domu jeho dlh a človek je voľný. */
    public static String buyOut(ServerPlayer player, Settlement s, UUID who) {
        MinecraftServer server = player.level().getServer();
        Site x = palace(CivilizationService.state(server), s);
        House.Worker w = x == null ? null : x.workplace().house().workers.get(who);
        if (w == null || w.bond == null) return "realms_civilization.den.gone";
        String own = EconomyService.account(player).id();
        long debt = w.bond.debt();
        if (!transfer(server, own, account(server, s, x), debt, "house_bond")) return "realms_civilization.money.player_short";
        if (account(server, s, x).equals(Purses.treasury(s))) s.budget().book(CivilizationService.day(server), Budget.Flow.HOUSE, debt);
        x.workplace().house().free(who);
        CivilizationService.dirty(server);
        return "";
    }

    /** Ponuka Kolárovcov z obrazovky: odkúpiť dlh (človek dostane mzdu a spláca), alebo odmietnuť. */
    public static String offer(MinecraftServer server, Settlement s, UUID id, boolean take) {
        Site x = palace(CivilizationService.state(server), s);
        House.Offer o = x == null ? null : x.workplace().house().offers.stream().filter(y -> y.id().equals(id)).findFirst().orElse(null);
        if (o == null) return "realms_civilization.den.gone";
        if (take) return take(server.overworld(), s, x, o, false);
        x.workplace().house().offers.remove(o);
        CivilizationService.dirty(server);
        return "";
    }

    private static String take(ServerLevel level, Settlement s, Site x, House.Offer o, boolean free) {
        MinecraftServer server = level.getServer();
        House h = x.workplace().house();
        if (h.workers.size() >= House.STAFF) return "realms_civilization.den.full";
        if (!expense(server, s, x, town(server), o.debt(), "house_bond")) return "realms_civilization.den.short";
        h.offers.remove(o);
        Citizen c = new Citizen(o.id(), s.id(), o.first(), o.last(), o.female(), o.skin(), Math.max(House.MIN_AGE, o.age()), CivilizationService.time(level.getServer()), Role.SETTLER);
        CivilizationService.state(server).addCitizen(c);
        House.Worker w = h.hire(c, o.id().hashCode() % 3 == 0 ? House.Post.COMPANION : House.Post.DANCER);
        if (free) w.loyalty = Math.min(100, w.loyalty + 45);
        else w.bond = new House.Bond(o.debt(), o.story(), CivilizationService.day(server), House.Terms.WAGE);
        c.setJob(Job.HOST);
        c.setWork(x.id());
        c.setChosen(true);
        CivilizationService.dirty(server);
        return "";
    }

    /** Otvorenie, ceny a zatajovanie. */
    public static String set(MinecraftServer server, Settlement s, String what, int value) {
        Site x = palace(CivilizationService.state(server), s);
        if (x == null) return "realms_civilization.den.gone";
        House h = x.workplace().house();
        switch (what) {
            case "open" -> { return toggle(server, s, x); }
            case "price" -> h.price = Math.clamp(value, 50, 200);
            case "hide" -> h.hide = Math.clamp(value, 0, 60);
            default -> { return "realms_civilization.den.gone"; }
        }
        CivilizationService.dirty(server);
        return "";
    }
}
