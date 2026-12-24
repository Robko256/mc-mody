package sk.realms.civilization.build;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.world.CivSavedData;
import sk.realms.civilization.world.CivilizationService;

/** Kontrola miesta a zadanie stavby. Dôvod odmietnutia je kľúč prekladu, prázdny text = dá sa stavať. */
public final class BuildSite {
    /** O koľko blokov smie terén vyčnievať nad pozemok a chýbať pod ním. */
    static final int MAX_CUT = 6, MAX_FILL = 6;

    private BuildSite() {
    }

    /** Časť kontroly, ktorú vie aj klient: terén, voda, ľudské stavby. */
    public static String terrain(Level level, Blueprint plan, BlockPos origin, Direction facing, java.util.function.LongPredicate road) {
        BoundingBox b = plan.box(origin, facing);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int y0 = origin.getY();
        // Pivnica smie zasahovať až po dno sveta (plochý svet), čo sa nezmestí, sa vynechá.
        if (level.isOutsideBuildHeight(y0 - 1) || level.isOutsideBuildHeight(b.maxY())) return "realms_civilization.place.height";
        for (int x = b.minX(); x <= b.maxX(); x++) {
            for (int z = b.minZ(); z <= b.maxZ(); z++) {
                boolean ground = false;
                for (int y = b.maxY(); y >= Math.max(level.getMinY(), y0 - MAX_FILL - 1); y--) {
                    BlockState s = level.getBlockState(p.set(x, y, z));
                    if (s.isAir()) continue;
                    // Pod najnižším blokom plánu už na ničom nezáleží, ak je tam pevná zem.
                    if (ground && y < b.minY()) break;
                    if (!s.getFluidState().isEmpty()) return "realms_civilization.place.water";
                    if (!natural(s) && !((RoadService.surface(s) || InfraService.furniture(s)) && road.test(p.asLong()))) return "realms_civilization.place.occupied";
                    if (ground) continue;
                    if (s.canBeReplaced() || s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.getCollisionShape(level, p).isEmpty()) continue;
                    ground = true;
                    if (y >= y0 + MAX_CUT) return "realms_civilization.place.steep";
                }
                if (!ground) return "realms_civilization.place.steep";
            }
        }
        return "";
    }

    static boolean natural(BlockState s) {
        return s.canBeReplaced() || s.is(BlockTags.OVERWORLD_CARVER_REPLACEABLES) || s.is(BlockTags.DIRT) || s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES)
                || s.is(BlockTags.SNOW) || s.is(BlockTags.ICE) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD)
                || s.is(Blocks.BEDROCK) || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.CLAY) || s.is(Blocks.GRAVEL) || s.is(Blocks.DIRT_PATH) || s.is(Blocks.PUMPKIN) || s.is(Blocks.MELON) || s.is(Blocks.CACTUS)
                || s.is(Blocks.BAMBOO) || s.is(Blocks.SUGAR_CANE) || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.RED_MUSHROOM_BLOCK) || s.is(Blocks.MUSHROOM_STEM)
                || s.is(Blocks.BROWN_MUSHROOM) || s.is(Blocks.RED_MUSHROOM) || s.is(Blocks.BEE_NEST)
                // Čo príroda bežne necháva na povrchu a tesne pod ním: rudy, mach, kríky, kvaple.
                || s.is(net.neoforged.neoforge.common.Tags.Blocks.ORES) || s.is(Blocks.MOSS_BLOCK) || s.is(Blocks.MOSS_CARPET) || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.AZALEA)
                || s.is(Blocks.FLOWERING_AZALEA) || s.is(Blocks.DRIPSTONE_BLOCK) || s.is(Blocks.POINTED_DRIPSTONE) || s.is(Blocks.COBWEB) || s.is(Blocks.LILY_PAD) || s.is(Blocks.MANGROVE_ROOTS)
                || s.is(Blocks.MUDDY_MANGROVE_ROOTS) || s.is(Blocks.BIG_DRIPLEAF) || s.is(Blocks.BIG_DRIPLEAF_STEM) || s.is(Blocks.SMALL_DRIPLEAF) || s.is(Blocks.COCOA) || s.is(Blocks.SMOOTH_BASALT)
                || s.is(Blocks.CALCITE) || s.is(Blocks.SANDSTONE) || s.is(Blocks.RED_SANDSTONE) || s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.OBSIDIAN);
    }

    /** Úplná kontrola na serveri. */
    public static String problem(ServerPlayer player, Blueprint plan, BlockPos origin, Direction facing) {
        if (player.level().dimension() != Level.OVERWORLD) return "realms_civilization.found.overworld_only";
        CivilizationState state = CivilizationService.state(player.level().getServer());
        Optional<Settlement> own = own(state, player, origin);
        return own.isEmpty() ? "realms_civilization.chronicle.no_settlement" : problem(player.level(), state, own.get(), plan, origin, facing, RoadService.known(own.get()));
    }

    /** Vlastné sídlo, na ktorého území sa stavia; mimo nich hlavné (stavbu potom odmietne územie). */
    private static Optional<Settlement> own(CivilizationState state, ServerPlayer player, BlockPos at) {
        return state.at(at).filter(s -> s.owner().equals(player.getUUID())).or(() -> state.ownedBy(player.getUUID()));
    }

    static String problem(Level level, CivilizationState state, Settlement s, Blueprint plan, BlockPos origin, Direction facing, java.util.function.LongPredicate road) {
        if (!plan.fits(s.focus())) return "realms_civilization.place.focus";
        BoundingBox b = plan.box(origin, facing);
        if (!s.contains(new BlockPos(b.minX(), 0, b.minZ())) || !s.contains(new BlockPos(b.maxX(), 0, b.maxZ()))) return "realms_civilization.place.territory";
        for (var p : s.budget().parcels) if (p.overlaps(b.minX(), b.minZ(), b.maxX(), b.maxZ())) return "realms_civilization.place.parcel";
        if (s.admin().wall != null && s.admin().wall.overlaps(b.minX(), b.minZ(), b.maxX(), b.maxZ())) return "realms_civilization.place.wall";
        for (Site x : state.sitesOf(s.id())) {
            Blueprint other = Blueprint.get(x.plan());
            if (other == null) continue;
            for (var z : x.workplace().zones) if (z.overlaps(b.minX(), b.minZ(), b.maxX(), b.maxZ())) return "realms_civilization.place.zone";
            if (x.box().intersects(b)) return "realms_civilization.place.overlap";
            if (plan.kind() == Blueprint.Kind.TOWN_HALL && other.kind() == Blueprint.Kind.TOWN_HALL) return "realms_civilization.place.second_hall";
        }
        if (!level.hasChunksAt(b.minX(), b.minZ(), b.maxX(), b.maxZ())) return "realms_civilization.place.territory";
        return terrain(level, plan, origin, facing, road);
    }

    /** Založí stavbu. Vráti dôvod odmietnutia, alebo prázdny text. */
    public static String order(ServerPlayer player, Blueprint plan, BlockPos origin, Direction facing) {
        String problem = problem(player, plan, origin, facing);
        if (!problem.isEmpty()) return problem;
        ServerLevel level = player.level();
        add(level, own(CivilizationService.state(level.getServer()), player, origin).orElseThrow(), plan, origin, facing);
        return "";
    }

    /** Stavba, ktorú nezadáva hráč priamo v teréne (štvrť, správca). */
    public static String order(ServerLevel level, Settlement s, Blueprint plan, BlockPos origin, Direction facing) {
        String problem = problem(level, CivilizationService.state(level.getServer()), s, plan, origin, facing, RoadService.known(s));
        if (problem.isEmpty()) add(level, s, plan, origin, facing);
        return problem;
    }

    private static void add(ServerLevel level, Settlement s, Blueprint plan, BlockPos origin, Direction facing) {
        MinecraftServer server = level.getServer();
        CivilizationState state = CivilizationService.state(server);
        Site site = new Site(UUID.randomUUID(), s.id(), plan.id(), origin, facing);
        state.sites().add(site);
        BoundingBox lot = site.box();
        RoadService.cut(server.overworld(), s, lot.minX(), lot.minZ(), lot.maxX(), lot.maxZ());
        hireFirstCrew(server, state, s);
        BuildService.placeBoard(server.overworld(), site);
        CivSavedData.get(server).setDirty();
    }

    /** Prvá stavba: ak osada nemá staviteľov, chytia sa jej najviac dvaja ľudia bez práce. */
    private static void hireFirstCrew(MinecraftServer server, CivilizationState state, Settlement s) {
        List<Citizen> citizens = state.citizensOf(s);
        if (citizens.stream().anyMatch(c -> c.job() == Job.BUILDER)) return;
        List<Citizen> crew = citizens.stream().filter(c -> c.job() == Job.NONE && c.worker()).limit(2).toList();
        crew.forEach(c -> c.setJob(Job.BUILDER));
        ServerPlayer player = server.getPlayerList().getPlayer(s.owner());
        if (player != null && !crew.isEmpty()) {
            player.sendSystemMessage(Component.translatable("realms_civilization.build.hired", String.join(", ", crew.stream().map(Citizen::fullName).toList())));
        }
    }

    public static @Nullable Site siteAt(CivilizationState state, Settlement s, BlockPos pos) {
        for (Site x : state.sitesOf(s.id())) {
            if (x.box() != null && x.box().isInside(pos)) return x;
        }
        return null;
    }
}
