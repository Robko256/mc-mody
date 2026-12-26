package sk.realms.economy.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import sk.realms.economy.commerce.ShopBook;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyResult;
import sk.realms.economy.core.company.CompanyRules;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.finance.Loan;
import sk.realms.economy.finance.TradeBook;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Townsfolk;
import sk.realms.economy.net.PowerSnapshot;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.power.MagnateBook;
import sk.realms.economy.power.Might;
import sk.realms.economy.power.Might.Aim;
import sk.realms.economy.power.MightBook;
import sk.realms.economy.power.MightBook.Act;
import sk.realms.economy.power.Numbers;
import sk.realms.economy.power.Power.Refusal;
import sk.realms.economy.power.Power.Result;
import sk.realms.economy.power.PowerState;
import sk.realms.economy.power.SealBook;
import sk.realms.economy.power.Words;

/** Moci operátora vo svete: na koho sa dá mieriť, na koho sa práve pozerá, a moci, ktoré menia svet a nie čísla. */
public final class MightService {
    private static final int REACH = 72, PEOPLE = 200, SHOWN = 60;
    private static final String FOLK = "folk|", POWER = "realms_economy.might.obey";

    private MightService() {
    }

    // ---------------------------------------------------------------- na koho

    static Map<Aim, List<PowerSnapshot.Target>> targets(ServerPlayer p, Ctx c, PowerState s) {
        MinecraftServer server = p.level().getServer();
        Map<Aim, List<PowerSnapshot.Target>> out = new EnumMap<>(Aim.class);
        List<PowerSnapshot.Target> shops = new ArrayList<>(), companies = new ArrayList<>(), others = new ArrayList<>(), firms = new ArrayList<>();
        String me = p.getUUID().toString();
        for (Company co : c.companies().all()) {
            if (!co.active() || co.ownerKind() != OwnerKind.PLAYER) continue;
            ShopBook.Shop shop = s.shops().shops.get(co.id());
            String owner = co.ownedBy(OwnerKind.PLAYER, me) ? Words.key("might.yours") : Words.text(name(server, co.owner()));
            PowerSnapshot.Target t = new PowerSnapshot.Target("c|" + co.id(), Words.text(co.name()), owner, "", 0, 0);
            companies.add(t);
            (shop != null && !shop.places.isEmpty() ? shops : others).add(t);
        }
        for (NpcFirm f : c.npc().activeFirms()) firms.add(new PowerSnapshot.Target("f|" + f.id(), Words.firm(f), Words.key("npc.sector." + f.sector().key()), "", 0, 0));
        out.put(Aim.SHOP, shops);
        out.put(Aim.COMPANY, companies);
        out.put(Aim.TRADER, join(shops, firms));
        out.put(Aim.BUSINESS, join(shops, others, firms));

        List<PowerSnapshot.Target> purses = new ArrayList<>(), people = new ArrayList<>(), minds = new ArrayList<>(), magnates = new ArrayList<>();
        for (Account a : c.ledger().accounts()) if (a.kind() == AccountKind.PLAYER) purses.add(new PowerSnapshot.Target(a.id(), Words.text(a.name()), Words.money(a.balance()), "", a.balance(), 0));
        purses.sort(Comparator.comparing(t -> !t.id().equals(EconomyService.account(p).id())));
        for (MagnateBook.Magnate m : s.magnates.active()) {
            long has = c.ledger().balance(m.account());
            purses.add(new PowerSnapshot.Target(m.account(), m.word(), Words.money(has), "", has, 0));
            magnates.add(new PowerSnapshot.Target(m.id, m.word(), Words.money(has), "", has, 0));
        }
        for (Folk.Person x : Folk.all(server).values()) {
            if (!x.adult() || minds.size() >= PEOPLE) continue;
            PowerSnapshot.Target t = new PowerSnapshot.Target(FOLK + x.id(), person(x), x.roles().isEmpty() ? "" : "k:" + x.roles().getFirst().key(), "", 0, 0);
            minds.add(t);
            if (Townsfolk.account(server, x.id()).isEmpty()) continue;
            people.add(t);
            purses.add(t);
        }
        out.put(Aim.PURSE, purses);
        out.put(Aim.PERSON, people);
        out.put(Aim.MIND, minds);
        out.put(Aim.MAGNATE, magnates);

        List<PowerSnapshot.Target> list = new ArrayList<>();
        for (Loan l : s.finance().credit.loans) if (l.status == Loan.ACTIVE) list.add(new PowerSnapshot.Target(Long.toString(l.id), Words.account(c, s.magnates, l.borrower), Words.money(l.left), "", l.left, 0));
        out.put(Aim.LOAN, list);
        list = new ArrayList<>();
        for (MarketGood g : c.marketRules().goods()) {
            long price = c.economy().market().mid(g.id(), c.marketRules()) / 100;
            list.add(new PowerSnapshot.Target(g.id(), Words.item(g.id()), Words.money(price), g.id(), price, 0));
        }
        out.put(Aim.GOOD, list);
        list = new ArrayList<>();
        for (NpcBank b : c.npc().banks()) {
            if (!b.active()) continue;
            long deposits = c.npc().allDeposits(c.ledger(), b.id()), has = c.ledger().balance(b.accountId());
            // Aký veľký nápor banka zaplatí z vlastného; mestskú navyše vždy zachráni centrálna banka.
            list.add(new PowerSnapshot.Target(b.id(), Words.bank(b), Words.money(has), "", b.reputation() * 100L, b.id().equals("city") ? 10_000 : deposits <= 0 ? 10_000 : Math.min(10_000, has * 10_000 / deposits)));
        }
        out.put(Aim.BANK, list);
        list = new ArrayList<>();
        for (Listing l : c.invest().listings.values()) if (!l.halted) list.add(new PowerSnapshot.Target(l.id, Words.listing(c, l), Words.money(Math.max(1, Math.round(l.price / 100.0))), "", Math.round(l.price / 100.0), Math.round(l.value / 100.0)));
        out.put(Aim.SHARE, list);
        list = new ArrayList<>();
        for (TradeBook.City x : TradeBook.City.values()) list.add(new PowerSnapshot.Target(x.name(), "k:" + x.translationKey(), "", "", 0, 0));
        out.put(Aim.CITY, list);
        list = new ArrayList<>();
        for (VenuePlan.Info i : VenuePlan.all()) if (VenueSite.offered(i)) list.add(new PowerSnapshot.Target(i.id(), "k:" + i.nameKey(), Words.text(i.width() + " × " + i.depth()), "", 0, 0));
        out.put(Aim.VENUE, list);
        list = new ArrayList<>();
        for (MagnateBook.Bid b : s.magnates.bids.values()) {
            Listing l = c.invest().listings.get(b.listing);
            if (l != null) list.add(new PowerSnapshot.Target(b.listing, Words.listing(c, l), Words.account(c, s.magnates, b.bidder), "", 0, 0));
        }
        out.put(Aim.BID, list);
        return out;
    }

    @SafeVarargs
    private static List<PowerSnapshot.Target> join(List<PowerSnapshot.Target>... parts) {
        List<PowerSnapshot.Target> out = new ArrayList<>();
        for (List<PowerSnapshot.Target> x : parts) out.addAll(x);
        return out;
    }

    private static String person(Folk.Person x) { return x.name().startsWith("#") ? "k:" + x.name().substring(1) : Words.text(x.name()); }

    private static String name(MinecraftServer server, String player) {
        Ledger l = EconomyService.state(server).ledger();
        String account = Ledger.playerAccountId(UUID.fromString(player));
        return l.hasAccount(account) ? l.account(account).name() : "?";
    }

    /** Na čo sa operátor pozerá: podnik, banka alebo človek. Prázdne = nič z toho. */
    public static String aimed(ServerPlayer p) {
        ServerLevel level = p.level();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle(), end = eye.add(look.scale(REACH));
        HitResult hit = p.pick(REACH, 1F, false);
        double far = hit.getType() == HitResult.Type.MISS ? REACH * REACH : hit.getLocation().distanceToSqr(eye);
        EntityHitResult body = ProjectileUtil.getEntityHitResult(p, eye, end, new AABB(eye, end).inflate(1), e -> e.isPickable() && !e.isSpectator(), far);
        if (body != null) {
            Entity e = body.getEntity();
            if (e instanceof Player x) return EconomyService.account((ServerPlayer) x).id();
            UUID id = Folk.of(e);
            if (id != null) return FOLK + id;
        }
        if (!(hit instanceof BlockHitResult b) || hit.getType() == HitResult.Type.MISS) return "";
        BlockPos at = b.getBlockPos();
        MinecraftServer server = level.getServer();
        if (level.dimension() == net.minecraft.world.level.Level.OVERWORLD) for (VenueData.Site s : VenueData.get(server).sites) {
            if (!s.company.isEmpty() && s.lot().isInside(at)) return building(server, s.company);
        }
        ShopBook.Shop shop = CommerceService.state(server).shops.at(CommerceService.key(level, sk.realms.economy.content.PanelBlock.originOf(at, level.getBlockState(at))));
        return shop == null ? "" : "c|" + shop.company;
    }

    private static String building(MinecraftServer server, String company) {
        for (NpcBank b : PlayerBankService.wire(server).playerBanks()) if (b.active() && b.companyId().equals(company)) return "b|" + b.id();
        return "c|" + company;
    }

    // ---------------------------------------------------------------- prehľad

    static void fill(PowerSnapshot.View v, Ctx c, PowerState s, ServerPlayer p, String aimed) {
        v.targets = targets(p, c, s);
        v.aimed = aimed;
        for (var e : Map.of(Might.FEE, "fee|", Might.RATE, "cbrate|", Might.TREASURY, "treasury|", Might.WAGES, "basewage|", Might.SCHOOL, "school|").entrySet()) {
            Numbers.Num n = Numbers.find(c, s, e.getValue());
            if (n != null) v.now.put(e.getKey().key(), n.value());
        }
        for (int i = s.mights.log.size() - 1; i >= 0 && v.acts.size() < SHOWN; i--) {
            Act a = s.mights.log.get(i);
            v.acts.add(new PowerSnapshot.Done(a.id, a.day, a.might.ordinal(), "", a.word, a.might.unit == Might.Unit.WORD ? "" : MightBook.amount(a.might, a.amount), a.forever() ? -1 : a.until,
                    a.runs(c.day()), a.undone, !a.undone && !a.might.is(Might.Flag.FINAL)));
        }
        // Zamknuté čísla zo starej pečate: v novom okne sa dajú už len uvoľniť.
        for (SealBook.Entry e : s.seal.log) {
            SealBook.Pin pin = s.seal.pins.get(e.number);
            if (e.undone || pin == null || pin.mode == SealBook.RELEASE || s.mights.log.stream().anyMatch(a -> a.entries.contains(e.id))) continue;
            v.acts.add(new PowerSnapshot.Done(-e.id, e.day, -1, e.word, e.subject, "", pin.mode == SealBook.LOCK ? -1 : pin.until, true, false, true));
        }
        v.seeing = s.mights.runs(Might.SEE_ALL, c.day());
        if (v.seeing) v.secrets.addAll(SealBook.secrets(c, s));
    }

    // ---------------------------------------------------------------- spustenie

    static Result run(ServerPlayer p, Ctx c, PowerState s, int might, String target, long amount, int time, boolean tell) {
        if (might < 0 || might >= Might.values().length || time < 0 || time >= Might.TIMES) return Result.no(Refusal.AMOUNT);
        Might m = Might.values()[might];
        MinecraftServer server = p.level().getServer();
        String who = p.getGameProfile().name(), word = "", real = target;
        if (m.aim != Aim.NONE && m.aim != Aim.TEXT) {
            PowerSnapshot.Target t = targets(p, c, s).getOrDefault(m.aim, List.of()).stream().filter(x -> x.id().equals(target)).findFirst().orElse(null);
            if (t == null) return Result.no(Refusal.NOT_FOUND);
            word = t.word();
        }
        UUID person = target.startsWith(FOLK) ? UUID.fromString(target.substring(FOLK.length())) : null;
        if (m.aim == Aim.PURSE && person != null) real = Townsfolk.account(server, person);
        switch (m) {
            case HIRE, SACK, LEAVE -> {
                Act a = s.mights.record(c, s, who, m, target, word, 0, time, tell);
                a.keys.put((m == Might.LEAVE ? "away|" : "job|") + person, m == Might.SACK ? 0L : 1L);
                s.mights.refresh(c, s);
                if (m == Might.LEAVE) {
                    a.homes = c.npc().settle(-1);
                    Folk.Where w = Folk.where(server, person);
                    if (w != null && w.body() != null) w.body().discard();
                } else Townsfolk.work(server, person, m == Might.HIRE);
                return Result.ok(0);
            }
            case OBEY -> {
                String me = p.getUUID().toString();
                if (!Minds.bind(server, person, me, POWER, 0)) return Result.no(Refusal.REFUSED);
                for (MagnateBook.Magnate x : s.magnates.active()) if (Townsfolk.magnate(x.id).equals(person)) {
                    x.relation.put(me, 100);
                    x.pact.put(me, time == 3 ? Long.MAX_VALUE : c.day() + Might.days(time));
                }
                s.mights.record(c, s, who, m, target, word, 0, time, tell);
                return Result.ok(0);
            }
            case BUILD -> {
                ServerLevel level = p.level();
                VenuePlan.Info info = VenuePlan.info(target);
                Direction facing = p.getDirection().getOpposite();
                BlockPos front = p.blockPosition().relative(p.getDirection(), 4), origin = info.origin(front, facing);
                if (VenueSite.problem(level, info, origin, facing) != null) return Result.no(Refusal.NO_LOT);
                VenueSite.buildNow(level, target, "", Component.translatable(info.nameKey()).getString(), "", origin, facing);
                s.mights.record(c, s, who, m, origin.getX() + "|" + origin.getY() + "|" + origin.getZ(), word, 0, 0, false);
                return Result.ok(0);
            }
            case TAKE -> {
                Refusal no = take(p, c, target);
                if (no == Refusal.NONE) s.mights.record(c, s, who, m, target, word, 0, 0, tell);
                return no == Refusal.NONE ? Result.ok(0) : Result.no(no);
            }
            default -> {
                return s.mights.run(c, s, who, m, real, word, amount, time, tell);
            }
        }
    }

    /** Podnik prejde na operátora: hráčsky zmení majiteľa, mestskú firmu nahradí rovnaký podnik s jej menom a peniazmi. */
    private static Refusal take(ServerPlayer p, Ctx c, String target) {
        String me = p.getUUID().toString(), account = EconomyService.account(p).id();
        Company co = MightBook.company(c, target);
        if (co != null) {
            if (co.ownedBy(OwnerKind.PLAYER, me)) return Refusal.ALREADY;
            c.companies().transfer(co.id(), OwnerKind.PLAYER, me);
            return Refusal.NONE;
        }
        NpcFirm f = MightBook.firm(c, target);
        if (f == null) return Refusal.NOT_FOUND;
        CompanyType type = switch (f.sector()) {
            case FOOD -> CompanyType.BAKERY;
            case MINING -> CompanyType.MINING;
            case CRAFTS -> CompanyType.WORKSHOP;
            case HOUSING -> CompanyType.CONSTRUCTION;
        };
        CompanyRules r = c.companies().rules();
        // Založenie operátora nič nestojí: dostane presne toľko, koľko nový podnik pýta.
        c.pay(TxType.OPERATOR, Ledger.ISSUANCE, account, r.openingPrice(type) + r.openingCapital(type), "take");
        CompanyResult made = CompanyService.open(p, PowerText.word(Words.firm(f)).getString(), type, false, "take:" + UUID.randomUUID());
        if (made == null || !made.ok()) {
            c.pay(TxType.OPERATOR, account, Ledger.ISSUANCE, r.openingPrice(type) + r.openingCapital(type), "take");
            return Refusal.NOT_ALLOWED;
        }
        long cash = Math.max(0, c.ledger().balance(f.accountId()));
        if (cash > 0) c.pay(TxType.TRANSFER, f.accountId(), account, cash, "take");
        c.npc().crash(c.ledger(), c.events(), c.economy().centralBank(), c.npcRules(), f, c.day());
        return Refusal.NONE;
    }

    // ---------------------------------------------------------------- vrátenie a koniec

    static Result undo(ServerPlayer p, Ctx c, PowerState s, long id) {
        String who = p.getGameProfile().name();
        if (id < 0) return s.seal.undo(c, s, who, -id);
        Act a = s.mights.find(id);
        Result r = s.mights.undo(c, s, who, id);
        if (r.ok()) after(p.level().getServer(), a);
        return r;
    }

    /** Raz za deň: moci, ktorým včera skončil čas. */
    static void onNewDay(MinecraftServer server, PowerState s) {
        if (s.mights.ended == null) return;
        for (Act a : s.mights.ended) if (a.might != Might.BUILD) after(server, a);
        s.mights.ended = null;
    }

    /** Čo po skončenom alebo vrátenom zásahu musí upratať svet. */
    private static void after(MinecraftServer server, Act a) {
        switch (a.might) {
            case HIRE, SACK -> Townsfolk.work(server, UUID.fromString(a.target.substring(FOLK.length())), a.might == Might.SACK);
            case OBEY -> {
                UUID id = UUID.fromString(a.target.substring(FOLK.length()));
                sk.realms.economy.mind.Mind.Grip g = Minds.of(server, id).grip;
                if (g != null && g.power.equals(POWER)) Minds.unbind(server, id);
            }
            case BUILD -> {
                String[] at = a.target.split("\\|");
                BlockPos origin = new BlockPos(Integer.parseInt(at[0]), Integer.parseInt(at[1]), Integer.parseInt(at[2]));
                VenueData d = VenueData.get(server);
                for (VenueData.Site x : List.copyOf(d.sites)) if (x.company.isEmpty() && x.origin.equals(origin) && !x.razing) VenueSite.raze(d, x);
            }
            default -> {
            }
        }
    }
}
