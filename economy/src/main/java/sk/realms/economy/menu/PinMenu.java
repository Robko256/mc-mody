package sk.realms.economy.menu;

import java.util.function.IntSupplier;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import sk.realms.economy.content.BuildingContent;

/** Klávesnica so štyrmi číslicami (dvere, sejf, trezor, PIN zámok). Kód overuje server, klient posiela len stlačené klávesy. */
public class PinMenu extends AbstractContainerMenu {
    public static final int LENGTH = 4, BACK = 10;

    private final DataSlot setting = addDataSlot(DataSlot.standalone());
    /** Koľkokrát bol kód zlý; klient podľa zmeny vymaže bodky. */
    private final DataSlot wrong = addDataSlot(DataSlot.standalone());
    private final DataSlot blocked = addDataSlot(DataSlot.standalone());
    private final StringBuilder typed = new StringBuilder();
    private Predicate<String> submit = s -> false;
    private IntSupplier wait = () -> 0;
    private BlockPos pos = BlockPos.ZERO;

    public PinMenu(int id) { super(BuildingContent.PIN_MENU.get(), id); }

    /**
     * @param set    {@code true} = hráč si kód práve volí
     * @param wait   koľko sekúnd je klávesnica po zlých pokusoch zablokovaná
     * @param submit dostane štyri číslice; {@code true} = kód platí (okno sa zavrie, ak ho medzitým nenahradilo iné)
     */
    public static void open(ServerPlayer p, Component title, boolean set, BlockPos pos, IntSupplier wait, Predicate<String> submit) {
        p.openMenu(new SimpleMenuProvider((id, inv, x) -> {
            PinMenu m = new PinMenu(id);
            m.setting.set(set ? 1 : 0);
            m.blocked.set(wait.getAsInt());
            m.pos = pos;
            m.wait = wait;
            m.submit = submit;
            return m;
        }, title));
    }

    public boolean setting() { return setting.get() == 1; }
    public int wrong() { return wrong.get(); }
    public int blocked() { return blocked.get(); }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (!(player instanceof ServerPlayer sp) || button < 0 || button > BACK || wait.getAsInt() > 0) return false;
        if (button == BACK) {
            if (!typed.isEmpty()) typed.setLength(typed.length() - 1);
            return true;
        }
        typed.append(button);
        if (typed.length() < LENGTH) return true;
        String code = typed.toString();
        typed.setLength(0);
        if (!submit.test(code)) wrong.set(wrong.get() + 1);
        else if (sp.containerMenu == this) sp.closeContainer();
        return true;
    }

    @Override
    public void broadcastChanges() {
        blocked.set(wait.getAsInt());
        super.broadcastChanges();
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player player) { return player.level().isClientSide() || player.isWithinBlockInteractionRange(pos, 4.0); }
}
