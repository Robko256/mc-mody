package sk.realms.economy.mind;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.world.LongText;

/** Uložené mysle podľa ID človeka. Kto nič neprežil, v nich nie je; jeho povahu určuje ID. */
public final class MindData extends SavedData {
    /** Koreň JSON; nové polia dostanú predvolenú hodnotu. */
    public static final class Book {
        public Map<String, Mind> minds = new HashMap<>();
        public long pruned = -1;
        /** Hráči, ktorí sa už s niekým porozprávali (krok sprievodcu), mešťania, ktorí sú dnes bez práce, a tí, čo naposledy žili, a zabití, na ktorých mieste ešte nikto nevyrástol. */
        public Set<String> talkers = new HashSet<>(), jobless = new HashSet<>(), living = new HashSet<>(), dead = new HashSet<>();
    }

    private static final Gson GSON = new Gson();
    public static final Codec<MindData> CODEC = LongText.CODEC.xmap(s -> GSON.fromJson(s, Book.class), GSON::toJson).fieldOf("minds").codec().xmap(MindData::new, d -> d.book);
    public static final SavedDataType<MindData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "minds"), MindData::new, CODEC);

    final Book book;

    public MindData() { this(new Book()); }

    private MindData(Book book) { this.book = book == null ? new Book() : book; }

    /** Myseľ na čítanie, alebo {@code null}. */
    public @org.jspecify.annotations.Nullable Mind mind(java.util.UUID id) { return book.minds.get(id.toString()); }

    public static MindData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
}
