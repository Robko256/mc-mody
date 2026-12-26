package sk.realms.economy.world;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.config.CentralConfig;

/**
 * Svet si centrálnu banku postaví sám: raz nájde rovné suché miesto blízko zrodu (odhad výšok z generátora, bez načítania chunkov),
 * počká, kým ho hráč uvidí, zarovná pozemok a po kúskoch stavia zdola nahor. Rozostavaná budova po reštarte pokračuje.
 * Keď mod prinesie nový plán, budova sa na tom istom mieste prestavia.
 */
public final class CentralBankSite {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** Šírka svahu okolo pozemku. */
    static final int MARGIN = 7;
    private static final int COLUMNS_PER_TICK = 48, BLOCKS_PER_TICK = 160, CANDIDATES_PER_TICK = 2;
    public static final String CLERK_TAG = "realms_central_bank";

    /** Hľadanie miesta je len v pamäti: po reštarte začne znova a dopadne rovnako. */
    private static List<int[]> candidates = List.of();
    private static final List<BlockPos> ranked = new ArrayList<>();
    private static final List<Integer> scores = new ArrayList<>();
    private static int next = -1;
    private static boolean clerksChecked;
    /** Vypína len scenár snímok. */
    public static volatile boolean enabled = true;

    private CentralBankSite() {
    }

    static void reset() {
        candidates = List.of();
        ranked.clear();
        scores.clear();
        next = -1;
        clerksChecked = false;
    }

    /** Volá sa každý tik; po dostavaní je to jedno porovnanie. */
    public static void tick(MinecraftServer server) {
        CentralBankData d = CentralBankData.get(server);
        ServerLevel level = server.overworld();
        if (d.origin != null && d.version.equals(CentralBankPlan.get().version)) {
            if (!clerksChecked && level.getGameTime() % 100 == 0) clerks(level, d.origin);
            return;
        }
        if (d.origin == null && !CentralConfig.autoBuild() || server.getPlayerList().getPlayers().isEmpty()) return;
        if (d.origin == null) {
            search(level, d);
            return;
        }
        if (d.progress == 0 && level.getGameTime() % 20 != 0 || !loaded(level, d.origin)) return;
        if (d.progress == 0 && d.version.isEmpty() && !untouched(level, d.origin)) {
            RealmsEconomy.LOGGER.info("Centrálna banka: na mieste {} už niečo stojí, hľadám ďalšie", d.origin.toShortString());
            d.origin = null;
            d.setDirty();
            return;
        }
        step(level, d);
    }

    // ---------------------------------------------------------------- miesto

    private static void search(ServerLevel level, CentralBankData d) {
        if (next < 0) {
            BlockPos spawn = level.getRespawnData().dimension() == Level.OVERWORLD ? level.getRespawnData().pos() : BlockPos.ZERO;
            candidates = new ArrayList<>();
            for (int r = CentralConfig.near(); r <= CentralConfig.far(); r += 24) {
                int n = Math.max(8, r / 6);
                for (int i = 0; i < n; i++) {
                    double a = -Math.PI / 2 + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * Math.TAU / n;      // začína na severe, nech je predok k zrodu
                    candidates.add(new int[] {spawn.getX() + (int) Math.round(Math.cos(a) * r), spawn.getZ() + (int) Math.round(Math.sin(a) * r), r});
                }
            }
            next = 0;
        }
        for (int i = 0; i < CANDIDATES_PER_TICK && next < candidates.size(); i++) {
            int[] c = candidates.get(next++);
            rate(level, c[0], c[1], c[2]);
            // Rovné miesto blízko zrodu netreba porovnávať s ďalšími okruhmi.
            if (!scores.isEmpty() && scores.getFirst() < 60 && (next == candidates.size() || candidates.get(next)[2] != c[2])) next = candidates.size();
        }
        if (next < candidates.size()) return;
        if (ranked.isEmpty()) {
            if (level.getGameTime() % 1200 == 0) RealmsEconomy.LOGGER.warn("Centrálna banka: v okolí {} blokov sa nenašlo miesto (more?). Operátor ju postaví príkazom /centralna_banka tu.", CentralConfig.far());
            return;
        }
        d.origin = ranked.removeFirst();
        scores.removeFirst();
        d.progress = 0;
        d.setDirty();
        RealmsEconomy.LOGGER.info("Centrálna banka bude stáť na {}", d.origin.toShortString());
    }

    /** Ohodnotí miesto podľa prevýšenia a vzdialenosti; voda a prudké svahy vypadnú. */
    private static void rate(ServerLevel level, int cx, int cz, int distance) {
        CentralBankPlan plan = CentralBankPlan.get();
        ChunkGenerator gen = level.getChunkSource().getGenerator();
        RandomState random = level.getChunkSource().randomState();
        List<Integer> heights = new ArrayList<>();
        int sx = cx - (plan.x0 + plan.x1) / 2, sz = cz - (plan.z0 + plan.z1) / 2;
        for (int i = 0; i <= 4; i++) {
            for (int j = 0; j <= 4; j++) {
                int x = sx + plan.x0 + (plan.x1 - plan.x0) * i / 4, z = sz + plan.z0 + (plan.z1 - plan.z0) * j / 4;
                int top = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, random);
                if (top - gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random) > 0) return;
                heights.add(top);
            }
        }
        heights.sort(null);
        int range = heights.getLast() - heights.getFirst();
        int y = heights.get(heights.size() / 2);
        if (range > 24 || y + CentralBankPlan.TOP >= level.getMaxY() || y - 4 < level.getMinY()) return;
        int score = range * range + distance / 8;
        int at = 0;
        while (at < scores.size() && scores.get(at) <= score) at++;
        scores.add(at, score);
        ranked.add(at, new BlockPos(sx, y, sz));
    }

    private static boolean loaded(ServerLevel level, BlockPos o) {
        CentralBankPlan p = CentralBankPlan.get();
        for (int x = SectionPos.blockToSectionCoord(o.getX() + p.x0 - MARGIN); x <= SectionPos.blockToSectionCoord(o.getX() + p.x1 + MARGIN); x++) {
            for (int z = SectionPos.blockToSectionCoord(o.getZ() + p.z0 - MARGIN); z <= SectionPos.blockToSectionCoord(o.getZ() + p.z1 + MARGIN); z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) return false;
            }
        }
        return true;
    }

    /** Na pozemku nesmie nič stáť: dedina, hráčova stavba ani pole. */
    static boolean untouched(ServerLevel level, BlockPos o) {
        CentralBankPlan p = CentralBankPlan.get();
        for (int x = o.getX() + p.x0 - MARGIN; x <= o.getX() + p.x1 + MARGIN; x++) {
            for (int z = o.getZ() + p.z0 - MARGIN; z <= o.getZ() + p.z1 + MARGIN; z++) {
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                for (int y = top; y >= Math.min(top, o.getY()) - 4; y--) {
                    if (built(level.getBlockState(new BlockPos(x, y, z)))) return false;
                }
            }
        }
        return true;
    }

    static boolean built(BlockState s) {
        return s.hasBlockEntity() && !s.is(Blocks.BEE_NEST) || s.is(BlockTags.PLANKS) || s.is(BlockTags.WOOL) || s.is(BlockTags.DOORS) || s.is(BlockTags.STAIRS) || s.is(BlockTags.SLABS)
                || s.is(BlockTags.FENCES) || s.is(BlockTags.WALLS) || s.is(BlockTags.CROPS) || s.is(BlockTags.STONE_BRICKS) || s.is(BlockTags.RAILS) || s.is(BlockTags.WOOL_CARPETS)
                || s.is(Blocks.COBBLESTONE) || s.is(Blocks.DIRT_PATH) || s.is(Blocks.FARMLAND) || s.is(Blocks.TORCH) || s.is(Blocks.WALL_TORCH) || s.is(Blocks.LADDER)
                || s.is(Blocks.BRICKS) || s.is(Blocks.GLASS) || s.is(Blocks.GLASS_PANE) || s.is(Blocks.CRAFTING_TABLE) || s.is(Blocks.OBSIDIAN) || s.is(Blocks.CUT_SANDSTONE) || s.is(Blocks.SMOOTH_SANDSTONE);
    }

    // ---------------------------------------------------------------- stavba

    private static int width() { return CentralBankPlan.get().x1 - CentralBankPlan.get().x0 + 1 + 2 * MARGIN; }

    private static int columns() { return width() * (CentralBankPlan.get().z1 - CentralBankPlan.get().z0 + 1 + 2 * MARGIN); }

    /** Jeden tik stavby: najprv terén po stĺpcoch, potom bloky zdola nahor. */
    private static void step(ServerLevel level, CentralBankData d) {
        CentralBankPlan plan = CentralBankPlan.get();
        BlockPos o = d.origin;
        if (d.progress == 0) say(level.getServer(), "realms_economy.central.building", o);
        clearPlayers(level, o);
        int columns = columns();
        if (d.progress < columns) {
            int to = Math.min(columns, d.progress + COLUMNS_PER_TICK);
            for (; d.progress < to; d.progress++) ground(level, o, plan, d.progress % width() + plan.x0 - MARGIN, d.progress / width() + plan.z0 - MARGIN);
        } else {
            int to = Math.min(columns + plan.pos.length, d.progress + BLOCKS_PER_TICK);
            for (; d.progress < to; d.progress++) place(level, o.offset(plan.pos[d.progress - columns]), GuestFurniture.pick(plan.state[d.progress - columns]));
            if (d.progress == columns + plan.pos.length) finish(level, d);
        }
        d.setDirty();
    }

    static void place(ServerLevel level, BlockPos p, BlockState s) {
        if (level.getBlockState(p) != s) level.setBlock(p, s, FLAGS);
    }

    private static void finish(ServerLevel level, CentralBankData d) {
        CentralBankPlan plan = CentralBankPlan.get();
        for (int i = 0; i < plan.pos.length; i++) {
            if (!CentralBankPlan.shaped(plan.state[i])) continue;
            BlockPos p = d.origin.offset(plan.pos[i]);
            place(level, p, Block.updateFromNeighbourShapes(level.getBlockState(p), level, p));
        }
        d.version = plan.version;
        d.progress = 0;
        clerksChecked = false;
        clerks(level, d.origin);
        say(level.getServer(), "realms_economy.central.ready", d.origin);
        RealmsEconomy.LOGGER.info("Centrálna banka stojí na {}", d.origin.toShortString());
    }

    /** Postaví všetko naraz (príkaz operátora, snímky a testy). */
    public static void buildNow(ServerLevel level, BlockPos origin) {
        CentralBankData d = CentralBankData.get(level.getServer());
        d.origin = origin.immutable();
        d.progress = 0;
        d.version = "";
        do step(level, d); while (d.version.isEmpty());
    }

    /** Zarovná jeden stĺpec: na pozemku presne na úroveň trávy, okolo neho najviac o blok na blok vzdialenosti. */
    private static void ground(ServerLevel level, BlockPos o, CentralBankPlan plan, int dx, int dz) {
        int out = Math.max(Math.max(plan.x0 - dx, dx - plan.x1), Math.max(plan.z0 - dz, dz - plan.z1));
        int x = o.getX() + dx, z = o.getZ() + dz, goal = o.getY() - 1;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos(x, 0, z);
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, y = top;
        while (y > level.getMinY() && !solid(level.getBlockState(q.setY(y)))) y--;
        int to = out <= 0 ? goal : Math.max(goal - out, Math.min(goal + out, y));
        if (out > 0 && to == y) return;
        BlockState cover = level.getBlockState(q.setY(y));
        if (!cover.is(BlockTags.DIRT) && !cover.is(BlockTags.SAND) || cover.is(Blocks.DIRT)) cover = Blocks.GRASS_BLOCK.defaultBlockState();
        for (int k = Math.min(level.getMaxY(), Math.max(top, out <= 0 ? goal + CentralBankPlan.TOP : top)); k > to; k--) place(level, q.setY(k), Blocks.AIR.defaultBlockState());
        for (int k = Math.min(y + 1, to); k < to; k++) place(level, q.setY(k), Blocks.DIRT.defaultBlockState());
        for (int k = to - 1; k >= to - 3; k--) if (!solid(level.getBlockState(q.setY(k)))) place(level, q, Blocks.DIRT.defaultBlockState());
        place(level, q.setY(to), out <= 0 ? Blocks.GRASS_BLOCK.defaultBlockState() : cover);
    }

    static boolean solid(BlockState s) {
        return !s.isAir() && s.getFluidState().isEmpty() && !s.canBeReplaced() && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS) && !s.is(BlockTags.FLOWERS) && s.blocksMotion();
    }

    /** Kto stojí na stavenisku, ocitne sa pred budovou, aby ho nezamurovalo. */
    private static void clearPlayers(ServerLevel level, BlockPos o) {
        CentralBankPlan p = CentralBankPlan.get();
        AABB in = new AABB(o.getX() + p.x0 - 1, o.getY() - 12, o.getZ() + p.z0 - 1, o.getX() + p.x1 + 2, o.getY() + CentralBankPlan.TOP, o.getZ() + p.z1 + 2);
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || !in.contains(player.position())) continue;
            int x = o.getX(), z = o.getZ() + p.z1 + MARGIN + 3;
            player.teleportTo(x + .5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + .5);
        }
    }

    // ---------------------------------------------------------------- zamestnanci

    /** Doplní chýbajúcich zamestnancov; raz po štarte, keď sú načítané entity celej budovy. */
    public static void clerks(ServerLevel level, BlockPos o) {
        CentralBankPlan plan = CentralBankPlan.get();
        for (CentralBankPlan.Clerk c : plan.clerks) {
            BlockPos at = BlockPos.containing(o.getX() + c.x(), o.getY() + c.y(), o.getZ() + c.z());
            if (level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) == null || !level.areEntitiesLoaded(ChunkPos.containing(at).pack())) return;
        }
        List<Villager> old = new ArrayList<>(level.getEntitiesOfClass(Villager.class, box(o), v -> v.entityTags().contains(CLERK_TAG)));
        for (CentralBankPlan.Clerk c : plan.clerks) {
            double x = o.getX() + c.x(), y = o.getY() + c.y(), z = o.getZ() + c.z();
            if (old.removeIf(v -> v instanceof sk.realms.economy.content.StaffPerson && v.distanceToSqr(x, y, z) < .01)) continue;
            Villager v = sk.realms.economy.content.BuildingContent.STAFF.get().create(level, EntitySpawnReason.EVENT);
            if (v == null) continue;
            v.snapTo(x, y, z, c.yaw(), 0);
            v.setYHeadRot(c.yaw());
            v.setYBodyRot(c.yaw());
            v.setNoAi(true);
            v.setSilent(true);
            v.setInvulnerable(true);
            v.setPersistenceRequired();
            v.addTag(CLERK_TAG);
            v.setVillagerData(new VillagerData(v.getVillagerData().type(),
                    BuiltInRegistries.VILLAGER_PROFESSION.get(Identifier.withDefaultNamespace(c.profession())).orElseThrow(), c.level()));
            v.setCustomName(Component.translatable("realms_economy.central.clerk." + c.role().name().toLowerCase(java.util.Locale.ROOT)));
            level.addFreshEntity(v);
        }
        old.forEach(Villager::discard);
        GuestFurniture.refit(level, o, Rotation.NONE, CentralBankPlan.get().pos, CentralBankPlan.get().state);
        clerksChecked = true;
    }

    /** Služba zamestnanca podľa toho, kde stojí. */
    static CentralBankPlan.@Nullable Clerk clerk(BlockPos origin, Villager v) {
        for (CentralBankPlan.Clerk c : CentralBankPlan.get().clerks) {
            if (v.distanceToSqr(origin.getX() + c.x(), origin.getY() + c.y(), origin.getZ() + c.z()) < 1) return c;
        }
        return null;
    }

    // ---------------------------------------------------------------- územie

    static AABB box(BlockPos o) {
        CentralBankPlan p = CentralBankPlan.get();
        return new AABB(o.getX() + p.x0, o.getY() + CentralBankPlan.BOTTOM, o.getZ() + p.z0, o.getX() + p.x1 + 1, o.getY() + CentralBankPlan.TOP, o.getZ() + p.z1 + 1);
    }

    /** Leží miesto na budúcom pozemku banky alebo do {@code margin} blokov od neho? Platí hneď, ako mesto pozemok vyberie. */
    public static boolean near(Level level, BlockPos pos, int margin) {
        if (!(level instanceof ServerLevel sl) || level.dimension() != Level.OVERWORLD) return false;
        CentralBankData d = CentralBankData.get(sl.getServer());
        if (d.origin == null) return false;
        CentralBankPlan p = CentralBankPlan.get();
        int x = pos.getX() - d.origin.getX(), z = pos.getZ() - d.origin.getZ();
        return x >= p.x0 - margin && x <= p.x1 + margin && z >= p.z0 - margin && z <= p.z1 + margin;
    }

    /** Patrí miesto banke? Platí od začiatku stavby. */
    public static boolean owns(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel sl) || level.dimension() != Level.OVERWORLD) return false;
        CentralBankData d = CentralBankData.get(sl.getServer());
        if (d.origin == null || d.version.isEmpty() && d.progress == 0) return false;
        CentralBankPlan p = CentralBankPlan.get();
        int x = pos.getX() - d.origin.getX(), y = pos.getY() - d.origin.getY(), z = pos.getZ() - d.origin.getZ();
        return x >= p.x0 && x <= p.x1 && z >= p.z0 && z <= p.z1 && y >= CentralBankPlan.BOTTOM && y < CentralBankPlan.TOP;
    }

    static void say(MinecraftServer server, String key, BlockPos o) {
        server.getPlayerList().broadcastSystemMessage(Component.translatable(key, o.getX(), o.getZ() + CentralBankPlan.get().z1).withStyle(ChatFormatting.GOLD), false);
    }
}
