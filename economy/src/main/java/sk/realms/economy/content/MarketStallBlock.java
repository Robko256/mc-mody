package sk.realms.economy.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import sk.realms.economy.menu.MarketMenu;

/**
 * Trhový stánok mestského trhoviska (dvojblok): spodok pult s debnami tovaru a váhami, vrch stĺpiky s pruhovanou
 * markízou a vývesným štítom. Otvorí trhovisko: ceny mesta, ponuky hráčov, nákup, predaj, objednávky a sklad.
 */
public class MarketStallBlock extends TallBlock {
    public static final MapCodec<MarketStallBlock> CODEC = simpleCodec(MarketStallBlock::new);
    private static final VoxelShape LOWER = Block.box(0, 0, 0, 16, 14, 16);
    private static final VoxelShape UPPER = Shapes.or(Block.box(0, 0, 0, 2, 12, 2), Block.box(14, 0, 0, 16, 12, 2),
            Block.box(0, 0, 14, 2, 12, 16), Block.box(14, 0, 14, 16, 12, 16), Block.box(0, 10, 0, 16, 15, 16));

    public MarketStallBlock(Properties properties) {
        super(properties);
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
    protected void open(ServerPlayer player, Level level, BlockPos lower) {
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new MarketMenu(id, inventory, ContainerLevelAccess.create(level, lower)),
                Component.translatable("container.realms_economy.market_stall")));
        if (player.containerMenu instanceof MarketMenu menu) menu.sendSnapshot(player);
    }
}
