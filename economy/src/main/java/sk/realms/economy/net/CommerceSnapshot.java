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

    // ---- podnik s pultom
    /** {@code cost} = za koľko podnik kus získa; {@code own} = kusy, ktoré dodal hráč sám; {@code forecast} len pre majiteľa. */
    public record Line(String item, long price, int stock, int refill, int own, int sold, int missed, long usual, long cost, int carried, sk.realms.economy.commerce.Forecast forecast) { }
    /** Podnik majiteľa: ľudia, vybavenie a dnešok. {@code advertCost}, {@code equipment} a ďalšie = cena toho, čo sa dá pridať (0 = už nič). */
    /** {@code flow} = dnes: tržba, tovar, mzdy, nájom a reklama; {@code left} = koľko ľudí odišlo pre cenu, prázdny pult a rad. */
    /** {@code mark} = známka audítora A–E (−1 žiadna), {@code weak} = čo firmu ťahá dole (AuditBook). */
    public record Panel(String id, String type, int workers, long wage, long usualWage, boolean accountant, long accountantWage, boolean terminal, long terminalCost, int advert,
                        int materials, int equipment, long equipmentCost, int way, int places, long branchCost, int serves, int quality, int others, int name, int nameOthers,
                        int came, int bought, long revenue, long profit, int posterDays, List<Long> flow, List<Integer> left,
                        int mark, long markDays, long auditFee, int weak, boolean house, long debt) { }
    /** Vec, ktorú podnik ešte neponúka; {@code gain} = odhad zisku za deň pri bežnej cene. */
    public record More(String item, long usual, long gain) { }
    /** Typ podniku na otvorenie: jedna cena a koľko hráč vloží ako imanie banky alebo fondov. */
    public record Open(String type, long price, long capital) { }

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

    /**
     * Podnik v impériu. {@code week} = zisk za týždeň, {@code director} prázdne = vedie ho majiteľ, {@code trouble} = kľúč pod
     * {@code realms_economy.empire.trouble.}, {@code wish} a {@code cost} = čo si riaditeľ vypýtal.
     */
    public record Realm(String id, String name, String type, long week, String director, int goal, String trouble, int wish, long cost) { }

    /** Majetok hráča: položky, súčet po dňoch (posledný je teraz), násobok zisku pri ocenení a miesto v meste (0 = ešte neznáme). */
    public static final class Wealth {
        public sk.realms.economy.power.Valuation.Sheet sheet;
        public int weeks;
        public List<Long> history = new ArrayList<>();
        public int place;
    }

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
        public Panel panel;
        public List<More> more = new ArrayList<>();
        public List<Open> open = new ArrayList<>();
        public sk.realms.economy.commerce.Evening.Card evening;
        public List<Realm> empire = new ArrayList<>();
        public Wealth wealth;
        public List<Integer> materialsBps = new ArrayList<>();
        public List<Long> advertCost = new ArrayList<>();

        public int feeBps;
        public int cityFeeBps;
        public long rent;
        public long storage;
        public boolean opened;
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
