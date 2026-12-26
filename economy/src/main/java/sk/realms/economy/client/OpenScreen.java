package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.menu.CommerceMenu;
import sk.realms.economy.net.CommerceRequest;
import sk.realms.economy.net.CommerceSnapshot.Firm;
import sk.realms.economy.net.CommerceSnapshot.Open;
import sk.realms.economy.net.CommerceSnapshot.View;

/** „Čo si otvoríš?“: 26 podnikov po skupinách, karta s tým, čo v ňom hráč robí, meno a jedno tlačidlo s cenou. */
public class OpenScreen extends WideScreen {
    private static final int GAP = 3;
    private CompanyType on = CompanyType.BAKERY;
    private String name = "";
    private @Nullable EditBox nameBox;

    public OpenScreen(CommerceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, "open");
        name = suggest();
    }

    private String suggest() {
        String[] all = Trades.text(on, "names").split("\\|");
        return all[new java.util.Random().nextInt(all.length)];
    }

    /** Vyberie podnik (aj pre snímky). */
    public void choose(CompanyType t) {
        on = t;
        name = suggest();
        changed();
    }

    /** Napíše meno (pre snímky). */
    public void call(String text) {
        name = text;
        changed();
    }

    public void found() { send(CommerceRequest.FOUND, name, on.ordinal(), 0, 0); }

    private @Nullable Open open(CompanyType t) {
        for (Open o : view().open) if (o.type().equals(t.name())) return o;
        return null;
    }

    private int side() { return Math.max(132, Math.min(176, (x1 - x0) * 34 / 100)); }

    private int cx() { return x1 - side(); }

    @Override protected int wide() { return 600; }

    @Override
    protected void wide(View v) {
        Open o = open(on);
        if (o == null) return;
        nameBox = addRenderableWidget(new EditBox(font, gx(cx() + 8), gy(bottom - 42), side() - 16, 16, tr("name")));
        nameBox.setMaxLength(32);
        nameBox.setValue(name);
        nameBox.setResponder(s -> {
            name = s;
            main.active = ready(o);
        });
        long all = o.price() + o.capital();
        main = button(cx() + 8, bottom - 22, side() - 16, 18, all == 0 ? tr("go_free") : tr("go", money(all)), UiButton.Kind.PRIMARY, this::found);
        main.active = ready(o);
    }

    private boolean ready(Open o) { return name.trim().length() >= 3 && view().balance >= o.price() + o.capital(); }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (nameBox != null && AmountInput.consumesKey(nameBox, event)) return true;
        return super.keyPressed(event);
    }

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        if (loaded()) g.fill(cx(), top - 34, x1, bottom + 2, DARK);
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        Ui.title(g, font, tr("title"), x0, top - 25, cx() - x0 - 8, Ui.INK);
        Ui.text(g, font, tr("all"), x0, top - 11, cx() - x0 - 8, Ui.INK_SOFT);
        int y = top + 4, rows = Trades.GROUPS.size() + (v.firms.isEmpty() ? 0 : 1), h = Math.min(40, (bottom - y - (rows - 1) * GAP) / rows), label = 46;
        int w = (cx() - 8 - x0 - label - 5 * GAP) / 6;
        if (!v.firms.isEmpty()) {
            // Pult v novej ulici: k podniku, ktorý už hráč má.
            Ui.wrap(g, font, tr("mine"), x0, y + 4, label - 4, Ui.INK_SOFT, 2);
            for (int i = 0; i < Math.min(3, v.firms.size()); i++) {
                Firm f = v.firms.get(i);
                int x = x0 + label + i * 2 * (w + GAP);
                card(g, x, y, 2 * w + GAP, h, false, () -> send(CommerceRequest.OPEN_SHOP, f.id(), 0, 0, 0));
                Ui.snug(g, font, f.name(), x + w + GAP / 2, y + h / 2 - 9, 2 * w - 6, Ui.INK, Ui.BOLD);
                Ui.snug(g, font, tr("add_counter").getString(), x + w + GAP / 2, y + h / 2 + 2, 2 * w - 6, skin().accent(), Ui.BODY);
            }
            y += h + GAP;
        }
        for (Trades.Group group : Trades.GROUPS) {
            Ui.wrap(g, font, tr("group." + group.key()), x0, y + h / 2 - 5, label - 4, Ui.INK_SOFT, 2);
            for (int i = 0; i < group.types().size(); i++) {
                CompanyType t = group.types().get(i);
                int x = x0 + label + i * (w + GAP), k = Math.min(16, h - 14);
                boolean sel = t == on, hot = card(g, x, y, w, h, sel, () -> choose(t));
                pic(g, Trades.icon(t), x + (w - k) / 2, y + (hot && !sel ? 2 : 3), k, k);
                Ui.snug(g, font, Trades.name(t), x + w / 2, y + h - 11, w - 3, sel ? Ui.OUTLINE : Ui.INK, Ui.BODY);
            }
            y += h + GAP;
        }
        about(g, v);
    }

    private void about(GuiGraphicsExtractor g, View v) {
        int x = cx() + 8, w = side() - 16, y = top - 26;
        pic(g, Trades.icon(on), x, y, 20, 20);
        Ui.title(g, font, Component.literal(Trades.name(on)), x + 25, y + 6, w - 25, Ui.INK);
        y += 27;
        Ui.text(g, font, tr("what"), x, y, w, skin().accent());
        y += 12;
        for (int i = 1; i <= 3; i++) {
            Ui.bold(g, font, Component.literal(Trades.text(on, "do" + i)), x, y, w, Ui.INK);
            y += 10 + Ui.wrap(g, font, Component.literal(Trades.text(on, "do" + i + ".text")), x, y + 10, w, Ui.INK_SOFT, 2) + 3;
        }
        Ui.rule(g, x, x + w, y + 1);
        y += 6;
        y += Ui.wrap(g, font, tr("ruin", Trades.text(on, "ruin")), x, y, w, 0xFFF0B4A0, Math.max(1, Math.min(3, (bottom - 58 - y) / Ui.LINE))) + 6;
        // Budova, v akej taký podnik býva; vyplní, čo ostalo voľné.
        int room = Math.min(bottom - 60 - y, w * 240 / 400);
        if (room >= 34) {
            float wide = Math.min(0.5F, (float) w / room * 240 / 528 / 2), tall = Math.min(0.5F, (float) room / w * 528 / 240 / 2);
            g.blit(Trades.house(on), x, y, x + w, y + room, 0.5F - wide, 0.5F + wide, 0.5F - tall, 0.5F + tall);
        }
        Status said = status();
        Open o = open(on);
        if (said != null && !said.ok()) Ui.snug(g, font, said.text().getString(), x + w / 2, bottom - 53, w, Ui.RED, Ui.BODY);
        else if (o != null && o.price() + o.capital() > v.balance) Ui.snug(g, font, tr("short", money(o.price() + o.capital() - v.balance)).getString(), x + w / 2, bottom - 53, w, Ui.RED, Ui.BODY);
        else Ui.label(g, font, tr("name"), x, bottom - 51, w, Ui.INK_SOFT);
    }
}
