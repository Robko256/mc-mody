package sk.realms.civilization.world;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.core.CivilizationState;

/** Uložené dáta civilizácie ({@code data/realms_civilization_civilization.dat}): osady a obyvatelia. */
public final class CivSavedData extends SavedData {
    public static final Codec<CivSavedData> CODEC = CivilizationState.CODEC.xmap(CivSavedData::new, CivSavedData::state);
    public static final SavedDataType<CivSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "civilization"), CivSavedData::new, CODEC);

    private final CivilizationState state;

    public CivSavedData() {
        this(new CivilizationState());
    }

    public CivSavedData(CivilizationState state) {
        this.state = state;
    }

    public CivilizationState state() {
        return state;
    }

    public static CivSavedData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }
}
