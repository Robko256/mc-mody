package sk.realms.economy.net;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Server → klient: prehľad jedného okna míľnika 3 pre jedného hráča (JSON; po otvorení, akcii a novom dni). */
public record CommerceSnapshot(int containerId, View view) implements CustomPacketPayload {
    private static final Gson GSON = new Gson();
    private static final int MAX = 1 << 20;

    public record Firm(String id, String name, long balance) { }

    // ---- predajňa. {@code pct}: koľko % z tých, čo prišli, kúpilo (chudobní, stredná trieda, bohatí; −1 = nikto neprišiel)
    public record Line(String item, long price, int stock, int refill, int sold, long usual, int missed, boolean onMarket) { }
    public record Books(long day, long revenue, long materials, long refill, long wages, long running, long profit, int sold, int visitors, int left,
                        int leftPrice, int leftStock, List<Integer> pct, List<Double> me, List<Double> others, int nameChangeBps, List<Long> profits,
                        int level, int equipment, int advert, int workers, int serves, int places, long balance, long nextEquipment) { }
    public record Goods(String item, int count) { }

    // ---- trhovisko. {@code tenant} = meno NPC firmy {@code kľúč|zakladateľ}
    public record Stall(String owner, boolean mine, String tenant, long week, long last, long owes, List<String> goods) { }

    // ---- dodávka vopred. {@code buyerKind}, {@code sellerKind} ako ForwardBook.Side, {@code role}: 0 cudzia, 1 kupujem, 2 predávam
    public record Forward(long id, int buyerKind, String buyer, int sellerKind, String seller, String good, long units, long price, long deposit,
                          long due, int status, int role) { }
    public record Good(String id, long price, long stored) { }

    // ---- zmluvný stôl. {@code kind}: 0 tovar, 1 akcie, 2 firma
    public record Item(int kind, String id, String name, long count) { }
    public record Seat(String name, long money, List<Item> items, boolean sealed) { }
    public record FirmFacts(String id, long balance, long debt, long lastProfit, int workers) { }

    public static final class View {
        public long day;
        public long balance;
        public String message = "";
        public long messageAmount;
        public int messageUnits;
        public boolean messageOk;
        /** Názov predajne alebo trhoviska; prázdne = pult ešte nikomu nepatrí. */
        public String name = "";
        public boolean mine;
        /** Firmy hráča, ktoré tu môžu otvoriť. */
        public List<Firm> firms = new ArrayList<>();

        public List<Line> lines = new ArrayList<>();
        public Books books;
        public List<Goods> inventory = new ArrayList<>();
        public List<Long> equipmentCost = new ArrayList<>();
        public List<Integer> materialsBps = new ArrayList<>();
        public List<Long> advertCost = new ArrayList<>();

        public int feeBps;
        public int cityFeeBps;
        public long rent;
        public long storage;
        public boolean open;
        public int radius;
        public List<String> invited = new ArrayList<>();
        public List<Stall> stalls = new ArrayList<>();
        public List<Long> week = new ArrayList<>();
        public List<Long> lastWeek = new ArrayList<>();

        public List<Forward> forwards = new ArrayList<>();
        public List<Good> goods = new ArrayList<>();
        public int depositBps;

        public int seat = -1;
        public List<Seat> seats = new ArrayList<>();
        public int done;
        public List<Item> mineItems = new ArrayList<>();
        public List<FirmFacts> facts = new ArrayList<>();
    }

    public static final Type<CommerceSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "commerce_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CommerceSnapshot> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeVarInt(s.containerId);
                buf.writeUtf(GSON.toJson(s.view), MAX);
            },
            buf -> new CommerceSnapshot(buf.readVarInt(), GSON.fromJson(buf.readUtf(MAX), View.class)));

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
