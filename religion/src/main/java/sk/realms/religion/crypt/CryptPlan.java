package sk.realms.religion.crypt;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import sk.realms.religion.content.CultContent;
import org.jspecify.annotations.Nullable;
import sk.realms.religion.content.CryptFurniture;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.God;

/**
 * Stavba krypty ako zoznam blokov v miestnych súradniciach: počiatok je zem pred dverami chatrče, +z vedie dnu, +x doľava.
 * Úroveň 3 pridá za stenou siene archív tajomstiev, úroveň 4 oproti nemu kabinet kardinála a úroveň 5 za kabinetom sieň zasadnutí.
 * Úroveň 1 je chatrč, schody a hrubá pivnica; úroveň 2 z pivnice spraví sieň s oltárom, lavicami a dvoma celami.
 */
public final class CryptPlan {
    /** Podlaha krypty pod zemou a kde začína a končí miestnosť. */
    public static final int FLOOR = -11, START = 14, SMALL_END = 24, END = 36, HALL = 7, CELL = 11;

    /** Verzia stavby: staršej krypte sa doplní, čo v nej pribudlo. */
    public static final int VERSION = 5;
    /** Trón boha za oltárom, pod presvetlenou morou. */
    public static final BlockPos THRONE = new BlockPos(0, FLOOR + 4, 34);

    /** Kam z trónu vedie tajný východ: do chatrče, chrbtom ku schodom. */
    public static final double EXIT_Z = 2.5;

    /** Kde ľudia nechávajú dar: na 1. úrovni vedľa debien, v sieni pred oltárom. */
    public static BlockPos gift(int level) { return level < 2 ? new BlockPos(2, FLOOR + 1, 20) : new BlockPos(2, FLOOR + 2, 30); }

    /** Výklenok i-tej sviečky vyvoleného na stene oproti oltáru; menovka je o blok nižšie a pred stenou. */
    public static BlockPos niche(int i) { return new BlockPos((i % 2 == 0 ? 1 : -1) * (3 + i / 2), FLOOR + 3, START); }

    /** Miesto človeka v krypte: nohy a kam hľadí (1 = k oltáru, −1 = k dverám). */
    public record Stand(double x, double y, double z, int look) {
    }

    private final Map<BlockPos, BlockState> out = new LinkedHashMap<>();
    private final int level;

    private CryptPlan(int level) { this.level = level; }

    public static Map<BlockPos, BlockState> of(int level, God god) {
        CryptPlan p = new CryptPlan(level);
        if (level < 2) {
            p.hut();
            if (god == God.FOUNDER) p.salon();
            else p.cellar();
            p.stairs();
        } else {
            p.hall();
            p.cells();
            p.stairs();
            p.hut();
            if (level > 2) p.archive();
            if (level > 3) p.cabinet();
            if (level > 4) p.council();
        }
        Style.dress(p.out, god);
        if (god == God.FOUNDER) {
            p.palace();
            // Úrad: v salóne pri zadnej stene, neskôr v sieni hneď pri vchode.
            if (level >= 2) {
                p.set(-4, FLOOR + 1, START + 1, furniture(CultContent.OFFICE.get(), Direction.SOUTH));
                // Štyri reťaze pri oltári; visia na nich kukly.
                for (int i = 0; i < 4; i++) {
                    Stand at = cocoon(i);
                    int x = (int) Math.floor(at.x), z = (int) Math.floor(at.z);
                    for (int y = -6; y < vault(x) - (Math.abs(x) == 5 ? 1 : 0); y++) p.set(x, y, z, Blocks.IRON_CHAIN);
                }
            }
        }
        if (god == God.NECROMANCER && level > 1) {
            Style.ossuary(p.out);
            Style.graves(p.out);
        }
        if (god == God.JUDGE && level > 1) Style.court(p.out);
        if (god == God.DIMENSIONIST && level > 1) Style.heavens(p.out);
        if (god == God.PHANTOM && level > 1) Style.theatre(p.out);
        return p.out;
    }

    // ------------------------------------------------------------------ miesta ľudí

    public static Stand pope(int level) { return level < 2 ? new Stand(0.5, FLOOR + 1, 19.3, -1) : new Stand(0.5, FLOOR + 2, 30.2, -1); }

    /** Kam pápež ustúpi, keď jeho boh sedí na tróne. */
    public static Stand aside() { return new Stand(-2.3, FLOOR + 2, 32.3, 1); }

    /** Arcikardinál zakladateľa, kým nemá sieň zasadnutí: v salóne vedľa oltára, v sieni po pápežovej ľavici. */
    public static Stand arch(int built) { return built < 2 ? new Stand(3.4, FLOOR + 1, 21.4, -1) : built < 5 ? new Stand(3.4, FLOOR + 2, 30.6, -1) : java.util.Objects.requireNonNull(place(Cult.Rank.ARCHCARDINAL, 0)); }

    /** Každý kardinál zakladateľa stojí pri znaku svojej moci. */
    public static @Nullable Stand cardinal(int built, Cult.Power p) {
        return built < 4 ? null : switch (p) {
            case MONEY -> new Stand(-10.5, FLOOR + 1, 34, -1);
            case POLITICS -> new Stand(-13.5, FLOOR + 1, 34.4, -1);
            case LAW -> new Stand(-7.5, FLOOR + 1, 30.6, 1);
            case PRESS -> new Stand(-13.5, FLOOR + 1, 30.6, 1);
        };
    }

    /** Kde visí i-tá kukla; dve po každej strane oltára. */
    public static Stand cocoon(int i) { return new Stand(i == 0 ? -3.5 : i == 1 ? 4.5 : i == 2 ? -4.5 : 5.5, -8.65, i < 2 ? 27.5 : 31.5, -1); }

    /** Kde pred oltárom kľačí ten, koho boh svätí, a kde stojí zradca pred súdom. */
    public static Stand kneeler() { return new Stand(.5, FLOOR + 1, 27.6, 1); }

    public static Stand accused() { return new Stand(.5, FLOOR + 1, 26, -1); }

    /** Prvý veriaci v pivnici. */
    public static Stand first() { return new Stand(2.5, FLOOR + 1, 17.6, 1); }

    /** Kňaz pri oltári, dvaja fanatici pri dverách, veriaci medzi lavicami. */
    public static List<Stand> members() {
        return List.of(new Stand(-2.6, FLOOR + 2, 30.8, -1), new Stand(-2.6, FLOOR + 1, 17.8, -1), new Stand(3.6, FLOOR + 1, 17.8, -1),
                new Stand(-3.5, FLOOR + 1, 24.5, 1), new Stand(4.5, FLOOR + 1, 24.5, 1), new Stand(4.5, FLOOR + 1, 20.5, 1));
    }

    /** Miesto n-tého človeka svojej hodnosti v sieni; {@code null} = už sa nezmestí a je doma. */
    public static @Nullable Stand place(int built, Cult.Rank rank, int n) {
        Stand s = place(rank, n);
        // Kým sa jeho časť krypty nevykope, človek v nej nie je.
        return s == null || s.x > HALL && built < 3 || s.x < -HALL && built < 4 || s.x < -15 && built < 5 ? null : s;
    }

    private static @Nullable Stand place(Cult.Rank rank, int n) {
        List<Stand> l = members();
        return switch (rank) {
            case POPE -> n > 0 ? null : pope(2);
            case ARCHCARDINAL -> n > 0 ? null : new Stand(-23.5, FLOOR + 1, 32.5, 0);
            case CARDINAL -> n > 0 ? null : new Stand(-10.5, FLOOR + 1, 33.6, -1);
            case BISHOP -> n > 0 ? null : new Stand(3, FLOOR + 1, 28.2, -1);
            case PRIEST -> n == 0 ? l.getFirst() : n == 1 ? new Stand(-2, FLOOR + 1, 28.2, -1) : n == 2 ? new Stand(12.5, FLOOR + 1, 33.3, -1) : null;
            case FANATIC -> n < 2 ? l.get(1 + n) : n < 4 ? new Stand(n == 2 ? -4.7 : 5.7, FLOOR + 1, 22.4, 0) : n < 6 ? new Stand(n == 4 ? -4.5 : 5.5, FLOOR + 1, 33.4, -1)
                    : n < 8 ? new Stand(-16.4, FLOOR + 1, n == 6 ? 29.5 : 35.5, 0) : null;
            case BELIEVER -> n < 3 ? l.get(3 + n) : n - 3 < MORE.length ? new Stand(MORE[n - 3][0], FLOOR + 1, MORE[n - 3][1], 1) : null;
        };
    }

    /** Ďalší veriaci medzi lavicami. */
    private static final double[][] MORE = {{-3.5, 20.5}, {-1.6, 24.5}, {2.6, 24.5}, {-1.6, 20.5}, {2.6, 20.5}, {-3.5, 22.4}, {4.3, 22.4}, {-1.9, 22.4}, {2.9, 22.4}};

    public static Stand subject(int level, int i) {
        if (i > 3) return new Stand(i == 4 ? -6.6 : 7.6, FLOOR + 1, 22.6, 0);
        if (level > 2) return new Stand(i % 2 == 0 ? -8.5 : 9.5, FLOOR + 1, i < 2 ? 21.8 : 23.4, 0);
        return level < 2 ? new Stand(-2.5, FLOOR + 1, 18.5, 1) : i == 0 ? new Stand(-8.5, FLOOR + 1, 22.5, 0) : new Stand(9.5, FLOOR + 1, 22.5, 0);
    }

    /** Odkiaľ sprievod vychádza (pred chatrčou) a body jeho cesty na miesto v krypte; {@code y} mimo krypty určí povrch zeme. */
    public static final double MARCH = -12;

    public static List<double[]> path(Stand to) { return List.of(new double[]{.5, MARCH}, new double[]{.5, Math.min(to.z, 28.5)}, new double[]{to.x, to.z}); }

    /** Výška nôh na ceste od dverí chatrče k oltáru. */
    public static double step(double z) {
        if (z < 3) return 1;
        if (z < START) return 4 - z;
        return FLOOR + 1 + Math.clamp(z - 29, 0, 1);
    }

    /** Je bod (miestne súradnice) v podzemnej miestnosti? */
    public static boolean inside(int built, double x, double y, double z) {
        if (y <= FLOOR || y >= -2 || z <= START) return false;
        return z < END && Math.abs(x - .5) < CELL || z > 29 && z < 36 && (built > 2 && x > 0 && x < 16 || built > 3 && x < 0 && x > -15) || built > 4 && z > 27 && z < 38 && x > -26 && x < -14;
    }

    // ------------------------------------------------------------------ pomôcky

    private void set(int x, int y, int z, BlockState s) {
        BlockPos p = new BlockPos(x, y, z);
        out.remove(p);
        out.put(p, s);
    }

    private void set(int x, int y, int z, Block b) { set(x, y, z, b.defaultBlockState()); }

    private interface Pick {
        BlockState at(int x, int y, int z);
    }

    private void box(int x0, int y0, int z0, int x1, int y1, int z1, Pick pick) {
        for (int y = y1; y >= y0; y--) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) {
            BlockState s = pick.at(x, y, z);
            if (s != null) set(x, y, z, s);
        }
    }

    private void box(int x0, int y0, int z0, int x1, int y1, int z1, Block b) { box(x0, y0, z0, x1, y1, z1, (x, y, z) -> b.defaultBlockState()); }

    /** Stále to isté číslo 0 až 99 pre miesto, aby stavba vyšla vždy rovnako. */
    private static int grain(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ h >>> 13) * 1103515245;
        return Math.floorMod(h ^ h >>> 16, 100);
    }

    private static BlockState stair(Block b, Direction up, boolean top) { return b.defaultBlockState().setValue(StairBlock.FACING, up).setValue(StairBlock.HALF, top ? Half.TOP : Half.BOTTOM); }

    private static BlockState pillar(Block b, Direction.Axis axis) { return b.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis); }

    private static BlockState candles(Block b, int n) { return b.defaultBlockState().setValue(CandleBlock.CANDLES, n).setValue(CandleBlock.LIT, true); }

    private static BlockState topSlab(Block b) { return b.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP); }

    private static BlockState furniture(Block b, Direction face) { return b.defaultBlockState().setValue(CryptFurniture.FACING, face); }

    private static BlockState rough(int x, int y, int z) {
        int g = grain(x, y, z);
        return (g < 38 ? Blocks.DEEPSLATE_BRICKS : g < 52 ? Blocks.CRACKED_DEEPSLATE_BRICKS : g < 78 ? Blocks.COBBLED_DEEPSLATE : g < 92 ? Blocks.TUFF_BRICKS : Blocks.COBBLESTONE).defaultBlockState();
    }

    private static BlockState smooth(int x, int y, int z) { return (grain(x, y, z) < 12 ? Blocks.CRACKED_DEEPSLATE_TILES : Blocks.DEEPSLATE_TILES).defaultBlockState(); }

    // ------------------------------------------------------------------ chatrč

    /** Nenápadná chatrč nad schodmi. Na 2. úrovni má komín, prístavok s drevom a okná so závesom. */
    private void hut() {
        box(-3, 0, 1, 3, 0, 7, (x, y, z) -> (Math.abs(x) == 3 || z == 1 || z == 7 ? grain(x, y, z) < 60 ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS : Math.abs(x) <= 1 && z >= 3 && z <= 6 ? Blocks.AIR : Blocks.SPRUCE_PLANKS).defaultBlockState());
        // Podmurovka, aby chatrč na nerovnosti nevisela.
        box(-3, -2, 1, 3, -1, 7, (x, y, z) -> Math.abs(x) == 3 || z == 1 || z == 7 && y == -1 && Math.abs(x) > 1 ? Blocks.COBBLESTONE.defaultBlockState() : null);
        box(-3, 1, 1, 3, 3, 7, (x, y, z) -> {
            boolean ex = Math.abs(x) == 3, ez = z == 1 || z == 7;
            if (ex && ez) return pillar(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y);
            if (!ex && !ez) return Blocks.AIR.defaultBlockState();
            return y == 1 ? (grain(x, y, z) < 60 ? Blocks.COBBLESTONE : Blocks.MUD_BRICKS).defaultBlockState() : Blocks.SPRUCE_PLANKS.defaultBlockState();
        });
        set(0, 1, 1, Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(0, 2, 1, Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        for (int s = -1; s <= 1; s += 2) {
            pane(3 * s, 2, 4, false);
            pane(2 * s, 2, 1, true);
        }
        // Strmá strecha s presahom.
        for (int i = 0; i <= 4; i++) for (int z = 0; z <= 8; z++) {
            int y = 3 + i, x = 4 - i;
            if (x > 0) {
                set(x, y, z, stair(Blocks.DARK_OAK_STAIRS, Direction.WEST, false));
                set(-x, y, z, stair(Blocks.DARK_OAK_STAIRS, Direction.EAST, false));
            } else set(0, y, z, Blocks.DARK_OAK_SLAB);
            if ((z == 1 || z == 7) && i > 0 && x > 0) for (int k = -x + 1; k < x; k++) set(k, y, z, Blocks.SPRUCE_PLANKS);
            else if (z > 1 && z < 7 && x > 0) for (int k = -x + 1; k < x; k++) set(k, y, z, Blocks.AIR);
        }
        set(0, 5, 1, pillar(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y));
        set(-2, 1, 2, Blocks.BARREL);
        set(-2, 2, 2, candles(Blocks.CANDLE, 2));
        set(2, 1, 2, Blocks.CHISELED_BOOKSHELF);
        set(-1, 1, 0, Blocks.AIR);
        set(1, 1, 0, Blocks.AIR);
        set(0, 1, 0, Blocks.AIR);
        set(0, 2, 0, Blocks.AIR);
        // Zábradlie okolo schodiska.
        for (int z = 3; z <= 6; z++) for (int s = -1; s <= 1; s += 2) set(2 * s, 1, z, Blocks.SPRUCE_FENCE);
        if (level < 2) return;
        // Dotácia je vidieť aj zvonka: komín, prístavok s drevom a fialová sviečka v okne.
        for (int y = 0; y <= 8; y++) set(4, y, 6, y == 8 ? Blocks.BRICK_WALL : grain(4, y, 6) < 70 ? Blocks.BRICKS : Blocks.STONE_BRICKS);
        for (int z = 2; z <= 5; z++) {
            set(-4, 1, z, pillar(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.X));
            if (z % 2 == 0) set(-4, 2, z, pillar(Blocks.SPRUCE_LOG, Direction.Axis.X));
            set(-4, 0, z, Blocks.COBBLESTONE);
        }
        set(-2, 2, 2, candles(Blocks.PURPLE_CANDLE, 3));
        set(2, 2, 2, candles(Blocks.PURPLE_CANDLE, 1));
        set(1, 2, 0, Blocks.WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    private void pane(int x, int y, int z, boolean alongX) {
        BlockState s = (level < 2 ? Blocks.GRAY_STAINED_GLASS_PANE : Blocks.PURPLE_STAINED_GLASS_PANE).defaultBlockState();
        set(x, y, z, alongX ? s.setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.WEST, true) : s.setValue(BlockStateProperties.NORTH, true).setValue(BlockStateProperties.SOUTH, true));
    }

    // ------------------------------------------------------------------ schody

    private void stairs() {
        // Schod na z leží vo výške 2 − z; prvý je hneď za prahom chatrče.
        for (int z = 3; z <= START; z++) {
            int y = Math.max(FLOOR, 2 - z);
            for (int x = -2; x <= 2; x++) for (int h = y - 1; h <= Math.min(y + 4, -1); h++) {
                boolean wall = Math.abs(x) == 2 || h == y - 1 || h == y + 4;
                if (z == START && !wall) continue;
                if (z == START && Math.abs(x) == 2) continue;
                if (wall && z < START) set(x, h, z, level < 2 ? rough(x, h, z) : smooth(x, h, z));
                else if (!wall) set(x, h, z, Blocks.AIR);
            }
            if (z >= START) continue;
            for (int x = -1; x <= 1; x++) set(x, y, z, y == FLOOR ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : stair(level < 2 ? Blocks.COBBLED_DEEPSLATE_STAIRS : Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Direction.NORTH, false));
            if (z % 4 == 1) for (int s = -1; s <= 1; s += 2) {
                set(2 * s, y + 2, z, Blocks.POLISHED_BLACKSTONE);
                set(2 * s, y + 3, z, level < 2 ? Blocks.TUFF_BRICKS : Blocks.AMETHYST_BLOCK);
                set(s, y + 2, z, Blocks.WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, s > 0 ? Direction.WEST : Direction.EAST));
            }
        }
        // Prechod do miestnosti.
        for (int x = -1; x <= 1; x++) {
            set(x, FLOOR, START, Blocks.POLISHED_DEEPSLATE);
            for (int y = FLOOR + 1; y <= FLOOR + 3; y++) set(x, y, START, Blocks.AIR);
        }
    }

    // ------------------------------------------------------------------ 1. úroveň: pivnica

    private void cellar() {
        int w = 5, top = FLOOR + 5;
        box(-w, FLOOR, START, w, top, SMALL_END, (x, y, z) -> {
            boolean wall = Math.abs(x) == w || z == START || z == SMALL_END;
            if (y == FLOOR) return (grain(x, 7, z) < 30 ? Blocks.COARSE_DIRT : grain(x, 7, z) < 62 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE_BRICKS).defaultBlockState();
            if (wall || y == top) return rough(x, y, z);
            return Blocks.AIR.defaultBlockState();
        });
        // Drevené podpery ako v bani.
        for (int z = START + 2; z < SMALL_END; z += 3) {
            for (int s = -1; s <= 1; s += 2) for (int y = FLOOR + 1; y < top - 1; y++) set(s * (w - 1), y, z, pillar(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.Y));
            for (int x = -w + 1; x < w; x++) set(x, top - 1, z, pillar(Blocks.DARK_OAK_LOG, Direction.Axis.X));
        }
        int y = FLOOR + 1;
        // Provizórny oltár z debien, pred ním znak kriedou.
        set(-1, y, 20, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
        set(1, y, 20, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        set(0, y, 20, topSlab(Blocks.DARK_OAK_SLAB));
        set(-1, y + 1, 20, candles(Blocks.PURPLE_CANDLE, 3));
        set(1, y + 1, 20, candles(Blocks.CANDLE, 2));
        set(0, y + 1, 20, candles(Blocks.PURPLE_CANDLE, 1));
        set(0, y, 17, CultContent.MARK.get());
        for (int[] c : new int[][]{{-3, 16, 2}, {3, 16, 1}, {3, 19, 3}, {-3, 22, 4}, {3, 22, 2}, {2, 15, 1}}) set(c[0], y, c[1], candles(c[2] % 2 == 0 ? Blocks.PURPLE_CANDLE : Blocks.CANDLE, c[2]));
        // Miesto pripravovaného: stolička pri stene, pri nej kotlík s vodou a slamník, na ktorom spí.
        set(-3, y, 18, furniture(CultContent.CHAIR.get(), Direction.EAST));
        set(-4, y, 17, Blocks.WATER_CAULDRON.defaultBlockState().setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
        for (int z = 20; z <= 21; z++) set(-4, y, z, z == 20 ? Blocks.WHITE_CARPET : Blocks.BROWN_CARPET);
        // Zásoby veriaceho: sudy nad sebou, police a visiace reťaze.
        for (int z = 17; z <= 18; z++) set(4, y, z, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, z == 17 ? Direction.WEST : Direction.UP));
        set(4, y + 1, 17, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.WEST));
        set(4, y + 1, 18, candles(Blocks.CANDLE, 3));
        for (int z = 20; z <= 21; z++) set(4, y, z, Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
        set(4, y + 1, 21, candles(Blocks.PURPLE_CANDLE, 2));
        for (int s = -1; s <= 1; s += 2) set(2 * s, top - 2, 19, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
        set(3, y, 23, Blocks.CHISELED_BOOKSHELF.defaultBlockState());
        set(-2, y, 23, Blocks.BARREL);
        set(-4, y, 23, Blocks.COBWEB);
        set(3, FLOOR + 3, 15, Blocks.COBWEB);
        set(0, FLOOR + 3, SMALL_END - 1, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
    }

    // ------------------------------------------------------------------ 1. úroveň zakladateľa: zlatý salón

    /** Luxus od začiatku: purpurové steny, pozlátené piliere a rímsa, oltár a pápežov úrad. Piliere stoja tam, kde mala pivnica podpery. */
    private void salon() {
        int w = 5, top = FLOOR + 5;
        BlockState gilt = CultContent.GILT.get().defaultBlockState();
        box(-w, FLOOR, START, w, top, SMALL_END, (x, y, z) -> {
            boolean wall = Math.abs(x) == w || z == START || z == SMALL_END;
            if (y == FLOOR) return Math.abs(x) == w - 1 || z == START + 1 || z == SMALL_END - 1 ? gilt : Blocks.POLISHED_BLACKSTONE.defaultBlockState();
            if (wall) return y == FLOOR + 1 ? Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : y == FLOOR + 4 ? gilt : Blocks.PURPLE_WOOL.defaultBlockState();
            if (y == top) return Blocks.DARK_OAK_PLANKS.defaultBlockState();
            return Blocks.AIR.defaultBlockState();
        });
        for (int z = START + 2; z < SMALL_END; z += 3) {
            for (int s = -1; s <= 1; s += 2) for (int y = FLOOR + 1; y < top - 1; y++) set(s * (w - 1), y, z, gilt);
            for (int x = -w + 1; x < w; x++) set(x, top - 1, z, Math.abs(x) >= w - 2 ? gilt : pillar(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.X));
        }
        int y = FLOOR + 1;
        for (int z = START + 1; z <= 19; z++) for (int x = -1; x <= 1; x++) set(x, y, z, x == 0 ? Blocks.PURPLE_CARPET : Blocks.BLACK_CARPET);
        set(0, y, 17, CultContent.MARK.get());
        for (int x : new int[]{-2, 0, 2}) set(x, top, 18, Blocks.OCHRE_FROGLIGHT);
        set(0, top, 22, Blocks.OCHRE_FROGLIGHT);
        set(0, y, 21, furniture(CultContent.ALTAR.get(), Direction.NORTH));
        for (int s = -1; s <= 1; s += 2) {
            set(3 * s, y, 16, furniture(CultContent.CANDELABRUM.get(), Direction.NORTH));
            set(s, y, 23, furniture(CultContent.CANDELABRUM.get(), Direction.NORTH));
        }
        // Miesto pripravovaného.
        set(-3, y, 18, furniture(CultContent.CHAIR.get(), Direction.EAST));
        set(-3, y, 23, furniture(CultContent.OFFICE.get(), Direction.NORTH));
        set(3, y, 23, Blocks.CHISELED_BOOKSHELF.defaultBlockState());
    }

    /** Chatrč zakladateľa je malý kamenný palácik: hladený kameň, pozlátené nárožia, tmavá bridlicová strecha. */
    private void palace() {
        for (var e : out.entrySet()) {
            BlockPos p = e.getKey();
            if (p.getY() < -2 || p.getZ() > 8 || Math.abs(p.getX()) > 4) continue;
            BlockState s = e.getValue();
            Block b = s.getBlock();
            if (b == Blocks.STRIPPED_SPRUCE_LOG) e.setValue(CultContent.GILT.get().defaultBlockState());
            else if (b == Blocks.MUD_BRICKS || b == Blocks.COBBLESTONE) e.setValue(Blocks.STONE_BRICKS.defaultBlockState());
            else if (b == Blocks.SPRUCE_PLANKS) e.setValue((p.getY() <= 0 ? Blocks.POLISHED_BLACKSTONE : Blocks.POLISHED_ANDESITE).defaultBlockState());
            else if (b == Blocks.DARK_OAK_STAIRS) e.setValue(Blocks.DEEPSLATE_TILE_STAIRS.withPropertiesOf(s));
            else if (b == Blocks.DARK_OAK_SLAB) e.setValue(Blocks.DEEPSLATE_TILE_SLAB.withPropertiesOf(s));
            else if (b == Blocks.SPRUCE_DOOR) e.setValue(Blocks.DARK_OAK_DOOR.withPropertiesOf(s));
            else if (b == Blocks.SPRUCE_FENCE) e.setValue(Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState());
        }
    }

    // ------------------------------------------------------------------ 2. úroveň: sieň

    private static int vault(int x) {
        int a = Math.abs(x);
        return a <= 3 ? -3 : a <= 5 ? -4 : -5;
    }

    private void hall() {
        box(-HALL, FLOOR, START, HALL, -3, END, (x, y, z) -> {
            int a = Math.abs(x), top = vault(x);
            if (y > top) return null;
            if (y == FLOOR) return a == HALL || z == START || z == END ? smooth(x, y, z) : a == 6 || z == START + 1 || z == END - 1 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState()
                    : (x + z & 1) == 0 ? Blocks.POLISHED_BLACKSTONE.defaultBlockState() : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
            if (a == HALL || z == START || z == END || y == top) return smooth(x, y, z);
            return Blocks.AIR.defaultBlockState();
        });
        // Zlomy klenby zaobľujú obrátené schody.
        for (int z = START + 1; z < END; z++) for (int s = -1; s <= 1; s += 2) {
            set(4 * s, -4, z, smooth(4 * s, -4, z));
            set(3 * s, -4, z, stair(Blocks.DEEPSLATE_TILE_STAIRS, s > 0 ? Direction.EAST : Direction.WEST, true));
            set(6 * s, -5, z, smooth(6 * s, -5, z));
            set(5 * s, -5, z, stair(Blocks.DEEPSLATE_TILE_STAIRS, s > 0 ? Direction.EAST : Direction.WEST, true));
        }
        // Stĺpy s ametystovou hlavicou, rebrá klenby, medzi stĺpmi presvetlené okná.
        for (int z = 17; z <= 33; z += 4) {
            for (int s = -1; s <= 1; s += 2) {
                set(6 * s, FLOOR + 1, z, Blocks.CHISELED_POLISHED_BLACKSTONE);
                for (int y = FLOOR + 2; y <= -7; y++) set(6 * s, y, z, pillar(Blocks.POLISHED_BASALT, Direction.Axis.Y));
                set(6 * s, -6, z, Blocks.AMETHYST_BLOCK);
                set(5 * s, -5, z, Blocks.CHISELED_POLISHED_BLACKSTONE);
                set(5 * s, -6, z, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
                if (z < 33 && z != 21) for (int k = 1; k <= 3; k++) for (int y = FLOOR + 3; y <= -7 + (k == 2 ? 1 : 0); y++) {
                    set(HALL * s, y, z + k, k == 2 ? Blocks.MAGENTA_STAINED_GLASS : Blocks.PURPLE_STAINED_GLASS);
                    set((HALL + 1) * s, y, z + k, y % 2 == 0 ? Blocks.PEARLESCENT_FROGLIGHT : Blocks.AMETHYST_BLOCK);
                }
            }
            for (int x = -2; x <= 2; x++) set(x, -4, z, pillar(Blocks.POLISHED_BASALT, Direction.Axis.X));
        }
        moth();
        // Stena vyvolených: šesť výklenkov po stranách vchodu, sviečky do nich dáva Wall.
        for (int i = 0; i < 6; i++) {
            BlockPos n = niche(i);
            set(n.getX(), n.getY(), START - 1, Blocks.CHISELED_POLISHED_BLACKSTONE);
            set(n.getX(), n.getY() - 1, START, Blocks.POLISHED_BLACKSTONE);
            set(n.getX(), n.getY() + 1, START, stair(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Direction.NORTH, true));
            set(n.getX(), n.getY(), START, Blocks.AIR);
        }
        // Koberec k oltáru a dve stupne pod ním.
        for (int z = START + 1; z <= 28; z++) for (int x = -1; x <= 1; x++) set(x, FLOOR + 1, z, x == 0 ? Blocks.PURPLE_CARPET : Blocks.BLACK_CARPET);
        for (int x = -4; x <= 4; x++) for (int z = 29; z < END; z++) {
            set(x, FLOOR + 1, z, z == 29 ? stair(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Direction.SOUTH, false)
                    : Math.abs(x) == 4 ? stair(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, x > 0 ? Direction.WEST : Direction.EAST, false) : (Math.abs(x) == 3 || z == 30 ? Blocks.POLISHED_BLACKSTONE : Blocks.PURPUR_BLOCK).defaultBlockState());
        }
        int y = FLOOR + 2;
        // Trón na dvoch stupňoch, aby bol boh nad oltárom aj nad pápežom.
        for (int x = -1; x <= 1; x++) {
            set(x, y, 34, Blocks.POLISHED_BLACKSTONE_BRICKS);
            set(x, y + 1, 34, x == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState() : stair(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, x > 0 ? Direction.WEST : Direction.EAST, false));
            set(x, y, 33, stair(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Direction.SOUTH, false));
        }
        set(THRONE.getX(), THRONE.getY(), THRONE.getZ(), furniture(CultContent.THRONE.get(), Direction.NORTH));
        set(0, y, 31, furniture(CultContent.ALTAR.get(), Direction.NORTH));
        for (int s = -1; s <= 1; s += 2) {
            set(3 * s, y, 33, furniture(CultContent.CANDELABRUM.get(), Direction.NORTH));
            set(5 * s, FLOOR + 1, 28, furniture(CultContent.CANDELABRUM.get(), Direction.NORTH));
            set(2 * s, FLOOR + 1, 15, furniture(CultContent.CANDELABRUM.get(), Direction.NORTH));
            for (int z = 19; z <= 25; z += 2) if (z != 21) for (int x = 2; x <= 4; x++) set(x * s, FLOOR + 1, z, furniture(CultContent.PEW.get(), Direction.SOUTH));
        }
    }

    /** Mora zo skla na stene za oltárom a ametystové pásy, ktoré ju rámujú. */
    private void moth() {
        for (int s = -1; s <= 1; s += 2) for (int y = FLOOR + 1; y <= -6; y++) set(6 * s, y, END, y % 3 == 0 ? Blocks.AMETHYST_BLOCK : Blocks.CHISELED_POLISHED_BLACKSTONE);
        for (int x = -5; x <= 5; x++) for (int y = FLOOR + 1; y < vault(x); y++) set(x, y, END, Blocks.POLISHED_BLACKSTONE_BRICKS);
        set(0, -8, END - 1, furniture(CultContent.WINDOW.get(), Direction.NORTH));
    }

    /** Dve cely po stranách, kde sa pripravujú ľudia. */
    private void cells() {
        for (int s = -1; s <= 1; s += 2) {
            for (int a = HALL; a <= CELL; a++) for (int z = 20; z <= 25; z++) for (int y = FLOOR; y <= FLOOR + 4; y++) {
                boolean wall = a == CELL || z == 20 || z == 25 || y == FLOOR + 4;
                set(a * s, y, z, y == FLOOR ? (Math.floorMod(a + z, 2) == 0 ? Blocks.PURPUR_BLOCK : Blocks.POLISHED_DEEPSLATE).defaultBlockState() : wall ? smooth(a, y, z) : Blocks.AIR.defaultBlockState());
            }
            for (int z = 20; z <= 25; z += 5) for (int y = FLOOR + 1; y <= FLOOR + 3; y++) set(HALL * s, y, z, pillar(Blocks.POLISHED_BASALT, Direction.Axis.Y));
            for (int z = 21; z <= 24; z++) set(HALL * s, FLOOR + 3, z, stair(Blocks.DEEPSLATE_TILE_STAIRS, z < 23 ? Direction.NORTH : Direction.SOUTH, true));
            for (int z = 22; z <= 23; z++) set((CELL - 1) * s, FLOOR + 1, z, furniture(CultContent.CHAIR.get(), s > 0 ? Direction.WEST : Direction.EAST));
            set((CELL - 1) * s, FLOOR + 1, 21, Blocks.AMETHYST_CLUSTER);
            set((CELL - 1) * s, FLOOR + 1, 24, candles(Blocks.PURPLE_CANDLE, 4));
            set(CELL * s, FLOOR + 2, 22, Blocks.MAGENTA_STAINED_GLASS);
            set(CELL * s, FLOOR + 2, 23, Blocks.PURPLE_STAINED_GLASS);
            for (int z = 22; z <= 23; z++) set((CELL + 1) * s, FLOOR + 2, z, Blocks.PEARLESCENT_FROGLIGHT);
            set(9 * s, FLOOR + 3, 22, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
        }
    }

    // ------------------------------------------------------------------ 3. úroveň: archív

    /** Skrine archívu a kam hľadia; plnia sa jedna po druhej, ako pribúdajú tajomstvá. */
    public static final List<BlockPos> SHELVES = List.of(new BlockPos(11, FLOOR + 1, 34), new BlockPos(10, FLOOR + 1, 34), new BlockPos(12, FLOOR + 1, 34), new BlockPos(9, FLOOR + 1, 34), new BlockPos(13, FLOOR + 1, 34),
            new BlockPos(11, FLOOR + 1, 30), new BlockPos(12, FLOOR + 1, 30), new BlockPos(10, FLOOR + 1, 30), new BlockPos(13, FLOOR + 1, 30));

    /** Časti, ktoré sa kopú až od 3. úrovne. */
    public static boolean later(BlockPos p) { return Math.abs(p.getX()) > HALL && p.getZ() > 25 && p.getY() < 0; }

    private void archive() {
        int x1 = 15, top = FLOOR + 5;
        box(HALL + 1, FLOOR, 29, x1, top, 35, (x, y, z) -> {
            if (y == FLOOR) return (x == x1 || z == 29 || z == 35 ? Blocks.POLISHED_DEEPSLATE : z == 32 ? Blocks.PURPUR_BLOCK : (x & 1) == 0 ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS).defaultBlockState();
            if (x == x1 || z == 29 || z == 35 || y == top) return smooth(x, y, z);
            return Blocks.AIR.defaultBlockState();
        });
        arch(HALL, 31);
        // Trámy na strope, dole koberec a čitateľský pult pod malým oknom.
        for (int x = 9; x <= 14; x += 2) for (int z = 30; z <= 34; z++) set(x, top - 1, z, pillar(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.Z));
        for (int x = 9; x <= 13; x++) set(x, FLOOR + 1, 32, Blocks.PURPLE_CARPET);
        for (BlockPos p : SHELVES) set(p.getX(), p.getY(), p.getZ(), furniture(CultContent.ARCHIVE.get(), p.getZ() > 32 ? Direction.NORTH : Direction.SOUTH).setValue(CryptFurniture.LIT, false));
        set(14, FLOOR + 1, 32, Blocks.LECTERN.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
        for (int z = 31; z <= 33; z++) {
            set(x1, FLOOR + 3, z, z == 32 ? Blocks.MAGENTA_STAINED_GLASS : Blocks.PURPLE_STAINED_GLASS);
            set(x1 + 1, FLOOR + 3, z, Blocks.PEARLESCENT_FROGLIGHT);
        }
        for (int x = 10; x <= 12; x += 2) set(x, top - 1, 32, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
        for (int z : new int[]{30, 34}) set(14, FLOOR + 1, z, candles(Blocks.PURPLE_CANDLE, 4));
    }

    /** Priechod zo siene na mieste jedného okna, tri bloky široký, s oblúkom. */
    private void arch(int x, int mid) {
        for (int z = mid - 1; z <= mid + 1; z++) for (int y = FLOOR; y <= -6; y++) {
            boolean open = y > FLOOR && y < FLOOR + 4;
            set(x, y, z, y == FLOOR ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : !open ? smooth(x, y, z) : y == FLOOR + 3 && z != mid ? stair(Blocks.DEEPSLATE_TILE_STAIRS, z < mid ? Direction.NORTH : Direction.SOUTH, true) : Blocks.AIR.defaultBlockState());
        }
    }

    // ------------------------------------------------------------------ 4. úroveň: kabinet kardinála

    /** Podstavce štyroch mocí v poradí {@link Cult.Power}. */
    public static final List<BlockPos> POWERS = List.of(new BlockPos(-9, FLOOR + 1, 34), new BlockPos(-13, FLOOR + 1, 34), new BlockPos(-9, FLOOR + 1, 30), new BlockPos(-13, FLOOR + 1, 30));

    /** Zrkadlo archívu na druhej strane siene: purpurové steny, v rohoch štyri podstavce, medzi nimi kardinál. */
    private void cabinet() {
        int top = FLOOR + 5;
        box(-15, FLOOR, 29, -HALL - 1, top, 35, (x, y, z) -> {
            boolean end = x == -15, side = z == 29 || z == 35;
            if (y == FLOOR) return (end || side ? Blocks.POLISHED_DEEPSLATE : z == 32 ? Blocks.CHISELED_POLISHED_BLACKSTONE : (x + z & 1) == 0 ? Blocks.PURPUR_BLOCK : Blocks.POLISHED_BLACKSTONE).defaultBlockState();
            if (y == top) return smooth(x, y, z);
            if (end || side) return y == FLOOR + 1 || y == top - 1 ? Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : side && (x == -9 || x == -13) ? Blocks.AMETHYST_BLOCK.defaultBlockState() : x == -11 || end && z != 32 ? Blocks.PURPUR_PILLAR.defaultBlockState() : Blocks.POLISHED_BLACKSTONE.defaultBlockState();
            return Blocks.AIR.defaultBlockState();
        });
        arch(-HALL, 31);
        for (Cult.Power p : Cult.Power.values()) {
            BlockPos at = POWERS.get(p.ordinal());
            set(at.getX(), at.getY(), at.getZ(), furniture(CultContent.EMBLEMS.get(p.ordinal()).get(), at.getZ() > 32 ? Direction.NORTH : Direction.SOUTH).setValue(CryptFurniture.LIT, false));
        }
        for (int x = -13; x <= -9; x++) set(x, FLOOR + 1, 32, x == -11 ? Blocks.MAGENTA_CARPET : Blocks.PURPLE_CARPET);
        for (int x = -13; x <= -9; x += 4) set(x, top - 1, 32, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
        for (int z = 30; z <= 34; z += 4) set(-11, FLOOR + 1, z, z == 34 ? Blocks.AIR.defaultBlockState() : candles(Blocks.PURPLE_CANDLE, 4));
        // Na čelnej stene svieti sklená mozaika; na 5. úrovni ju nahradí priechod do siene zasadnutí.
        for (int z = 31; z <= 33; z++) for (int y = FLOOR + 2; y <= FLOOR + 3; y++) {
            set(-15, y, z, z == 32 ? Blocks.MAGENTA_STAINED_GLASS : Blocks.PURPLE_STAINED_GLASS);
            if (level == 4) set(-16, y, z, Blocks.PEARLESCENT_FROGLIGHT);
        }
    }

    // ------------------------------------------------------------------ 5. úroveň: sieň zasadnutí

    /** Stred okrúhleho stola. */
    public static final BlockPos TABLE = new BlockPos(-21, FLOOR + 1, 32);

    /** Osemboká sieň s kupolou: okolo stola sedem kresiel, po jednom za každého boha, na čele stojí arcikardinál. */
    private void council() {
        int cx = TABLE.getX(), cz = TABLE.getZ(), r = 5;
        box(cx - r, FLOOR, cz - r, cx + r, -3, cz + r, (x, y, z) -> {
            int a = Math.abs(x - cx), b = Math.abs(z - cz), d = Math.max(Math.max(a, b), a + b - 3), top = d < 3 ? -3 : d < 4 ? -4 : -5;
            if (d > r || y > top) return null;
            if (y == FLOOR) return (d == r ? Blocks.POLISHED_DEEPSLATE : d == 4 ? Blocks.POLISHED_BLACKSTONE_BRICKS : d == 3 ? Blocks.PURPUR_BLOCK : (x + z & 1) == 0 ? Blocks.POLISHED_BLACKSTONE : Blocks.CRYING_OBSIDIAN).defaultBlockState();
            if (y == top) return d == 0 ? Blocks.AMETHYST_BLOCK.defaultBlockState() : smooth(x, y, z);
            if (d < r) return Blocks.AIR.defaultBlockState();
            boolean corner = a + b == r + 3 && a != b;
            if (corner) return y == FLOOR + 1 || y == -6 ? Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState() : pillar(Blocks.POLISHED_BASALT, Direction.Axis.Y);
            boolean pane = y > FLOOR + 1 && y < -6 && b == r && a < 2;
            return pane ? (a == 0 ? Blocks.MAGENTA_STAINED_GLASS : Blocks.PURPLE_STAINED_GLASS).defaultBlockState() : y == FLOOR + 1 || y == -6 ? Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : smooth(x, y, z);
        });
        // Svetlo za sklom na oboch bokoch.
        for (int s = -1; s <= 1; s += 2) for (int x = cx - 1; x <= cx + 1; x++) for (int y = FLOOR + 2; y < -6; y++) set(x, y, cz + s * (r + 1), y % 2 == 0 ? Blocks.PEARLESCENT_FROGLIGHT : Blocks.AMETHYST_BLOCK);
        // Mora z ametystu na čelnej stene za arcikardinálom.
        for (int[] m : new int[][]{{0, 2}, {0, 3}, {1, 3}, {-1, 3}, {1, 4}, {-1, 4}}) set(cx - r, FLOOR + m[1], cz + m[0], Blocks.AMETHYST_BLOCK);
        // Priechod z kabinetu cez jeho čelnú stenu.
        for (int x = -16; x <= -15; x++) arch(x, cz);
        set(cx, TABLE.getY(), cz, furniture(CultContent.COUNCIL.get(), Direction.NORTH));
        chair(cx + 1, cz - 3, Direction.SOUTH);
        chair(cx - 1, cz - 3, Direction.SOUTH);
        chair(cx + 1, cz + 3, Direction.NORTH);
        chair(cx - 1, cz + 3, Direction.NORTH);
        chair(cx + 3, cz - 2, Direction.WEST);
        chair(cx + 3, cz + 2, Direction.WEST);
        chair(cx - 3, cz + 2, Direction.EAST);
        set(cx - 3, TABLE.getY(), cz - 2, furniture(CultContent.CANDELABRUM.get(), Direction.EAST));
        for (int s = -1; s <= 1; s += 2) set(cx + 2 * s, -5, cz, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
    }

    private void chair(int x, int z, Direction look) { set(x, FLOOR + 1, z, furniture(CultContent.CHAIR.get(), look)); }

    /** Všetko, čo výkop všetkých úrovní zaberie pod zemou. */
    public static List<BlockPos> underground() {
        List<BlockPos> l = new ArrayList<>(of(1, God.FOUNDER).keySet());
        l.addAll(of(Cult.LEVELS, God.FOUNDER).keySet());
        l.removeIf(p -> p.getY() >= 0);
        return l;
    }
}
