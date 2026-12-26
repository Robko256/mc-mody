package sk.realms.civilization.world;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.core.Law;
import sk.realms.economy.world.LongText;

/** Uložené prípady stráže. Kto práve beží za strážou, sa neukladá. */
public final class LawData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<LawData> CODEC = LongText.CODEC.xmap(s -> GSON.fromJson(s, Law.Book.class), GSON::toJson).fieldOf("law").codec().xmap(LawData::new, d -> d.book);
    public static final SavedDataType<LawData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "law"), LawData::new, CODEC);

    public final Law.Book book;

    public LawData() { this(new Law.Book()); }

    private LawData(Law.Book book) { this.book = book == null ? new Law.Book() : book; }

    public static LawData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
}
