package sk.realms.civilization.content;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Kus mestskej fasády (docs/civilization/34, modely {@code tools/art/civ/bloky_mesto.py}). Predok je na strane {@code facing}. */
public class Facade extends HorizontalDirectionalBlock {
    /** Kde v bunke kus je: celý múr, tabuľa skla, vec zavesená na múre, zábradlie pri okraji, debna na zemi, povraz, voľný stĺp, socha. */
    public enum Form { WALL, PANE, HANG, RAIL, FLOOR, ROPE, POST, STATUE }

    /** Farebné omietky a látky; poradie je aj poradie v ponuke. */
    public static final List<String> PLASTERS = List.of("cream", "sky", "ochre", "rose", "sage"), CLOTHS = List.of("red", "teal", "gold");

    protected final Form form;

    public Facade(Properties p, Form form) {
        super(p);
        this.form = form;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public Form form() { return form; }

    @Override protected MapCodec<? extends Facade> codec() { return simpleCodec(p -> new Facade(p, form)); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override protected boolean isPathfindable(BlockState s, PathComputationType type) { return form == Form.HANG || form == Form.ROPE; }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) {
        return switch (form) {
            case WALL -> Block.box(0, 0, 0, 16, 16, 16);
            case PANE -> front(s, 6, 0, 10, 16);
            case HANG -> front(s, 0, 2, 5, 15);
            case RAIL -> front(s, 7, 0, 16, 14);
            case FLOOR -> Block.box(0, 0, 0, 16, 9, 16);
            case ROPE -> front(s, 7, 7, 9, 15);
            case POST -> Block.box(2, 0, 2, 14, 16, 14);
            case STATUE -> Block.box(1, 0, 1, 15, 16, 15);
        };
    }

    /** Doska cez celú šírku; z0..z1 rastie smerom k predku. */
    private static VoxelShape front(BlockState s, double z0, double y0, double z1, double y1) {
        return switch (s.getValue(FACING)) {
            case NORTH -> Block.box(0, y0, 16 - z1, 16, y1, 16 - z0);
            case EAST -> Block.box(z0, y0, 0, z1, y1, 16);
            case WEST -> Block.box(16 - z1, y0, 0, 16 - z0, y1, 16);
            default -> Block.box(0, y0, z0, 16, y1, z1);
        };
    }

    /** Kus, ktorý sa so susedmi rovnakého druhu spojí do jedného: stĺp a okno na výšku, oblúk a markíza na šírku. */
    public static final class Joined extends Facade {
        /** 0 = samostatný, 1 = spodný alebo ľavý kraj, 2 = stred, 3 = horný alebo pravý kraj. */
        public static final IntegerProperty PART = IntegerProperty.create("part", 0, 3);
        private final boolean upright;

        public Joined(Properties p, Form form, boolean upright) {
            super(p, form);
            this.upright = upright;
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 0));
        }

        @Override protected MapCodec<Joined> codec() { return simpleCodec(p -> new Joined(p, form, upright)); }

        private BlockState fit(BlockState s, LevelReader level, BlockPos pos) {
            Direction first = upright ? Direction.DOWN : s.getValue(FACING).getClockWise();
            boolean a = joins(s, level.getBlockState(pos.relative(first))), b = joins(s, level.getBlockState(pos.relative(first.getOpposite())));
            return s.setValue(PART, a && b ? 2 : a ? 3 : b ? 1 : 0);
        }

        private boolean joins(BlockState s, BlockState now) { return now.is(this) && now.getValue(FACING) == s.getValue(FACING); }

        @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return fit(super.getStateForPlacement(c), c.getLevel(), c.getClickedPos()); }

        @Override
        protected BlockState updateShape(BlockState s, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos other, BlockState now, RandomSource random) { return fit(s, level, pos); }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(PART);
        }
    }

    /** Debny s tovarom: klik vymení, čo v nich je. */
    public static final class Goods extends Facade {
        public Goods(Properties p) {
            super(p, Form.FLOOR);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(Joined.PART, 0));
        }

        @Override protected MapCodec<Goods> codec() { return simpleCodec(Goods::new); }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!level.isClientSide()) {
                level.setBlock(pos, s.cycle(Joined.PART), UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.6F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(Joined.PART);
        }
    }

    /** Hodiny, ktoré ukazujú herný čas po celých hodinách; vežové napoludnie a o šiestej večer odbijú. */
    public static final class Clock extends Facade {
        public static final IntegerProperty HOUR = IntegerProperty.create("hour", 0, 11);
        private final boolean tower;

        public Clock(Properties p, boolean tower) { this(p, tower, Form.HANG); }

        public Clock(Properties p, boolean tower, Form form) {
            super(p, form);
            this.tower = tower;
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HOUR, 0));
        }

        @Override protected MapCodec<Clock> codec() { return simpleCodec(p -> new Clock(p, tower, form)); }

        /** Hodina na ciferníku; herný deň sa začína o šiestej ráno. */
        public static int hour(int clock) { return (clock / 1000 + 6) % 12; }

        @Override
        protected void onPlace(BlockState s, Level level, BlockPos pos, BlockState old, boolean moved) {
            if (!old.is(this)) level.scheduleTick(pos, this, 1);
        }

        @Override
        protected void tick(BlockState s, net.minecraft.server.level.ServerLevel level, BlockPos pos, RandomSource random) {
            int now = hour(sk.realms.civilization.world.WorkService.clock(level));
            if (now != s.getValue(HOUR)) {
                level.setBlock(pos, s.setValue(HOUR, now), UPDATE_CLIENTS);
                if (tower && (now == 0 || now == 6)) level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2F, 0.7F);
            }
            level.scheduleTick(pos, this, 200);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(HOUR);
        }
    }

    /** Levia hlava, z ktorej tečie voda; prúd šplechne o hladinu pod ňou. */
    public static final class Spout extends Facade {
        public Spout(Properties p) { super(p, Form.HANG); }

        @Override protected MapCodec<Spout> codec() { return simpleCodec(Spout::new); }

        @Override
        public void animateTick(BlockState s, Level level, BlockPos pos, RandomSource random) {
            Direction f = s.getValue(FACING);
            double x = pos.getX() + 0.5 + f.getStepX() * 0.02, z = pos.getZ() + 0.5 + f.getStepZ() * 0.02;
            level.addParticle(net.minecraft.core.particles.ParticleTypes.SPLASH, x + random.nextGaussian() * 0.12, pos.getY() - 0.85, z + random.nextGaussian() * 0.12, 0, 0.05, 0);
            if (random.nextInt(60) == 0) level.playLocalSound(pos, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, 0.3F, 1.2F, false);
        }
    }
}
