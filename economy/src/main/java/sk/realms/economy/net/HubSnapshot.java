package sk.realms.economy.net;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Server → klient: firmy hráča a okná, ktoré si môže otvoriť odkiaľkoľvek (JSON). */
public record HubSnapshot(int containerId, View view) implements CustomPacketPayload {
    private static final Gson GSON = new Gson();
    private static final int MAX = 1 << 18;

    /** Odkaz na okno: {@code target} = {@link sk.realms.economy.world.HubService.Target}. */
    public record Link(int target, String id) { }

    /** {@code alert} = čo vo firme horí (kľúč pod {@code realms_economy.hub.alert.}), {@code venue} = stavba, v ktorej sídli; prázdne = nič. */
    public record Firm(String id, String name, String type, long balance, List<Link> links, String alert, String venue, boolean builds) { }

    /** {@code note} = meno banky a podobne; {@code open} = či sa dá otvoriť hneď. */
    public record Service(int target, String id, String note, boolean open) { }

    /** Cesta sprievodcu: koľko je hotové a ktorý krok je na rade ({@code step} prázdne = hotová). {@code open} = krok má okno. {@code locked} = hra by ju ešte nenavrhla, hráč si ju zvoliť smie. */
    public record Path(String key, int done, int all, boolean locked, String step, boolean open, List<Step> steps) { }

    /** {@code state} podľa {@link sk.realms.economy.guide.Guide}. */
    public record Step(String key, int state, boolean open) { }

    /**
     * Rad hodnôt pre stranu Trh, najstaršia prvá. {@code group} a {@code unit} podľa {@link sk.realms.economy.world.MarketTrend};
     * {@code name} = kľúč pod {@code realms_economy.hub.trend.}, id predmetu, meno firmy alebo „kľúč druhu fondu|firma“.
     */
    public record Series(String group, String name, int unit, List<Long> values) { }

    public static final class View {
        public List<Series> market = new ArrayList<>();
        public List<Path> paths = new ArrayList<>();
        public List<Service> extras = new ArrayList<>();
        /** Cesta, ktorej krok je práve na obrazovke, a cesta, ktorú si hráč zvolil sám (prázdne = vyberá hra). */
        public String tracked = "", chosen = "";
        public boolean hud = true;
        /** Živé poznámky dlaždíc: id dlaždice → „kľúč prekladu|doplnok“; „-“ dlaždicu skryje. */
        public java.util.Map<String, String> notes = new java.util.HashMap<>();
        /** Dlaždice, ktoré si hráč pripol. */
        public List<String> pins = new ArrayList<>();
        public long today;
        public long balance;
        public List<Firm> firms = new ArrayList<>();
        public List<Service> services = new ArrayList<>();
        /** Rady pre každý podnik, rovnaké ako v pečati. */
        public List<PowerSnapshot.Desk> desks = new ArrayList<>();
        public String message = "";
        public long messageAmount;
        public boolean messageOk;
    }

    public static final Type<HubSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "hub_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HubSnapshot> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeVarInt(s.containerId);
                buf.writeUtf(GSON.toJson(s.view), MAX);
            },
            buf -> new HubSnapshot(buf.readVarInt(), GSON.fromJson(buf.readUtf(MAX), View.class)));

    @Override
    public Type<HubSnapshot> type() { return TYPE; }
}
