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
    /** Dimenzionista: nočná modrá, ľad a svetlo hviezd namiesto purpuru. */
    private static final Map<Block, Block> SKY = new HashMap<>();
    /** Prízrak: biela a čierna ako jeho maska, červený behúň divadla. */
    private static final Map<Block, Block> SHOW = new HashMap<>();

    static {
        Block[][] swap = {{Blocks.PURPUR_BLOCK, Blocks.RED_NETHER_BRICKS}, {Blocks.PURPUR_PILLAR, Blocks.BONE_BLOCK}, {Blocks.AMETHYST_BLOCK, Blocks.BONE_BLOCK}, {Blocks.POLISHED_BASALT, Blocks.BONE_BLOCK},
                {Blocks.CRYING_OBSIDIAN, Blocks.RED_NETHER_BRICKS}, {Blocks.AMETHYST_CLUSTER, Blocks.SKELETON_SKULL}, {Blocks.PURPLE_STAINED_GLASS, Blocks.RED_STAINED_GLASS}, {Blocks.MAGENTA_STAINED_GLASS, Blocks.RED_STAINED_GLASS},
                {Blocks.PURPLE_STAINED_GLASS_PANE, Blocks.RED_STAINED_GLASS_PANE}, {Blocks.PURPLE_CARPET, Blocks.RED_CARPET}, {Blocks.MAGENTA_CARPET, Blocks.GRAY_CARPET}, {Blocks.PINK_CARPET, Blocks.GRAY_CARPET},
                {Blocks.PURPLE_CANDLE, Blocks.RED_CANDLE}, {Blocks.MAGENTA_CANDLE, Blocks.BLACK_CANDLE}, {Blocks.PINK_CANDLE, Blocks.WHITE_CANDLE}, {Blocks.CALCITE, Blocks.POLISHED_ANDESITE}};
        for (Block[] s : swap) BONE.put(s[0], s[1]);
        Block[][] law = {{Blocks.PURPUR_BLOCK, Blocks.CUT_SANDSTONE}, {Blocks.PURPUR_PILLAR, Blocks.QUARTZ_PILLAR}, {Blocks.AMETHYST_BLOCK, Blocks.CHISELED_QUARTZ_BLOCK}, {Blocks.POLISHED_BASALT, Blocks.QUARTZ_PILLAR},
                {Blocks.CRYING_OBSIDIAN, Blocks.CUT_SANDSTONE}, {Blocks.AMETHYST_CLUSTER, Blocks.YELLOW_CANDLE}, {Blocks.PURPLE_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS}, {Blocks.MAGENTA_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS},
                {Blocks.PURPLE_STAINED_GLASS_PANE, Blocks.ORANGE_STAINED_GLASS_PANE}, {Blocks.PURPLE_CARPET, Blocks.YELLOW_CARPET}, {Blocks.MAGENTA_CARPET, Blocks.BLACK_CARPET}, {Blocks.PINK_CARPET, Blocks.BLACK_CARPET},
                {Blocks.PURPLE_CANDLE, Blocks.YELLOW_CANDLE}, {Blocks.MAGENTA_CANDLE, Blocks.WHITE_CANDLE}, {Blocks.PINK_CANDLE, Blocks.WHITE_CANDLE}, {Blocks.CALCITE, Blocks.SMOOTH_SANDSTONE}};
        for (Block[] s : law) LAW.put(s[0], s[1]);
        Block[][] sky = {{Blocks.PURPUR_BLOCK, Blocks.BLUE_GLAZED_TERRACOTTA}, {Blocks.PURPUR_PILLAR, Blocks.PACKED_ICE}, {Blocks.AMETHYST_BLOCK, Blocks.BLUE_GLAZED_TERRACOTTA}, {Blocks.POLISHED_BASALT, Blocks.PACKED_ICE},
                {Blocks.CRYING_OBSIDIAN, Blocks.BLUE_GLAZED_TERRACOTTA}, {Blocks.AMETHYST_CLUSTER, Blocks.END_ROD}, {Blocks.PURPLE_STAINED_GLASS, Blocks.BLUE_STAINED_GLASS}, {Blocks.MAGENTA_STAINED_GLASS, Blocks.BLUE_STAINED_GLASS},
                {Blocks.PURPLE_STAINED_GLASS_PANE, Blocks.BLUE_STAINED_GLASS_PANE}, {Blocks.PURPLE_CARPET, Blocks.LIGHT_GRAY_CARPET}, {Blocks.MAGENTA_CARPET, Blocks.BLUE_CARPET}, {Blocks.PINK_CARPET, Blocks.GRAY_CARPET},
                {Blocks.PURPLE_CANDLE, Blocks.BLUE_CANDLE}, {Blocks.MAGENTA_CANDLE, Blocks.WHITE_CANDLE}, {Blocks.PINK_CANDLE, Blocks.WHITE_CANDLE}, {Blocks.CALCITE, Blocks.POLISHED_DIORITE}};
        for (Block[] s : sky) SKY.put(s[0], s[1]);
        Block[][] show = {{Blocks.PURPUR_BLOCK, Blocks.PALE_OAK_PLANKS}, {Blocks.PURPUR_PILLAR, Blocks.PALE_OAK_PLANKS}, {Blocks.AMETHYST_BLOCK, Blocks.BLACK_GLAZED_TERRACOTTA}, {Blocks.POLISHED_BASALT, Blocks.PALE_OAK_PLANKS},
                {Blocks.CRYING_OBSIDIAN, Blocks.PALE_OAK_PLANKS}, {Blocks.AMETHYST_CLUSTER, Blocks.WHITE_CANDLE}, {Blocks.PURPLE_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS}, {Blocks.MAGENTA_STAINED_GLASS, Blocks.LIGHT_GRAY_STAINED_GLASS},
                {Blocks.PURPLE_STAINED_GLASS_PANE, Blocks.WHITE_STAINED_GLASS_PANE}, {Blocks.PURPLE_CARPET, Blocks.RED_CARPET}, {Blocks.MAGENTA_CARPET, Blocks.WHITE_CARPET}, {Blocks.PINK_CARPET, Blocks.GRAY_CARPET},
                {Blocks.PURPLE_CANDLE, Blocks.WHITE_CANDLE}, {Blocks.MAGENTA_CANDLE, Blocks.BLACK_CANDLE}, {Blocks.PINK_CANDLE, Blocks.RED_CANDLE}, {Blocks.CALCITE, Blocks.SMOOTH_STONE}};
        for (Block[] s : show) SHOW.put(s[0], s[1]);
    }

    private Style() {
    }

    static Map<BlockPos, BlockState> dress(Map<BlockPos, BlockState> plan, God god) {
        if (god == God.FOUNDER) return plan;
        plan.replaceAll((p, s) -> {
            if (s.getBlock() instanceof CryptFurniture) return s.setValue(CryptFurniture.GOD, god.ordinal());
            // Stropné trámy ostávajú tmavé, z kosti sú len stĺpy.
            if (s.is(Blocks.POLISHED_BASALT) && s.getValue(BlockStateProperties.AXIS) == Direction.Axis.X) return s;
            Block b = (switch (god) {
                case JUDGE -> LAW;
                case DIMENSIONIST -> SKY;
                case PHANTOM -> SHOW;
                default -> BONE;
            }).get(s.getBlock());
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

    /** Súdna sieň: medzi jantárovými oknami slonovinové tabule zákona, pred chatrčou súdny zvon. */
    static void court(Map<BlockPos, BlockState> plan) {
        for (BlockPos p : java.util.List.copyOf(plan.keySet())) {
            if (Math.abs(p.getX()) != CryptPlan.HALL || !plan.get(p).is(Blocks.ORANGE_STAINED_GLASS) || Math.floorMod(p.getZ() - CryptPlan.START - 3, 4) == 2) continue;
            plan.put(p, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
        }
        for (int z = 2; z <= 5; z++) for (int y = 1; y <= 2; y++) plan.put(new BlockPos(-4, y, z), Blocks.AIR.defaultBlockState());
        plan.put(new BlockPos(-4, 1, 3), Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
        plan.put(new BlockPos(-4, 2, 3), Blocks.BELL.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        plan.put(new BlockPos(-4, 1, 5), Blocks.LANTERN.defaultBlockState());
    }

    /** Hvezdáreň: zo stropu siene visia hviezdy, pred chatrčou stojí svietiaci míľnik a stôl s mapami. */
    static void heavens(Map<BlockPos, BlockState> plan) {
        for (BlockPos p : java.util.List.copyOf(plan.keySet())) {
            if (Math.abs(p.getX()) >= CryptPlan.HALL - 1 || Math.abs(p.getX()) < 2 || p.getZ() <= CryptPlan.START || p.getZ() >= CryptPlan.END - 3 || p.getY() < CryptPlan.FLOOR + 5 || !plan.get(p).isAir()) continue;
            BlockState above = plan.get(p.above());
            if (above == null || above.isAir() || !above.isSolidRender() || Math.floorMod(p.getX() * 7 + p.getZ() * 5, 6) != 0) continue;
            plan.put(p, Blocks.END_ROD.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN));
        }
        for (int z = 2; z <= 5; z++) for (int y = 1; y <= 2; y++) plan.put(new BlockPos(-4, y, z), Blocks.AIR.defaultBlockState());
        plan.put(new BlockPos(-4, 1, 3), Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        plan.put(new BlockPos(-4, 2, 3), Blocks.STONE_BRICK_WALL.defaultBlockState());
        plan.put(new BlockPos(-4, 3, 3), Blocks.END_ROD.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        plan.put(new BlockPos(-4, 1, 5), Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
    }

    /** Divadlo: medzi oknami siene visia opony, na stĺpoch čierne a biele zástavy, pred chatrčou stojí bábkové javisko. */
    static void theatre(Map<BlockPos, BlockState> plan) {
        for (BlockPos p : java.util.List.copyOf(plan.keySet())) {
            if (Math.abs(p.getX()) == 6 && p.getY() == CryptPlan.FLOOR + 4 && plan.get(p).is(Blocks.PALE_OAK_PLANKS)) {
                Direction in = p.getX() > 0 ? Direction.WEST : Direction.EAST;
                BlockPos front = p.relative(in);
                if (plan.getOrDefault(front, Blocks.AIR.defaultBlockState()).isAir()) plan.put(front, (Math.floorMod(p.getZ(), 8) < 4 ? Blocks.BLACK_WALL_BANNER : Blocks.WHITE_WALL_BANNER).defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, in));
            }
            BlockState s = plan.get(p);
            if (Math.abs(p.getX()) == CryptPlan.HALL && (s.is(Blocks.LIGHT_BLUE_STAINED_GLASS) || s.is(Blocks.LIGHT_GRAY_STAINED_GLASS)) && Math.floorMod(p.getZ() - CryptPlan.START - 3, 4) != 2) plan.put(p, Blocks.RED_WOOL.defaultBlockState());
        }
        for (int z = 2; z <= 5; z++) {
            boolean side = z == 2 || z == 5;
            plan.put(new BlockPos(-4, 1, z), Blocks.DARK_OAK_PLANKS.defaultBlockState());
            plan.put(new BlockPos(-4, 2, z), (side ? Blocks.RED_WOOL : z == 3 ? Blocks.LANTERN : Blocks.AIR).defaultBlockState());
            plan.put(new BlockPos(-4, 3, z), (side ? Blocks.WHITE_WOOL : Blocks.RED_WOOL).defaultBlockState());
        }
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
