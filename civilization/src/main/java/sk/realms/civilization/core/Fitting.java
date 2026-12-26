package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

/**
 * Jeden kus pouličného vybavenia. Postaví sa raz a potom patrí hráčovi: čo zbúra alebo zmení, to mu čata neobnoví, záznam však ostáva,
 * aby na tom istom mieste nevznikol nový.
 */
public final class Fitting {
    public enum Kind {
        RAIL(null), LAMP(Infra.LAMPS), SIGN(Infra.SIGNS), BENCH(Infra.GREEN), TREE(Infra.GREEN), PLANTER(Infra.GREEN), FOUNTAIN(Infra.SQUARE), WELL(Infra.SQUARE), GARLAND(Infra.MAIN);

        /** Prepínač, ku ktorému kus patrí; {@code null} = patrí k ceste a vypnúť sa nedá. */
        public final @Nullable Infra group;

        Kind(@Nullable Infra group) { this.group = group; }
    }

    public static final Codec<Fitting> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.xmap(Kind::valueOf, Kind::name).fieldOf("kind").forGetter(f -> f.kind),
            BlockPos.CODEC.fieldOf("pos").forGetter(f -> f.pos),
            Direction.CODEC.fieldOf("dir").forGetter(f -> f.dir),
            Codec.BOOL.fieldOf("paved").forGetter(f -> f.paved),
            Codec.BOOL.fieldOf("done").forGetter(f -> f.done),
            Codec.BOOL.optionalFieldOf("swap", false).forGetter(f -> f.swap)
    ).apply(i, (kind, pos, dir, paved, done, swap) -> {
        Fitting f = new Fitting(kind, pos, dir, paved);
        f.done = done;
        f.swap = swap;
        return f;
    }));

    public final Kind kind;
    /** Najnižší blok (pri zábradlí doska v úrovni hladiny). */
    public final BlockPos pos;
    /** Kam je kus otočený; pri zábradlí {@code UP} = s lampášom. */
    public final Direction dir;
    /** Vyhotovenie: železné k dlažbe, drevené k chodníku. */
    public boolean paved;
    public boolean done;
    /** Postavený kus čaká na výmenu za druhé vyhotovenie. */
    public boolean swap;
    /** Chýba surovina (neukladá sa). */
    public transient boolean waiting;

    public Fitting(Kind kind, BlockPos pos, Direction dir, boolean paved) {
        this.kind = kind;
        this.pos = pos.immutable();
        this.dir = dir;
        this.paved = paved;
    }

    public boolean pending() { return !done || swap; }

    /** Vodorovná vzdialenosť na druhú. */
    public int far(BlockPos p) {
        int dx = pos.getX() - p.getX(), dz = pos.getZ() - p.getZ();
        return dx * dx + dz * dz;
    }
}
