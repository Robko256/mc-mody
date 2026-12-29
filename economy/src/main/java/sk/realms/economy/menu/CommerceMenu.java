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
import sk.realms.economy.content.CommerceContent;
import sk.realms.economy.net.CommerceRequest;
import sk.realms.economy.net.CommerceSnapshot;
import sk.realms.economy.world.CommerceService;
import sk.realms.economy.world.EconomyService;

/** Spoločné menu predajne, trhoviska, dodávky vopred a zmluvného stola. Bez slotov; akcie vykoná server. */
public class CommerceMenu extends AbstractContainerMenu {
    public enum Kind {
        SHOP, MARKETPLACE, FORWARD, DEAL,
        /** Výber podniku bez pultu a večerná karta; otvárajú sa odkiaľkoľvek. */
        OPEN, EVENING,
        /** Všetky podniky a ich riaditelia. */
        EMPIRE,
        /** Majetok hráča a ocenenie firiem. */
        WEALTH;

        public String key() { return name().toLowerCase(Locale.ROOT); }
    }

    private final Kind kind;
    private @Nullable BlockPos pos;
    private @Nullable Level level;
    /** Otvorené zo zápisníka, nie pri bloku. */
    private boolean away;
    private CommerceSnapshot.View view;
    private EconomyService.Outcome lastOutcome;
    private long sentDay = -1;

    public CommerceMenu(int containerId, Kind kind) {
        super(CommerceContent.MENU.get(kind).get(), containerId);
        this.kind = kind;
    }

    public static void open(ServerPlayer sp, Kind kind, Level level, BlockPos pos) { open(sp, kind, level, pos, false); }

    private static void open(ServerPlayer sp, Kind kind, Level level, BlockPos pos, boolean away) {
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> {
            CommerceMenu m = new CommerceMenu(id, kind);
            m.level = level;
            m.pos = pos;
            m.away = away;
            return m;
        }, Component.translatable("container.realms_economy." + kind.key())));
        if (!(sp.containerMenu instanceof CommerceMenu menu)) return;
        CommerceService.opened(sp, menu);
        menu.sendSnapshot(sp);
    }

    /** Okno prevádzky z podnikateľského zápisníka: bez dosahu k bloku, len pre majiteľa (právo overí {@link sk.realms.economy.world.HubService}). */
    public static void openAway(ServerPlayer sp, Kind kind, String where) {
        Level level = CommerceService.levelAt(sp.level().getServer(), where);
        if (level == null) return;
        open(sp, kind, level, CommerceService.posOf(where), true);
    }

    /** Okno, ktoré nepatrí žiadnemu bloku. */
    public static void open(ServerPlayer sp, Kind kind) {
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> {
            CommerceMenu m = new CommerceMenu(id, kind);
            m.away = true;
            return m;
        }, Component.translatable("container.realms_economy." + kind.key())));
        if (sp.containerMenu instanceof CommerceMenu menu) menu.sendSnapshot(sp);
    }

    public boolean away() { return away; }

    /** Ochrana proti dvojkliku: jedno okno, jedno založenie s rovnakým menom. */
    public final String session = java.util.UUID.randomUUID().toString();

    public Kind kind() { return kind; }

    /** Miesto bloku ako ho pozná stav sveta; prázdne na klientovi. */
    public String where() { return level == null || pos == null ? "" : CommerceService.key(level, pos); }

    public CommerceSnapshot.View view() { return view; }
    public void setView(CommerceSnapshot.View view) { this.view = view; }
    public EconomyService.Outcome lastOutcome() { return lastOutcome; }

    public void handle(ServerPlayer sp, CommerceRequest r) {
        if (!stillValid(sp)) return;
        if ((kind == Kind.EMPIRE || kind == Kind.WEALTH) && r.action() == CommerceRequest.GO) {
            sk.realms.economy.world.HubService.openMain(sp, r.id());
            return;
        }
        lastOutcome = CommerceService.handle(sp, this, r);
        if (r.action() == CommerceRequest.LEAVE || (r.action() == CommerceRequest.CLOSE || kind == Kind.OPEN && r.action() == CommerceRequest.FOUND) && lastOutcome != null && lastOutcome.ok()) sp.closeContainer();
        else if (sp.containerMenu == this) sendSnapshot(sp);
        CommerceService.refreshOthers(sp, where());
    }

    /** Prehľad po zmene, ktorú urobil niekto iný pri tom istom bloku. */
    public void refresh(ServerPlayer sp) {
        lastOutcome = null;
        sendSnapshot(sp);
    }

    public void sendSnapshot(ServerPlayer sp) {
        sentDay = CommerceService.lastDay(sp.level().getServer());
        if (sp.connection == null || !sp.connection.hasChannel(CommerceSnapshot.TYPE)) return;
        PacketDistributor.sendToPlayer(sp, new CommerceSnapshot(containerId, CommerceService.view(sp, this, lastOutcome)));
    }

    public void refreshIfNewDay(ServerPlayer sp) {
        if (sentDay != CommerceService.lastDay(sp.level().getServer())) sendSnapshot(sp);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) {
        if (away) return true;
        return pos != null && level != null && player.level() == level && !level.getBlockState(pos).isAir() && player.isWithinBlockInteractionRange(pos, 4.0);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (kind == Kind.DEAL && player instanceof ServerPlayer sp) CommerceService.closed(sp, where());
    }
}
