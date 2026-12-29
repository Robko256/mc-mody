package sk.realms.elite.supreme;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.world.LongText;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.core.Supreme;

/** Uložený Supreme ako JSON text; nové polia dostanú predvolenú hodnotu. */
public final class SupremeSavedData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<SupremeSavedData> CODEC = LongText.CODEC.xmap(s -> GSON.fromJson(s, Supreme.class), GSON::toJson).fieldOf("supreme").codec().xmap(SupremeSavedData::new, d -> d.supreme);
    public static final SavedDataType<SupremeSavedData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "supreme"), SupremeSavedData::new, CODEC);
    public Supreme supreme;

    public SupremeSavedData() { this(new Supreme()); }

    public SupremeSavedData(Supreme supreme) { this.supreme = supreme == null ? new Supreme() : supreme.sane(); }

    public static SupremeSavedData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
}
