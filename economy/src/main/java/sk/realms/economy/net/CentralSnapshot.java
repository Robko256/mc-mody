package sk.realms.economy.net;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Appka centrálnej banky (docs/economy/60): sadzba slovom a štyri služby. Klient len zobrazuje, čo poslal server. */
public record CentralSnapshot(int containerId, View view) implements CustomPacketPayload {
    private static final Gson GSON = new Gson();

    /** Surovina na výkup: cena ďalšieho kusa, koľko ešte tento týždeň zoberú, koľko má hráč pri sebe a koľko by zaň dostal. */
    public record Bought(String item, long price, int left, int have, long all) {
    }

    public static final class View {
        public long balance;
        public int rateBps;
        /** 0 lacné, 1 bežné, 2 drahé peniaze. */
        public int mood;
        /** Kam sadzba podľa cien od posledného rozhodnutia smeruje: −1, 0, 1. */
        public int next;
        public int days;
        public List<Bought> bought = new ArrayList<>();
        public boolean box;
        public long boxFee;
        /** Názov banky hráča, prázdny = žiadnu nemá; {@code help} = koľko jej dnes požičajú, {@code owed} = koľko už dlhuje. */
        public String bank = "";
        public long help, owed;
        public String message = "";
        public long amount;
        public boolean ok;
    }

    public static final Type<CentralSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "central_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CentralSnapshot> STREAM_CODEC = StreamCodec.of(
            (b, s) -> {
                b.writeVarInt(s.containerId);
                b.writeUtf(GSON.toJson(s.view));
            },
            b -> new CentralSnapshot(b.readVarInt(), GSON.fromJson(b.readUtf(), View.class)));

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
