package sk.realms.elite.astral;

import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import sk.realms.elite.core.Akuma;

/**
 * Svet v hlave človeka, ktorému Argos ponúka podobu: každý akuma má vlastný, pevný (docs/elite/13). Stojí za hosťom na čiernej podlahe
 * Intrusion; x rastie doprava od Argosa, z dozadu za hosťa, y od podlahy.
 */
final class Stages {
    /** Polomer plochy, ktorú scéna smie použiť, a jej výška. */
    static final int WIDE = 28, TALL = 22;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private final ServerLevel level;
    private final BlockPos mid;
    private final Random random = new Random(7);

    private Stages(ServerLevel level, BlockPos mid) {
        this.level = level;
        this.mid = mid;
    }

    /** Podlaha je zase čierna a okolo nič. */
    static void clear(ServerLevel level, BlockPos mid) {
        BlockState black = Blocks.BLACK_CONCRETE.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(mid.offset(-WIDE, 0, -WIDE), mid.offset(WIDE, TALL, WIDE))) {
            BlockState to = p.getY() == mid.getY() ? black : air;
            if (level.getBlockState(p) != to) level.setBlock(p, to, FLAGS);
        }
    }

    static void build(ServerLevel level, BlockPos mid, Akuma k) {
        clear(level, mid);
        Stages s = new Stages(level, mid);
        switch (k) {
            case MONTECRISTO -> s.chess();
            case STRINGS -> s.theatre();
            case FROSTBITE -> s.lake();
            case GORGON -> s.statues();
            case STITCHED -> s.tailor();
            case HYDE -> s.mirror();
            case VERBATIM -> s.promises();
            case UNDERTOW -> s.seabed();
            case PLUSONE -> s.feast();
            case FREEFALL -> s.falling();
            case SISYPHUS -> s.hill();
            case GOVERNESS -> s.school();
            case BRIDE -> s.aisle();
            case MARTYR -> s.cell();
            case MAJORITY -> s.crowd();
            case OVERTIME -> s.clock();
            case REMATCH -> s.ring();
            case FORECAST -> s.storm();
            case POSTSCRIPT -> s.letters();
            case BLACKOUT -> s.street();
            case BLUEPRINT -> s.drawing();
            default -> { }
        }
    }

    // ------------------------------------------------------------------ štetce

    private void put(int x, int y, int z, BlockState b) {
        // Miesto, kde stoja oni dvaja, ostáva vždy voľné.
        if (y > 0 && y < 4 && Math.abs(x) < 3 && z < 2 && z > -7) return;
        if (Math.abs(x) <= WIDE && Math.abs(z) <= WIDE - 3 && y >= 0 && y <= TALL) level.setBlock(mid.offset(x, y, -3 - z), b, FLAGS);
    }

    private void put(int x, int y, int z, Block b) { put(x, y, z, b.defaultBlockState()); }

    private void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block b) { for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) put(x, y, z, b); }

    private void floor(java.util.function.BiFunction<Integer, Integer, Block> of, int r) {
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) if (x * x + z * z <= r * r) {
            Block b = of.apply(x, z);
            if (b != null) level.setBlock(mid.offset(x, 0, -z), b.defaultBlockState(), FLAGS);
        }
    }

    private static BlockState stair(Block b, Direction facing) { return b.defaultBlockState().setValue(StairBlock.FACING, facing); }

    private static BlockState candle(Block b, int n) { return b.defaultBlockState().setValue(CandleBlock.CANDLES, n).setValue(CandleBlock.LIT, true); }

    private void ball(int x, int y, int z, float r, Block... of) {
        for (int i = -(int) r; i <= r; i++) for (int j = -(int) r; j <= r; j++) for (int k = -(int) r; k <= r; k++) if (i * i + j * j + k * k <= r * r) put(x + i, y + j, z + k, of[random.nextInt(of.length)]);
    }

    /** Postava z kameňa: nohy, trup a hlava. */
    private void figure(int x, int y, int z, Block body, Block head) {
        put(x, y, z, body);
        put(x, y + 1, z, body);
        put(x, y + 2, z, head);
    }

    // ------------------------------------------------------------------ scény

    /** Šachovnica a figúry väčšie než ľudia. */
    private void chess() {
        floor((x, z) -> (Math.floorDiv(x, 3) + Math.floorDiv(z, 3) & 1) == 0 ? Blocks.BONE_BLOCK : Blocks.BLACK_CONCRETE, 20);
        int[][] at = {{-13, 5}, {-7, 9}, {-1, 12}, {5, 9}, {11, 5}, {-13, -4}, {14, -4}};
        for (int i = 0; i < at.length; i++) {
            Block b = i % 2 == 0 ? Blocks.QUARTZ_BLOCK : Blocks.POLISHED_BLACKSTONE;
            int x = at[i][0], z = at[i][1], h = i == 2 ? 9 : 5 + i % 3;
            fill(x - 1, 1, z - 1, x + 1, 1, z + 1, b);
            fill(x, 2, z, x, h, z, b);
            fill(x - 1, h, z - 1, x + 1, h, z + 1, b);
            put(x, h + 1, z, i == 2 ? Blocks.GOLD_BLOCK : b);
            if (i == 2) for (int d = -1; d <= 1; d += 2) {
                put(x + d, h + 1, z, Blocks.GOLD_BLOCK);
                put(x, h + 2, z, Blocks.GOLD_BLOCK);
            }
        }
    }

    /** Javisko, opona a povrazy visiace odniekiaľ zhora. */
    private void theatre() {
        fill(-11, 1, 5, 11, 1, 14, Blocks.DARK_OAK_PLANKS);
        fill(-12, 1, 4, 12, 1, 4, Blocks.STRIPPED_DARK_OAK_LOG);
        for (int x = -12; x <= 12; x++) {
            int open = Math.abs(x) > 7 ? 1 : 11 - (Math.abs(x) + x * x % 3) / 2;
            for (int y = open + 1; y <= 13; y++) put(x, y, 6 + (x & 1), y == open + 1 && open > 1 ? Blocks.GOLD_BLOCK : Blocks.BLACK_WOOL);
        }
        fill(-13, 14, 6, 13, 14, 7, Blocks.GOLD_BLOCK);
        for (int i = 0; i < 9; i++) for (int y = 5 + i % 4; y <= TALL; y++) put(-6 + i * 3 / 2, y, 9 + i % 3, Blocks.IRON_CHAIN);
        for (int x = -10; x <= 10; x += 4) put(x, 2, 5, candle(Blocks.WHITE_CANDLE, 2));
    }

    /** Zamrznuté jazero a ľadové ihlice. */
    private void lake() {
        floor((x, z) -> (x * 7 + z * 13 & 15) == 0 ? Blocks.SNOW_BLOCK : (x + z * 3 & 7) == 0 ? Blocks.BLUE_ICE : Blocks.PACKED_ICE, 22);
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * i / 15;
            int x = (int) (Math.cos(a) * 17), z = (int) (Math.sin(a) * 14) - 1, h = 4 + random.nextInt(8);
            fill(x - 1, 1, z, x + 1, h / 2, z, Blocks.PACKED_ICE);
            fill(x, 1, z - 1, x, h, z, Blocks.PACKED_ICE);
            put(x, h + 1, z, Blocks.BLUE_ICE);
        }
        put(0, 1, 9, Blocks.SEA_LANTERN);
        ball(0, 3, 9, 2.4F, Blocks.BLUE_ICE);
    }

    /** Záhrada ľudí, ktorí sa pozreli. */
    private void statues() {
        for (int row = 0; row < 4; row++) for (int i = -4; i <= 4; i++) {
            int x = i * 4 + (row & 1) * 2, z = 3 + row * 4;
            if (Math.abs(x) < 3 && row == 0) continue;
            put(x, 1, z, Blocks.STONE_BRICK_SLAB);
            figure(x, 2, z, (i + row & 1) == 0 ? Blocks.ANDESITE_WALL : Blocks.STONE_BRICK_WALL, Blocks.SMOOTH_STONE);
        }
        for (int x = -16; x <= 16; x += 8) {
            fill(x, 1, 18, x, 9, 18, Blocks.QUARTZ_PILLAR);
            put(x, 10, 18, Blocks.CHISELED_QUARTZ_BLOCK);
        }
        fill(-17, 11, 18, 17, 11, 18, Blocks.SMOOTH_QUARTZ);
    }

    /** Krajčírska dielňa: štôčky látky a ihla vysoká ako dom. */
    private void tailor() {
        Block[] cloth = {Blocks.WHITE_WOOL, Blocks.BROWN_WOOL, Blocks.GRAY_WOOL, Blocks.PURPLE_WOOL, Blocks.LIGHT_GRAY_WOOL, Blocks.BLACK_WOOL};
        for (int i = 0; i < 9; i++) for (int y = 0; y < 3 + i % 3; y++) fill(-14 + i * 3, 1 + y, 10, -13 + i * 3, 1 + y, 13, cloth[(i + y * 2) % cloth.length]);
        fill(-8, 1, 5, -4, 1, 7, Blocks.SPRUCE_PLANKS);
        fill(4, 1, 5, 8, 1, 7, Blocks.SPRUCE_PLANKS);
        put(-6, 2, 6, Blocks.LOOM);
        put(6, 2, 6, Blocks.LOOM);
        // Ihla s niťou.
        for (int y = 1; y <= 16; y++) put(12 - y / 3, y, 8, y > 13 ? Blocks.IRON_BLOCK : Blocks.IRON_BARS);
        put(6, 16, 8, Blocks.IRON_BLOCK);
        for (int i = 0; i < 18; i++) put(6 - i, 15 - (int) (Math.sin(i / 17.0 * Math.PI) * 5), 8, Blocks.PURPLE_WOOL);
        put(-6, 3, 7, candle(Blocks.WHITE_CANDLE, 3));
        put(7, 2, 5, candle(Blocks.WHITE_CANDLE, 3));
    }

    /** Zrkadlo, v ktorom stojí ten druhý. */
    private void mirror() {
        for (int x = -6; x <= 6; x++) for (int y = 1; y <= 13; y++) {
            double d = Math.pow(x / 6.0, 2) + Math.pow((y - 7) / 6.5, 2);
            if (d > 1.05) continue;
            put(x, y, 8, d > 0.72 ? Blocks.GOLD_BLOCK : Blocks.TINTED_GLASS);
            if (d <= 0.72) put(x, y, 9, y < 9 && Math.abs(x) < 3 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN);
        }
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 4; i++) {
            fill(s * (8 + i * 2), 1, 8 - i * 2, s * (8 + i * 2), 6 - i, 8 - i * 2, Blocks.TINTED_GLASS);
            put(s * (7 + i * 2), 1, 7 - i * 2, candle(Blocks.PURPLE_CANDLE, 2 + i % 2));
        }
    }

    /** Steny popísané sľubmi, z ktorých niektoré už padajú. */
    private void promises() {
        for (int i = 0; i < 7; i++) {
            int x = -18 + i * 6, h = 8 + i * 5 % 6;
            for (int a = 0; a < 5; a++) for (int y = 1; y <= h; y++) {
                boolean line = y % 2 == 0 && a > 0 && a < 4 - (y * 3 + i) % 3;
                put(x + a, y, 8 + Math.abs(i - 3) * -1 + (i % 3 == 1 ? y / 3 : 0), line ? Blocks.BLACK_CONCRETE : Blocks.CALCITE);
            }
        }
        for (int i = 0; i < 26; i++) put(random.nextInt(29) - 14, 1, random.nextInt(9) - 2, Blocks.CALCITE);
        for (int x = -12; x <= 12; x += 6) put(x, 1, 3, candle(Blocks.WHITE_CANDLE, 1));
    }

    /** Dno mora s vrakom a hladinou, ktorá je príliš vysoko. */
    private void seabed() {
        floor((x, z) -> (x * 5 + z * 11 & 7) < 5 ? Blocks.SMOOTH_SANDSTONE : Blocks.ANDESITE, 22);
        fill(-18, 18, -14, 18, 18, 20, Blocks.BLUE_STAINED_GLASS);
        for (int i = 0; i < 14; i++) {
            int y = 1 + Math.abs(i - 7) / 3;
            fill(-12 + i, y, 8 + i / 4, -12 + i, y + 2, 8 + i / 4, Blocks.DARK_OAK_PLANKS);
            fill(-12 + i, y, 13 - i / 5, -12 + i, y + 1 + i % 2, 13 - i / 5, Blocks.DARK_OAK_PLANKS);
        }
        for (int y = 3; y <= 13; y++) put(-5 + y / 4, y, 11, Blocks.STRIPPED_DARK_OAK_LOG);
        fill(-7, 9, 11, 2, 9, 11, Blocks.DARK_OAK_FENCE);
        for (int i = 0; i < 12; i++) put(random.nextInt(30) - 15, 1, random.nextInt(16) - 2, i % 2 == 0 ? Blocks.DEAD_BRAIN_CORAL_BLOCK : Blocks.DEAD_HORN_CORAL_BLOCK);
        for (int[] a : new int[][] {{9, 6}, {-14, 3}, {13, 12}}) put(a[0], 1, a[1], Blocks.SEA_LANTERN);
        // Kotva.
        fill(10, 1, 9, 10, 7, 9, Blocks.IRON_BLOCK);
        fill(8, 2, 9, 12, 2, 9, Blocks.IRON_BLOCK);
        fill(9, 6, 9, 11, 6, 9, Blocks.IRON_BLOCK);
        for (int y = 8; y <= 17; y++) put(10, y, 9, Blocks.IRON_CHAIN);
    }

    /** Stôl, ktorý nemá koniec, a jedna prázdna stolička. */
    private void feast() {
        for (int z = 3; z <= 24; z++) {
            fill(-1, 1, z, 1, 1, z, Blocks.QUARTZ_BLOCK);
            for (int s = -1; s <= 1; s += 2) if (z % 2 == 0) {
                put(s * 3, 1, z, stair(z == 4 && s == 1 ? Blocks.QUARTZ_STAIRS : Blocks.DARK_OAK_STAIRS, s > 0 ? Direction.EAST : Direction.WEST));
                if (z != 4 || s != 1) {
                    put(s * 3, 2, z, Blocks.GRAY_WOOL);
                    put(s * 3, 3, z, Blocks.BONE_BLOCK);
                }
            }
            if (z % 3 == 0) put(0, 2, z, candle(Blocks.WHITE_CANDLE, 1 + z % 4));
            else if (z % 3 == 1) put(z % 2, 2, z, Blocks.CAKE);
        }
        for (int s = -1; s <= 1; s += 2) for (int z = 2; z <= 22; z += 5) {
            fill(s * 8, 1, z, s * 8, 9, z, Blocks.DARK_OAK_LOG);
            put(s * 8, 6, z - 1, Blocks.GOLD_BLOCK);
        }
    }

    /** Dom, v ktorom sú schody hore aj dolu nohami. */
    private void falling() {
        for (int f = 0; f < 5; f++) {
            int x = -14 + f * 7, base = 1 + f * 3 % 7;
            for (int i = 0; i < 7; i++) {
                put(x + i - 3, base + i, 8 + f % 3 * 3, stair(Blocks.SPRUCE_STAIRS, Direction.EAST));
                put(x + i - 3, TALL - 1 - i - f % 2, 6 + f % 3 * 3, stair(Blocks.SPRUCE_STAIRS, Direction.EAST).setValue(StairBlock.HALF, Half.TOP));
            }
            fill(x - 1, base + 7, 7 + f % 3 * 3, x + 5, base + 7, 9 + f % 3 * 3, Blocks.SPRUCE_PLANKS);
            put(x, base + 6, 8 + f % 3 * 3, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        fill(-16, TALL, 3, 16, TALL, 18, Blocks.SPRUCE_PLANKS);
        for (int x = -12; x <= 12; x += 8) {
            fill(x, TALL - 1, 5, x + 2, TALL - 1, 5, Blocks.BOOKSHELF);
            put(x + 1, TALL - 2, 5, Blocks.BOOKSHELF);
        }
    }

    /** Kopec a balvan, ktorý sa vždy skotúľa späť. */
    private void hill() {
        for (int x = -18; x <= 18; x++) for (int z = 2; z <= 24; z++) {
            int h = (int) (12 - Math.abs(z - 15) * 0.9 - x * x / 24.0 + Math.sin(x * 1.3 + z) * 0.7);
            for (int y = 1; y <= Math.min(h, 12); y++) put(x, y, z, y == h && Math.abs(x) > 1 ? Blocks.COARSE_DIRT : Math.abs(x) <= 1 && y == h ? Blocks.GRAVEL : Blocks.STONE);
        }
        ball(0, 13, 12, 3.6F, Blocks.ANDESITE, Blocks.STONE, Blocks.COBBLESTONE);
    }

    /** Trieda s tabuľami popísanými jednou vetou. */
    private void school() {
        for (int b = -1; b <= 1; b++) {
            int x = b * 11, z = 11 - Math.abs(b) * 3;
            fill(x - 5, 2, z, x + 5, 9, z, Blocks.STRIPPED_SPRUCE_LOG);
            fill(x - 4, 3, z - 1, x + 4, 8, z - 1, Blocks.BLACK_CONCRETE);
            for (int y = 4; y <= 8; y += 2) for (int i = -3; i <= 3 - (y + b) % 3; i++) put(x + i, y, z - 1, Blocks.CALCITE);
        }
        for (int r = 0; r < 3; r++) for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 2; i++) {
            put(s * (5 + i * 5), 1, 5 - r * 3, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
            put(s * (5 + i * 5), 1, 4 - r * 3, stair(Blocks.SPRUCE_STAIRS, Direction.SOUTH));
        }
        put(5, 2, 5, candle(Blocks.WHITE_CANDLE, 2));
        put(-5, 2, 5, candle(Blocks.WHITE_CANDLE, 2));
    }

    /** Kostolná ulička, na konci ktorej nikto nečaká. */
    private void aisle() {
        for (int z = 1; z <= 18; z++) fill(-1, 1, z, 1, 1, z, Blocks.WHITE_CARPET);
        for (int z = 2; z <= 14; z += 3) for (int s = -1; s <= 1; s += 2) {
            for (int i = 3; i <= 8; i++) put(s * i, 1, z, stair(Blocks.SPRUCE_STAIRS, Direction.NORTH));
            put(s * 2, 1, z, Blocks.QUARTZ_PILLAR);
            put(s * 2, 2, z, candle(Blocks.WHITE_CANDLE, 3));
        }
        for (int s = -1; s <= 1; s += 2) fill(s * 6, 1, 19, s * 6, 9, 20, Blocks.QUARTZ_PILLAR);
        for (int i = 0; i <= 12; i++) put(i - 6, 9 + (int) Math.round(Math.sin(i / 12.0 * Math.PI) * 5), 19, Blocks.SMOOTH_QUARTZ);
        fill(-1, 1, 19, 1, 1, 20, Blocks.CHISELED_QUARTZ_BLOCK);
        for (int i = 0; i < 40; i++) put(random.nextInt(17) - 8, 1, random.nextInt(18), Blocks.PINK_PETALS);
    }

    /** Cela s jediným lúčom svetla. */
    private void cell() {
        for (int x = -7; x <= 7; x++) for (int y = 1; y <= 9; y++) {
            put(x, y, 7, x > -4 && x < 4 && y > 5 && y < 9 ? Blocks.IRON_BARS : (x * 3 + y * 5 & 7) == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS);
        }
        for (int s = -1; s <= 1; s += 2) for (int z = -5; z <= 6; z++) for (int y = 1; y <= 7; y++) if (z % 2 == 0 || y == 7) put(s * 7, y, z, y == 7 ? Blocks.STONE_BRICKS : Blocks.IRON_BARS);
        fill(-3, 6, 9, 3, 8, 9, Blocks.SEA_LANTERN);
        for (int s = -1; s <= 1; s += 2) for (int y = 4; y <= 8; y++) put(s * 5, y, 6, Blocks.IRON_CHAIN);
        fill(4, 1, 5, 6, 1, 6, Blocks.HAY_BLOCK);
    }

    /** Dav bez tvárí, stupeň nad stupňom. */
    private void crowd() {
        for (int r = 0; r < 6; r++) {
            fill(-18, 1, 4 + r * 2, 18, 1 + r, 5 + r * 2, Blocks.GRAY_CONCRETE);
            for (int x = -17 + r % 2; x <= 17; x += 2) figure(x, 2 + r, 4 + r * 2, (x + r) % 5 == 0 ? Blocks.BLACK_WOOL : Blocks.GRAY_WOOL, Blocks.BONE_BLOCK);
        }
        for (int s = -1; s <= 1; s += 2) for (int z = -8; z <= 2; z += 2) figure(s * (9 + z % 3), 1, z, Blocks.GRAY_WOOL, Blocks.BONE_BLOCK);
        // Urna.
        fill(4, 1, 1, 5, 2, 2, Blocks.QUARTZ_BLOCK);
        put(4, 3, 1, Blocks.GOLD_BLOCK);
    }

    /** Ciferník, ktorého ručičky ukazujú minútu pred dvanástou. */
    private void clock() {
        for (int x = -10; x <= 10; x++) for (int y = -10; y <= 10; y++) {
            double d = Math.sqrt(x * x + y * y);
            if (d <= 10.4) put(x, 11 + y, 10, d > 9.2 ? Blocks.GOLD_BLOCK : Blocks.CALCITE);
        }
        for (int i = 0; i < 12; i++) put((int) Math.round(Math.sin(i * Math.PI / 6) * 8), 11 + (int) Math.round(Math.cos(i * Math.PI / 6) * 8), 9, i % 3 == 0 ? Blocks.GOLD_BLOCK : Blocks.BLACK_CONCRETE);
        for (int i = 0; i <= 7; i++) put(-i / 4, 11 + i, 9, Blocks.BLACK_CONCRETE);
        for (int i = 0; i <= 4; i++) put(0, 11 + i, 8, Blocks.BLACK_CONCRETE);
        ball(-13, 2, 4, 2.2F, Blocks.GOLD_BLOCK);
        ball(13, 3, 5, 3.2F, Blocks.COPPER_BLOCK, Blocks.CUT_COPPER);
    }

    /** Ring pod svetlami a tabuľa, na ktorej sa skóre nikdy nezmení. */
    private void ring() {
        floor((x, z) -> Math.abs(x) <= 8 && z >= -6 && z <= 9 ? Blocks.CALCITE : null, 14);
        for (int s = -1; s <= 1; s += 2) for (int z : new int[] {-9, 6}) {
            fill(s * 8, 1, z, s * 8, 4, z, Blocks.IRON_BLOCK);
            fill(s * 8, 10, z, s * 8, 10, z, Blocks.SEA_LANTERN);
        }
        for (int y = 2; y <= 4; y += 2) {
            for (int x = -7; x <= 7; x++) put(x, y, 6, Blocks.IRON_CHAIN.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
            for (int s = -1; s <= 1; s += 2) for (int z = -8; z <= 5; z++) put(s * 8, y, z, Blocks.IRON_CHAIN.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        }
        fill(-9, 7, 12, 9, 14, 12, Blocks.BLACK_CONCRETE);
        for (int i = -1; i <= 1; i++) {
            fill(i * 5 - 1, 8, 11, i * 5 + 1, 13, 11, Blocks.CALCITE);
            fill(i * 5, 9, 11, i * 5, 12, 11, Blocks.BLACK_CONCRETE);
        }
    }

    /** Oko búrky. */
    private void storm() {
        for (int i = 0; i < 220; i++) {
            double a = i * 0.41, r = 13 + Math.sin(i * 1.7) * 4;
            int y = 4 + i / 16;
            put((int) (Math.cos(a) * r), y, 5 + (int) (Math.sin(a) * r), i % 3 == 0 ? Blocks.GRAY_WOOL : i % 3 == 1 ? Blocks.LIGHT_GRAY_WOOL : Blocks.GRAY_CONCRETE);
        }
        for (int b = 0; b < 3; b++) {
            int x = -9 + b * 9, z = 9 + b % 2 * 3;
            for (int y = TALL - 2; y > 0; y--) {
                if (y % 4 == 0) x += y % 8 == 0 ? 1 : -1;
                put(x, y, z, y % 4 == 0 ? Blocks.SEA_LANTERN : Blocks.PEARLESCENT_FROGLIGHT);
            }
        }
        fill(6, 1, 4, 6, 7, 4, Blocks.STRIPPED_SPRUCE_LOG);
        put(6, 8, 4, Blocks.LIGHTNING_ROD);
    }

    /** Vír listov, ktoré nikto neotvoril. */
    private void letters() {
        for (int i = 0; i < 190; i++) {
            double a = i * 0.37, r = 5 + i * 0.075;
            put((int) (Math.cos(a) * r), 2 + i / 11, 6 + (int) (Math.sin(a) * r), i % 5 == 0 ? Blocks.SMOOTH_QUARTZ_SLAB : i % 5 == 1 ? Blocks.BIRCH_TRAPDOOR : Blocks.WHITE_CARPET);
        }
        for (int x = -12; x <= 12; x += 3) for (int y = 1; y <= 5 + Math.abs(x) / 3; y++) fill(x, y, 16, x + 1, y, 16, y % 2 == 0 ? Blocks.BARREL : Blocks.CHISELED_BOOKSHELF);
        fill(4, 1, 3, 5, 3, 4, Blocks.BLUE_CONCRETE);
        put(4, 4, 3, Blocks.GOLD_BLOCK);
    }

    /** Ulica, kde svieti posledná lampa. */
    private void street() {
        floor((x, z) -> Math.abs(x) <= 5 ? (x + z & 1) == 0 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE_TILES : null, 24);
        for (int z = 1; z <= 22; z += 5) for (int s = -1; s <= 1; s += 2) {
            fill(s * 6, 1, z, s * 6, 5, z, Blocks.POLISHED_BLACKSTONE_WALL);
            put(s * 6, 6, z, z == 6 && s == 1 ? Blocks.SHROOMLIGHT : Blocks.BLACK_STAINED_GLASS);
            put(s * 6, 7, z, Blocks.POLISHED_BLACKSTONE_SLAB);
        }
        for (int s = -1; s <= 1; s += 2) for (int z = 0; z <= 20; z += 7) for (int y = 1; y <= 9 + (z + s) % 3; y++) for (int i = 0; i < 6; i++) put(s * 10, y, z + i, y % 4 == 2 && i % 3 == 1 ? Blocks.BLACK_STAINED_GLASS : Blocks.POLISHED_DEEPSLATE);
    }

    /** Výkres: biele čiary domu, ktorý má cudzí podpis. */
    private void drawing() {
        floor((x, z) -> x % 4 == 0 || z % 4 == 0 ? Blocks.LIGHT_BLUE_CONCRETE : Blocks.BLUE_CONCRETE, 24);
        for (int x : new int[] {-9, 9}) for (int z : new int[] {5, 17}) fill(x, 1, z, x, 8, z, Blocks.WHITE_CONCRETE);
        for (int y : new int[] {1, 8}) {
            for (int z : new int[] {5, 17}) for (int x = -9; x <= 9; x++) if (y == 8 || Math.abs(x) > 1) put(x, y, z, Blocks.WHITE_CONCRETE);
            for (int x : new int[] {-9, 9}) fill(x, y, 5, x, y, 17, Blocks.WHITE_CONCRETE);
        }
        for (int i = 0; i <= 9; i++) for (int s = -1; s <= 1; s += 2) for (int z : new int[] {5, 17}) put(s * (9 - i), 8 + i * 2 / 3, z, Blocks.WHITE_CONCRETE);
        fill(0, 14, 5, 0, 14, 17, Blocks.WHITE_CONCRETE);
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 3; i++) {
            put(s * (4 + i), 3, 5, Blocks.WHITE_CONCRETE);
            put(s * (4 + i), 6, 5, Blocks.WHITE_CONCRETE);
            put(s * 4, 4 + i % 2, 5, Blocks.WHITE_CONCRETE);
            put(s * 6, 4 + i % 2, 5, Blocks.WHITE_CONCRETE);
        }
        fill(-1, 1, 5, -1, 5, 5, Blocks.WHITE_CONCRETE);
        fill(1, 1, 5, 1, 5, 5, Blocks.WHITE_CONCRETE);
        // Pero, ktorým sa pod dom podpísal niekto iný.
        for (int i = 0; i < 12; i++) put(12 + i / 3, 1 + i, 6, i < 2 ? Blocks.BLACK_CONCRETE : Blocks.GOLD_BLOCK);
    }
}
