package sk.realms.economy.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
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
                Codec.STRING.optionalFieldOf("pin", "").forGetter(l -> l.pin),
                VenueData.Access.CODEC.optionalFieldOf("rule").forGetter(l -> Optional.of(l.rule)),
                Codec.BOOL.optionalFieldOf("door", false).forGetter(l -> l.door),
                Codec.BOOL.optionalFieldOf("sensor", true).forGetter(l -> l.sensor),
                Codec.INT.optionalFieldOf("close", 10).forGetter(l -> l.close),
                Codec.INT.optionalFieldOf("cells", 0).forGetter(l -> l.cells),
                BoundingBox.CODEC.optionalFieldOf("room").forGetter(l -> Optional.ofNullable(l.room))
        ).apply(i, (owner, pin, rule, door, sensor, close, cells, room) -> {
            Lock l = new Lock(owner, pin, rule.orElseGet(Lock::rule));
            l.door = door;
            l.sensor = sensor;
            l.close = close;
            l.cells = cells;
            l.room = room.orElse(null);
            return l;
        }));

        /** Zámok bez vlastného nastavenia prijíma kód stále. */
        private static VenueData.Access rule() {
            VenueData.Access a = new VenueData.Access();
            a.hours = VenueData.Access.ALWAYS;
            return a;
        }

        String owner, pin;
        /** Koho pustí okrem majiteľa, kedy prijíma kód, alarm a záznam. */
        final VenueData.Access rule;
        /** Trezorové dvere: senzor pohybu, o koľko sekúnd sa zavrú, veľkosť a obal uzavretej miestnosti aj so stenami. */
        boolean door, sensor = true;
        int close = 10, cells;
        @Nullable BoundingBox room;
        int tries;
        private long until;

        private Lock(String owner, String pin, VenueData.Access rule) {
            this.rule = rule;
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

    public Lock lock(String key) { return locks.computeIfAbsent(key, k -> new Lock("", "", Lock.rule())); }

    Map<String, Lock> locks() { return locks; }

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
