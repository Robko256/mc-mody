package sk.realms.civilization.world;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.core.Tale;
import sk.realms.economy.world.LongText;

/** Uložené príbehy ({@link Tale}). */
public final class TaleData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<TaleData> CODEC = LongText.CODEC.xmap(s -> GSON.fromJson(s, Tale.Book.class), GSON::toJson).fieldOf("tales").codec().xmap(TaleData::new, d -> d.book);
    public static final SavedDataType<TaleData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "tales"), TaleData::new, CODEC);

    public final Tale.Book book;

    public TaleData() { this(new Tale.Book()); }

    private TaleData(Tale.Book book) { this.book = book == null ? new Tale.Book() : book; }

    public static TaleData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
}
