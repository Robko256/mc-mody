package sk.realms.civilization.menu;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.FoodStore;
import sk.realms.civilization.core.Migration;
import sk.realms.civilization.core.Problem;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.net.TownHallSnapshot;
import sk.realms.civilization.world.CivilizationService;

/**
 * Prehľad osady (radnica alebo kronika): obyvatelia, bývanie, sklad, jedlo, príchod nových a konkrétne problémy.
 * Bez slotov. Akcie (príchod otvorený/zatvorený, premenovanie) smie len vlastník; overuje server.
 */
public class TownHallMenu extends AbstractContainerMenu {
    public static final int BUTTON_TOGGLE_MIGRATION = 0;
    private static final int REFRESH_TICKS = 40;

    private final UUID settlementId;
    private final BlockPos hall;
    private final Player player;
    private TownHallSnapshot snapshot;
    private int ticks;

    /** Klientsky konštruktor. */
    public TownHallMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, null, null);
    }

    public TownHallMenu(int containerId, Inventory inventory, UUID settlementId, BlockPos hall) {
        super(CivContent.TOWN_HALL_MENU.get(), containerId);
        this.settlementId = settlementId;
        this.hall = hall;
        this.player = inventory.player;
    }

    public TownHallSnapshot snapshot() {
        return snapshot;
    }

    public void applySnapshot(TownHallSnapshot snapshot) {
        this.snapshot = snapshot;
    }

    private Settlement settlement(ServerPlayer sp) {
        return settlementId == null ? null : CivilizationService.state(sp.level().getServer()).settlement(settlementId);
    }

    @Override
    public boolean clickMenuButton(Player clicker, int buttonId) {
        if (!(clicker instanceof ServerPlayer sp) || !stillValid(clicker)) return false;
        Settlement s = settlement(sp);
        if (s == null || !s.owner().equals(sp.getUUID())) return false;
        if (buttonId != BUTTON_TOGGLE_MIGRATION) return false;
        s.setMigrationOpen(!s.migrationOpen());
        CivilizationService.state(sp.level().getServer());
        sk.realms.civilization.world.CivSavedData.get(sp.level().getServer()).setDirty();
        sendSnapshot(sp);
        return true;
    }

    public void rename(ServerPlayer sp, String name) {
        Settlement s = settlement(sp);
        if (s == null || !s.owner().equals(sp.getUUID()) || !stillValid(sp)) return;
        s.setName(name);
        sk.realms.civilization.world.CivSavedData.get(sp.level().getServer()).setDirty();
        sendSnapshot(sp);
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (player instanceof ServerPlayer sp && ++ticks % REFRESH_TICKS == 0) sendSnapshot(sp);
    }

    public void sendSnapshot(ServerPlayer sp) {
        if (sp.connection == null || !sp.connection.hasChannel(TownHallSnapshot.TYPE)) return;
        TownHallSnapshot s = buildSnapshot(sp);
        if (s != null) PacketDistributor.sendToPlayer(sp, s);
    }

    public TownHallSnapshot buildSnapshot(ServerPlayer sp) {
        Settlement s = settlement(sp);
        if (s == null) return null;
        var server = sp.level().getServer();
        ServerLevel level = server.overworld();
        List<Citizen> citizens = CivilizationService.state(server).citizensOf(s);
        long day = CivilizationService.day(server);
        int per = CivilizationConfig.nutritionPerDay();
        long food = CivilizationService.foodInStock(level, s);
        long daysTenths = FoodStore.daysTenths(food, citizens.size(), per);
        int homeless = (int) citizens.stream().filter(c -> c.home() == null).count();
        int hungry = (int) citizens.stream().filter(Citizen::hungry).count();
        int[] slots = CivilizationService.slots(level, s);
        Migration.Status status = Migration.decide(s, citizens.size(), food, day, per, CivilizationConfig.foodReserveDays(), CivilizationConfig.maxPopulation());

        List<TownHallSnapshot.ProblemLine> problems = new ArrayList<>();
        for (Problem.Entry e : Problem.collect(s, homeless, hungry, daysTenths, slots[1] - slots[0], CivilizationConfig.lowFoodDays())) {
            problems.add(new TownHallSnapshot.ProblemLine(e.problem().ordinal(), e.value()));
        }
        List<TownHallSnapshot.CitizenLine> lines = new ArrayList<>();
        for (Citizen c : citizens) {
            if (lines.size() >= TownHallSnapshot.MAX_CITIZENS) break;
            Entity body = c.body() == null ? null : level.getEntity(c.body());
            boolean sleeping = body instanceof LivingEntity le && le.isSleeping();
            lines.add(new TownHallSnapshot.CitizenLine(c.fullName(), c.age(level.getGameTime()), c.female(), c.role().ordinal(),
                    c.home() != null, c.hungry(), sleeping));
        }
        List<TownHallSnapshot.StockLine> stock = new ArrayList<>();
        CivilizationService.stock(level, s).entrySet().stream()
                .sorted(Map.Entry.<Item, Long>comparingByValue(Comparator.reverseOrder()))
                .limit(TownHallSnapshot.MAX_STOCK)
                .forEach(e -> stock.add(new TownHallSnapshot.StockLine(BuiltInRegistries.ITEM.getKey(e.getKey()).toString(), e.getValue())));
        return new TownHallSnapshot(containerId, s.name(), s.ownerName(), s.owner().equals(sp.getUUID()), day, s.radius(),
                s.townHall(), citizens.size(), s.beds().size(), homeless, s.warehouses().size(), slots[0], slots[1],
                food, daysTenths, s.migrationOpen(), status.ordinal(), problems, lines, stock);
    }

    @Override
    public ItemStack quickMoveStack(Player clicker, int slotIndex) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player clicker) {
        if (hall == null) return true;
        return clicker.level().getBlockState(hall).is(CivContent.TOWN_HALL.get()) && clicker.distanceToSqr(hall.getCenter()) <= 64.0;
    }
}
