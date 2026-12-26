package sk.realms.elite.home;

import java.util.Locale;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Kus Argosovho nábytku (modely tools/art/elite/nabytok.py, predok hľadí na sever): koľko má dielov, či stoja vedľa seba alebo na sebe,
 * a čo sa stane po kliknutí ({@link HomeService#use}).
 */
public enum Piece {
    CHAIR(1, Use.SEAT, box(3, 0, 3, 13, 9.5, 13), box(3, 9.5, 11.5, 13, 16, 13.5)),
    ARMCHAIR(1, Use.SEAT, box(1, 0, 1, 15, 9, 15), box(1, 9, 11, 15, 16, 15), box(1, 9, 1, 3, 12, 15), box(13, 9, 1, 15, 12, 15)),
    SOFA(3, Use.SEAT, box(0, 0, 1, 16, 9, 15), box(0, 9, 11.5, 16, 16, 15)),
    STOOL(1, Use.SEAT, box(3.5, 0, 3.5, 12.5, 10, 12.5)),
    TABLE(4, Use.NONE, box(0, 13, 0, 16, 16, 16), box(1, 0, 1, 15, 13, 15)),
    DESK(3, Use.DESK, box(0, 0, 1.5, 16, 15.7, 15)),
    BOOKCASE(2, Use.STORE, box(0, 0, 1, 16, 16, 16)),
    CABINET(2, Use.STORE, box(0, 0, 1, 16, 15, 16)),
    WARDROBE(2, Use.WARDROBE, box(0, 0, 1.5, 16, 16, 16)),
    MIRROR(2, Use.MIRROR, box(2, 0, 13.5, 14, 16, 16)),
    LAMP(2, Use.LIGHT, box(5, 0, 5, 11, 14, 11)),
    SCONCE(1, Use.LIGHT, box(5, 4, 10, 11, 13, 16)),
    CHANDELIER(1, Use.LIGHT, box(0, 6, 0, 16, 13, 16)),
    PANEL(1, Use.LIFT, box(4, 2, 14, 12, 14, 16)),
    PIANO(2, Use.PIANO, box(0, 0, 6.6, 16, 16, 16), box(0, 0, 1.5, 16, 10.6, 7)),
    DINNER_BELL(1, Use.DINNER, box(5, 0, 5, 11, 6.5, 11)),
    GATE_BELL(1, Use.RING, box(5, 5, 14, 11, 13, 16)),
    WINDOW_CRANK(1, Use.WINDOW, box(5, 3, 11, 11, 14, 16));

    public enum Use { NONE, SEAT, DESK, STORE, WARDROBE, MIRROR, LIGHT, LIFT, PIANO, DINNER, RING, WINDOW }

    /** Počet podôb (vlastnosť {@code part}). */
    public final int parts;
    public final Use use;
    final VoxelShape north;

    Piece(int parts, Use use, VoxelShape... boxes) {
        this.parts = parts;
        this.use = use;
        VoxelShape s = Shapes.empty();
        for (VoxelShape b : boxes) s = Shapes.or(s, b);
        north = s;
    }

    private static VoxelShape box(double x0, double y0, double z0, double x1, double y1, double z1) { return Block.box(x0, y0, z0, x1, y1, z1); }

    /** Koľko kociek zaberie kus položený rukou. */
    public int span() { return this == SOFA || this == DESK ? 3 : this == PIANO || tall() ? 2 : 1; }

    /** Diely stoja na sebe, inak vedľa seba. */
    public boolean tall() { return this == WARDROBE || this == MIRROR || this == LAMP; }

    public boolean lit() { return use == Use.LIGHT || this == PANEL; }

    /** Podoba samostatného kusa. */
    int single() { return this == TABLE ? 3 : 0; }

    public String key() { return name().toLowerCase(Locale.ROOT); }
}
