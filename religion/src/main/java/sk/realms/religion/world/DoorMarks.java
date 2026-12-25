package sk.realms.religion.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Minds;
import sk.realms.religion.content.Courier;
import sk.realms.religion.content.CryptFurniture;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.CultData;

/** Znak mory pred dverami človeka, ktorého si pápež vyhliadol. Jeden za noc, po troch dňoch zmizne; susedia si začnú šepkať. */
public final class DoorMarks {
    /** Ako ďaleko od človeka alebo jeho domu sa hľadajú dvere a koľko susedov znak vyľaká. */
    private static final int REACH = 9, NEAR = 12, FEAR = 30;

    /** Mory na oknách označených domov, kľúčom je človek; vo svete sú len v noci a neukladajú sa. */
    private static final Map<String, Courier> SITTING = new HashMap<>();

    private DoorMarks() {
    }

    static void reset() { SITTING.clear(); }

    /** V noci na každý označený dom sadne mora, ráno odletí. */
    public static void perch(MinecraftServer server, Cult c) {
        SITTING.entrySet().removeIf(e -> {
            Courier m = e.getValue();
            if (m.kind() != c.kind() || !m.isRemoved() && m.level().isDarkOutside() && c.marks.stream().anyMatch(x -> x.person.equals(e.getKey()))) return false;
            m.discard();
            return true;
        });
        for (Cult.Mark m : c.marks) {
            ServerLevel l = SITTING.containsKey(m.person) ? null : level(server, m.world);
            BlockPos at = new BlockPos(m.x, m.y, m.z);
            if (l == null || !l.isDarkOutside() || !l.hasChunksAt(at.offset(-7, 0, -7), at.offset(7, 0, 7)) || l.players().stream().noneMatch(p -> p.blockPosition().closerThan(at, 64))) continue;
            Courier b = CultContent.COURIER.get().create(l, EntitySpawnReason.EVENT);
            Sill w = b == null ? null : sill(l, at);
            if (w == null) continue;
            b.perch();
            b.kind(c.kind());
            b.snapTo(w.at.x, w.at.y, w.at.z, w.out.toYRot(), 0);
            l.addFreshEntity(b);
            SITTING.put(m.person, b);
        }
    }

    /** Kde práve mory sedia (snímky). */
    public static List<Vec3> moths() { return SITTING.values().stream().map(Courier::position).toList(); }

    private record Sill(Vec3 at, Direction out) {
    }

    /** Najbližšie sklo, ktoré má zvonka oblohu; dom bez okna má moru na dverách. */
    private static @Nullable Sill sill(ServerLevel l, BlockPos near) {
        Sill door = null;
        for (BlockPos p : BlockPos.withinManhattan(near, 6, 3, 6)) {
            BlockState b = l.getBlockState(p);
            boolean pane = b.getBlock() instanceof IronBarsBlock && !b.is(Blocks.IRON_BARS), glass = b.is(Tags.Blocks.GLASS_BLOCKS), top = b.getBlock() instanceof DoorBlock && b.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER;
            if (!pane && !glass && (!top || door != null)) continue;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos o = p.relative(d);
                if (!l.getBlockState(o).isAir() || !open(l, o.relative(d, 2)) || l.getBlockState(p.relative(d.getOpposite())).isCollisionShapeFullBlock(l, p.relative(d.getOpposite()))) continue;
                if (pane && (d.getAxis() == Direction.Axis.X ? b.getValue(IronBarsBlock.EAST) || b.getValue(IronBarsBlock.WEST) : b.getValue(IronBarsBlock.NORTH) || b.getValue(IronBarsBlock.SOUTH))) continue;
                Sill s = new Sill(Vec3.atBottomCenterOf(p).add(0, .1, 0).add(d.getUnitVec3().scale(pane ? .12 : .56)), d);
                if (!top) return s;
                door = s;
            }
        }
        return door;
    }

    private static @Nullable ServerLevel level(MinecraftServer server, String world) { return server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(world))); }

    /** Raz za sekundu. */
    static void tick(MinecraftServer server, Cult c) {
        if (c.level == 0) return;
        if (server.getTickCount() % 400 == 0) for (Cult.Mark m : c.marks) {
            ServerLevel l = level(server, m.world);
            BlockPos p = new BlockPos(m.x, m.y, m.z);
            if (l != null && l.isLoaded(p) && l.isDarkOutside()) l.playSound(null, p, CultContent.WHISPER.get(), SoundSource.AMBIENT, .5F, 1.1F);
        }
        if (server.getTickCount() % 100 != 0) return;
        clean(server, c);
        perch(server, c);
        if (c.marked >= c.day || c.marks.size() >= Cult.MARKS || !server.overworld().isDarkOutside() || c.hand() == null) return;
        for (UUID id : wanted(server, c)) if (draw(server, c, id)) return;
    }

    /** Zotrie staré znaky; v nenačítanom kuse sveta počkajú. */
    public static void clean(MinecraftServer server, Cult c) {
        if (c.marks.removeIf(m -> {
            ServerLevel l = level(server, m.world);
            BlockPos p = new BlockPos(m.x, m.y, m.z);
            if (l == null) return true;
            if (c.day - m.day < Cult.MARK_DAYS || !l.isLoaded(p)) return false;
            if (l.getBlockState(p).is(CultContent.MARK)) l.removeBlock(p, false);
            return true;
        })) CultService.dirty(server);
    }

    /** Pripravovaní, a ak pápež smie vyberať sám, aj tí, čo by boli na rade. */
    private static List<UUID> wanted(MinecraftServer server, Cult c) {
        List<UUID> out = new ArrayList<>();
        for (Cult.Subject s : c.subjects) out.add(s.uuid());
        if (c.freedom != Cult.Freedom.ASKS) for (People.Pick p : People.subjects(server, c, 6)) out.add(p.person().id());
        out.removeIf(id -> c.marks.stream().anyMatch(m -> m.person.equals(id.toString())));
        return out;
    }

    /** Nakreslí znak pred najbližšie dvere; {@code false} = človek nemá v načítanom svete dom. */
    public static boolean draw(MinecraftServer server, Cult c, UUID id) {
        Folk.Person p = Folk.find(server, id);
        Folk.Where w = p == null ? null : Folk.where(server, id);
        ServerLevel l = w == null ? null : server.getLevel(w.level());
        BlockPos at = l == null ? null : spot(l, w.pos());
        if (at == null) return false;
        l.setBlock(at, CultContent.MARK.get().defaultBlockState().setValue(CryptFurniture.FACING, Direction.NORTH).setValue(CryptFurniture.GOD, c.kind().ordinal()), Block.UPDATE_ALL);
        l.playSound(null, at, CultContent.WHISPER.get(), SoundSource.AMBIENT, .7F, 1);
        Cult.Mark m = new Cult.Mark();
        m.world = l.dimension().identifier().toString();
        m.person = id.toString();
        m.x = at.getX();
        m.y = at.getY();
        m.z = at.getZ();
        m.day = c.marked = c.day;
        c.marks.add(m);
        int n = 0;
        for (Folk.Person o : Folk.all(server).values()) {
            if (n >= NEAR) break;
            if (o.id().equals(id) || CultData.get(server).taken(o.id().toString()) || o.roles().stream().noneMatch(x -> p.roles().stream().anyMatch(y -> y.place().equals(x.place())))) continue;
            Minds.impose(server, o.id(), Emotion.FEAR, FEAR, id.toString(), p.name(), Cult.MARK_DAYS);
            n++;
        }
        c.report(c.day, "marked", p.name());
        CultService.dirty(server);
        return true;
    }

    private static @Nullable BlockPos spot(ServerLevel l, BlockPos near) {
        if (!l.hasChunksAt(near.offset(-REACH - 1, 0, -REACH - 1), near.offset(REACH + 1, 0, REACH + 1))) return null;
        for (BlockPos p : BlockPos.withinManhattan(near, REACH, 4, REACH)) {
            BlockState b = l.getBlockState(p);
            if (!(b.getBlock() instanceof DoorBlock) || b.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER) continue;
            for (Direction d : List.of(b.getValue(DoorBlock.FACING).getOpposite(), b.getValue(DoorBlock.FACING))) {
                if (!open(l, p.relative(d, 2))) continue;
                // Pred dverami býva schodík alebo chodník, vtedy znak skončí o krok ďalej.
                for (int k = 1; k <= 2; k++) for (int y = 0; y >= -1; y--) if (flat(l, p.relative(d, k).above(y))) return p.relative(d, k).above(y);
            }
        }
        return null;
    }

    /** Nad miestom nie je strecha. Podľa výšky terénu, lebo svetlo sa po stavbe dopočíta až neskôr. */
    private static boolean open(ServerLevel l, BlockPos p) { return l.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ()) <= p.getY(); }

    /** Voľné miesto na takmer celom bloku; hlinený chodník je o kúsok nižší než blok. */
    private static boolean flat(ServerLevel l, BlockPos o) {
        var under = l.getBlockState(o.below()).getCollisionShape(l, o.below());
        return l.getBlockState(o).isAir() && !under.isEmpty() && under.max(Direction.Axis.Y) >= .9 && Block.isShapeFullBlock(net.minecraft.world.phys.shapes.Shapes.or(under, net.minecraft.world.phys.shapes.Shapes.box(0, .9, 0, 1, 1, 1)));
    }
}
