package sk.realms.elite.astral;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import sk.realms.elite.core.Akuma;
import sk.realms.elite.core.Kind;
import sk.realms.elite.core.Senti;
import sk.realms.elite.world.EliteService;

/** Kamenná socha akuma alebo amoka v rezidencii. Klik ju na chvíľu prebudí: predvedie svoj pohyb a Argosovi povie, čo tvor vie a čoho sa bojí. */
public final class StatueBlock extends BaseEntityBlock {
    public static final MapCodec<StatueBlock> CODEC = simpleCodec(StatueBlock::new);
    public static final EnumProperty<net.minecraft.core.Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** 0 až 27 akumovia v poradí {@link Akuma}, za nimi amoky v poradí {@link Senti}. */
    public static final IntegerProperty KIND = IntegerProperty.create("kind", 0, Akuma.values().length + Senti.values().length - 1);
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 16, 14);

    public StatueBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.SOUTH).setValue(KIND, 0));
    }

    public static Kind kind(BlockState s) {
        int k = s.getValue(KIND), n = Akuma.values().length;
        return k < n ? Akuma.of(k) : Senti.values()[k - n];
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, KIND); }
    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.INVISIBLE; }
    @Override protected BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return SHAPE; }
    @Override public BlockEntity newBlockEntity(BlockPos at, BlockState s) { return new StatueEntity(at, s); }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof StatueEntity e && e.wake()) {
            level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.7F, 0.6F);
            if (EliteService.founder(sp)) {
                String tag = kind(s).tag();
                sp.sendSystemMessage(Component.translatable(tag).withStyle(net.minecraft.ChatFormatting.BOLD).append(Component.literal(" ").append(Component.translatable(tag + ".text")).withStyle(x -> x.withBold(false))));
                sp.sendSystemMessage(Component.translatable("realms_elite.statue.weak", Component.translatable(tag + ".weak")).withStyle(net.minecraft.ChatFormatting.GRAY));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
