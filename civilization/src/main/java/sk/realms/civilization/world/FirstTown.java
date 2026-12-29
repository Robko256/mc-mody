package sk.realms.civilization.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.build.BuildService;
import sk.realms.civilization.build.BuildSite;
import sk.realms.civilization.build.RoadService;
import sk.realms.civilization.build.WallService;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Fitting;
import sk.realms.civilization.core.Focus;
import sk.realms.civilization.core.Infra;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.Purses;
import sk.realms.civilization.core.RoadStyle;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Stock;
import sk.realms.civilization.core.Zone;
import sk.realms.civilization.core.ZoneUse;
import sk.realms.economy.commerce.DirectorBook;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.people.Calendar;
import sk.realms.economy.people.Surnames;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.RivalService;

/**
 * Prvé mesto sveta (docs/civilization/39): nový svet, plochý aj obyčajný, nezačína prázdny. Hneď po vzniku v ňom stojí mesto s ľuďmi,
 * námestím, štvrťami a hradbami; konkurent v ňom má pekáreň presne oproti voľnej budove, ktorú si hráč môže zobrať. Všetko sú skutočné stavby, firmy a ľudia
 * osady a Economy, nič sa nehrá len v číslach. Vo vlastnom svete sa stavia počas načítania, na serveri po častiach po príchode prvého
 * hráča. Chunky sú vynútene načítané len počas stavby.
 */
public final class FirstTown {
    /** Pôdorys zo súboru (tools/art/civ/prve_mesto.py): polovica šírky mesta a jeho okraje voči severnému okraju námestia. */
    private static final Layout TOWN = Layout.read();
    static final int HALF = TOWN.size[0], NORTH = TOWN.size[1], SOUTH = TOWN.size[2], RING = 14;
    /** Základný kameň osady stojí na námestí; územie z neho siaha za hradby na všetky strany. */
    private static final int RADIUS = 97, HALL_X = -4, HALL_Z = 16, STAND = 33, YARDS = -42;
    private static final int SEARCH = 384, GRID = 32;
    private static final int LAY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final int PEOPLE = 52;
    /** Starý svet: ako ďaleko od hráča sa hľadá a koľko tikov smel niekto na mieste stráviť. */
    private static final int AWAY = 1_500, TOUCHED = 200;

    /** Uložený priebeh: krok, miesto a majiteľ. {@code step} = {@link #DONE} po dokončení. */
    public static final class Data extends SavedData {
        static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("step").forGetter(d -> d.step),
                BlockPos.CODEC.optionalFieldOf("at").forGetter(d -> Optional.ofNullable(d.at)),
                UUIDUtil.STRING_CODEC.optionalFieldOf("owner").forGetter(d -> Optional.ofNullable(d.owner)),
                Codec.STRING.optionalFieldOf("owner_name", "").forGetter(d -> d.ownerName),
                UUIDUtil.STRING_CODEC.optionalFieldOf("settlement").forGetter(d -> Optional.ofNullable(d.settlement)),
                BlockPos.CODEC.optionalFieldOf("near").forGetter(d -> Optional.ofNullable(d.near))
        ).apply(i, (step, at, owner, name, settlement, near) -> {
            Data d = new Data();
            d.step = step;
            d.at = at.orElse(null);
            d.owner = owner.orElse(null);
            d.ownerName = name;
            d.settlement = settlement.orElse(null);
            d.near = near.orElse(null);
            return d;
        }));
        static final SavedDataType<Data> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "first_town"), Data::new, CODEC);

        /** −1 = mesto sa v tomto svete nestavia. */
        int step = -1;
        @Nullable BlockPos at;
        @Nullable UUID owner;
        String ownerName = "";
        @Nullable UUID settlement;
        /** Len starý svet: okolo čoho hľadať miesto, na ktorom ešte nikto nebol. */
        @Nullable BlockPos near;

        static Data get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }
    }

    private static final int DONE = Integer.MAX_VALUE;
    private static final String SEEN = "realms_first_town";

    /** Snímky a testy: mesto sa samo nestavia, kým si ho scéna nevypýta. */
    public static boolean auto = System.getProperties().stringPropertyNames().stream().noneMatch(p -> p.startsWith("realms.review."));

    private record Lot(String plan, int x, int z, Direction facing) { }

    /** Pôdorys mesta: stavby osady, miesta podnikov, ulice, dlažba, polia, hradby a drobnosti ulíc. Kreslí ho nástroj, nie Java. */
    private record Layout(int[] size, int[] wall, List<Lot> lots, Map<String, Lot> shops, List<int[]> roads, List<int[]> pave, List<ZoneUse> crops, List<int[]> fields,
                          List<String> palette, List<int[]> blocks) {
        static Layout read() {
            Layout t = new Layout(new int[3], new int[4], new ArrayList<>(), new HashMap<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
            try (var in = new BufferedReader(new InputStreamReader(FirstTown.class.getResourceAsStream("/data/realms_civilization/prve_mesto.txt"), StandardCharsets.UTF_8))) {
                for (String line; (line = in.readLine()) != null; ) {
                    String[] p = line.split(" ");
                    switch (p[0]) {
                        case "SIZE" -> System.arraycopy(ints(p, 1), 0, t.size, 0, 3);
                        case "WALL" -> System.arraycopy(ints(p, 1), 0, t.wall, 0, 4);
                        case "LOT" -> t.lots.add(new Lot(p[1], Integer.parseInt(p[2]), Integer.parseInt(p[3]), Direction.valueOf(p[4])));
                        case "SHOP" -> t.shops.put(p[1], new Lot(p[1], Integer.parseInt(p[2]), Integer.parseInt(p[3]), Direction.valueOf(p[4])));
                        case "ROAD" -> t.roads.add(ints(p, 1));
                        case "PAVE" -> t.pave.add(ints(p, 1));
                        case "FIELD" -> {
                            t.crops.add(ZoneUse.valueOf(p[1]));
                            t.fields.add(ints(p, 2));
                        }
                        case "P" -> t.palette.add(line.substring(2));
                        case "B" -> t.blocks.add(ints(p, 1));
                        default -> throw new IllegalStateException("Pôdorys prvého mesta: " + line);
                    }
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            return t;
        }

        private static int[] ints(String[] p, int from) { return Arrays.stream(p, from, p.length).mapToInt(Integer::parseInt).toArray(); }
    }

    private static final List<Lot> LOTS = TOWN.lots;

    /** Podniky na námestí a na obchodnej ulici: tri má magnát, dva nezávislí a jedna budova je voľná, presne oproti magnátovej pekárni. Hráč nemá nič, kým si sám neotvorí. */
    private enum Shop {
        VACANT("pekaren1", CompanyType.BAKERY, 0),
        RIVAL_BAKERY("pekaren1", CompanyType.BAKERY, 9_000),
        RIVAL_TAVERN("krcma1", CompanyType.TAVERN, 9_000),
        RIVAL_TAILOR("krajcir1", CompanyType.TAILOR, 9_000),
        RESTAURANT("restauracia1", CompanyType.RESTAURANT, 5_000),
        FORGE("vyhna1", CompanyType.WORKSHOP, 5_000);

        final String venue;
        final CompanyType type;
        final Lot lot = TOWN.shops.get(name());
        final long money;

        Shop(String venue, CompanyType type, long money) {
            this.venue = venue;
            this.type = type;
            this.money = money;
        }

        BlockPos front(BlockPos at) { return at.offset(lot.x, 0, lot.z); }
    }

    private FirstTown() {
    }

    // ---------------------------------------------------------------- kedy

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, ServerStartedEvent.class, e -> {
            MinecraftServer server = e.getServer();
            Data d = Data.get(server);
            if (d.step == -1 && auto && CivilizationConfig.firstTown() && !(server instanceof GameTestServer) && server.overworld().getGameTime() == 0
                    && !CivilizationService.state(server).settlements().iterator().hasNext()) begin(d);
            var me = server.getSingleplayerProfile();
            if (d.step < 0 || d.step == DONE || me == null) return;
            own(d, me.id(), me.name());
            finish(server);
        });
        bus.addListener(ServerTickEvent.Post.class, e -> {
            Data d = Data.get(e.getServer());
            if (d.step < 0 || d.step == DONE || d.owner == null) return;
            step(e.getServer(), d);
            if (e.getServer().getTickCount() % 10 != 0 || d.step == DONE) return;
            Component text = Component.translatable("realms_civilization.first_town.building", Math.min(99, d.step * 100 / steps()));
            e.getServer().getPlayerList().getPlayers().forEach(p -> p.sendOverlayMessage(text));
        });
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer p)) return;
            Data d = Data.get(p.level().getServer());
            if (d.step < 0) return;
            if (d.owner == null) own(d, p.getUUID(), p.getGameProfile().name());
            if (d.step == DONE) welcome(p, d);
        });
        bus.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(net.minecraft.commands.Commands.literal("mesto")
                .requires(s -> s.getPlayer() != null).executes(c -> command(c.getSource().getPlayerOrException()))));
    }

    /** {@code /mesto}: prenesie hráča na hlavnú ulicu; vo svete bez mesta ho operátor alebo majiteľ sveta takto postaví. */
    private static int command(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        Data d = Data.get(server);
        boolean may = p.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER) || p.getUUID().equals(d.owner)
                || server.getSingleplayerProfile() != null && server.getSingleplayerProfile().id().equals(p.getUUID());
        if (!may) {
            p.sendSystemMessage(Component.translatable("realms_civilization.first_town.operator"));
            return 0;
        }
        if (d.step == -1) {
            begin(d);
            d.near = p.blockPosition().offset(AWAY, 0, 0);
            own(d, p.getUUID(), p.getGameProfile().name());
            p.sendSystemMessage(Component.translatable("realms_civilization.first_town.started"));
            return 1;
        }
        if (d.step != DONE) return 0;
        place(p, d);
        return 1;
    }

    private static void begin(Data d) {
        d.step = 0;
        d.setDirty();
    }

    private static void own(Data d, UUID owner, String name) {
        if (d.owner != null) return;
        d.owner = owner;
        d.ownerName = name;
        d.setDirty();
    }

    /** Snímky a testy: postaví mesto hneď pre daného hráča. */
    public static Settlement devBuild(MinecraftServer server, UUID owner, String name, BlockPos near) {
        Data d = Data.get(server);
        begin(d);
        own(d, owner, name);
        d.at = site(server.overworld(), near);
        d.step = 1;
        finish(server);
        return CivilizationService.state(server).settlement(d.settlement);
    }

    /** Test po sebe upratal osadu, svet má byť zas bez prvého mesta. */
    public static void devForget(MinecraftServer server) { Data.get(server).step = -1; }

    /** Začiatok hlavnej ulice; {@code null} = svet prvé mesto nemá alebo ešte nestojí. */
    public static @Nullable BlockPos street(MinecraftServer server) {
        Data d = Data.get(server);
        return d.step == DONE ? d.at : null;
    }

    /** Miesto pred voľnou budovou oproti konkurentovi. */
    static @Nullable BlockPos vacant(MinecraftServer server) {
        BlockPos at = street(server);
        return at == null ? null : Shop.VACANT.front(at).relative(Shop.VACANT.lot.facing);
    }

    public static @Nullable Settlement settlement(MinecraftServer server) {
        Data d = Data.get(server);
        return d.step == DONE && d.settlement != null ? CivilizationService.state(server).settlement(d.settlement) : null;
    }

    private static void finish(MinecraftServer server) {
        Data d = Data.get(server);
        long from = System.currentTimeMillis();
        while (d.step != DONE) step(server, d);
        RealmsCivilization.LOGGER.info("Prvé mesto stojí na {} za {} ms", d.at.toShortString(), System.currentTimeMillis() - from);
    }

    // ---------------------------------------------------------------- kroky

    private static final int ROWS = SOUTH - NORTH + 1 + 2 * RING, ROWS_PER_STEP = 4, TERRAIN = (ROWS + ROWS_PER_STEP - 1) / ROWS_PER_STEP;
    private static final int CX = (2 * (HALF + RING)) / 16 + 2, CZ = ROWS / 16 + 2, CHUNKS = CX * CZ;

    private static int steps() { return 1 + CHUNKS + TERRAIN + 1 + LOTS.size() + Shop.values().length + 1 + 1; }

    private static void step(MinecraftServer server, Data d) {
        ServerLevel level = server.overworld();
        int n = d.step;
        try {
            if (n == 0) d.at = site(level, d.near != null ? d.near : level.getRespawnData().pos());
            else if ((n -= 1) < CHUNKS) chunk(level, d.at, n, true);
            else if ((n -= CHUNKS) < TERRAIN) {
                if (n == 0 && d.near != null && touched(level, d.at)) {
                    // Na hráčovom sa nikdy nestavia: hľadá sa ďalej.
                    for (int i = 0; i < CHUNKS; i++) chunk(level, d.at, i, false);
                    d.near = d.near.offset(2 * SEARCH, 0, 0);
                    d.step = -1;
                } else terrain(level, d.at, n);
            }
            else if ((n -= TERRAIN) == 0) found(server, d);
            else if ((n -= 1) < LOTS.size()) build(level, d, LOTS.get(n));
            else if ((n -= LOTS.size()) < Shop.values().length) shop(level, d, Shop.values()[n]);
            else if (n == Shop.values().length) streets(level, d);
            else {
                people(level, d);
                for (int i = 0; i < CHUNKS; i++) chunk(level, d.at, i, false);
                d.step = DONE - 1;
            }
        } catch (RuntimeException e) {
            // Jedna pokazená stavba nesmie zabrániť vstupu do sveta.
            RealmsCivilization.LOGGER.error("Prvé mesto, krok {}", d.step, e);
        }
        d.step++;
        d.setDirty();
        if (d.step == DONE) {
            BlockPos at = d.at.offset(0, 0, STAND);
            level.setRespawnData(LevelData.RespawnData.of(level.dimension(), at, 180, 0));
            for (ServerPlayer p : server.getPlayerList().getPlayers()) welcome(p, d);
        }
    }

    private static void chunk(ServerLevel level, BlockPos at, int n, boolean on) {
        level.setChunkForced((at.getX() - HALF - RING >> 4) + n % CX, (at.getZ() + NORTH - RING >> 4) + n / CX, on);
    }

    private static boolean touched(ServerLevel level, BlockPos at) {
        for (int n = 0; n < CHUNKS; n++) if (level.getChunk((at.getX() - HALF - RING >> 4) + n % CX, (at.getZ() + NORTH - RING >> 4) + n / CX).getInhabitedTime() > TOUCHED) return true;
        return false;
    }

    // ---------------------------------------------------------------- miesto

    /** Najrovnejšie suché miesto v okolí začiatku sveta. Výšky sa pýta generátora, takže sa pri hľadaní nič nenačíta. */
    private static BlockPos site(ServerLevel level, BlockPos spawn) {
        var source = level.getChunkSource();
        var gen = source.getGenerator();
        var random = source.randomState();
        int n = (2 * SEARCH + 2 * HALF + SOUTH - NORTH) / GRID + 4, x0 = spawn.getX() - SEARCH - HALF, z0 = spawn.getZ() - SEARCH + NORTH;
        int[][] top = new int[n][n];
        boolean[][] bad = new boolean[n][n], known = new boolean[n][n];
        int sea = gen.getSeaLevel();
        Optional<? extends Holder<net.minecraft.world.level.levelgen.structure.StructureSet>> villages = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).get(BuiltinStructureSets.VILLAGES);
        List<int[]> order = new ArrayList<>();
        for (int i = 0; i * GRID <= 2 * SEARCH; i++) for (int j = 0; j * GRID <= 2 * SEARCH; j++) order.add(new int[]{i, j});
        order.sort(java.util.Comparator.comparingInt(p -> Math.abs(p[0] * GRID - SEARCH) + Math.abs(p[1] * GRID - SEARCH)));
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (int[] p : order) {
            double far = (Math.abs(p[0] * GRID - SEARCH) + Math.abs(p[1] * GRID - SEARCH)) / 200.0;
            if (far >= bestScore) break;
            int x = x0 + p[0] * GRID + HALF, z = z0 + p[1] * GRID - NORTH, wide = (2 * HALF + GRID - 1) / GRID, deep = (SOUTH - NORTH) / GRID + 1, wet = 0;
            int[] heights = new int[(wide + 1) * (deep + 1)];
            int k = 0;
            for (int i = 0; i <= wide; i++) for (int j = 0; j <= deep; j++) {
                int a = p[0] + i, b = p[1] + j;
                if (!known[a][b]) {
                    int wx = x0 + a * GRID, wz = z0 + b * GRID;
                    top[a][b] = gen.getBaseHeight(wx, wz, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                    Holder<Biome> biome = gen.getBiomeSource().getNoiseBiome(wx >> 2, top[a][b] >> 2, wz >> 2, random.sampler());
                    bad[a][b] = gen.getBaseHeight(wx, wz, Heightmap.Types.WORLD_SURFACE_WG, level, random) > top[a][b] || biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_BEACH)
                            || biome.is(BiomeTags.IS_BADLANDS) || biome.is(BiomeTags.IS_JUNGLE) || biome.is(BiomeTags.IS_MOUNTAIN) || !biome.value().hasPrecipitation()
                            || biome.value().coldEnoughToSnow(new BlockPos(wx, top[a][b], wz), sea);
                    known[a][b] = true;
                }
                heights[k++] = top[a][b];
                if (bad[a][b]) wet++;
            }
            Arrays.sort(heights);
            int mid = heights[heights.length / 2];
            double rough = 0;
            for (int h : heights) rough += Math.abs(h - mid);
            double score = rough / heights.length + 40.0 * wet / heights.length + far;
            if (score >= bestScore) continue;
            // Dedina by mestu stála v ceste.
            if (villages.isPresent() && source.getGeneratorState().hasStructureChunkInRange(villages.get(), x >> 4, z + (SOUTH + NORTH) / 2 >> 4, 8)) continue;
            bestScore = score;
            best = new BlockPos(x, Math.max(mid, level.dimensionType().hasSkyLight() && mid > level.getMinY() + 16 ? sea : mid), z);
        }
        return best != null ? best : new BlockPos(spawn.getX(), gen.getBaseHeight(spawn.getX(), spawn.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, level, random), spawn.getZ());
    }

    /** Štyri rady stĺpcov: pozemok mesta presne do roviny, okraj v miernom svahu naviaže na okolie. */
    private static void terrain(ServerLevel level, BlockPos at, int n) {
        for (int r = n * ROWS_PER_STEP; r < Math.min(ROWS, (n + 1) * ROWS_PER_STEP); r++) for (int x = -HALF - RING; x <= HALF + RING; x++) column(level, at, x, NORTH - RING + r);
    }

    private static boolean solid(BlockState s) { return !s.isAir() && s.getFluidState().isEmpty() && !s.canBeReplaced() && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS) && s.blocksMotion(); }

    private static void column(ServerLevel level, BlockPos at, int dx, int dz) {
        int out = Math.max(0, Math.max(Math.abs(dx) - HALF, Math.max(NORTH - dz, dz - SOUTH))), goal = at.getY() - 1, x = at.getX() + dx, z = at.getZ() + dz;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos(x, 0, z);
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, y = top;
        while (y > level.getMinY() && !solid(level.getBlockState(q.setY(y)))) y--;
        int to = out == 0 ? goal : Math.max(goal - out, Math.min(goal + out, y));
        if (out > 0 && y < goal && !level.getFluidState(q.setY(y + 1)).isEmpty()) to = Math.max(y, goal - out * 2);
        BlockState cover = level.getBlockState(q.setY(y));
        boolean grass = out == 0 || !cover.is(BlockTags.SAND) && !cover.is(Blocks.GRAVEL);
        if (to == y && top == y && (out > 0 || cover.is(Blocks.GRASS_BLOCK))) return;
        for (int k = top; k > to; k--) if (!level.getBlockState(q.setY(k)).isAir() && (out == 0 || k <= y || level.getBlockState(q).is(BlockTags.LOGS) || level.getBlockState(q).is(BlockTags.LEAVES) || to != y)) level.setBlock(q, Blocks.AIR.defaultBlockState(), LAY);
        for (int k = Math.min(y + 1, to); k < to; k++) level.setBlock(q.setY(k), Blocks.DIRT.defaultBlockState(), LAY);
        // Jaskyňa tesne pod mestom nesmie prederaviť ulicu.
        for (int k = to - 1; k >= Math.max(level.getMinY(), to - 4); k--) if (!solid(level.getBlockState(q.setY(k)))) level.setBlock(q, Blocks.DIRT.defaultBlockState(), LAY);
        level.setBlock(q.setY(to), grass ? Blocks.GRASS_BLOCK.defaultBlockState() : cover, LAY);
    }

    // ---------------------------------------------------------------- mesto

    private static void found(MinecraftServer server, Data d) {
        ServerLevel level = server.overworld();
        // Peniaze mesta, firmy a magnáti vzniknú prvou dennou dávkou ekonomiky.
        EconomyService.tick(server);
        BlockPos hall = d.at.offset(HALL_X, 0, HALL_Z);
        level.setBlock(hall, CivContent.TOWN_HALL.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH), 3);
        Settlement s = new Settlement(UUID.randomUUID(), Component.translatable("realms_civilization.first_town.name").getString(), d.owner, d.ownerName, hall, RADIUS, CivilizationService.day(server));
        s.setFocus(Focus.TRADE);
        // Kým stoja stavby, cesty sa samy neťahajú: ulice nakreslí až pôdorys.
        s.setRoadStyle(RoadStyle.OFF);
        // Lampy, lavičky a stromy má mesto rozmiestnené v pôdoryse; majiteľ si samočinné môže zapnúť.
        s.setInfra(Infra.SQUARE.bit() | Infra.SIGNS.bit());
        CivilizationService.state(server).addSettlement(s);
        d.settlement = s.id();
        Random rng = new Random(s.id().getLeastSignificantBits());
        String surname = sk.realms.civilization.core.Names.surname(rng, false);
        sk.realms.civilization.core.People.marry(CivilizationService.addCitizen(server, s, rng, true, Role.FOUNDER, surname, 27), CivilizationService.addCitizen(server, s, rng, false, Role.FOUNDER, surname, 30));
        for (Material m : Material.values()) s.stock().add(new ItemStackTemplate(m.item()), 40_000, Stock.Reason.PLAYER, 0);
        Hooks.settlement(server, s, sk.realms.civilization.api.SettlementEvent.Kind.FOUNDED);
        CivilizationService.dirty(server);
    }

    private static void build(ServerLevel level, Data d, Lot lot) {
        CivilizationState state = CivilizationService.state(level.getServer());
        Settlement s = state.settlement(d.settlement);
        Blueprint plan = Blueprint.get(lot.plan);
        BlockPos origin = plan.origin(d.at.offset(lot.x, 0, lot.z), lot.facing);
        String no = BuildSite.order(level, s, plan, origin, lot.facing);
        if (!no.isEmpty()) {
            RealmsCivilization.LOGGER.error("Prvé mesto: {} sa nedá postaviť ({})", lot.plan, no);
            return;
        }
        Site site = state.sites().getLast();
        BuildService.devRush(level, s, site);
        if (site.kind() != Blueprint.Kind.FARM) return;
        // Mestské záhrady pod severnou hradbou, už zasiate.
        for (int i = 0; i < TOWN.fields.size(); i++) {
            int[] f = TOWN.fields.get(i);
            ZoneUse use = TOWN.crops.get(i);
            Zone z = new Zone(UUID.randomUUID(), use, d.at.getX() + f[0], d.at.getZ() + f[1], d.at.getX() + f[2], d.at.getZ() + f[3]);
            site.workplace().zones.add(z);
            // Prvá úroda už dozrela, roľníci ju začnú zberať hneď.
            BlockState crop = ((CropBlock) use.plant()).getStateForAge(CropBlock.MAX_AGE), soil = Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7);
            for (BlockPos p : BlockPos.betweenClosed(z.x0, d.at.getY(), z.z0, z.x1, d.at.getY(), z.z1)) {
                level.setBlock(p.below(), soil, LAY);
                level.setBlock(p, crop, LAY);
            }
        }
    }

    private static void shop(ServerLevel level, Data d, Shop x) {
        MinecraftServer server = level.getServer();
        BlockPos front = x.front(d.at);
        Direction facing = x.lot.facing;
        if (x == Shop.VACANT) {
            RivalService.vacant(level, x.venue, front, facing);
            return;
        }
        String me = d.owner.toString(), name = Component.translatable("realms_civilization.first_town.shop." + x.name().toLowerCase(java.util.Locale.ROOT)).getString();
        boolean rival = x.name().startsWith("RIVAL");
        String owner = rival ? "magnate:kral" : "npc:" + x.venue;
        var co = RivalService.open(level, x.venue, x.type, name, OwnerKind.NPC, owner, x.money, front, facing);
        boolean female = x.ordinal() % 2 == 0;
        int seed = Math.floorMod(d.settlement.hashCode() + x.ordinal() * 7, 10_000);
        RivalService.manage(server, co.id(), Calendar.at(female, seed) + " " + Surnames.at(female, seed), rival ? DirectorBook.Goal.CRUSH : DirectorBook.Goal.EARN, rival ? me : "");
    }

    private static void streets(ServerLevel level, Data d) {
        Settlement s = CivilizationService.state(level.getServer()).settlement(d.settlement);
        int x = d.at.getX(), z = d.at.getZ();
        s.setRoadStyle(RoadStyle.PAVED);
        for (int[] r : TOWN.roads) {
            String no = RoadService.draw(level, s, x + r[0], z + r[1], x + r[2], z + r[3]);
            if (!no.isEmpty() && !no.endsWith("exists")) RealmsCivilization.LOGGER.error("Prvé mesto: ulica {} ({})", Arrays.toString(r), no);
        }
        RoadService.connectAll(level, s);
        RoadService.devRush(level, s);
        // Hradby majú brány tam, kde ich pretne ulica, preto stoja až po uliciach.
        int[] w = TOWN.wall;
        String no = WallService.order(level, s, x + w[0], z + w[1], x + w[2], z + w[3]);
        if (no.isEmpty()) WallService.devRush(level, s);
        if (!WallService.standing(s)) RealmsCivilization.LOGGER.error("Prvé mesto: hradby ({})", no);
        // Ulice a námestie sú celé z dlažby, od dverí po dvere, dvory z udupanej hliny.
        for (int[] p : TOWN.pave) pave(level, d.at, p[0], p[1], p[2], p[3], RoadService.paving(Focus.TRADE)[0]);
        pave(level, d.at, w[0] + 3, YARDS, w[2] - 3, w[3] - 3, Blocks.PACKED_MUD);
        dress(level, s, d.at);
    }

    /** Stánky, lampy, lavičky a stromy z pôdorysu; čo už na mieste stojí (lampa ulice, tabuľa), má prednosť. */
    private static void dress(ServerLevel level, Settlement s, BlockPos at) {
        List<BlockState> states = new ArrayList<>();
        try {
            for (String p : TOWN.palette) states.add(net.minecraft.commands.arguments.blocks.BlockStateParser.parseForBlock(net.minecraft.core.registries.BuiltInRegistries.BLOCK, p, false).blockState());
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        for (int[] b : TOWN.blocks) {
            BlockPos p = at.offset(b[0], b[1], b[2]);
            if (level.getBlockState(p).canBeReplaced()) level.setBlock(p, states.get(b[3]), LAY);
        }
        for (int[] b : TOWN.blocks) {
            BlockPos p = at.offset(b[0], b[1], b[2]);
            BlockState now = level.getBlockState(p);
            level.setBlock(p, Block.updateFromNeighbourShapes(now, level, p), LAY);
            // Na lavičku si seniori sadnú, len keď o nej osada vie.
            if (!now.is(CivContent.STREET_BENCH.get())) continue;
            Direction side = now.getValue(HorizontalDirectionalBlock.FACING);
            if (level.getBlockState(p.relative(side.getClockWise())) != now) continue;
            Fitting bench = new Fitting(Fitting.Kind.BENCH, p, side, true);
            bench.done = true;
            s.fittings().add(bench);
        }
    }

    private static void pave(ServerLevel level, BlockPos at, int x0, int z0, int x1, int z1, Block stone) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(x0, -1, z0), at.offset(x1, -1, z1))) {
            BlockState above = level.getBlockState(p.above());
            if (!level.getBlockState(p).is(Blocks.GRASS_BLOCK) || above.is(BlockTags.LOGS)) continue;
            level.setBlock(p, stone.defaultBlockState(), LAY);
            if (above.canBeReplaced() && !above.isAir()) level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), LAY);
        }
    }

    private static void people(ServerLevel level, Data d) {
        MinecraftServer server = level.getServer();
        Settlement s = CivilizationService.state(server).settlement(d.settlement);
        long day = CivilizationService.day(server);
        // Po stavbe ostane v sklade bežná zásoba, nie hory materiálu.
        for (Material m : Material.values()) {
            ItemStackTemplate item = new ItemStackTemplate(m.item());
            s.stock().take(item, Math.max(0, s.stock().count(item) - 600), Stock.Reason.BUILDING, day);
        }
        s.stock().add(new ItemStackTemplate(Items.BREAD), 1_600, Stock.Reason.PLAYER, day);
        CivilizationService.rescan(level, s);
        MoneyService.open(server, s);
        EconomyService.state(server).ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, Purses.treasury(s), 30_000)), "first town", null, day, CivilizationService.time(server));
        TaleService.settle(level, s);
        Random rng = new Random(s.id().getMostSignificantBits());
        for (int guard = 0; guard < 80 && s.citizens().size() < Math.min(PEOPLE, s.beds().size() - 4); guard++) {
            for (var c : FamilyService.arrive(level, s, rng, Math.max(6, s.citizens().size()), s.beds().size() - s.citizens().size(), day)) MoneyService.arrived(server, s, c);
        }
        CivilizationService.house(server, s);
        // Prácu dostanú hneď: prvá svadba si potom hostí vyberie medzi tými, čo majú voľno.
        List<Site> all = CivilizationService.state(server).sitesOf(s.id());
        WorkService.assign(s, all, all.stream().filter(Site::working).toList(), CivilizationService.state(server).citizensOf(s));
        CivilizationService.dirty(server);
    }

    // ---------------------------------------------------------------- hráč

    private static void place(ServerPlayer p, Data d) {
        p.teleportTo(p.level().getServer().overworld(), d.at.getX() + 0.5, d.at.getY(), d.at.getZ() + STAND + 0.5, java.util.Set.of(), 180, 0, true);
    }

    /** Prvý príchod: hráč stojí na začiatku hlavnej ulice a majiteľ dostane kroniku mesta. */
    private static void welcome(ServerPlayer p, Data d) {
        var kept = p.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG);
        if (kept.contains(SEEN)) return;
        kept.putBoolean(SEEN, true);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        place(p, d);
        if (!p.getUUID().equals(d.owner)) return;
        ItemStack chronicle = new ItemStack(CivContent.CHRONICLE.get());
        if (!p.getInventory().add(chronicle)) p.drop(chronicle, false);
        p.sendSystemMessage(Component.translatable("realms_civilization.first_town.welcome").withStyle(net.minecraft.ChatFormatting.GOLD));
    }
}
