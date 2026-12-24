package sk.realms.civilization.build;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import sk.realms.civilization.build.Blueprint.Kind;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.content.DeskBlock;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.world.CivSavedData;
import sk.realms.civilization.world.CivilizationService;

/**
 * Budova, ktorú hráč postavil sám: označí ju na mape a osada ju začne používať. Druh sa zistí podľa pracovného stola,
 * bez neho podľa postelí. Bloky ostávajú hráčove, osada ich neopravuje ani nebúra.
 */
public final class OwnBuild {
    public static final int MIN = 4, MAX = 48;
    private static final int UP = 48, DOWN = 16;

    private OwnBuild() {
    }

    private static Kind kind(Settlement s, Block desk) {
        if (desk == CivContent.WAREHOUSE.get()) return Kind.WAREHOUSE;
        for (Kind k : Kind.values()) {
            // Palác potrebuje sálu a pivnicu podľa plánu.
            if (k.shared()) continue;
            Blueprint p = Blueprint.of(s.focus(), k);
            if (p == null || k == Kind.TOWN_HALL || k == Kind.CEMETERY || k.home()) continue;
            for (Blueprint.Part part : p.layout(Direction.NORTH)) if (part.state().getBlock() instanceof DeskBlock) {
                if (part.state().getBlock() == desk) return k;
                break;
            }
        }
        return null;
    }

    /** Je nad miestom strecha (nie lístie)? */
    private static boolean covered(ServerLevel level, BlockPos at) {
        BlockPos.MutableBlockPos p = at.mutable();
        for (int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()); p.getY() <= top; ) {
            BlockState b = level.getBlockState(p.move(Direction.UP));
            if (!b.getCollisionShape(level, p).isEmpty() && !b.is(net.minecraft.tags.BlockTags.LEAVES)) return true;
        }
        return false;
    }

    /** Zapíše budovu. Vráti dôvod odmietnutia, alebo prázdny text. */
    public static String register(ServerLevel level, Settlement s, int ax, int az, int bx, int bz) {
        int x0 = Math.min(ax, bx), x1 = Math.max(ax, bx), z0 = Math.min(az, bz), z1 = Math.max(az, bz);
        if (x1 - x0 + 1 < MIN || z1 - z0 + 1 < MIN) return "realms_civilization.own.small";
        if (x1 - x0 + 1 > MAX || z1 - z0 + 1 > MAX) return "realms_civilization.own.big";
        if (!s.contains(new BlockPos(x0, 0, z0)) || !s.contains(new BlockPos(x1, 0, z1))) return "realms_civilization.land.outside";
        if (!level.hasChunksAt(x0, z0, x1, z1)) return "realms_civilization.road.far";
        CivilizationState state = CivilizationService.state(level.getServer());
        for (Site x : state.sitesOf(s.id())) {
            var b = x.box();
            if (b != null && b.minX() <= x1 && b.maxX() >= x0 && b.minZ() <= z1 && b.maxZ() >= z0) return "realms_civilization.own.overlap";
        }
        for (var p : s.budget().parcels) if (p.overlaps(x0, z0, x1, z1)) return "realms_civilization.place.parcel";
        if (s.admin().wall != null && s.admin().wall.overlaps(x0, z0, x1, z1)) return "realms_civilization.place.wall";
        // Dvere najbližšie k okraju označenia určia vchod aj výšku prízemia.
        BlockPos door = null, desk = null;
        Kind kind = null;
        int beds = 0, best = Integer.MAX_VALUE, top = Integer.MIN_VALUE, low = Integer.MAX_VALUE;
        boolean open = false;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            int high = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            for (int y = high; y > Math.max(level.getMinY(), high - UP - DOWN); y--) {
                BlockState b = level.getBlockState(p.set(x, y, z));
                if (b.isAir()) continue;
                if (!BuildSite.natural(b)) {
                    top = Math.max(top, y);
                    low = Math.min(low, y);
                }
                if (b.getBlock() instanceof DoorBlock && b.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                    int edge = Math.min(Math.min(x - x0, x1 - x), Math.min(z - z0, z1 - z));
                    if (edge < best) {
                        best = edge;
                        door = p.immutable();
                    }
                } else if (b.getBlock() instanceof BedBlock && b.getValue(BedBlock.PART) == BedPart.HEAD) {
                    beds++;
                    open |= !covered(level, p);
                } else if (desk == null && (b.getBlock() instanceof DeskBlock || b.is(CivContent.WAREHOUSE.get()))) {
                    Kind k = kind(s, b.getBlock());
                    if (k == null) continue;
                    kind = k;
                    desk = p.immutable();
                    open |= !covered(level, p);
                }
            }
        }
        if (kind == null && beds > 0) kind = beds > 4 ? Kind.LARGE_HOUSE : Kind.HOUSE;
        if (kind == null) return "realms_civilization.own.no_desk";
        if (door == null) return "realms_civilization.own.no_door";
        if (open) return "realms_civilization.own.no_roof";
        int west = door.getX() - x0, east = x1 - door.getX(), north = door.getZ() - z0;
        Direction front = best == west ? Direction.WEST : best == east ? Direction.EAST : best == north ? Direction.NORTH : Direction.SOUTH;
        BlockPos origin = new BlockPos(x0, door.getY(), z0);
        String id = Blueprint.ownId(kind, x1 - x0 + 1, z1 - z0 + 1, low - origin.getY(), top - origin.getY(), front, door.subtract(origin), desk == null ? null : desk.subtract(origin), beds);
        Site site = new Site(UUID.randomUUID(), s.id(), id, origin, front);
        site.setState(Site.State.DONE);
        site.status = Site.Status.DONE;
        site.percent = 100;
        site.setStep(100);
        state.sites().add(site);
        sk.realms.civilization.world.Hooks.building(level.getServer(), s, site, true);
        CivilizationService.rescan(level, s);
        RoadService.connect(level, s, site);
        CivSavedData.get(level.getServer()).setDirty();
        return "";
    }
}
