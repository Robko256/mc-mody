package sk.realms.economy.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.menu.StorageMenu;

/** Obsah regálov, sejfov a schránok v budovách a kódy zámkov. Kľúč je miesto bloku, pri schránke miesto budovy a hráč. */
public final class FittingData extends SavedData {
    /** Zámok s PIN kódom. Po troch zlých pokusoch pol minúty nič neprijme. */
    public static final class Lock {
        static final int TRIES = 3, WAIT_TICKS = 600;
        static final Codec<Lock> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.optionalFieldOf("owner", "").forGetter(l -> l.owner),
                Codec.STRING.optionalFieldOf("pin", "").forGetter(l -> l.pin)
        ).apply(i, Lock::new));

        String owner, pin;
        int tries;
        private long until;

        private Lock(String owner, String pin) {
            this.owner = owner;
            this.pin = pin;
        }

        /** Koľko sekúnd ešte zámok neprijíma kódy. */
        int wait(ServerLevel level) { return (int) Math.max(0, Math.min(WAIT_TICKS / 20, (until - level.getGameTime() + 19) / 20)); }

        /** Zlý kód; {@code true} = bol tretí v poradí a zámok sa zablokoval. */
        boolean wrong(ServerLevel level) {
            if (++tries < TRIES) return false;
            tries = 0;
            until = level.getGameTime() + WAIT_TICKS;
            return true;
        }
    }

    public static final Codec<FittingData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING, ItemStack.OPTIONAL_CODEC.listOf()).optionalFieldOf("boxes", Map.of()).forGetter(FittingData::saved),
            Codec.unboundedMap(Codec.STRING, Lock.CODEC).optionalFieldOf("locks", Map.of()).forGetter(d -> d.locks)
    ).apply(i, FittingData::new));
    public static final SavedDataType<FittingData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "fittings"), FittingData::new, CODEC);

    private final Map<String, SimpleContainer> boxes = new HashMap<>();
    private final Map<String, Lock> locks = new HashMap<>();

    public FittingData() {
    }

    private FittingData(Map<String, List<ItemStack>> boxes, Map<String, Lock> locks) {
        boxes.forEach((key, items) -> {
            SimpleContainer c = box(key);
            for (int k = 0; k < items.size() && k < StorageMenu.SIZE; k++) c.getItems().set(k, items.get(k));
        });
        this.locks.putAll(locks);
    }

    public static FittingData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }

    public boolean has(String key) { return boxes.containsKey(key); }

    public SimpleContainer box(String key) {
        return boxes.computeIfAbsent(key, k -> new SimpleContainer(StorageMenu.SIZE) {
            @Override
            public void setChanged() {
                super.setChanged();
                setDirty();
            }
        });
    }

    /** Vyberie skriňu zo záznamu; volajúci musí obsah vydať. */
    @Nullable SimpleContainer take(String key) {
        SimpleContainer c = boxes.remove(key);
        if (c != null) setDirty();
        return c;
    }

    List<String> keys(String prefix) { return boxes.keySet().stream().filter(k -> k.startsWith(prefix)).toList(); }

    public Lock lock(String key) { return locks.computeIfAbsent(key, k -> new Lock("", "")); }

    void unlock(String key) { if (locks.remove(key) != null) setDirty(); }

    /** Prázdne regály a zámky bez kódu sa neukladajú; prenajatá schránka ostáva aj prázdna. */
    private Map<String, List<ItemStack>> saved() {
        locks.values().removeIf(l -> l.pin.isEmpty() && l.owner.isEmpty() && l.tries == 0 && l.until == 0);
        Map<String, List<ItemStack>> out = new HashMap<>();
        boxes.forEach((key, c) -> {
            if (!c.isEmpty() || key.startsWith("box|")) out.put(key, new ArrayList<>(c.getItems()));
        });
        return out;
    }
}
