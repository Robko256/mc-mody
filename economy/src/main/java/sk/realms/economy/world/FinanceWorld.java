package sk.realms.economy.world;

import com.google.gson.Gson;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.FinanceBlockEntity;
import sk.realms.economy.content.FinanceContent;
import sk.realms.economy.content.FinancePanel;
import sk.realms.economy.content.FinanceWallBlock;
import sk.realms.economy.content.RepairPropBlock;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.CreditBook;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.finance.FinanceState;
import sk.realms.economy.finance.HoldingBook;
import sk.realms.economy.finance.InsuranceBook;
import sk.realms.economy.finance.InsuranceBook.Claim;
import sk.realms.economy.finance.InsuranceBook.Policy;
import sk.realms.economy.finance.Loan;
import sk.realms.economy.finance.TradeBook;
import sk.realms.economy.finance.Zone;
import sk.realms.economy.net.SurveyOverlay;

/**
 * Míľnik 2 vo svete: obhliadka domu zápisníkom, zápis príčiny škody (výbuch, oheň, blesk, cudzí hráč), oprava
 * blokov, páska a stavbári, listy na dverách a živé bloky. Nič nedrží načítané chunky; čo sa nedá, počká.
 */
public final class FinanceWorld {
    private static final Gson GSON = new Gson();
    private static final String BUILDER = "realms_economy_builder";
    private static final int REPAIR_TICKS = 6, QUIET_TICKS = 200, IGNITION_TICKS = 2_400;
    /** Práca stavbárov: cena bloku v zmluve je materiál krát toto číslo. */
    private static final int LABOUR = 3;

    /** Riziká nájdené pri obhliadke jednej časti; klient ich ukáže priamo na stavbe. */
    private static final class Risks {
        final List<BlockPos> wood = new ArrayList<>(), dark = new ArrayList<>(), lava = new ArrayList<>(), water = new ArrayList<>();
    }

    private record Ignition(ResourceKey<Level> dim, BlockPos pos, long time, int cause, String player) {
    }

    private static final class Fire {
        int cause;
        String culprit = "";
        long last;
    }

    // Len za behu servera: rozpísané rohy, riziká na obrazovke, požiare a bloky bez dropu.
    private static final Map<UUID, BlockPos> CORNERS = new HashMap<>();
    private static final Map<Zone, Risks> RISKS = new java.util.WeakHashMap<>();
    private static final Map<UUID, String> OVERLAYS = new HashMap<>();
    private static final List<Ignition> IGNITIONS = new ArrayList<>();
    private static final Map<String, Fire> FIRES = new HashMap<>();
    private static final Set<Long> NO_DROPS = new HashSet<>();

    private FinanceWorld() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(ExplosionEvent.Detonate.class, FinanceWorld::exploded);
        bus.addListener(BreakBlockEvent.class, FinanceWorld::broken);
        bus.addListener(BlockDropsEvent.class, e -> {
            if (NO_DROPS.remove(e.getPos().asLong())) e.setCanceled(true);
        });
        bus.addListener(BlockEvent.NeighborNotifyEvent.class, e -> {
            if (e.getState().is(BlockTags.FIRE) && e.getLevel() instanceof ServerLevel level) burning(level, e.getPos());
        });
        bus.addListener(BlockEvent.EntityPlaceEvent.class, e -> {
            if (e.getPlacedBlock().is(BlockTags.FIRE) && e.getEntity() instanceof ServerPlayer p) ignited(p.level(), e.getPos(), InsuranceBook.PLAYER, p.getUUID().toString());
        });
        bus.addListener(PlayerInteractEvent.RightClickItem.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && e.getItemStack().is(Items.LAVA_BUCKET)) ignited(p.level(), p.blockPosition(), InsuranceBook.PLAYER, p.getUUID().toString());
        });
        bus.addListener(EntityJoinLevelEvent.class, e -> {
            if (!(e.getLevel() instanceof ServerLevel level)) return;
            if (e.getEntity() instanceof LightningBolt bolt) ignited(level, bolt.blockPosition(), InsuranceBook.LIGHTNING, "");
            // Stavbári z uloženého sveta, ktorým medzitým práca skončila, sa už nevrátia.
            if (e.loadedFromDisk() && e.getEntity().entityTags().contains(BUILDER)) e.setCanceled(true);
        });
        bus.addListener(net.neoforged.neoforge.event.server.ServerStoppedEvent.class, e -> {
            CORNERS.clear();
            RISKS.clear();
            OVERLAYS.clear();
            IGNITIONS.clear();
            FIRES.clear();
            NO_DROPS.clear();
        });
    }

    private static FinanceState state(ServerLevel level) { return FinanceService.state(level.getServer()); }

    private static String dim(Level level) { return level.dimension().identifier().toString(); }

    private static @Nullable ServerLevel level(MinecraftServer server, String dim) {
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(dim)));
    }

    static String pack(Level level, BlockPos p) { return dim(level) + "|" + p.getX() + "|" + p.getY() + "|" + p.getZ(); }

    static BlockPos unpack(String s) {
        String[] t = s.split("\\|");
        return new BlockPos(Integer.parseInt(t[1]), Integer.parseInt(t[2]), Integer.parseInt(t[3]));
    }

    static @Nullable ServerLevel levelOf(MinecraftServer server, String s) { return level(server, s.substring(0, s.indexOf('|'))); }

    // ---------------------------------------------------------------- obhliadka

    /** Prvé kliknutie roh, druhé kliknutie protiľahlý roh; výšku po strechu nájde hra sama. */
    public static void mark(ServerPlayer p, BlockPos pos) {
        BlockPos first = CORNERS.remove(p.getUUID());
        if (first == null || !first.closerThan(pos, 64)) {
            CORNERS.put(p.getUUID(), pos.immutable());
            tell(p, Component.translatable("realms_economy.survey.first"));
            return;
        }
        survey(p, first, pos);
    }

    public static void clearSurvey(ServerPlayer p) {
        CORNERS.remove(p.getUUID());
        FinanceService.state(p.level().getServer()).insurance.drafts.remove(p.getUUID().toString());
        FinanceService.dirty(p.level().getServer());
        tell(p, Component.translatable("realms_economy.finance.msg.survey_cleared"));
    }

    /** Obhliadne časť domu medzi dvoma rohmi a pridá ju k rozpísanej zmluve (alebo obnoví časť, ktorá je už poistená). */
    public static @Nullable Zone survey(ServerPlayer p, BlockPos a, BlockPos b) {
        ServerLevel level = p.level();
        int x = Math.min(a.getX(), b.getX()), z = Math.min(a.getZ(), b.getZ()), y = Math.min(a.getY(), b.getY());
        int sx = Math.abs(a.getX() - b.getX()) + 1, sz = Math.abs(a.getZ() - b.getZ()) + 1;
        int top = Math.max(a.getY(), b.getY());
        while (top - y + 1 < Zone.MAX_SIDE && top < level.getMaxY() && sx <= Zone.MAX_SIDE && sz <= Zone.MAX_SIDE && layer(level, x, top + 1, z, sx, sz)) top++;
        int sy = top - y + 1;
        if (!Zone.fits(sx, sy, sz)) {
            tell(p, Component.translatable(Finance.Refusal.TOO_BIG.translationKey()));
            return null;
        }
        Risks risks = new Risks();
        Zone zone = read(level, x, y, z, sx, sy, sz, risks);
        if (zone.value <= 0) {
            tell(p, Component.translatable(Finance.Refusal.NO_ZONE.translationKey()));
            return null;
        }
        RISKS.put(zone, risks);
        FinanceState f = state(level);
        String owner = p.getUUID().toString();
        Policy renewed = f.insurance.resurvey(FinanceService.ctx(level.getServer()), owner, zone);
        if (renewed != null) {
            FinanceService.dirty(level.getServer());
            tell(p, Component.translatable("realms_economy.survey.renewed", CompanyService.money(zone.value)));
            return zone;
        }
        List<Zone> draft = f.insurance.drafts.computeIfAbsent(owner, k -> new ArrayList<>());
        Finance.Refusal no = f.insurance.policies.stream().flatMap(o -> o.zones.stream()).anyMatch(zone::overlaps) ? Finance.Refusal.OVERLAP : Finance.Refusal.NONE;
        if (no == Finance.Refusal.NONE) {
            draft.removeIf(zone::overlaps); // nová obhliadka toho istého miesta nahradí starú
            if (draft.size() >= InsuranceBook.MAX_ZONES) no = Finance.Refusal.TOO_MANY;
        }
        if (no != Finance.Refusal.NONE) {
            tell(p, Component.translatable(no.translationKey()));
            return null;
        }
        draft.add(zone);
        FinanceService.dirty(level.getServer());
        tell(p, Component.translatable("realms_economy.survey.added", draft.size(), CompanyService.money(zone.value)));
        return zone;
    }

    private static boolean layer(Level level, int x, int y, int z, int sx, int sz) {
        for (BlockPos q : BlockPos.betweenClosed(x, y, z, x + sx - 1, y, z + sz - 1)) if (price(level.getBlockState(q)) > 0) return true;
        return false;
    }

    private static Zone read(ServerLevel level, int x, int y, int z, int sx, int sy, int sz, Risks risks) {
        Zone zone = Zone.of(dim(level), x, y, z, sx, sy, sz);
        long flammable = 0, total = 0;
        int dark = 0;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int i = 0; i < zone.size(); i++) {
            q.set(zone.cellX(i), zone.cellY(i), zone.cellZ(i));
            BlockState s = level.getBlockState(q);
            int price = price(s);
            if (price > 0) {
                zone.put(i, BlockStateParser.serialize(s), price);
                total++;
                if (s.ignitedByLava()) {
                    flammable++;
                    if (level.canSeeSky(q.above())) risks.wood.add(q.immutable());
                }
            } else if (s.isAir() && level.getBrightness(LightLayer.BLOCK, q) == 0 && !level.canSeeSky(q) && level.getBlockState(q.below()).isFaceSturdy(level, q.below(), Direction.UP)) {
                dark++;
                risks.dark.add(q.immutable());
            }
        }
        zone.seal();
        zone.wood = flammable * 100 > total * 35;
        zone.dark = dark >= 4;
        for (BlockPos n : BlockPos.betweenClosed(x - 8, y - 4, z - 8, x + sx + 7, y + sy + 3, z + sz + 7)) {
            var fluid = level.getFluidState(n);
            if (fluid.isEmpty()) continue;
            if (fluid.is(FluidTags.LAVA)) {
                zone.lava = true;
                risks.lava.add(n.immutable());
            } else if (fluid.is(FluidTags.WATER)) {
                zone.water = true;
                risks.water.add(n.immutable());
            }
        }
        return zone;
    }

    /** Cena bloku v zmluve (stotiny eura): materiál podľa trhu a práca. Terén, tekutiny a nezničiteľné bloky 0. */
    static int price(BlockState s) {
        if (s.isAir() || !s.getFluidState().isEmpty() && s.getBlock().asItem() == Items.AIR || s.getBlock().defaultDestroyTime() < 0) return 0;
        if (s.is(BlockTags.SUBSTRATE_OVERWORLD) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.FIRE) || s.is(Blocks.DIRT_PATH) || s.is(Blocks.FARMLAND)
                || s.canBeReplaced() || s.getBlock().asItem() == Items.AIR && !s.is(BlockTags.FLOWER_POTS)) return 0;
        String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
        for (MarketGood g : MarketGood.DEFAULTS) if (g.id().equals(id)) return (int) g.basePrice() * LABOUR;
        int material = s.is(BlockTags.LOGS) ? 400 : s.is(BlockTags.WOOL) ? 500 : s.is(BlockTags.PLANKS) || s.is(BlockTags.WOODEN_SLABS) || s.is(BlockTags.WOODEN_STAIRS) ? 100
                : id.contains("glass") ? 300 : id.contains("brick") ? 300 : id.contains("terracotta") || id.contains("concrete") ? 300 : id.contains("iron") ? 1_200 : 200;
        return material * LABOUR;
    }

    // ---------------------------------------------------------------- škody

    private interface CellVisitor {
        void at(Policy p, int zone, int cell);
    }

    private static void cells(ServerLevel level, BlockPos pos, CellVisitor v) {
        InsuranceBook b = state(level).insurance;
        if (b.policies.isEmpty()) return;
        String dim = dim(level);
        for (Policy p : b.policies) {
            for (int i = 0; i < p.zones.size(); i++) {
                Zone z = p.zones.get(i);
                if (!z.dim.equals(dim)) continue;
                int cell = z.index(pos.getX(), pos.getY(), pos.getZ());
                if (z.insured(cell)) {
                    v.at(p, i, cell);
                    return;
                }
            }
        }
    }

    private static @Nullable BlockState parse(String state) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, state, false).blockState();
        } catch (CommandSyntaxException e) {
            return null; // blok z odinštalovaného módu
        }
    }

    private static boolean same(BlockState world, String insured) {
        BlockState s = parse(insured);
        return s != null && world.is(s.getBlock());
    }

    private static void exploded(ExplosionEvent.Detonate e) {
        if (!(e.getLevel() instanceof ServerLevel level) || state(level).insurance.policies.isEmpty()) return;
        var mode = e.getExplosion().getBlockInteraction();
        if (mode == Explosion.BlockInteraction.KEEP || mode == Explosion.BlockInteraction.TRIGGER_BLOCK) return;
        LivingEntity source = e.getExplosion().getIndirectSourceEntity();
        Map<Policy, Map<Integer, List<Integer>>> hit = new HashMap<>();
        List<BlockPos> insured = new ArrayList<>();
        Map<Policy, Boolean> uncovered = new HashMap<>();
        for (BlockPos pos : e.getAffectedBlocks()) {
            cells(level, pos, (p, zone, cell) -> {
                Zone z = p.zones.get(zone);
                if (!same(level.getBlockState(pos), z.stateOf(cell))) return;
                int cause = causeOf(e.getExplosion().getDirectSourceEntity(), source, p.owner);
                if (cause == InsuranceBook.OWN || !p.covers(FinanceService.lastDay(level.getServer()))) {
                    z.exclude(cell);
                    uncovered.put(p, cause == InsuranceBook.OWN);
                    return;
                }
                hit.computeIfAbsent(p, k -> new HashMap<>()).computeIfAbsent(zone, k -> new ArrayList<>()).add(cell);
                insured.add(pos);
            });
        }
        uncovered.forEach((p, own) -> uncovered(level.getServer(), p, own));
        if (insured.isEmpty()) return;
        // Poistené bloky nevypadnú (opravou by sa zdvojili). Obsah truhlíc vypadne na zem, ten nepatrí do opravy.
        e.getAffectedBlocks().removeAll(insured);
        for (BlockPos pos : insured) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        hit.forEach((p, zones) -> zones.forEach((zone, cells) -> damage(level, p, zone, causeOf(e.getExplosion().getDirectSourceEntity(), source, p.owner),
                source instanceof Player player && !player.getUUID().toString().equals(p.owner) ? "player:" + player.getUUID() : "", cells)));
    }

    private static int causeOf(@Nullable Entity direct, @Nullable LivingEntity source, String owner) {
        if (direct instanceof Creeper || source instanceof Creeper) return InsuranceBook.CREEPER;
        if (source instanceof Player p) return p.getUUID().toString().equals(owner) ? InsuranceBook.OWN : InsuranceBook.PLAYER;
        return source != null ? InsuranceBook.MOB : InsuranceBook.OWN; // výbuch bez pôvodcu (posteľ, TNT z ruky neznámeho) sa nekryje
    }

    private static void damage(ServerLevel level, Policy p, int zone, int cause, String culprit, List<Integer> cells) {
        FinanceState f = state(level);
        Finance.Ctx c = FinanceService.ctx(level.getServer());
        int before = f.insurance.claims.size();
        Claim k = f.insurance.damage(c, p, zone, cause, culprit, cells);
        if (k == null) return;
        FinanceService.dirty(level.getServer());
        if (f.insurance.claims.size() == before) return;
        tape(level, p.zones.get(zone), k);
        adjuster(level, p.zones.get(zone), k);
        if (level.getServer().getPlayerList().getPlayer(UUID.fromString(p.owner)) instanceof ServerPlayer sp) {
            sp.sendSystemMessage(Component.translatable("realms_economy.finance.claim.new", Component.translatable("realms_economy.finance.cause." + cause)));
        }
    }

    /** Stĺpiky s páskou v rohoch časti; miesto, kde nie je voľno, sa vynechá. */
    private static void tape(ServerLevel level, Zone z, Claim k) {
        if (state(level).insurance.claims.stream().anyMatch(o -> o != k && o.policy == k.policy && o.zone == k.zone && !o.tape.isEmpty())) return;
        for (int[] corner : new int[][]{{-1, -1}, {z.sx, -1}, {-1, z.sz}, {z.sx, z.sz}, {z.sx / 2, z.sz}, {z.sx / 2, -1}}) {
            BlockPos pos = new BlockPos(z.x + corner[0], z.y, z.z + corner[1]);
            for (int up = 0; up < 4; up++) {
                BlockPos q = pos.above(up);
                if (prop(level, q, FinanceContent.HAZARD_TAPE.get().defaultBlockState(), k)) break;
            }
        }
    }

    /** Postaví dočasný blok škody alebo opravy, len na voľné miesto mimo poistených blokov (tie musia ostať voľné pre stavbárov). */
    private static boolean prop(ServerLevel level, BlockPos q, BlockState block, Claim k) {
        if (!level.isLoaded(q) || !level.getBlockState(q).canBeReplaced() || !level.getFluidState(q).isEmpty()) return false;
        BlockState below = level.getBlockState(q.below());
        boolean onScaffold = below.is(FinanceContent.REPAIR_PROP.get()) && below.getValue(RepairPropBlock.KIND) == RepairPropBlock.SCAFFOLD;
        var ground = below.getCollisionShape(level, q.below()); // cestička je o pixel nižšia, ale stáť sa na nej dá
        if (!onScaffold && (ground.isEmpty() || ground.max(Direction.Axis.Y) < 0.9)) return false;
        boolean[] insured = {false};
        cells(level, q, (p, zone, cell) -> insured[0] = true);
        if (insured[0]) return false;
        level.setBlock(q, block, Block.UPDATE_CLIENTS);
        k.tape.add(pack(level, q));
        return true;
    }

    /** Miesto škody: stena časti, ku ktorej je škoda najbližšie, jej stred a najvyšší zničený blok. */
    private record Site(Direction out, BlockPos foot, int height) {
        static Site of(Zone z, Claim k) {
            double x = 0, zz = 0;
            int top = 0;
            for (int cell : k.cells) {
                x += z.cellX(cell) + 0.5;
                zz += z.cellZ(cell) + 0.5;
                top = Math.max(top, z.cellY(cell) - z.y + 1);
            }
            x /= k.cells.size();
            zz /= k.cells.size();
            double[] gap = {z.z + z.sz - zz, zz - z.z, x - z.x, z.x + z.sx - x};
            Direction[] side = {Direction.SOUTH, Direction.NORTH, Direction.WEST, Direction.EAST};
            int best = 0;
            for (int i = 1; i < 4; i++) if (gap[i] < gap[best] - 0.75) best = i;
            BlockPos foot = switch (side[best]) {
                case SOUTH -> BlockPos.containing(x, z.y, z.z + z.sz);
                case NORTH -> BlockPos.containing(x, z.y, z.z - 1);
                case WEST -> BlockPos.containing(z.x - 1, z.y, zz);
                default -> BlockPos.containing(z.x + z.sx, z.y, zz);
            };
            return new Site(side[best], foot, top);
        }
    }

    private static BlockState prop(int kind, Direction facing) {
        return FinanceContent.REPAIR_PROP.get().defaultBlockState().setValue(RepairPropBlock.KIND, kind).setValue(HorizontalDirectionalBlock.FACING, facing);
    }

    /** Dymiace trosky pred stenou a likvidátor poisťovne so zápisníkom. */
    private static void adjuster(ServerLevel level, Zone z, Claim k) {
        Site s = Site.of(z, k);
        Direction side = s.out.getClockWise();
        for (int[] at : new int[][]{{-2, 1}, {1, 1}, {0, 2}, {-1, 2}, {3, 1}, {-3, 2}, {2, 3}, {4, 2}}) prop(level, s.foot.relative(side, at[0]).relative(s.out, at[1]), prop(RepairPropBlock.DEBRIS, s.out), k);
        for (int i = -4; i <= 4; i++) { // páska pred poškodenou stenou
            for (int up = 0; up < 2; up++) if (prop(level, s.foot.relative(side, i).relative(s.out, 4).above(up), prop(i % 4 == 0 ? RepairPropBlock.POST : RepairPropBlock.RIBBON, s.out), k)) break;
        }
        worker(level, z, s.foot.relative(side, 2).relative(s.out, 2), s.out.getOpposite(), VillagerProfession.CARTOGRAPHER, new ItemStack(FinanceContent.SURVEY_NOTEBOOK.get()));
    }

    /** Lešenie po výšku škody, materiál a dvaja stavbári. Trosky sa pri tom odpracú. */
    private static void buildingSite(ServerLevel level, Zone z, Claim k) {
        k.tape.removeIf(at -> {
            BlockPos q = unpack(at);
            if (!level.isLoaded(q) || level.getBlockState(q).getOptionalValue(RepairPropBlock.KIND).orElse(-1) != RepairPropBlock.DEBRIS) return false;
            level.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            return true;
        });
        dismiss(level, z);
        Site s = Site.of(z, k);
        Direction side = s.out.getClockWise();
        for (int i = -2; i <= 2; i++) { // popri stene; kde stojí krík alebo presah strechy, o blok ďalej
            BlockPos base = s.foot.relative(side, i);
            if (!prop(level, base.relative(s.out), prop(RepairPropBlock.SCAFFOLD, s.out), k)) continue;
            for (int up = 1; up < Math.min(8, s.height); up++) if (!prop(level, base.relative(s.out).above(up), prop(RepairPropBlock.SCAFFOLD, s.out), k)) break;
        }
        int[][] at = {{-4, 2, RepairPropBlock.PLANKS}, {-3, 2, RepairPropBlock.BRICKS}, {3, 2, RepairPropBlock.BARREL}, {4, 2, RepairPropBlock.PLANKS}, {4, 3, RepairPropBlock.BRICKS}};
        for (int[] m : at) prop(level, s.foot.relative(side, m[0]).relative(s.out, m[1]), prop(m[2], s.out), k);
        worker(level, z, s.foot.relative(side, -1).relative(s.out, 3), s.out.getOpposite(), VillagerProfession.MASON, new ItemStack(Items.BRICK));
        worker(level, z, s.foot.relative(side, 2).relative(s.out, 3), s.out.getOpposite(), VillagerProfession.TOOLSMITH, new ItemStack(Items.IRON_AXE));
    }

    private static void dismiss(ServerLevel level, Zone z) {
        for (Villager v : level.getEntitiesOfClass(Villager.class, new AABB(z.x, z.y, z.z, z.x + z.sx, z.y + z.sy, z.z + z.sz).inflate(6), v -> v.entityTags().contains(BUILDER))) v.discard();
    }

    private static void worker(ServerLevel level, Zone z, BlockPos spot, Direction looks, ResourceKey<VillagerProfession> job, ItemStack tool) {
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spot);
        if (Math.abs(at.getY() - z.y) > 3) return;
        Villager v = sk.realms.economy.content.BuildingContent.STAFF.get().create(level, EntitySpawnReason.EVENT);
        if (v == null) return;
        v.setVillagerData(v.getVillagerData().withProfession(level.registryAccess(), job).withLevel(3));
        v.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        v.setYRot(looks.toYRot());
        v.setYHeadRot(looks.toYRot());
        v.setYBodyRot(looks.toYRot());
        v.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool);
        v.setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, 0);
        v.setNoAi(true);
        v.setInvulnerable(true);
        v.addTag(BUILDER);
        level.addFreshEntity(v);
    }

    private static void broken(BreakBlockEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        cells(level, e.getPos(), (p, zone, cell) -> {
            Zone z = p.zones.get(zone);
            if (!same(e.getState(), z.stateOf(cell))) return;
            String breaker = e.getPlayer().getUUID().toString();
            if (breaker.equals(p.owner) || !p.covers(FinanceService.lastDay(level.getServer()))) {
                z.exclude(cell); // majiteľ si blok zobral, zo zmluvy vypadne
                FinanceService.dirty(level.getServer());
                return;
            }
            NO_DROPS.add(e.getPos().asLong());
            damage(level, p, zone, InsuranceBook.PLAYER, "player:" + breaker, List.of(cell));
        });
    }

    private static void ignited(ServerLevel level, BlockPos pos, int cause, String player) {
        IGNITIONS.add(new Ignition(level.dimension(), pos.immutable(), level.getGameTime(), cause, player));
        while (IGNITIONS.size() > 64) IGNITIONS.removeFirst();
    }

    /** V poistenej časti alebo tesne pri nej horí: začne sa sledovať, čo oheň zničí. */
    private static void burning(ServerLevel level, BlockPos pos) {
        InsuranceBook b = state(level).insurance;
        if (b.policies.isEmpty()) return;
        String dim = dim(level);
        for (Policy p : b.policies) {
            for (int i = 0; i < p.zones.size(); i++) {
                Zone z = p.zones.get(i);
                if (!z.dim.equals(dim) || pos.getX() < z.x - 1 || pos.getX() > z.x + z.sx || pos.getY() < z.y - 1 || pos.getY() > z.y + z.sy || pos.getZ() < z.z - 1 || pos.getZ() > z.z + z.sz) continue;
                Fire f = FIRES.get(p.id + ":" + i);
                if (f == null) {
                    f = new Fire();
                    f.cause = InsuranceBook.FIRE;
                    for (Ignition g : IGNITIONS.reversed()) {
                        if (g.dim != level.dimension() || level.getGameTime() - g.time > IGNITION_TICKS || !g.pos.closerThan(pos, 24)) continue;
                        f.cause = g.cause == InsuranceBook.PLAYER && g.player.equals(p.owner) ? InsuranceBook.OWN : g.cause;
                        if (f.cause == InsuranceBook.PLAYER) f.culprit = "player:" + g.player;
                        break;
                    }
                    FIRES.put(p.id + ":" + i, f);
                    // Čo chýbalo už pred požiarom, oheň nezničil. Bloky zo škody, ktorá ešte čaká na opravu, v zmluve ostanú.
                    final int zone = i;
                    for (int cell : scan(level, z, false)) if (!b.broken(p, zone, cell)) z.exclude(cell);
                }
                f.last = level.getGameTime();
            }
        }
    }

    /** Poistené bunky, kde už blok nie je: horiace sa rátajú ako zhorené len pri {@code fire}. */
    private static List<Integer> scan(ServerLevel level, Zone z, boolean fire) {
        List<Integer> gone = new ArrayList<>();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int i = 0; i < z.size(); i++) {
            if (!z.insured(i)) continue;
            q.set(z.cellX(i), z.cellY(i), z.cellZ(i));
            if (!level.isLoaded(q)) continue;
            BlockState s = level.getBlockState(q);
            if (s.isAir() || fire && s.is(BlockTags.FIRE)) gone.add(i);
        }
        return gone;
    }

    private static void fires(MinecraftServer server) {
        InsuranceBook b = FinanceService.state(server).insurance;
        FIRES.entrySet().removeIf(e -> {
            String[] t = e.getKey().split(":");
            Policy p = b.policy(Long.parseLong(t[0]));
            int zone = Integer.parseInt(t[1]);
            if (p == null || zone >= p.zones.size()) return true;
            Zone z = p.zones.get(zone);
            ServerLevel level = level(server, z.dim);
            if (level == null) return true;
            Fire f = e.getValue();
            List<Integer> gone = scan(level, z, true);
            gone.removeIf(cell -> b.broken(p, zone, cell));
            if (!gone.isEmpty()) {
                if (f.cause == InsuranceBook.OWN || !p.covers(FinanceService.lastDay(server))) {
                    gone.forEach(z::exclude);
                    FinanceService.dirty(server);
                    uncovered(server, p, f.cause == InsuranceBook.OWN);
                } else {
                    damage(level, p, zone, f.cause, f.culprit, gone);
                }
            }
            if (level.getGameTime() - f.last <= QUIET_TICKS) return false;
            if (!burns(level, z)) return true;
            f.last = level.getGameTime();
            return false;
        });
    }

    /** Horí ešte v časti alebo tesne pri nej? Večný oheň (kozub na netheracku) sa neráta. */
    private static boolean burns(ServerLevel level, Zone z) {
        for (BlockPos q : BlockPos.betweenClosed(z.x - 1, z.y - 1, z.z - 1, z.x + z.sx, z.y + z.sy, z.z + z.sz)) {
            if (level.isLoaded(q) && level.getBlockState(q).is(Blocks.FIRE) && !level.getBlockState(q.below()).is(level.dimensionType().infiniburn())) return true;
        }
        return false;
    }

    /** Majiteľ sa hneď dozvie, že za túto škodu poisťovňa neplatí a prečo. */
    private static void uncovered(MinecraftServer server, Policy p, boolean own) {
        if (server.getPlayerList().getPlayer(UUID.fromString(p.owner)) instanceof ServerPlayer sp) {
            sp.sendSystemMessage(Component.translatable("realms_economy.finance.claim.uncovered." + (own ? "own" : "early")));
        }
    }

    // ---------------------------------------------------------------- oprava

    private static void repairs(MinecraftServer server) {
        FinanceState f = FinanceService.state(server);
        for (Claim k : f.insurance.claims) {
            if (k.status != InsuranceBook.REPAIRING) continue;
            Policy p = f.insurance.policy(k.policy);
            if (p == null) continue;
            Zone z = p.zones.get(k.zone);
            ServerLevel level = level(server, z.dim);
            // Kým horí, stavbári počkajú: opravené by zhorelo znova.
            if (level != null && !FIRES.containsKey(p.id + ":" + k.zone)) repair(level, f, z, k);
        }
    }

    /** Jeden blok za krok, zdola hore; kde medzitým niečo stojí, to miesto stavbári nechajú tak. */
    private static void repair(ServerLevel level, FinanceState f, Zone z, Claim k) {
        while (k.repaired < k.cells.size()) {
            int cell = k.cells.get(k.repaired);
            BlockPos pos = new BlockPos(z.cellX(cell), z.cellY(cell), z.cellZ(cell));
            if (!level.isLoaded(pos)) return;
            if (k.repaired == 0) buildingSite(level, z, k);
            BlockState now = level.getBlockState(pos);
            BlockState back = z.insured(cell) ? parse(z.stateOf(cell)) : null;
            if (back == null || !now.canBeReplaced() && !now.is(BlockTags.FIRE)) {
                if (back != null && !same(now, z.stateOf(cell))) z.exclude(cell);
                k.repaired++;
                continue;
            }
            if (!level.getEntitiesOfClass(Player.class, new AABB(pos)).isEmpty()) return; // hráč v ceste: počkajú
            level.setBlock(pos, back, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            SoundType sound = back.getSoundType(level, pos, null);
            level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, 0.7F, sound.getPitch() * 0.8F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, back), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.05);
            k.repaired++;
            FinanceSavedData.get(level.getServer()).setDirty();
            return;
        }
        k.status = InsuranceBook.REPAIRED;
        for (int cell : k.cells) { // až hotová stena upozorní susedov (ploty, sklá, voda)
            BlockPos pos = new BlockPos(z.cellX(cell), z.cellY(cell), z.cellZ(cell));
            if (level.isLoaded(pos)) level.updateNeighborsAt(pos, level.getBlockState(pos).getBlock());
        }
        f.cleanup.addAll(k.tape);
        k.tape.clear();
        dismiss(level, z);
        FinanceSavedData.get(level.getServer()).setDirty();
        Policy p = f.insurance.policy(k.policy);
        if (p != null && level.getServer().getPlayerList().getPlayer(UUID.fromString(p.owner)) instanceof ServerPlayer sp) {
            sp.sendSystemMessage(Component.translatable("realms_economy.finance.claim.done"));
        }
    }

    // ---------------------------------------------------------------- tik

    public static void tick(MinecraftServer server) {
        long time = server.overworld().getGameTime();
        if (time % REPAIR_TICKS == 0) repairs(server);
        if (time % 40 == 7 && !FIRES.isEmpty()) fires(server);
        if (time % 10 == 3) overlays(server);
        if (time % 100 == 11) {
            letters(server);
            cleanup(server);
        }
    }

    /** Hráč so zápisníkom v ruke vidí na stavbe časti domu, riziká s prirážkou a rozpísaný roh (len on). Posiela sa len zmena. */
    private static void overlays(MinecraftServer server) {
        OVERLAYS.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!p.getMainHandItem().is(FinanceContent.SURVEY_NOTEBOOK.get()) || !p.connection.hasChannel(SurveyOverlay.TYPE)) continue;
            SurveyOverlay.Data d = overlay(p);
            if (!GSON.toJson(d).equals(OVERLAYS.put(p.getUUID(), GSON.toJson(d)))) PacketDistributor.sendToPlayer(p, new SurveyOverlay(d));
        }
    }

    static SurveyOverlay.Data overlay(ServerPlayer p) {
        ServerLevel level = p.level();
        SurveyOverlay.Data d = new SurveyOverlay.Data();
        d.dim = dim(level);
        BlockPos corner = CORNERS.get(p.getUUID());
        if (corner != null) d.corner = new SurveyOverlay.Box(corner.getX(), corner.getY(), corner.getZ(), 1, 1, 1);
        InsuranceBook book = state(level).insurance;
        InsuranceBook.Terms t = book.insurer(InsuranceBook.CITY).terms;
        int index = 0;
        for (Zone z : book.drafts.getOrDefault(p.getUUID().toString(), List.of())) {
            index++;
            if (!z.dim.equals(d.dim) || !level.isLoaded(new BlockPos(z.x, z.y, z.z)) || !level.isLoaded(new BlockPos(z.x + z.sx, z.y, z.z + z.sz))) continue;
            d.marks.add(new SurveyOverlay.Mark(SurveyOverlay.PART, index, z.value, List.of(new SurveyOverlay.Box(z.x, z.y, z.z, z.sx, z.sy, z.sz))));
            Risks r = RISKS.computeIfAbsent(z, k -> { // po reštarte servera sa riziká nájdu znova
                Risks found = new Risks();
                read(level, z.x, z.y, z.z, z.sx, z.sy, z.sz, found);
                return found;
            });
            if (z.wood) mark(d, SurveyOverlay.WOOD, index, t.wood, boxes(r.wood, 40));
            if (z.dark) mark(d, SurveyOverlay.DARK, index, t.dark, room(level, z, r.dark));
            if (z.lava) mark(d, SurveyOverlay.LAVA, index, t.lava, boxes(r.lava, 12));
            if (z.water) mark(d, SurveyOverlay.WATER, index, -t.water, boxes(r.water, 12));
        }
        return d;
    }

    private static void mark(SurveyOverlay.Data d, int kind, int index, long pct, List<SurveyOverlay.Box> boxes) {
        if (!boxes.isEmpty()) d.marks.add(new SurveyOverlay.Mark(kind, index, pct, boxes));
    }

    /** Spojí bloky do čo najväčších kvádrov (najprv v z, potom v x, nakoniec vo výške); väčšie idú prvé. */
    static List<SurveyOverlay.Box> boxes(List<BlockPos> blocks, int limit) {
        Set<BlockPos> left = new java.util.TreeSet<>(blocks);
        List<SurveyOverlay.Box> out = new ArrayList<>();
        while (!left.isEmpty()) {
            BlockPos o = left.iterator().next();
            int sx = 1, sy = 1, sz = 1;
            while (left.contains(o.offset(0, 0, sz))) sz++;
            while (has(left, o.offset(sx, 0, 0), 1, 1, sz)) sx++;
            while (has(left, o.offset(0, sy, 0), sx, 1, sz)) sy++;
            for (BlockPos q : BlockPos.betweenClosed(o, o.offset(sx - 1, sy - 1, sz - 1))) left.remove(q);
            out.add(new SurveyOverlay.Box(o.getX(), o.getY(), o.getZ(), sx, sy, sz));
        }
        out.sort(java.util.Comparator.comparingInt((SurveyOverlay.Box b) -> b.sx() * b.sy() * b.sz()).reversed());
        return out.size() > limit ? List.copyOf(out.subList(0, limit)) : out;
    }

    private static boolean has(Set<BlockPos> set, BlockPos o, int sx, int sy, int sz) {
        for (BlockPos q : BlockPos.betweenClosed(o, o.offset(sx - 1, sy - 1, sz - 1))) if (!set.contains(q)) return false;
        return true;
    }

    /** Tma sa meria na podlahe; rám ukáže celý tmavý priestor toho poschodia, kde je jej najviac. */
    private static List<SurveyOverlay.Box> room(ServerLevel level, Zone z, List<BlockPos> dark) {
        Map<Integer, Integer> floors = new HashMap<>();
        for (BlockPos q : dark) floors.merge(q.getY(), 1, Integer::sum);
        if (floors.isEmpty()) return List.of();
        int y = floors.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
        int x0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (BlockPos q : dark) {
            if (q.getY() != y) continue;
            x0 = Math.min(x0, q.getX());
            x1 = Math.max(x1, q.getX());
            z0 = Math.min(z0, q.getZ());
            z1 = Math.max(z1, q.getZ());
        }
        SurveyOverlay.Box b = new SurveyOverlay.Box(x0, y, z0, x1 - x0 + 1, 1, z1 - z0 + 1);
        int h = 1;
        while (h < 5 && y + h < z.y + z.sy && open(level, b, h)) h++;
        return List.of(new SurveyOverlay.Box(x0, y, z0, b.sx(), h, b.sz()));
    }

    private static boolean open(ServerLevel level, SurveyOverlay.Box b, int h) {
        int air = 0;
        for (BlockPos q : BlockPos.betweenClosed(b.x(), b.y() + h, b.z(), b.x() + b.sx() - 1, b.y() + h, b.z() + b.sz() - 1)) if (level.getBlockState(q).isAir()) air++;
        return air * 2 > b.sx() * b.sz();
    }

    /** Doručí upomienky hráčom, ktorí sú na serveri: list do inventára a na dom pri mieste oživenia. */
    private static void letters(MinecraftServer server) {
        CreditBook b = FinanceService.state(server).credit;
        if (b.letters.isEmpty()) return;
        b.letters.removeIf(l -> l.owner().length() != 36); // dlžník nie je hráč (magnát)
        for (CreditBook.Letter l : List.copyOf(b.letters)) {
            if (!(server.getPlayerList().getPlayer(UUID.fromString(l.owner())) instanceof ServerPlayer p)) continue;
            b.letters.remove(l);
            int level = Math.max(1, Math.min(3, l.level()));
            for (var old : FinanceContent.REMINDERS) p.getInventory().clearOrCountMatchingItems(s -> s.is(old.get()), 1, p.inventoryMenu.getCraftSlots());
            p.getInventory().placeItemBackInInventory(new ItemStack(FinanceContent.REMINDERS.get(level - 1).get()));
            p.sendSystemMessage(Component.translatable("realms_economy.finance.letter.new", level, CompanyService.money(l.owed())));
            String old = b.posted.remove(l.loan());
            if (old != null) FinanceService.state(server).cleanup.add(old);
            cleanup(server);
            String at = post(server, p, level);
            if (at != null) b.posted.put(l.loan(), at);
            FinanceSavedData.get(server).setDirty();
        }
    }

    /** Miesto na stene vedľa dverí najbližších k miestu oživenia, z vonkajšej (svetlejšej) strany. */
    private static @Nullable String post(MinecraftServer server, ServerPlayer p, int seals) {
        ServerPlayer.RespawnConfig home = p.getRespawnConfig();
        if (home == null) return null;
        ServerLevel level = server.getLevel(home.respawnData().globalPos().dimension());
        BlockPos bed = home.respawnData().globalPos().pos();
        if (level == null || !level.isLoaded(bed)) return null;
        for (BlockPos q : BlockPos.withinManhattan(bed, 12, 4, 12)) {
            if (!level.isLoaded(q) || !(level.getBlockState(q).getBlock() instanceof DoorBlock)) continue;
            Direction facing = level.getBlockState(q).getValue(DoorBlock.FACING);
            BlockPos eye = level.getBlockState(q.below()).getBlock() instanceof DoorBlock ? q : q.above();
            for (Direction out : level.getBrightness(LightLayer.SKY, eye.relative(facing)) >= level.getBrightness(LightLayer.SKY, eye.relative(facing.getOpposite()))
                    ? new Direction[]{facing, facing.getOpposite()} : new Direction[]{facing.getOpposite(), facing}) {
                for (Direction side : new Direction[]{out.getClockWise(), out.getCounterClockWise()}) {
                    BlockPos wall = eye.relative(side);
                    BlockPos spot = wall.relative(out);
                    BlockState letter = FinanceContent.REMINDER_LETTER.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, out).setValue(FinanceWallBlock.Letter.LEVEL, seals);
                    if (!level.getBlockState(spot).isAir() || !letter.canSurvive(level, spot)) continue;
                    level.setBlock(spot, letter, Block.UPDATE_ALL);
                    return pack(level, spot);
                }
            }
        }
        return null;
    }

    public static String letterOwner(ServerLevel level, BlockPos pos) {
        CreditBook b = state(level).credit;
        String at = pack(level, pos);
        for (Map.Entry<Long, String> e : b.posted.entrySet()) {
            Loan l = b.loan(e.getKey());
            if (e.getValue().equals(at) && l != null) return l.owner;
        }
        return "";
    }

    /** Listy splatených dlhov a páska po oprave zmiznú, keď je ich miesto načítané. */
    private static void cleanup(MinecraftServer server) {
        FinanceState f = FinanceService.state(server);
        f.credit.posted.entrySet().removeIf(e -> {
            Loan l = f.credit.loan(e.getKey());
            if (l != null && l.open() && l.owed() > 0) return false;
            f.cleanup.add(e.getValue());
            return true;
        });
        if (f.cleanup.isEmpty()) return;
        boolean changed = f.cleanup.removeIf(s -> {
            ServerLevel level = levelOf(server, s);
            BlockPos pos = unpack(s);
            if (level == null) return true;
            if (!level.isLoaded(pos)) return false;
            BlockState b = level.getBlockState(pos);
            if (b.is(FinanceContent.HAZARD_TAPE.get())) { // škoda vyplatená alebo zmluva zrušená: likvidátor odíde s páskou
                for (Villager v : level.getEntitiesOfClass(Villager.class, new AABB(pos).inflate(12), v -> v.entityTags().contains(BUILDER))) v.discard();
            }
            if (b.is(FinanceContent.HAZARD_TAPE.get()) || b.is(FinanceContent.REPAIR_PROP.get()) || b.is(FinanceContent.REMINDER_LETTER.get())) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            return true;
        });
        if (changed) FinanceSavedData.get(server).setDirty();
    }

    // ---------------------------------------------------------------- živé bloky

    /** Zmluva domu, na ktorom značka visí (značka je na stene, teda najviac blok od poistenej časti). */
    private static @Nullable Policy policyAt(ServerLevel level, BlockPos pos) {
        String dim = dim(level);
        for (Policy p : state(level).insurance.policies) {
            for (Zone z : p.zones) {
                if (z.dim.equals(dim) && pos.getX() >= z.x - 1 && pos.getX() <= z.x + z.sx && pos.getY() >= z.y - 1 && pos.getY() <= z.y + z.sy && pos.getZ() >= z.z - 1 && pos.getZ() <= z.z + z.sz) return p;
            }
        }
        return null;
    }

    private static int plaqueState(ServerLevel level, BlockPos pos) {
        Policy p = policyAt(level, pos);
        if (p == null || p.unpaidSince >= 0) return 2;
        return state(level).insurance.claimsOf(p.id).stream().anyMatch(k -> k.status == InsuranceBook.NEW || k.status == InsuranceBook.REPAIRING) ? 1 : 0;
    }

    public static Component plaqueText(ServerLevel level, BlockPos pos) {
        Policy p = policyAt(level, pos);
        if (p == null) return Component.translatable("realms_economy.plaque.none");
        String insurer = EconomyService.state(level.getServer()).companies().company(p.insurer).map(Company::name).orElse("");
        Component name = insurer.isEmpty() ? Component.translatable("realms_economy.insurance.city") : Component.literal(insurer);
        return Component.translatable("realms_economy.plaque." + plaqueState(level, pos), name, CompanyService.money(p.value()));
    }

    /** Text tabule príchodov: najbližšie zásielky všetkých hráčov (JSON pre {@code TradeBoardRenderer}). */
    public static final class BoardData {
        public record Row(String good, long units, int city, boolean export, long days) {
        }

        public List<Row> rows = new ArrayList<>();
        public List<Integer> storms = new ArrayList<>();

        public static BoardData parse(String json) {
            BoardData d = json.isEmpty() ? null : GSON.fromJson(json, BoardData.class);
            return d == null ? new BoardData() : d;
        }
    }

    public static void refresh(ServerLevel level, BlockPos pos, FinanceBlockEntity be) {
        BlockState s = level.getBlockState(pos);
        FinanceState f = state(level);
        if (s.getBlock() instanceof FinanceWallBlock.Plaque) {
            int now = plaqueState(level, pos);
            if (s.getValue(FinanceWallBlock.Plaque.STATE) != now) level.setBlock(pos, s.setValue(FinanceWallBlock.Plaque.STATE, now), Block.UPDATE_CLIENTS);
        } else if (s.getBlock() instanceof FinancePanel.TradeBoard) {
            BoardData d = new BoardData();
            long day = Math.max(f.lastDay, 0);
            f.trade.shipments.stream().filter(x -> x.status == TradeBook.TRAVELLING).sorted(java.util.Comparator.comparingLong(x -> x.arrives)).limit(6)
                    .forEach(x -> d.rows.add(new BoardData.Row(x.good, x.units, x.city, x.export, Math.max(0, x.arrives - day))));
            for (TradeBook.City city : TradeBook.City.values()) if (f.trade.storm(city)) d.storms.add(city.ordinal());
            be.setText(GSON.toJson(d));
        } else if (s.getBlock() instanceof FinancePanel.Cart cart) {
            boolean home = f.trade.travelling(be.owner()).isEmpty();
            if (s.getValue(FinancePanel.HOME) != home) {
                BlockPos origin = FinancePanel.originOf(pos, s);
                for (int part = 0; part < cart.parts(); part++) {
                    BlockPos q = cart.pos(origin, s.getValue(HorizontalDirectionalBlock.FACING), part);
                    BlockState x = level.getBlockState(q);
                    if (x.is(cart)) level.setBlock(q, x.setValue(FinancePanel.HOME, home), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
        } else if (s.getBlock() instanceof FinancePanel.Tree tree) {
            int[] leaves = leaves(level, f, be.owner());
            be.setText(GSON.toJson(daughters(level, f, be.owner())));
            BlockPos origin = FinancePanel.originOf(pos, s);
            for (int i = 0; i < FinancePanel.BRANCHES.length; i++) {
                BlockPos q = tree.pos(origin, s.getValue(HorizontalDirectionalBlock.FACING), FinancePanel.BRANCHES[i]);
                BlockState x = level.getBlockState(q);
                if (x.is(tree) && x.getValue(FinancePanel.LEAF) != leaves[i]) level.setBlock(q, x.setValue(FinancePanel.LEAF, leaves[i]), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    /** Mená dcér na erboch stromu v poradí konárov (NPC firma má kľúč prekladu). */
    private static List<String> daughters(ServerLevel level, FinanceState f, String owner) {
        Finance.Ctx c = FinanceService.ctx(level.getServer());
        for (Company h : c.companies().ownedBy(OwnerKind.PLAYER, owner)) {
            if (!h.active() || h.type() != CompanyType.HOLDING || !f.holding.groups.containsKey(h.id())) continue;
            return f.holding.groups.get(h.id()).daughters.keySet().stream().limit(FinancePanel.BRANCHES.length).map(id -> HoldingBook.name(c, id)).toList();
        }
        return List.of();
    }

    private static int[] leaves(ServerLevel level, FinanceState f, String owner) {
        int[] out = new int[FinancePanel.BRANCHES.length];
        Finance.Ctx c = FinanceService.ctx(level.getServer());
        for (Company h : c.companies().ownedBy(OwnerKind.PLAYER, owner)) {
            if (!h.active() || h.type() != CompanyType.HOLDING || !f.holding.groups.containsKey(h.id())) continue;
            int i = 0;
            for (Map.Entry<String, HoldingBook.Daughter> e : f.holding.groups.get(h.id()).daughters.entrySet()) {
                if (i >= out.length) break;
                out[i++] = c.ledger().balance(HoldingBook.account(c, e.getKey())) <= 0 ? 3 : e.getValue().lastProfit < 0 ? 2 : 1;
            }
            break;
        }
        return out;
    }

    private static void tell(ServerPlayer p, Component text) { p.sendSystemMessage(text, true); }
}
