package sk.realms.economy.net;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.capital.EquityBook;
import sk.realms.economy.capital.FundBook;
import sk.realms.economy.capital.InfraBook;

/**
 * Server → klient: prehľad jedného okna míľnika 5 pre jedného hráča (JSON). Čo hráč vedieť nemá (skrytý problém firmy, dnešná cena,
 * či dlžník zaplatí), sa sem nikdy nedostane.
 */
public record CapitalSnapshot(int containerId, View view) implements CustomPacketPayload {
    private static final Gson GSON = new Gson();
    private static final int MAX = 1 << 20;

    public record Firm(long id, String word, int trade, long price, long paid, List<Long> revenue, int trend, int stockDays, int left, int probes, List<Long> probeCost,
                       List<Integer> options, List<Long> stepCost, List<EquityBook.Report> reports, List<EquityBook.Done> done, boolean waiting, long nextReport, long until,
                       boolean owned, long spent, long earned, long soldDay, long soldFor, int problem, int verdict, List<Integer> clues) { }

    public record Holder(String word, long paid, long value) { }

    public record Fund(String id, int no, long opened, long ends, boolean closed, int manageBps, int perfBps, long cash, long book, long paid, long min, boolean accepts,
                       long raiseEnds, int exitFee, long myValue, long myPaid, long myBack, List<Holder> holders, List<FundBook.Note> log, int creditPct, long lent, int trustBps,
                       long pending) { }

    /** Cena podľa správy a koľko kusov kúpi 10, 25 a 50 % fondu. */
    public record Offer(String good, int from, int to, long buy, long sell, int age, long depth, List<Long> units, List<Long> cost) { }

    public record Trip(String good, long units, int from, int to, long paid, long departed, long arrives, long got, long hoped, long price) { }

    public record Site(int project, int state, boolean mine, long cost, long raised, int toll, int carts, int used, int around, long income, long started, long opens, long returned,
                       long goal, long upkeep, int before, int after, List<InfraBook.Week> weeks) { }

    /** {@code pledge} = kľúč veci, alebo tovar hráča ({@code good}, {@code units}). */
    public record Person(long id, String word, long amount, int grade, long earns, long owes, String pledge, String good, long units, long pledgeValue, long until) { }

    public record Quick(long id, Person who, long amount, int rateBps, long due, long left, long got, int status, long until) { }

    public record Case(long id, Person who, String creditor, long debt, int status, long day, long sale, long got, long fee) { }

    public record Order(long id, String word, long fee, long until, List<Long> profits, long debt, long cash, long bookStock, long realStock, long bribe, int given, boolean took,
                        int outcome, long checkDay) { }

    /** Moja firma pri stole auditu a čo o nej audítor (ne)vie. */
    public record Mine(String id, String name, long balance, int grade, long until, String by, long gain, boolean warned, boolean hidden, long hideCost, long confessCost) { }

    public record Good(String id, long units, long price) { }

    public static final class View {
        public long day;
        public long balance;
        public String message = "";
        public long messageAmount;
        public boolean messageOk;

        /** Firma, ktorej blok patrí. */
        public String company = "";
        public String name = "";
        public long companyBalance;
        public boolean mine;
        /** Platí licencia (nebankovka, exekútor, audítor). */
        public boolean license = true;

        public Fund fund;
        public List<Firm> offers = new ArrayList<>();
        public List<Firm> firms = new ArrayList<>();
        public int equityDays;
        public int raiseDays;

        public List<Offer> trades = new ArrayList<>();
        public List<Trip> trips = new ArrayList<>();
        public int tradePct = 25;
        public int tradeFeeBps;

        public List<Site> sites = new ArrayList<>();

        public List<Person> people = new ArrayList<>();
        public List<Quick> loans = new ArrayList<>();
        public int rateBps;
        public int bailiffBps;
        public int sealDays;
        /** Veci nebankovky u exekútora, alebo veci exekútora. */
        public List<Case> cases = new ArrayList<>();
        public List<Order> orders = new ArrayList<>();
        public int nameBps;

        public List<Mine> companies = new ArrayList<>();
        public long auditFee;
        public int auditDays;
        public boolean lender;
        public List<Good> goods = new ArrayList<>();
        public Person applied;
        public Quick owed;
    }

    public static final Type<CapitalSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "capital_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CapitalSnapshot> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeVarInt(s.containerId);
                buf.writeUtf(GSON.toJson(s.view), MAX);
            },
            buf -> new CapitalSnapshot(buf.readVarInt(), GSON.fromJson(buf.readUtf(MAX), View.class)));

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
