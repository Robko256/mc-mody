package sk.realms.religion.crypt;

import java.util.LinkedHashMap;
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
import sk.realms.religion.content.CryptFurniture;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.core.God;

/**
 * Obchod so sviečkami, za ktorého závesom sedí biskup. Počiatok je zem pred dverami, +z vedie dnu, +x doľava (ako {@link CryptPlan}).
 * Vpredu predajňa s výkladmi, vzadu tajná pracovňa; hrázdený dom so štítom do ulice, aby medzi mestskými domami nevytŕčal.
 */
public final class ShopPlan {
    /** Polovica šírky a zadná stena; strecha presahuje o blok. */
    public static final int HALF = 4, BACK = 13, WALL = 7;
    public static final CryptPlan.Stand BISHOP = new CryptPlan.Stand(.5, 1.5, 11.7, -1), GUARD = new CryptPlan.Stand(3.4, 1, 9.2, -1), SELLER = new CryptPlan.Stand(-.9, 1, 6.4, -1);

    private final Map<BlockPos, BlockState> out = new LinkedHashMap<>();

    private ShopPlan() {
    }

    /** Je bod v tajnej pracovni za závesom? */
    public static boolean back(double x, double y, double z) { return y > .5 && y < 4 && z > WALL + 1 && z < BACK && Math.abs(x - .5) < HALF - .5; }

    private void set(int x, int y, int z, BlockState s) {
        BlockPos p = new BlockPos(x, y, z);
        out.remove(p);
        out.put(p, s);
    }

    private void set(int x, int y, int z, Block b) { set(x, y, z, b.defaultBlockState()); }

    private static BlockState log(Direction.Axis a) { return Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, a); }

    private static BlockState stair(Block b, Direction up, boolean top) { return b.defaultBlockState().setValue(StairBlock.FACING, up).setValue(StairBlock.HALF, top ? Half.TOP : Half.BOTTOM); }

    private static BlockState candles(Block b, int n) { return b.defaultBlockState().setValue(CandleBlock.CANDLES, n).setValue(CandleBlock.LIT, true); }

    private static BlockState pane(Block b, boolean alongX) {
        BlockState s = b.defaultBlockState();
        return alongX ? s.setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.WEST, true) : s.setValue(BlockStateProperties.NORTH, true).setValue(BlockStateProperties.SOUTH, true);
    }

    private static BlockState furniture(Block b, Direction face) { return b.defaultBlockState().setValue(CryptFurniture.FACING, face); }

    private static BlockState hanging() { return Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true); }

    public static Map<BlockPos, BlockState> of(God god) {
        ShopPlan p = new ShopPlan();
        p.house();
        p.roof();
        p.front();
        p.shop();
        p.study();
        return Style.dress(p.out, god);
    }

    private void house() {
        for (int x = -HALF; x <= HALF; x++) for (int z = 1; z <= BACK; z++) {
            boolean ex = Math.abs(x) == HALF, ez = z == 1 || z == BACK;
            if (ex || ez) for (int y = -2; y <= 0; y++) set(x, y, z, (x * 7 + z * 3 + y & 3) == 0 ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS);
            else set(x, 0, z, z == WALL ? Blocks.DARK_OAK_PLANKS : z < WALL ? (x + z & 1) == 0 ? Blocks.SPRUCE_PLANKS : Blocks.OAK_PLANKS : (x + z & 1) == 0 ? Blocks.PURPUR_BLOCK : Blocks.POLISHED_DEEPSLATE);
            for (int y = 1; y <= 4; y++) {
                boolean post = ex && ez || ex && (z == 5 || z == WALL + 2);
                BlockState b = !ex && !ez ? y == 4 ? log(Direction.Axis.X) : Blocks.AIR.defaultBlockState() : y == 4 ? log(ex ? Direction.Axis.Z : Direction.Axis.X) : post ? log(Direction.Axis.Y) : y == 1 ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.CALCITE.defaultBlockState();
                if (!ex && !ez && y == 4 && z % 3 != 1) b = Blocks.SPRUCE_PLANKS.defaultBlockState();
                set(x, y, z, b);
            }
        }
        // Medzi trámami na bokoch malé okná; v pracovni sú zatiahnuté.
        for (int s = -1; s <= 1; s += 2) for (int z : new int[]{3, 11}) for (int k = 0; k <= 1; k++) set(HALF * s, 2 + k, z, pane(z < WALL ? Blocks.GLASS_PANE : Blocks.PURPLE_STAINED_GLASS_PANE, false));
    }

    /** Strmá sedlová strecha, štít do ulice s oknom do podkrovia. */
    private void roof() {
        for (int i = 0; i <= HALF + 1; i++) for (int z = 0; z <= BACK + 1; z++) {
            int y = 4 + i, x = HALF + 1 - i;
            if (x > 0) {
                set(x, y, z, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST, false));
                set(-x, y, z, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST, false));
                // Zospodu presah podopierajú obrátené schody.
                if (z == 0 || z == BACK + 1) for (int s = -1; s <= 1; s += 2) if (x > 1) set((x - 1) * s, y, z, stair(Blocks.DARK_OAK_STAIRS, s > 0 ? Direction.EAST : Direction.WEST, true));
            } else {
                set(0, y, z, Blocks.DEEPSLATE_TILE_SLAB);
                set(0, y - 1, z, log(Direction.Axis.Z));
            }
            if (i == 0) continue;
            if (z == 1 || z == BACK) for (int k = -x + 1; k < x; k++) set(k, y, z, Math.abs(k) == 2 || y == 7 ? log(y == 7 ? Direction.Axis.X : Direction.Axis.Y) : Blocks.CALCITE.defaultBlockState());
            else if (z > 1 && z < BACK) for (int k = -x + 1; k < x; k++) set(k, y, z, k == 0 && y == 8 ? log(Direction.Axis.Z) : Blocks.AIR.defaultBlockState());
        }
        for (int z : new int[]{1, BACK}) for (int y = 5; y <= 6; y++) set(0, y, z, pane(Blocks.PURPLE_STAINED_GLASS_PANE, true));
        for (int y = 5; y <= 10; y++) set(-3, y, 10, y == 10 ? Blocks.BRICK_WALL : Blocks.BRICKS);
    }

    /** Výklady po stranách dverí, markíza, štít obchodu a debničky pod oknami. */
    private void front() {
        set(0, 1, 1, Blocks.DARK_OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(0, 2, 1, Blocks.DARK_OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        set(0, 3, 1, log(Direction.Axis.X));
        for (int s = -1; s <= 1; s += 2) {
            set(s, 1, 1, Blocks.STONE_BRICKS);
            set(s, 2, 1, Blocks.CALCITE);
            set(s, 3, 1, Blocks.CALCITE);
            for (int x = 2; x <= 3; x++) {
                set(x * s, 2, 1, pane(Blocks.GLASS_PANE, true));
                set(x * s, 3, 1, pane(Blocks.GLASS_PANE, true));
                set(x * s, 1, 0, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(BlockStateProperties.OPEN, true));
            }
            set(s, 3, 0, Blocks.WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        }
        set(0, 0, 0, Blocks.STONE_BRICKS);
        for (int y = 1; y <= 2; y++) set(0, y, 0, Blocks.AIR);
        set(-HALF, 2, 0, furniture(CultContent.SHOPSIGN.get(), Direction.NORTH));
    }

    private void shop() {
        for (int s = -1; s <= 1; s += 2) {
            set(3 * s, 1, 2, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
            set(3 * s, 2, 2, candles(s < 0 ? Blocks.CANDLE : Blocks.PINK_CANDLE, 4));
            set(2 * s, 1, 2, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
            set(2 * s, 2, 2, candles(s < 0 ? Blocks.MAGENTA_CANDLE : Blocks.WHITE_CANDLE, 3));
            for (int z = 3; z <= 4; z++) set(3 * s, 1, z, furniture(CultContent.DISPLAY.get(), s > 0 ? Direction.WEST : Direction.EAST));
        }
        // Pult s pokladnicou; vľavo zostáva voľná ulička k závesu.
        for (int x = -3; x <= 1; x++) set(x, 1, 5, x == 1 ? Blocks.CHISELED_BOOKSHELF : Blocks.SPRUCE_PLANKS);
        for (int x = -3; x <= 1; x++) set(x, 2, 5, x == -3 ? candles(Blocks.CANDLE, 3) : x == 1 ? candles(Blocks.PURPLE_CANDLE, 1) : Blocks.AIR.defaultBlockState());
        for (int x = -3; x <= 3; x++) for (int y = 1; y <= 3; y++) set(x, y, WALL, x == 3 && y < 3 ? Blocks.AIR.defaultBlockState() : y == 3 || Math.abs(x) == 2 ? log(y == 3 ? Direction.Axis.X : Direction.Axis.Y) : Blocks.CALCITE.defaultBlockState());
        for (int x = -1; x <= 1; x++) set(x, 2, WALL, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
        set(3, 1, WALL, furniture(CultContent.CURTAIN.get(), Direction.NORTH));
        for (int z = 3; z <= 5; z++) set(0, 1, z == 5 ? 4 : z, Blocks.PINK_CARPET);
        set(0, 3, 3, hanging());
        set(2, 3, 6, hanging());
    }

    private void study() {
        for (int x = -1; x <= 1; x++) for (int z = 9; z <= 12; z++) set(x, 1, z, Math.abs(x) == 1 ? Blocks.BLACK_CARPET : Blocks.PURPLE_CARPET);
        // Biskup stojí na stupienku, aby ho stôl nezakryl.
        for (int x = -1; x <= 1; x++) for (int z = 11; z <= 12; z++) set(x, 1, z, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB);
        // Stôl stojí stredom na dvoch blokoch, biskup za ním; na zadnej stene svieti mora.
        set(0, 1, 10, furniture(CultContent.DESK.get(), Direction.NORTH));
        set(-1, 1, 10, Blocks.AIR);
        set(1, 1, 10, Blocks.AIR);
        for (int x = -2; x <= 2; x++) for (int y = 1; y <= 3; y++) set(x, y, BACK, x == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Math.abs(x) == 2 ? Blocks.AMETHYST_BLOCK : Blocks.POLISHED_BLACKSTONE_BRICKS);
        for (int s = -1; s <= 1; s += 2) {
            set(3 * s, 1, 12, furniture(CultContent.CANDELABRUM.get(), Direction.NORTH));
            set(s, 2, 12, Blocks.WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        }
        for (int z = 9; z <= 10; z++) set(-3, 1, z, furniture(CultContent.ARCHIVE.get(), Direction.EAST));
        set(-3, 1, 8, Blocks.BARREL);
        set(-3, 2, 8, candles(Blocks.PURPLE_CANDLE, 3));
        set(0, 3, 9, hanging());
    }
}
