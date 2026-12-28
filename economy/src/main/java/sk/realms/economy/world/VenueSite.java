package sk.realms.economy.world;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.content.BankLinkBlockEntity;
import sk.realms.economy.content.CapitalBlockEntity;
import sk.realms.economy.content.FinanceBlockEntity;
import sk.realms.economy.content.VenueContent;
import sk.realms.economy.content.VenueOrder;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyRefusal;
import sk.realms.economy.core.company.CompanyRegistry;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.npc.NpcBank;

/**
 * Budova podniku, ktorú si hráč vyberie v registri firiem: objednávka, kontrola pozemku, stavba po kúskoch zdola nahor, napojenie
 * pobočiek a bankomatov na firmu, zamestnanci a tabuľa s menom. Platí firma, raz, v okamihu objednania.
 */
public final class VenueSite {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** Pás okolo pozemku, kde sa svah dorovná k stavbe; cudzie stavby v ňom ostanú. */
    private static final int RING = 3;
    /** Najväčšie prevýšenie, ktoré stavbári ešte zarovnajú. */
    public static final int MAX_SLOPE = 8;
    /** Stavba trvá asi pol minúty, nech je akokoľvek veľká. */
    private static final int TICKS = 600, COLUMNS_PER_TICK = 48;
    public static final int GOLD = 0xF2C84B;
    public static final String TAG = "realms_venue";

    private VenueSite() {
    }

    // ---------------------------------------------------------------- objednávka

    /** Stavby, ktoré si firma tohto typu môže dať postaviť. */
    public static List<VenuePlan.Info> offers(CompanyType type) { return VenuePlan.of(type.name().toLowerCase(java.util.Locale.ROOT)); }

    private static EconomyService.Outcome refused(CompanyRefusal r) { return new EconomyService.Outcome(false, r.translationKey(), 0, 0); }

    private static EconomyService.Outcome said(boolean ok, String key, long amount) { return new EconomyService.Outcome(ok, "realms_economy.venue.msg." + key, amount, 0); }

    /** Prečo si firma túto stavbu nemôže dať postaviť; {@code null} = môže. */
    private static EconomyService.@Nullable Outcome refusal(ServerPlayer p, @Nullable Company c, VenuePlan.@Nullable Info info) {
        if (c == null) return refused(CompanyRefusal.NOT_OWNER);
        if (!c.active()) return refused(CompanyRefusal.NOT_ACTIVE);
        if (info == null || !offers(c.type()).contains(info)) return said(false, "wrong_kind", 0);
        EconomyState state = EconomyService.state(p.level().getServer());
        long balance = state.ledger().balance(c.accountId());
        if (balance < info.price()) return said(false, "company_funds", info.price());
        long floor = state.companies().withdrawFloor(c);
        if (floor > 0 && balance - info.price() < floor) return said(false, "bank_minimum", info.price() + floor - balance);
        return null;
    }

    /** Vydá stavebný plán (predmet). Nestojí nič; starý plán tej istej firmy sa vymení. */
    public static EconomyService.Outcome givePlan(ServerPlayer p, String companyId, String venue) {
        Company c = CompanyService.owned(p, companyId).orElse(null);
        VenuePlan.Info info = VenuePlan.info(venue);
        EconomyService.Outcome no = refusal(p, c, info);
        if (no != null) return no;
        hand(p, c.id(), c.name(), venue);
        return said(true, "plan_given", info.price());
    }

    private static void hand(ServerPlayer p, String builder, String name, String venue) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            VenueOrder o = p.getInventory().getItem(i).get(VenueContent.ORDER.get());
            if (o != null && o.company().equals(builder)) p.getInventory().setItem(i, ItemStack.EMPTY);
        }
        ItemStack stack = VenueContent.PLAN.get().getDefaultInstance();
        stack.set(VenueContent.ORDER.get(), new VenueOrder(builder, name, venue, java.util.Optional.empty(), Direction.SOUTH));
        if (!p.getInventory().add(stack)) p.drop(stack, false);
    }

    private static EconomyService.@Nullable Outcome refusal(ServerPlayer p, VenueSponsor by, String builder, VenuePlan.@Nullable Info info) {
        MinecraftServer server = p.level().getServer();
        String account = by.account(server, VenueSponsor.id(builder));
        if (account == null || !by.may(p, VenueSponsor.id(builder))) return said(false, "not_yours", 0);
        if (info == null || !VenuePlan.of(VenueSponsor.kind(builder)).contains(info)) return said(false, "wrong_kind", 0);
        return EconomyService.state(server).ledger().balance(account) < info.price() ? said(false, "sponsor_funds", info.price()) : null;
    }

    /** Stavebný plán pre stavebníka z iného modu ({@link VenueSponsor}); starý plán toho istého stavebníka sa vymení. */
    public static EconomyService.Outcome givePlan(ServerPlayer p, VenueSponsor by, String builder, String name, String venue) {
        VenuePlan.Info info = VenuePlan.info(venue);
        EconomyService.Outcome no = refusal(p, by, builder, info);
        if (no != null) return no;
        hand(p, builder, name, venue);
        return said(true, "plan_given", info.price());
    }

    /** Zaplatí a začne stavbu na pripnutom mieste. Všetko overuje znova, predmet je len želanie. */
    public static EconomyService.Outcome order(ServerPlayer p, VenueOrder o) {
        VenueSponsor by = VenueSponsor.of(o.company());
        Company c = by != null ? null : CompanyService.owned(p, o.company()).orElse(null);
        VenuePlan.Info info = VenuePlan.info(o.venue());
        EconomyService.Outcome no = by != null ? refusal(p, by, o.company(), info) : refusal(p, c, info);
        if (no != null) return no;
        if (o.pin().isEmpty() || !o.pin().get().closerThan(p.blockPosition(), 96)) return said(false, "far", 0);
        ServerLevel level = p.level();
        BlockPos origin = info.origin(o.pin().get(), o.facing());
        Component problem = by == null ? null : by.problem(level, VenueSponsor.id(o.company()), info.lot(origin, o.facing()));
        if (problem == null) problem = problem(level, info, origin, o.facing());
        if (problem != null) {
            p.sendSystemMessage(problem.copy().withStyle(ChatFormatting.RED));
            return said(false, "place", 0);
        }
        MinecraftServer server = level.getServer();
        String request = "venue:" + UUID.randomUUID();
        String from = by == null ? c.accountId() : by.account(server, VenueSponsor.id(o.company()));
        if (!EconomyService.state(server).ledger().transfer(TxType.CONSTRUCTION, from, by == null ? CompanyRegistry.cityAccountId(c.cityId()) : sk.realms.economy.core.CityMarket.TREASURY, info.price(), "venue:" + info.id(),
                request, EconomyService.day(server), EconomyService.time(server)).ok()) return said(false, by == null ? "company_funds" : "sponsor_funds", info.price());
        start(level, o.venue(), o.company(), by == null ? c.name() : o.companyName(), p.getUUID().toString(), origin, o.facing());
        return said(true, "ordered", info.price());
    }

    static VenueData.Site start(ServerLevel level, String venue, String company, String name, String owner, BlockPos origin, Direction facing) {
        VenueData d = VenueData.get(level.getServer());
        VenueData.Site s = new VenueData.Site(venue, company, name, owner, origin, facing, 0, false, false, GOLD, java.util.Optional.empty());
        d.sites.add(s);
        d.setDirty();
        return s;
    }

    /** Začne búrať naposledy postavenú stavbu firmy. Peniaze sa nevracajú. */
    public static EconomyService.Outcome raze(ServerPlayer p, String companyId) {
        VenueSponsor by = VenueSponsor.of(companyId);
        if (by != null ? !by.may(p, VenueSponsor.id(companyId)) : CompanyService.owned(p, companyId).isEmpty()) return refused(CompanyRefusal.NOT_OWNER);
        VenueData d = VenueData.get(p.level().getServer());
        List<VenueData.Site> mine = d.of(companyId);
        if (mine.isEmpty()) return said(false, "none", 0);
        VenueData.Site s = mine.getLast();
        if (!s.done) return said(false, "still_building", 0);
        raze(d, s);
        return said(true, "razing", 0);
    }

    static void raze(VenueData d, VenueData.Site s) {
        s.razing = true;
        s.done = false;
        s.progress = 0;
        d.setDirty();
    }

    // ---------------------------------------------------------------- voľná budova

    /** Podnik skončil: jeho budovy sa zbúrajú, alebo ostanú majiteľovi prázdne. */
    static void closed(ServerPlayer p, String company, boolean raze) {
        VenueData d = VenueData.get(p.level().getServer());
        // Rozostavaná budova bez podniku nemá pre koho stáť.
        for (VenueData.Site s : d.of(company)) if (raze || !s.done) raze(d, s);
        vacate(p.level().getServer(), company);
    }

    static void vacate(MinecraftServer server, String company) { VenueData.get(server).of(company).forEach(s -> vacate(server, s)); }

    /** Vyprázdni budovu: zhasne, ľudia odídu, na tabuli je Voľné a na pulte si môže otvoriť podnik ten, komu patrí (alebo ktokoľvek). */
    static void vacate(MinecraftServer server, VenueData.Site s) {
        s.company = "";
        s.name = Component.translatable("realms_economy.venue.vacant").getString();
        s.access.hours = VenueData.Access.NEVER;
        s.vacant = s.stale = true;
        VenueData.get(server).setDirty();
    }

    /** Nový podnik na pulte voľnej budovy ju celú prevezme. */
    static void moveIn(MinecraftServer server, Company co, String where) {
        VenueData.Site s = at(VenueData.get(server), CommerceService.posOf(where));
        if (s == null || !s.vacant || !s.owner.isEmpty() && !s.owner.equals(co.owner()) || !where.equals(CommerceService.key(server.overworld(), CommerceService.posOf(where)))) return;
        s.company = co.id();
        s.name = co.name();
        s.owner = co.ownerKind() == sk.realms.economy.core.company.OwnerKind.PLAYER ? co.owner() : "";
        s.access.hours = VenueData.Access.DAY;
        s.vacant = false;
        s.stale = true;
        VenueData.get(server).setDirty();
    }

    /** Stojí pri tomto mieste (aj na chodníku pred vchodom) voľná budova? */
    static boolean vacantAt(ServerLevel level, BlockPos p) {
        for (VenueData.Site s : VenueData.get(level.getServer()).sites) if (s.vacant && s.done && s.lot().inflatedBy(4).isInside(p)) return true;
        return false;
    }

    /** Pult v budove, na ktorom sa otvára podnik; {@code null} = nemá ho. */
    public static @Nullable BlockPos counter(ServerLevel level, VenueData.Site s) {
        VenuePlan plan = VenuePlan.get(s.venue);
        for (int i = 0; i < plan.pos.length; i++) {
            BlockPos p = s.origin.offset(plan.pos[i].rotate(VenuePlan.turn(s.facing)));
            if (level.getBlockState(p).getBlock() instanceof sk.realms.economy.content.CommercePanel.Counter) return sk.realms.economy.content.PanelBlock.originOf(p, level.getBlockState(p));
        }
        return null;
    }

    /** Prepíše meno na tabuli; volá sa, až keď je budova načítaná. */
    static void resign(ServerLevel level, VenueData.Site s) {
        entities(level, s).stream().filter(e -> e instanceof Display.TextDisplay).forEach(Entity::discard);
        boards(level, s, VenuePlan.get(s.venue));
        s.stale = false;
        VenueData.get(level.getServer()).setDirty();
    }

    /** Ponúka sa ešte táto budova? Domy bývalej poisťovne ostali len kvôli starým svetom. */
    static boolean offered(VenuePlan.Info i) { return java.util.Arrays.stream(i.kind().split(",")).anyMatch(k -> sk.realms.economy.core.company.CompanyRules.OPENABLE.stream().anyMatch(t -> t.name().equalsIgnoreCase(k))); }

    // ---------------------------------------------------------------- pozemok

    /** Čo bráni stavbe na tomto mieste; {@code null} = nič. Beží aj na klientovi pre farbu obrysu (tam bez zoznamu stavieb). */
    public static @Nullable Component problem(Level level, VenuePlan.Info info, BlockPos origin, Direction facing) {
        if (level.dimension() != Level.OVERWORLD) return why("dimension");
        if (origin.getY() + Math.min(info.low(), -4) < level.getMinY() || origin.getY() + info.top() + 2 > level.getMaxY()) return why("height");
        BoundingBox lot = info.lot(origin, facing);
        if (!loaded(level, lot, 0)) return why("unloaded");
        if (level instanceof ServerLevel sl) {
            for (VenueData.Site s : VenueData.get(sl.getServer()).sites) {
                BoundingBox b = s.lot();
                if (b.maxX() >= lot.minX() && b.minX() <= lot.maxX() && b.maxZ() >= lot.minZ() && b.minZ() <= lot.maxZ()) return why("occupied");
            }
        }
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int x = lot.minX(); x <= lot.maxX(); x++) {
            for (int z = lot.minZ(); z <= lot.maxZ(); z++) {
                if (CentralBankSite.owns(level, q.set(x, origin.getY(), z))) return why("central");
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), y = top;
                for (; y >= level.getMinY(); y--) {
                    BlockState s = level.getBlockState(q.set(x, y, z));
                    if (built(s)) return why("built", s.getBlock().getName(), x, y, z);
                    if (!s.getFluidState().isEmpty()) return why("water");
                    if (CentralBankSite.solid(s)) break;
                }
                if (Math.abs(y + 1 - origin.getY()) > MAX_SLOPE) return why("slope", MAX_SLOPE);
            }
        }
        return null;
    }

    private static Component why(String key, Object... args) { return Component.translatable("realms_economy.venue.no." + key, args); }

    /** Ľudská práca: rovnaké znaky ako pri centrálnej banke a všetky bloky modov. */
    private static boolean built(BlockState s) {
        return CentralBankSite.built(s) || !s.isAir() && !BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("minecraft") || s.is(BlockTags.CONCRETE_POWDER);
    }

    static boolean loaded(Level level, BoundingBox lot, int margin) {
        for (int x = SectionPos.blockToSectionCoord(lot.minX() - margin); x <= SectionPos.blockToSectionCoord(lot.maxX() + margin); x++) {
            for (int z = SectionPos.blockToSectionCoord(lot.minZ() - margin); z <= SectionPos.blockToSectionCoord(lot.maxZ() + margin); z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) return false;
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- stavba

    /** Každý tik; hotové stavby nestoja nič, len prechod zoznamom. */
    static void tick(MinecraftServer server) {
        VenueData d = VenueData.get(server);
        if (d.sites.isEmpty()) return;
        ServerLevel level = server.overworld();
        for (int i = d.sites.size() - 1; i >= 0; i--) {
            VenueData.Site s = d.sites.get(i);
            if (s.done || !loaded(level, s.lot(), RING)) continue;
            step(level, d, s);
        }
    }

    private static int width(BoundingBox lot) { return lot.maxX() - lot.minX() + 1 + 2 * RING; }

    private static void step(ServerLevel level, VenueData d, VenueData.Site s) {
        VenuePlan plan = VenuePlan.get(s.venue);
        Rotation turn = VenuePlan.turn(s.facing);
        BoundingBox lot = s.lot();
        int perTick = Math.max(4, plan.pos.length / TICKS);
        d.setDirty();
        if (s.razing) {
            if (s.progress == 0) {
                entities(level, s).forEach(Entity::discard);
                VenueLife.forget(s);
                FittingService.razed(level, s);
            }
            int to = Math.min(plan.pos.length, s.progress + perTick * 2);
            for (; s.progress < to; s.progress++) {
                int i = plan.pos.length - 1 - s.progress;
                clear(level, s.origin.offset(plan.pos[i].rotate(turn)), plan.state[i], plan.pos[i].getY());
            }
            if (s.progress == plan.pos.length) {
                d.sites.remove(s);
                // Pod záhonmi a dlažbou tráva medzitým zahynula.
                for (BlockPos q : BlockPos.betweenClosed(lot.minX(), s.origin.getY() - 1, lot.minZ(), lot.maxX(), s.origin.getY() - 1, lot.maxZ())) {
                    if (level.getBlockState(q).is(Blocks.DIRT) && level.getBlockState(q.above()).isAir()) level.setBlock(q, Blocks.GRASS_BLOCK.defaultBlockState(), FLAGS);
                }
                tell(level, s, "razed");
            }
            return;
        }
        clearPlayers(level, s, lot);
        int columns = width(lot) * (lot.maxZ() - lot.minZ() + 1 + 2 * RING);
        if (s.progress < columns) {
            int to = Math.min(columns, s.progress + COLUMNS_PER_TICK);
            for (; s.progress < to; s.progress++) ground(level, s.origin.getY() - 1, lot, lot.minX() - RING + s.progress % width(lot), lot.minZ() - RING + s.progress / width(lot));
            return;
        }
        int to = Math.min(columns + plan.pos.length, s.progress + perTick);
        for (; s.progress < to; s.progress++) {
            int i = s.progress - columns;
            CentralBankSite.place(level, s.origin.offset(plan.pos[i].rotate(turn)), GuestFurniture.pick(plan.state[i]).rotate(turn));
        }
        if (s.progress == columns + plan.pos.length) finish(level, s, plan, turn);
    }

    private static void finish(ServerLevel level, VenueData.Site s, VenuePlan plan, Rotation turn) {
        NpcBank bank = bank(level.getServer(), s.company);
        ServerPlayer owner = s.owner.isEmpty() ? null : level.getServer().getPlayerList().getPlayer(UUID.fromString(s.owner));
        for (int i = 0; i < plan.pos.length; i++) {
            BlockPos p = s.origin.offset(plan.pos[i].rotate(turn));
            if (VenuePlan.shaped(plan.state[i])) CentralBankSite.place(level, p, Block.updateFromNeighbourShapes(level.getBlockState(p), level, p));
            if (plan.state[i].getBlock() instanceof sk.realms.economy.content.CommercePanel.Counter && !s.company.isEmpty()
                    && sk.realms.economy.content.PanelBlock.originOf(p, level.getBlockState(p)).equals(p)) CommerceService.openShop(level, s.company, p);
            if (!plan.state[i].hasBlockEntity()) continue;
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof BankLinkBlockEntity link && bank != null) link.link(level, bank.id(), bank.displayName());
            else if (be instanceof FinanceBlockEntity f && !s.owner.isEmpty()) f.setOwner(s.owner);
            else if (be instanceof CapitalBlockEntity c && owner != null) CapitalService.placed(owner, level, c);
        }
        s.done = true;
        s.progress = 0;
        clerks(level, s, plan);
        boards(level, s, plan);
        VenueSponsor by = VenueSponsor.of(s.company);
        if (by != null) by.built(level, VenueSponsor.id(s.company), s);
        level.playSound(null, s.origin, net.minecraft.sounds.SoundEvents.BELL_BLOCK, net.minecraft.sounds.SoundSource.BLOCKS, 2F, 1F);
        tell(level, s, "ready");
        RealmsEconomy.LOGGER.info("Stavba podniku {} ({}) stojí na {}", s.venue, s.name, s.origin.toShortString());
    }

    private static @Nullable NpcBank bank(MinecraftServer server, String company) {
        for (NpcBank b : PlayerBankService.wire(server).playerBanks()) if (b.active() && b.companyId().equals(company)) return b;
        return null;
    }

    private static void tell(ServerLevel level, VenueData.Site s, String key) {
        ServerPlayer p = s.owner.isEmpty() ? null : level.getServer().getPlayerList().getPlayer(UUID.fromString(s.owner));
        if (p != null) p.sendSystemMessage(Component.translatable("realms_economy.venue." + key, Component.translatable(VenuePlan.info(s.venue).nameKey()), s.name).withStyle(ChatFormatting.GOLD));
    }

    /** Postaví všetko naraz (príkaz operátora, snímky a testy). */
    public static VenueData.Site buildNow(ServerLevel level, String venue, String company, String name, String owner, BlockPos origin, Direction facing) {
        VenueData.Site s = start(level, venue, company, name, owner, origin, facing);
        while (!s.done) step(level, VenueData.get(level.getServer()), s);
        return s;
    }

    /** Zbúra stavbu naraz (snímky a testy). */
    public static void razeNow(ServerLevel level, VenueData.Site s) {
        VenueData d = VenueData.get(level.getServer());
        s.razing = true;
        s.done = false;
        s.progress = 0;
        while (d.sites.contains(s)) step(level, d, s);
    }

    /** Odstráni blok stavby; čo tam hráč medzitým dal svoje, ostane. Obsah truhlíc a sudov vypadne. */
    private static void clear(ServerLevel level, BlockPos p, BlockState planned, int y) {
        BlockState now = level.getBlockState(p);
        // Vykopaný priestor pod stavbou (pivnice kasína) sa zasype, inak by v tráve ostala jama.
        if (planned.isAir() && !(y < 0 && now.isAir()) || now.getBlock() != planned.getBlock() && !GuestFurniture.replaced(planned, now)) return;
        FittingService.removed(level, p, now);
        if (level.getBlockEntity(p) instanceof Container c) Containers.dropContents(level, p, c);
        level.setBlock(p, y < -1 ? Blocks.DIRT.defaultBlockState() : y == -1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState(), FLAGS | Block.UPDATE_SUPPRESS_DROPS);
    }

    private static boolean neighbour(ServerLevel level, BoundingBox lot, int x, int z) {
        for (VenueData.Site o : VenueData.get(level.getServer()).sites) {
            BoundingBox b = o.done ? o.lot() : null;
            if (b != null && !b.equals(lot) && x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ()) return true;
        }
        return false;
    }

    /** Zarovná stĺpec: na pozemku presne na úroveň trávy, v páse okolo najviac o blok na blok vzdialenosti a nikdy nie cez cudziu stavbu. */
    private static void ground(ServerLevel level, int goal, BoundingBox lot, int x, int z) {
        int out = Math.max(Math.max(lot.minX() - x, x - lot.maxX()), Math.max(lot.minZ() - z, z - lot.maxZ()));
        // Okraj nesmie siahnuť na pozemok susedného podniku, inak by mu na živý plot navŕšil hlinu.
        if (out > 0 && neighbour(level, lot, x, z)) return;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos(x, 0, z);
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, y = top;
        for (; y > level.getMinY() && !CentralBankSite.solid(level.getBlockState(q.setY(y))); y--) if (out > 0 && (built(level.getBlockState(q)) || !level.getFluidState(q).isEmpty())) return;
        if (out > 0 && (built(level.getBlockState(q.setY(y))) || CentralBankSite.owns(level, q))) return;
        int to = out <= 0 ? goal : Math.max(goal - out, Math.min(goal + out, y));
        if (out > 0 && (to == y || Math.abs(y - goal) > MAX_SLOPE)) return;
        BlockState cover = level.getBlockState(q.setY(y));
        if (!cover.is(BlockTags.DIRT) && !cover.is(BlockTags.SAND) || cover.is(Blocks.DIRT)) cover = Blocks.GRASS_BLOCK.defaultBlockState();
        for (int k = Math.min(level.getMaxY(), out <= 0 ? Math.max(top, lot.maxY() + 1) : top); k > to; k--) CentralBankSite.place(level, q.setY(k), Blocks.AIR.defaultBlockState());
        for (int k = Math.min(y + 1, to); k < to; k++) CentralBankSite.place(level, q.setY(k), Blocks.DIRT.defaultBlockState());
        for (int k = to - 1; k >= to - 3; k--) if (!CentralBankSite.solid(level.getBlockState(q.setY(k)))) CentralBankSite.place(level, q, Blocks.DIRT.defaultBlockState());
        CentralBankSite.place(level, q.setY(to), out <= 0 ? Blocks.GRASS_BLOCK.defaultBlockState() : cover);
    }

    /** Kto stojí na stavenisku, ocitne sa pred ním, aby ho nezamurovalo. */
    private static void clearPlayers(ServerLevel level, VenueData.Site s, BoundingBox lot) {
        AABB in = AABB.of(lot).expandTowards(0, 3, 0).expandTowards(0, -MAX_SLOPE - 1, 0);
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || !in.contains(p.position())) continue;
            VenuePlan.Info info = VenuePlan.info(s.venue);
            BlockPos to = s.origin.offset(new BlockPos(0, 0, info.z1() + 2).rotate(VenuePlan.turn(s.facing)));
            p.teleportTo(to.getX() + .5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, to.getX(), to.getZ()), to.getZ() + .5);
        }
    }

    // ---------------------------------------------------------------- zamestnanci a tabuľa

    static List<Entity> entities(ServerLevel level, VenueData.Site s) {
        return new ArrayList<>(level.getEntitiesOfClass(Entity.class, AABB.of(s.whole()).inflate(1), e -> e.entityTags().contains(TAG)));
    }

    static void clerks(ServerLevel level, VenueData.Site s, VenuePlan plan) {
        for (VenuePlan.Clerk c : plan.clerks) {
            Villager v = sk.realms.economy.content.BuildingContent.STAFF.get().create(level, EntitySpawnReason.EVENT);
            if (v == null) continue;
            Vec3 at = VenuePlan.point(s.origin, s.facing, c.at());
            float yaw = c.yaw() + s.facing.toYRot();
            v.snapTo(at.x, at.y, at.z, yaw, 0);
            v.setYHeadRot(yaw);
            v.setYBodyRot(yaw);
            v.setNoAi(true);
            v.setSilent(true);
            v.setPersistenceRequired();
            v.addTag(TAG);
            v.setVillagerData(new VillagerData(v.getVillagerData().type(), BuiltInRegistries.VILLAGER_PROFESSION.get(Identifier.withDefaultNamespace(c.profession())).orElseThrow(), c.level()));
            v.setCustomName(Component.translatable("realms_economy.venue.clerk"));
            level.addFreshEntity(v);
        }
    }

    /** Meno firmy na hlavnej tabuli; veľkosť písma sa prispôsobí doske. */
    private static void boards(ServerLevel level, VenueData.Site s, VenuePlan plan) {
        for (VenuePlan.Board b : plan.boards) {
            Vec3 c = b.box().getCenter(), n = b.side().getUnitVec3();
            boolean alongX = b.side().getAxis() == Direction.Axis.Z;
            double w = alongX ? b.box().getXsize() : b.box().getZsize(), depth = alongX ? b.box().getZsize() : b.box().getXsize();
            Vec3 at = VenuePlan.point(s.origin, s.facing, c.add(n.scale(depth / 2 + .02)));
            // Riadok textu má 10 bodov po 1/40 bloku, písmeno v priemere 6 bodov.
            double scale = Math.min(b.box().getYsize() / .25 * .95, w * .94 / (Math.max(3, s.name.length()) * 6 / 40.0));
            Display.TextDisplay t = EntityType.TEXT_DISPLAY.create(level, EntitySpawnReason.EVENT);
            if (t == null) continue;
            CompoundTag tag = new CompoundTag();
            tag.put("text", ComponentSerialization.CODEC.encodeStart(level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), Component.literal(s.name).withColor(s.color)).getOrThrow());
            try {
                tag.merge(TagParser.parseCompoundFully("{background:0,line_width:1000,brightness:{sky:15,block:15},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,"
                        + (float) (-.125 * scale) + "f,0f],scale:[" + (float) scale + "f," + (float) scale + "f,1f]}}"));
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                throw new IllegalStateException(e);
            }
            t.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
            t.snapTo(at.x, at.y, at.z, b.side().toYRot() + s.facing.toYRot(), 0);
            t.addTag(TAG);
            level.addFreshEntity(t);
        }
    }

    /** Farbivo na hlavnej tabuli zmení farbu písma. */
    static boolean dye(ServerPlayer p, BlockPos at, ItemStack stack) {
        net.minecraft.world.item.DyeColor dye = stack.get(net.minecraft.core.component.DataComponents.DYE);
        VenueData d = VenueData.get(p.level().getServer());
        VenueData.Site s = dye == null ? null : at(d, at);
        if (s == null || !s.done || !s.owner.equals(p.getUUID().toString())) return false;
        VenuePlan plan = VenuePlan.get(s.venue);
        boolean near = plan.boards.stream().anyMatch(b -> VenuePlan.point(s.origin, s.facing, b.box().getCenter()).distanceTo(Vec3.atCenterOf(at)) < Math.max(b.box().getXsize(), b.box().getZsize()) / 2 + 1);
        if (!near || s.color == dye.getTextColor()) return false;
        s.color = dye.getTextColor();
        d.setDirty();
        resign(p.level(), s);
        if (!p.hasInfiniteMaterials()) stack.shrink(1);
        p.level().playSound(null, at, net.minecraft.sounds.SoundEvents.DYE_USE, net.minecraft.sounds.SoundSource.BLOCKS, 1F, 1F);
        return true;
    }

    static VenueData.@Nullable Site at(VenueData d, BlockPos p) {
        for (VenueData.Site s : d.sites) if (s.whole().inflatedBy(1).isInside(p)) return s;
        return null;
    }

    /** Klik na zamestnanca alebo jeho pult = klik na najbližší funkčný blok (pobočka, mapový stôl, kurzová tabuľa…). */
    static void serve(ServerPlayer p, BlockPos from) {
        VenueData.Site s = at(VenueData.get(p.level().getServer()), from);
        if (s != null && !VenueLife.open(p.level(), s) && !VenueAccess.may(p, s)) {
            p.sendOverlayMessage(Component.translatable("realms_economy.building.closed"));
            return;
        }
        // Povesť: v cudzom podniku hráča so zlým menom neobslúžia (docs/civilization/40).
        String me = sk.realms.economy.mind.Minds.guise(p).id();
        if (s != null && !s.company.isEmpty() && VenueSponsor.of(s.company) == null && CompanyService.companiesOf(p).stream().noneMatch(c -> c.id().equals(s.company)) && sk.realms.economy.mind.Minds.shunned(p.level().getServer(), me)) {
            p.sendOverlayMessage(sk.realms.economy.mind.Say.text(sk.realms.economy.mind.Say.one("refuse", p.level().getGameTime() / 40)));
            return;
        }
        BlockPos best = s == null ? null : functional(p, s, from);
        if (best == null) p.sendSystemMessage(Component.translatable("realms_economy.venue.clerk.hello"), true);
        else p.level().getBlockState(best).useWithoutItem(p.level(), p, new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(best), Direction.UP, best, false));
    }

    private static @Nullable BlockPos functional(ServerPlayer p, VenueData.Site s, BlockPos from) {
        var parts = VenuePlan.info(s.venue).parts().keySet();
        for (BlockPos q : BlockPos.withinManhattan(from, 6, 2, 6)) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(p.level().getBlockState(q).getBlock());
            if ((id.getNamespace().equals(RealmsEconomy.MODID) ? parts.contains(id.getPath()) : VenueSponsor.of(s.company) != null && !id.getNamespace().equals("minecraft")) && !id.getPath().equals("insurance_plaque") && p.isWithinBlockInteractionRange(q, 3.0)) return q.immutable();
        }
        return null;
    }
}
