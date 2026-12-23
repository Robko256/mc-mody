package sk.realms.economy.menu;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.CapitalContent;
import sk.realms.economy.net.CapitalRequest;
import sk.realms.economy.net.CapitalSnapshot;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.CapitalService;

/** Spoločné menu veľkých fondov a úradného stola. Bez slotov; akcie vykoná server. */
public class CapitalMenu extends AbstractContainerMenu {
    public enum Kind {
        EQUITY, HEDGE, INFRA, LENDER, BAILIFF, AUDIT, SERVICE;

        public String key() { return name().toLowerCase(Locale.ROOT); }
    }

    private final Kind kind;
    /** Blok, pri ktorom okno drží. */
    private @Nullable BlockPos pos;
    private @Nullable Level level;
    /** Firma, ktorej blok patrí; prázdne = mestská služba. */
    private String company = "";
    private CapitalSnapshot.View view;
    private EconomyService.Outcome lastOutcome;
    private long sentDay = -1;

    public CapitalMenu(int containerId, Kind kind) {
        super(CapitalContent.MENU.get(kind).get(), containerId);
        this.kind = kind;
    }

    public static void open(ServerPlayer sp, Kind kind, @Nullable Level level, @Nullable BlockPos pos, String company) {
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> {
            CapitalMenu m = new CapitalMenu(id, kind);
            m.level = level;
            m.pos = pos;
            m.company = company;
            return m;
        }, Component.translatable("container.realms_economy.capital_" + kind.key())));
        if (sp.containerMenu instanceof CapitalMenu menu) menu.sendSnapshot(sp);
    }

    public Kind kind() { return kind; }
    public String company() { return company; }

    public CapitalSnapshot.View view() { return view; }
    public void setView(CapitalSnapshot.View view) { this.view = view; }
    public EconomyService.@Nullable Outcome lastOutcome() { return lastOutcome; }

    public void handle(ServerPlayer sp, CapitalRequest r) {
        if (!stillValid(sp)) return;
        lastOutcome = CapitalService.handle(sp, this, r);
        if (sp.containerMenu == this) sendSnapshot(sp);
    }

    public void sendSnapshot(ServerPlayer sp) {
        sentDay = CapitalService.lastDay(sp.level().getServer());
        if (sp.connection == null || !sp.connection.hasChannel(CapitalSnapshot.TYPE)) return;
        PacketDistributor.sendToPlayer(sp, new CapitalSnapshot(containerId, CapitalService.view(sp, this, lastOutcome)));
    }

    public void refreshIfNewDay(ServerPlayer sp) {
        if (sentDay == CapitalService.lastDay(sp.level().getServer())) return;
        lastOutcome = null;
        sendSnapshot(sp);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) {
        if (pos == null || level == null) return true;
        return player.level() == level && !level.getBlockState(pos).isAir() && player.isWithinBlockInteractionRange(pos, 4.0);
    }
}
