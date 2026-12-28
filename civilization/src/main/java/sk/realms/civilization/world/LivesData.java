package sk.realms.civilization.world;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.core.Fate;
import sk.realms.economy.world.LongText;

/** Uložené životy obyvateľov ({@link Fate}). */
public final class LivesData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<LivesData> CODEC = LongText.CODEC.xmap(s -> GSON.fromJson(s, Fate.Book.class), GSON::toJson).fieldOf("lives").codec().xmap(LivesData::new, d -> d.book);
    public static final SavedDataType<LivesData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "lives"), LivesData::new, CODEC);

    public final Fate.Book book;

    public LivesData() { this(new Fate.Book()); }

    private LivesData(Fate.Book book) { this.book = book == null ? new Fate.Book() : book; }

    public static LivesData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
}
