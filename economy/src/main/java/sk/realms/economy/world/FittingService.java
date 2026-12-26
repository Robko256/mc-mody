package sk.realms.economy.world;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.config.CentralConfig;
import sk.realms.economy.content.BuildingContent;
import sk.realms.economy.content.CentralSeat;
import sk.realms.economy.content.Fittings;
import sk.realms.economy.content.PinLockBlock;
import sk.realms.economy.content.VaultDoorBlock;
import sk.realms.economy.content.VenueBlock;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.menu.BuildingMenu;
import sk.realms.economy.menu.FinanceMenu;
import sk.realms.economy.menu.PinMenu;
import sk.realms.economy.menu.StorageMenu;
import sk.realms.economy.net.CitySnapshot;

/** Čo robí nábytok v budovách po kliknutí a čo sa stane s jeho obsahom po rozbití. */
public final class FittingService {
    static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int LAMPS = 96, SAFE_PARTS = 24, ASK_TICKS = 160;
    /** Kto sa práve pýtal na cenu schránky: druhý klik ju prenajme. */
    private static final Map<UUID, Long> ASKED = new HashMap<>();

    /** Kto nedávno zadal PIN trezora: schránka si ho už nepýta. */
    private static final Map<UUID, Long> VAULT = new HashMap<>();
    private static final int VAULT_TICKS = 20 * 120;

    private FittingService() {
    }

    static void reset() {
        ASKED.clear();
        VAULT.clear();
    }

    static Component text(String key, Object... args) { return Component.translatable("realms_economy.fitting." + key, args); }

    private static void say(ServerPlayer p, String key, Object... args) { p.sendOverlayMessage(text(key, args)); }

    private static void sound(ServerLevel level, BlockPos pos, SoundEvent s) { level.playSound(null, pos, s, SoundSource.BLOCKS, .8F, 1F); }

    /** Suma s medzerou po tisícoch; mínus len pri dlhu. */
    private static String euro(long v) { return String.format(java.util.Locale.ROOT, "%,d", v).replace(',', ' ') + " €"; }

    static VenueData.@Nullable Site site(ServerLevel level, BlockPos pos) {
        VenueData.Site s = level == level.getServer().overworld() ? VenueSite.at(VenueData.get(level.getServer()), pos) : null;
        return s != null && s.done ? s : null;
    }

    public static void use(ServerPlayer p, BlockPos pos, BlockState state, Fittings.Kind kind) {
        if (p.isSpectator()) return;
        ServerLevel level = p.level();
        VenueData.Site site = site(level, pos);
        boolean staff = site == null || VenueAccess.may(p, site), boss = site != null && VenueAccess.manages(p, site);
        switch (kind) {
            case SEAT -> CentralSeat.sit(p, pos);
            case LAMP, FIRE -> {
                if (staff) toggle(level, pos, state, kind);
                else say(p, "lamp.no");
            }
            case SHELF -> {
                if (staff) storage(p, pos, kind, key(level, bottom(level, pos)), text("shelf"));
                else say(p, "shelf.no");
            }
            case SAFE -> safe(p, pos, site, boss);
            case BOXES -> box(p, pos, site, boss);
            case DESK -> {
                if (boss) BuildingMenu.open(p, site);
                else say(p, "desk." + p.getRandom().nextInt(3));
            }
            case WRITING, MEETING -> {
                if (boss && !site.company.isEmpty() && VenueSponsor.of(site.company) == null) HubService.open(p, HubService.Target.FIRM.ordinal(), site.company);
                else if (staff) HubService.open(p, HubService.Target.HUB.ordinal(), "");
                else say(p, "desk." + p.getRandom().nextInt(3));
            }
            case TABLE -> {
                sound(level, pos, SoundEvents.BOOK_PAGE_TURN);
                if (p.connection != null && p.connection.hasChannel(CitySnapshot.TYPE)) PacketDistributor.sendToPlayer(p, NpcService.snapshot(level.getServer()));
            }
            case TELLER, PRICES -> VenueSite.serve(p, pos);
            case GLOBE -> FinanceMenu.openAway(p, FinanceMenu.Kind.TRADE, "");
            case CLOCK -> {
                int m = VenueAccess.minute(level);
                String hours = site == null ? "" : site.access.hours == VenueData.Access.DAY ? ".day" : site.access.hours == VenueData.Access.ALWAYS ? ".always" : ".never";
                say(p, "clock" + hours, String.format("%d:%02d", m / 60, m % 60));
            }
            case GOLD -> {
                Company c = boss ? CompanyService.owned(p, site.company).orElse(null) : null;
                if (c != null) say(p, "gold.mine", euro(EconomyService.state(level.getServer()).ledger().balance(c.accountId())));
                else say(p, "gold");
            }
            case BELL -> {
                level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, .7F, 1.6F);
                say(p, site == null || VenueLife.greet(level, site, p) ? "bell" : "bell.empty");
            }
            case BUCKETS -> buckets(p, pos);
            case TELESCOPE -> telescope(p, pos);
        }
    }

    // ---------------------------------------------------------------- svetlo

    /** Prepne celý luster či kozub a neviditeľné svetlo pri ňom. */
    private static void toggle(ServerLevel level, BlockPos pos, BlockState state, Fittings.Kind kind) {
        boolean on = !state.getValue(VenueBlock.LIT);
        Set<BlockPos> all = cluster(level, pos, kind, LAMPS);
        for (BlockPos q : all) lit(level, q, on);
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 3, 3))) glow(level, q, on ? 12 : 0);
        sound(level, pos, kind == Fittings.Kind.LAMP ? SoundEvents.LEVER_CLICK : on ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.FIRE_EXTINGUISH);
    }

    static void lit(ServerLevel level, BlockPos pos, boolean on) {
        BlockState s = level.getBlockState(pos);
        if (s.hasProperty(VenueBlock.LIT) && s.getValue(VenueBlock.LIT) != on) level.setBlock(pos, s.setValue(VenueBlock.LIT, on), FLAGS);
    }

    static void glow(ServerLevel level, BlockPos pos, int light) {
        BlockState s = level.getBlockState(pos);
        if (s.is(Blocks.LIGHT) && (s.getValue(LightBlock.LEVEL) == 0) != (light == 0)) level.setBlock(pos, s.setValue(LightBlock.LEVEL, light), FLAGS);
    }

    private static Set<BlockPos> cluster(ServerLevel level, BlockPos from, Fittings.Kind kind, int max) {
        Set<BlockPos> out = new HashSet<>(Set.of(from.immutable()));
        ArrayDeque<BlockPos> todo = new ArrayDeque<>(out);
        while (!todo.isEmpty() && out.size() < max) {
            BlockPos q = todo.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = q.relative(d);
                if (Fittings.of(level.getBlockState(n)) == kind && out.add(n)) todo.add(n);
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- regál, sejf, schránky

    static String key(ServerLevel level, BlockPos pos) { return level.dimension().identifier() + "|" + pos.asLong(); }

    /** Regál je jeden stĺpec: obsah patrí najspodnejšiemu kusu. */
    private static BlockPos bottom(ServerLevel level, BlockPos pos) {
        while (Fittings.of(level.getBlockState(pos.below())) == Fittings.Kind.SHELF) pos = pos.below();
        return pos;
    }

    private static void storage(ServerPlayer p, BlockPos pos, Fittings.Kind kind, String key, Component title) {
        ServerLevel level = p.level();
        FittingData data = FittingData.get(level.getServer());
        BlockPos at = pos.immutable();
        SimpleContainer box = data.box(key);
        // Obsah zrušenej skrine už v zázname nie je, preto sa okno hneď zavrie a nič sa nezdvojí.
        StorageMenu.open(p, title, box, x -> x.level() == level && data.has(key) && data.box(key) == box && Fittings.of(level.getBlockState(at)) == kind && x.isWithinBlockInteractionRange(at, 4.0));
        sound(level, pos, kind == Fittings.Kind.SHELF ? SoundEvents.BARREL_OPEN : SoundEvents.IRON_DOOR_OPEN);
    }

    private static void safe(ServerPlayer p, BlockPos pos, VenueData.@Nullable Site site, boolean boss) {
        ServerLevel level = p.level();
        String key = key(level, cluster(level, pos, Fittings.Kind.SAFE, SAFE_PARTS).stream().min(BlockPos::compareTo).orElse(pos));
        FittingData data = FittingData.get(level.getServer());
        FittingData.Lock lock = data.lock(key);
        String me = p.getUUID().toString();
        if (lock.pin.isEmpty() && site != null && !boss) {
            say(p, "safe.no_pin");
            return;
        }
        String who = p.getGameProfile().name();
        BlockPos at = pos.immutable();
        if (!lock.pin.isEmpty() && VaultService.mine(p, lock) && p.isShiftKeyDown()) {
            VaultService.open(p, VaultService.SAFE, at, lock, () -> Fittings.of(level.getBlockState(at)) == Fittings.Kind.SAFE);
            return;
        }
        boolean set = lock.pin.isEmpty() || p.isShiftKeyDown() && boss;
        if (!set && VaultService.known(p, lock)) {
            VaultService.log(level, lock, "enter", who);
            storage(p, pos, Fittings.Kind.SAFE, key, text("safe"));
            return;
        }
        if (!set && !VaultService.hours(level, lock)) {
            say(p, "vault_door.time");
            VaultService.log(level, lock, "refused", who);
            return;
        }
        PinMenu.open(p, text(set ? "safe.set" : "safe"), set, pos.immutable(), () -> lock.wait(level), code -> {
            if (set) {
                lock.pin = code;
                lock.owner = me;
                data.setDirty();
            } else if (!code.equals(lock.pin)) {
                wrong(p, pos, lock, site);
                return false;
            }
            lock.tries = 0;
            if (!set) VaultService.log(level, lock, "pin", who);
            if (site != null && !set) VenueAccess.log(level.getServer(), site, "safe", who);
            storage(p, pos, Fittings.Kind.SAFE, key, text("safe"));
            return true;
        });
    }

    /** Zlý kód: zvuk, a po treťom pokuse alarm. */
    static void wrong(ServerPlayer p, BlockPos pos, FittingData.Lock lock, VenueData.@Nullable Site site) {
        ServerLevel level = p.level();
        sound(level, pos, SoundEvents.VILLAGER_NO);
        String who = p.getGameProfile().name();
        boolean third = lock.wrong(level);
        VaultService.log(level, lock, third ? "alarm" : "wrong", who);
        if (!third) return;
        if (site != null) {
            VenueAccess.alarm(level, site, pos, who);
            return;
        }
        VaultService.ring(level, pos, lock, "alarm", who);
    }

    /** Schránka klienta: prvý klik povie cenu, druhý ju prenajme. Poplatok dostane firma, ktorej budova patrí. */
    private static void box(ServerPlayer p, BlockPos pos, VenueData.@Nullable Site site, boolean boss) {
        ServerLevel level = p.level();
        MinecraftServer server = level.getServer();
        FittingData data = FittingData.get(server);
        if (site != null && !VenueLife.open(level, site) && !VenueAccess.may(p, site)) {
            p.sendOverlayMessage(Component.translatable("realms_economy.building.closed"));
            return;
        }
        String key = "box|" + (site == null ? "city" : site.origin.asLong()) + "|" + p.getUUID();
        if (!data.has(key)) {
            Company owner = site == null || site.company.isEmpty() ? null : EconomyService.state(server).companies().company(site.company).orElse(null);
            long fee = boss ? 0 : CentralConfig.boxFee();
            if (fee > 0 && ASKED.getOrDefault(p.getUUID(), 0L) < level.getGameTime()) {
                ASKED.put(p.getUUID(), level.getGameTime() + ASK_TICKS);
                say(p, "box.offer", euro(fee));
                return;
            }
            ASKED.remove(p.getUUID());
            if (fee > 0 && !EconomyService.state(server).ledger().transfer(TxType.FEE, EconomyService.account(p).id(), owner == null ? Ledger.TREASURY : owner.accountId(), fee, "deposit_box",
                    "deposit_box:" + key, EconomyService.day(server), EconomyService.time(server)).ok()) {
                p.sendOverlayMessage(Component.translatable("realms_economy.central.box.poor"));
                return;
            }
            data.box(key).setChanged();
        }
        storage(p, pos, Fittings.Kind.BOXES, key, text("box"));
    }

    /** Kus zmizol zo sveta: čo v ňom bolo, vypadne na jeho mieste. */
    public static void removed(ServerLevel level, BlockPos pos, BlockState was) {
        boolean lock = was.getBlock() instanceof PinLockBlock;
        Fittings.Kind kind = Fittings.of(was);
        if (!lock && kind != Fittings.Kind.SHELF && kind != Fittings.Kind.SAFE) return;
        FittingData data = FittingData.get(level.getServer());
        String key = key(level, pos);
        data.unlock(key);
        drop(level, pos, data.take(key));
    }

    /** Budova sa búra: schránky klientov vypadnú pred ňou. */
    static void razed(ServerLevel level, VenueData.Site s) {
        FittingData data = FittingData.get(level.getServer());
        VenuePlan.Info info = VenuePlan.info(s.venue);
        BlockPos front = s.origin.offset(new BlockPos(0, 0, info.z1() + 2).rotate(VenuePlan.turn(s.facing)));
        for (String key : data.keys("box|" + s.origin.asLong() + "|")) drop(level, front, data.take(key));
        data.unlock("door|" + s.origin.asLong());
    }

    private static void drop(ServerLevel level, BlockPos pos, @Nullable SimpleContainer c) {
        if (c == null) return;
        Containers.dropContents(level, pos, c);
        c.clearContent();
    }

    // ---------------------------------------------------------------- PIN zámok

    public static void lockPlaced(ServerPlayer p, BlockPos pos) {
        FittingData data = FittingData.get(p.level().getServer());
        data.lock(key(p.level(), pos)).owner = p.getUUID().toString();
        data.setDirty();
        say(p, "lock.placed");
    }

    public static void lock(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.level();
        FittingData data = FittingData.get(level.getServer());
        FittingData.Lock lock = data.lock(key(level, pos));
        boolean mine = lock.owner.isEmpty() || lock.owner.equals(p.getUUID().toString());
        if (lock.pin.isEmpty() && !mine) {
            say(p, "safe.no_pin");
            return;
        }
        boolean set = lock.pin.isEmpty() || mine && p.isShiftKeyDown();
        BlockPos at = pos.immutable();
        PinMenu.open(p, text(set ? "lock.set" : "lock"), set, at, () -> lock.wait(level), code -> {
            if (set) {
                lock.pin = code;
                lock.owner = p.getUUID().toString();
                data.setDirty();
                return true;
            }
            if (!code.equals(lock.pin)) {
                wrong(p, at, lock, null);
                return false;
            }
            lock.tries = 0;
            BuildingContent.PIN_LOCK.get().open(level, at);
            level.playSound(null, at, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, .6F, 1.5F);
            return true;
        });
    }

    /** Cudzí zámok ani sejf s kódom sa nedá len tak vybúrať. */
    static boolean locked(ServerPlayer p, BlockPos pos, BlockState s) {
        if (p.hasInfiniteMaterials()) return false;
        if (s.getBlock() instanceof VaultDoorBlock) {
            FittingData.Lock l = FittingData.get(p.level().getServer()).lock(key(p.level(), VaultDoorBlock.originOf(pos, s)));
            return !l.owner.isEmpty() && !VaultService.mine(p, l);
        }
        boolean safe = Fittings.of(s) == Fittings.Kind.SAFE;
        if (!safe && !(s.getBlock() instanceof PinLockBlock)) return false;
        ServerLevel level = p.level();
        BlockPos at = safe ? cluster(level, pos, Fittings.Kind.SAFE, SAFE_PARTS).stream().min(BlockPos::compareTo).orElse(pos) : pos;
        FittingData.Lock lock = FittingData.get(level.getServer()).lock(key(level, at));
        return !lock.pin.isEmpty() && !lock.owner.equals(p.getUUID().toString());
    }

    /**
     * Trezor centrálnej banky: každý hráč má vlastný PIN. Dvere si ho vypýtajú (prvý raz si ho hráč zvolí), schránka tiež, ak ho nezadal
     * v posledných dvoch minútach. Bez zvoleného PIN-u sa schránka otvára ako doteraz.
     */
    static void vault(ServerPlayer p, BlockPos pos, boolean door, Runnable then) {
        ServerLevel level = p.level();
        FittingData data = FittingData.get(level.getServer());
        FittingData.Lock lock = data.lock("vault|" + p.getUUID());
        if (p.isSpectator() || !door && (lock.pin.isEmpty() || VAULT.getOrDefault(p.getUUID(), 0L) > level.getGameTime())) {
            then.run();
            return;
        }
        boolean set = lock.pin.isEmpty();
        PinMenu.open(p, text(set ? "vault.set" : "vault"), set, pos.immutable(), () -> lock.wait(level), code -> {
            if (set) {
                lock.pin = code;
                data.setDirty();
            } else if (!code.equals(lock.pin)) {
                wrong(p, pos, lock, null);
                return false;
            }
            lock.tries = 0;
            VAULT.put(p.getUUID(), level.getGameTime() + VAULT_TICKS);
            then.run();
            return true;
        });
    }

    // ---------------------------------------------------------------- drobnosti

    /** Hasiace vedrá uhasia všetko, čo do dvanástich blokov horí. */
    private static void buckets(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.level();
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-12, -6, -12), pos.offset(12, 12, 12))) {
            if (level.getBlockState(q).getBlock() instanceof BaseFireBlock) {
                level.removeBlock(q, false);
                n++;
            }
        }
        if (p.isOnFire()) {
            p.clearFire();
            n++;
        }
        sound(level, pos, n > 0 ? SoundEvents.FIRE_EXTINGUISH : SoundEvents.BUCKET_FILL);
        say(p, n > 0 ? "buckets.out" : "buckets", n);
    }

    /** Ďalekohľad ukáže najbližšiu inú stavbu podniku alebo centrálnu banku. */
    private static void telescope(ServerPlayer p, BlockPos pos) {
        MinecraftServer server = p.level().getServer();
        String name = null;
        BlockPos best = null;
        for (VenueData.Site s : VenueData.get(server).sites) {
            if (s.lot().inflatedBy(1).isInside(pos) || best != null && s.origin.distSqr(pos) >= best.distSqr(pos)) continue;
            best = s.origin;
            name = s.name;
        }
        BlockPos cb = CentralBankData.get(server).origin();
        if (cb != null && (best == null || cb.distSqr(pos) < best.distSqr(pos))) {
            best = cb;
            name = null;
        }
        if (best == null) {
            say(p, "telescope.none");
            return;
        }
        Vec3 d = Vec3.atLowerCornerOf(best.subtract(pos));
        String side = Math.abs(d.x) > Math.abs(d.z) ? d.x > 0 ? "east" : "west" : d.z > 0 ? "south" : "north";
        say(p, "telescope", name == null ? text("telescope.cb") : name, (int) d.horizontalDistance(), text("side." + side));
    }
}
