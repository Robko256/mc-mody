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

/** Uložená katolícka cirkev ako JSON text. */
public final class ChurchData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<ChurchData> CODEC = RecordCodecBuilder.create(i -> i.group(
            LongText.CODEC.xmap(s -> GSON.fromJson(s, Church.class).sane(), GSON::toJson).fieldOf("church").forGetter(d -> d.church)
    ).apply(i, ChurchData::new));
    public static final SavedDataType<ChurchData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(RealmsReligion.MODID, "church"), ChurchData::new, CODEC);

    public Church church;

    public ChurchData() { this(new Church()); }

    private ChurchData(Church church) { this.church = church; }

    public static ChurchData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
}
