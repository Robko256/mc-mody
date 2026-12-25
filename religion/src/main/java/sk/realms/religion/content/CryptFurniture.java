package sk.realms.religion.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import sk.realms.religion.core.Cult;
import sk.realms.religion.world.CultService;

/** Zariadenie krypty (oltár, lavica, svietnik, znak kriedou). Kreslí ho klient z drobných kociek, blok je len telo a svetlo. */
public class CryptFurniture extends HorizontalDirectionalBlock implements EntityBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** Ktorému bohu slúži (poradie v {@link sk.realms.religion.core.God}); mení len podobu. Miesto je aj pre bohov, ktorých kult ešte nie je. */
    public static final IntegerProperty GOD = IntegerProperty.create("god", 0, 6);
    private static final MapCodec<CryptFurniture> CODEC = simpleCodec(p -> new CryptFurniture(p, Shapes.block()));
    private final VoxelShape along, across;

    /** {@code shape} platí pre predok na sever a juh; na východ a západ sa pootočí. */
    public CryptFurniture(Properties properties, VoxelShape shape) {
        super(properties);
        along = shape;
        VoxelShape turned = Shapes.empty();
        for (var b : shape.toAabbs()) turned = Shapes.or(turned, Shapes.create(b.minZ, b.minY, b.minX, b.maxZ, b.maxY, b.maxX));
        across = turned;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, true).setValue(GOD, 0));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, LIT, GOD); }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext context) { return s.getValue(FACING).getAxis() == Direction.Axis.Z ? along : across; }

    @Override
    protected RenderShape getRenderShape(BlockState s) { return RenderShape.INVISIBLE; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new Body(pos, s); }

    /** Trón: klik naň posadí boha kultu, cudzieho nepustí. */
    public static final class Throne extends CryptFurniture {
        public Throne(Properties properties, VoxelShape shape) { super(properties, shape); }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (player instanceof ServerPlayer sp) CultService.sit(sp, pos, s.getValue(FACING));
            return InteractionResult.SUCCESS;
        }
    }

    /** Dar od ľudí: vyzdvihne ho len boh kultu. */
    public static final class Gift extends CryptFurniture {
        public Gift(Properties properties, VoxelShape shape) { super(properties, shape); }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (player instanceof ServerPlayer sp) CultService.collect(sp, pos);
            return InteractionResult.SUCCESS;
        }
    }

    /** Stôl biskupa a skriňa archívu: bohu otvoria okno kultu, skriňa rovno na archíve. */
    public static final class Desk extends CryptFurniture {
        private final int tab;

        /** {@code tab} = na ktorej záložke sa okno otvorí, −1 na úvodnej. */
        public Desk(Properties properties, VoxelShape shape, int tab) {
            super(properties, shape);
            this.tab = tab;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (player instanceof ServerPlayer sp) CultService.read(sp, pos, tab);
            return InteractionResult.SUCCESS;
        }
    }

    /** Znak jednej moci v kabinete kardinála: klik ju kardinálovi prikáže držať. */
    public static final class Emblem extends CryptFurniture {
        private final Cult.Power power;

        public Emblem(Properties properties, VoxelShape shape, Cult.Power power) {
            super(properties, shape);
            this.power = power;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (player instanceof ServerPlayer sp) {
                Cult.Refusal r = CultService.wield(sp, pos, power);
                CultService.say(sp, r == Cult.Refusal.NONE ? "report.power." + power.key() : r == Cult.Refusal.ALREADY ? "power." + power.key() + ".text" : CultService.key(r));
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Bez údajov; drží len kresbu. */
    public static final class Body extends BlockEntity {
        public Body(BlockPos pos, BlockState s) { super(CultContent.FURNITURE.get(), pos, s); }
    }
}
