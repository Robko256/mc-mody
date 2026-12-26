package sk.realms.elite.astral;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.world.EliteService;

/** Správanie blokov Astrálu. */
public final class AstralBlocks {
    private AstralBlocks() { }

    /** Hviezdne okno: dielik obrázka 4×8. Položené rukou nadviaže na polohu, takže veľké okno drží jeden obraz. */
    public static final class Star extends Block {
        public Star(Properties p) { super(p); }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(AstralContent.STAR_TILE); }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) {
            BlockPos p = c.getClickedPos();
            return defaultBlockState().setValue(AstralContent.STAR_TILE, Math.floorMod(p.getX() + p.getZ(), 4) + 4 * (7 - Math.floorMod(p.getY(), 8)));
        }
    }

    /** Vitráž mory nad trónom, 13×17 dielikov. */
    public static final class Moth extends Block {
        public Moth(Properties p) { super(p); }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(AstralContent.MOTH_TILE); }
    }

    public static final class Lantern extends Block {
        private static final VoxelShape SHAPE = Block.column(10, 0, 14);

        public Lantern(Properties p) { super(p); }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return SHAPE; }
    }

    /** Zvislý svetelný pás na stene; facing = kam svieti. */
    public static final class Strip extends HorizontalDirectionalBlock {
        public static final MapCodec<Strip> CODEC = simpleCodec(Strip::new);
        private static final Map<Direction, VoxelShape> SHAPES = Map.of(Direction.NORTH, Block.box(6, 0, 14, 10, 16, 16), Direction.SOUTH, Block.box(6, 0, 0, 10, 16, 2),
                Direction.WEST, Block.box(14, 0, 6, 16, 16, 10), Direction.EAST, Block.box(0, 0, 6, 2, 16, 10));

        public Strip(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getClickedFace().getAxis().isHorizontal() ? c.getClickedFace() : c.getHorizontalDirection().getOpposite()); }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return SHAPES.get(s.getValue(FACING)); }
    }

    public static final class Lavender extends VegetationBlock {
        public static final MapCodec<Lavender> CODEC = simpleCodec(Lavender::new);
        private static final VoxelShape SHAPE = Block.column(12, 0, 13);

        public Lavender(Properties p) { super(p); }

        @Override
        protected MapCodec<? extends VegetationBlock> codec() { return CODEC; }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return SHAPE; }
    }

    /** Výplň brány: kto do nej vojde, vráti sa do sveta. */
    public static final class Gate extends Block {
        public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

        public Gate(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(AXIS); }

        /** V otočenom dome sa musí otočiť aj výplň, inak stoja tabule naprieč. */
        @Override
        protected BlockState rotate(BlockState s, Rotation turn) { return turn == Rotation.CLOCKWISE_90 || turn == Rotation.COUNTERCLOCKWISE_90 ? s.cycle(AXIS) : s; }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return s.getValue(AXIS) == Direction.Axis.X ? Block.box(0, 0, 6, 16, 16, 10) : Block.box(6, 0, 0, 10, 16, 16); }

        @Override
        protected void entityInside(BlockState s, Level level, BlockPos at, Entity e, InsideBlockEffectApplier effects, boolean precise) {
            if (e instanceof ServerPlayer sp) AstralService.gate(sp);
        }

        @Override
        protected boolean skipRendering(BlockState s, BlockState other, Direction side) { return other.is(this) || super.skipRendering(s, other, side); }
    }

    /** Trón, kreslo a stôl: model z drobných kociek kreslí client/HallRenderer. */
    public static class Furniture extends BaseEntityBlock {
        public static final MapCodec<Furniture> CODEC = simpleCodec(Furniture::new);

        public Furniture(Properties p) { super(p); }

        @Override
        protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

        @Override
        protected RenderShape getRenderShape(BlockState s) { return RenderShape.INVISIBLE; }

        @Override
        public @Nullable BlockEntity newBlockEntity(BlockPos at, BlockState s) { return new FurnitureEntity(at, s); }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return s.is(AstralContent.TABLE) ? Block.box(5, 0, 5, 11, 4, 11) : Block.box(0, 0, 0, 16, 12, 16); }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos at, Player player, BlockHitResult hit) {
            if (s.is(AstralContent.TABLE)) return InteractionResult.PASS;
            if (player instanceof ServerPlayer sp) AstralService.sit(sp, at, s);
            return InteractionResult.SUCCESS;
        }
    }

    /** Trón a kreslo člena; seat určuje natočenie: 0 až 6 sú siedmy kruhu od juhu, 7 až 13 to isté otočené chrbtom. */
    public static final class Chair extends Furniture {
        public static final IntegerProperty SEAT = IntegerProperty.create("seat", 0, 13);

        public Chair(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(SEAT, 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(SEAT); }

        /** Otočenie okolo zvislej osi v stupňoch; 0 = hľadí na juh. */
        public static float turn(BlockState s) {
            if (!s.hasProperty(SEAT)) return 0;
            int n = s.getValue(SEAT);
            return n < 7 ? -n * 360F / 7 : 180 - (n - 7) * 360F / 7;
        }
    }

    public static final class FurnitureEntity extends BlockEntity {
        public FurnitureEntity(BlockPos at, BlockState s) { super(AstralContent.FURNITURE.get(), at, s); }
    }

    /** Kus mesta na stole v kabinete: klik otvorí okno Elity, z ktorého Argos vyberá cieľ. */
    public static final class MapHouse extends Block {
        public static final IntegerProperty PART = IntegerProperty.create("part", 0, 3);
        private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 8, 15);

        public MapHouse(Properties p) { super(p); }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(PART); }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(PART, c.getLevel().getRandom().nextInt(4)); }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return SHAPE; }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos at, Player player, BlockHitResult hit) {
            if (player instanceof ServerPlayer sp && EliteService.founder(sp)) sk.realms.elite.menu.EliteMenu.open(sp);
            return InteractionResult.SUCCESS;
        }
    }

    /** Trezor zo starej rezidencie otvorí jedine zakladateľ. */
    public static final class Vault extends BaseEntityBlock {
        public static final MapCodec<Vault> CODEC = simpleCodec(Vault::new);

        public Vault(Properties p) { super(p); }

        @Override
        protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

        @Override
        protected RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

        @Override
        public @Nullable BlockEntity newBlockEntity(BlockPos at, BlockState s) { return new VaultEntity(at, s); }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos at, Player player, BlockHitResult hit) {
            if (player instanceof ServerPlayer sp && level.getBlockEntity(at) instanceof VaultEntity v) {
                if (EliteService.founder(sp)) sp.openMenu(v);
                else sp.sendOverlayMessage(Component.translatable("realms_elite.astral.vault.locked"));
            }
            return InteractionResult.SUCCESS;
        }
    }

    public static final class VaultEntity extends RandomizableContainerBlockEntity {
        private NonNullList<ItemStack> items = NonNullList.withSize(54, ItemStack.EMPTY);

        public VaultEntity(BlockPos at, BlockState s) { super(AstralContent.VAULT_ENTITY.get(), at, s); }

        @Override
        public int getContainerSize() { return 54; }

        @Override
        protected NonNullList<ItemStack> getItems() { return items; }

        @Override
        protected void setItems(NonNullList<ItemStack> items) { this.items = items; }

        @Override
        protected Component getDefaultName() { return Component.translatable("block.realms_elite.astral_vault"); }

        @Override
        protected AbstractContainerMenu createMenu(int id, Inventory inventory) { return ChestMenu.sixRows(id, inventory, this); }

        /** Žiadny lievik ani cudzia ruka: obsah je len v okne zakladateľa. */
        @Override
        public boolean stillValid(Player player) { return super.stillValid(player) && player instanceof ServerPlayer sp && EliteService.founder(sp); }

        @Override
        protected void saveAdditional(ValueOutput out) {
            super.saveAdditional(out);
            ContainerHelper.saveAllItems(out, items);
        }

        @Override
        protected void loadAdditional(ValueInput in) {
            super.loadAdditional(in);
            items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
            ContainerHelper.loadAllItems(in, items);
        }
    }
}
