package sk.realms.economy.world;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.capital.CapitalState;

/**
 * Uložené veľké fondy, dlhopisy, pôžičky, exekúcie, audity a stopy ({@code data/realms_economy_capital.dat}) ako JSON text. Peniaze tu nie
 * sú, tie drží účtovná kniha; nové polia dostanú predvolenú hodnotu.
 */
public final class CapitalSavedData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<CapitalState> STATE = LongText.CODEC.xmap(s -> GSON.fromJson(s, CapitalState.class), GSON::toJson);
    public static final Codec<CapitalSavedData> CODEC = STATE.fieldOf("state").codec().xmap(CapitalSavedData::new, CapitalSavedData::state);
    public static final SavedDataType<CapitalSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "capital"), CapitalSavedData::new, CODEC);

    private final CapitalState state;

    public CapitalSavedData() {
        this(new CapitalState());
        state.seed = new java.util.Random().nextLong();
    }

    public CapitalSavedData(CapitalState state) {
        this.state = state;
    }

    public CapitalState state() { return state; }

    public static CapitalSavedData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }
}
