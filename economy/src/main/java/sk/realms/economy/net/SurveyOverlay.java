package sk.realms.economy.net;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Server → klient: čo má hráč so zápisníkom vidieť na stavbe (časti domu, riziká a rozpísaný roh). Posiela sa len pri zmene. */
public record SurveyOverlay(Data data) implements CustomPacketPayload {
    private static final Gson GSON = new Gson();
    private static final int MAX = 1 << 17;

    /** Druhy: 0 časť domu, 1 drevená strecha, 2 tma, 3 láva, 4 voda. */
    public static final int PART = 0, WOOD = 1, DARK = 2, LAVA = 3, WATER = 4;

    public record Box(int x, int y, int z, int sx, int sy, int sz) { }

    /** {@code number}: pri časti jej hodnota v eurách, pri riziku prirážka mestskej poisťovne v %. */
    public record Mark(int kind, int index, long number, List<Box> boxes) { }

    public static final class Data {
        public String dim = "";
        public List<Mark> marks = new ArrayList<>();
        /** Prvý klik obhliadky; druhý roh ukazuje klient tam, kam sa hráč pozerá. */
        public Box corner;
    }

    public static final Type<SurveyOverlay> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "survey_overlay"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SurveyOverlay> STREAM_CODEC = StreamCodec.of(
            (buf, s) -> buf.writeUtf(GSON.toJson(s.data), MAX), buf -> new SurveyOverlay(GSON.fromJson(buf.readUtf(MAX), Data.class)));

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
