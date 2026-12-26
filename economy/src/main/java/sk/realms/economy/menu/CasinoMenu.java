package sk.realms.economy.menu;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.casino.CasinoState.Section;
import sk.realms.economy.content.CasinoContent;
import sk.realms.economy.net.CasinoRequest;
import sk.realms.economy.net.CasinoSnapshot;
import sk.realms.economy.world.CasinoService;
import sk.realms.economy.world.EconomyService;

/** Okno stola, automatu, recepcie alebo kancelárie zakladateľa. Bez slotov; všetko počíta server. */
public class CasinoMenu extends AbstractContainerMenu {
    public enum Kind {
        ROULETTE, BLACKJACK, POKER, SLOTS, DESK, OWNER;

        public String key() { return name().toLowerCase(Locale.ROOT); }
    }

    private final Kind kind;
    private Section section = Section.HALL;
    /** {@code null} = okno zakladateľa z hlavného menu. */
    private @Nullable BlockPos pos;
    private CasinoSnapshot.View view;
    /** Posledná hra pri tomto stole, aby ju okno ukázalo. */
    public final CasinoSnapshot.View last = new CasinoSnapshot.View();

    public CasinoMenu(int containerId, Kind kind) {
        super(CasinoContent.MENU.get(kind).get(), containerId);
        this.kind = kind;
    }

    public static void open(ServerPlayer p, Kind kind, Section section, @Nullable BlockPos pos) {
        p.openMenu(new SimpleMenuProvider((id, inventory, who) -> {
            CasinoMenu m = new CasinoMenu(id, kind);
            m.section = section;
            m.pos = pos;
            return m;
        }, Component.translatable("container.realms_economy.casino_" + kind.key())));
        if (p.containerMenu instanceof CasinoMenu menu) menu.send(p, null);
    }

    public Kind kind() { return kind; }
    public Section section() { return section; }
    public @Nullable BlockPos pos() { return pos; }
    public CasinoSnapshot.View view() { return view; }
    public void setView(CasinoSnapshot.View view) { this.view = view; }

    public void handle(ServerPlayer p, CasinoRequest r) {
        if (stillValid(p)) send(p, CasinoService.handle(p, this, r));
    }

    public void send(ServerPlayer p, EconomyService.@Nullable Outcome outcome) {
        if (p.connection != null && p.connection.hasChannel(CasinoSnapshot.TYPE)) PacketDistributor.sendToPlayer(p, new CasinoSnapshot(containerId, CasinoService.view(p, this, outcome)));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player instanceof ServerPlayer p && kind != Kind.OWNER) CasinoService.leave(p);
    }

    @Override
    public boolean stillValid(Player player) {
        if (kind == Kind.OWNER) return true;
        return pos != null && player.level().getBlockState(pos).getBlock() instanceof sk.realms.economy.content.CasinoBlock && player.isWithinBlockInteractionRange(pos, 5.0);
    }
}
