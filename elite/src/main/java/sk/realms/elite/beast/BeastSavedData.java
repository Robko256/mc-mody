package sk.realms.elite.beast;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.world.LongText;
import sk.realms.elite.RealmsElite;

/** Uložený Vládca svorky: záznam ako JSON text. */
public final class BeastSavedData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<BeastSavedData> CODEC = RecordCodecBuilder.create(i -> i.group(
            LongText.CODEC.xmap(s -> GSON.fromJson(s, Beastlord.class), GSON::toJson).fieldOf("beastlord").forGetter(d -> d.beastlord)
    ).apply(i, BeastSavedData::new));
    public static final SavedDataType<BeastSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(RealmsElite.MODID, "beastlord"), BeastSavedData::new, CODEC);

    private final Beastlord beastlord;

    public BeastSavedData() { this(new Beastlord()); }

    private BeastSavedData(Beastlord beastlord) { this.beastlord = beastlord == null ? new Beastlord() : beastlord.sane(); }

    public Beastlord beastlord() { return beastlord; }

    public static BeastSavedData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
}
