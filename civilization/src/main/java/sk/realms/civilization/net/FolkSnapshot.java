package sk.realms.civilization.net;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.civilization.RealmsCivilization;

/** Server → klient: kto si hráča pamätá, čo sa v meste hovorí a čím ľudia žijú (JSON). Tajomstvá ľudí sa sem nedostanú. */
public record FolkSnapshot(int containerId, View view) implements CustomPacketPayload {
    private static final Gson GSON = new Gson();
    private static final int MAX = 1 << 18;

    /**
     * Človek, ktorý hráča pozná. {@code why} = kľúč spomienky a {@code ago} pred koľkými dňami, {@code heard} = čo o hráčovi počul (veta),
     * {@code from} od koho; {@code feels} = najsilnejší pocit z hráča; {@code back} = vracia sa za ním ({@code foe} so zlým); {@code card} = kartu možno otvoriť.
     */
    public record Known(String id, String name, String role, String place, int trust, int affection, String why, long ago, String heard, String from, String feels, String back, boolean card) {
    }

    /** Reč, ktorá sa šíri: veta v podobe, v akej ju väčšina pozná, koľko ľudí ju pozná, najvyšší stupeň zveličenia a či je o hráčovi. */
    public record Talk(String text, String about, int known, int stage, long ago, boolean mine, boolean good, String id, boolean card) {
    }

    /** Život človeka: cieľ (prázdny = hráčovi ho neprezradil) a posledné udalosti. */
    public record Life(String id, String name, String role, String goal, int percent, List<String> steps, boolean card) {
    }

    public static final class View {
        public int known, trust;
        /** V cudzích podnikoch ho neobslúžia. */
        public boolean shunned;
        public List<Known> people = new ArrayList<>();
        public List<Talk> talks = new ArrayList<>();
        public List<Life> lives = new ArrayList<>();
    }

    public static final Type<FolkSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "folk"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FolkSnapshot> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> {
                buf.writeVarInt(s.containerId);
                buf.writeUtf(GSON.toJson(s.view), MAX);
            },
            buf -> new FolkSnapshot(buf.readVarInt(), GSON.fromJson(buf.readUtf(MAX), View.class)));

    @Override
    public Type<FolkSnapshot> type() { return TYPE; }
}
