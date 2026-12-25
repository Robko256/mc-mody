package sk.realms.elite.reign;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.world.LongText;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.core.Reign;

/** Uložená Autorita a Esencia ako JSON text; nové polia dostanú predvolenú hodnotu. */
public final class ReignSavedData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<ReignSavedData> CODEC = LongText.CODEC.xmap(s -> GSON.fromJson(s, Reign.class), GSON::toJson).fieldOf("reign").codec().xmap(ReignSavedData::new, d -> d.reign);
    public static final SavedDataType<ReignSavedData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "reign"), ReignSavedData::new, CODEC);
    public final Reign reign;

    public ReignSavedData() { this(new Reign()); }

    public ReignSavedData(Reign reign) { this.reign = reign == null ? new Reign() : reign.sane(); }

    public static ReignSavedData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
}
