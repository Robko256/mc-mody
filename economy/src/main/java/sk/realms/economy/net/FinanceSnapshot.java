package sk.realms.economy.net;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Server → klient: prehľad jedného okna míľnika 2 pre jedného hráča (JSON; po otvorení, akcii a novom dni). */
public record FinanceSnapshot(int containerId, View view) implements CustomPacketPayload {
    private static final Gson GSON = new Gson();
    private static final int MAX = 1 << 20;

    // ---- poisťovňa. {@code terms}: základ, drevo, tma, láva, voda, po škode, spoluúčasť, plnenie, zaistenie
    /** Kresba stavby spredu po riadkoch zhora: znak = '!' + index do {@code blocks}, medzera = nič; značky x zničené, o opravené. */
    public record Sketch(int w, int h, List<String> blocks, String cells, String marks) { }
    public record Zone(int sx, int sy, int sz, long value, boolean wood, boolean dark, boolean lava, boolean water, String kind, Sketch sketch) { }
    /** Dom na mape: skutočná poloha; {@code state} 0 platí, 1 škoda, 2 nezaplatené, 3 opravuje sa. */
    public record House(long policy, int zone, String who, boolean mine, int x, int z, int sx, int sz, int state, long value, long premium, String kind) { }
    public record Insurer(String id, String name, List<Integer> terms, long base, long surcharge, long premium, boolean room) { }
    public record Policy(long id, String insurer, List<Zone> zones, long value, long premium, long starts, long nextPay, long unpaid, int claims) { }
    public record Item(String block, int count, long value) { }
    public record Claim(long id, long policy, int zone, int cause, long day, long value, long deductible, int payout, int status, int repaired,
                        int total, long paid, List<Item> items, Sketch sketch) { }
    public record MyInsurer(String id, String name, List<Integer> terms, int clients, int policies, long premiums, long claims, long capital,
                            long insured, List<Long> profits, int damaged) { }

    // ---- holding
    public record Daughter(String id, String name, boolean npc, long share, int manager, int goal, int own, int suspicion, int chance, long siphoned,
                           long profit, long dividend, long cash, String note, boolean manageable, boolean outsiders, List<Long> max, int workers) { }
    public record Holding(String id, String name, long cash, long debt, List<Daughter> daughters) { }
    public record Candidate(String id, String name, boolean npc, long share) { }

    // ---- register a úvery
    public record Loan(long id, String bank, long principal, long left, long installment, long due, long owed, long late, int reminders, int status, int collateral) { }
    public record Look(String who, long day) { }
    /** {@code grade} −1 = neoverené. */
    public record Person(String key, String name, boolean npc, int grade, int open, long debt, long worst, int thirds, int defaults) { }
    public record Borrower(String account, String name, boolean company, long balance, int grade, long limit, List<Loan> loans) { }
    public record Bank(String id, String name, List<Integer> rates, long room, long auto) { }
    /** Možná zástava: {@code kind} ako v Loan, {@code unit} = koľko banka požičia na 100 kusov. */
    public record Pledge(int kind, String account, String id, String name, long units, long unit) { }
    public record Debtor(String id, String name, boolean npc, long owed, long late, int reminders, long left) { }
    public record MyBank(String id, String name, boolean auto, long fee, List<Debtor> debtors) { }

    // ---- obchod. {@code factor} a {@code pressure} pre obe mestá, aby klient počítal rovnakým vzorcom ako server
    public record Good(String id, long home, long base, long target, long stock, List<Double> factor, List<Double> pressure) { }
    public record News(int city, String good, int pct, long until) { }
    public record Shipment(int city, boolean export, String good, long units, long money, long departed, long arrives, boolean insured, boolean prepaid, int status) { }

    public record Firm(String id, String name, long balance) { }

    public static final class View {
        public long day;
        public long balance;
        public String name = "";
        public boolean remote;
        public String message = "";
        public long messageAmount;
        public boolean messageOk;
        public List<Firm> firms = new ArrayList<>();

        public List<Zone> survey = new ArrayList<>();
        public List<Insurer> insurers = new ArrayList<>();
        public List<Policy> policies = new ArrayList<>();
        public List<Claim> claims = new ArrayList<>();
        public List<MyInsurer> mine = new ArrayList<>();
        public List<House> houses = new ArrayList<>();

        public List<Holding> holdings = new ArrayList<>();
        public List<Candidate> candidates = new ArrayList<>();
        public int finePct;

        public long lookupFee;
        public Person me;
        public List<Loan> loans = new ArrayList<>();
        public List<Look> looks = new ArrayList<>();
        public List<Person> people = new ArrayList<>();

        public String atBank = "";
        public List<Borrower> borrowers = new ArrayList<>();
        public List<Bank> banks = new ArrayList<>();
        public List<Pledge> pledges = new ArrayList<>();
        public List<MyBank> myBanks = new ArrayList<>();

        public List<Good> goods = new ArrayList<>();
        public List<News> news = new ArrayList<>();
        public List<Shipment> shipments = new ArrayList<>();
        public int freightBps;
        /** Dni cesty a mýto za voz pre každé mesto; most a nová cesta ich menia. */
        public List<Integer> roadDays = new ArrayList<>();
        public List<Long> tolls = new ArrayList<>();
        /** Clo pri vývoze a dovoze (stotiny %) a zavretá hranica podľa mesta. */
        public List<Integer> dutyOut = new ArrayList<>(), dutyIn = new ArrayList<>();
        public List<Boolean> closed = new ArrayList<>();
        public int insuranceBps;
        public int lossBps;
    }

    public static final Type<FinanceSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "finance_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FinanceSnapshot> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeVarInt(s.containerId);
                buf.writeUtf(GSON.toJson(s.view), MAX);
            },
            buf -> new FinanceSnapshot(buf.readVarInt(), GSON.fromJson(buf.readUtf(MAX), View.class)));

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
