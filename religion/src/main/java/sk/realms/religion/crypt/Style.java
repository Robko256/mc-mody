package sk.realms.religion.crypt;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import sk.realms.religion.content.CryptFurniture;
import sk.realms.religion.core.God;

/** Krypta a obchod majú pre každého boha ten istý pôdorys; tu sa zmenia na jeho materiály a dostanú, čo má len on. */
final class Style {
    /** Nekromant: kosti namiesto ametystu a čadiča, karmín namiesto purpuru. */
    private static final Map<Block, Block> BONE = new HashMap<>();
    /** Sudca: slonovinové stĺpy a zlaté svetlo namiesto purpuru. */
    private static final Map<Block, Block> LAW = new HashMap<>();

    static {
        Block[][] swap = {{Blocks.PURPUR_BLOCK, Blocks.RED_NETHER_BRICKS}, {Blocks.PURPUR_PILLAR, Blocks.BONE_BLOCK}, {Blocks.AMETHYST_BLOCK, Blocks.BONE_BLOCK}, {Blocks.POLISHED_BASALT, Blocks.BONE_BLOCK},
                {Blocks.CRYING_OBSIDIAN, Blocks.RED_NETHER_BRICKS}, {Blocks.AMETHYST_CLUSTER, Blocks.SKELETON_SKULL}, {Blocks.PURPLE_STAINED_GLASS, Blocks.RED_STAINED_GLASS}, {Blocks.MAGENTA_STAINED_GLASS, Blocks.RED_STAINED_GLASS},
                {Blocks.PURPLE_STAINED_GLASS_PANE, Blocks.RED_STAINED_GLASS_PANE}, {Blocks.PURPLE_CARPET, Blocks.RED_CARPET}, {Blocks.MAGENTA_CARPET, Blocks.GRAY_CARPET}, {Blocks.PINK_CARPET, Blocks.GRAY_CARPET},
                {Blocks.PURPLE_CANDLE, Blocks.RED_CANDLE}, {Blocks.MAGENTA_CANDLE, Blocks.BLACK_CANDLE}, {Blocks.PINK_CANDLE, Blocks.WHITE_CANDLE}, {Blocks.CALCITE, Blocks.POLISHED_ANDESITE}};
        for (Block[] s : swap) BONE.put(s[0], s[1]);
        Block[][] law = {{Blocks.PURPUR_BLOCK, Blocks.CUT_SANDSTONE}, {Blocks.PURPUR_PILLAR, Blocks.QUARTZ_PILLAR}, {Blocks.AMETHYST_BLOCK, Blocks.HONEYCOMB_BLOCK}, {Blocks.POLISHED_BASALT, Blocks.QUARTZ_PILLAR},
                {Blocks.CRYING_OBSIDIAN, Blocks.CHISELED_SANDSTONE}, {Blocks.AMETHYST_CLUSTER, Blocks.YELLOW_CANDLE}, {Blocks.PURPLE_STAINED_GLASS, Blocks.YELLOW_STAINED_GLASS}, {Blocks.MAGENTA_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS},
                {Blocks.PURPLE_STAINED_GLASS_PANE, Blocks.YELLOW_STAINED_GLASS_PANE}, {Blocks.PURPLE_CARPET, Blocks.YELLOW_CARPET}, {Blocks.MAGENTA_CARPET, Blocks.BLACK_CARPET}, {Blocks.PINK_CARPET, Blocks.BLACK_CARPET},
                {Blocks.PURPLE_CANDLE, Blocks.YELLOW_CANDLE}, {Blocks.MAGENTA_CANDLE, Blocks.WHITE_CANDLE}, {Blocks.PINK_CANDLE, Blocks.WHITE_CANDLE}, {Blocks.CALCITE, Blocks.SMOOTH_SANDSTONE}};
        for (Block[] s : law) LAW.put(s[0], s[1]);
    }

    private Style() {
    }

    static Map<BlockPos, BlockState> dress(Map<BlockPos, BlockState> plan, God god) {
        if (god == God.FOUNDER) return plan;
        plan.replaceAll((p, s) -> {
            if (s.getBlock() instanceof CryptFurniture) return s.setValue(CryptFurniture.GOD, god.ordinal());
            // Stropné trámy ostávajú tmavé, z kosti sú len stĺpy.
            if (s.is(Blocks.POLISHED_BASALT) && s.getValue(BlockStateProperties.AXIS) == Direction.Axis.X) return s;
            Block b = (god == God.JUDGE ? LAW : BONE).get(s.getBlock());
            return b == null ? s : b.withPropertiesOf(s);
        });
        return plan;
    }

    /** Kostnica: okná siene ostanú len ako úzke červené štrbiny a po ich stranách hľadia z múru lebky. */
    static void ossuary(Map<BlockPos, BlockState> plan) {
        for (BlockPos p : java.util.List.copyOf(plan.keySet())) {
            // Na každom stĺpe hľadí do uličky lebka.
            if (Math.abs(p.getX()) == 6 && p.getY() == CryptPlan.FLOOR + 4 && plan.get(p).is(Blocks.BONE_BLOCK)) {
                BlockPos front = p.relative(p.getX() > 0 ? Direction.WEST : Direction.EAST);
                if (plan.getOrDefault(front, Blocks.AIR.defaultBlockState()).isAir()) plan.put(front, Blocks.SKELETON_WALL_SKULL.defaultBlockState().setValue(WallSkullBlock.FACING, p.getX() > 0 ? Direction.WEST : Direction.EAST));
            }
            if (Math.abs(p.getX()) != CryptPlan.HALL || !plan.get(p).is(Blocks.RED_STAINED_GLASS) || Math.floorMod(p.getZ() - CryptPlan.START - 3, 4) == 2) continue;
            int s = Integer.signum(p.getX());
            plan.put(p, Blocks.SKELETON_WALL_SKULL.defaultBlockState().setValue(WallSkullBlock.FACING, s > 0 ? Direction.WEST : Direction.EAST));
            plan.put(p.relative(s > 0 ? Direction.EAST : Direction.WEST), Blocks.BONE_BLOCK.defaultBlockState());
        }
    }

    /** Súdna sieň: na stĺpoch čierne zástavy, medzi oknami police so zákonmi, pred chatrčou súdny zvon. */
    static void court(Map<BlockPos, BlockState> plan) {
        for (BlockPos p : java.util.List.copyOf(plan.keySet())) {
            Direction in = p.getX() > 0 ? Direction.WEST : Direction.EAST;
            if (Math.abs(p.getX()) == 6 && p.getY() == CryptPlan.FLOOR + 4 && plan.get(p).is(Blocks.QUARTZ_PILLAR)) {
                BlockPos front = p.relative(in);
                if (plan.getOrDefault(front, Blocks.AIR.defaultBlockState()).isAir()) plan.put(front, Blocks.BLACK_WALL_BANNER.defaultBlockState().setValue(net.minecraft.world.level.block.WallBannerBlock.FACING, in));
            }
            if (Math.abs(p.getX()) != CryptPlan.HALL || !plan.get(p).is(Blocks.YELLOW_STAINED_GLASS) || Math.floorMod(p.getZ() - CryptPlan.START - 3, 4) == 2) continue;
            BlockState shelf = Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, in);
            for (int i = 0; i < 6; i++) shelf = shelf.setValue(net.minecraft.world.level.block.ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(i), Math.floorMod(p.getY() * 3 + p.getZ() + i, 5) != 0);
            plan.put(p, shelf);
        }
        for (int z = 2; z <= 5; z++) for (int y = 1; y <= 2; y++) plan.put(new BlockPos(-4, y, z), Blocks.AIR.defaultBlockState());
        plan.put(new BlockPos(-4, 1, 3), Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
        plan.put(new BlockPos(-4, 2, 3), Blocks.BELL.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        plan.put(new BlockPos(-4, 1, 5), Blocks.LANTERN.defaultBlockState());
    }

    /** Pri márnici nie je drevo, ale dva hroby so sviečkou. */
    static void graves(Map<BlockPos, BlockState> plan) {
        for (int z = 2; z <= 5; z++) {
            boolean stone = z % 2 == 0;
            plan.put(new BlockPos(-4, 0, z), (stone ? Blocks.STONE_BRICKS : Blocks.COARSE_DIRT).defaultBlockState());
            plan.put(new BlockPos(-4, 1, z), (stone ? Blocks.CHISELED_STONE_BRICKS : Blocks.RED_CANDLE).defaultBlockState());
            plan.put(new BlockPos(-4, 2, z), stone ? Blocks.STONE_BRICK_SLAB.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }
        for (int z = 3; z <= 5; z += 2) plan.computeIfPresent(new BlockPos(-4, 1, z), (p, s) -> s.setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
    }
}
