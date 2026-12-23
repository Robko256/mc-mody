package sk.realms.civilization.menu;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.PacketDistributor;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.build.BuildOrder;
import sk.realms.civilization.build.BuildService;
import sk.realms.civilization.build.BuildSite;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Focus;
import sk.realms.civilization.core.FoodStore;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.Migration;
import sk.realms.civilization.core.Problem;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Stock;
import sk.realms.civilization.net.CivAction;
import sk.realms.civilization.net.CivSnapshot;
import sk.realms.civilization.world.CivSavedData;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.economy.menu.HideableInventory;

/**
 * Správa osady: jedna obrazovka pre radnicu, kroniku, rysovaciu dosku, sklad aj knihu domácností. Meniť osadu smie len
 * vlastník. Tovar sa vkladá a vyberá len pri sklade; predmety idú priamo medzi inventárom a evidenciou.
 */
public class CivMenu extends AbstractContainerMenu implements HideableInventory {
    private static final int REFRESH_TICKS = 20;
    /** Inventár na pravej strane knihy (zhodné s {@code Ui.INVENTORY_X/Y}). */
    public static final int INVENTORY_X = 217, INVENTORY_Y = 118;

    private final UUID settlementId;
    private final Place place;
    private final BlockPos pos;
    private final Block block;
    private final Player player;
    private CivSnapshot snapshot;
    private boolean inventoryShown = true;
    private int ticks;

    /** Klientsky konštruktor. */
    public CivMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, null, Place.CHRONICLE, null);
    }

    public CivMenu(int containerId, Inventory inventory, UUID settlementId, Place place, BlockPos pos) {
        super(CivContent.TOWN_HALL_MENU.get(), containerId);
        this.settlementId = settlementId;
        this.place = place;
        this.pos = pos;
        this.player = inventory.player;
        this.block = pos == null ? null : player.level().getBlockState(pos).getBlock();
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) addSlot(new PlayerSlot(inventory, col + row * 9 + 9, INVENTORY_X + col * 18, INVENTORY_Y + row * 18));
        }
        for (int col = 0; col < 9; col++) addSlot(new PlayerSlot(inventory, col, INVENTORY_X + col * 18, INVENTORY_Y + 58));
    }

    private final class PlayerSlot extends Slot {
        PlayerSlot(Inventory inventory, int index, int x, int y) {
            super(inventory, index, x, y);
        }

        @Override
        public boolean isActive() {
            return inventoryShown;
        }
    }

    @Override
    public void setInventoryShown(boolean shown) { inventoryShown = shown; }

    public CivSnapshot snapshot() { return snapshot; }
    public void applySnapshot(CivSnapshot snapshot) { this.snapshot = snapshot; }

    private Settlement settlement(ServerPlayer sp) {
        return settlementId == null ? null : CivilizationService.state(sp.level().getServer()).settlement(settlementId);
    }

    // ------------------------------------------------------------------ akcie

    /** Vykoná akciu hráča. Vráti, či sa niečo stalo. */
    public boolean act(ServerPlayer sp, CivAction a) {
        Settlement s = settlement(sp);
        CivAction.Kind[] kinds = CivAction.Kind.values();
        if (s == null || !s.owner().equals(sp.getUUID()) || !stillValid(sp) || a.kind() < 0 || a.kind() >= kinds.length) return false;
        MinecraftServer server = sp.level().getServer();
        CivilizationState state = CivilizationService.state(server);
        long day = CivilizationService.day(server);
        boolean ok = switch (kinds[a.kind()]) {
            case MIGRATION -> {
                s.setMigrationOpen(!s.migrationOpen());
                yield true;
            }
            case RENAME -> {
                s.setName(a.text());
                yield true;
            }
            case FOCUS -> {
                // Celé mesto ladí do jedného štýlu: zameranie sa volí pred prvou stavbou.
                if (a.amount() < 0 || a.amount() >= Focus.values().length || !state.sitesOf(s.id()).isEmpty()) yield false;
                s.setFocus(Focus.values()[a.amount()]);
                yield true;
            }
            case JOB -> {
                Citizen c = state.citizen(a.target());
                if (c == null || !c.settlement().equals(s.id()) || a.amount() < 0 || a.amount() >= Job.values().length) yield false;
                c.setJob(Job.values()[a.amount()]);
                yield true;
            }
            case MOVE_SITE -> {
                Site x = site(state, s, a.target());
                yield x != null && state.moveSite(x, Integer.signum(a.amount()));
            }
            case RAZE -> {
                Site x = site(state, s, a.target());
                if (x == null || x.state() == Site.State.RAZING) yield false;
                BuildService.raze(server.overworld(), x);
                yield true;
            }
            case TAKE_PLAN -> {
                Blueprint b = Blueprint.get(a.text());
                if (b == null || b.focus() != s.focus()) yield false;
                ItemStack plan = new ItemStack(CivContent.BUILDING_PLAN.get());
                plan.set(CivContent.BUILD_ORDER.get(), new BuildOrder(b.id(), java.util.Optional.empty(), Direction.SOUTH, ""));
                // Plán je len výkres: starý sa vymení, aby ich hráč nenosil plný batoh.
                sp.getInventory().clearOrCountMatchingItems(st -> st.is(CivContent.BUILDING_PLAN.get()), -1, sp.inventoryMenu.getCraftSlots());
                give(sp, plan);
                yield true;
            }
            case TAKE -> {
                if (place != Place.STORE || a.item().isEmpty()) yield false;
                ItemStackTemplate item = a.item().get().withCount(1);
                ItemStack one = item.create();
                // Z evidencie sa odpíše len to, čo sa naozaj zmestí (tvorivý režim by zvyšok pri plnom batohu zahodil).
                int want = (int) Math.min(Math.min(a.amount(), Math.min(one.getMaxStackSize(), room(sp, one))), s.stock().count(item));
                if (want <= 0) yield false;
                int taken = (int) s.stock().take(item, want, Stock.Reason.PLAYER, day);
                if (taken <= 0) yield false;
                give(sp, one.copyWithCount(taken));
                yield true;
            }
            case PUT_HELD -> {
                if (place != Place.STORE) yield false;
                ItemStack held = getCarried();
                boolean moved = put(s, held, day);
                setCarried(held);
                yield moved;
            }
            case PUT_ALL -> {
                if (place != Place.STORE) yield false;
                boolean moved = false;
                for (int i = 0; i < 27; i++) moved |= put(s, slots.get(i).getItem(), day);
                sp.getInventory().setChanged();
                yield moved;
            }
        };
        if (ok) CivSavedData.get(server).setDirty();
        broadcastChanges();
        sendSnapshot(sp);
        return ok;
    }

    private static Site site(CivilizationState state, Settlement s, UUID id) {
        Site x = state.site(id);
        return x != null && x.settlement().equals(s.id()) ? x : null;
    }

    /** Koľko kusov sa ešte zmestí do batoha a na lištu. */
    private static int room(ServerPlayer sp, ItemStack one) {
        int room = 0;
        for (ItemStack st : sp.getInventory().getNonEquipmentItems()) {
            if (st.isEmpty()) room += one.getMaxStackSize();
            else if (ItemStack.isSameItemSameComponents(st, one)) room += Math.max(0, st.getMaxStackSize() - st.getCount());
        }
        return room;
    }

    private static void give(ServerPlayer sp, ItemStack stack) {
        if (!sp.getInventory().add(stack)) sp.drop(stack, false);
    }

    /** Presunie zo stacku do evidencie, koľko sa zmestí. */
    private static boolean put(Settlement s, ItemStack stack, long day) {
        if (stack.isEmpty() || stack.is(CivContent.BUILDING_PLAN.get())) return false;
        int n = (int) Math.min(stack.getCount(), s.stock().room(stack, CivilizationService.capacity(s)));
        if (n <= 0) return false;
        s.stock().add(stack.split(n), Stock.Reason.PLAYER, day);
        return true;
    }

    /** Shift-klik v sklade vloží celý štós do evidencie. */
    @Override
    public ItemStack quickMoveStack(Player clicker, int slotIndex) {
        if (place != Place.STORE || !(clicker instanceof ServerPlayer sp)) return ItemStack.EMPTY;
        Settlement s = settlement(sp);
        if (s == null || !s.owner().equals(sp.getUUID())) return ItemStack.EMPTY;
        if (put(s, slots.get(slotIndex).getItem(), CivilizationService.day(sp.level().getServer()))) {
            slots.get(slotIndex).setChanged();
            CivSavedData.get(sp.level().getServer()).setDirty();
            sendSnapshot(sp);
        }
        return ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------ prehľad

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (player instanceof ServerPlayer sp && ++ticks % REFRESH_TICKS == 0) sendSnapshot(sp);
    }

    public void sendSnapshot(ServerPlayer sp) {
        if (sp.connection == null || !sp.connection.hasChannel(CivSnapshot.TYPE)) return;
        CivSnapshot s = buildSnapshot(sp);
        if (s != null) PacketDistributor.sendToPlayer(sp, s);
    }

    public CivSnapshot buildSnapshot(ServerPlayer sp) {
        Settlement s = settlement(sp);
        if (s == null) return null;
        MinecraftServer server = sp.level().getServer();
        ServerLevel level = server.overworld();
        CivilizationState state = CivilizationService.state(server);
        List<Citizen> citizens = state.citizensOf(s);
        long day = CivilizationService.day(server);
        int per = CivilizationConfig.nutritionPerDay();
        long food = s.warehouses().isEmpty() ? 0 : CivilizationService.food(s);
        long daysTenths = FoodStore.daysTenths(food, citizens.size(), per);
        int homeless = (int) citizens.stream().filter(c -> c.home() == null).count();
        int hungry = (int) citizens.stream().filter(Citizen::hungry).count();
        int used = s.stock().slotsUsed(), total = CivilizationService.capacity(s);
        Migration.Status status = Migration.decide(s, citizens.size(), food, day, per, CivilizationConfig.foodReserveDays(), CivilizationConfig.maxPopulation());

        List<CivSnapshot.ProblemLine> problems = new ArrayList<>();
        for (Problem.Entry e : Problem.collect(s, homeless, hungry, daysTenths, Math.max(0, total - used), CivilizationConfig.lowFoodDays())) {
            problems.add(new CivSnapshot.ProblemLine(e.problem().ordinal(), e.value()));
        }
        List<Site> own = state.sitesOf(s.id());
        for (Site x : own) {
            if (x.status == Site.Status.NO_BUILDER && !x.done()) problems.add(new CivSnapshot.ProblemLine(Problem.NO_BUILDER.ordinal(), 0));
            else if (x.status == Site.Status.WAITING_MATERIAL && !x.done()) problems.add(new CivSnapshot.ProblemLine(Problem.NO_MATERIAL.ordinal(), 0));
            else continue;
            break;
        }
        List<CivSnapshot.CitizenLine> lines = new ArrayList<>();
        for (Citizen c : citizens) {
            if (lines.size() >= CivSnapshot.MAX_CITIZENS) break;
            Entity body = c.body() == null ? null : level.getEntity(c.body());
            boolean sleeping = body instanceof LivingEntity le && le.isSleeping();
            Site home = c.home() == null ? null : BuildSite.siteAt(state, s, c.home());
            lines.add(new CivSnapshot.CitizenLine(c.id(), c.fullName(), c.age(level.getGameTime()), c.female(), c.role().ordinal(), c.job().ordinal(),
                    c.home() == null ? "" : home == null ? "own" : Blueprint.get(home.plan()).kind().key(), home == null ? CivSnapshot.NONE : home.id(),
                    c.hungry(), sleeping, c.site == null ? CivSnapshot.NONE : c.site));
        }
        List<CivSnapshot.StockLine> stock = new ArrayList<>();
        for (Stock.Line l : s.stock().lines()) if (stock.size() < CivSnapshot.MAX_STOCK) stock.add(new CivSnapshot.StockLine(l.item(), l.count()));
        List<CivSnapshot.MoveLine> moves = new ArrayList<>();
        for (Stock.Move m : s.stock().moves()) moves.add(new CivSnapshot.MoveLine(m.day(), m.reason().ordinal(), m.item(), m.count()));
        Collections.reverse(moves);
        List<Integer> materials = new ArrayList<>();
        for (Material m : Material.values()) materials.add(Material.pieces(s.stock().units(m)));
        List<CivSnapshot.SiteLine> sites = new ArrayList<>();
        for (int round = 0; round < 2; round++) {
            for (Site x : own) {
                if (x.done() == (round == 0)) continue;
                List<Integer> need = new ArrayList<>(Collections.nCopies(Material.values().length, 0)), missing = new ArrayList<>(need);
                x.need.forEach((m, units) -> need.set(m.ordinal(), Material.pieces(units)));
                for (int[] lack : BuildService.missing(s, x)) missing.set(lack[0], lack[1]);
                sites.add(new CivSnapshot.SiteLine(x.id(), x.plan(), x.state().ordinal(), x.done() ? Site.Status.DONE.ordinal() : x.status.ordinal(), x.done() ? 100 : x.percent, x.crew, need, missing, x.origin()));
            }
        }
        Site here = pos == null ? null : BuildSite.siteAt(state, s, pos);
        return new CivSnapshot(containerId, place.ordinal(), s.name(), s.ownerName(), s.owner().equals(sp.getUUID()), day, s.radius(),
                new CivSnapshot.Numbers(s.townHall(), citizens.size(), s.beds().size(), homeless, s.warehouses().size(), s.shelves().size(), used, total, food, daysTenths),
                s.migrationOpen(), status.ordinal(), s.focus().ordinal(), !own.isEmpty(), materials, here == null ? CivSnapshot.NONE : here.id(), problems, lines, stock, moves, sites);
    }

    @Override
    public boolean stillValid(Player clicker) {
        if (pos == null) return true;
        return clicker.level().getBlockState(pos).is(block) && clicker.distanceToSqr(pos.getCenter()) <= 64.0;
    }
}
