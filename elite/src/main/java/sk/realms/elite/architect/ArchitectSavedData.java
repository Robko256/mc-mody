package sk.realms.elite.architect;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.world.LongText;
import sk.realms.elite.RealmsElite;

/** Uložený Architekt mysle: záznam ako JSON text. */
public final class ArchitectSavedData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<ArchitectSavedData> CODEC = RecordCodecBuilder.create(i -> i.group(
            LongText.CODEC.xmap(s -> GSON.fromJson(s, Architect.class), GSON::toJson).fieldOf("architect").forGetter(d -> d.architect)
    ).apply(i, ArchitectSavedData::new));
    public static final SavedDataType<ArchitectSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(RealmsElite.MODID, "architect"), ArchitectSavedData::new, CODEC);

    private final Architect architect;

    public ArchitectSavedData() { this(new Architect()); }

    private ArchitectSavedData(Architect architect) { this.architect = architect == null ? new Architect() : architect.sane(); }

    public Architect architect() { return architect; }

    public static ArchitectSavedData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
}
