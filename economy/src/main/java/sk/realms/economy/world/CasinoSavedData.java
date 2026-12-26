package sk.realms.economy.world;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.casino.CasinoState;

/**
 * Uložené kasíno zakladateľa ({@code data/realms_economy_casino.dat}) ako JSON text. Peniaze tu nie sú, tie drží účtovná kniha;
 * nové polia dostanú predvolenú hodnotu.
 */
public final class CasinoSavedData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<CasinoState> STATE = LongText.CODEC.xmap(s -> GSON.fromJson(s, CasinoState.class), GSON::toJson);
    public static final Codec<CasinoSavedData> CODEC = STATE.fieldOf("state").codec().xmap(CasinoSavedData::new, CasinoSavedData::state);
    public static final SavedDataType<CasinoSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "casino"), CasinoSavedData::new, CODEC);

    private final CasinoState state;

    public CasinoSavedData() {
        this(new CasinoState());
        state.seed = new java.util.Random().nextLong();
    }

    public CasinoSavedData(CasinoState state) {
        this.state = state;
    }

    public CasinoState state() { return state; }

    public static CasinoSavedData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }
}
