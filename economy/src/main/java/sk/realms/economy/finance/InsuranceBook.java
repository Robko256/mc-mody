package sk.realms.economy.finance;

import java.util.ArrayList;
import java.util.List;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance.Ctx;

/**
 * Zrušené poisťovne (docs/economy/60). Ostalo len vyrovnanie starých svetov: nevybavené a rozostavané škody sa vyplatia,
 * zmluvy skončia a firma typu INSURANCE sa zatvorí tak, že jej peniaze dostane majiteľ.
 */
public final class InsuranceBook {
    public static final String CITY_ACCOUNT = "insurer:city";
    private static final int NEW = 0, REPAIRING = 1;

    /** Stará zmluva: z uloženého záznamu stačí, komu patrila. */
    public static final class Policy {
        public long id;
        public String owner = "";
    }

    /** Stará škoda; {@code value} v stotinách eura. */
    public static final class Claim {
        public long id;
        public long policy;
        public long value;
        public int status;
        public List<Integer> cells = new ArrayList<>();
        public int repaired;
        public long paid;
        public long deductible;
        public List<String> tape = new ArrayList<>();
    }

    public List<Policy> policies = new ArrayList<>();
    public List<Claim> claims = new ArrayList<>();

    static void ensureAccounts(Ctx c) { c.ledger().openCreditAccount(CITY_ACCOUNT, "", "insurer.city", c.day()); }

    /** Vyrovná, čo zo starého sveta ostalo. {@code cleanup} dostane miesta pások a trosiek. */
    void settle(Ctx c, List<String> cleanup) {
        for (Claim k : claims) {
            cleanup.addAll(k.tape);
            long back = k.status == NEW ? k.value / 100
                    : k.status == REPAIRING ? (k.paid + k.deductible) * Math.max(0, k.cells.size() - k.repaired) / Math.max(1, k.cells.size()) : 0;
            Policy p = policies.stream().filter(x -> x.id == k.policy).findFirst().orElse(null);
            if (p == null || back <= 0 || !c.ledger().hasAccount("player:" + p.owner)) continue;
            ensureAccounts(c);
            c.pay(TxType.INSURANCE_CLAIM, CITY_ACCOUNT, "player:" + p.owner, back, "insurance end " + k.id);
        }
        claims.clear();
        policies.clear();
        for (Company co : List.copyOf(c.companies().all())) {
            if (co.type() != CompanyType.INSURANCE || !co.active()) continue;
            // Firma s dlhom alebo na burze počká, kým sa dlh splatí a akcie stiahnu.
            String to = "player:" + co.owner();
            if (co.ownerKind() == OwnerKind.PLAYER && c.ledger().hasAccount(to)) c.companies().close(co.id(), to, c.day(), c.time());
        }
    }
}
