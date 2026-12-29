package sk.realms.civilization.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Školská tabuľa 3 × 2 bloky, na ktorú sa naozaj píše: klik napíše kriedou ďalšiu lekciu, klik v podrepe ju zotrie.
 * Diel počíta zľava doprava a zdola nahor pri pohľade na tabuľu; kladie sa za stredný spodný diel (1).
 */
public final class Blackboard extends Furniture {
    /** 0 je zotretá tabuľa, ostatné kreslí tools/art/civ/bloky_skola.py. */
    public static final int LESSONS = 8;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 5);
    public static final IntegerProperty LESSON = IntegerProperty.create("lesson", 0, LESSONS - 1);

    public Blackboard(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, 1).setValue(LESSON, 0));
    }

    @Override protected MapCodec<Blackboard> codec() { return simpleCodec(Blackboard::new); }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(PART, LESSON);
    }

    /** Miesto dielu, keď poznáme miesto a číslo iného dielu tej istej tabule. */
    private static BlockPos at(BlockPos pos, Direction facing, int from, int to) {
        return pos.relative(facing.getCounterClockWise(), to % 3 - from % 3).above(to / 3 - from / 3);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        BlockState s = super.getStateForPlacement(c);
        for (int i = 0; i < 6; i++) if (i != 1 && !c.getLevel().getBlockState(at(c.getClickedPos(), s.getValue(FACING), 1, i)).canBeReplaced()) return null;
        return s;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState s, LivingEntity by, ItemStack stack) {
        if (!level.isClientSide()) for (int i = 0; i < 6; i++) if (i != 1) level.setBlock(at(pos, s.getValue(FACING), 1, i), s.setValue(PART, i), UPDATE_ALL);
    }

    /** V tvorivom režime nesmie z tabule vypadnúť predmet, keď hráč rozbije iný diel než ten, ktorý predmet nesie. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState s, Player player) {
        BlockPos main = at(pos, s.getValue(FACING), s.getValue(PART), 1);
        if (!level.isClientSide() && player.preventsBlockDrops() && !main.equals(pos) && level.getBlockState(main).is(this)) level.setBlock(main, Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
        return super.playerWillDestroy(level, pos, s, player);
    }

    @Override
    protected BlockState updateShape(BlockState s, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos other, BlockState now, RandomSource random) {
        for (int i = 0; i < 6; i++)
            if (at(pos, s.getValue(FACING), s.getValue(PART), i).equals(other) && !(now.is(this) && now.getValue(PART) == i && now.getValue(FACING) == s.getValue(FACING))) return Blocks.AIR.defaultBlockState();
        return s;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        boolean wipe = player.isShiftKeyDown();
        int next = wipe ? 0 : (s.getValue(LESSON) + 1) % LESSONS;
        for (int i = 0; i < 6; i++) {
            BlockPos p = at(pos, s.getValue(FACING), s.getValue(PART), i);
            BlockState b = level.getBlockState(p);
            if (b.is(this)) level.setBlock(p, b.setValue(LESSON, next), UPDATE_CLIENTS);
        }
        level.playSound(null, pos, next == 0 ? SoundEvents.WOOL_BREAK : SoundEvents.CALCITE_HIT, SoundSource.BLOCKS, 0.8F, next == 0 ? 0.8F : 1.5F);
        player.sendOverlayMessage(Component.translatable("block.realms_civilization.oxford_board.lesson_" + next));
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) { return turned(s.getValue(FACING), 0, 0, 13, 16, 16, 16); }
}
