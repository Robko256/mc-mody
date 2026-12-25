package sk.realms.elite.dimen;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.world.LongText;
import sk.realms.elite.RealmsElite;

/** Uložený Dimenzionista: záznam ako JSON text. */
public final class DimenSavedData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<DimenSavedData> CODEC = RecordCodecBuilder.create(i -> i.group(
            LongText.CODEC.xmap(s -> GSON.fromJson(s, Dimen.class), GSON::toJson).fieldOf("dimensionist").forGetter(d -> d.dimen)
    ).apply(i, DimenSavedData::new));
    public static final SavedDataType<DimenSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(RealmsElite.MODID, "dimensionist"), DimenSavedData::new, CODEC);

    private final Dimen dimen;

    public DimenSavedData() { this(new Dimen()); }

    private DimenSavedData(Dimen dimen) { this.dimen = dimen == null ? new Dimen() : dimen.sane(); }

    public Dimen dimen() { return dimen; }

    public static DimenSavedData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
}
