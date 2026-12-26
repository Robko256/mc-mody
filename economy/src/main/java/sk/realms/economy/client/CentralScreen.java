package sk.realms.economy.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.CentralBookMenu;
import sk.realms.economy.net.CentralSnapshot;
import sk.realms.economy.net.CentralSnapshot.Bought;
import sk.realms.economy.net.HubRequest;
import sk.realms.economy.world.HubService.Target;

/** Appka centrálnej banky (docs/economy/59): peniaze lacné, bežné alebo drahé, veta guvernéra a štyri služby. Nič sa v nej nenastavuje. */
public class CentralScreen extends PageScreen<CentralBookMenu> {
    private static final String[] MOODS = {"cheap", "normal", "dear"};
    private int refreshed = -1;

    public CentralScreen(CentralBookMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "capp"); }

    @Override protected boolean loaded() { return menu.view() != null; }
    @Override protected long balance() { return menu.view().balance; }
    @Override protected Skin skin() { return Skin.BANK; }
    @Override protected int wide() { return 600; }

    @Override
    protected Status message() {
        CentralSnapshot.View v = menu.view();
        return v.message.isEmpty() ? null : new Status(Component.translatable(v.message, money(v.amount)), v.ok);
    }

    /** Čo appka urobí; server si všetko overí. */
    public static void send(String what) { ClientPacketDistributor.sendToServer(new HubRequest(Target.CENTRAL.ordinal(), what)); }

    @Override
    protected void containerTick() {
        super.containerTick();
        int now = System.identityHashCode(menu.view());
        if (now == refreshed) return;
        refreshed = now;
        refreshView();
    }

    private int rx() { return x0 + (x1 - x0) * 45 / 100; }
    private int card() { return Math.min(56, (bottom - top - 24) / 4); }

    @Override
    protected void widgets(int tab) {
        layout();
        CentralSnapshot.View v = menu.view();
        int y = top, h = card(), w = 62;
        for (int i = 0; i < Math.min(2, v.bought.size()); i++) {
            Bought b = v.bought.get(i);
            if (b.have() <= 0 || b.left() <= 0) continue;
            int by = y + (v.bought.size() == 1 ? h / 2 - 8 : 6 + i * (h / 2 - 2));
            button(x1 - w - 8, by, w, 16, tr("all", money(b.all())), UiButton.Kind.PRIMARY, () -> send("sell|" + b.item() + "|" + Math.min(b.have(), b.left())));
            button(x1 - w - 40, by, 28, 16, tr("one"), UiButton.Kind.SECONDARY, () -> send("sell|" + b.item() + "|1"));
        }
        y += h + 8;
        button(x1 - w - 8, y + h / 2 - 8, w, 16, tr("notes.go"), UiButton.Kind.SECONDARY, () -> send("notes"));
        y += h + 8;
        button(x1 - w - 8, y + h / 2 - 8, w, 16, v.box ? tr("box.go") : tr("box.rent", money(v.boxFee)), UiButton.Kind.SECONDARY, () -> send("box"));
        y += h + 8;
        if (v.help > 0) button(x1 - w - 8, y + h / 2 - 8, w, 16, tr("help.go", money(v.help)), UiButton.Kind.SECONDARY, () -> send("help"));
    }

    @Override
    protected void drawLoaded(GuiGraphicsExtractor g, int tab) {
        CentralSnapshot.View v = menu.view();
        header(g, tr("title").getString(), tr("under").getString(), "", Ui.INK);
        int w = rx() - x0 - 14, cell = (w - 8) / 3;
        Ui.big(g, font, tr("now").getString(), x0, top + 4, w, Ui.INK);
        for (int i = 0; i < 3; i++) {
            boolean on = i == v.mood;
            int x = x0 + i * (cell + 4), grow = on ? (int) (cell * grown(100, 450)) : 0;
            g.fill(x, top + 24, x + cell, top + 48, CARD);
            if (on) g.fill(x, top + 24, x + grow, top + 48, skin().accent());
            String s = tr("mood." + MOODS[i]).getString();
            Ui.bold(g, font, Component.literal(s), x + (cell - Ui.width(font, s, Ui.BOLD)) / 2, top + 32, cell, on ? 0xFF16181D : Ui.INK_SOFT);
        }
        g.fill(x0, top + 58, x0 + w, top + 124, WHITE);
        Ui.wrap(g, font, tr("say." + MOODS[v.mood], percent(v.rateBps)), x0 + 10, top + 68, w - 20, 0xFF1B1C20, 5);
        Ui.wrap(g, font, tr(v.next > 0 ? "next.up" : v.next < 0 ? "next.down" : "next.same", in(v.days)), x0, top + 132, w, Ui.INK_SOFT, 3);

        int y = top, h = card(), x = rx();
        for (int i = 0; i < 4; i++) g.fill(x, y + i * (h + 8), x1, y + i * (h + 8) + h, CARD);
        for (int i = 0; i < Math.min(2, v.bought.size()); i++) {
            Bought b = v.bought.get(i);
            int by = y + (v.bought.size() == 1 ? h / 2 - 8 : 6 + i * (h / 2 - 2));
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(b.item())));
            g.item(stack, x + 10, by);
            Ui.bold(g, font, stack.getHoverName(), x + 36, by - 1, 90, Ui.INK);
            Ui.text(g, font, b.left() <= 0 ? tr("full") : tr("price", money(b.price())), x + 36, by + 9, 100, b.left() <= 0 ? Ui.RED : Ui.INK_SOFT);
            if (b.have() <= 0) Ui.textRight(g, font, tr("have_none").getString(), x1 - 10, by + 4, Ui.INK_SOFT);
        }
        line(g, HubPages.item(RealmsEconomy.MODID, "banknote_100"), "notes", y + h + 8, null);
        line(g, HubPages.icon("key"), "box", y + 2 * (h + 8), null);
        line(g, HubPages.icon("coins"), "help", y + 3 * (h + 8), v.bank.isEmpty() ? tr("help.none") : v.owed > 0 ? tr("help.owed", money(v.owed)) : v.help <= 0 ? tr("help.fine", v.bank) : null);
    }

    private void line(GuiGraphicsExtractor g, Identifier art, String key, int y, Component other) {
        int x = rx(), m = y + card() / 2;
        pic(g, art, x + 9, m - 9, 18, 18);
        Ui.bold(g, font, tr(key), x + 36, m - 10, 150, Ui.INK);
        Ui.wrap(g, font, other == null ? tr(key + ".why") : other, x + 36, m + 1, x1 - x - 36 - (key.equals("help") && menu.view().help <= 0 ? 10 : 76), Ui.INK_SOFT, 2);
    }
}
