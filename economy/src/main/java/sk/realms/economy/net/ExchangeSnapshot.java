package sk.realms.economy.net;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/**
 * Server → klient: celý prehľad burzy pre jedného hráča. Prenáša sa ako JSON, posiela sa len pri otvorení okna,
 * po akcii a po novom dni. Skryté údaje (hodnota firmy, nálada trhu, budúce udalosti) tu nie sú.
 */
public record ExchangeSnapshot(int containerId, View view) implements CustomPacketPayload {
    private static final Gson GSON = new Gson();
    private static final int MAX = 1 << 20;

    /** Akcia na burze. {@code sellsLeft}: koľko akcií je v predaji. Cena v centoch, ostatné sumy v eurách. */
    public record Stock(String id, boolean npc, String name, int sector, int style, long price, long day, long week, List<Long> history,
                        List<Long> profits, long debt, long dividend, boolean halted, long available, long shares, long cost) {
    }

    public record Fund(String id, String company, int type, long nav, List<Long> history, int risk, int entryBps, int manageBps, int perfBps,
                       int exitBps, long value, long cost, long assets, boolean mine, int mix, int mixStocks, boolean hedge,
                       boolean wholeMarket, int sector, int style, int top, List<String> picks, int clients,
                       boolean payout, long dayGain, int comingHours, long lent, java.util.Map<String, Integer> parts, List<Integer> people) {
    }

    /** Moja a.s. alebo investičná spoločnosť. {@code check} = dôvod, prečo nemôže na burzu (ordinal), {@code value} = odhad celej firmy. */
    public record Firm(String id, String name, boolean jointStock, boolean investment, long capital, long balance, List<Long> profits,
                       boolean listed, int check, long value, long shares, long earnedWeek) {
    }

    /** Maklér, cez ktorého idú pokyny z knihy. {@code id} prázdne = Mestská investičná. */
    public record Broker(String id, String name, int feeBps, int clients) {
    }

    /** Pokyn hráča; {@code refusal} = ordinal dôvodu odmietnutia, {@code doneDay} −1 = čaká. */
    public record Order(long id, String name, boolean npc, boolean buy, long shares, long day, long doneDay, int refusal, long amount, long fee) {
    }

    /** Vlastník akcií ako slovo ({@link sk.realms.economy.power.Words}) a počet akcií. */
    public record Slice(String word, long shares) {
    }

    /**
     * Ponuka na prevzatie mojej firmy: kto a za koľko (centy za akciu), dokedy, ako sú akcie rozdelené (ja, kupujúci, domácnosti, fondy
     * a ostatní), koľko mi chýba na väčšinu a za koľko sa to dá kúpiť, a šanca, že pomôže spojenec.
     */
    public record Takeover(String id, String bidder, long price, long until, List<Slice> owners, long mine, long buy, long cost, String ally, boolean asked, int help) {
    }

    /** Dlhopis v ponuke, môj alebo vydaný mojou firmou; {@code word} = kto si požičal. */
    public record Bond(long id, String word, String company, int grade, long asked, long raised, int rateBps, int days, long due, long next, long free, long until, long mine, int status, boolean late) { }

    /** Emisia, ktorú zariadila moja spoločnosť: kto si požičal, koľko, dokedy a ako to dopadlo. */
    public record Deal(String word, int grade, long raised, long due, int status, boolean late) { }

    /** Emisná služba mojej investičnej spoločnosti; {@code name} = dobré meno v %, {@code worst} = najhoršia prijatá známka. */
    public record Desk(String company, int feeBps, int name, int worst, int count, long volume, long earned, int defaults, List<Deal> deals) { }

    /** Cudzie mesto: stupeň pobočky (0 = žiadna), vklady a klienti odtiaľ, kapacita, týždenná prevádzka a cena ďalšieho stupňa. */
    public record Town(int level, long deposits, int clients, long capacity, long upkeep, long nextCost, long nextCapacity) { }

    /** Pobočky mojej investičnej spoločnosti a jej vlastné peniaze; {@code keep} = druh fondu, −1 = nikam. */
    public record Branches(String company, List<Town> towns, int keep, long own) { }

    /** {@code bankBps} = úrok, za ktorý by firme na 28 dní požičala banka. */
    public record Issuer(String id, int grade, long debt, boolean may, int bankBps) { }

    public record Survey(String company, long amount, int rateBps, int days, long homes, long funds, String magnate, long magnateMoney) {
        public long total() { return homes + funds + magnateMoney; }
    }

    /** Ponuka mojej spoločnosti: ku koľkým klientom smeruje (pri emisiách % trhu) a čo zmeniť, aby ich prišlo viac. {@code field} −1 = bez rady. */
    public record Offer(String id, String kind, int clients, int field, long value, int better) {
    }

    public static final class View {
        public List<Offer> offers = new ArrayList<>();
        /** Odhad pre práve písaný poplatok (prázdne = nič sa nepíše). */
        public String draft = "";
        public int draftField, draftClients;
        public long draftValue;
        /** Otvorené z maklérskej knihy (obchody idú cez makléra na ďalší deň). */
        public boolean remote;
        public String broker = "";
        public int brokerBps;
        public List<Broker> brokers = new ArrayList<>();
        public List<Order> orders = new ArrayList<>();
        public long day;
        public long balance;
        /** Môj najväčší včerajší podiel na obchode s jedným tovarom a strop, ktorý sa počíta do fondov. */
        public int influenceBps;
        public int influenceCapBps;
        public int spreadBps;
        public long listingFee;
        public long listingCapital;
        public int listingReports;
        public int listingProfitable;
        public int listingFloatBps;
        /** Vplyv krízy (záporný) alebo rozmachu (kladný) na dopyt, 0 = bežné časy. */
        public int crisisBps;
        public List<Long> index = new ArrayList<>();
        public List<Stock> stocks = new ArrayList<>();
        public List<Fund> funds = new ArrayList<>();
        public List<Firm> firms = new ArrayList<>();
        public List<Takeover> takeovers = new ArrayList<>();
        /** Od akého podielu musí kupujúci ponúknuť rovnakú cenu všetkým. */
        public int offerBps;

        // ---- dlhopisy
        public List<Bond> bonds = new ArrayList<>();
        /** Moje firmy, ktoré môžu vydať dlhopisy, a záujem investorov o poslednú otázku. */
        public List<Issuer> issuers = new ArrayList<>();
        public Survey survey;
        public long auditFee;
        public List<Desk> desks = new ArrayList<>();
        public List<Branches> branches = new ArrayList<>();
        /** Provízia a dobré meno Mestskej investičnej, s ktorou sa spoločnosť porovnáva. */
        public int cityDeskBps, cityDeskName;
        /** Investičná spoločnosť, ktorej fondy ukazuje okno Fondy. */
        public String focus = "";
        public String message = "";
        public long messageAmount;
        public boolean messageOk;
    }

    public static final Type<ExchangeSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "exchange_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ExchangeSnapshot> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeVarInt(s.containerId);
                buf.writeUtf(GSON.toJson(s.view), MAX);
            },
            buf -> new ExchangeSnapshot(buf.readVarInt(), GSON.fromJson(buf.readUtf(MAX), View.class)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
