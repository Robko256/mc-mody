package sk.realms.governance.world;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.world.LongText;
import sk.realms.governance.RealmsGovernance;
import sk.realms.governance.core.Realm;

/** Uložené štáty ako JSON text. Nové polia dostanú predvolenú hodnotu; peniaze drží účtovná kniha Economy. */
public final class GovSavedData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<GovSavedData> CODEC = LongText.CODEC.xmap(s -> GSON.fromJson(s, Realm.class), GSON::toJson)
            .fieldOf("realm").codec().xmap(GovSavedData::new, GovSavedData::realm);
    public static final SavedDataType<GovSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(RealmsGovernance.MODID, "states"), GovSavedData::new, CODEC);

    private final Realm realm;

    public GovSavedData() { this(new Realm()); }

    public GovSavedData(Realm realm) { this.realm = realm == null ? new Realm() : realm; }

    public Realm realm() { return realm; }

    public static GovSavedData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
}
