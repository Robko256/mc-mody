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
import sk.realms.civilization.build.DistrictService;
import sk.realms.civilization.build.InfraService;
import sk.realms.civilization.build.OwnBuild;
import sk.realms.civilization.build.RoadService;
import sk.realms.civilization.build.WallService;
import sk.realms.civilization.core.Admin;
import sk.realms.civilization.core.Fitting;
import sk.realms.civilization.core.Infra;
import sk.realms.civilization.core.Road;
import sk.realms.civilization.core.RoadStyle;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.core.Drink;
import sk.realms.civilization.core.Guest;
import sk.realms.civilization.core.MigrationMode;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Priority;
import sk.realms.civilization.core.Recipe;
import sk.realms.civilization.core.Workplace;
import sk.realms.civilization.core.Zone;
import sk.realms.civilization.core.ZoneUse;
import sk.realms.civilization.world.MoneyService;
import sk.realms.civilization.world.StewardService;
import sk.realms.civilization.world.TownService;
import sk.realms.civilization.world.WorkService;
import sk.realms.civilization.core.Budget;
import sk.realms.civilization.core.Parcel;
import sk.realms.civilization.net.MoneySnapshot;
import sk.realms.civilization.net.TownSnapshot;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Focus;
import sk.realms.civilization.core.FoodStore;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.LifeEvent;
import sk.realms.civilization.core.Migration;
import sk.realms.civilization.core.Problem;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.SettlementKind;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Stock;
import sk.realms.civilization.net.CivAction;
import sk.realms.civilization.net.CivSnapshot;
import sk.realms.civilization.net.RealmSnapshot;
import sk.realms.civilization.world.CivSavedData;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.HouseService;
import sk.realms.civilization.world.PlayerHabits;
import sk.realms.civilization.world.RealmService;
import sk.realms.civilization.world.RingService;
import sk.realms.economy.menu.HideableInventory;

/**
 * Správa osady: jedna obrazovka pre radnicu, kroniku, rysovaciu dosku, sklad aj knihu domácností. Meniť osadu smie len
 * vlastník. Tovar sa vkladá a vyberá len pri sklade; predmety idú priamo medzi inventárom a evidenciou.
 */
public class CivMenu extends AbstractContainerMenu implements HideableInventory {
    private static final int REFRESH_TICKS = 20, MAX_ROADS = 400;
    /** Inventár na pravej strane knihy (zhodné s {@code Ui.INVENTORY_X/Y}). */
    public static final int INVENTORY_X = 217, INVENTORY_Y = 118;

    private final UUID settlementId;
    private final Place place;
    private final BlockPos pos;
    /** Obyvateľ, na ktorého hráč klikol; kniha sa otvorí na jeho karte. */
    private UUID person;
    private final Block block;
    private final Player player;
    private CivSnapshot snapshot;
    private boolean inventoryShown = true;
    private int ticks;
    private String notice = "";
    private boolean large;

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

    public void focus(UUID citizen) { person = citizen; }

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
        if (s == null || !stillValid(sp) || a.kind() < 0 || a.kind() >= kinds.length) return false;
        if (!s.owner().equals(sp.getUUID()) && !kinds[a.kind()].open()) return false;
        // Otvorenie iného sídla zavrie túto knihu, preto sa z nej už nič neposiela.
        if (kinds[a.kind()] == CivAction.Kind.OPEN_REALM) return CivilizationService.openOther(sp, a.target());
        MinecraftServer server = sp.level().getServer();
        CivilizationState state = CivilizationService.state(server);
        long day = CivilizationService.day(server);
        notice = "";
        boolean ok = switch (kinds[a.kind()]) {
            case MIGRATION -> {
                if (a.amount() < 0 || a.amount() >= MigrationMode.values().length) yield false;
                s.setMigration(MigrationMode.values()[a.amount()]);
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
                if (c == null || !c.settlement().equals(s.id()) || a.amount() < 0 || a.amount() >= Job.values().length || Job.values()[a.amount()] == Job.STEWARD || Job.values()[a.amount()] == Job.HOST) yield false;
                if (c.child()) yield refuse("realms_civilization.job.child");
                if (!WorkService.choose(state, s, c, Job.values()[a.amount()])) yield refuse("realms_civilization.job.no_place");
                yield true;
            }
            case MOVE_SITE -> {
                Site x = site(state, s, a.target());
                yield x != null && state.moveSite(x, Integer.signum(a.amount()));
            }
            case RAZE -> {
                Site x = site(state, s, a.target());
                if (x == null || x.state() == Site.State.RAZING) yield false;
                String owed = MoneyService.evict(server, s, x);
                if (!owed.isEmpty()) yield refuse(owed);
                BuildService.raze(server.overworld(), x);
                yield true;
            }
            case TAKE_PLAN -> {
                Blueprint b = Blueprint.get(a.text());
                if (b == null || !b.fits(s.focus())) yield false;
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
            case STAFF -> {
                Site x = site(state, s, a.target());
                if (x == null || !x.working() || a.amount() < 0 || a.amount() > x.kind().seats()) yield false;
                x.workplace().wanted = a.amount();
                yield true;
            }
            case PRODUCT -> {
                Site x = site(state, s, a.target());
                if (x == null || !x.working() || x.kind() != Blueprint.Kind.BREWERY || a.amount() < 0 || a.amount() >= Drink.values().length) yield false;
                x.workplace().drink = Drink.values()[a.amount()];
                yield true;
            }
            case ZONE_ADD -> {
                Site x = site(state, s, a.target());
                int[] n = numbers(a.text());
                if (x == null || n == null || n[0] < 0 || n[0] >= ZoneUse.values().length) yield false;
                ZoneUse use = ZoneUse.values()[n[0]];
                String problem = WorkService.zoneProblem(state, s, x, use, n[1], n[2], n[3], n[4]);
                if (!problem.isEmpty()) yield refuse(problem);
                Zone z = new Zone(UUID.randomUUID(), use, n[1], n[2], n[3], n[4]);
                // Pastvina dá prvý úžitok až po celom kole, inak by sa jej prekladaním dalo vyrábať mäso.
                if (use == ZoneUse.PASTURE) z.startGrowing();
                x.workplace().zones.add(z);
                RoadService.cut(server.overworld(), s, z.x0, z.z0, z.x1, z.z1);
                yield true;
            }
            case ZONE_DEL -> {
                boolean gone = false;
                for (Site x : state.sitesOf(s.id())) gone |= x.workplace().zones.removeIf(z -> z.id.equals(a.target()));
                yield gone;
            }
            case AUTO -> {
                if (a.target().equals(CivSnapshot.NONE)) {
                    s.setAutoJobs(!s.autoJobs());
                    yield true;
                }
                Citizen c = state.citizen(a.target());
                if (c == null || !c.settlement().equals(s.id())) yield false;
                c.setChosen(false);
                yield true;
            }
            case ROAD_STYLE -> {
                if (a.amount() < 0 || a.amount() >= RoadStyle.values().length) yield false;
                RoadService.restyle(s, RoadStyle.values()[a.amount()]);
                yield true;
            }
            case ROAD_ALL -> {
                RoadService.connectAll(server.overworld(), s);
                yield true;
            }
            case ROAD_ADD -> {
                int[] n = numbers(a.text());
                if (n == null) yield false;
                String problem = s.roads().size() >= MAX_ROADS ? "realms_civilization.road.many" : RoadService.draw(server.overworld(), s, n[1], n[2], n[3], n[4]);
                yield problem.isEmpty() || refuse(problem);
            }
            case ROAD_DEL -> {
                String problem = RoadService.remove(server.overworld(), s, a.target());
                yield problem.isEmpty() || refuse(problem);
            }
            case INFRA -> {
                if (a.amount() < 0 || a.amount() >= Infra.values().length) yield false;
                String problem = InfraService.toggle(server.overworld(), s, Infra.values()[a.amount()]);
                yield problem.isEmpty() || refuse(problem);
            }
            case PRIORITY -> {
                Site x = site(state, s, a.target());
                if (x == null || !x.working() || a.amount() < 0 || a.amount() >= Priority.values().length) yield false;
                x.workplace().priority = Priority.values()[a.amount()];
                yield true;
            }
            case GOAL -> {
                Site x = site(state, s, a.target());
                Recipe r = Recipe.by(a.text());
                if (x == null || r == null || !x.working() || x.kind().job() != r.job || a.amount() < -1 || a.amount() > MAX_GOAL) yield false;
                if (a.amount() < 0) x.workplace().goals.remove(r);
                else x.workplace().goals.put(r, a.amount());
                yield true;
            }
            case DEEPEN -> {
                Site x = site(state, s, a.target());
                String problem = x == null ? "realms_civilization.mine.not_now" : WorkService.deepen(s, x, day);
                yield problem.isEmpty() || refuse(problem);
            }
            case ACCEPT -> {
                String problem = CivilizationService.accept(server.overworld(), s, a.target());
                yield problem.isEmpty() || refuse(problem);
            }
            case OPEN_MONEY -> {
                if (s.budget().open) yield false;
                MoneyService.open(server, s);
                yield true;
            }
            case DEPOSIT, WITHDRAW -> {
                if (a.amount() <= 0) yield false;
                String problem = MoneyService.move(sp, s, kinds[a.kind()] == CivAction.Kind.DEPOSIT ? a.amount() : -(long) a.amount());
                yield problem.isEmpty() || refuse(problem);
            }
            case RATE -> {
                Budget.Rate r = Budget.Rate.of(a.text());
                if (r == null) yield false;
                s.budget().setRate(r, a.amount());
                yield true;
            }
            case JOB_PAY -> {
                if (a.amount() <= 0 || a.amount() >= Job.values().length || !a.text().matches("\\d{1,3}")) yield false;
                s.budget().setPay(Job.values()[a.amount()], Integer.parseInt(a.text()));
                yield true;
            }
            case DEAL -> {
                String[] f = a.text().split(" ");
                if (f.length != 2 || a.amount() < 0 || a.amount() > MAX_GOAL || !MoneyService.tradable(f[0])) yield false;
                Budget.Trade t = Budget.Trade.of(f[1]);
                if (t == null) yield false;
                Budget.Deal old = s.budget().deal(f[0]);
                s.budget().deals.put(f[0], new Budget.Deal(t, a.amount(), old.units(), old.money()));
                yield true;
            }
            case HOMES -> {
                s.budget().sellHomes = !s.budget().sellHomes;
                yield true;
            }
            case PARCEL_ADD -> {
                int[] n = numbers(a.text());
                if (n == null) yield false;
                Parcel p = new Parcel(UUID.randomUUID(), n[1], n[2], n[3], n[4], n[0] == 1, a.amount());
                String problem = MoneyService.parcelProblem(state, s, p);
                if (!problem.isEmpty()) yield refuse(problem);
                s.budget().parcels.add(p);
                yield true;
            }
            case PARCEL_DEL -> s.budget().parcels.removeIf(p -> p.id.equals(a.target()) && p.holder == null) || refuse("realms_civilization.parcel.held");
            case PARCEL_TAKE -> {
                String problem = MoneyService.take(sp, s, a.target());
                yield problem.isEmpty() || refuse(problem);
            }
            case PARCEL_LEAVE -> MoneyService.leave(sp, s, a.target());
            case COMPANY -> {
                Site x = site(state, s, a.target());
                if (x == null || !x.working() || !a.text().isEmpty() && MoneyService.company(server, s, a.text()) == null) yield false;
                x.workplace().company = a.text();
                yield true;
            }
            case EXPAND -> done(TownService.expand(server.overworld(), s));
            case DISTRICT -> {
                int[] n = numbers(a.text());
                if (n == null || n[0] < 0 || n[0] >= DistrictService.Purpose.values().length) yield false;
                yield done(DistrictService.propose(server.overworld(), s, DistrictService.Purpose.values()[n[0]], n[1], n[2], n[3], n[4]));
            }
            case DISTRICT_OK -> s.draft != null && s.draft.id().equals(a.target()) && (DistrictService.approve(server.overworld(), s) > 0 || refuse("realms_civilization.district.changed"));
            case DISTRICT_NO -> {
                s.draft = null;
                yield true;
            }
            case DISTRICT_DROP -> {
                DistrictService.drop(s, a.target());
                yield true;
            }
            case WALL_ADD -> {
                int[] n = numbers(a.text());
                yield n != null && done(WallService.order(server.overworld(), s, n[1], n[2], n[3], n[4]));
            }
            case WALL_DEL -> {
                if (s.admin().wall == null || s.admin().wall.razing) yield false;
                s.admin().wall.razing = true;
                s.admin().wall.waiting = false;
                yield true;
            }
            case OWN_ADD -> {
                int[] n = numbers(a.text());
                yield n != null && done(OwnBuild.register(server.overworld(), s, n[1], n[2], n[3], n[4]));
            }
            case STEWARD -> {
                if (a.amount() < 0 || a.amount() >= Admin.Office.values().length) yield false;
                yield done(StewardService.appoint(state, s, Admin.Office.values()[a.amount()], a.target().equals(CivSnapshot.NONE) ? null : a.target()));
            }
            case FREEDOM, STEWARD_LIMIT -> {
                if (a.amount() < 0 || a.amount() >= Admin.Office.values().length) yield false;
                Admin.Office office = Admin.Office.values()[a.amount()];
                Admin.Steward st = s.admin().stewards.get(office);
                if (st == null) yield false;
                boolean limit = kinds[a.kind()] == CivAction.Kind.STEWARD_LIMIT;
                Admin.Freedom f = limit ? st.freedom() : Admin.Freedom.of(a.text());
                if (f == null || limit && !a.text().matches("\\d{1,7}")) yield false;
                s.admin().stewards.put(office, new Admin.Steward(st.who(), f, limit ? Math.min(Admin.MAX_LIMIT, Integer.parseInt(a.text())) : st.limit()));
                yield true;
            }
            case DEN -> done(HouseService.set(server, s, a.text(), a.amount()));
            case DEN_POST -> done(HouseService.post(server, s, a.target(), a.amount()));
            case DEN_TERMS -> done(HouseService.terms(server, s, a.target(), a.amount()));
            case DEN_OFFER -> done(HouseService.offer(server, s, a.target(), a.amount() == 1));
            case DEN_SECRET -> done(HouseService.secret(sp, s, a.target(), a.text(), a.amount()));
            case DEN_MEETING -> done(HouseService.decide(sp, s, a.target(), a.amount()));
            case DEN_LETTER -> done(HouseService.answer(sp, s, a.amount()));
            case DEN_LAW -> {
                if (a.amount() < 0 || a.amount() >= Admin.Law.values().length) yield false;
                Admin.Law law = Admin.Law.values()[a.amount()];
                if (a.text().equals("alcohol")) s.admin().alcohol = law;
                else if (a.text().equals("substances")) s.admin().substances = law;
                else s.admin().houses = law;
                yield true;
            }
            case LAB -> done(RingService.lab(sp, s, a.text(), a.amount()));
            case RING -> done(RingService.ring(sp, s, a.text(), a.amount()));
            case RIVAL -> done(RingService.rival(server, s, a.amount(), a.text().equals("peace") ? 0 : 1));
            case RAID -> done(RingService.answer(sp, s, a.amount()));
            case DEBTOR -> done(HouseService.debtor(server, s, a.target(), a.amount()));
            case REHAB -> done(RingService.admit(server, s, a.target()));
            case BREW -> done(PlayerHabits.brew(sp, s));
            case DEN_BUYOUT -> done(HouseService.buyOut(sp, s, a.target()));
            case CHARTER -> {
                if (a.amount() >= SettlementKind.values().length) yield false;
                yield done(a.amount() < 0 ? RealmService.dismiss(server, s) : RealmService.outfit(server, s, SettlementKind.values()[a.amount()]));
            }
            case PROMOTE -> done(RealmService.promote(server, s));
            case SUBSIDY -> {
                Settlement o = state.settlement(a.target());
                if (o == null || !o.owner().equals(s.owner())) yield false;
                o.outlook().subsidy = !o.outlook().subsidy;
                yield true;
            }
            case SEND_FAMILY -> done(RealmService.sendFamily(server.overworld(), s, a.target()));
            case HAUL -> a.item().isPresent() && done(RealmService.send(server, s, state.settlement(a.target()), a.item().get().withCount(1), a.amount()));
            case SUPPLY_ORDER -> a.item().isPresent() && done(RealmService.order(server, s, state.settlement(a.target()), a.item().get().withCount(1), a.amount()));
            case EXPEDITION -> done(RealmService.expedition(server.overworld(), s));
            case STANDING -> {
                s.outlook().standing = !s.outlook().standing;
                yield true;
            }
            case OPEN_REALM -> false;
            case PROPOSAL_OK, PROPOSAL_NO -> done(StewardService.decide(server.overworld(), s, a.target(), kinds[a.kind()] == CivAction.Kind.PROPOSAL_OK));
        };
        if (ok) CivSavedData.get(server).setDirty();
        broadcastChanges();
        sendSnapshot(sp);
        return ok;
    }

    public static final int MAX_GOAL = 9999;

    /** Dôvod odmietnutia sa ukáže v obrazovke. */
    private boolean refuse(String reason) {
        notice = reason;
        return false;
    }

    private boolean done(String problem) { return problem.isEmpty() || refuse(problem); }

    private static int[] numbers(String text) {
        String[] f = text.split(" ");
        if (f.length != 5) return null;
        int[] n = new int[5];
        try {
            for (int i = 0; i < 5; i++) n[i] = Integer.parseInt(f[i]);
        } catch (NumberFormatException e) {
            return null;
        }
        // Súradnice ďaleko mimo sveta by pretiekli.
        for (int v : n) if (Math.abs((long) v) > 30_000_000L) return null;
        return n;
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
        if (player instanceof ServerPlayer sp && ++ticks % (large ? REFRESH_TICKS * 3 : REFRESH_TICKS) == 0) sendSnapshot(sp);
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
        // Veľká osada = veľký prehľad, posiela sa zriedkavejšie.
        large = citizens.size() > 200;
        long day = CivilizationService.day(server);
        int per = CivilizationConfig.nutritionPerDay();
        long food = s.warehouses().isEmpty() ? 0 : CivilizationService.food(s);
        long daysTenths = FoodStore.daysTenths(food, (int) CivilizationService.need(citizens, per), 1);
        int homeless = (int) citizens.stream().filter(c -> c.home() == null).count();
        int hungry = (int) citizens.stream().filter(Citizen::hungry).count();
        int used = s.stock().slotsUsed(), total = CivilizationService.capacity(s);
        Migration.Status status = Migration.decide(s, citizens.size(), food, day, per, CivilizationConfig.foodReserveDays(), CivilizationService.cap(s), sk.realms.civilization.core.People.cradles(citizens));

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
        long cityWage = MoneyService.cityWage(server);
        List<CivSnapshot.CitizenLine> lines = new ArrayList<>();
        for (Citizen c : citizens) {
            if (lines.size() >= CivSnapshot.MAX_CITIZENS) break;
            Entity body = c.body() == null ? null : level.getEntity(c.body());
            boolean sleeping = body instanceof LivingEntity le && le.isSleeping();
            Site home = c.homeSite == null ? null : state.site(c.homeSite);
            lines.add(new CivSnapshot.CitizenLine(c.id(), c.fullName(), c.age(CivilizationService.time(server)), c.female(), c.role().ordinal(), c.job().ordinal(),
                    c.home() == null ? "" : home == null ? "own" : Blueprint.get(home.plan()).kind().key(), home == null ? CivSnapshot.NONE : home.id(),
                    c.hungry(), sleeping, c.site == null ? CivSnapshot.NONE : c.site, c.work() == null ? CivSnapshot.NONE : c.work(), c.chosen(), c.skill(c.job()),
                    new CivSnapshot.Life(c.partner == null ? CivSnapshot.NONE : c.partner, List.copyOf(c.parents), c.mood, c.health, c.sick, c.schooling, c.why.stream().flatMap(m -> java.util.stream.Stream.of(m.reason().ordinal(), m.value())).toList(),
                            c.purse(), s.budget().open && !c.child() && c.job() != Job.NONE ? s.budget().wage(cityWage, c) : 0, c.paid)));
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
                sites.add(new CivSnapshot.SiteLine(x.id(), x.plan(), x.state().ordinal(), x.done() ? Site.Status.DONE.ordinal() : x.status.ordinal(), x.done() ? 100 : x.percent, x.crew, need, missing, x.origin(), x.facing().ordinal()));
            }
        }
        List<CivSnapshot.WorkLine> works = new ArrayList<>();
        List<CivSnapshot.TripLine> trips = new ArrayList<>();
        List<CivSnapshot.ZoneLine> zones = new ArrayList<>();
        long time = CivilizationService.time(server);
        int idle = 0;
        for (Site x : own) {
            if (!x.working()) continue;
            Workplace w = x.workplace();
            int ready = 0;
            for (Workplace.Batch b : w.batches) ready = Math.max(ready, (int) Math.min(100, 100 - Math.max(0, b.ready() - time) * 100 / (b.drink().days() * CivilizationService.TICKS_PER_DAY)));
            long staff = citizens.stream().filter(c -> x.id().equals(c.work())).count();
            works.add(new CivSnapshot.WorkLine(x.id(), w.status.ordinal(), (int) staff, x.wanted(), w.today, w.yesterday, w.drink.ordinal(), w.batches.size(), ready, craft(s, x, w, citizens.size())));
            for (sk.realms.civilization.core.Shipment t : w.shipments) {
                Citizen by = state.citizen(t.courier());
                trips.add(new CivSnapshot.TripLine(x.id(), t.from(), by == null ? "" : by.fullName(), t.item(), t.count(), t.percent(time)));
            }
            if (w.status.trouble() && x.wanted() > 0) idle++;
            for (Zone z : w.zones) zones.add(new CivSnapshot.ZoneLine(z.id, x.id(), z.use.ordinal(), z.x0, z.z0, z.x1, z.z1, z.percent(CivilizationConfig.growthSpeed()), z.working,
                    z.use.forest() ? z.trees.size() : z.cells, z.blocked == null ? -1 : z.blocked.ordinal()));
        }
        int sick = (int) citizens.stream().filter(c -> c.sick > 0).count(), gloomy = (int) citizens.stream().filter(c -> c.gloom >= 2 && c.role() != Role.FOUNDER).count();
        if (gloomy > 0) problems.add(new CivSnapshot.ProblemLine(Problem.GLOOMY.ordinal(), gloomy));
        if (sick > 0 && own.stream().noneMatch(x -> x.working() && x.kind() == Blueprint.Kind.INFIRMARY)) problems.add(new CivSnapshot.ProblemLine(Problem.SICK.ordinal(), sick));
        MoneySnapshot money = MoneyService.snapshot(sp, s, own, citizens, cityWage);
        if (money.unpaid() > 0) problems.addFirst(new CivSnapshot.ProblemLine(Problem.UNPAID.ordinal(), money.unpaid()));
        int shabby = (int) own.stream().filter(x -> x.done() && !x.own() && x.conditionPercent() < 40).count();
        if (shabby > 0) problems.add(new CivSnapshot.ProblemLine(Problem.SHABBY.ordinal(), shabby));
        if (citizens.size() >= TownService.TOWN && citizens.stream().noneMatch(c -> c.job() == Job.GUARD)) problems.add(new CivSnapshot.ProblemLine(Problem.NO_GUARDS.ordinal(), 0));
        if (idle > 0) problems.add(new CivSnapshot.ProblemLine(Problem.IDLE_WORK.ordinal(), idle));
        int leaving = (int) citizens.stream().filter(c -> c.hungryDays() >= 2 && c.role() != Role.FOUNDER).count();
        if (leaving > 0) problems.addFirst(new CivSnapshot.ProblemLine(Problem.LEAVING.ordinal(), leaving));
        List<CivSnapshot.GuestLine> guests = new ArrayList<>();
        for (Guest g : s.guests()) guests.add(new CivSnapshot.GuestLine(g.citizen().id(), g.citizen().fullName(), g.citizen().female(), g.citizen().age(time), g.trade().ordinal(),
                g.citizen().skill(g.trade()), g.wish(), g.count(), s.stock().count(g.wish()), (int) Math.max(0, g.leaves() - day)));
        List<CivSnapshot.RoadLine> roads = new ArrayList<>();
        for (Road r : s.roads()) {
            List<Integer> cells = new ArrayList<>();
            for (BlockPos p : r.line) cells.add(cell(s, p));
            if (r.site.equals(Road.SQUARE)) for (Road.Tile t : r.tiles) cells.add(cell(s, t.pos()));
            roads.add(new CivSnapshot.RoadLine(r.id, r.site, r.percent(), r.waiting, cells));
        }
        List<Integer> lamps = new ArrayList<>(), parts = new ArrayList<>();
        for (Fitting f : s.fittings()) if (f.kind == Fitting.Kind.LAMP && f.done) lamps.add(cell(s, f.pos));
        for (Infra i : Infra.values()) parts.add(InfraService.percent(s, i));
        CivSnapshot.Streets streets = new CivSnapshot.Streets(s.infra(), InfraService.lit(sp.level().getServer().overworld(), s), s.fittings().stream().anyMatch(f -> f.waiting), parts, lamps);
        List<CivSnapshot.EventLine> events = new ArrayList<>();
        for (LifeEvent e : s.events()) events.addFirst(new CivSnapshot.EventLine(e.day(), e.kind().ordinal(), e.who(), e.other(), e.years()));
        Site here = pos == null ? null : BuildSite.siteAt(state, s, pos);
        return new CivSnapshot(containerId, place.ordinal(), s.name(), s.ownerName(), s.owner().equals(sp.getUUID()), day, s.radius(),
                new CivSnapshot.Numbers(s.townHall(), citizens.size(), s.beds().size(), homeless, s.warehouses().size(), s.shelves().size(), used, total, food, daysTenths),
                s.migration().ordinal(), s.autoJobs(), s.center(), notice, status.ordinal(), s.focus().ordinal(), !own.isEmpty(), materials, here != null ? here.id() : person != null ? person : CivSnapshot.NONE, problems, lines, stock, moves, sites, works, zones, guests, s.roadStyle().ordinal(), roads, streets, events, trips, money, TownSnapshot.of(level, state, s, own, citizens),
                sk.realms.civilization.net.DenSnapshot.of(server, state, s, s.owner().equals(sp.getUUID())), sk.realms.civilization.net.RingSnapshot.of(sp, state, s), RealmSnapshot.of(sp, state, s));
    }

    private static CivSnapshot.Craft craft(Settlement s, Site x, Workplace w, int people) {
        List<Integer> goods = new ArrayList<>();
        if (x.kind().workshop()) for (Recipe r : Recipe.of(x.kind().job())) {
            goods.add(w.goal(r, people));
            goods.add((int) Math.min(Integer.MAX_VALUE, s.stock().count(new ItemStackTemplate(r.out)) + s.way.getOrDefault(r.out, 0L)));
            goods.add(w.mined.getOrDefault(r, 0));
        }
        return new CivSnapshot.Craft(w.priority.ordinal(), w.waiting(), w.level, w.digging, goods, w.company);
    }

    /** Miesto v území osady ako jedno číslo: stĺpec × strana územia + riadok. */
    private static int cell(Settlement s, BlockPos p) {
        return (p.getX() - s.center().getX() + s.radius()) * (s.radius() * 2 + 1) + p.getZ() - s.center().getZ() + s.radius();
    }

    @Override
    public boolean stillValid(Player clicker) {
        if (pos == null) return true;
        return clicker.level().getBlockState(pos).is(block) && clicker.distanceToSqr(pos.getCenter()) <= 64.0;
    }
}
