package sk.realms.economy.world;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.neoforged.neoforge.network.PacketDistributor;
import sk.realms.economy.content.BankLinkBlockEntity;
import sk.realms.economy.content.PlayerBankBranchBlock;
import sk.realms.economy.menu.BankMenu;
import sk.realms.economy.menu.PlayerBankMenu;
import sk.realms.economy.net.PlayerBankRequest;
import sk.realms.economy.net.PlayerBankSnapshot;
import sk.realms.economy.npc.NpcBank;

/** Sieť obrazovky pobočky banky hráča: server overí blok, dosah a vlastníka, vykoná akciu a pošle nový prehľad. */
public final class PlayerBankNet {
    private PlayerBankNet() {
    }

    public static void open(ServerPlayer sp, BlockPos pos, String bankId) {
        NpcBank bank = PlayerBankService.bank(sp.level().getServer(), bankId);
        Component title = bank == null ? Component.translatable("block.realms_economy.player_bank_branch") : Component.literal(bank.displayName());
        sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new PlayerBankMenu(id, inv, pos), title));
        send(sp, PlayerBankService.snapshot(sp, bankId, pos, null));
    }

    /** Vlastná banka z podnikateľského zápisníka, bez pobočky. */
    static void openAway(ServerPlayer sp, String bankId) {
        NpcBank bank = PlayerBankService.bank(sp.level().getServer(), bankId);
        if (!PlayerBankService.isOwner(sp, bank)) return;
        sp.openMenu(new SimpleMenuProvider((id, inv, p) -> PlayerBankMenu.away(id, inv, bankId), Component.literal(bank.displayName())));
        send(sp, PlayerBankService.snapshot(sp, bankId, BlockPos.ZERO, null));
    }

    /** Prepážka domácej banky (karta, terminál) z podnikateľského zápisníka. */
    static void openCounterAway(ServerPlayer sp, String bankId) {
        NpcBank bank = PlayerBankService.bank(sp.level().getServer(), bankId);
        sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new BankMenu(BankMenu.Mode.BRANCH, id, inv, ContainerLevelAccess.NULL),
                bank == null ? Component.translatable("container.realms_economy.bank_counter") : Component.translatable("container.realms_economy.player_bank_counter", bank.displayName())));
        if (sp.containerMenu instanceof BankMenu menu) {
            menu.setNetworkBank(bankId);
            menu.setAway();
            menu.sendSnapshot(sp);
        }
    }

    private static void send(ServerPlayer sp, PlayerBankSnapshot s) {
        if (sp.connection == null || !sp.connection.hasChannel(PlayerBankSnapshot.TYPE)) return;
        PacketDistributor.sendToPlayer(sp, s);
    }

    /** Pobočka banky na {@code pos} v dosahu hráča, alebo prázdny reťazec. */
    static String bankAt(ServerPlayer sp, BlockPos pos) {
        if (!sp.level().isLoaded(pos) || !sp.isWithinBlockInteractionRange(pos, 4.0)) return "";
        if (!(sp.level().getBlockState(pos).getBlock() instanceof PlayerBankBranchBlock)) return "";
        return sp.level().getBlockEntity(pos) instanceof BankLinkBlockEntity be ? be.bankId() : "";
    }

    public static void handle(ServerPlayer sp, PlayerBankRequest r) {
        boolean away = sp.containerMenu instanceof PlayerBankMenu m && !m.away().isEmpty();
        String bankId = away ? ((PlayerBankMenu) sp.containerMenu).away() : bankAt(sp, r.pos());
        if (bankId.isEmpty()) return;
        EconomyService.Outcome outcome = switch (r.action()) {
            case PlayerBankRequest.SET_PRODUCT -> PlayerBankService.setProduct(sp, bankId, r.field(), r.value());
            case PlayerBankRequest.TEMPLATE -> PlayerBankService.applyTemplate(sp, bankId, r.field());
            case PlayerBankRequest.APPROVE -> PlayerBankService.decideLoan(sp, bankId, r.firm(), true);
            case PlayerBankRequest.REJECT -> PlayerBankService.decideLoan(sp, bankId, r.firm(), false);
            case PlayerBankRequest.WITHDRAW -> PlayerBankService.withdraw(sp, bankId, r.value());
            case PlayerBankRequest.DEPOSIT -> PlayerBankService.deposit(sp, bankId, r.value());
            case PlayerBankRequest.MOVE_ACCOUNT -> PlayerBankService.moveAccount(sp, bankId);
            case PlayerBankRequest.OPEN_COUNTER -> {
                if (away) openCounterAway(sp, bankId);
                else openCounter(sp, r.pos(), bankId);
                yield null;
            }
            case PlayerBankRequest.OPEN_LOANS -> {
                if (away) sk.realms.economy.menu.FinanceMenu.openAway(sp, sk.realms.economy.menu.FinanceMenu.Kind.LOANS, bankId);
                else sk.realms.economy.menu.FinanceMenu.open(sp, sk.realms.economy.menu.FinanceMenu.Kind.LOANS, sp.level(), r.pos(), null, bankId);
                yield null;
            }
            case PlayerBankRequest.PREVIEW -> {
                send(sp, PlayerBankService.preview(sp, bankId, r.pos(), r.field(), r.value()));
                yield null;
            }
            default -> null;
        };
        if (r.action() == PlayerBankRequest.PREVIEW || r.action() == PlayerBankRequest.OPEN_COUNTER || r.action() == PlayerBankRequest.OPEN_LOANS) return;
        send(sp, PlayerBankService.snapshot(sp, bankId, r.pos(), outcome));
    }

    /** Služby prepážky (karta, terminál, ohlásený výber) v sieti banky hráča. */
    private static void openCounter(ServerPlayer sp, BlockPos pos, String bankId) {
        NpcBank bank = PlayerBankService.bank(sp.level().getServer(), bankId);
        if (bank == null) return;
        sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new BankMenu(BankMenu.Mode.BRANCH, id, inv, ContainerLevelAccess.create(sp.level(), pos)),
                Component.translatable("container.realms_economy.player_bank_counter", bank.displayName())));
        if (sp.containerMenu instanceof BankMenu menu) {
            menu.setNetworkBank(bankId);
            menu.sendSnapshot(sp);
        }
    }
}
