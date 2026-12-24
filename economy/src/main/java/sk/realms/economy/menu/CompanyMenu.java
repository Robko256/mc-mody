package sk.realms.economy.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.content.CompanyContent;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyRegistry;
import sk.realms.economy.core.company.CompanyRules;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.Employment;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.net.CompanyRequest;
import sk.realms.economy.net.CompanySnapshot;
import sk.realms.economy.world.CompanyService;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.InvestService;

/**
 * Menu registra firiem (blok „Register firiem“). Bez slotov; všetky akcie prichádzajú ako {@link CompanyRequest}
 * a vykoná ich server. Vybraná firma sa pamätá na serveri, klient dostáva {@link CompanySnapshot}.
 */
public class CompanyMenu extends AbstractContainerMenu {
    private final ContainerLevelAccess access;
    private CompanySnapshot snapshot;
    private String selected = "";
    private EconomyService.Outcome lastOutcome;
    /** Ochrana proti dvojkliku pri založení: jedno otvorenie okna = jedna požiadavka s rovnakým menom. */
    private final String session = java.util.UUID.randomUUID().toString();

    public CompanyMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL);
    }

    public CompanyMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(CompanyContent.COMPANY_MENU.get(), containerId);
        this.access = access;
    }

    public CompanySnapshot snapshot() { return snapshot; }
    public void applySnapshot(CompanySnapshot snapshot) { this.snapshot = snapshot; }
    public String selected() { return selected; }

    public void handle(ServerPlayer sp, CompanyRequest r) {
        if (!stillValid(sp)) return;
        switch (r.action()) {
            case CompanyRequest.FOUND -> {
                CompanyType[] types = CompanyType.values();
                LegalForm[] forms = LegalForm.values();
                if (r.a() >= types.length || r.b() >= forms.length) return;
                lastOutcome = CompanyService.found(sp, r.text(), types[r.a()], forms[r.b()], r.amount(),
                        session + ":" + CompanyRegistry.normalize(r.text()));
                if (lastOutcome.ok()) {
                    List<Company> mine = CompanyService.companiesOf(sp);
                    if (!mine.isEmpty()) selected = mine.getLast().id();
                }
            }
            case CompanyRequest.SELECT -> {
                selected = CompanyService.owned(sp, r.text()).map(Company::id).orElse("");
                lastOutcome = null;
            }
            case CompanyRequest.DEPOSIT -> lastOutcome = CompanyService.deposit(sp, selected, r.amount());
            case CompanyRequest.WITHDRAW -> lastOutcome = CompanyService.withdraw(sp, selected, r.amount());
            case CompanyRequest.NPC_WORKERS -> lastOutcome = CompanyService.setNpcWorkers(sp, selected, r.a(), r.b(), r.amount());
            case CompanyRequest.HIRE_PLAYER -> lastOutcome = CompanyService.hirePlayer(sp, selected, r.text(), r.amount());
            case CompanyRequest.DISMISS -> lastOutcome = CompanyService.dismiss(sp, selected, r.text());
            case CompanyRequest.ACCOUNTANT -> lastOutcome = CompanyService.toggleAccountant(sp, selected);
            case CompanyRequest.CLOSE -> lastOutcome = CompanyService.close(sp, selected);
            case CompanyRequest.TERMINAL -> lastOutcome = CompanyService.issueTerminal(sp, selected);
            case CompanyRequest.CHANGE_FORM -> {
                LegalForm[] forms = LegalForm.values();
                if (r.b() >= forms.length) return;
                lastOutcome = InvestService.changeForm(sp, selected, forms[r.b()]);
            }
            case CompanyRequest.RAISE_CAPITAL -> lastOutcome = InvestService.raiseCapital(sp, selected, r.amount());
            case CompanyRequest.VENUE_PLAN -> lastOutcome = sk.realms.economy.world.VenueSite.givePlan(sp, selected, r.text());
            case CompanyRequest.VENUE_RAZE -> lastOutcome = sk.realms.economy.world.VenueSite.raze(sp, selected);
            default -> {
                return;
            }
        }
        sendSnapshot(sp);
    }

    public void sendSnapshot(ServerPlayer sp) {
        if (sp.connection == null || !sp.connection.hasChannel(CompanySnapshot.TYPE)) return;
        PacketDistributor.sendToPlayer(sp, buildSnapshot(sp));
    }

    public CompanySnapshot buildSnapshot(ServerPlayer sp) {
        EconomyState state = EconomyService.state(sp.level().getServer());
        CompanyRegistry registry = state.companies();
        CompanyRules rules = EconomyConfig.companyRules(sk.realms.economy.world.NpcService.cityMoney(sp.level().getServer()));
        long day = EconomyService.day(sp.level().getServer());
        Account account = EconomyService.account(sp);

        List<CompanySnapshot.Row> rows = new ArrayList<>();
        for (Company c : CompanyService.companiesOf(sp)) {
            Optional<sk.realms.economy.core.company.CompanyReport> last = registry.lastReport(c.id());
            rows.add(new CompanySnapshot.Row(c.id(), c.name(), c.type().ordinal(), c.form().ordinal(), c.status().ordinal(),
                    state.ledger().balance(c.accountId()), last.isPresent(), last.map(sk.realms.economy.core.company.CompanyReport::profit).orElse(0L)));
        }
        // Aktívne firmy prvé, v rámci nich podľa mena.
        rows.sort(java.util.Comparator.comparing((CompanySnapshot.Row r) -> r.status() != 0).thenComparing(CompanySnapshot.Row::name, String.CASE_INSENSITIVE_ORDER));
        List<CompanySnapshot.Entry> register = new ArrayList<>();
        for (Company c : registry.register("city")) {
            if (!c.active()) continue;
            register.add(new CompanySnapshot.Entry(c.name(), c.type().ordinal(), c.form().ordinal(), c.license().ordinal(),
                    c.status().ordinal(), c.ownerKind() == sk.realms.economy.core.company.OwnerKind.NPC, c.foundedDay()));
        }
        register.sort(java.util.Comparator.comparing(CompanySnapshot.Entry::name, String.CASE_INSENSITIVE_ORDER));
        CompanySnapshot.Detail detail = null;
        Optional<Company> sel = CompanyService.owned(sp, selected);
        if (sel.isPresent()) {
            Company c = sel.get();
            List<CompanySnapshot.Employee> employees = new ArrayList<>();
            for (Employment e : registry.employees(c.id())) {
                Account payee = state.ledger().account(e.payeeAccountId());
                String name = e.npc() ? "" : (payee == null ? e.employeeId() : payee.name());
                employees.add(new CompanySnapshot.Employee(e.employeeId(), name, e.npc(), e.headcount(), e.dailyWage(), e.level()));
            }
            CompanyRegistry.Book book = registry.book(c.id());
            List<CompanySnapshot.Line> lines = new ArrayList<>();
            for (sk.realms.economy.core.Transaction tx : state.ledger().statement(c.accountId(), CompanySnapshot.MAX_LINES)) {
                lines.add(new CompanySnapshot.Line(tx.gameDay(), tx.type().ordinal(), tx.netFor(c.accountId())));
            }
            detail = new CompanySnapshot.Detail(c.id(), c.name(), c.type().ordinal(), c.form().ordinal(), c.license().ordinal(),
                    c.status().ordinal(), c.capital(), state.ledger().balance(c.accountId()),
                    book == null ? 0 : book.terminals.size(), c.foundedDay(), registry.currentPeriod(c.id(), day),
                    registry.lastReport(c.id()).orElse(null), employees, lines, sk.realms.economy.world.VenueData.get(sp.level().getServer()).of(c.id()).size());
        }
        List<Long> r = new java.util.ArrayList<>(List.of(rules.minCapitalSoleTrader(), rules.minCapitalSingleLlc(), rules.minCapitalLlc(),
                rules.minCapitalJointStock(), rules.minCapitalLight(), rules.minCapitalFull(), rules.registryFee(),
                rules.lightLicenseFee(), rules.fullLicenseFee(), rules.minCapitalInvestment(), rules.investmentLicenseFee(),
                rules.minCapitalInsurer(), rules.insurerLicenseFee()));
        for (int level = 0; level < 4; level++) r.add(registry.marketWage(level));
        for (int level = 0; level < 4; level++) r.add((long) registry.freeWorkers(level));
        EconomyService.Outcome o = lastOutcome;
        return new CompanySnapshot(containerId, day, account.balance(), r, rules.banksEnabled(),
                EconomyConfig.bankRules().terminalFee(), rows, register, detail,
                o == null ? "" : o.messageKey(), o == null ? 0 : o.amount(), o == null ? 0 : o.units(), o != null && o.ok());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, CompanyContent.COMPANY_REGISTRY.get());
    }
}
