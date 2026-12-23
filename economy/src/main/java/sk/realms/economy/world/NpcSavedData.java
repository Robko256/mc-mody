package sk.realms.economy.world;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.config.NpcConfig;
import sk.realms.economy.npc.NpcState;

/**
 * Uložená NPC ekonomika ({@code data/realms_economy_npc.dat}). Oddelená od účtovnej knihy, lebo nedrží peniaze –
 * len domácnosti, podiely bánk, firmy a štatistiku. Peniaze NPC sú účty v {@link EconomySavedData}.
 */
public final class NpcSavedData extends SavedData {
    public static final Codec<NpcSavedData> CODEC = NpcCodecs.STATE.xmap(NpcSavedData::new, NpcSavedData::state);
    public static final SavedDataType<NpcSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "npc"), NpcSavedData::new, CODEC);

    private final NpcState state;

    public NpcSavedData() {
        this(NpcState.fresh(NpcConfig.rules()));
    }

    public NpcSavedData(NpcState state) {
        this.state = state;
    }

    public NpcState state() { return state; }

    public static NpcSavedData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }
}
