package sk.realms.economy.menu;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.FinanceContent;
import sk.realms.economy.content.FinancePanel;
import sk.realms.economy.net.FinanceRequest;
import sk.realms.economy.net.FinanceSnapshot;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.FinanceService;

/** Spoločné menu okien míľnika 2. Bez slotov; akcie prichádzajú ako {@link FinanceRequest} a vykoná ich server. */
public class FinanceMenu extends AbstractContainerMenu {
    public enum Kind {
        INSURANCE, HOLDING, PORTRAIT, REGISTER, LOANS, TRADE;

        public String key() { return name().toLowerCase(Locale.ROOT); }
    }

    private final Kind kind;
    /** Blok, pri ktorom okno vzniklo ({@code null} = otvorené z papiera v ruke). */
    private @Nullable BlockPos pos;
    private @Nullable Level level;
    private @Nullable Item item;
    /** Banka, pri ktorej prepážke sa žiada o úver. */
    private String bank = "";
    /** Otvorené z podnikateľského zápisníka: platí to isté ako pri bloku. */
    private boolean away;
    private FinanceSnapshot.View view;
    private EconomyService.Outcome lastOutcome;
    private long sentDay = -1;

    public FinanceMenu(int containerId, Kind kind) {
        super(FinanceContent.MENU.get(kind).get(), containerId);
        this.kind = kind;
    }

    public static void open(ServerPlayer sp, Kind kind, @Nullable Level level, @Nullable BlockPos pos, @Nullable Item item) {
        open(sp, kind, level, pos, item, "");
    }

    public static void open(ServerPlayer sp, Kind kind, @Nullable Level level, @Nullable BlockPos pos, @Nullable Item item, String bank) { open(sp, kind, level, pos, item, bank, false); }

    public static void openAway(ServerPlayer sp, Kind kind, String bank) { open(sp, kind, null, null, null, bank, true); }

    private static void open(ServerPlayer sp, Kind kind, @Nullable Level level, @Nullable BlockPos pos, @Nullable Item item, String bank, boolean away) {
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> {
            FinanceMenu m = new FinanceMenu(id, kind);
            m.level = level;
            m.pos = pos;
            m.item = item;
            m.bank = bank;
            m.away = away;
            return m;
        }, Component.translatable("container.realms_economy." + kind.key())));
        if (sp.containerMenu instanceof FinanceMenu menu) menu.sendSnapshot(sp);
    }

    public Kind kind() { return kind; }
    public String bank() { return bank; }
    /** Okno z papiera: pozerať a platiť sa dá všade, nové zmluvy a zásielky len pri bloku. */
    public boolean remote() { return pos == null && !away; }
    public FinanceSnapshot.View view() { return view; }
    public void setView(FinanceSnapshot.View view) { this.view = view; }
    public EconomyService.Outcome lastOutcome() { return lastOutcome; }

    public void handle(ServerPlayer sp, FinanceRequest r) {
        if (!stillValid(sp)) return;
        lastOutcome = FinanceService.handle(sp, this, r);
        sendSnapshot(sp);
    }

    public void sendSnapshot(ServerPlayer sp) {
        sentDay = FinanceService.lastDay(sp.level().getServer());
        if (sp.connection == null || !sp.connection.hasChannel(FinanceSnapshot.TYPE)) return;
        PacketDistributor.sendToPlayer(sp, new FinanceSnapshot(containerId, FinanceService.view(sp, this, lastOutcome)));
    }

    public void refreshIfNewDay(ServerPlayer sp) {
        if (sentDay != FinanceService.lastDay(sp.level().getServer())) sendSnapshot(sp);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) {
        if (pos != null && level != null) return player.level() == level && !level.getBlockState(pos).isAir() && player.isWithinBlockInteractionRange(pos, 4.0);
        return item == null || player.getInventory().contains(s -> s.is(item));
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (kind == Kind.PORTRAIT && level != null && pos != null && !level.isClientSide()) FinancePanel.Portrait.setOpen(level, pos, false);
    }
}
