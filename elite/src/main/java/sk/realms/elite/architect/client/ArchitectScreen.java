package sk.realms.elite.architect.client;

import static sk.realms.elite.architect.client.ArchitectClient.draw;
import static sk.realms.elite.architect.client.ArchitectClient.icon;
import static sk.realms.elite.architect.client.ArchitectClient.tr;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Trait;
import sk.realms.elite.architect.Architect;
import sk.realms.elite.architect.Architect.Command;
import sk.realms.elite.architect.Architect.Power;
import sk.realms.elite.architect.ArchitectMenu;
import sk.realms.elite.architect.ArchitectMenu.Feel;
import sk.realms.elite.architect.ArchitectMenu.Inside;
import sk.realms.elite.architect.ArchitectMenu.Memo;
import sk.realms.elite.architect.ArchitectNetwork;
import sk.realms.elite.architect.ArchitectNetwork.Action;
import sk.realms.elite.architect.Dream;

/** Mesto mysle: vľavo mysle, ktoré Architekt pozná, vpravo tri vrstvy tej vybranej; ďalej jej spomienky, sny, moci a ovládanie. */
public class ArchitectScreen extends FramedScreen<ArchitectMenu> {
    public static final int TAB_HEAD = ArchitectMenu.HEAD, TAB_MEMORIES = ArchitectMenu.MEMORIES, TAB_DREAMS = ArchitectMenu.DREAMS, TAB_POWERS = 3, TAB_HOW = 4;
    private static final Skin S = Skin.MIND;
    private static final int PW = Ui.PAGE_W, CARD = 57, ROW = 17, MEMORIES = 8, OPTION = 26, OPTIONS = 5, OPTION_Y = 69, FEELINGS = 3;
    private static final int TEAL = 0xFF35DCD6, AMBER = 0xFFFFA24A, WHITE = 0xFFFFFFFF, BAD = 0xFFFF7A4C;
    private ArchitectMenu.@Nullable View shown;
    private int page, memory, lie;
    private String about = "";
    private Dream.Part part = Dream.Part.MOTIF;

    public ArchitectScreen(ArchitectMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private void send(Action action, int number, String text) { ClientPacketDistributor.sendToServer(new ArchitectNetwork.Request(menu.containerId, action.ordinal(), number, text)); }

    private void send(Action action, int number) { send(action, number, ""); }

    @Override
    protected Skin skin() { return S; }

    @Override
    protected List<Component> tabs() { return List.of(tr("tab.head"), tr("tab.memories"), tr("tab.dreams"), tr("tab.powers"), tr("tab.how")); }

    @Override
    protected Component subtitle() { return tab() == TAB_MEMORIES && chosen() != null ? Folk.name(chosen().name) : super.subtitle(); }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (menu.view() == shown) return;
        boolean first = shown == null;
        shown = menu.view();
        if (first && shown.tab != tab()) selectTab(shown.tab);
        else rebuildWidgets();
    }

    @Override
    protected void beforeTabChange(int from, int to) { page = 0; }

    private ArchitectMenu.@Nullable Row chosen() {
        ArchitectMenu.View v = menu.view();
        if (v != null) for (ArchitectMenu.Row r : v.minds) if (r.id.equals(v.chosen)) return r;
        return null;
    }

    private @Nullable Memo memo(Inside in) {
        for (Memo m : in.memories) if (m.id == memory) return m;
        return in.memories.isEmpty() ? null : in.memories.getFirst();
    }

    private static int cardX(int i) { return i < 3 ? Ui.LX0 : Ui.RX0; }

    private static int cardY(int i) { return i < 3 ? Ui.TOP - 1 + i * (CARD + 1) : Ui.RTOP + 8 + (i - 3) * (CARD + 3); }

    private static int rowY(int i) { return Ui.TOP + i * ROW; }

    private static int feelY(int i) { return 72 + i * 14; }

    /** Celá veta sna; motív s čiarkou je vedľajšia veta, ktorú treba uzavrieť. */
    static Component dream(Dream d) {
        Component motif = tr("dream.motif." + d.motif());
        MutableComponent c = Component.empty().append(motif).append(motif.getString().contains(",") ? ", " : " ").append(tr("dream.place." + d.place())).append(". ");
        return c.append(tr("dream.plot." + d.plot())).append(" ").append(tr("dream.end." + d.end()));
    }

    // ------------------------------------------------------------------ prvky

    @Override
    protected void initTab(int tab) {
        ArchitectMenu.View v = menu.view();
        if (v == null) return;
        Inside in = v.inside;
        switch (tab) {
            case TAB_HEAD -> {
                if (in == null) return;
                button(Ui.LX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr("head.forget"), UiButton.Kind.SECONDARY, () -> send(Action.FORGET, 0));
                boolean free = !in.owned && !in.tuned;
                for (int i = 0; i < Math.min(FEELINGS, in.feelings.size()); i++) {
                    Feel f = in.feelings.get(i);
                    button(Ui.RX1 - 29, feelY(i) - 1, 14, 12, Component.literal("−"), UiButton.Kind.SECONDARY, () -> send(Action.TUNE_DOWN, f.emotion)).active = free && !f.held;
                    button(Ui.RX1 - 14, feelY(i) - 1, 14, 12, Component.literal("+"), UiButton.Kind.SECONDARY, () -> send(Action.TUNE_UP, f.emotion)).active = free && !f.held;
                }
            }
            case TAB_MEMORIES -> {
                if (in != null) initMemories(v, in);
            }
            case TAB_DREAMS -> initDreams(v);
            case TAB_POWERS -> {
                for (Power p : Power.values()) {
                    int i = p.ordinal();
                    button(cardX(i) + PW - 55, cardY(i) + 4, 51, 12, tr(i == v.selected ? "powers.chosen" : "powers.choose"), UiButton.Kind.SECONDARY, () -> send(Action.SELECT, i)).selected(i == v.selected);
                }
                int i = Power.ORDER.ordinal();
                for (Command c : Command.values())
                    button(cardX(i) + 42 + c.ordinal() * 44, cardY(i) + CARD - 15, 42, 12, tr("command." + c.key() + ".short"), UiButton.Kind.SECONDARY, () -> send(Action.COMMAND, c.ordinal())).selected(c.ordinal() == v.command);
            }
            default -> { }
        }
    }

    private void initMemories(ArchitectMenu.View v, Inside in) {
        pager(in.memories.size(), MEMORIES, 0);
        Memo m = memo(in);
        if (m != null) {
            boolean undo = m.locked || m.altered && m.left > 0;
            button(Ui.RX0, 74, PW, 14, tr(undo ? m.locked ? "memories.unlock" : "memories.remove" : "memories.lock"), UiButton.Kind.SECONDARY, () -> send(undo ? Action.UNLOCK : Action.LOCK, m.id))
                    .active = !in.owned && (undo || !in.lock && !m.altered);
        }
        int half = (PW - 4) / 2;
        for (int i = 0; i < Architect.FALSE.length; i++) {
            int k = i;
            button(Ui.RX0 + i % 2 * (half + 4), 106 + i / 2 * 15, half, 14, tr("lie." + Architect.FALSE[i].name().toLowerCase(java.util.Locale.ROOT)), UiButton.Kind.SECONDARY, () -> {
                lie = k;
                rebuildWidgets();
            }).selected(i == lie);
        }
        if (v.minds.stream().noneMatch(r -> r.id.equals(about)) || about.equals(v.chosen)) about = "";
        int n = 0, third = (PW - 4) / 3;
        about(tr("memories.me"), "", n++, third);
        for (ArchitectMenu.Row r : v.minds) if (!r.id.equals(v.chosen) && n < 6) about(first(r.name, third - 8), r.id, n++, third);
        button(Ui.RX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr(in.plant ? "memories.full" : "memories.plant"), UiButton.Kind.PRIMARY, () -> send(Action.PLANT, lie, about)).active = !in.owned && !in.plant;
    }

    private void about(Component name, String id, int i, int w) {
        button(Ui.RX0 + i % 3 * (w + 2), 148 + i / 3 * 15, w, 14, name, UiButton.Kind.SECONDARY, () -> {
            about = id;
            rebuildWidgets();
        }).selected(id.equals(about));
    }

    /** Celé meno, a keď sa na tlačidlo nezmestí, len krstné. */
    private Component first(String name, int w) {
        Component full = Folk.name(name);
        String s = full.getString();
        int cut = s.indexOf(' ');
        return cut < 0 || Ui.width(font, s, Ui.BOLD) <= w ? full : Component.literal(s.substring(0, cut));
    }

    private void initDreams(ArchitectMenu.View v) {
        int quarter = (PW - 6) / 4, half = (PW - 4) / 2;
        for (Dream.Part p : Dream.Part.values()) button(Ui.LX0 + p.ordinal() * (quarter + 2), Ui.TOP, quarter, 13, tr("part." + p.key()), UiButton.Kind.SECONDARY, () -> {
            part = p;
            page = Dream.of(v.draft).get(p) / OPTIONS;
            rebuildWidgets();
        }).selected(p == part);
        pager(part.size, OPTIONS, 2);
        button(Ui.RX0, 164, half, 14, tr("dreams.random"), UiButton.Kind.SECONDARY, () -> send(Action.DREAM, minecraft.level.getRandom().nextInt(Dream.ALL)));
        button(Ui.RX0 + half + 4, 164, half, 14, tr("dreams.turn"), UiButton.Kind.SECONDARY, () -> {
            Dream d = Dream.of(v.draft);
            send(Action.DREAM, d.with(Dream.Part.END, d.end() + Dream.ENDS / 2).number());
        });
        Inside in = v.inside;
        button(Ui.RX0, 182, PW, 14, v.cityWait > 0 ? tr("dreams.city.wait", v.cityWait) : tr("dreams.city", in == null ? 0 : in.neighbours), UiButton.Kind.SECONDARY, () -> send(Action.CITY, 0)).active = in != null && v.cityWait == 0;
        ArchitectMenu.Row r = chosen();
        button(Ui.RX0, Ui.ACTION_Y, PW, Ui.ACTION_H, r == null ? tr("dreams.nobody") : tr("dreams.lay", first(r.name, 70)), UiButton.Kind.PRIMARY, () -> send(Action.LAY, 0)).active = in != null && !in.owned;
    }

    private void pager(int size, int rows, int gap) {
        int pages = Math.max(1, (size + rows - 1) / rows), half = (PW - 4) / 2;
        page = Math.clamp(page, 0, pages - 1);
        if (pages == 1) return;
        button(Ui.LX0, Ui.ACTION_Y + gap, half, Ui.ACTION_H, tr("back"), UiButton.Kind.SECONDARY, () -> turn(-1)).active = page > 0;
        button(Ui.LX0 + half + 4, Ui.ACTION_Y + gap, half, Ui.ACTION_H, tr("next"), UiButton.Kind.SECONDARY, () -> turn(1)).active = page < pages - 1;
    }

    private void turn(int by) {
        page += by;
        rebuildWidgets();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        ArchitectMenu.View v = menu.view();
        double x = event.x() - gx(0), y = event.y() - gy(0);
        if (v == null || x < Ui.LX0 || x >= Ui.LX1) return super.mouseClicked(event, twice);
        int row = (int) Math.floor((y - Ui.TOP) / ROW), option = (int) Math.floor((y - OPTION_Y) / OPTION);
        if (tab() == TAB_HEAD && row >= 0 && row < v.minds.size()) {
            send(Action.CHOOSE, 0, v.minds.get(row).id);
            return true;
        }
        if (tab() == TAB_MEMORIES && v.inside != null && row >= 0 && row < MEMORIES && page * MEMORIES + row < v.inside.memories.size()) {
            memory = v.inside.memories.get(page * MEMORIES + row).id;
            rebuildWidgets();
            return true;
        }
        if (tab() == TAB_DREAMS && option >= 0 && option < OPTIONS && page * OPTIONS + option < part.size) {
            send(Action.DREAM, Dream.of(v.draft).with(part, page * OPTIONS + option).number());
            return true;
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    protected @Nullable Status status() {
        ArchitectMenu.View v = menu.view();
        return v == null || v.message.isEmpty() ? null : new Status(Component.translatable(v.message), v.ok);
    }

    // ------------------------------------------------------------------ kresba

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        ArchitectMenu.View v = menu.view();
        if (v == null) return;
        Inside in = v.inside;
        if (tab == TAB_POWERS) for (int i = 0; i < Power.values().length; i++) S.card(g, cardX(i), cardY(i), cardX(i) + PW, cardY(i) + CARD, i == v.selected);
        if (tab == TAB_HEAD) for (int i = 0; i < v.minds.size(); i++) S.card(g, Ui.LX0, rowY(i), Ui.LX1, rowY(i) + ROW - 2, v.minds.get(i).id.equals(v.chosen));
        if (tab == TAB_HEAD && in != null) {
            layer(g, 20, 54, 0xFFF3EEE3, 0xFFD8D0C0);
            layer(g, 57, 113, 0xFF35DCD6, 0xFF16383F);
            layer(g, 116, 196, 0xFFC98A55, 0xFF2B1A14);
        }
        if (tab == TAB_MEMORIES && in != null) for (int i = 0; i < MEMORIES && page * MEMORIES + i < in.memories.size(); i++) S.card(g, Ui.LX0, rowY(i), Ui.LX1, rowY(i) + ROW - 2, in.memories.get(page * MEMORIES + i) == memo(in));
        if (tab == TAB_DREAMS) {
            for (int i = 0; i < OPTIONS && page * OPTIONS + i < part.size; i++) S.card(g, Ui.LX0, OPTION_Y + i * OPTION, Ui.LX1, OPTION_Y + (i + 1) * OPTION - 2, page * OPTIONS + i == Dream.of(v.draft).get(part));
            window(g, Dream.of(v.draft).nightmare());
        }
    }

    /** Vrstva mysle ako poschodie veže: okraj svojej farby, vnútri tma. */
    private static void layer(GuiGraphicsExtractor g, int y0, int y1, int edge, int face) {
        g.fill(Ui.RX0 - 3, y0, Ui.RX1 + 3, y1, 0xFF071216);
        g.fill(Ui.RX0 - 2, y0 + 1, Ui.RX1 + 2, y1 - 1, edge);
        g.fill(Ui.RX0 - 2, y0 + 3, Ui.RX1 + 2, y1 - 1, face);
        g.fill(Ui.RX0 - 2, y1 - 2, Ui.RX1 + 2, y1 - 1, 0x40000000);
    }

    /** Okno do sna: pekný má nočnú oblohu s ostrovom, zlý hnedú tmu s očami. */
    private static void window(GuiGraphicsExtractor g, boolean bad) {
        int x0 = Ui.RX0, y0 = Ui.RTOP - 1, x1 = Ui.RX1, y1 = 122, line = bad ? AMBER : TEAL;
        double now = (System.currentTimeMillis() % 1000000L) / 1000.0;
        g.fill(x0 - 2, y0 - 2, x1 + 2, y1 + 2, 0xFF071216);
        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, bad ? 0xFF8D5A35 : 0xFFF3EEE3);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, line);
        g.fillGradient(x0 + 2, y0 + 2, x1 - 2, y1 - 2, bad ? 0xFF120A08 : 0xFF0B1E3A, bad ? 0xFF3A1D10 : 0xFF1B5560);
        for (int i = 0; i < 40; i++) {
            int px = x0 + 5 + Math.floorMod(i * 7919, x1 - x0 - 12), py = y0 + 5 + Math.floorMod(i * 5407, 88);
            int glow = 60 + (int) (90 * Math.max(0, Math.sin(now * 1.3 + i * 2.3)));
            g.fill(px, py, px + (i % 7 == 0 ? 2 : 1), py + (i % 7 == 0 ? 2 : 1), glow << 24 | (bad ? 0xFFA24A : 0xD8FFFB));
        }
        // Dolu buď ostrov s domom, alebo oči, ktoré občas žmurknú.
        int cx = (x0 + x1) / 2, by = y1 - 4;
        if (bad) for (int i = 0; i < 4; i++) {
            int ex = x0 + 24 + i * 40, open = (now * 0.7 + i * 1.7) % 5 < 0.25 ? 1 : 4;
            for (int s = 0; s < 2; s++) g.fill(ex + s * 9, by - 7 - i % 2 * 3 - open / 2, ex + s * 9 + 5, by - 7 - i % 2 * 3 + open - open / 2, 0xD0FFA24A);
        } else {
            int up = (int) Math.round(Math.sin(now * 0.9) * 1.5);
            for (int k = 0; k < 6; k++) g.fill(cx - 26 + k * 4, by - 7 + k + up, cx + 26 - k * 4, by - 6 + k + up, k == 0 ? 0xFFF3EEE3 : 0xFFC98A55);
            g.fill(cx - 6, by - 14 + up, cx + 4, by - 7 + up, 0xFFF3EEE3);
            for (int k = 0; k < 4; k++) g.fill(cx - 8 + k, by - 15 - k + up, cx + 6 - k, by - 14 - k + up, 0xFFC98A55);
            g.fill(cx - 3, by - 11 + up, cx, by - 7 + up, 0xFFFFD873);
        }
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        ArchitectMenu.View v = menu.view();
        if (v == null) return;
        switch (tab) {
            case TAB_HEAD -> head(g, v);
            case TAB_MEMORIES -> memories(g, v);
            case TAB_DREAMS -> dreams(g, v);
            case TAB_POWERS -> {
                for (Power p : Power.values()) {
                    int x = cardX(p.ordinal()), y = cardY(p.ordinal());
                    draw(g, icon(p.key()), x + 5, y + 6, 32, -1);
                    Ui.bold(g, font, tr("power." + p.key()), x + 42, y + 6, PW - 97, WHITE);
                    Ui.wrap(g, font, tr("power." + p.key() + ".text"), x + 42, y + 18, PW - 46, S.ink(), 2);
                    if (p != Power.ORDER) Ui.label(g, font, p.lasts > 0 ? tr("powers.lasts", p.lasts, tr("powers.wait", p.wait)) : tr("powers.wait", p.wait), x + 42, y + CARD - 13, PW - 46, S.inkSoft());
                }
            }
            default -> how(g, v);
        }
    }

    private void empty(GuiGraphicsExtractor g) { Ui.wrap(g, font, tr("empty", ArchitectClient.KEY.getTranslatedKeyMessage()), Ui.LX0, Ui.TOP + 4, PW, S.ink(), 7); }

    private void head(GuiGraphicsExtractor g, ArchitectMenu.View v) {
        if (v.minds.isEmpty()) empty(g);
        for (int i = 0; i < v.minds.size(); i++) {
            ArchitectMenu.Row r = v.minds.get(i);
            int y = rowY(i);
            draw(g, ArchitectClient.feeling(r.emotion), Ui.LX0 + 4, y, 15, -1);
            Ui.bold(g, font, Folk.name(r.name), Ui.LX0 + 23, y + 3, PW - 68, r.id.equals(v.chosen) ? WHITE : S.ink());
            if (r.touched) draw(g, icon("beneath"), Ui.LX1 - 42, y + 1, 13, -1);
            Ui.labelRight(g, font, r.resistance + " %", Ui.LX1 - 5, y + 4, r.resistance >= Architect.FIRM ? AMBER : S.accent());
        }
        ArchitectMenu.Row r = chosen();
        Inside in = v.inside;
        if (r == null || in == null) return;
        int x = Ui.RX0 + 2, w = PW - 4;
        // Navonok: meno, vek, práca.
        draw(g, icon("outside"), x, 28, 20, -1);
        Ui.bold(g, font, Folk.name(r.name), x + 25, 27, w - 26, 0xFF13262D);
        Component role = in.role.isEmpty() ? tr("head.nobody") : Component.translatable(in.role);
        Ui.label(g, font, tr("head.age", in.age, role), x + 25, 39, w - 26, 0xFF4B5A5C);
        // Vedomie: čo práve cíti.
        Ui.label(g, font, tr("head.mind"), x, 62, 90, TEAL);
        Ui.labelRight(g, font, tr("head.resist", r.resistance).getString(), Ui.RX1 - 2, 62, r.resistance >= Architect.FIRM ? AMBER : S.inkSoft());
        if (in.feelings.isEmpty()) Ui.wrap(g, font, tr("head.calm"), x, 76, w, S.ink(), 2);
        for (int i = 0; i < Math.min(FEELINGS, in.feelings.size()); i++) {
            Feel f = in.feelings.get(i);
            int y = feelY(i);
            draw(g, ArchitectClient.feeling(f.emotion), x, y - 1, 12, -1);
            Ui.label(g, font, ArchitectClient.emotion(f.emotion), x + 15, y + 1, 60, WHITE);
            MindHud.meter(g, x + 76, y + 1, 33, 7, f.level, f.held ? 0xFFB57BFF : Emotion.values()[f.emotion].good ? TEAL : AMBER);
            Ui.labelRight(g, font, f.level + " %", Ui.RX1 - 33, y + 1, S.ink());
        }
        // Podvedomie: povaha, vzťahy a sen.
        Ui.label(g, font, tr("head.beneath"), x, 121, w, AMBER);
        for (Trait t : Trait.values()) {
            int i = t.ordinal(), tx = x + i % 2 * 88, y = 132 + i / 2 * 10;
            Ui.label(g, font, Component.translatable(t.key()), tx, y, 69, 0xFFE8D2BC);
            MindHud.meter(g, tx + 68, y + 1, 18, 5, in.traits[i], AMBER);
        }
        String tie = in.tieNames.isEmpty() ? tr("head.alone").getString() : tr("head.tie", Folk.name(in.tieNames.getFirst()), in.tieTrust.getFirst()).getString();
        Ui.label(g, font, Component.literal(tie), x, 174, w, 0xFFE8D2BC);
        Ui.label(g, font, in.owned ? tr("head.owned") : tr("head.dream", tr("dream.motif." + Dream.of(in.laid >= 0 ? in.laid : in.dream).motif())), x, 184, w, in.owned ? BAD : 0xFFE8D2BC);
    }

    private void memories(GuiGraphicsExtractor g, ArchitectMenu.View v) {
        Inside in = v.inside;
        if (in == null) {
            empty(g);
            return;
        }
        if (in.memories.isEmpty()) Ui.wrap(g, font, tr("memories.none"), Ui.LX0, Ui.TOP + 4, PW, S.ink(), 4);
        for (int i = 0; i < MEMORIES && page * MEMORIES + i < in.memories.size(); i++) {
            Memo m = in.memories.get(page * MEMORIES + i);
            int y = rowY(i);
            // Farebný prúžok hovorí, či je spomienka dobrá alebo zlá.
            g.fill(Ui.LX0 + 4, y + 3, Ui.LX0 + 7, y + ROW - 5, m.weight >= 0 ? TEAL : BAD);
            if (m.locked || m.altered) draw(g, icon(m.locked ? "lock" : "plant"), Ui.LX0 + 9, y + 1, 13, -1);
            int x = Ui.LX0 + (m.locked || m.altered ? 25 : 11);
            Ui.text(g, font, Component.translatable(m.key), x, y + 4, Ui.LX1 - 42 - x, m.locked ? S.inkOff() : WHITE);
            Ui.labelRight(g, font, tr(m.ago == 0 ? "today" : "ago", m.ago).getString(), Ui.LX1 - 5, y + 4, S.inkSoft());
        }
        Memo m = memo(in);
        if (m != null) {
            Ui.bold(g, font, Component.translatable(m.key), Ui.RX0, Ui.RTOP, PW, WHITE);
            Component what = m.locked ? tr("memories.locked", m.left) : m.altered && m.left > 0 ? tr("memories.false", m.left) : m.who.isEmpty() ? tr(m.weight >= 0 ? "memories.good" : "memories.bad") : tr("memories.who", Folk.name(m.who));
            Ui.wrap(g, font, what, Ui.RX0, Ui.RTOP + 13, PW, S.ink(), 3);
        }
        Ui.label(g, font, tr("memories.lie"), Ui.RX0, 95, PW, AMBER);
        Ui.label(g, font, tr("memories.about"), Ui.RX0, 138, PW, AMBER);
        Ui.label(g, font, tr("memories.week", Architect.HOLD), Ui.RX0, 184, PW, S.inkSoft());
    }

    private void dreams(GuiGraphicsExtractor g, ArchitectMenu.View v) {
        Dream d = Dream.of(v.draft);
        for (int i = 0; i < OPTIONS && page * OPTIONS + i < part.size; i++) {
            int k = page * OPTIONS + i, y = OPTION_Y + i * OPTION, x = Ui.LX0 + 6;
            boolean on = k == d.get(part);
            if (part == Dream.Part.MOTIF || part == Dream.Part.END) {
                draw(g, ArchitectClient.feeling((part == Dream.Part.MOTIF ? Dream.touches(k) : d.with(part, k).leaves()).ordinal()), x - 1, y + 3, 18, -1);
                x += 21;
            }
            Component c = tr("dream." + part.key() + "." + k);
            boolean one = font.split(Ui.in(Ui.BODY, c), Ui.LX1 - 4 - x).size() == 1;
            Ui.wrap(g, font, c, x, y + (one ? 8 : 2), Ui.LX1 - 4 - x, on ? WHITE : S.ink(), 2);
        }
        Ui.wrap(g, font, dream(d), Ui.RX0 + 9, Ui.RTOP + 7, PW - 18, WHITE, 6);
        Inside in = v.inside;
        int y = 129;
        draw(g, ArchitectClient.feeling(d.leaves().ordinal()), Ui.RX0, y, 18, -1);
        Component feel = ArchitectClient.emotion(d.leaves().ordinal());
        Ui.text(g, font, in == null ? tr("dreams.leaves.any", feel) : tr("dreams.leaves", feel, in.force), Ui.RX0 + 23, y + 1, PW - 23, WHITE);
        Ui.label(g, font, in == null ? tr("dreams.pick") : in.close ? tr("dreams.close") : tr("dreams.touch", ArchitectClient.emotion(Dream.touches(d.motif()).ordinal())), Ui.RX0 + 23, y + 12, PW - 23, in != null && in.close ? AMBER : S.inkSoft());
        if (in != null) Ui.label(g, font, in.laid >= 0 ? tr("dreams.laid") : tr("dreams.own"), Ui.RX0, 153, PW, in.laid >= 0 ? S.accent() : S.inkSoft());
    }

    private void how(GuiGraphicsExtractor g, ArchitectMenu.View v) {
        Ui.label(g, font, tr("how"), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        Ui.label(g, font, tr("how.limits"), Ui.RX0, Ui.RTOP, PW, AMBER);
        int y = Ui.TOP + 12;
        for (int i = 0; i < 9; i++) {
            if (i == 4) y = Ui.RTOP + 12;
            int x = i < 4 ? Ui.LX0 : Ui.RX0;
            Skin.diamond(g, x + 3, y + 4, 2, i < 4 ? TEAL : AMBER, WHITE);
            y += Ui.wrap(g, font, i == 0 ? tr("how.0", ArchitectClient.KEY.getTranslatedKeyMessage()) : tr("how." + i), x + 10, y, PW - 10, S.ink(), 4) + 5;
        }
        Ui.bold(g, font, tr("how.count", v.visited, v.built), Ui.RX0, Ui.ACTION_Y + 4, PW, WHITE);
    }
}
