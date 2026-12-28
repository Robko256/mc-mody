package sk.realms.economy.world;

import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.content.TerminalData;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.CommercialBank;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyRefusal;
import sk.realms.economy.core.company.CompanyReport;
import sk.realms.economy.core.company.CompanyRegistry;
import sk.realms.economy.core.company.CompanyResult;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.Employment;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Loan;

/**
 * Herné operácie registra firiem s hráčom (overenie vlastníka, účet hráča, predmety). Pravidlá a peniaze rieši
 * {@link CompanyRegistry} a kniha; tu sa len prekladá hráč na účty.
 */
public final class CompanyService {
    /** ID záznamu NPC pracovníkov firmy (jeden záznam s počtom ľudí). */
    public static final String NPC_WORKERS = "npc:workers";
    /**
     * Kam idú mzdy NPC pracovníkov: účet skupiny domácností z NPC ekonomiky (schéma {@code household:city:<trieda>_<povaha>}).
     * Kým NPC ekonomika nebeží, účet sa otvorí tu s rovnakým ID, takže sa nič neprerába.
     */
    public static final String NPC_WORKERS_ACCOUNT = "household:city:none_cautious";

    /** Účet domácností, ktorým ide mzda ľudí daného stupňa. */
    public static String workersAccount(int level) {
        var e = sk.realms.economy.npc.Education.values();
        return "household:city:" + e[Math.max(0, Math.min(e.length - 1, level))].key() + "_cautious";
    }
    public static final String ACCOUNTANT_ACCOUNT = "household:city:trained_cautious";
    public static final int MAX_NPC_WORKERS = 50;

    private CompanyService() {
    }

    private static MinecraftServer server(ServerPlayer p) { return p.level().getServer(); }
    private static EconomyState state(ServerPlayer p) { return EconomyService.state(server(p)); }
    private static long day(ServerPlayer p) { return EconomyService.day(server(p)); }
    private static long time(ServerPlayer p) { return EconomyService.time(server(p)); }

    private static CompanyRegistry registry(ServerPlayer p) {
        CompanyRegistry r = state(p).companies();
        r.setRules(EconomyConfig.companyRules(NpcService.cityMoney(server(p))));
        return r;
    }

    static EconomyService.Outcome refused(CompanyRefusal refusal) {
        return new EconomyService.Outcome(false, refusal.translationKey(), 0, 0);
    }

    static EconomyService.Outcome ok(String key, long amount) {
        return new EconomyService.Outcome(true, key, amount, 0);
    }

    /** Suma ako text pre správy zo servera (jednotka meny z jedného kľúča {@code realms_economy.currency}). */
    public static Component money(long amount) {
        String digits = Long.toString(Math.abs(amount));
        StringBuilder sb = new StringBuilder(amount < 0 ? "-" : "");
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) sb.append(' ');
            sb.append(digits.charAt(i));
        }
        return Component.translatable("realms_economy.currency", sb.toString());
    }

    public static List<Company> companiesOf(ServerPlayer p) {
        return state(p).companies().ownedBy(OwnerKind.PLAYER, p.getUUID().toString());
    }

    /** Firma, ktorú hráč vlastní a je aktívna; inak prázdne. */
    public static Optional<Company> owned(ServerPlayer p, String companyId) {
        return state(p).companies().company(companyId)
                .filter(c -> c.ownedBy(OwnerKind.PLAYER, p.getUUID().toString()));
    }

    public static EconomyService.Outcome found(ServerPlayer p, String name, CompanyType type, LegalForm form, long capital, String requestId) {
        if (sk.realms.economy.api.BusinessBan.banned(server(p), p.getUUID())) return new EconomyService.Outcome(false, "realms_economy.company.refusal.banned", 0, 0);
        String account = EconomyService.account(p).id();
        CompanyResult r = registry(p).found(new FoundingRequest(name, type, form, OwnerKind.PLAYER, p.getUUID().toString(),
                account, capital, "city", CommercialBank.CITY_BANK, requestId), day(p), time(p));
        if (!r.ok()) return refused(r.refusal());
        starterKit(p, type);
        return ok("realms_economy.company.msg.founded", capital);
    }

    /** Otvorí podnik na jeden klik: jedna cena, žiadna forma ani licencia (docs/economy/60). {@code counter} = pult už stojí, netreba ho dávať. */
    public static CompanyResult open(ServerPlayer p, String name, CompanyType type, boolean counter, String requestId) {
        if (sk.realms.economy.api.BusinessBan.banned(server(p), p.getUUID())) return null;
        CompanyResult r = registry(p).open(name, type, p.getUUID().toString(), EconomyService.account(p).id(), "city", requestId, day(p), time(p));
        if (r.ok() && !(counter && kit(type).equals(List.of("shop_counter")))) starterKit(p, type);
        return r;
    }

    /** Koľko ľudí za akú mzdu má podnik; stupeň sa odvodí zo mzdy, hráč zadáva len dve čísla. */
    public static EconomyService.Outcome staff(ServerPlayer p, String companyId, int headcount, long wage) {
        CompanyRegistry r = registry(p);
        int level = wage >= r.marketWage(3) ? 3 : wage >= r.marketWage(2) ? 2 : wage >= r.marketWage(1) ? 1 : 0;
        return setNpcWorkers(p, companyId, headcount, level, wage);
    }

    /** Čím firma pracuje: bloky, bez ktorých nová firma nič nerobí. Hráč ich dostane pri založení a hra mu povie, čo s nimi. */
    static List<String> kit(CompanyType type) {
        if (!sk.realms.economy.commerce.ShopBook.sectors(type).isEmpty()) return type == CompanyType.TRANSPORT ? List.of("shop_counter", "trade_board") : List.of("shop_counter");
        return switch (type) {
            case PUBLISHER -> List.of("printing_press", "news_stand");
            case BANK -> List.of("player_bank_branch", "player_bank_atm");
            case INVESTMENT_COMPANY -> List.of("exchange");
            case HOLDING -> List.of("holding_tree");
            case CREDIT_REGISTRY -> List.of("credit_register");
            case MARKETPLACE -> List.of("market_gate");
            default -> List.of();
        };
    }

    private static void starterKit(ServerPlayer p, CompanyType type) {
        List<String> kit = kit(type);
        if (kit.isEmpty()) return;
        net.minecraft.network.chat.MutableComponent names = net.minecraft.network.chat.Component.empty();
        for (String id : kit) {
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(sk.realms.economy.RealmsEconomy.MODID, id));
            net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(item);
            if (stack.isEmpty()) continue;
            if (!names.getSiblings().isEmpty()) names.append(", ");
            names.append(stack.getHoverName());
            p.getInventory().placeItemBackInInventory(stack);
        }
        p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("realms_economy.company.msg.kit", names)
                .append(" ").append(net.minecraft.network.chat.Component.translatable("realms_economy.company.msg.kit." + kit.getFirst())));
    }

    public static EconomyService.Outcome deposit(ServerPlayer p, String companyId, long amount) {
        if (owned(p, companyId).isEmpty()) return refused(CompanyRefusal.NOT_OWNER);
        CompanyResult r = registry(p).deposit(companyId, EconomyService.account(p).id(), amount, null, day(p), time(p));
        return r.ok() ? ok("realms_economy.company.msg.deposited", amount) : refused(r.refusal());
    }

    public static EconomyService.Outcome withdraw(ServerPlayer p, String companyId, long amount) {
        if (owned(p, companyId).isEmpty()) return refused(CompanyRefusal.NOT_OWNER);
        CompanyResult r = registry(p).withdraw(companyId, EconomyService.account(p).id(), amount, null, day(p), time(p));
        return r.ok() ? ok("realms_economy.company.msg.withdrawn", amount) : refused(r.refusal());
    }

    /** Nastaví počet NPC pracovníkov a ich dennú mzdu (0 ľudí = prepustiť všetkých). */
    public static EconomyService.Outcome setNpcWorkers(ServerPlayer p, String companyId, int headcount, int level, long wage) {
        level = Math.max(0, Math.min(3, level));
        if (owned(p, companyId).isEmpty()) return refused(CompanyRefusal.NOT_OWNER);
        if (headcount > MAX_NPC_WORKERS) return refused(CompanyRefusal.TOO_MANY_WORKERS);
        if (headcount < 0 || wage < 0) return refused(CompanyRefusal.AMOUNT_INVALID);
        CompanyRegistry r = registry(p);
        if (headcount == 0) {
            CompanyResult res = r.dismiss(companyId, NPC_WORKERS, day(p));
            return res.ok() ? ok("realms_economy.company.msg.workers_dismissed", 0) : refused(res.refusal());
        }
        if (wage == 0) return refused(CompanyRefusal.AMOUNT_INVALID);
        // Ľudia sa berú z trhu práce mesta: keď nie sú voľní, prídu len za mzdu zreteľne nad bežnou.
        int have = 0;
        for (Employment e : r.employees(companyId)) if (NPC_WORKERS.equals(e.employeeId()) && r.levelOf(e) == level) have = e.headcount();
        if (headcount - have > r.freeWorkers(level) && wage * 100 < r.marketWage(level) * CompanyRegistry.POACH_PCT) return refused(CompanyRefusal.NO_WORKERS);
        String account = workersAccount(level);
        state(p).ledger().openAccount(account, AccountKind.HOUSEHOLD, "", "npc.group." + account.substring(account.lastIndexOf(':') + 1), day(p));
        CompanyResult res = r.employ(companyId, new Employment(NPC_WORKERS, account, true, headcount, wage, day(p), level), day(p));
        return res.ok() ? new EconomyService.Outcome(true, "realms_economy.company.msg.workers_set", wage, headcount) : refused(res.refusal());
    }

    /** Zamestná hráča, ktorý je práve na serveri (podľa mena). Mzdu dostáva na svoj účet každý herný deň. */
    public static EconomyService.Outcome hirePlayer(ServerPlayer p, String companyId, String playerName, long wage) {
        if (owned(p, companyId).isEmpty()) return refused(CompanyRefusal.NOT_OWNER);
        if (wage <= 0) return refused(CompanyRefusal.AMOUNT_INVALID);
        ServerPlayer worker = server(p).getPlayerList().getPlayerByName(playerName == null ? "" : playerName.trim());
        if (worker == null) return new EconomyService.Outcome(false, "realms_economy.company.msg.player_offline", 0, 0);
        if (worker.getUUID().equals(p.getUUID())) return refused(CompanyRefusal.EMPLOYEE_CONFLICT);
        String account = EconomyService.account(worker).id();
        CompanyResult res = registry(p).employ(companyId, new Employment(worker.getUUID().toString(), account, false, 1, wage, day(p)), day(p));
        if (!res.ok()) return refused(res.refusal());
        worker.sendSystemMessage(Component.translatable("realms_economy.company.msg.you_were_hired", res.company().name(),
                money(wage)));
        return ok("realms_economy.company.msg.player_hired", wage);
    }

    /** Najme účtovníka, alebo ho prepustí, ak už vo firme je. */
    public static EconomyService.Outcome toggleAccountant(ServerPlayer p, String companyId) {
        if (owned(p, companyId).isEmpty()) return refused(CompanyRefusal.NOT_OWNER);
        CompanyRegistry r = registry(p);
        if (r.employees(companyId).stream().anyMatch(Employment::accountant)) return dismiss(p, companyId, Employment.ACCOUNTANT);
        long wage = accountantWage(r, companyId);
        state(p).ledger().openAccount(ACCOUNTANT_ACCOUNT, AccountKind.HOUSEHOLD, "", "household.city.trained_cautious", day(p));
        CompanyResult res = r.employ(companyId, new Employment(Employment.ACCOUNTANT, ACCOUNTANT_ACCOUNT, true, 1, wage, day(p), 1), day(p));
        return res.ok() ? ok("realms_economy.company.msg.accountant_hired", wage) : refused(res.refusal());
    }

    /** Účtovník malého podniku robí len na pár hodín: plnú mzdu berie až pri piatich ľuďoch. */
    static long accountantWage(CompanyRegistry r, String companyId) {
        long people = 0;
        for (Employment e : r.employees(companyId)) if (!e.accountant()) people += e.headcount();
        return Math.max(1, sk.realms.economy.core.PriceLevel.of(EconomyConfig.CO_ACCOUNTANT.get()) * Math.min(6, people + 1) / 6);
    }

    /** Raz za herný deň: účtovníci napíšu majiteľom, ktorí sú v hre, čo ich firmu ohrozuje. Keď je všetko v poriadku, mlčia. */
    static void accountants(MinecraftServer server, long day) {
        EconomyState state = EconomyService.state(server);
        for (Company c : state.companies().all()) {
            if (!c.active()) continue;
            Employment now = state.companies().employees(c.id()).stream().filter(Employment::accountant).findFirst().orElse(null);
            long wage = accountantWage(state.companies(), c.id());
            if (now != null && now.dailyWage() != wage) state.companies().employ(c.id(), new Employment(now.employeeId(), now.payeeAccountId(), true, 1, wage, now.hiredDay(), now.level()), day);
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            for (Company c : companiesOf(p)) {
                if (!c.active() || state.companies().employees(c.id()).stream().noneMatch(Employment::accountant)) continue;
                CompanyReport now = state.companies().currentPeriod(c.id(), day);
                long balance = state.ledger().balance(c.accountId());
                losers(p, server, c);
                if (now.wages() > balance) warn(p, c, "wages", balance, now.wages());
                else if (now.profit() < 0 && day - now.fromDay() == 3) warn(p, c, "loss", -now.profit(), 0);
                long owed = 0;
                for (Loan l : FinanceService.state(server).credit.loans) if (l.open() && l.borrower.equals(c.accountId())) owed += l.owed();
                if (owed > 0) warn(p, c, "debt", owed, 0);
            }
        }
    }

    /** Na čom podnik prerába: veci, ktoré predáva lacnejšie, než ho stoja. */
    private static void losers(ServerPlayer p, MinecraftServer server, Company c) {
        sk.realms.economy.commerce.ShopBook.Shop s = CommerceService.state(server).shops.shops.get(c.id());
        if (s == null) return;
        for (sk.realms.economy.commerce.ShopBook.Line l : s.lines) {
            long cost = sk.realms.economy.commerce.ShopBook.unitCost(sk.realms.economy.config.CommerceConfig.rules(), s, l);
            if (l.price < cost) p.sendSystemMessage(Component.translatable("realms_economy.company.accountant.line", c.name(), MarketService.name(l.item), money(l.price), money(cost))
                    .withStyle(net.minecraft.ChatFormatting.GOLD));
        }
    }

    private static void warn(ServerPlayer p, Company c, String what, long a, long b) {
        p.sendSystemMessage(Component.translatable("realms_economy.company.accountant." + what, c.name(), money(a), money(b))
                .withStyle(net.minecraft.ChatFormatting.GOLD));
    }

    public static EconomyService.Outcome dismiss(ServerPlayer p, String companyId, String employeeId) {
        if (owned(p, companyId).isEmpty()) return refused(CompanyRefusal.NOT_OWNER);
        CompanyResult res = registry(p).dismiss(companyId, employeeId, day(p));
        return res.ok() ? ok("realms_economy.company.msg.dismissed", 0) : refused(res.refusal());
    }

    /**
     * Zatvorí podnik naraz: úvery sa doplatia z jeho peňazí, ľudia odídu, vlastný tovar sa vráti do batohu, pult ostane voľný
     * a budova ostane majiteľovi prázdna alebo sa zbúra ({@code raze}). Tovar na pulte zatvoreniu nikdy nebráni.
     */
    public static EconomyService.Outcome close(ServerPlayer p, String companyId, boolean raze) {
        Company co = owned(p, companyId).orElse(null);
        if (co == null) return refused(CompanyRefusal.NOT_OWNER);
        if (!co.active()) return refused(CompanyRefusal.NOT_ACTIVE);
        CompanyRegistry r = registry(p);
        if (r.listed(companyId)) return refused(CompanyRefusal.LISTED);
        MinecraftServer server = server(p);
        var c = FinanceService.ctx(server);
        var credit = FinanceService.state(server).credit;
        long owed = credit.debt(co.accountId()), cash = c.ledger().balance(co.accountId());
        if (owed > cash) return new EconomyService.Outcome(false, "realms_economy.company.msg.close_loan", owed - cash, 0);
        for (var l : List.copyOf(credit.loans)) if (l.open() && l.borrower.equals(co.accountId())) credit.repay(c, l.id, co.accountId(), 0);
        if (r.indebted(companyId)) return refused(CompanyRefusal.HAS_LOAN);
        if (co.type() == CompanyType.BANK && !PlayerBankService.windDown(server, companyId)) return refused(CompanyRefusal.HAS_LOAN);
        long back = r.ownCash(co);
        CompanyResult res = r.close(companyId, EconomyService.account(p).id(), day(p), time(p));
        if (!res.ok()) return refused(res.refusal());
        CommerceService.clearOut(p, companyId);
        VenueSite.closed(p, companyId, raze);
        FinanceService.dirty(server);
        return ok("realms_economy.company.msg." + (back > 0 ? "closed" : "closed_plain"), back);
    }

    /** Terminál firmy: poplatok platí firma, platby idú na účet firmy. Položiť a nastaviť cenu môže vlastník firmy. */
    public static EconomyService.Outcome issueTerminal(ServerPlayer p, String companyId) {
        Optional<Company> company = owned(p, companyId);
        if (company.isEmpty()) return refused(CompanyRefusal.NOT_OWNER);
        if (!company.get().active()) return refused(CompanyRefusal.NOT_ACTIVE);
        EconomyState state = state(p);
        String owner = p.getUUID().toString();
        CommercialBank.Result r = state.cityBank().issueTerminal(state.ledger(), state.events(), EconomyConfig.bankRules(),
                owner, company.get().accountId(), day(p), time(p), null);
        if (!r.ok()) return refused(CompanyRefusal.COMPANY_FUNDS);
        state.companies().addTerminal(companyId, r.number());
        p.getInventory().placeItemBackInInventory(BankService.terminalItem(
                new TerminalData(CommercialBank.CITY_BANK, r.number(), owner, company.get().name())));
        return ok("realms_economy.company.msg.terminal", EconomyConfig.bankRules().terminalFee());
    }
}
