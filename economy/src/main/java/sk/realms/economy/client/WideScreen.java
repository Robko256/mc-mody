package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.CommerceMenu;
import sk.realms.economy.net.CommerceSnapshot.View;
import sk.realms.economy.world.MarketService;

/** Okno cez celú obrazovku bez záložiek (docs/economy/59): podnik, výber podniku a večerná karta. Hore meno a peniaze, pod tým dva stĺpce. */
public abstract class WideScreen extends CommerceScreen {
    protected static final int CARD = 0x1CFFFFFF, HOT = 0x3CFFFFFF, SOFT = 0xFFC9CCD2, WHITE = 0xFFF1EFE9, DARK = 0xB00B0C10;
    /** Plocha okna v jeho súradniciach. */
    protected int x0, x1, top, bottom;
    private final long since = Util.getMillis();

    protected WideScreen(CommerceMenu menu, Inventory inventory, Component title, String prefix) { super(menu, inventory, title, prefix); }

    @Override protected boolean fullPage() { return true; }
    @Override protected Skin skin() { return Skin.SHOP; }
    @Override protected List<Component> tabs() { return List.of(title); }

    /** Najväčšia šírka obsahu. */
    protected int wide() { return 560; }

    protected void layout() {
        int w = Math.min(width, wide() + 28), h = Math.min(height, 330);
        x0 = (width - w) / 2 - leftPos + 14;
        x1 = x0 + w - 28;
        int y = (height - h) / 2 - topPos;
        top = y + 36;
        bottom = y + h - 10;
    }

    /** Koľko z nábehu okna už prešlo (0 až 1, spomaľuje). */
    protected float grown(int delay, int length) {
        float t = Math.max(0, Math.min(1, (Util.getMillis() - since - delay) / (float) length));
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        layout();
        skin().frame(g, 0xE4, 0xD8);
        super.extractBackground(g, mouseX, mouseY, a);
    }

    @Override
    protected void widgets(int tab, View v) {
        layout();
        wide(v);
    }

    protected abstract void wide(View v);

    protected void click() { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F)); }

    protected Runnable loud(Runnable action) {
        return () -> {
            click();
            action.run();
        };
    }

    /** Hlavička: čo okno je, vpravo peniaze hráča; pod nimi drobný riadok (dnešok alebo správa). */
    protected void header(GuiGraphicsExtractor g, String name, String under, String right, int tone) {
        Ui.title(g, font, Component.literal(name), x0, top - 25, x1 - x0 - 120, Ui.INK);
        if (!under.isEmpty()) Ui.text(g, font, under, x0, top - 11, x1 - x0 - 120, Ui.INK_SOFT);
        String all = money(view().balance);
        int w = Ui.width(font, all, Ui.BOLD);
        pic(g, HubPages.item(RealmsEconomy.MODID, "banknote_100"), x1 - w - 17, top - 27, 14, 14);
        Ui.boldRight(g, font, all, x1, top - 24, Ui.INK);
        Status said = status();
        if (said != null) {
            int sw = Math.min(x1 - x0, Ui.width(font, said.text().getString()) + 12);
            g.fill(x1 - sw, top - 14, x1, top - 1, 0xF0121317);
            Ui.text(g, font, said.text(), x1 - sw + 6, top - 12, sw - 12, said.ok() ? Ui.STAMP : Ui.RED);
        } else if (!right.isEmpty()) Ui.textRight(g, font, right, x1, top - 12, tone);
    }

    protected static void pic(GuiGraphicsExtractor g, Identifier art, int x, int y, int w, int h) { g.blit(art, x, y, x + w, y + h, 0, 1, 0, 1); }

    /** Ikona tovaru v ľubovoľnej veľkosti. */
    protected static void ware(GuiGraphicsExtractor g, String item, int x, int y, float size) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(size / 16F, size / 16F);
        g.item(new ItemStack(MarketService.item(item)), 0, 0);
        g.pose().popMatrix();
    }

    /** Karta, na ktorú sa dá kliknúť; vráti, či je nad ňou myš. */
    protected boolean card(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean on, Runnable action) {
        boolean hot = action != null && zone(x, y, w, h, loud(action));
        g.fill(x, y, x + w, y + h, on ? WHITE : hot ? HOT : CARD);
        return hot;
    }
}
