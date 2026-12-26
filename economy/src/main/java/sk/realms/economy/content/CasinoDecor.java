package sk.realms.economy.content;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Stavebná sada Chrámu Fortúny: tapety, obklady, rímsy, mramor, koberce, závesy a svietniky. Textúry a modely robí {@code tools/art/kasino/steny.py}. */
public final class CasinoDecor {
    private static final List<String> STONE = List.of("tile_light", "tile_dark", "tile_wine", "tile_plum", "inlay", "column_dark", "column_wine", "capital_dark", "capital_wine", "cornice_light", "cornice_dark"),
            WOOD = List.of("damask_wine", "damask_plum", "panel_wine", "panel_plum", "coffer_wood", "coffer_night", "suit_heart", "suit_spade", "suit_diamond", "suit_club");

    /** Kde na závese je kus: hore riasenie, dole strapce. */
    public enum Part implements StringRepresentable {
        TOP, MIDDLE, BOTTOM;

        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    private CasinoDecor() {
    }

    static void register(DeferredRegister.Blocks blocks) {
        for (String n : STONE) blocks.registerSimpleBlock("casino_" + n, p -> p.mapColor(MapColor.QUARTZ).strength(1.8F, 6F).sound(SoundType.STONE));
        for (String n : WOOD) blocks.registerSimpleBlock("casino_" + n, p -> p.mapColor(MapColor.COLOR_RED).strength(1.8F, 6F).sound(SoundType.WOOD).lightLevel(s -> n.startsWith("suit") ? 11 : 0));
        for (String c : List.of("wine", "plum")) {
            for (String n : List.of("runner_", "runner_side_")) blocks.registerBlock("casino_" + n + c, Runner::new, p -> p.mapColor(MapColor.COLOR_RED).strength(.1F).sound(SoundType.WOOL).noOcclusion());
            blocks.registerBlock("casino_drape_" + c, Drape::new, p -> p.mapColor(MapColor.COLOR_RED).strength(.4F).sound(SoundType.WOOL).noOcclusion().noCollision());
        }
        blocks.registerBlock("casino_stairs_dark", p -> new StairBlock(net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE.defaultBlockState(), p), p -> p.mapColor(MapColor.COLOR_BLACK).strength(1.8F, 6F).sound(SoundType.STONE));
        blocks.registerBlock("casino_rail", Rail::new, p -> p.mapColor(MapColor.QUARTZ).strength(1.5F, 6F).sound(SoundType.STONE).noOcclusion());
        for (String c : List.of("warm", "violet")) blocks.registerBlock("casino_sconce_" + c, Hung::new, p -> p.mapColor(MapColor.GOLD).strength(.5F).sound(SoundType.METAL).noOcclusion().noCollision().lightLevel(s -> 14));
    }

    /** Vec otočená od steny ({@code facing} = kam sa díva). */
    static class Hung extends HorizontalDirectionalBlock {
        private static final MapCodec<Hung> CODEC = simpleCodec(Hung::new);

        Hung(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
        }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
        @Override protected BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }
        @Override protected BlockState mirror(BlockState s, Mirror m) { return s.rotate(m.getRotation(s.getValue(FACING))); }
        @Override protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) { return Shapes.or(slab(s.getValue(FACING), 6)); }

        static VoxelShape slab(Direction d, double t) {
            return switch (d) {
                case NORTH -> Block.box(0, 0, 16 - t, 16, 16, 16);
                case EAST -> Block.box(0, 0, 0, t, 16, 16);
                case WEST -> Block.box(16 - t, 0, 0, 16, 16, 16);
                default -> Block.box(0, 0, 0, 16, 16, t);
            };
        }
    }

    static final class Runner extends Hung {
        Runner(Properties p) { super(p); }

        @Override protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) { return Block.box(0, 0, 0, 16, 1, 16); }
    }

    /** Zábradlie galérie: kamenné kuželky a drevené držadlo, beží naprieč smerom {@code facing}; preskočiť sa nedá. */
    static final class Rail extends Hung {
        Rail(Properties p) { super(p); }

        private static VoxelShape bar(BlockState s, double high) { return s.getValue(FACING).getAxis() == Direction.Axis.Z ? Block.box(0, 0, 5.5, 16, high, 10.5) : Block.box(5.5, 0, 0, 10.5, high, 16); }

        @Override protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) { return bar(s, 16); }
        @Override protected VoxelShape getCollisionShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) { return bar(s, 24); }
    }

    static final class Drape extends Hung {
        static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

        Drape(Properties p) {
            super(p);
            registerDefaultState(defaultBlockState().setValue(PART, Part.MIDDLE));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(PART);
        }

        @Override protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) { return slab(s.getValue(FACING), 4); }
    }
}
