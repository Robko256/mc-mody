package sk.realms.economy.world;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.api.Prestige;
import sk.realms.economy.casino.Blackjack;
import sk.realms.economy.casino.CasinoBook;
import sk.realms.economy.casino.CasinoBook.Ctx;
import sk.realms.economy.casino.CasinoBook.No;
import sk.realms.economy.casino.CasinoState;
import sk.realms.economy.casino.CasinoState.Evening;
import sk.realms.economy.casino.CasinoState.Game;
import sk.realms.economy.casino.CasinoState.Guest;
import sk.realms.economy.casino.CasinoState.Pledge;
import sk.realms.economy.casino.CasinoState.Room;
import sk.realms.economy.casino.CasinoState.Section;
import sk.realms.economy.casino.CasinoState.Trade;
import sk.realms.economy.casino.Odds;
import sk.realms.economy.casino.Poker;
import sk.realms.economy.commerce.Commerce.Refusal;
import sk.realms.economy.commerce.DealBook;
import sk.realms.economy.content.CasinoBlock;
import sk.realms.economy.content.CentralSeat;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.menu.CasinoMenu;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Happening;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Townsfolk;
import sk.realms.economy.net.CasinoRequest;
import sk.realms.economy.net.CasinoSnapshot;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.power.MagnateBook;

/** Kasíno zakladateľa vo svete (docs/economy/59): stoly, recepcia, večer hostí raz za deň a okno zakladateľa. Pravidlá a peniaze má {@link CasinoBook}. */
public final class CasinoService {
    private static final Gson GSON = new Gson();
    public static final String HUB = "realms_economy.casino.hub";
    /** Najviac toľko stupňov šťastia alebo smoly sa počíta a toľko hostí vidí zakladateľ v zozname. */
    private static final int LUCK = 5, LISTED = 60;

    private CasinoService() {
    }

    public static CasinoState state(MinecraftServer server) { return CasinoSavedData.get(server).state(); }

    static void dirty(MinecraftServer server) {
        CasinoSavedData.get(server).setDirty();
        FinanceService.dirty(server);
    }

    private static CasinoBook book(MinecraftServer server) { return new CasinoBook(state(server)); }

    private static Ctx ctx(MinecraftServer server) {
        return new Ctx(EconomyService.state(server).ledger(), EconomyService.day(server), EconomyService.time(server), new Random());
    }

    static EconomyService.Outcome no(No n) { return new EconomyService.Outcome(false, n.key(), 0, 0); }

    private static EconomyService.Outcome done(No n, String key, long amount) { return n == No.NONE ? new EconomyService.Outcome(true, "realms_economy.casino.did." + key, amount, 0) : no(n); }

    // ---------------------------------------------------------------- zakladateľ

    /**
     * Kasíno smie vlastniť len zakladateľ. S modom Elita ho pozná {@link Prestige}; bez neho je to majiteľ sveta alebo operátor.
     * Kto kasíno raz založil, tomu ostane.
     */
    public static boolean founder(ServerPlayer p) {
        String who = state(p.level().getServer()).founder, me = p.getUUID().toString();
        return who.isEmpty() || !state(p.level().getServer()).founded ? Prestige.known() ? Prestige.finance(me) : PowerService.operator(p) : who.equals(me);
    }

    static void founded(MinecraftServer server) {
        CasinoState s = state(server);
        s.founded = true;
        s.lastDay = EconomyService.day(server);
        if (s.seed == 1) s.seed = new Random().nextLong();
        book(server).open(ctx(server));
        dirty(server);
    }

    /** {@code dare}: rovno na jeho stránku (klik na Dareho). */
    public static void openOwner(ServerPlayer p, boolean dare) {
        if (!founder(p)) return;
        CasinoMenu.open(p, CasinoMenu.Kind.OWNER, dare ? Section.ALL_IN : Section.HALL, null);
    }

    public static void openOwner(ServerPlayer p) { if (founder(p)) CasinoMenu.open(p, CasinoMenu.Kind.OWNER, Section.HALL, null); }

    // ---------------------------------------------------------------- Dare a brána

    public static boolean dare(MinecraftServer server) { return state(server).founded && state(server).dare(); }

    /** Pošle Dareho na miesto {@link CasinoState#HOME}, {@link CasinoState#WITH} alebo ho nechá zmiznúť; brána sa pohne s ním. */
    public static boolean dare(MinecraftServer server, int where) {
        CasinoState s = state(server);
        if (!s.founded || s.dare == where) return s.founded;
        DareService.vanish();
        s.dare(where, EconomyService.day(server));
        gates(server);
        dirty(server);
        return true;
    }

    /** Prestaví bránu do ALL IN, ak je načítaná. */
    private static void gates(MinecraftServer server) {
        VenueData.Site site = CasinoHouse.site(server);
        if (site == null || !VenueSite.loaded(server.overworld(), site.lot(), 0)) return;
        ServerLevel level = server.overworld();
        VenuePlan plan = VenuePlan.get(site.venue);
        for (int i = 0; i < plan.pos.length; i++) if (plan.state[i].getBlock() instanceof CasinoBlock b && b.piece == CasinoBlock.Piece.GATE) {
            BlockPos q = site.origin.offset(plan.pos[i].rotate(VenuePlan.turn(site.facing)));
            gate(level, q, level.getBlockState(q));
        }
        VenueLife.rewalk(site);
    }

    public static void gate(ServerLevel level, BlockPos pos, BlockState s) {
        if (!(s.getBlock() instanceof CasinoBlock b) || b.piece != CasinoBlock.Piece.GATE || b.part(s) != b.piece.core()) return;
        boolean open = dare(level.getServer());
        if (s.getValue(CasinoBlock.OPEN) == open) return;
        for (int i = 0; i < b.piece.parts(); i++) level.setBlock(b.at(pos, s, i), b.with(s, i).setValue(CasinoBlock.OPEN, open), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.playSound(null, pos, open ? SoundEvents.VAULT_OPEN_SHUTTER : SoundEvents.VAULT_CLOSE_SHUTTER, SoundSource.BLOCKS, 2F, .6F);
    }

    // ---------------------------------------------------------------- klik na zariadenie

    public static void use(ServerPlayer p, BlockPos core, BlockState s, CasinoBlock.Piece piece) {
        if (piece.seat()) {
            CentralSeat.sit(p, core);
            return;
        }
        if (piece == CasinoBlock.Piece.GATE) {
            closed(p, core, s);
            return;
        }
        Section where = s.hasProperty(CasinoBlock.HALL) ? s.getValue(CasinoBlock.HALL).section() : Section.HALL;
        CasinoMenu.open(p, switch (piece) {
            case BLACKJACK -> CasinoMenu.Kind.BLACKJACK;
            case POKER -> CasinoMenu.Kind.POKER;
            case SLOTS, SLOTS_CITRUS, SLOTS_GRAPE, SLOTS_GOLD -> CasinoMenu.Kind.SLOTS;
            case DESK -> CasinoMenu.Kind.DESK;
            default -> CasinoMenu.Kind.ROULETTE;
        }, where, core);
    }

    /** Zatvorená brána: zvonku povie, kedy sa otvorí; kto ostal dnu, toho pustí von. */
    private static void closed(ServerPlayer p, BlockPos core, BlockState s) {
        if (s.getValue(CasinoBlock.OPEN)) return;
        Direction front = s.getValue(CasinoBlock.FACING);
        if (p.position().subtract(core.getCenter()).dot(front.getUnitVec3()) < 0) {
            BlockPos out = core.relative(front, 2);
            p.teleportTo(out.getX() + .5, core.getY(), out.getZ() + .5);
            return;
        }
        p.sendOverlayMessage(Component.translatable("realms_economy.casino.gate"));
    }

    // ---------------------------------------------------------------- hosť

    private static int luck(ServerPlayer p) {
        int sum = 0;
        for (var e : List.of(Map.entry(MobEffects.LUCK, 1), Map.entry(MobEffects.UNLUCK, -1))) {
            net.minecraft.core.Holder<MobEffect> effect = e.getKey();
            if (p.hasEffect(effect)) sum += (p.getEffect(effect).getAmplifier() + 1) * e.getValue();
        }
        return Math.max(-LUCK, Math.min(LUCK, sum));
    }

    private static Guest guest(ServerPlayer p) {
        Guest g = book(p.level().getServer()).guest(p.getUUID().toString(), p.getGameProfile().name(), EconomyService.account(p).id(), true);
        g.luck = luck(p);
        return g;
    }

    /** Peniaze, žetóny a to, čo sa dá nechať na recepcii. */
    private static long wealth(ServerPlayer p, Ctx c, Guest g) {
        double sum = c.ledger().balance(g.account) + c.ledger().balance(CasinoState.chips(g.id));
        for (CasinoSnapshot.Thing t : things(p)) sum += t.value() * t.count();
        return (long) sum;
    }

    private static List<CasinoSnapshot.Thing> things(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        Finance.Ctx f = FinanceService.ctx(server);
        List<CasinoSnapshot.Thing> out = new ArrayList<>();
        String account = EconomyService.account(p).id(), me = p.getUUID().toString();
        for (Listing l : f.invest().listings.values()) {
            long n = l.halted ? 0 : f.invest().shares(f.investCtx(), l, account);
            if (n > 0) out.add(new CasinoSnapshot.Thing(Pledge.SHARES, l.id, l.name, n, l.price / 100.0));
        }
        for (Company co : CompanyService.companiesOf(p)) {
            long worth = MagnateBook.worth(f, co);
            if (worth > 0 && DealBook.saleable(f, FinanceService.state(server), co.id(), me) == Refusal.NONE) out.add(new CasinoSnapshot.Thing(Pledge.FIRM, co.id(), co.name(), 1, worth));
        }
        return out;
    }

    // ---------------------------------------------------------------- akcie

    public static EconomyService.Outcome handle(ServerPlayer p, CasinoMenu menu, CasinoRequest r) {
        MinecraftServer server = p.level().getServer();
        if (r.action() >= CasinoRequest.PLAN) {
            if (menu.kind() != CasinoMenu.Kind.OWNER || !founder(p)) return no(No.NOT_FOUNDER);
            EconomyService.Outcome out = own(p, r);
            dirty(server);
            return out;
        }
        CasinoState s = state(server);
        if (!s.founded) return no(No.CLOSED);
        CasinoBook book = book(server);
        Ctx c = ctx(server);
        book.open(c);
        Guest g = guest(p);
        EconomyService.Outcome out = r.action() >= CasinoRequest.PLEDGE ? menu.kind() == CasinoMenu.Kind.DESK ? desk(p, book, c, g, r) : no(No.NOTHING) : game(p, menu, book, c, g, r);
        dirty(server);
        return out;
    }

    private static EconomyService.@Nullable Outcome game(ServerPlayer p, CasinoMenu menu, CasinoBook book, Ctx c, Guest g, CasinoRequest r) {
        CasinoState s = state(p.level().getServer());
        Section where = menu.section();
        CasinoSnapshot.View last = menu.last;
        boolean more = r.action() == CasinoRequest.HIT || r.action() == CasinoRequest.STAND || r.action() == CasinoRequest.MOVE;
        // Rozohranú kartu smie dohrať aj ten, koho medzitým vykázali.
        No shut = more ? No.NONE : book.enter(where, g, s.room(where).who == Room.RICH ? wealth(p, c, g) : 0, c.day());
        if (shut != No.NONE) return no(shut);
        if (!game(menu.kind()).contains(r.action())) return no(No.NOTHING);
        CasinoState.Played before = latest(s, g);
        No n = switch (r.action()) {
            case CasinoRequest.SPIN, CasinoRequest.PULL -> {
                boolean slots = r.action() == CasinoRequest.PULL;
                CasinoBook.Spin spin = slots ? book.slots(c, g, where, machine(p, menu), r.amount()) : book.roulette(c, g, where, r.a(), r.amount());
                if (spin.no() == No.NONE) {
                    last.round++;
                    last.number = spin.n();
                    last.won = spin.won();
                    last.stake = r.amount();
                    last.potWon = spin.pot();
                    if (slots) last.reels = List.of(spin.pull().a(), spin.pull().b(), spin.pull().c());
                    CasinoShow.player(p, menu.pos(), slots ? sk.realms.economy.content.CasinoEntity.reels(spin.pull()) : spin.n(), slots);
                    if (spin.pot() > 0) tell(p.level().getServer(), "jackpot", p.getGameProfile().name(), spin.pot());
                }
                yield spin.no();
            }
            case CasinoRequest.DEAL -> book.deal(c, g, where, r.amount());
            case CasinoRequest.HIT -> book.play(c, g, true);
            case CasinoRequest.STAND -> book.play(c, g, false);
            case CasinoRequest.SIT -> book.sit(c, g, where, r.amount(), rivals(p.level().getServer(), where));
            default -> book.poker(c, g, r.a());
        };
        if (n == No.NONE && r.action() >= CasinoRequest.DEAL && r.action() != CasinoRequest.STAND) p.level().playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, .7F, 1.3F);
        if (n == No.NONE && (r.action() == CasinoRequest.DEAL || r.action() == CasinoRequest.SIT)) CasinoShow.dealt(p, menu.pos());
        CasinoState.Played now = latest(s, g);
        if (n == No.NONE && now != null && now != before) CasinoShow.result(p, menu.pos(), now);
        return n == No.NONE ? null : no(n);
    }

    private static CasinoState.@Nullable Played latest(CasinoState s, Guest g) {
        List<CasinoState.Played> all = s.played.get(g.id);
        return all == null || all.isEmpty() ? null : all.getFirst();
    }

    private static Odds.Machine machine(ServerPlayer p, CasinoMenu menu) {
        return menu.pos() != null && p.level().getBlockState(menu.pos()).getBlock() instanceof CasinoBlock b && b.piece.slots() ? b.piece.machine() : Odds.Machine.SLOTS;
    }

    /** Hráč zavrel okno stola alebo recepcie: všetko je zas na jeho účte. */
    public static void leave(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        if (!state(server).founded) return;
        book(server).leave(ctx(server), guest(p));
        dirty(server);
    }

    private static List<Integer> game(CasinoMenu.Kind k) {
        return switch (k) {
            case ROULETTE -> List.of(CasinoRequest.SPIN);
            case SLOTS -> List.of(CasinoRequest.PULL);
            case BLACKJACK -> List.of(CasinoRequest.DEAL, CasinoRequest.HIT, CasinoRequest.STAND);
            case POKER -> List.of(CasinoRequest.SIT, CasinoRequest.MOVE);
            default -> List.of();
        };
    }

    /** Súperi v pokri sú mešťania: v spoločnej sále chudobnejší, inde bohatí a magnáti. */
    private static List<Poker.Seat> rivals(MinecraftServer server, Section where) {
        List<CasinoBook.Townsman> some = new ArrayList<>(town(server).stream().filter(t -> where == Section.ALL_IN || where == Section.HALL == t.rank() < 2).toList());
        Collections.shuffle(some);
        List<Poker.Seat> out = new ArrayList<>();
        for (CasinoBook.Townsman t : some) {
            Poker.Seat s = new Poker.Seat();
            s.id = t.id();
            s.name = t.name();
            s.account = t.account();
            s.bluff = Math.floorMod(t.id().hashCode(), 60);
            out.add(s);
        }
        return out;
    }

    private static EconomyService.Outcome desk(ServerPlayer p, CasinoBook book, Ctx c, Guest g, CasinoRequest r) {
        MinecraftServer server = p.level().getServer();
        CasinoState s = state(server);
        long sum = r.amount();
        switch (r.action()) {
            case CasinoRequest.JOIN: return done(book.member(c, g), "join", s.membership);
            case CasinoRequest.REPAY: return done(book.repay(c, g, sum), "repay", Math.min(sum, g.debt));
            case CasinoRequest.BORROW:
                if (!s.on(Trade.LOANS)) return no(No.SECTION_CLOSED);
                return g.debt > 0 || sum > s.loanMax ? no(No.AMOUNT) : done(book.lend(c, g, sum), "borrow", sum);
            case CasinoRequest.PLEDGE: {
                CasinoSnapshot.Thing t = things(p).stream().filter(x -> x.id().equals(r.id()) && x.kind() == r.a()).findFirst().orElse(null);
                if (t == null) return no(No.NOTHING);
                long n = t.kind() == Pledge.FIRM ? 1 : Math.min(sum, t.count()), value = (long) (t.value() * n);
                No out = n <= 0 ? No.AMOUNT : book.pledge(c, g, t.kind(), t.id(), t.name(), n, value);
                if (out == No.NONE) move(server, t.kind(), t.id(), n, g.account, CasinoState.HOUSE, OwnerKind.NPC, CasinoState.HOUSE);
                return done(out, "pledge", book.offer(value));
            }
            case CasinoRequest.REDEEM: {
                Pledge x = s.pledges.stream().filter(q -> Long.toString(q.id).equals(r.id()) && q.owner.equals(g.id)).findFirst().orElse(null);
                if (x == null) return no(No.NOTHING);
                No out = book.redeem(c, x);
                if (out == No.NONE) move(server, x.kind, x.ref, x.units, CasinoState.HOUSE, g.account, OwnerKind.PLAYER, g.id);
                return done(out, "redeem", x.paid);
            }
            default: return no(No.NOTHING);
        }
    }

    /** Akcie alebo celá firma prejdú do úschovy kasína, späť hráčovi alebo zakladateľovi. */
    private static void move(MinecraftServer server, int kind, String ref, long units, String from, String to, OwnerKind as, String owner) {
        Finance.Ctx f = FinanceService.ctx(server);
        if (kind == Pledge.SHARES) f.invest().transfer(f.investCtx(), ref, from, to, units);
        else if (kind == Pledge.FIRM && f.companies().company(ref).isPresent()) f.companies().transfer(ref, as, owner);
    }

    // ---------------------------------------------------------------- nastavenia zakladateľa

    private static EconomyService.Outcome own(ServerPlayer p, CasinoRequest r) {
        MinecraftServer server = p.level().getServer();
        CasinoState s = state(server);
        CasinoBook book = book(server);
        Ctx c = ctx(server);
        long sum = r.amount();
        String mine = EconomyService.account(p).id();
        if (r.action() == CasinoRequest.PLAN) return CasinoHouse.plan(p);
        if (!s.founded) return no(No.CLOSED);
        Guest g = s.guests.get(r.id());
        switch (r.action()) {
            case CasinoRequest.RAZE: {
                EconomyService.Outcome out = VenueSite.raze(p, CasinoHouse.BUILDER);
                if (out.ok()) close(server, c, s, mine);
                return out;
            }
            case CasinoRequest.FILL: return done(sum > 0 && c.ledger().transfer(TxType.CASINO_OWNER, mine, CasinoState.HOUSE, sum, "fill", null, c.day(), c.time()).ok() ? No.NONE : No.FUNDS, "fill", sum);
            case CasinoRequest.DRAW: return done(sum > 0 && c.ledger().transfer(TxType.CASINO_OWNER, CasinoState.HOUSE, mine, sum, "draw", null, c.day(), c.time()).ok() ? No.NONE : No.TILL, "draw", sum);
            case CasinoRequest.SET: return set(server, s, r) ? done(No.NONE, "set", 0) : no(No.AMOUNT);
            case CasinoRequest.LEND: return g == null || g.debt > 0 ? no(No.NOTHING) : done(book.lend(c, g, sum), "lend", sum);
            case CasinoRequest.BAN:
                if (g == null) return no(No.NOTHING);
                g.banned = !g.banned;
                return done(No.NONE, g.banned ? "ban" : "unban", 0);
            case CasinoRequest.INVITE:
                if (g == null) return no(No.NOTHING);
                g.invited = !g.invited;
                return done(No.NONE, g.invited ? "invite" : "uninvite", 0);
            case CasinoRequest.SELL: {
                Pledge x = s.pledges.stream().filter(q -> Long.toString(q.id).equals(r.id())).findFirst().orElse(null);
                if (x == null) return no(No.NOTHING);
                String buyer = NpcService.city(server).groups().stream().map(HouseholdGroup::accountId).max(Comparator.comparingLong(a -> c.ledger().balance(a))).orElse("");
                No out = book.sell(c, x, buyer);
                return done(out == No.FUNDS ? No.NO_BUYER : out, "sell", x.value);
            }
            case CasinoRequest.DARE:
                if (sum < CasinoState.HOME || sum > CasinoState.WITH) return no(No.NOTHING);
                boolean first = s.dare == CasinoState.NOWHERE;
                dare(server, (int) sum);
                return done(No.NONE, sum == CasinoState.WITH ? "dare_with" : first ? "dare_new" : "dare", 0);
            default: return no(No.NOTHING);
        }
    }

    /** Zbúrané kasíno: rozohrané karty sa vrátia hosťom, zálohy majiteľom, žetóny aj kasa na účty. */
    private static void close(MinecraftServer server, Ctx c, CasinoState s, String mine) {
        s.founded = false;
        s.dare = CasinoState.NOWHERE;
        s.dareSince = s.dareLeft = -1;
        DareService.vanish();
        Ledger l = c.ledger();
        for (Pledge x : List.copyOf(s.pledges)) if (x.kind != Pledge.HOME) move(server, x.kind, x.ref, x.units, CasinoState.HOUSE, x.account, OwnerKind.PLAYER, x.owner);
        s.pledges.clear();
        s.blackjack.values().stream().filter(h -> !h.over()).forEach(h -> h.phase = Blackjack.Phase.PUSH);
        s.poker.clear();
        s.blackjack.clear();
        for (Guest g : s.guests.values()) if (g.player && l.balance(CasinoState.chips(g.id)) > 0) l.transfer(TxType.CASINO_CHIPS, CasinoState.chips(g.id), g.account, l.balance(CasinoState.chips(g.id)), "cash", null, c.day(), c.time());
        for (String a : List.of(CasinoState.TABLE, CasinoState.POT, CasinoState.HOUSE)) if (l.balance(a) > 0) l.transfer(TxType.CASINO_OWNER, a, mine, l.balance(a), "draw", null, c.day(), c.time());
    }

    private static boolean set(MinecraftServer server, CasinoState s, CasinoRequest r) {
        long v = r.amount();
        int a = r.a();
        boolean on = v > 0;
        Room room = a < s.rooms.length ? s.rooms[a] : s.rooms[0];
        switch (r.id()) {
            // Zakladateľ smie nastaviť aj škodlivé číslo; hra varuje, nezakazuje (docs/economy/51).
            case "returns" -> s.returns[Math.min(a, 3)] = (int) Math.min(v, a == Game.POKER.ordinal() ? 10_000 : 20_000);
            case "style" -> s.style(a);
            case "pot_cut" -> s.potCut = (int) Math.min(v, 5_000);
            case "pot_goal" -> s.potGoal = v;
            case "pot_for" -> s.potFor = "";
            case "trade" -> s.trades[Math.min(a, s.trades.length - 1)] = on;
            case "loan_bps" -> s.loanBps = (int) Math.min(v, 1_000_000);
            case "loan_max" -> s.loanMax = v;
            case "take" -> s.takeProperty = on;
            case "pledge_bps" -> s.pledgeBps = (int) Math.min(v, 100_000);
            case "pledge_days" -> s.pledgeDays = (int) Math.max(1, Math.min(v, 56));
            case "bar" -> s.barPrice = v;
            case "membership" -> s.membership = v;
            case "room_price" -> s.roomPrice = v;
            case "dare_stakes" -> s.dareStakes = (int) Math.max(1, Math.min(v, 1_000));
            case "dare_bonus" -> s.dareBonus = (int) Math.min(v, 10_000);
            case "open" -> room.open = on;
            case "who" -> room.who = (int) Math.min(v, Room.INVITED);
            case "wealth" -> room.wealth = v;
            case "min" -> room.min = Math.max(1, v);
            case "max" -> room.max = Math.max(1, v);
            default -> {
                if (!r.id().startsWith("pot_for:") || !s.guests.containsKey(r.id().substring(8))) return false;
                s.potFor = r.id().substring(8);
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- večer

    /** Ľudia, ktorí môžu večer prísť: dospelí mešťania za svoje domácnosti a magnáti. */
    private static List<CasinoBook.Townsman> town(MinecraftServer server) {
        Ledger ledger = EconomyService.state(server).ledger();
        Map<String, HouseholdGroup> groups = new LinkedHashMap<>();
        for (HouseholdGroup h : NpcService.city(server).groups()) groups.put(h.key(), h);
        List<CasinoBook.Townsman> out = new ArrayList<>();
        for (Townsfolk.Home h : Townsfolk.homes(server)) {
            HouseholdGroup g = groups.get(h.group());
            if (g == null || h.age() < 18) continue;
            out.add(new CasinoBook.Townsman(h.id().toString(), h.name(), g.accountId(), ledger.balance(g.accountId()) / 3, Math.max(1, g.households() / 3), g.householdClass().ordinal()));
        }
        for (MagnateBook.Magnate m : PowerService.state(server).magnates.active()) {
            out.add(new CasinoBook.Townsman(Townsfolk.magnate(m.id).toString(), "#realms_economy.magnate." + m.id, m.account(), ledger.balance(m.account()), 1, 3));
        }
        return out;
    }

    static void tick(MinecraftServer server, long day) {
        CasinoState s = state(server);
        if (!s.founded || s.lastDay >= day) return;
        Ctx c = new Ctx(EconomyService.state(server).ledger(), day, EconomyService.time(server), new Random(s.seed ^ day));
        List<String> workers = NpcService.city(server).groups().stream().filter(g -> g.householdClass().ordinal() == 0).map(HouseholdGroup::accountId).toList();
        ServerPlayer host = s.founder.isEmpty() ? null : server.getPlayerList().getPlayer(UUID.fromString(s.founder));
        CasinoBook tonight = book(server);
        tonight.shunned = sk.realms.economy.api.CasinoApi.shame(server);
        for (CasinoBook.Fate f : tonight.night(c, town(server), workers, CityMarket.TREASURY)) {
            // O dom ho pripravil ten, komu kasíno patrí: na to sa nezabúda.
            if (f.home() && !s.founder.isEmpty()) Minds.happen(server, UUID.fromString(f.id()), Happening.CASINO_HOME, s.founder, host == null ? "#realms_economy.mind.casino_owner" : host.getGameProfile().name());
            else Minds.happen(server, UUID.fromString(f.id()), f.home() ? Happening.CASINO_HOME : f.won() ? Happening.CASINO_WON : Happening.CASINO_LOST);
        }
        kept(server, s);
        dirty(server);
        ServerPlayer boss = s.founder.isEmpty() ? null : server.getPlayerList().getPlayer(UUID.fromString(s.founder));
        if (boss == null || s.evenings.isEmpty()) return;
        Evening e = s.evenings.getLast();
        boss.sendSystemMessage(Component.translatable("realms_economy.casino.morning", e.guests, (e.profit < 0 ? "−" : "+") + Math.abs(e.profit) + " €", Component.translatable("realms_economy.casino.why." + e.why)));
    }

    /** Prepadnuté akcie a firmy hráčov prejdú zakladateľovi; domy mešťanov ostávajú v zozname, nesú nájom alebo sa predajú. */
    private static void kept(MinecraftServer server, CasinoState s) {
        if (s.founder.isEmpty()) return;
        String boss = Ledger.playerAccountId(UUID.fromString(s.founder));
        for (Pledge x : List.copyOf(s.pledges)) {
            if (!x.kept || x.kind == Pledge.HOME) continue;
            move(server, x.kind, x.ref, x.units, CasinoState.HOUSE, boss, OwnerKind.PLAYER, s.founder);
            s.pledges.remove(x);
            ServerPlayer p = server.getPlayerList().getPlayer(UUID.fromString(x.owner));
            if (p != null) p.sendSystemMessage(Component.translatable("realms_economy.casino.lost_thing", Component.translatable(x.name)));
        }
    }

    private static void tell(MinecraftServer server, String key, Object... args) { server.getPlayerList().broadcastSystemMessage(Component.translatable("realms_economy.casino." + key, args), false); }

    // ---------------------------------------------------------------- prehľad okna

    public static CasinoSnapshot.View view(ServerPlayer p, CasinoMenu menu, EconomyService.@Nullable Outcome outcome) {
        MinecraftServer server = p.level().getServer();
        CasinoState s = state(server);
        Ctx c = ctx(server);
        CasinoSnapshot.View v = new CasinoSnapshot.View();
        v.day = c.day();
        v.balance = EconomyService.account(p).balance();
        v.founded = s.founded;
        v.founder = founder(p);
        v.section = menu.section().ordinal();
        v.dare = dare(server);
        if (outcome != null) {
            v.message = outcome.messageKey();
            v.messageAmount = outcome.amount();
            v.messageOk = outcome.ok();
        }
        if (menu.kind() == CasinoMenu.Kind.OWNER) {
            if (v.founder) owner(server, s, c, v);
            return v;
        }
        if (!s.founded) {
            v.shut = No.CLOSED.key();
            return v;
        }
        CasinoBook book = book(server);
        Guest g = guest(p);
        Section where = menu.section();
        v.luck = g.luck;
        v.chips = c.ledger().balance(book.chips(c, g.id)) + c.ledger().balance(g.account);
        v.section = where.ordinal();
        v.min = s.min(where);
        v.max = s.max(where, c.day());
        if (menu.kind() == CasinoMenu.Kind.DESK) {
            desk(p, s, g, v);
            return v;
        }
        No shut = book.enter(where, g, s.room(where).who == Room.RICH ? wealth(p, c, g) : 0, c.day());
        if (shut != No.NONE) {
            v.shut = shut.key();
            v.shutAmount = s.room(where).wealth;
        }
        Game game = Game.valueOf(menu.kind().name());
        v.back = s.back(game, g.luck, c.day());
        v.plain = s.back(game, 0, c.day());
        v.played = s.played.getOrDefault(g.id, List.of()).stream().filter(x -> x.game() == game.ordinal()).toList();
        CasinoSnapshot.View last = menu.last;
        v.round = last.round;
        v.number = last.number;
        v.won = last.won;
        v.stake = last.stake;
        v.reels = last.reels;
        v.potWon = last.potWon;
        v.spins = s.spins;
        v.pot = c.ledger().balance(CasinoState.POT);
        v.potGoal = s.potGoal;
        if (game == Game.SLOTS) {
            Odds.Machine m = machine(p, menu);
            v.machine = m.ordinal();
            v.chance = Odds.hits(m, Math.max(0, v.back - s.potCut)) * 100;
        }
        if (game == Game.BLACKJACK) blackjack(s.blackjack.get(g.id), v);
        if (game == Game.POKER) poker(s.poker.get(g.id), v);
        return v;
    }

    private static void blackjack(Blackjack.@Nullable Hand h, CasinoSnapshot.View v) {
        if (h == null) return;
        v.phase = h.phase.ordinal();
        v.over = h.over();
        v.stake = h.stake;
        v.won = h.pays();
        v.mine = h.mine;
        v.table = h.over() ? h.dealer : List.of(h.dealer.getFirst());
        if (h.over()) return;
        v.busts = Blackjack.busts(h.mine);
        v.chance = Blackjack.stands(h.mine, h.dealer.getFirst());
    }

    private static void poker(Poker.@Nullable Hand h, CasinoSnapshot.View v) {
        if (h == null) return;
        Poker.Seat me = h.seats.getFirst();
        v.over = h.over;
        v.phase = h.board.size();
        v.stake = h.unit;
        v.mine = me.cards;
        v.table = h.board;
        v.inPot = h.pot();
        if (h.over) v.won = Poker.shares(h, h.pot() * v.back / 10_000)[0] - (h.cap - me.in);
        v.call = h.call();
        v.raise = h.raise();
        List<Integer> all = new ArrayList<>(me.cards);
        all.addAll(h.board);
        v.kind = h.board.isEmpty() ? me.cards.get(0) / 4 == me.cards.get(1) / 4 ? 1 : 0 : Poker.kind(Poker.rank(all));
        long rivals = h.seats.stream().skip(1).filter(x -> !x.folded).count();
        if (!h.over) v.chance = Poker.equity(me.cards, h.board, (int) rivals, 400, new Random(h.pot() * 31 + h.board.size())) * 100;
        for (int i = 0; i < h.seats.size(); i++) {
            Poker.Seat x = h.seats.get(i);
            v.seats.add(new CasinoSnapshot.Seat(x.name, i == 0 || h.over && h.shown && !x.folded ? x.cards : List.of(), x.in, x.folded, x.did, x.sum, h.over && h.winners.contains(i)));
        }
    }

    private static void desk(ServerPlayer p, CasinoState s, Guest g, CasinoSnapshot.View v) {
        v.things = things(p);
        v.pledges = s.pledges.stream().filter(x -> x.owner.equals(g.id) && !x.kept).toList();
        v.pledgeBps = s.pledgeBps;
        v.pledgeDays = s.pledgeDays;
        v.loanBps = s.loanBps;
        v.loanMax = s.loanMax;
        v.debt = g.debt;
        v.membership = s.membership;
        v.memberUntil = g.memberUntil;
        v.takes = s.on(Trade.PROPERTY);
        v.lends = s.on(Trade.LOANS);
        v.joins = s.on(Trade.MEMBERSHIP);
    }

    private static void owner(MinecraftServer server, CasinoState s, Ctx c, CasinoSnapshot.View v) {
        v.price = VenuePlan.info(CasinoHouse.PLAN).price();
        VenueData.Site site = CasinoHouse.site(server);
        v.building = site != null && !site.done;
        v.till = c.ledger().balance(CasinoState.HOUSE);
        v.pot = c.ledger().balance(CasinoState.POT);
        v.biggest = book(server).biggest(c.day());
        CasinoState copy = GSON.fromJson(GSON.toJson(s), CasinoState.class);
        copy.blackjack.clear();
        copy.poker.clear();
        copy.played.clear();
        Map<String, Guest> some = new LinkedHashMap<>();
        copy.guests.entrySet().stream().filter(e -> !e.getKey().equals(s.founder))
                .sorted(Comparator.comparingLong((Map.Entry<String, Guest> e) -> e.getValue().player ? -1L << 40 : e.getValue().debt > 0 ? -1L << 30 : e.getValue().lastDay >= c.day() - 1 ? -Math.abs(e.getValue().total) - (1L << 20) : 0))
                .limit(LISTED).forEach(e -> some.put(e.getKey(), e.getValue()));
        copy.guests = some;
        v.state = copy;
    }

    // ---------------------------------------------------------------- hlavné menu a sprievodca

    public static void register() {
        CasinoHouse.register();
        HubService.secret(HUB);
        HubService.add(new HubService.Entry(HUB, CasinoService::founder, CasinoService::openOwner));
        HubService.notes((p, out) -> {
            CasinoState s = state(p.level().getServer());
            if (!founder(p)) return;
            if (!s.founded) out.put(HUB + "#realms_economy.casino.tab.overview", "realms_economy.casino.note.build|");
            else if (!s.evenings.isEmpty()) out.put(HUB + "#realms_economy.casino.tab.overview", "realms_economy.casino.note.profit|" + String.format(java.util.Locale.ROOT, "%,d", s.evenings.getLast().profit).replace(',', ' ').replace('-', '−') + " €");
        });
        sk.realms.economy.guide.Guide.secret("realms_economy.guide.casino");
        sk.realms.economy.guide.Guide.add(new sk.realms.economy.guide.Guide.Chapter("realms_economy.guide.casino", List.of(
                sk.realms.economy.guide.Guide.step("build", p -> of(p).founded).opens(CasinoService::openOwner),
                sk.realms.economy.guide.Guide.step("till", p -> of(p).founded && EconomyService.state(p.level().getServer()).ledger().balance(CasinoState.HOUSE) >= 5_000).opens(CasinoService::openOwner),
                sk.realms.economy.guide.Guide.tip("returns"),
                sk.realms.economy.guide.Guide.step("night", p -> !of(p).evenings.isEmpty()).opens(CasinoService::openOwner),
                sk.realms.economy.guide.Guide.step("dare", p -> of(p).dare != CasinoState.NOWHERE).opens(CasinoService::openOwner))).after(CasinoService::founder));
    }

    private static CasinoState of(ServerPlayer p) { return state(p.level().getServer()); }
}
