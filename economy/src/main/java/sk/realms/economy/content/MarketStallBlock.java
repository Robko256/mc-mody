package sk.realms.economy.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.menu.MarketMenu;
import sk.realms.economy.world.MarketService;

/**
 * Trhový stánok mestského trhoviska (dvojblok): spodok pult s debnami tovaru a váhami, vrch stĺpiky s markízou,
 * štítom s menom majiteľa a vlajkou. Patrí hráčovi, ktorý ho položil; farbu markízy a vlajky zmení farbivom.
 * Na pulte sú vystavené tovary, ktoré majiteľ práve ponúka. Otvorí trhovisko (ceny mesta, ponuky hráčov,
 * nákup, predaj, objednávky, sklad) a predvyberie prvý tovar majiteľa.
 */
public class MarketStallBlock extends TallBlock implements EntityBlock {
    public static final MapCodec<MarketStallBlock> CODEC = simpleCodec(MarketStallBlock::new);
    public static final EnumProperty<StallColor> COLOR = EnumProperty.create("color", StallColor.class);
    private static final VoxelShape LOWER = Block.box(0, 0, 0, 16, 14, 16);
    private static final VoxelShape UPPER = Shapes.or(Block.box(0, 0, 0, 2, 12, 2), Block.box(14, 0, 0, 16, 12, 2),
            Block.box(0, 0, 14, 2, 12, 16), Block.box(14, 0, 14, 16, 12, 16), Block.box(0, 10, 0, 16, 15, 16));

    public MarketStallBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(COLOR, StallColor.RED));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape shape(DoubleBlockHalf half) {
        return half == DoubleBlockHalf.LOWER ? LOWER : UPPER;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new MarketStallBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || state.getValue(HALF) != DoubleBlockHalf.LOWER || type != EconomyContent.MARKET_STALL_BE.get()) return null;
        @SuppressWarnings("unchecked")
        BlockEntityTicker<T> ticker = (BlockEntityTicker<T>) (BlockEntityTicker<MarketStallBlockEntity>) MarketStallBlockEntity::serverTick;
        return ticker;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (!level.isClientSide() && by instanceof Player player && level.getBlockEntity(pos) instanceof MarketStallBlockEntity stall) {
            stall.setOwner(player.getUUID(), player.getGameProfile().name());
        }
    }

    /** Farbivo v ruke majiteľa prefarbí markízu aj vlajku (obe polovice); v survivale sa minie jedno farbivo. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        net.minecraft.world.item.DyeColor dye = stack.getItem() instanceof DyeItem ? stack.get(net.minecraft.core.component.DataComponents.DYE) : null;
        if (dye == null) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        StallColor color = StallColor.fromDye(dye);
        BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        if (color == null || color == state.getValue(COLOR)) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(level.getBlockEntity(lower) instanceof MarketStallBlockEntity stall) || !stall.isOwner(player.getUUID())) {
            if (!level.isClientSide()) player.sendOverlayMessage(Component.translatable("realms_economy.market.stall_not_owner"));
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) recolor(level, lower, color);
        if (!player.isCreative()) stack.shrink(1);
        return InteractionResult.SUCCESS;
    }

    /** Prefarbí oba bloky stánku. */
    public static void recolor(Level level, BlockPos lower, StallColor color) {
        BlockState low = level.getBlockState(lower);
        BlockState up = level.getBlockState(lower.above());
        if (low.getBlock() instanceof MarketStallBlock) level.setBlock(lower, low.setValue(COLOR, color), Block.UPDATE_ALL);
        if (up.getBlock() instanceof MarketStallBlock) level.setBlock(lower.above(), up.setValue(COLOR, color), Block.UPDATE_ALL);
    }

    @Override
    protected void open(ServerPlayer player, Level level, BlockPos lower) {
        Component title = Component.translatable("container.realms_economy.market_stall");
        int preselect = -1;
        if (level.getBlockEntity(lower) instanceof MarketStallBlockEntity stall && stall.owner() != null) {
            title = Component.translatable("container.realms_economy.market_stall_of", stall.ownerName());
            if (!stall.shown().isEmpty()) preselect = MarketService.rules().indexOf(stall.shown().getFirst());
        }
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new MarketMenu(id, inventory, ContainerLevelAccess.create(level, lower)), title));
        if (player.containerMenu instanceof MarketMenu menu) {
            if (preselect >= 0) menu.clickMenuButton(player, MarketMenu.BUTTON_SELECT + preselect);
            menu.sendSnapshot(player);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(COLOR);
    }
}
