package sk.realms.religion.core;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.world.LongText;
import sk.realms.religion.RealmsReligion;

/** Uložený kult zakladateľa ako JSON text; kulty ďalších bohov pribudnú ako ďalšie polia. */
public final class CultData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<CultData> CODEC = RecordCodecBuilder.create(i -> i.group(
            LongText.CODEC.xmap(s -> GSON.fromJson(s, Cult.class), GSON::toJson).fieldOf("founder").forGetter(d -> d.cult)
    ).apply(i, CultData::new));
    public static final SavedDataType<CultData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(RealmsReligion.MODID, "cult"), CultData::new, CODEC);

    private Cult cult;

    public CultData() { this(new Cult()); }

    private CultData(Cult cult) { this.cult = cult == null ? new Cult() : cult.sane(); }

    public Cult cult() { return cult; }

    /** Začne odznova (testy). */
    public void reset() {
        cult = new Cult();
        setDirty();
    }

    public static CultData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
}
