package sk.realms.economy.net;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.power.PressBook;
import sk.realms.economy.power.StandingBook;

/** Server → klient: prehľad jedného okna míľnika 4 pre jedného hráča (JSON; po otvorení, akcii a novom dni). */
public record PowerSnapshot(int containerId, View view) implements CustomPacketPayload {
    private static final Gson GSON = new Gson();
    private static final int MAX = 1 << 20;

    public record Firm(String id, String name, long balance) { }

    /** Stánok alebo tabuľa mojich novín. */
    public record Place(String where, boolean board) { }

    /** Firma na burze, ktorú sa dá kúpiť s magnátom. {@code price} v centoch. */
    public record Share(String id, String word, long price) { }

    /** Magnát, ktorému sa dá poslať ponuka. {@code pact} = posledný deň dohody, {@code owes} a {@code due} = môj dlh. */
    public record Partner(String id, int relation, long lends, boolean asked, long pact, long owes, long due) { }

    /** Môj podiel na trhu; {@code of} = čoho, {@code history} najnovšie na konci. */
    public record Hold(String company, String name, String of, int bps, int change, List<Integer> history) { }

    /** Ponuka magnáta na firmu mimo burzy. */
    public record Offer(String company, String name, String magnate, String nature, long price, long until, long balance, long debt, long profit, int workers) { }

    /**
     * Koho sa dá mocou zasiahnuť. {@code note} drobný popis, {@code item} tovar na obrázku, {@code now} dnešná hodnota; {@code hint} pri banke
     * vklady, ktoré ešte vyplatí (bázické body), pri akcii skutočná hodnota.
     */
    public record Target(String id, String word, String note, String item, long now, long hint) { }

    /** Zápis v denníku; {@code might} −1 = zásah starej pečate s menom {@code old}. {@code until} −1 = natrvalo. */
    public record Done(long id, long day, int might, String old, String word, String amount, long until, boolean runs, boolean undone, boolean back) { }

    /** Podnik hráča na úvodnej strane pečate: výsledok, stupeň a rady. */
    public record Desk(String id, String name, sk.realms.economy.commerce.Advisor.Report report) { }

    public static final class View {
        public long day;
        public long balance;
        public String me = "";
        public String message = "";
        public long messageAmount;
        public boolean messageOk;
        public String name = "";

        // ---- vydavateľstvo
        public List<Firm> firms = new ArrayList<>();
        public boolean open;
        public int no;
        public long nextDay;
        public long price;
        public long subscription;
        public long adPrice;
        public long posterPrice;
        public long cityPrice;
        public List<PressBook.Story> stories = new ArrayList<>();
        public String praise = "";
        public String criticize = "";
        public long headline;
        public int comment;
        public boolean ready;
        public PressBook.Books books = new PressBook.Books();
        public int reachBps;
        public int trustBps;
        public int qualityBps;
        public int networkBps;
        public int editors;
        public int cityReachBps;
        public List<Integer> reach = new ArrayList<>();
        public List<Place> places = new ArrayList<>();
        public boolean license;
        /** Licencia aj holubník fungujú: správy prídu skôr. */
        public boolean early;
        public long licenseFee;
        public int licenseReach;
        public long adWorth;
        public long posterWorth;
        public int people;

        // ---- čítanie
        public PressBook.Issue issue;
        /** Čítam pri stánku a vydanie ešte nemám v ruke. */
        public boolean stand;
        public long subscribe;
        public long subscribedUntil = -1;
        public List<Partner> partners = new ArrayList<>();
        public List<Share> shares = new ArrayList<>();
        public List<Offer> offers = new ArrayList<>();

        // ---- šachový stôl
        public List<Hold> holds = new ArrayList<>();
        public int place;
        public int placeBefore;
        public List<Long> wealth = new ArrayList<>();
        public List<Integer> placeHistory = new ArrayList<>();
        public StandingBook.Parts parts = new StandingBook.Parts();
        public List<StandingBook.Fact> why = new ArrayList<>();
        public List<StandingBook.Rank> ranking = new ArrayList<>();

        // ---- moci operátora
        public java.util.Map<sk.realms.economy.power.Might.Aim, List<Target>> targets = new java.util.EnumMap<>(sk.realms.economy.power.Might.Aim.class);
        /** Na čo sa operátor pozeral, keď okno otvoril ({@code c|} podnik, {@code b|} banka, {@code folk|} človek, účet hráča). */
        public String aimed = "";
        /** Dnešné hodnoty celého mesta podľa moci. */
        public java.util.Map<String, Long> now = new java.util.LinkedHashMap<>();
        public List<Done> acts = new ArrayList<>();
        /** Beží „Vidíš všetko“. */
        public boolean seeing;
        public List<PressBook.Row> secrets = new ArrayList<>();
    }

    public static final Type<PowerSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "power_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PowerSnapshot> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeVarInt(s.containerId);
                buf.writeUtf(GSON.toJson(s.view), MAX);
            },
            buf -> new PowerSnapshot(buf.readVarInt(), GSON.fromJson(buf.readUtf(MAX), View.class)));

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
