package sk.realms.economy.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.content.PlayerBankBranchBlock;
import sk.realms.economy.net.PlayerBankSnapshot;

/**
 * Pobočka banky hráča: menu bez predmetov. Všetky čísla prichádzajú v {@link PlayerBankSnapshot}, akcie idú ako
 * {@link sk.realms.economy.net.PlayerBankRequest} (server overí blok, dosah a vlastníka).
 */
public class PlayerBankMenu extends AbstractContainerMenu implements HideableInventory {
    private final BlockPos pos;
    private @Nullable PlayerBankSnapshot snapshot;
    /** Banka otvorená z podnikateľského zápisníka; prázdne = okno pri pobočke. */
    private String away = "";

    public PlayerBankMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, BlockPos.ZERO);
    }

    public PlayerBankMenu(int containerId, Inventory inventory, BlockPos pos) {
        super(EconomyContent.PLAYER_BANK_MENU.get(), containerId);
        this.pos = pos;
    }

    public static PlayerBankMenu away(int containerId, Inventory inventory, String bankId) {
        PlayerBankMenu m = new PlayerBankMenu(containerId, inventory);
        m.away = bankId;
        return m;
    }

    public String away() { return away; }

    /** Na klientovi pozícia z prehľadu (menu ju pri otvorení nedostane). */
    public BlockPos pos() { return snapshot != null ? snapshot.pos() : pos; }

    public @Nullable PlayerBankSnapshot snapshot() { return snapshot; }

    public void setSnapshot(PlayerBankSnapshot s) { snapshot = s; }

    @Override
    public void setInventoryShown(boolean shown) {
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        if (player.level().isClientSide() || !away.isEmpty()) return true;
        return player.level().getBlockState(pos).getBlock() instanceof PlayerBankBranchBlock && player.isWithinBlockInteractionRange(pos, 4.0);
    }
}
