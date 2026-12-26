package sk.realms.economy.client;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.menu.CommerceMenu;
import sk.realms.economy.net.CommerceSnapshot.View;

/** Podnik, výber podniku a večerná karta: okno cez celú obrazovku (docs/economy/59). */
public abstract class WideScreen extends CommerceScreen {
    protected WideScreen(CommerceMenu menu, Inventory inventory, Component title, String prefix) { super(menu, inventory, title, prefix); }

    @Override protected boolean fullPage() { return true; }
    @Override protected Skin skin() { return Skin.SHOP; }
    @Override protected List<Component> tabs() { return List.of(title); }

    @Override
    protected void widgets(int tab, View v) {
        layout();
        wide(v);
    }

    protected abstract void wide(View v);
}
