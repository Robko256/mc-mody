package sk.realms.economy.world;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.power.PowerState;

/**
 * Uložené noviny, magnáti, postavenie a zásahy pečate ({@code data/realms_economy_power.dat}) ako JSON text. Peniaze tu nie
 * sú, tie drží účtovná kniha; nové polia dostanú predvolenú hodnotu.
 */
public final class PowerSavedData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<PowerState> STATE = LongText.CODEC.xmap(s -> GSON.fromJson(s, PowerState.class), GSON::toJson);
    public static final Codec<PowerSavedData> CODEC = STATE.fieldOf("state").codec().xmap(PowerSavedData::new, PowerSavedData::state);
    public static final SavedDataType<PowerSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "power"), PowerSavedData::new, CODEC);

    private final PowerState state;

    public PowerSavedData() {
        this(new PowerState());
        state.seed = new java.util.Random().nextLong();
    }

    public PowerSavedData(PowerState state) {
        this.state = state;
    }

    public PowerState state() { return state; }

    public static PowerSavedData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }
}
