package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Hradby: obdĺžnik s bránami a vežami. Výšky terénu po obvode sa zapíšu pri zadaní, aby sa tvar hradby počas stavby
 * nemenil; z nich sa vždy vypočítajú tie isté bloky.
 */
public final class Wall {
    /** Koľko blokov dnu od obvodu patrí hradbe (múr, ochodza, veže). */
    public static final int BAND = 2, MIN = 20;

    public static final Codec<Wall> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("x0").forGetter(w -> w.x0),
            Codec.INT.fieldOf("z0").forGetter(w -> w.z0),
            Codec.INT.fieldOf("x1").forGetter(w -> w.x1),
            Codec.INT.fieldOf("z1").forGetter(w -> w.z1),
            Codec.INT.listOf().fieldOf("ground").forGetter(w -> w.ground),
            Codec.INT.listOf().fieldOf("gates").forGetter(w -> w.gates),
            Codec.INT.fieldOf("done").forGetter(w -> w.done),
            Codec.BOOL.fieldOf("razing").forGetter(w -> w.razing),
            Codec.BOOL.optionalFieldOf("roofs", false).forGetter(w -> w.roofs)).apply(i, (x0, z0, x1, z1, ground, gates, done, razing, roofs) -> {
        Wall w = new Wall(x0, z0, x1, z1, ground, gates);
        w.done = done;
        w.razing = razing;
        w.roofs = roofs;
        return w;
    }));

    public final int x0, z0, x1, z1;
    /** Výška zeme na každom mieste obvodu a miesta brán (poradie na obvode). */
    public final List<Integer> ground, gates;
    /** Koľko blokov je už spravených. */
    public int done;
    public boolean razing;
    /** Veže majú strechu (hradby zadané po 29. 12. 2026; staršie by inak zostali nedostavané). */
    public boolean roofs;
    /** Chýba materiál; bloky hradby v poradí práce (neukladá sa). */
    public transient boolean waiting;
    public transient List<Map.Entry<BlockPos, BlockState>> parts;

    public Wall(int x0, int z0, int x1, int z1, List<Integer> ground, List<Integer> gates) {
        this.x0 = x0;
        this.z0 = z0;
        this.x1 = x1;
        this.z1 = z1;
        this.ground = List.copyOf(ground);
        this.gates = List.copyOf(gates);
    }

    public int length() { return length(x0, z0, x1, z1); }
    public static int length(int x0, int z0, int x1, int z1) { return 2 * (x1 - x0) + 2 * (z1 - z0); }

    /** Miesto na obvode {@code i} v smere hodinových ručičiek od severozápadného rohu: {x, z, smer dnu x, smer dnu z}. */
    public static int[] at(int x0, int z0, int x1, int z1, int i) {
        int w = x1 - x0, d = z1 - z0;
        i = Math.floorMod(i, 2 * w + 2 * d);
        if (i < w) return new int[]{x0 + i, z0, 0, 1};
        if (i < w + d) return new int[]{x1, z0 + i - w, -1, 0};
        if (i < 2 * w + d) return new int[]{x1 - (i - w - d), z1, 0, -1};
        return new int[]{x0, z1 - (i - 2 * w - d), 1, 0};
    }

    public int[] at(int i) { return at(x0, z0, x1, z1, i); }

    /** Rohy obvodu. */
    public static List<Integer> corners(int x0, int z0, int x1, int z1) {
        int w = x1 - x0, d = z1 - z0;
        return List.of(0, w, w + d, 2 * w + d);
    }

    /** Leží stĺpec v páse hradby? */
    public boolean covers(int x, int z) { return covers(x0, z0, x1, z1, x, z); }

    public static boolean covers(int x0, int z0, int x1, int z1, int x, int z) {
        return x >= x0 - BAND && x <= x1 + BAND && z >= z0 - BAND && z <= z1 + BAND && !(x > x0 + BAND && x < x1 - BAND && z > z0 + BAND && z < z1 - BAND);
    }

    /** Je to priechod brány (tri bloky)? */
    public boolean passage(int x, int z) {
        for (int g : gates) {
            int[] p = at(g);
            boolean alongX = p[2] == 0;
            if (Math.abs(alongX ? x - p[0] : z - p[1]) <= 1 && Math.abs(alongX ? z - p[1] : x - p[0]) <= BAND) return true;
        }
        return false;
    }

    /** Zasahuje obdĺžnik do pásu hradby? */
    public boolean overlaps(int ax, int az, int bx, int bz) { return overlaps(x0, z0, x1, z1, ax, az, bx, bz); }

    public static boolean overlaps(int x0, int z0, int x1, int z1, int ax, int az, int bx, int bz) {
        if (bx < x0 - BAND || ax > x1 + BAND || bz < z0 - BAND || az > z1 + BAND) return false;
        return !(ax > x0 + BAND && bx < x1 - BAND && az > z0 + BAND && bz < z1 - BAND);
    }

    public boolean finished() { return parts != null && done >= parts.size() && !razing; }
    public int percent() { return parts == null || parts.isEmpty() ? 0 : Math.min(100, done * 100 / parts.size()); }

    /** Pomocný zoznam blokov v poradí kladenia; neskorší zápis na to isté miesto nahradí skorší. */
    public static List<Map.Entry<BlockPos, BlockState>> list(LinkedHashMap<BlockPos, BlockState> m) { return new ArrayList<>(m.entrySet()); }
}
