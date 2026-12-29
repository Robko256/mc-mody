package sk.realms.religion.crypt;

import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.CandleBlock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jspecify.annotations.Nullable;
import sk.realms.religion.content.CryptFurniture;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.Cult.Refusal;
import sk.realms.religion.core.Cult.Site;
import sk.realms.religion.core.CultData;
import sk.realms.religion.core.God;
import sk.realms.religion.world.CultService;

/** Krypta vo svete: kontrola miesta, postupná stavba podľa {@link CryptPlan} a prepočet miest na skutočné súradnice. */
public final class Crypt {
    private static final int PER_TICK = 8;
    /** Čo sa ešte má položiť; po reštarte sa rozostavaná úroveň začne ukladať odznova. */
    private static final Map<Integer, Work> WORK = new HashMap<>();

    private record Work(int level, Iterator<Map.Entry<BlockPos, BlockState>> left) {
    }

    private Crypt() {
    }

    public static void reset() {
        WORK.clear();
    }

    public static Rotation rotation(int turn) { return Rotation.values()[Math.floorMod(turn, 4)]; }

    /** Koľko štvrťotáčok natočí +z (juh) do smeru hráča. */
    public static int turn(Direction look) {
        return switch (look) {
            case WEST -> Rotation.CLOCKWISE_90.ordinal();
            case NORTH -> Rotation.CLOCKWISE_180.ordinal();
            case EAST -> Rotation.COUNTERCLOCKWISE_90.ordinal();
            default -> 0;
        };
    }

    public static @Nullable ServerLevel level(MinecraftServer server, Site s) { return server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(s.world))); }

    public static BlockPos pos(Site s, BlockPos local) { return local.rotate(rotation(s.turn)).offset(s.x, s.y, s.z); }

    public static Vec3 pos(Site s, double x, double y, double z) {
        double dx = x - .5, dz = z - .5;
        Vec3 v = switch (rotation(s.turn)) {
            case NONE -> new Vec3(dx, y, dz);
            case CLOCKWISE_90 -> new Vec3(-dz, y, dx);
            case CLOCKWISE_180 -> new Vec3(-dx, y, -dz);
            case COUNTERCLOCKWISE_90 -> new Vec3(dz, y, -dx);
        };
        return v.add(s.x + .5, s.y, s.z + .5);
    }

    /** Uhol pohľadu k oltáru (+z krypty). */
    public static float yaw(Site s) { return rotation(s.turn).rotate(Direction.SOUTH).toYRot(); }

    public static boolean inside(Site s, ServerLevel level, Vec3 at) {
        if (s.built < 1 || !level.dimension().identifier().toString().equals(s.world)) return false;
        Vec3 v = local(s, at);
        return CryptPlan.inside(s.built, v.x, v.y, v.z);
    }

    /** Skutočné súradnice prepočíta na miestne, opak {@link #pos(Site, double, double, double)}. */
    public static Vec3 local(Site s, Vec3 at) {
        double dx = at.x - s.x - .5, dz = at.z - s.z - .5;
        Vec3 v = switch (rotation(s.turn)) {
            case NONE -> new Vec3(dx, 0, dz);
            case CLOCKWISE_90 -> new Vec3(dz, 0, -dx);
            case CLOCKWISE_180 -> new Vec3(-dx, 0, -dz);
            case COUNTERCLOCKWISE_90 -> new Vec3(-dz, 0, dx);
        };
        return new Vec3(v.x + .5, at.y - s.y, v.z + .5);
    }

    private static boolean natural(BlockState b) {
        return b.isAir() || b.canBeReplaced() || b.is(BlockTags.OVERWORLD_CARVER_REPLACEABLES) || b.is(BlockTags.SUBSTRATE_OVERWORLD) || b.is(BlockTags.DIRT) || b.is(Blocks.DIRT_PATH) || b.is(BlockTags.SAND) || b.is(BlockTags.LOGS) || b.is(BlockTags.LEAVES)
                || b.is(BlockTags.BASE_STONE_OVERWORLD) || b.is(Tags.Blocks.ORES) || b.is(Tags.Blocks.GRAVELS) || b.is(Tags.Blocks.STONES);
    }

    /** Nad zemou smie byť len príroda, pod stavbou musí byť zem a nie voda. */
    static boolean surface(ServerLevel level, BlockPos ground, int turn, int half, int deep, int high) {
        for (int x = -half; x <= half; x++) for (int z = 0; z <= deep; z++) for (int y = -1; y <= high; y++) {
            BlockState b = level.getBlockState(new BlockPos(x, y, z).rotate(rotation(turn)).offset(ground));
            if (!natural(b) || !b.getFluidState().isEmpty() || y == -1 && b.canBeReplaced() || y >= 2 && !b.isAir() && !b.canBeReplaced() && !b.is(BlockTags.LEAVES) && !b.is(BlockTags.LOGS)) return false;
        }
        return true;
    }

    /** Dá sa tu postaviť? {@code ground} je blok zeme, na ktorý hráč klikol. */
    public static Refusal check(ServerLevel level, BlockPos ground, int turn) {
        if (ground.getY() + CryptPlan.FLOOR - 1 <= level.getMinY() || ground.getY() + 12 >= level.getMaxY()) return Refusal.PLACE;
        Rotation r = rotation(turn);
        if (!surface(level, ground, turn, 4, 8, 8)) return Refusal.PLACE;
        for (BlockPos l : CryptPlan.underground()) {
            BlockPos p = l.rotate(r).offset(ground);
            if (level.getBlockEntity(p) != null || !natural(level.getBlockState(p))) return Refusal.PLACE;
        }
        return Refusal.NONE;
    }

    public static Refusal found(ServerLevel level, Cult c, BlockPos ground, Direction look) {
        if (c.pope() == null) return Refusal.NO_POPE;
        if (c.site != null) return Refusal.ALREADY;
        int turn = turn(look);
        Refusal r = check(level, ground, turn);
        if (r != Refusal.NONE) return r;
        Site s = new Site();
        s.world = level.dimension().identifier().toString();
        s.x = ground.getX();
        s.y = ground.getY();
        s.z = ground.getZ();
        s.turn = turn;
        c.site = s;
        CultData.get(level.getServer()).setDirty();
        return r;
    }

    /** Kus stavby, ak je krypta za úrovňou kultu a jej miesto je načítané. */
    public static void tick(MinecraftServer server, Cult c) {
        CultData d = CultData.get(server);
        Site s = c.site;
        if (s == null || s.built >= c.level && s.plan >= CryptPlan.VERSION) return;
        ServerLevel level = level(server, s);
        if (level == null || !level.isLoaded(pos(s, BlockPos.ZERO)) || !level.isLoaded(pos(s, new BlockPos(CryptPlan.CELL, 0, CryptPlan.END + 1))) || !level.isLoaded(pos(s, new BlockPos(-CryptPlan.CELL, 0, CryptPlan.END + 1)))) return;
        if (s.built >= c.level) {
            refresh(level, c, s);
            d.setDirty();
            return;
        }
        int next = s.built + 1;
        Work w = WORK.get(c.seat);
        if (w == null || w.level != next) WORK.put(c.seat, w = new Work(next, new ArrayList<>(CryptPlan.of(next, c.kind()).entrySet()).iterator()));
        if (next > 1) vacate(level, s);
        for (int i = 0; i < PER_TICK && w.left.hasNext(); ) if (put(level, s, w.left.next())) i++;
        if (w.left.hasNext()) return;
        WORK.remove(c.seat);
        s.built = next;
        s.plan = CryptPlan.VERSION;
        lights(server, c);
        Wall.show(server, c);
        c.report(c.day, "built", Integer.toString(next));
        d.setDirty();
        BlockPos at = pos(s, new BlockPos(0, 1, 0));
        level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2, .6F);
    }

    /** Svietniky ukazujú vplyv kultu: pri 50 % z nich horí polovica. */
    public static void lights(MinecraftServer server, Cult c) {
        if (c.dark) return;
        Site s = c.site;
        ServerLevel level = s == null || s.built < 1 ? null : level(server, s);
        if (level == null || !level.isLoaded(pos(s, BlockPos.ZERO))) return;
        List<BlockPos> lamps = CryptPlan.of(s.built, c.kind()).entrySet().stream().filter(e -> e.getValue().is(CultContent.CANDELABRUM)).map(e -> pos(s, e.getKey())).toList();
        int on = Math.ceilDiv(lamps.size() * c.influence, 100);
        for (int i = 0; i < lamps.size(); i++) {
            BlockState b = level.getBlockState(lamps.get(i));
            if (b.is(CultContent.CANDELABRUM) && b.getValue(CryptFurniture.LIT) != i < on) level.setBlockAndUpdate(lamps.get(i), b.setValue(CryptFurniture.LIT, i < on));
        }
    }

    /** Úkryt: zhasne alebo znova rozsvieti sviečky a svietniky v krypte. */
    public static void hide(MinecraftServer server, Cult c, boolean dark) {
        Site s = c.site;
        ServerLevel level = s == null || s.built < 1 ? null : level(server, s);
        if (level == null || c.dark == dark) return;
        c.dark = dark;
        for (BlockPos l : CryptPlan.of(s.built, c.kind()).keySet()) {
            if (l.getY() >= 0) continue;
            BlockPos p = pos(s, l);
            BlockState b = level.getBlockState(p);
            if ((b.getBlock() instanceof net.minecraft.world.level.block.CandleBlock || dark && b.is(CultContent.CANDELABRUM)) && b.getValue(CryptFurniture.LIT) == dark)
                level.setBlock(p, b.setValue(CryptFurniture.LIT, !dark), Block.UPDATE_ALL | Block.UPDATE_KNOWN_SHAPE);
        }
        lights(server, c);
        Wall.archive(server, c);
        Wall.power(server, c);
        CultData.get(server).setDirty();
    }

    /** Kto stojí v pivnici, keď sa z nej začne kopať sieň, vyjde pred chatrč. */
    private static void vacate(ServerLevel level, Site s) {
        Vec3 out = pos(s, .5, 1, -1.5);
        for (ServerPlayer p : List.copyOf(level.players())) if (inside(s, level, p.position())) {
            p.teleportTo(level, out.x, out.y, out.z, Set.of(), yaw(s), 0, true);
            CultService.say(p, "crypt.outside");
        }
    }

    /** Postaví celú úroveň naraz (testy a snímky). */
    public static void finish(MinecraftServer server, Cult c) {
        Site s = c.site;
        ServerLevel level = s == null ? null : level(server, s);
        if (level == null) return;
        WORK.remove(c.seat);
        while (s.built < c.level) {
            for (var e : CryptPlan.of(s.built + 1, c.kind()).entrySet()) put(level, s, e);
            s.built++;
            s.plan = CryptPlan.VERSION;
        }
        Wall.show(server, c);
        CultData.get(server).setDirty();
    }

    /** Staršej krypte doplní nové časti; na miesto, kde má hráč truhlicu alebo iný blok s obsahom, nesiahne. */
    private static void refresh(ServerLevel level, Cult c, Site s) {
        for (var e : CryptPlan.of(s.built, c.kind()).entrySet()) {
            var old = level.getBlockEntity(pos(s, e.getKey()));
            boolean niche = java.util.stream.IntStream.range(0, Cult.CANDLES).anyMatch(i -> CryptPlan.niche(i).equals(e.getKey()));
            // Pavučiny, sviečky a prázdne sudy starej pivnice v salóne nemajú čo robiť.
            var was = level.getBlockState(pos(s, e.getKey()));
            boolean junk = was.is(Blocks.COBWEB) || was.getBlock() instanceof CandleBlock || old instanceof BarrelBlockEntity barrel && barrel.isEmpty();
            if (junk && e.getValue().isAir()) level.removeBlock(pos(s, e.getKey()), false);
            else if ((!e.getValue().isAir() || niche) && (old == null || old instanceof CryptFurniture.Body)) put(level, s, e);
        }
        s.plan = CryptPlan.VERSION;
        lights(level.getServer(), c);
        Wall.show(level.getServer(), c);
    }

    static boolean put(ServerLevel level, Site s, Map.Entry<BlockPos, BlockState> e) {
        BlockPos p = pos(s, e.getKey());
        // Archív a siene za ním sa kopú až neskôr: truhlicu, ktorú tam má medzitým hráč, nezničí.
        if (CryptPlan.later(e.getKey()) && CultData.get(level.getServer()).cults().stream().anyMatch(c -> c.site == s) && level.getBlockEntity(p) != null && !(level.getBlockEntity(p) instanceof CryptFurniture.Body)) return false;
        BlockState b = e.getValue().rotate(rotation(s.turn));
        if (level.getBlockState(p) == b) return false;
        level.setBlock(p, b, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        return true;
    }

    /** Kde v krypte stojí tento člen; {@code null} = nie je tu, lebo je v meste alebo sa nezmestí. */
    public static CryptPlan.@Nullable Stand stand(Cult c, Cult.Member m) {
        Site s = c.site;
        if (s == null || s.built < 1 || Shop.serves(c, m)) return null;
        if (c.kind() == God.FOUNDER) {
            if (m.rank == Cult.Rank.ARCHCARDINAL) return CryptPlan.arch(s.built);
            if (m.rank == Cult.Rank.CARDINAL && m.power != null) return CryptPlan.cardinal(s.built, m.power);
        }
        int n = 0;
        for (Cult.Member x : c.members) {
            if (x == m) break;
            if (x.rank == m.rank) n++;
        }
        if (s.built > 1) return CryptPlan.place(s.built, m.rank, n);
        return m.rank == Cult.Rank.POPE ? CryptPlan.pope(1) : n == 0 ? CryptPlan.first() : null;
    }
}
