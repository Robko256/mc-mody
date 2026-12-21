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
import sk.realms.economy.menu.BoardMenu;

/**
 * Mestská nástenka (dvojblok, Fáza 1 zadarmo – docs/economy/19): kamenná pätka so stĺpikmi, hore tabuľa s pripnutými
 * vyhláškami a šindľovou strieškou. Ukazuje cenník mestského trhu s grafom a základnú sadzbu CB.
 */
public class NoticeBoardBlock extends TallBlock {
    public static final MapCodec<NoticeBoardBlock> CODEC = simpleCodec(NoticeBoardBlock::new);
    private static final VoxelShape LOWER = Shapes.or(Block.box(1, 0, 5, 15, 3, 11), Block.box(2, 3, 7, 14, 8, 9), Block.box(1, 8, 6.75, 15, 16, 9));
    private static final VoxelShape UPPER = Shapes.or(Block.box(1, 0, 6, 15, 13, 10), Block.box(0, 12, 4, 16, 16, 12));

    public NoticeBoardBlock(Properties properties) {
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
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new BoardMenu(id, inventory, ContainerLevelAccess.create(level, lower)),
                Component.translatable("container.realms_economy.notice_board")));
        if (player.containerMenu instanceof BoardMenu menu) menu.sendSnapshot(player);
    }
}
