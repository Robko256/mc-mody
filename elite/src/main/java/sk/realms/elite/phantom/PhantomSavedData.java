package sk.realms.elite.phantom;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.world.LongText;
import sk.realms.elite.RealmsElite;

/** Uložený Phantomzionista: záznam ako JSON text. */
public final class PhantomSavedData extends SavedData {
    private static final Gson GSON = new Gson();
    public static final Codec<PhantomSavedData> CODEC = RecordCodecBuilder.create(i -> i.group(
            LongText.CODEC.xmap(s -> GSON.fromJson(s, Phantom.class), GSON::toJson).fieldOf("phantom").forGetter(d -> d.phantom)
    ).apply(i, PhantomSavedData::new));
    public static final SavedDataType<PhantomSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(RealmsElite.MODID, "phantom"), PhantomSavedData::new, CODEC);

    private final Phantom phantom;

    public PhantomSavedData() { this(new Phantom()); }

    private PhantomSavedData(Phantom phantom) { this.phantom = phantom == null ? new Phantom() : phantom.sane(); }

    public Phantom phantom() { return phantom; }

    public static PhantomSavedData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
}
