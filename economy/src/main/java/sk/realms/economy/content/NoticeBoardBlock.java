package sk.realms.economy.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import sk.realms.economy.menu.BoardMenu;

import java.util.EnumMap;
import java.util.Map;

/**
 * Mestská nástenka – veľká tabuľa 3×3 bloky (zakladateľ 21.12.: „musí byť podstatne väčšia“). Kamenné pätky,
 * dva stĺpy, rám s korkovou tabuľou, erbová hlavička, pripnutý cenník, graf, oznam CB a vyhlášky, šindľová strecha.
 * <p>Deväť blokov s vlastnosťou {@link #PART} (riadok × 3 + stĺpec, riadok 0 = pri zemi, stĺpec 1 = stred).
 * Celý model kreslí len stredný blok (časť 4, súradnice modelu −16..32); ostatné časti majú prázdny model a len
 * kolíziu. Položí sa na miesto spodného stredu ({@link #origin()}). Rozbitím ktorejkoľvek časti zmizne celá tabuľa
 * a padne jedna nástenka. Ukazuje cenník mestského trhu s grafom a základnú sadzbu CB.
 */
public class NoticeBoardBlock extends PanelBlock {
    public static final MapCodec<NoticeBoardBlock> CODEC = simpleCodec(NoticeBoardBlock::new);
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 8);
    private static final Map<Direction, VoxelShape[]> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            VoxelShape[] parts = new VoxelShape[9];
            for (int part = 0; part < 9; part++) parts[part] = rotate(northShape(part), d);
            SHAPES.put(d, parts);
        }
    }

    public NoticeBoardBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected IntegerProperty part() { return PART; }

    @Override
    protected int cols() { return 3; }

    public static BlockPos partPos(BlockPos origin, Direction facing, int part) { return partPos(origin, facing, part, 3); }

    @Override
    protected void open(ServerPlayer sp, Level level, BlockPos origin) {
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new BoardMenu(id, inventory, ContainerLevelAccess.create(level, origin)),
                Component.translatable("container.realms_economy.notice_board")));
        if (sp.containerMenu instanceof BoardMenu menu) menu.sendSnapshot(sp);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING))[state.getValue(PART)];
    }

    /** Tvar časti pri pohľade na sever (predok tabule je na strane z = 0). */
    private static VoxelShape northShape(int part) {
        int row = part / 3, col = part % 3;
        VoxelShape slab = Block.box(0, 0, 6, 16, 16, 10);
        return switch (row) {
            case 0 -> col == 1 ? Shapes.or(Block.box(0, 10, 6, 16, 16, 10), Block.box(0, 0, 2, 10, 4, 8)) : slab;
            case 1 -> slab;
            default -> Shapes.or(Block.box(0, 0, 6, 16, 12, 10), Block.box(0, 11, 1, 16, 16, 15));
        };
    }
}
