package sk.realms.economy.world;

import org.jspecify.annotations.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.neoforged.neoforge.network.PacketDistributor;
import sk.realms.economy.config.CentralConfig;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.content.CentralBlock;
import sk.realms.economy.content.CentralBlockEntity;
import sk.realms.economy.content.CentralSeat;
import sk.realms.economy.core.CentralBank;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.menu.CentralBookMenu;
import sk.realms.economy.menu.CounterMenu;
import sk.realms.economy.menu.DepositBoxMenu;
import sk.realms.economy.menu.FinanceMenu;
import sk.realms.economy.menu.NotesMenu;
import sk.realms.economy.net.CentralSnapshot;
import sk.realms.economy.net.CitySnapshot;

/** Čo robia bloky a zamestnanci budovy centrálnej banky. */
public final class CentralBankService {
    private CentralBankService() {
    }

    public static void use(ServerPlayer p, BlockPos pos, CentralBlock.Role role) {
        ServerLevel level = p.level();
        ContainerLevelAccess access = ContainerLevelAccess.create(level, pos);
        switch (role) {
            case BUYBACK -> {
                p.openMenu(new SimpleMenuProvider((id, inv, x) -> new CounterMenu(id, inv, access), title("central_bank_counter")));
                if (p.containerMenu instanceof CounterMenu m) m.sendSnapshot(p);
            }
            case EXCHANGE -> p.openMenu(new SimpleMenuProvider((id, inv, x) -> new NotesMenu(id, inv, access), title("central_bank_notes")));
            case REGISTER -> FinanceMenu.open(p, FinanceMenu.Kind.REGISTER, level, pos, null);
            case CITY -> {
                if (p.connection != null && p.connection.hasChannel(CitySnapshot.TYPE)) PacketDistributor.sendToPlayer(p, NpcService.snapshot(level.getServer()));
            }
            case DESK -> app(p, access, null);
            case SHELF, RATE -> app(p, access, null);
            case WRITING -> app(p, access, null);
            case BOX -> FittingService.vault(p, pos, false, () -> box(p, access));
            case SEAT -> CentralSeat.sit(p, pos);
            case GOLD -> p.sendOverlayMessage(Component.translatable("realms_economy.central.gold"));
            case VAULT, DOOR -> {
                CentralBlockEntity door = door(level, pos);
                if (door == null) return;
                if (door.open()) door.toggle();
                else FittingService.vault(p, pos, true, door::toggle);
            }
            default -> {
            }
        }
    }

    private static Component title(String key) { return Component.translatable("container.realms_economy." + key); }

    private static CentralBlockEntity door(ServerLevel level, BlockPos pos) {
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-6, -6, -2), pos.offset(6, 6, 2))) {
            if (level.getBlockState(q).getBlock() instanceof CentralBlock b && b.role() == CentralBlock.Role.DOOR && level.getBlockEntity(q) instanceof CentralBlockEntity be) return be;
        }
        return null;
    }

    /** Okno ostáva otvorené, kým hráč stojí pri bloku budovy (alebo pri starej pokladni CB). */
    public static boolean near(ContainerLevelAccess access, Player player) {
        return access.evaluate((level, pos) -> level.getBlockState(pos).getBlock() instanceof CentralBlock && player.isWithinBlockInteractionRange(pos, 4.0), true);
    }

    /** Raz zaplatí poplatok a založí schránku; {@code false} = na účte je málo peňazí. */
    public static boolean rentBox(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        CentralBankData data = CentralBankData.get(server);
        if (data.rented(p.getUUID())) return true;
        long fee = CentralConfig.boxFee();
        EconomyState state = EconomyService.state(server);
        if (fee > 0 && !state.ledger().transfer(TxType.FEE, EconomyService.account(p).id(), Ledger.TREASURY, fee, "deposit_box",
                "deposit_box:" + p.getUUID(), EconomyService.day(server), EconomyService.time(server)).ok()) return false;
        SimpleContainer box = data.box(p.getUUID());
        data.setDirty();
        if (p.containerMenu instanceof DepositBoxMenu m) m.connect(box);
        return true;
    }

    private static void box(ServerPlayer p, ContainerLevelAccess access) {
        CentralBankData data = CentralBankData.get(p.level().getServer());
        Container box = data.rented(p.getUUID()) ? data.box(p.getUUID()) : new SimpleContainer(CentralBankData.BOX_SIZE);
        p.openMenu(new SimpleMenuProvider((id, inv, x) -> new DepositBoxMenu(id, inv, access, box), title("central_bank_box")));
    }

    // ---------------------------------------------------------------- appka

    /** Najviac, koľko centrálna banka požičia banke hráča. */
    private static final long HELP = 20_000;

    /** Klik v appke: prázdne = otvor, „sell|predmet|kusy“, „notes“, „box“, „help“. */
    public static void app(ServerPlayer p, String what) {
        String[] a = what.split("\\|", 3);
        switch (a[0]) {
            case "" -> app(p, ContainerLevelAccess.NULL, null);
            case "sell" -> {
                int n = a.length == 3 && a[2].matches("[0-9]{1,4}") ? Integer.parseInt(a[2]) : 0;
                if (n > 0) app(p, ContainerLevelAccess.NULL, sell(p, a[1], n));
            }
            case "notes" -> p.openMenu(new SimpleMenuProvider((id, inv, x) -> new NotesMenu(id, inv, ContainerLevelAccess.NULL), title("central_bank_notes")));
            case "box" -> box(p, ContainerLevelAccess.NULL);
            case "help" -> app(p, ContainerLevelAccess.NULL, help(p));
            default -> { }
        }
    }

    /** Predá suroviny z inventára hráča, kým ich centrálna banka berie. */
    private static EconomyService.Outcome sell(ServerPlayer p, String item, int n) {
        long paid = 0;
        int units = 0;
        EconomyService.Outcome last = new EconomyService.Outcome(false, "realms_economy.capp.nothing", 0, 0);
        for (int i = 0; i < p.getInventory().getContainerSize() && n > units; i++) {
            var stack = p.getInventory().getItem(i);
            if (stack.isEmpty() || !EconomyService.itemId(stack).equals(item)) continue;
            var part = stack.split(Math.min(stack.getCount(), n - units));
            last = EconomyService.sell(p, part);
            units += last.ok() ? last.units() : 0;
            paid += last.ok() ? last.amount() : 0;
            // Čo banka nezobrala, sa vracia na svoje miesto.
            if (!part.isEmpty()) {
                if (stack.isEmpty()) p.getInventory().setItem(i, part);
                else stack.grow(part.getCount());
                break;
            }
        }
        p.getInventory().setChanged();
        return units > 0 ? new EconomyService.Outcome(true, "realms_economy.capp.sold", paid, units) : last;
    }

    private static long help(EconomyState state, sk.realms.economy.npc.NpcBank bank) {
        if (bank == null || !bank.active() || state.ledger().balance(bank.accountId()) >= bank.targetCapital()) return 0;
        return Math.max(0, sk.realms.economy.core.PriceLevel.of(HELP) - state.centralBank().loans().getOrDefault(bank.accountId(), 0L));
    }

    private static EconomyService.Outcome help(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        EconomyState state = EconomyService.state(server);
        var bank = PlayerBankService.ownedBy(p);
        long amount = help(state, bank);
        boolean ok = amount > 0 && state.centralBank().issueLoan(state.ledger(), state.events(), bank.accountId(), amount, EconomyService.day(server), EconomyService.time(server), null).ok();
        if (ok) EconomySavedData.get(server).setDirty();
        return new EconomyService.Outcome(ok, ok ? "realms_economy.capp.helped" : "realms_economy.capp.no_help", amount, 0);
    }

    private static void app(ServerPlayer p, ContainerLevelAccess access, EconomyService.@Nullable Outcome said) {
        if (said == null || !(p.containerMenu instanceof CentralBookMenu)) p.openMenu(new SimpleMenuProvider((id, inv, x) -> new CentralBookMenu(id, access), title("central_bank_book")));
        if (!(p.containerMenu instanceof CentralBookMenu m)) return;
        m.setView(view(p, said));
        if (p.connection != null && p.connection.hasChannel(CentralSnapshot.TYPE)) PacketDistributor.sendToPlayer(p, new CentralSnapshot(m.containerId, m.view()));
    }

    static CentralSnapshot.View view(ServerPlayer p, EconomyService.@Nullable Outcome said) {
        MinecraftServer server = p.level().getServer();
        EconomyState state = EconomyService.state(server);
        CentralSnapshot.View v = new CentralSnapshot.View();
        v.balance = EconomyService.account(p).balance();
        v.rateBps = state.centralBank().baseRateBps();
        int usual = EconomyConfig.baseRateBps();
        v.mood = v.rateBps * 3 < usual * 2 ? 0 : v.rateBps * 3 > usual * 4 ? 2 : 1;
        int period = Math.max(1, EconomyConfig.periodDays()), since = (int) (EconomyService.day(server) % period);
        v.days = period - since;
        if (since > 0) v.next = Integer.compare(EconomyConfig.rateRules().next(v.rateBps, state.market().inflationBps(since) * period / since), v.rateBps);
        for (var e : EconomyConfig.buybackRules().entrySet()) {
            if (e.getValue().weeklyLimit() == 0) continue;
            int have = 0;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                var stack = p.getInventory().getItem(i);
                if (!stack.isEmpty() && EconomyService.itemId(stack).equals(e.getKey())) have += stack.getCount();
            }
            CentralBank.Quote one = EconomyService.quote(p, e.getValue(), 0), all = EconomyService.quote(p, e.getValue(), have);
            v.bought.add(new CentralSnapshot.Bought(e.getKey(), one.nextUnitPrice(), one.remaining(), have, all.total()));
        }
        v.box = CentralBankData.get(server).rented(p.getUUID());
        v.boxFee = CentralConfig.boxFee();
        var bank = PlayerBankService.ownedBy(p);
        if (bank != null) {
            v.bank = bank.displayName();
            v.help = help(state, bank);
            v.owed = state.centralBank().loans().getOrDefault(bank.accountId(), 0L);
        }
        if (said != null) {
            v.message = said.messageKey();
            v.amount = said.amount();
            v.ok = said.ok();
        }
        return v;
    }
}
