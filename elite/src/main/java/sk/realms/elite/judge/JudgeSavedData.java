package sk.realms.elite.judge;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.world.LongText;
import sk.realms.elite.RealmsElite;

/** Uložený Sudca: záznam ako JSON text. */
public final class JudgeSavedData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<JudgeSavedData> CODEC = RecordCodecBuilder.create(i -> i.group(
            LongText.CODEC.xmap(s -> GSON.fromJson(s, Judge.class), GSON::toJson).fieldOf("judge").forGetter(d -> d.judge)
    ).apply(i, JudgeSavedData::new));
    public static final SavedDataType<JudgeSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(RealmsElite.MODID, "judge"), JudgeSavedData::new, CODEC);

    private final Judge judge;

    public JudgeSavedData() { this(new Judge()); }

    private JudgeSavedData(Judge judge) { this.judge = judge == null ? new Judge() : judge.sane(); }

    public Judge judge() { return judge; }

    public static JudgeSavedData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
}
