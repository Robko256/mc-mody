package sk.realms.economy.content;

import com.mojang.serialization.MapCodec;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.casino.CasinoState;
import sk.realms.economy.casino.Odds;
import sk.realms.economy.world.CasinoService;

/**
 * Zariadenie Chrámu Fortúny (docs/economy/59): stoly, automaty, recepcia, brána a kolesá. Kus je mriežka šírka × hĺbka × výška, celý model
 * nesie jedna časť. Kladie ho len stavba kasína, predmet nemá; rozbitím jednej časti zmizne celý.
 */
public class CasinoBlock extends HorizontalDirectionalBlock implements EntityBlock {
    /** Rozmery sedia s {@code tools/art/kasino/bloky.py}; {@code high} = výška horného radu v bodoch. */
    public enum Piece {
        ROULETTE(5, 2, 1, 16), BLACKJACK(3, 2, 1, 16), POKER(5, 3, 1, 16), SLOTS(1, 1, 2, 16), SLOTS_CITRUS(1, 1, 2, 16), SLOTS_GRAPE(1, 1, 2, 16), SLOTS_GOLD(1, 1, 2, 16), DESK(5, 1, 3, 14),
        STOOL(1, 1, 1, 10), GATE(5, 1, 5, 16), WHEEL(7, 7, 1, 15), CREST(1, 1, 1, 0), FORTUNE(1, 1, 4, 16), THRONE(3, 2, 4, 12), CANDELABRA(1, 1, 3, 12), CHIPS(1, 1, 1, 8), SHELF(5, 1, 4, 14),
        BAR(5, 1, 1, 16), SOFA(3, 1, 1, 9), SOFA_PLUM(3, 1, 1, 9), SIGN(1, 1, 1, 0), LUSTER(1, 1, 1, 0), LUSTER_VIOLET(1, 1, 1, 0);

        public final int w, d, h, high;

        Piece(int w, int d, int h, int high) {
            this.w = w;
            this.d = d;
            this.h = h;
            this.high = high;
        }

        public String id() { return "casino_" + name().toLowerCase(Locale.ROOT); }

        public int parts() { return w * d * h; }

        /** Časť, ktorá nesie model a pozíciu v pláne stavby. */
        public int core() { return (d - 1) / 2 * w + w / 2; }

        /** Stoja pri ňom hostia z mesta. */
        public boolean guests() { return table(); }

        public boolean slots() { return ordinal() >= SLOTS.ordinal() && ordinal() <= SLOTS_GOLD.ordinal(); }

        /** Ktorý automat to je; názvy sú rovnaké. */
        public Odds.Machine machine() { return Odds.Machine.valueOf(name()); }

        /** Hýbu sa na ňom valce alebo koleso ({@link CasinoEntity}). */
        public boolean moves() { return slots() || this == ROULETTE || this == WHEEL; }

        /** Dá sa naň sadnúť. */
        public boolean seat() { return this == STOOL || this == SOFA || this == SOFA_PLUM; }

        /** Visí alebo svieti, prejde sa cez to. */
        boolean air() { return this == CREST || this == SIGN || this == LUSTER || this == LUSTER_VIOLET; }

        int light() {
            return switch (this) {
                case SLOTS, SLOTS_CITRUS, SLOTS_GRAPE, SLOTS_GOLD -> 9;
                case SIGN, LUSTER, LUSTER_VIOLET -> 15;
                case CANDELABRA -> 13;
                case SHELF -> 8;
                default -> 0;
            };
        }

        /** Hrá sa tu, takže záleží na sekcii. */
        boolean table() { return slots() || this == ROULETTE || this == BLACKJACK || this == POKER || this == WHEEL; }
    }

    /** Sekcia, v ktorej stôl stojí. */
    public enum Hall implements StringRepresentable {
        HALL, VIP, SALON, ALL_IN;

        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }

        public CasinoState.Section section() { return CasinoState.Section.values()[ordinal()]; }
    }

    public static final EnumProperty<Hall> HALL = EnumProperty.create("section", Hall.class);
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    /** Vlastnosti sa čítajú už v konštruktore predka (registrácia beží v jednom vlákne). */
    private static Piece building;

    public final Piece piece;
    private final @Nullable IntegerProperty part;

    private CasinoBlock(Piece piece, Properties p) {
        super(p);
        this.piece = piece;
        part = (IntegerProperty) stateDefinition.getProperty("part");
        BlockState s = stateDefinition.any().setValue(FACING, Direction.SOUTH);
        if (part != null) s = s.setValue(part, piece.core());
        if (s.hasProperty(HALL)) s = s.setValue(HALL, Hall.HALL);
        registerDefaultState(s.hasProperty(OPEN) ? s.setValue(OPEN, false) : s);
    }

    public static CasinoBlock create(Piece piece, Properties p) {
        building = piece;
        return new CasinoBlock(piece, p);
    }

    @Override protected MapCodec<? extends CasinoBlock> codec() { return simpleCodec(p -> create(piece, p)); }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
        if (building.parts() > 1) b.add(IntegerProperty.create("part", 0, building.parts() - 1));
        if (building.table()) b.add(HALL);
        if (building == Piece.GATE) b.add(OPEN);
    }

    public int part(BlockState s) { return part == null ? 0 : s.getValue(part); }

    /** Stav časti {@code n} toho istého kusa. */
    public BlockState with(BlockState s, int n) { return part == null ? s : s.setValue(part, n); }

    /** Posun časti od časti s modelom; doprava je smer, ktorý má po pravici ten, kto stojí za kusom a díva sa na hostí. */
    private BlockPos offset(BlockPos from, Direction facing, int a, int b, int sign) {
        int w = piece.w, d = piece.d, dx = b % w - a % w, dz = b / w % d - a / w % d, dy = b / (w * d) - a / (w * d);
        return from.relative(facing.getCounterClockWise(), dx * sign).relative(facing, dz * sign).above(dy * sign);
    }

    /** Miesto časti {@code n}, keď časť {@code own} stojí na {@code pos}. */
    public BlockPos at(BlockPos pos, BlockState s, int n) { return offset(pos, s.getValue(FACING), part(s), n, 1); }

    public BlockPos core(BlockPos pos, BlockState s) { return at(pos, s, piece.core()); }

    /** Postaví celý kus; {@code core} = miesto časti s modelom. */
    public static void placeAt(Level level, BlockPos core, BlockState s) {
        CasinoBlock b = (CasinoBlock) s.getBlock();
        BlockState c = b.with(s, b.piece.core());
        for (int i = 0; i < b.piece.parts(); i++) level.setBlock(b.at(core, c, i), b.with(s, i), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    // ---------------------------------------------------------------- tvar

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) {
        int n = part(s), row = n / (piece.w * piece.d), col = n % piece.w;
        boolean top = row == piece.h - 1;
        return switch (piece) {
            case CREST, SIGN, LUSTER, LUSTER_VIOLET -> Shapes.empty();
            case CANDELABRA -> Block.box(5, 0, 5, 11, 16, 11);
            case CHIPS -> Block.box(2, 0, 2, 14, 8, 14);
            case SHELF -> front(s, 0, 0, 12, 16);
            case THRONE -> n / 3 % 2 == 1 ? row == 0 ? Block.box(0, 0, 0, 16, 11, 16) : Shapes.empty() : Block.box(0, 0, 0, 16, 16, 16);
            case STOOL -> Block.box(4, 0, 4, 12, 10, 12);
            case GATE -> row == 0 && !s.getValue(OPEN) || row > 0 || col == 0 || col == 4 ? gate(s, col, row) : Shapes.empty();
            case DESK -> Shapes.or(front(s, 3, 0, 13, top ? 14 : 16));
            case SLOTS, SLOTS_CITRUS, SLOTS_GRAPE, SLOTS_GOLD -> front(s, 1, 0, 15, 16);
            default -> Block.box(0, 0, 0, 16, top ? piece.high : 16, 16);
        };
    }

    /** Otvorená brána: prejde sa stredom, tri bloky široko a štyri vysoko. */
    private static VoxelShape gate(BlockState s, int col, int row) {
        return s.getValue(OPEN) && col > 0 && col < 4 && row < 4 ? Shapes.empty() : front(s, 4, 0, 12, 16);
    }

    /** Doska cez celú šírku bunky; z0..z1 rastie smerom k predku. */
    private static VoxelShape front(BlockState s, double z0, double y0, double z1, double y1) {
        return switch (s.getValue(FACING)) {
            case NORTH -> Block.box(0, y0, 16 - z1, 16, y1, 16 - z0);
            case EAST -> Block.box(z0, y0, 0, z1, y1, 16);
            case WEST -> Block.box(16 - z1, y0, 0, 16 - z0, y1, 16);
            default -> Block.box(0, y0, z0, 16, y1, z1);
        };
    }

    // ---------------------------------------------------------------- správanie

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!piece.table() && !piece.seat() && piece != Piece.DESK && piece != Piece.GATE) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p) CasinoService.use(p, piece.seat() ? pos : core(pos, s), s, piece);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected BlockState updateShape(BlockState s, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir, BlockPos near, BlockState other, RandomSource r) {
        for (int i = 0; i < piece.parts(); i++) {
            if (at(pos, s, i).equals(near) && !(other.is(this) && part(other) == i && other.getValue(FACING) == s.getValue(FACING))) return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(s, level, ticks, pos, dir, near, other, r);
    }

    @Override protected boolean isRandomlyTicking(BlockState s) { return piece == Piece.GATE && part(s) == piece.core(); }

    /** Brána, ktorá bola mimo načítaného sveta, keď sa zmenilo, či je tu Dare. */
    @Override
    protected void randomTick(BlockState s, ServerLevel level, BlockPos pos, RandomSource r) { CasinoService.gate(level, pos, s); }

    @Override protected BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }

    @Override protected BlockState mirror(BlockState s, Mirror m) { return s.rotate(m.getRotation(s.getValue(FACING))); }

    @Override protected boolean isPathfindable(BlockState s, PathComputationType type) { return piece.air() || piece == Piece.GATE && s.getValue(OPEN); }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return piece.moves() && part(s) == piece.core() ? new CasinoEntity(pos, s) : null; }

    @Override
    protected boolean triggerEvent(BlockState s, Level level, BlockPos pos, int id, int value) { return level.getBlockEntity(pos) instanceof CasinoEntity e && e.triggerEvent(id, value); }

    /** Roztočí valce alebo koleso; {@code result} je to, na čom zastanú ({@link CasinoEntity#reels} alebo číslo). */
    public static void play(Level level, BlockPos core, int result) { level.blockEvent(core, level.getBlockState(core).getBlock(), CasinoEntity.PLAY, result); }

    @Override protected boolean propagatesSkylightDown(BlockState s) { return true; }
}
