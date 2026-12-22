package sk.realms.economy.world;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.finance.FinanceState;

/**
 * Uložené úvery, poistky, holdingy a zásielky ({@code data/realms_economy_finance.dat}) ako JSON text. Peniaze tu nie
 * sú, tie drží účtovná kniha; nové polia dostanú predvolenú hodnotu.
 */
public final class FinanceSavedData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<FinanceState> STATE = LongText.CODEC.xmap(s -> GSON.fromJson(s, FinanceState.class), GSON::toJson);
    public static final Codec<FinanceSavedData> CODEC = STATE.fieldOf("state").codec().xmap(FinanceSavedData::new, FinanceSavedData::state);
    public static final SavedDataType<FinanceSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "finance"), FinanceSavedData::new, CODEC);

    private final FinanceState state;

    public FinanceSavedData() {
        this(new FinanceState());
        state.seed = new java.util.Random().nextLong();
    }

    public FinanceSavedData(FinanceState state) {
        this.state = state;
    }

    public FinanceState state() { return state; }

    public static FinanceSavedData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }
}
