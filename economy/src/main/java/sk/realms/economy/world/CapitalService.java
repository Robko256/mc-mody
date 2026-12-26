package sk.realms.economy.world;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.capital.AuditBook;
import sk.realms.economy.capital.BailiffBook;
import sk.realms.economy.capital.BondBook;
import sk.realms.economy.capital.EmissionDesk;
import sk.realms.economy.capital.Capital.Refusal;
import sk.realms.economy.capital.Capital.Result;
import sk.realms.economy.capital.CapitalRules;
import sk.realms.economy.capital.CapitalState;
import sk.realms.economy.capital.EquityBook;
import sk.realms.economy.capital.FundBook;
import sk.realms.economy.capital.FundBook.BigFund;
import sk.realms.economy.capital.HedgeBook;
import sk.realms.economy.capital.InfraBook;
import sk.realms.economy.capital.LenderBook;
import sk.realms.economy.capital.TraceBook;
import sk.realms.economy.config.CapitalConfig;
import sk.realms.economy.config.NpcConfig;
import sk.realms.economy.content.CapitalBlockEntity;
import sk.realms.economy.content.CapitalContent;
import sk.realms.economy.content.CapitalPanel;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.finance.Loan;
import sk.realms.economy.finance.TradeBook;
import sk.realms.economy.menu.CapitalMenu;
import sk.realms.economy.net.CapitalRequest;
import sk.realms.economy.net.CapitalSnapshot;
import sk.realms.economy.net.ExchangeRequest;
import sk.realms.economy.net.ExchangeSnapshot;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.power.Words;

/** Veľké fondy, dlhopisy, nebankovka, exekútor a audítor na serveri: denná dávka, akcie s overením, bloky, pečate a prehľady. */
public final class CapitalService {
    private static final Gson GSON = new Gson();
    private static final int SLOW = 100;
    /** Posledná otázka na záujem o dlhopisy; nič nemení, stačí v pamäti. */
    private static final Map<UUID, ExchangeRequest> ASKED = new java.util.concurrent.ConcurrentHashMap<>();

    private CapitalService() {
    }

    public static CapitalState state(MinecraftServer server) { return CapitalSavedData.get(server).state(); }

    public static long lastDay(MinecraftServer server) { return state(server).lastDay; }

    static void dirty(MinecraftServer server) {
        CapitalSavedData.get(server).setDirty();
        FinanceService.dirty(server);
    }

    /** Iný modul zmenil majetok cez pravidlá Economy (akcie, fondy, dlhopisy). */
    public static void changed(MinecraftServer server) { dirty(server); }

    // ---------------------------------------------------------------- denná dávka

    /** Audit z okna podniku: na počkanie, jedna cena, známka platí hneď. */
    static EconomyService.Outcome audit(ServerPlayer p, String company) {
        MinecraftServer server = p.level().getServer();
        wire(server);
        EconomyService.Outcome out = done(state(server).audits.order(FinanceService.ctx(server), CapitalConfig.rules(), state(server), p.getUUID().toString(), company, false), "audited");
        CapitalSavedData.get(server).setDirty();
        return out;
    }

    static void wire(MinecraftServer server) {
        state(server).wire(() -> FinanceService.ctx(server), CapitalConfig.rules(), FinanceService.state(server), PowerService.state(server));
    }

    static void tick(MinecraftServer server, long day) {
        if (!NpcConfig.enabled()) return;
        CapitalState s = state(server);
        if (s.lastDay < day && PowerService.lastDay(server) >= day) {
            s.onNewDay(FinanceService.ctx(server, day), CapitalConfig.rules());
            dirty(server);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.containerMenu instanceof CapitalMenu menu) menu.refreshIfNewDay(p);
        }
        if (server.overworld().getGameTime() % SLOW != 0) return;
        seals(server, s);
        tell(server, s);
    }

    /** Odhalený podvod: hráč sa dozvie, čo sa stalo a prečo sa to nedalo skrývať navždy. */
    private static void tell(MinecraftServer server, CapitalState s) {
        if (s.found.isEmpty()) return;
        boolean changed = s.found.removeIf(f -> {
            ServerPlayer p = server.getPlayerList().getPlayer(UUID.fromString(f.player()));
            if (p == null) return false;
            String name = EconomyService.state(server).companies().company(f.company()).map(Company::name).orElse("?");
            p.sendSystemMessage(Component.translatable("realms_economy.capital.found", name, Component.translatable("realms_economy.capital.trace." + f.kind()), f.days(), CompanyService.money(f.fine())).withStyle(ChatFormatting.RED));
            p.sendSystemMessage(Component.translatable("realms_economy.capital.found.why").withStyle(ChatFormatting.GRAY));
            return true;
        });
        if (changed) CapitalSavedData.get(server).setDirty();
    }

    // ---------------------------------------------------------------- pečate na dverách

    /** Na dverách dlžníka visí pečať, kým sa zástava nepredá alebo dlh nezaplatí. Kľúč: úver banky, záporný = vec exekútora. */
    private static void seals(MinecraftServer server, CapitalState s) {
        CapitalRules r = CapitalConfig.rules();
        long day = EconomyService.day(server);
        Map<Long, String> now = new java.util.LinkedHashMap<>();
        for (Loan l : s.finance().credit.loans) if (BailiffBook.sealed(r, l, day)) now.put(l.id, l.owner);
        for (BailiffBook.Case x : s.bailiffs.cases) if (x.status == BailiffBook.SEALED && !x.who.player.isEmpty()) now.put(-x.id, x.who.player);
        boolean changed = s.bailiffs.doors.entrySet().removeIf(e -> {
            ServerLevel level = FinanceWorld.levelOf(server, e.getValue());
            BlockPos pos = FinanceWorld.unpack(e.getValue());
            if (level != null && !level.isLoaded(pos)) return false;
            boolean hangs = level != null && level.getBlockState(pos).is(CapitalContent.BAILIFF_SEAL.get());
            if (hangs && now.containsKey(e.getKey())) return false;
            if (hangs) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            return true;
        });
        for (Map.Entry<Long, String> e : now.entrySet()) {
            if (s.bailiffs.doors.containsKey(e.getKey())) continue;
            ServerPlayer p = server.getPlayerList().getPlayer(UUID.fromString(e.getValue()));
            String at = p == null ? null : hang(server, p);
            if (at == null) continue;
            s.bailiffs.doors.put(e.getKey(), at);
            changed = true;
        }
        if (changed) CapitalSavedData.get(server).setDirty();
    }

    private static @Nullable String hang(MinecraftServer server, ServerPlayer p) {
        ServerPlayer.RespawnConfig home = p.getRespawnConfig();
        if (home == null) return null;
        ServerLevel level = server.getLevel(home.respawnData().globalPos().dimension());
        BlockPos bed = home.respawnData().globalPos().pos();
        return level == null || !level.isLoaded(bed) ? null : hang(level, bed);
    }

    /** Dvere najbližšie k posteli; páska visí z vonkajšej strany, kde je krídlo dverí na hrane bloku. */
    public static @Nullable String hang(ServerLevel level, BlockPos bed) {
        for (BlockPos q : BlockPos.withinManhattan(bed, 12, 4, 12)) {
            if (!level.isLoaded(q) || !(level.getBlockState(q).getBlock() instanceof DoorBlock) || level.getBlockState(q.below()).getBlock() instanceof DoorBlock) continue;
            Direction facing = level.getBlockState(q).getValue(DoorBlock.FACING);
            for (Direction out : new Direction[]{facing.getOpposite(), facing}) {
                BlockPos spot = q.relative(out);
                if (!level.getBlockState(spot).canBeReplaced()) continue;
                level.setBlock(spot, CapitalContent.BAILIFF_SEAL.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, out), Block.UPDATE_ALL);
                return FinanceWorld.pack(level, spot);
            }
        }
        return null;
    }

    /** Čo je na pečati napísané. */
    public static Component readSeal(ServerPlayer p, Level level, BlockPos pos) {
        MinecraftServer server = p.level().getServer();
        CapitalState s = state(server);
        String at = FinanceWorld.pack(level, pos);
        long day = EconomyService.day(server);
        for (Map.Entry<Long, String> e : s.bailiffs.doors.entrySet()) {
            if (!e.getValue().equals(at)) continue;
            Loan l = e.getKey() > 0 ? s.finance().credit.loan(e.getKey()) : null;
            BailiffBook.Case x = e.getKey() < 0 ? s.bailiffs.get(-e.getKey()) : null;
            if (l != null) return Component.translatable("realms_economy.capital.seal", CompanyService.money(l.owed()), Math.max(0, sk.realms.economy.finance.CreditBook.SEIZE_DAYS - l.lateDays(day)));
            if (x != null) return Component.translatable("realms_economy.capital.seal", CompanyService.money(x.debt), Math.max(0, x.sale - day));
        }
        return Component.translatable("realms_economy.capital.seal.old");
    }

    // ---------------------------------------------------------------- bloky

    private static boolean office(CapitalBlockEntity be) { return be.getBlockState().getBlock() instanceof CapitalPanel.Desk; }

    private static List<Company> fitting(ServerPlayer p, CapitalBlockEntity be) {
        List<Company> out = new ArrayList<>();
        for (Company co : CompanyService.companiesOf(p)) {
            if (co.active() && (office(be) ? co.type() == CompanyType.MONEYLENDER || co.type() == CompanyType.BAILIFF || co.type() == CompanyType.AUDITOR : co.type() == CompanyType.INVESTMENT_COMPANY)) out.add(co);
        }
        return out;
    }

    public static void placed(ServerPlayer p, ServerLevel level, CapitalBlockEntity be) {
        List<Company> all = fitting(p, be);
        if (!all.isEmpty()) be.setCompany(all.getFirst().id());
        refresh(level, be);
    }

    /** V podrepe: ďalšia moja firma, ktorá k bloku patrí. */
    public static void switchCompany(ServerPlayer p, Level level, BlockPos origin) {
        if (!(level instanceof ServerLevel sl) || !(level.getBlockEntity(origin) instanceof CapitalBlockEntity be)) return;
        List<Company> all = fitting(p, be);
        Company now = company(sl.getServer(), be);
        if (now != null && all.stream().noneMatch(x -> x.id().equals(now.id()))) {
            p.sendSystemMessage(Component.translatable("realms_economy.capital.block.theirs", now.name()), true);
            return;
        }
        if (all.isEmpty()) {
            p.sendSystemMessage(Component.translatable("realms_economy.capital.block.none." + (office(be) ? "office" : "fund")), true);
            return;
        }
        int at = -1;
        for (int i = 0; i < all.size(); i++) if (all.get(i).id().equals(be.company())) at = i;
        Company next = all.get((at + 1) % all.size());
        be.setCompany(next.id());
        refresh(sl, be);
        p.sendSystemMessage(Component.translatable("realms_economy.capital.block.mine", next.name()), true);
    }

    private static @Nullable Company company(MinecraftServer server, CapitalBlockEntity be) {
        return be.company().isEmpty() ? null : EconomyService.state(server).companies().company(be.company()).filter(Company::active).orElse(null);
    }

    public static void open(ServerPlayer p, Level level, BlockPos origin) {
        if (!(level.getBlockEntity(origin) instanceof CapitalBlockEntity be)) return;
        Company co = company(p.level().getServer(), be);
        if (co == null && !office(be) && !fitting(p, be).isEmpty()) {
            // Fond bez firmy sa pri prvom otvorení priradí tomu, kto ju má; stôl bez firmy ostáva mestským úradom.
            switchCompany(p, level, origin);
            co = company(p.level().getServer(), be);
        }
        boolean mine = co != null && CompanyService.owned(p, co.id()).isPresent();
        CapitalMenu.Kind kind = switch (be.getBlockState().getBlock()) {
            case CapitalPanel.Hourglass x -> CapitalMenu.Kind.EQUITY;
            case CapitalPanel.Scales x -> CapitalMenu.Kind.HEDGE;
            case CapitalPanel.Toll x -> CapitalMenu.Kind.INFRA;
            default -> !mine ? CapitalMenu.Kind.SERVICE : co.type() == CompanyType.MONEYLENDER ? CapitalMenu.Kind.LENDER : co.type() == CompanyType.BAILIFF ? CapitalMenu.Kind.BAILIFF : CapitalMenu.Kind.AUDIT;
        };
        CapitalMenu.open(p, kind, level, origin, co == null ? "" : co.id());
    }

    /** Čo je na bloku vidno (JSON). */
    public static final class Sign {
        /** Meno firmy; {@code sub} = kľúč druhu služby. */
        public String name = "";
        public String sub = "";
        /** Hodiny: stupeň piesku 0–6. Váhy: náklon 0–3. */
        public int stage;
        public String good = "";
        public long buy;
        public long sell;
        public long toll;

        public static Sign parse(String json) {
            Sign s = json.isEmpty() ? null : GSON.fromJson(json, Sign.class);
            return s == null ? new Sign() : s;
        }
    }

    public static void refresh(ServerLevel level, CapitalBlockEntity be) {
        MinecraftServer server = level.getServer();
        CapitalState s = state(server);
        Company co = company(server, be);
        Sign sign = new Sign();
        sign.name = co == null ? "" : co.name();
        switch (be.getBlockState().getBlock()) {
            case CapitalPanel.Hourglass x -> {
                BigFund f = co == null ? null : s.funds.of(co.id(), FundBook.Kind.EQUITY);
                if (f != null) sign.stage = f.closed ? 6 : (int) Math.min(5, 1 + 5 * (EconomyService.day(server) - f.opened) / Math.max(1, f.ends - f.opened));
            }
            case CapitalPanel.Scales x -> {
                HedgeBook.Offer best = null;
                for (HedgeBook.Offer o : s.hedge.offers(FinanceService.ctx(server), FinanceService.state(server).trade)) if (best == null || o.sell() * best.buy() > best.sell() * o.buy()) best = o;
                if (best != null) {
                    sign.good = best.good();
                    sign.buy = best.buy();
                    sign.sell = best.sell();
                    sign.stage = best.sell() >= best.buy() * 2 ? 3 : best.sell() * 10 >= best.buy() * 15 ? 2 : 1;
                }
            }
            case CapitalPanel.Toll x -> {
                BigFund f = co == null ? null : s.funds.of(co.id(), FundBook.Kind.INFRA);
                for (InfraBook.Site i : s.infra.sites) if (i.open() && (f == null || i.fund.equals(f.id)) && sign.toll == 0) sign.toll = i.toll;
            }
            default -> sign.sub = co == null ? "city" : co.type() == CompanyType.MONEYLENDER ? "lender" : co.type() == CompanyType.BAILIFF ? "bailiff" : "audit";
        }
        be.setText(GSON.toJson(sign));
    }

    // ---------------------------------------------------------------- akcie

    private static EconomyService.Outcome done(Result r, String key) {
        return r.ok() ? new EconomyService.Outcome(true, "realms_economy.capital.msg." + key, r.amount(), 0) : new EconomyService.Outcome(false, r.refusal().translationKey(), 0, 0);
    }

    private static EconomyService.Outcome no(Refusal r) { return done(Result.no(r), ""); }

    private static FundBook.@Nullable Kind fundKind(CapitalMenu.Kind k) {
        return switch (k) { case EQUITY -> FundBook.Kind.EQUITY; case HEDGE -> FundBook.Kind.HEDGE; case INFRA -> FundBook.Kind.INFRA; default -> null; };
    }

    public static EconomyService.Outcome handle(ServerPlayer p, CapitalMenu menu, CapitalRequest r) {
        if (!r.valid()) return null;
        MinecraftServer server = p.level().getServer();
        PowerService.wire(server);
        CommerceService.wire(server);
        wire(server);
        CapitalState s = state(server);
        Ctx c = FinanceService.ctx(server);
        FundBook.Kind kind = fundKind(menu.kind());
        EconomyService.Outcome out = kind != null ? fund(p, menu, r, s, c, kind) : menu.kind() == CapitalMenu.Kind.SERVICE ? service(p, menu, r, s, c) : office(p, menu, r, s, c);
        dirty(server);
        return out;
    }

    private static EconomyService.Outcome fund(ServerPlayer p, CapitalMenu menu, CapitalRequest r, CapitalState s, Ctx c, FundBook.Kind kind) {
        CapitalRules rules = CapitalConfig.rules();
        String account = EconomyService.account(p).id(), me = p.getUUID().toString(), company = menu.company();
        BigFund f = s.funds.of(company, kind);
        if (r.action() == CapitalRequest.OPEN) return done(s.funds.open(c, rules, me, company, kind, r.a(), r.b()), "opened");
        if (f == null) return no(Refusal.NOT_FOUND);
        if (r.action() == CapitalRequest.INVEST) return done(s.funds.invest(c, rules, s, account, f.id, r.amount()), "invested");
        if (r.action() == CapitalRequest.REDEEM) return done(s.funds.redeem(c, rules, s, account, f.id), "redeemed");
        if (CompanyService.owned(p, company).isEmpty()) return no(Refusal.NOT_OWNER);
        TradeBook trade = FinanceService.state(p.level().getServer()).trade;
        return switch (r.action()) {
            case CapitalRequest.CREDIT -> {
                if (kind != FundBook.Kind.EQUITY || r.a() > 50 || r.a() % 25 != 0) yield no(Refusal.AMOUNT);
                f.creditPct = r.a();
                yield done(Result.ok(r.a()), "credit");
            }
            case CapitalRequest.PROBE -> kind == FundBook.Kind.EQUITY ? done(s.equity.probe(c, f, r.amount(), r.a()), "probed") : null;
            case CapitalRequest.BUY -> kind == FundBook.Kind.EQUITY ? done(s.equity.buy(c, rules, f, r.amount()), "bought") : null;
            case CapitalRequest.DECIDE -> kind == FundBook.Kind.EQUITY && r.a() < EquityBook.Step.values().length ? done(s.equity.decide(c, f, r.amount(), r.a()), "decided") : null;
            case CapitalRequest.TRADE -> kind == FundBook.Kind.HEDGE ? done(s.hedge.send(c, s, trade, f, r.id(), r.a()), "sent") : null;
            case CapitalRequest.START -> kind == FundBook.Kind.INFRA ? done(s.infra.start(c, f, r.a()), "started") : null;
            case CapitalRequest.TOLL -> kind == FundBook.Kind.INFRA ? done(s.infra.toll(f, r.a(), r.b()), "toll") : null;
            default -> null;
        };
    }

    private static EconomyService.Outcome office(ServerPlayer p, CapitalMenu menu, CapitalRequest r, CapitalState s, Ctx c) {
        CapitalRules rules = CapitalConfig.rules();
        String me = p.getUUID().toString(), company = menu.company();
        if (CompanyService.owned(p, company).isEmpty()) return no(Refusal.NOT_OWNER);
        return switch (r.action()) {
            case CapitalRequest.LEND -> done(s.lender.lend(c, s, me, company, r.amount()), "lent");
            case CapitalRequest.RATE -> done(s.lender.setRate(c, me, company, r.a()), "rate");
            case CapitalRequest.WAIT -> done(s.lender.handle(c, rules, s, me, r.amount(), false), "wait");
            case CapitalRequest.TO_BAILIFF -> done(s.lender.handle(c, rules, s, me, r.amount(), true), "to_bailiff");
            case CapitalRequest.ACCEPT -> done(s.bailiffs.accept(c, rules, me, r.amount()), "sealed");
            case CapitalRequest.SELL -> done(s.bailiffs.sell(c, rules, s, me, r.amount(), false), "pledge_sold");
            case CapitalRequest.AUCTION -> done(s.bailiffs.sell(c, rules, s, me, r.amount(), true), "auction");
            case CapitalRequest.GRADE -> done(s.audits.give(c, s, me, r.amount(), r.a(), r.b() == 1), "graded");
            // Stopy vlastnej firmy má audítor priamo pri svojom stole.
            case CapitalRequest.CONFESS, CapitalRequest.HIDE -> service(p, menu, r, s, c);
            default -> null;
        };
    }

    private static EconomyService.Outcome service(ServerPlayer p, CapitalMenu menu, CapitalRequest r, CapitalState s, Ctx c) {
        CapitalRules rules = CapitalConfig.rules();
        String me = p.getUUID().toString();
        return switch (r.action()) {
            case CapitalRequest.AUDIT -> done(s.audits.order(c, rules, s, me, r.id(), false), "audited");
            case CapitalRequest.COOK -> done(s.audits.order(c, rules, s, me, r.id(), true), "cooked");
            case CapitalRequest.CONFESS -> done(s.traces.confess(c, s, me, r.id()), "confessed");
            case CapitalRequest.HIDE -> done(s.traces.hide(c, me, r.id()), "hidden");
            case CapitalRequest.APPLY -> done(s.lender.apply(c, me, p.getGameProfile().name(), menu.company(), r.amount(), r.id(), r.id().isEmpty() ? 0 : r.a()), "applied");
            case CapitalRequest.PAY -> done(s.lender.pay(c, me, r.amount()), "paid");
            default -> null;
        };
    }

    // ---------------------------------------------------------------- dlhopisy na burze

    /** Akú časť emisií (v %) spoločnosť v priemere získa; {@code bps} = iná provízia než dnešná. */
    static int emissionShare(ServerPlayer p, String company, Integer bps) {
        MinecraftServer server = p.level().getServer();
        EmissionDesk desk = state(server).desk;
        return desk.share(FinanceService.ctx(server), company, bps == null ? desk.feeBps(company) : bps);
    }

    static EconomyService.Outcome bonds(ServerPlayer p, ExchangeRequest r) {
        MinecraftServer server = p.level().getServer();
        CapitalState s = state(server);
        if (r.action() == ExchangeRequest.BOND_ASK) {
            ASKED.put(p.getUUID(), r);
            return null;
        }
        wire(server);
        Ctx c = FinanceService.ctx(server);
        String account = EconomyService.account(p).id(), me = p.getUUID().toString();
        EconomyService.Outcome out = switch (r.action()) {
            case ExchangeRequest.BOND_ISSUE -> done(s.bonds.issue(c, CapitalConfig.rules(), s, me, r.id(), r.amount(), r.a() / 1_000, r.a() % 1_000), "bond_issued");
            case ExchangeRequest.BOND_BUY -> {
                long id = number(r.target());
                Result res = s.bonds.buy(c, s, account, id, r.amount());
                if (res.ok()) give(p, bond(s.bonds.get(id), r.amount()));
                yield done(res, "bond_bought");
            }
            case ExchangeRequest.DESK_FEE, ExchangeRequest.DESK_WORST -> done(s.desk.set(c, me, r.id(), r.action() == ExchangeRequest.DESK_WORST, r.amount()), "desk_set");
            case ExchangeRequest.AUDIT -> done(s.audits.order(c, CapitalConfig.rules(), s, me, r.id(), false), "audited");
            default -> null;
        };
        dirty(server);
        return out;
    }

    private static long number(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Listina k dlhopisu; peniaze chodia podľa záznamu na burze, nie podľa papiera. */
    public static ItemStack bond(BondBook.Bond b, long amount) {
        ItemStack s = new ItemStack(CapitalContent.BOND.get());
        s.set(DataComponents.ITEM_NAME, Component.translatable("item.realms_economy.bond.of", PowerText.word(b.word)));
        s.set(DataComponents.LORE, new ItemLore(List.of(line("item.realms_economy.bond.sum", CompanyService.money(amount), CompanyService.money(amount * b.rateBps / 10_000)),
                line("item.realms_economy.bond.due", b.due), line("item.realms_economy.bond.copy"))));
        return s;
    }

    private static Component line(String key, Object... args) { return Component.translatable(key, args).withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GRAY)); }

    private static void give(ServerPlayer p, ItemStack stack) { if (!p.getInventory().add(stack)) p.drop(stack, false); }

    static void bonds(ServerPlayer p, ExchangeSnapshot.View v) {
        MinecraftServer server = p.level().getServer();
        wire(server);
        CapitalState s = state(server);
        Ctx c = FinanceService.ctx(server);
        String account = EconomyService.account(p).id();
        v.auditFee = CapitalConfig.rules().auditFee();
        Set<String> mine = new HashSet<>();
        NpcBank bank = c.npc().banks().stream().filter(b -> b.active() && !b.isPlayer()).findFirst().orElse(null);
        for (Company co : CompanyService.companiesOf(p)) {
            if (!co.active()) continue;
            mine.add(co.accountId());
            v.issuers.add(new ExchangeSnapshot.Issuer(co.id(), s.audits.grade(co.accountId(), c.day()), s.bonds.debt(co.accountId()), BondBook.may(co), bank == null ? 0 : s.finance().credit.rate(bank, co.accountId()) * 4));
        }
        v.cityDeskBps = EmissionDesk.FEE_CITY;
        v.cityDeskName = EmissionDesk.NAME_CITY;
        for (Company co : CompanyService.companiesOf(p)) {
            if (!sk.realms.economy.invest.InvestMarket.canBroker(co)) continue;
            EmissionDesk.Service x = s.desk.service(co.id());
            List<ExchangeSnapshot.Deal> deals = new ArrayList<>();
            for (BondBook.Bond b : s.bonds.bonds.reversed()) {
                if (b.arranger.equals(co.id()) && deals.size() < 8) deals.add(new ExchangeSnapshot.Deal(b.word, b.grade, b.raised, b.due, b.status, b.lateSince >= 0));
            }
            v.desks.add(new ExchangeSnapshot.Desk(co.id(), x.feeBps, x.name, x.worst, x.count, x.volume, x.earned, x.defaults, deals));
        }
        for (BondBook.Bond b : s.bonds.bonds) {
            long held = b.holders.getOrDefault(account, 0L), free = b.free(c.day());
            boolean own = mine.contains(b.issuer);
            if (held == 0 && free < BondBook.STEP && !own) continue;
            v.bonds.add(new ExchangeSnapshot.Bond(b.id, b.word, own ? b.issuer.substring(Company.ACCOUNT_PREFIX.length()) : "", b.grade, b.asked, b.raised, b.rateBps, b.days, b.due, b.nextInterest, free,
                    b.issued + BondBook.OFFER_DAYS, held, b.status, b.lateSince >= 0));
        }
        ExchangeRequest r = ASKED.get(p.getUUID());
        Company co = r == null ? null : CompanyService.owned(p, r.id()).orElse(null);
        if (co == null || r.amount() < BondBook.MIN) return;
        BondBook.Survey x = s.bonds.survey(c, CapitalConfig.rules(), s, co.accountId(), s.audits.grade(co.accountId(), c.day()), r.amount(), r.a() / 1_000, r.a() % 1_000);
        v.survey = new ExchangeSnapshot.Survey(co.id(), r.amount(), r.a() / 1_000, r.a() % 1_000, x.households(), x.funds(), x.magnate(), x.magnateMoney());
    }

    // ---------------------------------------------------------------- prehľady

    public static CapitalSnapshot.View view(ServerPlayer p, CapitalMenu menu, EconomyService.@Nullable Outcome outcome) {
        MinecraftServer server = p.level().getServer();
        wire(server);
        CapitalState s = state(server);
        Ctx c = FinanceService.ctx(server);
        CapitalSnapshot.View v = new CapitalSnapshot.View();
        v.day = c.day();
        String account = EconomyService.account(p).id();
        v.balance = c.ledger().balance(account);
        Company co = menu.company().isEmpty() ? null : c.companies().company(menu.company()).orElse(null);
        if (co != null) {
            v.company = co.id();
            v.name = co.name();
            v.mine = CompanyService.owned(p, co.id()).isPresent();
            if (v.mine) v.companyBalance = c.ledger().balance(co.accountId());
            v.license = c.companies().hasLicense(co.id(), co.type().requiredLicense());
        }
        CapitalRules r = CapitalConfig.rules();
        v.auditFee = r.auditFee();
        v.auditDays = r.auditDays();
        v.sealDays = r.sealDays();
        v.bailiffBps = r.bailiffBps();
        v.equityDays = r.equityDays();
        v.raiseDays = r.raiseDays();
        FundBook.Kind kind = fundKind(menu.kind());
        if (kind != null) {
            if (co != null) fund(v, c, r, s, p, s.funds.of(co.id(), kind), kind);
        } else if (menu.kind() == CapitalMenu.Kind.SERVICE) service(v, c, s, p, co);
        else if (v.mine) office(v, c, s, co, menu.kind());
        if (outcome != null) {
            v.message = outcome.messageKey();
            v.messageAmount = outcome.amount();
            v.messageOk = outcome.ok();
        }
        return v;
    }

    private static void fund(CapitalSnapshot.View v, Ctx c, CapitalRules r, CapitalState s, ServerPlayer p, @Nullable BigFund f, FundBook.Kind kind) {
        String account = EconomyService.account(p).id();
        if (f != null) {
            FundBook.Holder h = f.holders.get(account);
            List<CapitalSnapshot.Holder> holders = new ArrayList<>();
            long poor = 0, value = 0;
            for (Map.Entry<String, FundBook.Holder> e : f.holders.entrySet()) {
                long worth = s.funds.value(c, s, f, e.getValue());
                if (e.getKey().startsWith("household:")) {
                    poor += e.getValue().paid;
                    value += worth;
                } else holders.add(new CapitalSnapshot.Holder(e.getKey().equals(account) ? Words.key("capital.you") : Words.account(c, PowerService.state(p.level().getServer()).magnates, e.getKey()), e.getValue().paid, worth));
            }
            holders.sort(java.util.Comparator.comparingLong((CapitalSnapshot.Holder x) -> -x.paid()));
            if (poor > 0) holders.addFirst(new CapitalSnapshot.Holder(Words.key("capital.households"), poor, value));
            v.fund = new CapitalSnapshot.Fund(f.id, f.no, f.opened, f.ends, f.closed, f.manageBps, f.perfBps, FundBook.cash(c, f), s.funds.book(c, s, f), f.paid(), FundBook.minimum(r, kind),
                    FundBook.accepts(r, s, f, c.day()), f.opened + r.raiseDays(), FundBook.exitFee(r, f, c.day()), s.funds.value(c, s, f, h), h == null ? 0 : h.paid, h == null ? 0 : h.back,
                    holders.size() > 7 ? holders.subList(0, 7) : holders, f.log.size() > 10 ? f.log.subList(0, 10) : f.log, f.creditPct, s.lender.lent(f.account()), s.funds.trust(f.company), f.pending);
        }
        if (kind == FundBook.Kind.INFRA) {
            TradeBook trade = s.finance().trade;
            for (InfraBook.Site x : s.infra.sites) {
                boolean mine = f != null && x.fund.equals(f.id);
                int now = x.project.city == null ? 0 : trade.days(x.project.city);
                v.sites.add(new CapitalSnapshot.Site(x.project.ordinal(), x.state, mine, x.project.cost, mine && x.state == InfraBook.RAISING ? FundBook.cash(c, f) : x.state >= InfraBook.BUILDING ? x.project.cost : 0, x.toll,
                        (int) Math.round(x.traffic), x.used, x.around, x.income, x.started, x.opens, x.returned, InfraBook.goal(r, x), x.project.upkeep, x.open() ? now + 1 : now, x.open() ? now : now - 1, x.weeks));
            }
        }
        if (!v.mine) return;
        if (kind == FundBook.Kind.EQUITY) {
            for (EquityBook.Firm x : s.equity.offers()) v.offers.add(firm(x));
            if (f != null) for (EquityBook.Firm x : s.equity.of(f.id)) v.firms.add(firm(x));
        } else if (kind == FundBook.Kind.HEDGE && f != null) {
            v.tradePct = f.tradePct;
            v.tradeFeeBps = r.tradeFeeBps();
            TradeBook trade = s.finance().trade;
            for (HedgeBook.Offer o : s.hedge.offers(c, trade)) {
                List<Long> units = new ArrayList<>(), cost = new ArrayList<>();
                for (int pct : HedgeBook.SHARES) {
                    long n = s.hedge.units(c, s, trade, f, o, pct);
                    units.add(n);
                    cost.add(n <= 0 ? 0 : trade.quote(c, TradeBook.City.values()[o.from()], o.good(), n, false, false).goods());
                }
                v.trades.add(new CapitalSnapshot.Offer(o.good(), o.from(), o.to(), o.buy(), o.sell(), o.age(), o.depth(), units, cost));
            }
            for (HedgeBook.Trip t : s.hedge.of(f.id).reversed()) v.trips.add(new CapitalSnapshot.Trip(t.good, t.units, t.from, t.to, t.paid, t.departed, t.arrives, t.got, t.hoped, t.price));
        }
    }

    /** Firma na predaj ukáže len to, čo fond preveril; kúpená má účty otvorené, ale problém sa prezradí až po predaji. */
    private static CapitalSnapshot.Firm firm(EquityBook.Firm f) {
        boolean owned = f.bought >= 0, sold = f.soldDay >= 0;
        List<Integer> clues = new ArrayList<>();
        for (int i = 0; i < EquityBook.PROBES; i++) if ((f.probes >> i & 1) == 1) clues.add(f.problem.ordinal() * EquityBook.PROBES + i);
        List<Long> probe = new ArrayList<>(), steps = new ArrayList<>();
        for (int i = 0; i < EquityBook.PROBES; i++) probe.add(f.probeCost(i));
        for (int i = 0; i < EquityBook.Step.values().length; i++) steps.add(f.stepCost(i));
        return new CapitalSnapshot.Firm(f.id, f.word(), f.trade.ordinal(), f.price, f.paid, f.revenue, f.trend(), owned || (f.probes & 2) != 0 ? f.stockDays : -1, owned || (f.probes & 1) != 0 ? f.left : -1, f.probes,
                probe, f.options, steps, f.reports, f.done, f.waiting, f.nextReport, f.until, f.owned(), f.spent, f.earned, f.soldDay, f.soldFor, sold ? f.problem.ordinal() : -1, sold ? EquityBook.verdict(f) : -1, clues);
    }

    private static CapitalSnapshot.Person person(LenderBook.Applicant a) {
        return new CapitalSnapshot.Person(a.id, a.player.isEmpty() ? Words.key("capital.person." + a.person) : Words.text(a.name), a.amount, a.grade, a.earns, a.owes, a.pledge == 0 ? "" : "capital.pledge." + a.pledge,
                a.good, a.units, a.pledgeValue, a.until);
    }

    private static CapitalSnapshot.Quick quick(LenderBook.Quick l) { return new CapitalSnapshot.Quick(l.id, person(l.who), l.amount, l.rateBps, l.due, l.left, l.got, l.status, l.until); }

    private static CapitalSnapshot.Case bailiff(BailiffBook.Case x) { return new CapitalSnapshot.Case(x.id, person(x.who), x.creditorWord, x.debt, x.status, x.day, x.sale, x.got, x.fee); }

    private static void office(CapitalSnapshot.View v, Ctx c, CapitalState s, Company co, CapitalMenu.Kind kind) {
        switch (kind) {
            case LENDER -> {
                for (LenderBook.Applicant a : s.lender.offers(co.id())) v.people.add(person(a));
                for (LenderBook.Quick l : s.lender.of(co.accountId()).reversed()) v.loans.add(quick(l));
                for (BailiffBook.Case x : s.bailiffs.cases.reversed()) if (x.creditor.equals(co.accountId())) v.cases.add(bailiff(x));
                v.rateBps = s.lender.rate(co.id());
            }
            case BAILIFF -> { for (BailiffBook.Case x : s.bailiffs.of(co.id()).reversed()) v.cases.add(bailiff(x)); }
            default -> {
                for (AuditBook.Order o : s.audits.of(co.id()).reversed()) {
                    v.orders.add(new CapitalSnapshot.Order(o.id, o.word, o.fee, o.until, o.profits, o.debt, o.cash, o.bookStock, o.realStock, o.bribe, o.given, o.took, o.outcome, o.checkDay));
                }
                v.nameBps = s.audits.name(co.id());
                v.companies.add(mine(c, s, co));
            }
        }
    }

    private static CapitalSnapshot.Mine mine(Ctx c, CapitalState s, Company co) {
        AuditBook.Opinion o = s.audits.opinion(co.accountId(), c.day());
        List<TraceBook.Trace> t = s.traces.of(co.id());
        return new CapitalSnapshot.Mine(co.id(), co.name(), c.ledger().balance(co.accountId()), o == null ? -1 : o.grade, o == null ? -1 : o.until, o == null ? "" : o.by, s.traces.gain(co.id()), s.traces.warned.contains(co.id()),
                !t.isEmpty() && t.stream().allMatch(x -> x.hidden >= c.day()), t.isEmpty() ? 0 : s.traces.hideCost(co.id()), t.isEmpty() ? 0 : s.traces.confessCost(co.id()));
    }

    private static void service(CapitalSnapshot.View v, Ctx c, CapitalState s, ServerPlayer p, @Nullable Company desk) {
        String me = p.getUUID().toString();
        for (Company co : CompanyService.companiesOf(p)) if (co.active()) v.companies.add(mine(c, s, co));
        v.lender = desk != null && desk.type() == CompanyType.MONEYLENDER;
        if (!v.lender) return;
        v.rateBps = s.lender.rate(desk.id());
        for (MarketGood g : c.marketRules().goods()) {
            long n = c.economy().market().warehouseOf(me, g.id());
            if (n > 0) v.goods.add(new CapitalSnapshot.Good(g.id(), n, c.economy().market().bid(g.id(), c.marketRules())));
        }
        for (LenderBook.Applicant a : s.lender.applicants) if (a.player.equals(me)) v.applied = person(a);
        for (LenderBook.Quick l : s.lender.loans) if (l.who.player.equals(me) && l.status < LenderBook.PAID) v.owed = quick(l);
    }
}
