package sk.realms.civilization.client;

import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.civilization.menu.FolkMenu;
import sk.realms.civilization.net.FolkSnapshot;
import sk.realms.civilization.net.FolkSnapshot.Known;
import sk.realms.civilization.net.FolkSnapshot.Life;
import sk.realms.civilization.net.FolkSnapshot.Talk;
import sk.realms.economy.client.LedgerScreen;
import sk.realms.economy.client.PersonScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Say;

/** Okno „Ľudia a ty“: vľavo zoznam, vpravo jeden človek alebo jedna reč a dôvod. */
public class FolkScreen extends LedgerScreen<FolkMenu> {
    private static final int ROWS = 5, BAR = 60;
    private int pick, page;

    public FolkScreen(FolkMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "folk"); }

    public static void updated() {
        if (Minecraft.getInstance().screen instanceof FolkScreen screen) screen.refreshView();
    }

    @Override protected Component tr(String key, Object... args) { return Component.translatable("realms_civilization.folk." + key, args); }
    @Override protected Skin skin() { return Skin.CITY; }
    @Override protected List<Component> tabs() { return List.of(tr("tab.known"), tr("tab.talk"), tr("tab.lives")); }
    @Override protected boolean loaded() { return menu.view() != null; }
    @Override protected long balance() { return 0; }
    @Override protected Status message() { return null; }

    @Override
    protected List<Chip> chips() {
        FolkSnapshot.View v = menu.view();
        return v == null || v.known == 0 ? List.of() : List.of(new Chip(tr("chip", v.known, percent(v.trust)), Ui.HEADER_TEXT));
    }

    @Override
    protected void beforeTabChange(int from, int to) {
        super.beforeTabChange(from, to);
        pick = 0;
        page = 0;
    }

    private static String percent(int v) { return (v < 0 ? "−" + -v : String.valueOf(v)) + " %"; }

    private int count(int tab) { return tab == 0 ? menu.view().people.size() : tab == 1 ? menu.view().talks.size() : menu.view().lives.size(); }

    @Override
    protected void widgets(int tab) {
        FolkSnapshot.View v = menu.view();
        String id = tab == 0 ? card(at(v.people, pick)) : tab == 1 ? card(at(v.talks, pick)) : card(at(v.lives, pick));
        if (!id.isEmpty()) main = primary(PW, tr("card"), () -> PersonScreen.open(UUID.fromString(id)));
    }

    private static String card(Known k) { return k == null || !k.card() ? "" : k.id(); }
    private static String card(Talk t) { return t == null || !t.card() ? "" : t.id(); }
    private static String card(Life l) { return l == null || !l.card() ? "" : l.id(); }

    @Override
    protected void drawLoaded(GuiGraphicsExtractor g, int tab) {
        int n = count(tab);
        if (n == 0) {
            empty(g, tr("none." + tab));
            return;
        }
        int p = pager(g, page, n, ROWS, Ui.TOP + ROWS * 26, i -> pick(() -> {
            page = i;
            pick = i * ROWS;
        }));
        for (int i = p * ROWS; i < Math.min(n, (p + 1) * ROWS); i++) {
            int at = i, y = Ui.TOP + (i - p * ROWS) * 26;
            Runnable go = () -> pick(() -> pick = at);
            FolkSnapshot.View v = menu.view();
            if (tab == 0) {
                Known k = v.people.get(i);
                two(g, y, Folk.name(k.name()).getString(), role(k.role()), percent(k.trust()), "", k.trust() < 0 ? Ui.RED : Ui.GREEN, Ui.INK_SOFT, i == pick, go);
            } else if (tab == 1) {
                Talk t = v.talks.get(i);
                two(g, y, t.mine() ? tr("talk.you").getString() : Folk.name(t.about()).getString(), Say.text(t.text()).getString(), String.valueOf(t.known()), "", t.good() ? Ui.GREEN : Ui.INK, Ui.INK_SOFT, i == pick, go);
            } else {
                Life l = v.lives.get(i);
                two(g, y, Folk.name(l.name()).getString(), l.goal().isEmpty() ? role(l.role()) : Say.text(l.goal()).getString(), l.goal().isEmpty() || l.percent() == 0 ? "" : percent(l.percent()), "", Ui.INK, Ui.INK_SOFT, i == pick, go);
            }
        }
        if (tab == 0) known(g, at(menu.view().people, pick));
        else if (tab == 1) talk(g, at(menu.view().talks, pick));
        else life(g, at(menu.view().lives, pick));
    }

    private static String role(String key) { return key.isEmpty() ? "" : Component.translatable(key).getString(); }

    private int say(GuiGraphicsExtractor g, Component text, int y, int color, int lines) { return y + Ui.wrap(g, font, text, RX0, y, PW, color, lines) + 5; }

    private int part(GuiGraphicsExtractor g, String key, int y) {
        label(g, tr(key), RX0, y);
        return y + 12;
    }

    private void both(GuiGraphicsExtractor g, String name, int v, int y) {
        Ui.text(g, font, tr(name), RX0, y, PW - BAR - 40, Ui.INK);
        Ui.bar(g, RX0 + PW - BAR - 34, y + 1, BAR, 6, Math.abs(v) / 100.0, v < 0 ? Ui.RED : Ui.GREEN);
        Ui.textRight(g, font, percent(v), RX1, y, v < 0 ? Ui.RED : Ui.INK_SOFT);
    }

    private void known(GuiGraphicsExtractor g, Known k) {
        int y = Ui.RTOP;
        Ui.bold(g, font, Folk.name(k.name()), RX0, y, PW, Ui.INK);
        if (!k.role().isEmpty()) Ui.text(g, font, k.place().isEmpty() ? Component.translatable(k.role()) : Component.translatable(k.role()).append(" · " + k.place()), RX0, y + 11, PW, Ui.INK_SOFT);
        both(g, "trust", k.trust(), y + 27);
        both(g, "affection", k.affection(), y + 38);
        y += 55;
        if (!k.back().isEmpty()) y = say(g, tr("back." + k.back()), y, Ui.STAMP, 2);
        if (!k.why().isEmpty()) {
            y = part(g, "why", y);
            Component when = k.ago() <= 0 ? common("today") : Component.translatable("realms_economy.mind.ago", days(k.ago()));
            y = say(g, Component.translatable(k.why()).append(" · ").append(when), y, Ui.INK, 2);
        }
        if (!k.feels().isEmpty()) {
            y = part(g, "feels", y);
            y = say(g, Component.translatable(k.feels()), y, Ui.INK, 1);
        }
        if (!k.heard().isEmpty()) {
            y = part(g, "heard", y);
            y = say(g, Component.literal("„").append(Say.text(k.heard())).append("“"), y, Ui.STAMP, 3);
            if (!k.from().isEmpty() && y < Ui.ACTION_Y - 12) say(g, tr("from", Folk.name(k.from())), y - 3, Ui.INK_SOFT, 1);
        }
    }

    private void talk(GuiGraphicsExtractor g, Talk t) {
        int y = Ui.RTOP;
        Ui.bold(g, font, t.mine() ? tr("talk.you") : Folk.name(t.about()), RX0, y, PW, Ui.INK);
        y = say(g, Component.literal("„").append(Say.text(t.text())).append("“"), y + 14, Ui.STAMP, 4) + 4;
        right(g, tr("talk.known"), String.valueOf(t.known()), y, Ui.INK);
        right(g, tr("talk.fresh"), t.ago() <= 0 ? common("today").getString() : days(t.ago()), y + 12, Ui.INK);
        y += 30;
        // Pravdu pozná hráč len o sebe.
        if (t.mine()) y = say(g, tr("talk.stage." + t.stage()), y, Ui.INK_SOFT, 3);
        if (t.mine()) say(g, tr(menu.view().shunned ? "talk.shunned" : t.good() ? "talk.good" : "talk.bad"), y, Ui.INK_SOFT, 4);
    }

    private void life(GuiGraphicsExtractor g, Life l) {
        int y = Ui.RTOP;
        Ui.bold(g, font, Folk.name(l.name()), RX0, y, PW, Ui.INK);
        if (!l.role().isEmpty()) Ui.text(g, font, Component.translatable(l.role()), RX0, y + 11, PW, Ui.INK_SOFT);
        y = part(g, "goal", y + 28);
        if (l.goal().isEmpty()) y = say(g, Component.translatable("realms_economy.mind.goal.closed", sk.realms.economy.mind.PersonTalk.OPEN), y, Ui.INK_SOFT, 3);
        else {
            y = say(g, Say.text(l.goal()), y, Ui.INK, 3);
            if (l.percent() > 0) {
                Ui.bar(g, RX0, y, PW, 5, l.percent() / 100.0, Ui.BRASS);
                y += 11;
            }
        }
        y = part(g, "story", y + 2);
        if (l.steps().isEmpty()) say(g, Component.translatable("realms_economy.mind.story.none"), y, Ui.INK_SOFT, 3);
        for (String s : l.steps()) if (y < Ui.ACTION_Y - 22) y = say(g, Say.text(s), y, Ui.INK, 2) - 1;
    }
}
