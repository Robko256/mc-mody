package sk.realms.elite.necro;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.world.LongText;
import sk.realms.elite.RealmsElite;

/** Uložený Nekromant: záznam ako JSON text a výzbroj vojakov v zálohe ako skutočné predmety. */
public final class NecroSavedData extends SavedData {
    private static final Gson GSON = new Gson();
    private static final Codec<Map<EquipmentSlot, ItemStack>> GEAR = Codec.unboundedMap(EquipmentSlot.CODEC, ItemStack.CODEC);
    public static final Codec<NecroSavedData> CODEC = RecordCodecBuilder.create(i -> i.group(
            LongText.CODEC.xmap(s -> GSON.fromJson(s, Necro.class), GSON::toJson).fieldOf("necromancer").forGetter(d -> d.necro),
            Codec.unboundedMap(Codec.STRING, GEAR).optionalFieldOf("gear", Map.of()).forGetter(d -> d.gear)
    ).apply(i, NecroSavedData::new));
    public static final SavedDataType<NecroSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(RealmsElite.MODID, "necromancer"), NecroSavedData::new, CODEC);

    private final Necro necro;
    private final Map<String, Map<EquipmentSlot, ItemStack>> gear = new HashMap<>();

    public NecroSavedData() { this(new Necro(), Map.of()); }

    private NecroSavedData(Necro necro, Map<String, Map<EquipmentSlot, ItemStack>> saved) {
        this.necro = necro == null ? new Necro() : necro.sane();
        saved.forEach((k, v) -> gear.put(k, new EnumMap<>(v)));
    }

    public Necro necro() { return necro; }

    /** Vyberie výzbroj vojaka zo zálohy; odteraz je len na jeho tele. */
    public Map<EquipmentSlot, ItemStack> takeGear(int unit) {
        Map<EquipmentSlot, ItemStack> g = gear.remove(Integer.toString(unit));
        setDirty();
        return g == null ? Map.of() : g;
    }

    public void putGear(int unit, Map<EquipmentSlot, ItemStack> worn) {
        if (worn.isEmpty()) gear.remove(Integer.toString(unit));
        else gear.put(Integer.toString(unit), new EnumMap<>(worn));
        setDirty();
    }

    public static NecroSavedData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
}
