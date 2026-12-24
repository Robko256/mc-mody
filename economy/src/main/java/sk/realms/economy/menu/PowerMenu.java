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
import sk.realms.economy.content.PowerContent;
import sk.realms.economy.net.PowerRequest;
import sk.realms.economy.net.PowerSnapshot;
import sk.realms.economy.world.CommerceService;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.PowerService;

/** Spoločné menu vydavateľstva, novín, ponuky magnáta, šachového stola a cisárskej pečate. Bez slotov; akcie vykoná server. */
public class PowerMenu extends AbstractContainerMenu {
    public enum Kind {
        PRESS, READ, OFFER, CHESS, SEAL;

        public String key() { return name().toLowerCase(Locale.ROOT); }
    }

    private final Kind kind;
    /** Blok, pri ktorom okno drží; {@code null} = predmet v ruke alebo magnát. */
    private @Nullable BlockPos pos;
    private @Nullable Level level;
    /** Otvorené zo zápisníka, nie pri bloku. */
    private boolean away;
    /** Čo číta (JSON vydania z predmetu) alebo o ktorej firme je ponuka. */
    private String subject = "";
    private PowerSnapshot.View view;
    private EconomyService.Outcome lastOutcome;
    private long sentDay = -1;

    public PowerMenu(int containerId, Kind kind) {
        super(PowerContent.MENU.get(kind).get(), containerId);
        this.kind = kind;
    }

    public static void open(ServerPlayer sp, Kind kind, @Nullable Level level, @Nullable BlockPos pos, String subject) { open(sp, kind, level, pos, subject, false); }

    private static void open(ServerPlayer sp, Kind kind, @Nullable Level level, @Nullable BlockPos pos, String subject, boolean away) {
        if (kind == Kind.SEAL && !PowerService.operator(sp)) return;
        sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> {
            PowerMenu m = new PowerMenu(id, kind);
            m.level = level;
            m.pos = pos;
            m.away = away;
            m.subject = subject;
            return m;
        }, Component.translatable("container.realms_economy." + kind.key())));
        if (sp.containerMenu instanceof PowerMenu menu) menu.sendSnapshot(sp);
    }

    /** Okno prevádzky z podnikateľského zápisníka: bez dosahu k bloku, len pre majiteľa (právo overí {@link sk.realms.economy.world.HubService}). */
    public static void openAway(ServerPlayer sp, Kind kind, String where) {
        Level level = CommerceService.levelAt(sp.level().getServer(), where);
        if (level == null) return;
        open(sp, kind, level, CommerceService.posOf(where), "", true);
    }

    public boolean away() { return away; }

    public Kind kind() { return kind; }
    public String subject() { return subject; }

    /** Kúpené vydanie sa hneď otvorí celé. */
    public void bought(String issue) { subject = issue; }

    /** Miesto bloku ako ho pozná stav sveta; prázdne pri predmete a na klientovi. */
    public String where() { return level == null || pos == null ? "" : CommerceService.key(level, pos); }

    public PowerSnapshot.View view() { return view; }
    public void setView(PowerSnapshot.View view) { this.view = view; }
    public EconomyService.@Nullable Outcome lastOutcome() { return lastOutcome; }

    public void handle(ServerPlayer sp, PowerRequest r) {
        if (!stillValid(sp)) return;
        lastOutcome = PowerService.handle(sp, this, r);
        if (sp.containerMenu == this) sendSnapshot(sp);
    }

    public void sendSnapshot(ServerPlayer sp) {
        sentDay = PowerService.lastDay(sp.level().getServer());
        if (sp.connection == null || !sp.connection.hasChannel(PowerSnapshot.TYPE)) return;
        PacketDistributor.sendToPlayer(sp, new PowerSnapshot(containerId, PowerService.view(sp, this, lastOutcome)));
    }

    public void refreshIfNewDay(ServerPlayer sp) {
        if (sentDay == PowerService.lastDay(sp.level().getServer())) return;
        lastOutcome = null;
        sendSnapshot(sp);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) {
        if (kind == Kind.SEAL && player instanceof ServerPlayer sp && !PowerService.operator(sp)) return false;
        if (away || pos == null || level == null) return true;
        return player.level() == level && !level.getBlockState(pos).isAir() && player.isWithinBlockInteractionRange(pos, 4.0);
    }
}
