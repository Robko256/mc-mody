package sk.realms.economy.world;

import org.jspecify.annotations.Nullable;
import java.util.List;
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
            case DESK -> book(p, access, CentralBookMenu.ADVICE);
            case SHELF, RATE -> book(p, access, CentralBookMenu.RATE);
            case WRITING -> book(p, access, CentralBookMenu.GUIDE);
            case BOX -> FittingService.vault(p, pos, false, () -> {
                CentralBankData data = CentralBankData.get(level.getServer());
                Container box = data.rented(p.getUUID()) ? data.box(p.getUUID()) : new SimpleContainer(CentralBankData.BOX_SIZE);
                p.openMenu(new SimpleMenuProvider((id, inv, x) -> new DepositBoxMenu(id, inv, access, box), title("central_bank_box")));
            });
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

    private static void book(ServerPlayer p, ContainerLevelAccess access, int tab) {
        p.openMenu(new SimpleMenuProvider((id, inv, x) -> new CentralBookMenu(id, access), title("central_bank_book")));
        if (!(p.containerMenu instanceof CentralBookMenu m)) return;
        m.setView(snapshot(p.level().getServer(), m.containerId, tab, p));
        if (p.connection != null && p.connection.hasChannel(CentralSnapshot.TYPE)) PacketDistributor.sendToPlayer(p, m.view());
    }

    public static CentralSnapshot snapshot(MinecraftServer server, int containerId, int tab) { return snapshot(server, containerId, tab, null); }

    /** Rada guvernéra pre hráča: výhľad sadzby z cien od posledného rozhodnutia a najlepšie ponuky bánk v meste. */
    static CentralSnapshot.Advice advice(MinecraftServer server, @Nullable ServerPlayer p) {
        EconomyState state = EconomyService.state(server);
        int period = Math.max(1, EconomyConfig.periodDays());
        int since = (int) (EconomyService.day(server) % period);
        long soFar = since <= 0 ? 0 : state.market().inflationBps(since);
        int expected = since <= 0 ? state.centralBank().baseRateBps() : EconomyConfig.rateRules().next(state.centralBank().baseRateBps(), soFar * period / since);
        sk.realms.economy.finance.CreditBook credit = FinanceService.state(server).credit;
        String me = p == null ? "" : EconomyService.account(p).id();
        sk.realms.economy.npc.NpcBank save = null, loan = null;
        for (sk.realms.economy.npc.NpcBank b : NpcService.city(server).banks()) {
            if (save == null || b.depositRateBps() > save.depositRateBps()) save = b;
            if (loan == null || b.loanRateBps() < loan.loanRateBps()) loan = b;
        }
        return new CentralSnapshot.Advice(soFar, expected, name(save), save == null ? 0 : save.depositRateBps(), name(loan), loan == null ? 0 : p == null ? loan.loanRateBps() : credit.rate(loan, me),
                p == null ? -1 : credit.grade(me));
    }

    private static String name(sk.realms.economy.npc.NpcBank b) { return b == null ? "" : b.isPlayer() ? b.displayName() : "realms_economy." + b.nameKey(); }

    public static CentralSnapshot snapshot(MinecraftServer server, int containerId, int tab, @Nullable ServerPlayer p) {
        EconomyState state = EconomyService.state(server);
        CentralBank cb = state.centralBank();
        Ledger ledger = state.ledger();
        int period = Math.max(1, EconomyConfig.periodDays());
        List<CentralSnapshot.Bought> bought = EconomyConfig.buybackRules().keySet().stream().map(k -> {
            long[] s = cb.windowStats().getOrDefault(k, new long[2]);
            return new CentralSnapshot.Bought(k, s[0], s[1]);
        }).toList();
        return new CentralSnapshot(containerId, tab, cb.baseRateBps(), EconomyConfig.rateRules().targetBps(), (int) (period - EconomyService.day(server) % period),
                cb.rateHistory().stream().map(r -> new CentralSnapshot.Review(r.day(), r.rateBps(), r.inflationBps())).toList(),
                ledger.moneySupply(), ledger.cashInCirculation(), cb.loans().values().stream().mapToLong(Long::longValue).sum(), ledger.balance(Ledger.TREASURY), bought, advice(server, p));
    }
}
