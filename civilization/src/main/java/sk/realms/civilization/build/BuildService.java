package sk.realms.civilization.build;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.content.SiteBoardBlockEntity;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Stock;
import sk.realms.civilization.world.CitizenEntity;
import sk.realms.civilization.world.CivSavedData;
import sk.realms.civilization.world.CivilizationService;

/**
 * Práca na stavbách. Čo treba urobiť, sa vždy zistí porovnaním plánu so svetom, preto prerušenie, uloženie ani pomoc
 * hráča nič nepokazia. Každý blok sa najprv zaplatí zo skladu a až potom položí; zbúranie vráti presne tú istú cenu.
 * Mimo načítaného sveta sa len počíta odpracovaný čas a stavba sa dostavia zo skladu po návrate hráča.
 */
public final class BuildService {
    private enum Type { CLEAR, GROUND, PLACE, RAZE }

    private record Op(Type type, BlockPos pos, BlockState state, Cost cost) {
    }

    /** Zostávajúca práca na načítanej stavbe. */
    private static final class Work {
        final List<Op> ops = new ArrayList<>();
        int parts;
        int waitingFor = -1;
    }

    private enum Result { DONE, SKIPPED, LACKING, BUSY }

    private static final int MAX_CREDIT = 24_000 * 20;
    private static final int FILL = 10;
    /** Bežná zmena bloku, pri ktorej však zo susedov nič nevypadne (suroviny sa nesmú množiť), a zmena bez dopadu na susedov. */
    private static final int BUILD = Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS, SILENT = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final Map<UUID, Work> WORK = new HashMap<>();

    private BuildService() {
    }

    public static void reset() { WORK.clear(); }

    // ------------------------------------------------------------------ tick

    /** Noc na stavbe. Stavba, ktorá stojí pre materiál alebo prekážku, to hlási ďalej: inak by ráno hra tvrdila, že je všetko v poriadku. */
    public static void night(Site site) {
        if (site.status != Site.Status.WAITING_MATERIAL && site.status != Site.Status.BLOCKED) site.status = Site.Status.NIGHT;
    }

    public static void tick(MinecraftServer server) {
        CivilizationState state = CivilizationService.state(server);
        if (state.sites().isEmpty()) return;
        ServerLevel level = server.overworld();
        boolean second = server.getTickCount() % 20 == 0;
        for (Settlement s : state.settlements()) {
            List<Site> active = state.sitesOf(s.id()).stream().filter(x -> !x.done()).toList();
            if (active.isEmpty()) continue;
            boolean night = level.isDarkOutside();
            if (second) assign(state, s, active);
            for (Site site : active) {
                if (night && site.credit() == 0) {
                    night(site);
                } else {
                    advance(level, s, site, night, second);
                }
                if (second) updateBoard(level, site);
            }
        }
    }

    /** Rozdelí staviteľov: v poradí stavieb, najprv tam, kde je z čoho robiť. */
    private static void assign(CivilizationState state, Settlement s, List<Site> active) {
        List<Citizen> free = new ArrayList<>(state.citizensOf(s).stream().filter(c -> c.job() == Job.BUILDER && c.sick == 0).toList());
        List<Site> order = new ArrayList<>(active);
        order.sort(Comparator.comparingInt(x -> x.status == Site.Status.WAITING_MATERIAL ? 1 : 0));
        for (Citizen c : state.citizensOf(s)) if (c.job() != Job.BUILDER || c.sick > 0) c.site = null;
        for (Site x : order) {
            free.sort(Comparator.comparingInt(c -> x.id().equals(c.site) ? 0 : 1));
            x.crew = Math.min(CivilizationConfig.crew(), free.size());
            for (int i = 0; i < x.crew; i++) free.removeFirst().site = x.id();
        }
        free.forEach(c -> c.site = null);
    }

    private static boolean loaded(ServerLevel level, BoundingBox b) {
        return level.hasChunksAt(b.minX() - 1, b.minZ() - 1, b.maxX() + 1, b.maxZ() + 1);
    }

    private static void advance(ServerLevel level, Settlement s, Site site, boolean night, boolean second) {
        Blueprint plan = Blueprint.get(site.plan());
        if (plan == null) return;
        BoundingBox box = plan.box(site.origin(), site.facing());
        if (!loaded(level, box)) {
            WORK.remove(site.id());
            if (second && !night) site.setCredit(Math.min(MAX_CREDIT, site.credit() + site.crew * 20));
            site.percent = site.step();
            site.status = site.crew == 0 ? noCrew(level, s) : Site.Status.WORKING;
            return;
        }
        Work w = WORK.computeIfAbsent(site.id(), k -> scan(level, plan, site));
        int budget = 0;
        if (!night) {
            if (site.crew == 0) site.status = noCrew(level, s);
            else if (site.walking == 0) site.work += site.crew;
            if (second) site.walking = present(level, s, site, box) ? 0 : 1;
        }
        if (site.credit() > 0) {
            budget = Math.min(site.credit(), 160);
            site.setCredit(site.credit() - budget);
        }
        site.work += budget;
        while (site.work > 0) {
            if (w.ops.isEmpty()) {
                if (site.passes++ < 1) {
                    w = scan(level, plan, site);
                    WORK.put(site.id(), w);
                    if (!w.ops.isEmpty()) continue;
                }
                finish(level, s, site, plan);
                return;
            }
            int spent = step(level, s, site, w);
            if (spent < 0) {
                site.work = 0;
                site.setCredit(0);
                break;
            }
            site.work -= spent;
            if (site.crew > 0 || budget > 0) site.status = Site.Status.WORKING;
        }
        if (second) summarize(site, w);
    }

    private static Site.Status noCrew(ServerLevel level, Settlement s) {
        boolean any = CivilizationService.state(level.getServer()).citizensOf(s).stream().anyMatch(c -> c.job() == Job.BUILDER);
        return any ? Site.Status.QUEUED : Site.Status.NO_BUILDER;
    }

    /** Je na stavbe aspoň jeden z čaty? Telo, ktoré svet práve nemá načítané, prácu nezdržuje. */
    private static boolean present(ServerLevel level, Settlement s, Site site, BoundingBox box) {
        AABB near = AABB.of(box).inflate(8);
        for (Citizen c : CivilizationService.state(level.getServer()).citizensOf(s)) {
            if (!site.id().equals(c.site)) continue;
            Entity e = c.body() == null ? null : level.getEntity(c.body());
            if (e == null || near.contains(e.position())) return true;
        }
        return false;
    }

    private static void summarize(Site site, Work w) {
        site.need.clear();
        int left = 0;
        for (Op op : w.ops) {
            if (op.type == Type.PLACE && !op.cost.free()) left++;
            if (op.type != Type.RAZE && !op.cost.free()) site.need.merge(op.cost.material(), op.cost.units(), Integer::sum);
        }
        if (site.state() == Site.State.RAZING) left = w.parts - w.ops.size();
        site.percent = w.parts == 0 ? 100 : Math.max(0, Math.min(100, (w.parts - left) * 100 / w.parts));
        site.setStep(site.percent);
    }

    // ------------------------------------------------------------------ zoznam práce

    private static Work scan(ServerLevel level, Blueprint plan, Site site) {
        Work w = new Work();
        List<Blueprint.Part> parts = plan.layout(site.facing());
        BlockPos o = site.origin();
        if (site.state() == Site.State.RAZING) {
            for (int i = parts.size() - 1; i >= 0; i--) {
                Blueprint.Part p = parts.get(i);
                if (secondary(p.state())) continue;
                BlockPos at = o.offset(p.at());
                if (level.isOutsideBuildHeight(at)) continue;
                BlockState now = level.getBlockState(at);
                if (p.state().isAir()) {
                    if (now.isAir()) w.ops.add(new Op(Type.RAZE, at, now, Cost.FREE));
                } else if (matches(now, p.state()) && !soil(now)) {
                    w.ops.add(new Op(Type.RAZE, at, now, Cost.of(p.state())));
                }
            }
            w.parts = w.ops.size();
            return w;
        }
        Map<BlockPos, BlockState> index = plan.index(site.facing());
        BoundingBox b = plan.box(o, site.facing());
        List<Op> clear = new ArrayList<>(), ground = new ArrayList<>(), place = new ArrayList<>();
        for (int y = b.maxY(); y >= Math.max(level.getMinY(), b.minY()); y--) {
            for (int x = b.minX(); x <= b.maxX(); x++) {
                for (int z = b.minZ(); z <= b.maxZ(); z++) {
                    BlockPos at = new BlockPos(x, y, z);
                    BlockState want = index.get(at.subtract(o));
                    if (want == null ? y < o.getY() : !want.isAir()) continue;
                    BlockState now = level.getBlockState(at);
                    if (!now.isAir() && !keep(level, at)) clear.add(new Op(Type.CLEAR, at, now, Cost.FREE));
                }
            }
        }
        for (int x = b.minX(); x <= b.maxX(); x++) {
            for (int z = b.minZ(); z <= b.maxZ(); z++) {
                int base = 0;
                BlockState lowest = null;
                for (int y = b.minY() - o.getY(); y <= 0; y++) {
                    BlockState st = index.get(new BlockPos(x - o.getX(), y, z - o.getZ()));
                    if (st != null && !st.isAir()) {
                        base = y;
                        lowest = st;
                        break;
                    }
                }
                boolean wall = lowest != null && !Cost.of(lowest).free() && Cost.of(lowest).units() >= 2;
                for (int y = base - 1, n = 0; n < FILL; y--, n++) {
                    BlockPos at = new BlockPos(x, o.getY() + y, z);
                    if (level.isOutsideBuildHeight(at)) break;
                    BlockState now = level.getBlockState(at);
                    if (!now.canBeReplaced() && !now.getCollisionShape(level, at).isEmpty() && !now.is(BlockTags.LEAVES)) {
                        // Kvet na kameni či piesku by hneď vypadol a stavba by sa nikdy nedokončila: pod ním sa zem vymení.
                        if (n > 0 || lowest == null || !(lowest.getBlock() instanceof net.minecraft.world.level.block.VegetationBlock) || soil(now) || keep(level, at)) break;
                        clear.add(new Op(Type.CLEAR, at, now, Cost.FREE));
                    }
                    ground.add(new Op(Type.GROUND, at, wall ? Blocks.COBBLESTONE.defaultBlockState() : y == -1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState(),
                            wall ? new Cost(Material.STONE, Material.UNITS) : Cost.FREE));
                }
            }
        }
        ground.sort(Comparator.comparingInt(op -> op.pos.getY()));
        for (Blueprint.Part p : parts) {
            if (p.state().isAir() || secondary(p.state()) || level.isOutsideBuildHeight(o.offset(p.at()))) continue;
            Cost cost = Cost.of(p.state());
            if (!cost.free()) w.parts++;
            BlockPos at = o.offset(p.at());
            if (!ready(level, at, p.state()) && !kept(level, at, p.state())) place.add(new Op(Type.PLACE, at, p.state(), cost));
        }
        w.ops.addAll(clear);
        w.ops.addAll(ground);
        w.ops.addAll(place);
        return w;
    }

    /** Druhá polovica dverí, postele a vysokej rastliny sa kladie spolu s prvou. */
    private static boolean secondary(BlockState s) {
        return s.getBlock() instanceof BedBlock ? s.getValue(BedBlock.PART) == BedPart.HEAD
                : s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER;
    }

    /** Druhá polovica bloku, ktorú položí prvá. */
    public static boolean half(BlockState s) { return secondary(s); }

    private static @Nullable BlockPos partner(BlockPos pos, BlockState s) {
        if (s.getBlock() instanceof BedBlock) return pos.relative(s.getValue(BedBlock.FACING));
        return s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) ? pos.above() : null;
    }

    private static BlockState partnerState(BlockState s) {
        return s.getBlock() instanceof BedBlock ? s.setValue(BedBlock.PART, BedPart.HEAD) : s.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
    }

    private static boolean soil(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.DIRT_PATH) || s.is(Blocks.FARMLAND);
    }

    /** Hotový blok = rovnaký druh bloku; natočenie nechávame na hráča, ktorý pomáhal. */
    public static boolean matches(BlockState now, BlockState want) {
        if (now.getBlock() == want.getBlock() || soil(now) && soil(want)) return true;
        // Osada postavená pred nábytkom má stoličky zo schodov a stoly z plotov; staviteľ ich pri oprave neberie ako chybu.
        if (want.getBlock() instanceof sk.realms.civilization.content.Furniture.Seat && now.is(BlockTags.WOODEN_STAIRS) || want.getBlock() instanceof sk.realms.civilization.content.Furniture.Table && now.is(BlockTags.WOODEN_FENCES)) return true;
        return (want.is(Blocks.CAULDRON) || want.is(Blocks.WATER_CAULDRON)) && (now.is(Blocks.CAULDRON) || now.getBlock() instanceof LayeredCauldronBlock);
    }

    private static boolean ready(ServerLevel level, BlockPos at, BlockState want) {
        BlockState now = level.getBlockState(at);
        if (!matches(now, want)) return false;
        // Na tráve sa vychodí chodník; pod blokom by sa aj tak zmenil späť na hlinu.
        if (want.is(Blocks.DIRT_PATH) && !now.is(Blocks.DIRT_PATH) && level.getBlockState(at.above()).isAir()) return false;
        // Naopak na starom chodníku nedrží tráva ani koľajnica, preto sa zmení na zem z plánu.
        if (now.is(Blocks.DIRT_PATH) && !want.is(Blocks.DIRT_PATH)) return false;
        BlockPos other = partner(at, want);
        return other == null || level.getBlockState(other).getBlock() == want.getBlock();
    }

    /** Má blok už všetky opory? Stúpajúca koľajnica potrebuje aj blok, o ktorý sa opiera zboku. */
    private static boolean held(ServerLevel level, BlockPos at, BlockState want) {
        if (!want.canSurvive(level, at)) return false;
        if (!(want.getBlock() instanceof BaseRailBlock rail)) return true;
        Direction side = switch (want.getValue(rail.getShapeProperty())) {
            case ASCENDING_NORTH -> Direction.NORTH;
            case ASCENDING_SOUTH -> Direction.SOUTH;
            case ASCENDING_EAST -> Direction.EAST;
            case ASCENDING_WEST -> Direction.WEST;
            default -> null;
        };
        return side == null || Block.canSupportRigidBlock(level, at.relative(side));
    }

    /** Truhlicu či iný blok s obsahom čata nikdy nezbúra ani neprepíše. */
    private static boolean keep(ServerLevel level, BlockPos at) {
        return level.getBlockEntity(at) instanceof Container || level.getBlockState(at).getDestroySpeed(level, at) < 0;
    }

    /** To isté aj pre druhú polovicu dverí či postele. */
    private static boolean kept(ServerLevel level, BlockPos at, BlockState want) {
        BlockPos other = partner(at, want);
        return keep(level, at) || other != null && keep(level, other);
    }

    // ------------------------------------------------------------------ jeden krok

    /** Urobí jeden krok. Vráti spotrebovaný čas v tickoch, alebo −1, keď sa teraz nedá robiť nič. */
    private static int step(ServerLevel level, Settlement s, Site site, Work w) {
        Stock stock = s.stock();
        if (w.waitingFor == stock.version()) {
            site.status = Site.Status.WAITING_MATERIAL;
            return -1;
        }
        boolean lacking = false;
        java.util.EnumSet<Material> out = java.util.EnumSet.noneOf(Material.class);
        // Druhý prechod len vtedy, keď už niet čo iné robiť: vtedy sa položia aj ozdoby, ktoré podľa pravidiel hry nemajú oporu.
        for (int pass = 0; pass < 2 && !lacking; pass++) for (int i = 0; i < w.ops.size(); i++) {
            Op op = w.ops.get(i);
            // Kým nie je pozemok pripravený, nekladie sa; bez materiálu sa pokračuje tým, na čo materiál je.
            if (op.type == Type.PLACE && i > 0 && w.ops.getFirst().type == Type.CLEAR) break;
            if (out.contains(op.cost.material()) && !op.cost.free()) continue;
            // Lampáš, koberec či fakľa počká na svoju oporu, inak by hneď vypadli.
            if (pass == 0 && op.type == Type.PLACE && !held(level, op.pos, op.state) && !ready(level, op.pos, op.state)) continue;
            Result r = perform(level, s, site, op);
            if (r == Result.LACKING) {
                lacking = true;
                out.add(op.cost.material());
                continue;
            }
            if (r == Result.BUSY) continue;
            w.ops.remove(i);
            if (r == Result.SKIPPED) return 0;
            int full = CivilizationConfig.ticksPerBlock();
            CivSavedData.get(level.getServer()).setDirty();
            return op.type == Type.PLACE ? full : op.type == Type.GROUND ? Math.max(1, full / 2) : Math.max(1, full / 4);
        }
        if (lacking) {
            site.status = Site.Status.WAITING_MATERIAL;
            w.waitingFor = stock.version();
        } else {
            site.status = Site.Status.BLOCKED;
        }
        return -1;
    }

    private static Result perform(ServerLevel level, Settlement s, Site site, Op op) {
        BlockState now = level.getBlockState(op.pos);
        long day = CivilizationService.day(level.getServer());
        switch (op.type) {
            case CLEAR -> {
                if (now.isAir() || keep(level, op.pos)) return Result.SKIPPED;
                collect(level, s, op.pos, now, day);
                level.setBlock(op.pos, Blocks.AIR.defaultBlockState(), 3);
                worked(level, site, op.pos, now, false);
                return Result.DONE;
            }
            case GROUND, PLACE -> {
                boolean place = op.type == Type.PLACE;
                if (place ? ready(level, op.pos, op.state) || kept(level, op.pos, op.state) : !now.canBeReplaced() && !now.getCollisionShape(level, op.pos).isEmpty() && !now.is(BlockTags.LEAVES)) return Result.SKIPPED;
                if (!makeRoom(level, site, op)) return Result.BUSY;
                if (!op.cost.free() && !s.stock().takeUnits(op.cost.material(), op.cost.units(), day)) return Result.LACKING;
                if (place && !now.isAir() && !matches(now, op.state)) collect(level, s, op.pos, now, day);
                put(level, op.pos, op.state);
                worked(level, site, op.pos, op.state, true);
                return Result.DONE;
            }
            default -> {
                boolean under = op.pos.getY() < site.origin().getY();
                if (now.isAir() ? !under : now.getBlock() != op.state.getBlock()) return Result.SKIPPED;
                if (now.isAir() && !makeRoom(level, site, op)) return Result.BUSY;
                if (level.getBlockEntity(op.pos) instanceof Container c) {
                    for (int i = 0; i < c.getContainerSize(); i++) s.stock().add(c.removeItemNoUpdate(i), Stock.Reason.RAZED, day);
                } else if (level.getBlockEntity(op.pos) instanceof LecternBlockEntity l && l.hasBook()) {
                    s.stock().add(l.getBook(), Stock.Reason.RAZED, day);
                }
                if (!op.cost.free()) s.stock().giveUnits(op.cost.material(), op.cost.units(), day);
                BlockPos other = now.isAir() ? null : partner(op.pos, now);
                if (other != null && level.getBlockState(other).getBlock() == now.getBlock()) level.setBlock(other, Blocks.AIR.defaultBlockState(), SILENT);
                BlockState after = !under ? Blocks.AIR.defaultBlockState() : op.pos.getY() == site.origin().getY() - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState();
                // Vnútri stavby sa susedia neupozorňujú, aj tak sa zbúrajú; na okraji áno, aby hráčove veci nezostali visieť.
                BoundingBox b = Blueprint.get(site.plan()).box(site.origin(), site.facing());
                boolean inner = op.pos.getX() > b.minX() && op.pos.getX() < b.maxX() && op.pos.getZ() > b.minZ() && op.pos.getZ() < b.maxZ();
                level.setBlock(op.pos, after, other != null || inner ? SILENT | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS : BUILD | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
                worked(level, site, op.pos, now.isAir() ? after : now, false);
                return Result.DONE;
            }
        }
    }

    public static void put(ServerLevel level, BlockPos pos, BlockState want) {
        BlockPos other = partner(pos, want);
        if (other != null) {
            level.setBlock(pos, want, 2 | 16);
            level.setBlock(other, partnerState(want), BUILD);
            return;
        }
        BlockState fit = Block.updateFromNeighbourShapes(want, level, pos);
        // Kvetina na nevhodnej zemi a podobne: radšej podľa plánu bez kontroly, ako by mala zmiznúť.
        boolean ok = fit.getBlock() == want.getBlock();
        level.setBlock(pos, ok ? fit : want, ok ? BUILD : 2 | 16);
    }

    /** Vyťažené drevo, kameň a piesok idú do skladu; hlina a zeleň sa rozhrnie. */
    private static void collect(ServerLevel level, Settlement s, BlockPos pos, BlockState now, long day) {
        Cost c = Cost.of(now.getBlock());
        if (c != null && c.free()) return;
        for (ItemStack drop : Block.getDrops(now, level, pos, level.getBlockEntity(pos), null, new ItemStack(Items.IRON_PICKAXE))) s.stock().add(drop, Stock.Reason.CLEARED, day);
    }

    /** Do hráča sa nestavia (počká sa); obyvateľ uhne nad blok, inak pred vchod. */
    private static boolean makeRoom(ServerLevel level, Site site, Op op) {
        if (op.state.getCollisionShape(level, op.pos).isEmpty() && op.type != Type.RAZE) return true;
        AABB cell = new AABB(op.pos);
        if (!level.getEntitiesOfClass(Player.class, cell, p -> !p.isSpectator()).isEmpty()) return false;
        for (CitizenEntity c : level.getEntitiesOfClass(CitizenEntity.class, cell)) {
            BlockPos up = op.pos.above();
            boolean free = level.getBlockState(up).getCollisionShape(level, up).isEmpty() && level.getBlockState(up.above()).getCollisionShape(level, up.above()).isEmpty();
            if (free) c.teleportTo(c.getX(), up.getY(), c.getZ());
            else c.toEntrance(site);
        }
        return true;
    }

    private static void worked(ServerLevel level, Site site, BlockPos pos, BlockState state, boolean placed) {
        site.focus = pos;
        site.held = placed ? state : null;
        site.worked = level.getGameTime();
        SoundType sound = state.getSoundType();
        if (site.credit() == 0) level.playSound(null, pos, placed ? sound.getPlaceSound() : sound.getBreakSound(), SoundSource.BLOCKS, (sound.getVolume() + 1F) / 3F, sound.getPitch() * 0.8F);
    }

    // ------------------------------------------------------------------ koniec stavby

    private static void finish(ServerLevel level, Settlement s, Site site, Blueprint plan) {
        MinecraftServer server = level.getServer();
        WORK.remove(site.id());
        removeBoard(level, site);
        ServerPlayer owner = server.getPlayerList().getPlayer(s.owner());
        Component name = Component.translatable(plan.kind().translationKey());
        if (site.state() == Site.State.RAZING) {
            CivilizationService.state(server).sites().remove(site);
            sk.realms.civilization.world.Hooks.building(server, s, site, false);
            if (owner != null) owner.sendSystemMessage(Component.translatable("realms_civilization.build.razed", name));
        } else {
            site.setState(Site.State.DONE);
            site.status = Site.Status.DONE;
            site.percent = 100;
            site.setStep(100);
            site.need.clear();
            if (plan.kind() == Blueprint.Kind.TOWN_HALL) moveHall(level, s, site, plan);
            RoadService.connect(level, s, site);
            sk.realms.civilization.world.Hooks.building(server, s, site, true);
            if (owner != null) owner.sendSystemMessage(Component.translatable("realms_civilization.build.done", name, CivilizationService.displayName(s)));
        }
        for (Citizen c : CivilizationService.state(server).citizensOf(s)) if (site.id().equals(c.site)) c.site = null;
        CivilizationService.rescan(level, s);
        CivSavedData.get(server).setDirty();
    }

    /** Úrad sa presťahuje do novej radnice; pôvodný stôl sa vráti do skladu. */
    private static void moveHall(ServerLevel level, Settlement s, Site site, Blueprint plan) {
        for (Blueprint.Part p : plan.layout(site.facing())) {
            if (!p.state().is(CivContent.TOWN_HALL.get())) continue;
            BlockPos at = site.origin().offset(p.at()), old = s.hall();
            if (!level.getBlockState(at).is(CivContent.TOWN_HALL.get()) || at.equals(old)) return;
            boolean had = s.townHall() && level.getBlockState(old).is(CivContent.TOWN_HALL.get());
            s.setHall(at);
            s.setTownHall(true);
            if (had) {
                level.setBlock(old, Blocks.AIR.defaultBlockState(), 3);
                s.stock().add(new ItemStack(CivContent.TOWN_HALL_ITEM.get()), Stock.Reason.CLEARED, CivilizationService.day(level.getServer()));
            }
            return;
        }
    }

    /** Zbúra stavbu (aj rozostavanú); suroviny sa vrátia do skladu. */
    public static void raze(ServerLevel level, Site site) {
        if (site.state() == Site.State.RAZING) return;
        var settlement = sk.realms.civilization.world.CivilizationService.state(level.getServer()).settlement(site.settlement());
        if (settlement != null) sk.realms.civilization.world.SupplyService.release(settlement, site, sk.realms.civilization.world.CivilizationService.day(level.getServer()));
        if (site.own()) {
            // Vlastná stavba hráča ostane stáť, osada ju len prestane používať.
            sk.realms.civilization.world.CivilizationService.state(level.getServer()).sites().remove(site);
            if (settlement != null) sk.realms.civilization.world.CivilizationService.rescan(level, settlement);
            CivSavedData.get(level.getServer()).setDirty();
            return;
        }
        site.setState(Site.State.RAZING);
        site.broken.clear();
        site.setCredit(0);
        site.work = 0;
        site.passes = 0;
        site.need.clear();
        WORK.remove(site.id());
        placeBoard(level, site);
        CivSavedData.get(level.getServer()).setDirty();
    }

    // ------------------------------------------------------------------ tabuľa stavby

    static void placeBoard(ServerLevel level, Site site) {
        Blueprint plan = Blueprint.get(site.plan());
        if (plan == null || site.board() != null) return;
        BlockPos start = plan.entrance(site.origin(), site.facing());
        BoundingBox b = plan.box(site.origin(), site.facing());
        Direction f = site.facing(), side = f.getClockWise();
        // Tabuľa stojí tesne pred pozemkom, dva kroky vedľa vchodu, aby neprekážala v ceste.
        for (int d : new int[]{2, -2, 3, -3, 4, -4, 1, -1, 0}) {
            BlockPos at = start.relative(side, d);
            while (b.isInside(at.atY(site.origin().getY()))) at = at.relative(f);
            for (int y = 3; y >= -3; y--) {
                BlockPos p = new BlockPos(at.getX(), site.origin().getY() + y, at.getZ());
                if (!level.isLoaded(p)) break;
                if (level.getBlockState(p).canBeReplaced() && level.getFluidState(p).isEmpty() && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
                    level.setBlock(p, CivContent.SITE_BOARD.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, f), 3);
                    site.setBoard(p);
                    updateBoard(level, site);
                    return;
                }
            }
        }
    }

    private static void removeBoard(ServerLevel level, Site site) {
        BlockPos p = site.board();
        site.setBoard(null);
        if (p != null && level.isLoaded(p) && level.getBlockState(p).is(CivContent.SITE_BOARD.get())) level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
    }

    private static void updateBoard(ServerLevel level, Site site) {
        BlockPos p = site.board();
        if (p == null || !level.isLoaded(p)) return;
        BlockEntity be = level.getBlockEntity(p);
        Blueprint plan = Blueprint.get(site.plan());
        if (!(be instanceof SiteBoardBlockEntity board) || plan == null) return;
        Settlement s = CivilizationService.state(level.getServer()).settlement(site.settlement());
        board.show(plan.kind().translationKey(), site.percent, site.state() == Site.State.RAZING ? "realms_civilization.site.razing" : site.status.translationKey(),
                site.state() == Site.State.RAZING || s == null ? List.of() : missing(s, site));
    }

    /** Čo na dostavbu ešte chýba v sklade: poradie suroviny a počet kusov. */
    public static List<int[]> missing(Settlement s, Site site) {
        List<int[]> out = new ArrayList<>();
        site.need.forEach((m, units) -> {
            long lack = units - s.stock().units(m);
            if (lack > 0) out.add(new int[]{m.ordinal(), Material.pieces(lack)});
        });
        return out;
    }

    /** Len testy: čo na stavbe nesedí s plánom. */
    public static String devLeft(ServerLevel level, Site site) {
        List<String> out = new ArrayList<>();
        for (Op op : scan(level, Blueprint.get(site.plan()), site).ops) out.add(op.type + " " + op.pos.subtract(site.origin()).toShortString() + " " + op.state + " je " + level.getBlockState(op.pos));
        return out.size() + " " + String.join(" | ", out.subList(0, Math.min(6, out.size())));
    }

    /** Len testy a snímky: dostavia (alebo zbúra) hneď všetko, na čo je materiál. Vráti počet zostávajúcich krokov. */
    public static int devRush(ServerLevel level, Settlement s, Site site) { return devRush(level, s, site, Integer.MAX_VALUE); }

    public static int devRush(ServerLevel level, Settlement s, Site site, int steps) {
        Blueprint plan = Blueprint.get(site.plan());
        Work w = WORK.computeIfAbsent(site.id(), k -> scan(level, plan, site));
        while (steps-- > 0) {
            if (w.ops.isEmpty()) {
                w = scan(level, plan, site);
                WORK.put(site.id(), w);
                if (w.ops.isEmpty() || site.passes++ > 1) {
                    finish(level, s, site, plan);
                    return w.ops.size();
                }
            }
            if (step(level, s, site, w) < 0) break;
        }
        summarize(site, w);
        updateBoard(level, site);
        return w.ops.size();
    }
}
