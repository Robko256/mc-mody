package sk.realms.economy.world;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.invest.InvestMarket;

/**
 * Uložená burza a fondy ({@code data/realms_economy_invest.dat}). Peniaze tu nie sú, tie drží účtovná kniha;
 * akcie NPC firiem sú podiely vlastníkov v {@link NpcSavedData}. Stav sa ukladá ako JSON text, nové polia dostanú
 * predvolenú hodnotu.
 */
public final class InvestSavedData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<InvestMarket> STATE = LongText.CODEC.xmap(s -> GSON.fromJson(s, InvestMarket.class), GSON::toJson);
    public static final Codec<InvestSavedData> CODEC = STATE.fieldOf("state").codec().xmap(InvestSavedData::new, InvestSavedData::state);
    public static final SavedDataType<InvestSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "invest"), InvestSavedData::new, CODEC);

    private final InvestMarket state;

    public InvestSavedData() {
        this(new InvestMarket());
        state.seed = new java.util.Random().nextLong();
    }

    public InvestSavedData(InvestMarket state) {
        this.state = state;
    }

    public InvestMarket state() { return state; }

    public static InvestSavedData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }
}
