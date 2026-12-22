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
import sk.realms.economy.menu.ExchangeMenu;

/**
 * Burza mesta (dvojblok): spodok = maklérsky pult s ponukovými lístkami, vrch = kurzová tabuľa so zvonom.
 * Blok nemá vlastný stav – akcie, fondy a peniaze sú dátové záznamy, rozbitie nič nezmení.
 */
public class ExchangeBlock extends TallBlock {
    public static final MapCodec<ExchangeBlock> CODEC = simpleCodec(ExchangeBlock::new);
    private static final VoxelShape LOWER = Block.box(0, 0, 0, 16, 16, 16);
    private static final VoxelShape UPPER = Shapes.or(Block.box(0, 0, 0, 16, 1, 16), Block.box(1, 0, 4, 15, 16, 12));

    public ExchangeBlock(Properties properties) {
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
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, p) -> new ExchangeMenu(id, inventory, ContainerLevelAccess.create(level, lower)),
                Component.translatable("container.realms_economy.exchange")));
        if (player.containerMenu instanceof ExchangeMenu menu) menu.sendSnapshot(player);
    }
}
