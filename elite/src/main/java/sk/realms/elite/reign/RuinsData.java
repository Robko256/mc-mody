package sk.realms.elite.reign;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;

/** Pamäť zničených blokov ({@link Ruins}): svet, miesto, pôvodný blok aj s obsahom a kto ho zničil. */
public final class RuinsData extends SavedData {
    /** Ochrana veľkosti uloženia; čo je nad ňou, sa ničí obyčajne a padá ako predmety. */
    public static final int LIMIT = 60_000;

    public static final class Entry {
        public final BlockState state;
        /** Obsah bloku (truhlica, bankomat, obchod), inak {@code null}. */
        public final @Nullable CompoundTag nbt;
        /** Číslo služobníka, ktorý blok zničil. */
        public final int by;
        /** Obnova je už rozhodnutá, čaká len na načítané okolie. */
        public boolean mending;

        public Entry(BlockState state, @Nullable CompoundTag nbt, int by, boolean mending) {
            this.state = state;
            this.nbt = nbt;
            this.by = by;
            this.mending = mending;
        }
    }

    // Neznámy blok (odinštalovaný mod) nesmie pokaziť zvyšok pamäti.
    private record Pack(String level, List<BlockState> palette, List<Long> at, List<Integer> state, List<Integer> by, Map<String, CompoundTag> nbt) {
        static final Codec<Pack> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("level").forGetter(Pack::level),
                BlockState.CODEC.orElse(Blocks.AIR.defaultBlockState()).listOf().fieldOf("palette").forGetter(Pack::palette),
                Codec.LONG_STREAM.xmap(s -> s.boxed().toList(), l -> l.stream().mapToLong(Long::longValue)).fieldOf("at").forGetter(Pack::at),
                Codec.INT_STREAM.xmap(s -> s.boxed().toList(), l -> l.stream().mapToInt(Integer::intValue)).fieldOf("state").forGetter(Pack::state),
                Codec.INT_STREAM.xmap(s -> s.boxed().toList(), l -> l.stream().mapToInt(Integer::intValue)).fieldOf("by").forGetter(Pack::by),
                Codec.unboundedMap(Codec.STRING, CompoundTag.CODEC).fieldOf("nbt").forGetter(Pack::nbt)).apply(i, Pack::new));
    }

    public static final Codec<RuinsData> CODEC = Pack.CODEC.listOf().fieldOf("ruins").codec().xmap(RuinsData::new, RuinsData::pack);
    public static final SavedDataType<RuinsData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "ruins"), RuinsData::new, CODEC);

    public final Map<String, Map<BlockPos, Entry>> levels = new HashMap<>();
    /** Rozpracovaná obnova, neukladá sa: čo ešte dať na miesto a čo už stojí a treba spojiť so susedmi. */
    final Map<String, List<BlockPos>> queue = new HashMap<>(), placed = new HashMap<>();

    public RuinsData() { }

    private RuinsData(List<Pack> packs) {
        for (Pack p : packs) {
            Map<BlockPos, Entry> all = levels.computeIfAbsent(p.level, k -> new LinkedHashMap<>());
            for (int i = 0; i < p.at.size() && i < p.state.size() && i < p.by.size(); i++) {
                int s = p.state.get(i), by = p.by.get(i);
                BlockState state = s >= 0 && s < p.palette.size() ? p.palette.get(s) : Blocks.AIR.defaultBlockState();
                if (!state.isAir()) all.put(BlockPos.of(p.at.get(i)), new Entry(state, p.nbt.get(Integer.toString(i)), Math.abs(by), by < 0));
            }
        }
    }

    private List<Pack> pack() {
        List<Pack> out = new ArrayList<>();
        levels.forEach((level, all) -> {
            if (all.isEmpty()) return;
            Map<BlockState, Integer> palette = new LinkedHashMap<>();
            Map<String, CompoundTag> nbt = new HashMap<>();
            Long[] at = new Long[all.size()];
            Integer[] state = new Integer[at.length], by = new Integer[at.length];
            int i = 0;
            for (var e : all.entrySet()) {
                Entry x = e.getValue();
                at[i] = e.getKey().asLong();
                Integer n = palette.putIfAbsent(x.state, palette.size());
                state[i] = n == null ? palette.size() - 1 : n;
                by[i] = x.mending ? -x.by : x.by;
                if (x.nbt != null) nbt.put(Integer.toString(i), x.nbt);
                i++;
            }
            out.add(new Pack(level, List.copyOf(palette.keySet()), Arrays.asList(at), Arrays.asList(state), Arrays.asList(by), nbt));
        });
        return out;
    }

    public int size() {
        int n = 0;
        for (var m : levels.values()) n += m.size();
        return n;
    }

    public static RuinsData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
}
