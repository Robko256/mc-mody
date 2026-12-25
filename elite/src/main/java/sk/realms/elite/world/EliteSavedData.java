package sk.realms.elite.world;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.world.LongText;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.core.Order;

/** Uložená Elita ako JSON text; nové polia dostanú predvolenú hodnotu. */
public final class EliteSavedData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<EliteSavedData> CODEC = LongText.CODEC.xmap(s -> GSON.fromJson(s, Order.class), GSON::toJson)
            .fieldOf("order").codec().xmap(EliteSavedData::new, EliteSavedData::order);
    public static final SavedDataType<EliteSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(RealmsElite.MODID, "order"), EliteSavedData::new, CODEC);
    private final Order order;

    public EliteSavedData() { this(new Order()); }

    public EliteSavedData(Order order) { this.order = order == null ? new Order() : order.sane(); }

    public Order order() { return order; }

    public static EliteSavedData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
}
