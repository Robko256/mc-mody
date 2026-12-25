package sk.realms.religion.world;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Minds;
import sk.realms.religion.content.CryptFurniture;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.core.Cult;

/** Znak mory pred dverami človeka, ktorého si pápež vyhliadol. Jeden za noc, po troch dňoch zmizne; susedia si začnú šepkať. */
public final class DoorMarks {
    /** Ako ďaleko od človeka alebo jeho domu sa hľadajú dvere a koľko susedov znak vyľaká. */
    private static final int REACH = 9, NEAR = 12, FEAR = 30;

    private DoorMarks() {
    }

    private static @Nullable ServerLevel level(MinecraftServer server, String world) { return server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(world))); }

    /** Raz za sekundu. */
    static void tick(MinecraftServer server) {
        Cult c = CultService.cult(server);
        if (c.level == 0) return;
        if (server.getTickCount() % 400 == 0) for (Cult.Mark m : c.marks) {
            ServerLevel l = level(server, m.world);
            BlockPos p = new BlockPos(m.x, m.y, m.z);
            if (l != null && l.isLoaded(p) && l.isDarkOutside()) l.playSound(null, p, CultContent.WHISPER.get(), SoundSource.AMBIENT, .5F, 1.1F);
        }
        if (server.getTickCount() % 100 != 0) return;
        clean(server, c);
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
        l.setBlock(at, CultContent.MARK.get().defaultBlockState().setValue(CryptFurniture.FACING, Direction.NORTH), Block.UPDATE_ALL);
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
            if (o.id().equals(id) || c.has(o.id().toString()) || o.roles().stream().noneMatch(x -> p.roles().stream().anyMatch(y -> y.place().equals(x.place())))) continue;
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
                if (!l.canSeeSky(p.relative(d, 2))) continue;
                // Pred dverami býva schodík alebo chodník, vtedy znak skončí o krok ďalej.
                for (int k = 1; k <= 2; k++) for (int y = 0; y >= -1; y--) if (flat(l, p.relative(d, k).above(y))) return p.relative(d, k).above(y);
            }
        }
        return null;
    }

    /** Voľné miesto na takmer celom bloku; hlinený chodník je o kúsok nižší než blok. */
    private static boolean flat(ServerLevel l, BlockPos o) {
        var under = l.getBlockState(o.below()).getCollisionShape(l, o.below());
        return l.getBlockState(o).isAir() && !under.isEmpty() && under.max(Direction.Axis.Y) >= .9 && Block.isShapeFullBlock(net.minecraft.world.phys.shapes.Shapes.or(under, net.minecraft.world.phys.shapes.Shapes.box(0, .9, 0, 1, 1, 1)));
    }
}
