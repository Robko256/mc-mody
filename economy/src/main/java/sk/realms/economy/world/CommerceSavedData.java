package sk.realms.economy.world;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.commerce.CommerceState;

/**
 * Uložené predajne, trhoviská, udalosti, dodávky vopred a zmluvné stoly ({@code data/realms_economy_commerce.dat}) ako JSON text. Peniaze tu nie
 * sú, tie drží účtovná kniha; nové polia dostanú predvolenú hodnotu.
 */
public final class CommerceSavedData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<CommerceState> STATE = LongText.CODEC.xmap(s -> GSON.fromJson(s, CommerceState.class), GSON::toJson);
    public static final Codec<CommerceSavedData> CODEC = STATE.fieldOf("state").codec().xmap(CommerceSavedData::new, CommerceSavedData::state);
    public static final SavedDataType<CommerceSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "commerce"), CommerceSavedData::new, CODEC);

    private final CommerceState state;

    public CommerceSavedData() {
        this(new CommerceState());
        state.seed = new java.util.Random().nextLong();
    }

    public CommerceSavedData(CommerceState state) {
        this.state = state;
    }

    public CommerceState state() { return state; }

    public static CommerceSavedData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }
}
