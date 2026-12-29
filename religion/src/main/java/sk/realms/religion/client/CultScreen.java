package sk.realms.religion.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.client.ui.UiButton.Kind;
import sk.realms.economy.mind.Folk;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.God;
import sk.realms.religion.core.Words;
import sk.realms.religion.menu.CultMenu;
import sk.realms.religion.menu.CultMenu.Row;
import sk.realms.religion.net.CultNetwork;
import sk.realms.religion.net.CultNetwork.Action;

/** Okno kultu: stav a peniaze, ľudia, pripravení a príkazy. Kým nie je pápež, len jeho výber. */
public class CultScreen extends FramedScreen<CultMenu> {
    public static final int TAB_CULT = 0, TAB_PEOPLE = 1, TAB_READY = 2, TAB_ORDERS = 3, TAB_ARCHIVE = CultMenu.ARCHIVE;
    private static final Skin[] SKINS = {Skin.ELITE, Skin.GRAVE_RED, Skin.OATH, Skin.RIFT, Skin.MASK};
    /** Kult ktorého boha okno ukazuje; pred prvou správou zo servera zakladateľa. */
    private God god = God.FOUNDER;
    /** Podklad portrétov, hore a dole. */
    private static final int[][] BACK = {{0xFF4A3D63, 0xFF2A2338}, {0xFF5E2A32, 0xFF2A1418}, {0xFF574527, 0xFF241C10}, {0xFF2B4478, 0xFF121C36}, {0xFF4C4C5A, 0xFF1A1A22}};
    private Skin S = SKINS[0];
    private static final int PW = Ui.PAGE_W, ROW = 16, PAGE = 8, FOUND = 27, CARD = 41, CELLS = 2;
    private static final String[] RANK = java.util.Arrays.stream(Cult.Rank.values()).map(r -> r.name().toLowerCase(java.util.Locale.ROOT)).toArray(String[]::new);
    private static final int BAD = 0xFFFF6B7D;
    private CultMenu.View shown;
    private int member, target, secret, page, crowd, files, cells;

    public CultScreen(CultMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private MutableComponent tr(String key, Object... args) { return Words.tr(god, key, args); }

    private void send(Action a, int number, String person) { ClientPacketDistributor.sendToServer(new CultNetwork.Request(menu.containerId, a.ordinal(), number, person)); }

    /** Zvolí riadok v zozname členov alebo cieľov (aj pre snímky). */
    public void pick(int row) {
        if (tab() == TAB_PEOPLE) member = row;
        else if (tab() == TAB_ARCHIVE) secret = row;
        else target = row;
        rebuildWidgets();
    }

    @Override
    protected Skin skin() { return S; }

    private boolean choosing() { return menu.view() != null && menu.view().level == 0; }

    @Override protected boolean ready() { return menu.view() != null; }

    @Override
    protected List<Component> tabs() {
        if (choosing()) return List.of(tr("tab.choose"));
        List<Component> l = new ArrayList<>(List.of(tr("tab.cult"), tr("tab.people"), tr("tab.ready"), tr("tab.orders")));
        if (menu.view() != null && menu.view().level > 2) l.add(tr("tab.archive"));
        return l;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (menu.view() != shown) {
            boolean first = shown == null;
            shown = menu.view();
            god = God.of(shown.seat);
            S = SKINS[god.ordinal()];
            if (first && shown.tab >= 0 && shown.tab < tabs().size()) selectTab(shown.tab);
            rebuildWidgets();
        }
    }

    private static Component name(Row r) { return Folk.name(r.name); }

    private MutableComponent role(Row r) { return r.rank == 0 && r.id.equals(Cult.popeId(god.seat)) ? tr("role.pope") : r.role.isEmpty() ? tr("role.none") : r.place.isEmpty() ? Component.translatable(r.role) : tr("role.at", Component.translatable(r.role), r.place); }

    private static String euro(long v) { return String.format(java.util.Locale.ROOT, "%,d €", v).replace(',', ' '); }

    private static Component emotion(Row r) { return Component.translatable(r.emotion); }

    private void portrait(GuiGraphicsExtractor g, String who, int x, int y, int h) {
        // Svetlejší podklad, aby tmavé rúcho nesplynulo so stranou.
        g.fillGradient(x, y, x + h * 8 / 9, y + h, BACK[god.ordinal()][0], BACK[god.ordinal()][1]);
        g.blit(RenderPipelines.GUI_TEXTURED, CultClient.id("textures/gui/" + god.art(who) + ".png"), x, y, 0, 0, h * 8 / 9, h, h * 8 / 9, h);
    }

    // ------------------------------------------------------------------ tlačidlá

    @Override
    protected void initTab(int tab) {
        CultMenu.View v = menu.view();
        if (v == null) return;
        if (choosing()) {
            primary(PW, tr("choose.take", euro(v.price)), () -> send(Action.FOUND, 0, "")).active = v.balance >= v.price;
            return;
        }
        switch (tab) {
            case TAB_CULT -> cultButtons(v);
            case TAB_PEOPLE -> {
                crowd = pager(crowd, v.members.size(), by -> {
                    crowd += by;
                    member = crowd * PAGE;
                });
                Row r = v.members.get(Math.min(member, v.members.size() - 1));
                button(Ui.RX0, 198, r.rank > 0 ? PW / 2 - 2 : PW, 14, tr("people.call"), Kind.SECONDARY, () -> send(Action.CALL, 0, r.id));
                if (r.rank > 0) {
                    button(Ui.RX0 + PW / 2 + 2, 198, PW / 2 - 2, 14, tr("people.pick"), Kind.SECONDARY, () -> send(Action.PICK, 0, r.id)).selected(r.picked).active = !r.silent;
                    button(Ui.RX0, 180, PW / 2 - 2, 16, tr("people.expel"), Kind.DANGER, () -> send(Action.EXPEL, 0, r.id));
                    button(Ui.RX0 + PW / 2 + 2, 180, PW / 2 - 2, 16, tr("people.promote"), Kind.SECONDARY, () -> send(Action.PROMOTE, 0, r.id)).active = r.rank > Math.max(1, 6 - v.level);
                    // Kardinál drží jednu zo štyroch mocí; vyberá sa priamo pri ňom.
                    if (r.rank == Cult.Rank.CARDINAL.ordinal()) for (Cult.Power p : Cult.Power.values()) {
                        UiButton b = button(Ui.RX0 + p.ordinal() * 44, 163, 43, 14, tr("power." + p.key()), Kind.SECONDARY, () -> send(Action.POWER, p.ordinal(), "")).selected(v.power == p.ordinal());
                        b.active = !r.silent && (v.power == p.ordinal() || v.powerWait == 0);
                        b.setTooltip(net.minecraft.client.gui.components.Tooltip.create(tr("power." + p.key() + ".text")));
                    }
                }
            }
            case TAB_READY -> readyButtons(v);
            case TAB_ARCHIVE -> archiveButtons(v);
            default -> orderButtons(v);
        }
    }

    /** Šípky pod zoznamom, len keď sa nezmestí na stranu; vráti platnú stranu. */
    private int pager(int now, int size, java.util.function.IntConsumer turn) {
        int pages = Math.max(1, Math.ceilDiv(size, PAGE)), at = Math.min(now, pages - 1);
        if (pages < 2) return at;
        button(Ui.LX0, 200, 40, 14, tr("orders.back"), Kind.SECONDARY, () -> step(turn, -1)).active = at > 0;
        button(Ui.LX1 - 40, 200, 40, 14, tr("orders.next"), Kind.SECONDARY, () -> step(turn, 1)).active = at < pages - 1;
        return at;
    }

    private void step(java.util.function.IntConsumer turn, int by) {
        turn.accept(by);
        rebuildWidgets();
    }

    private void archiveButtons(CultMenu.View v) {
        files = pager(files, v.secrets.size(), by -> {
            files += by;
            secret = files * PAGE;
        });
        if (v.secrets.isEmpty()) return;
        Row r = v.secrets.get(Math.min(secret, v.secrets.size() - 1));
        int x = Ui.RX0;
        for (Cult.Task t : god.tasks) {
            if (t == Cult.Task.SECRET) continue;
            int w = t == Cult.Task.FAVOUR ? 48 : t == Cult.Task.CALM ? 58 : 66;
            button(x, 180, w, 16, tr("task." + t.key()), Kind.SECONDARY, () -> send(Action.ORDER, t.ordinal(), r.id)).active = !r.busy && v.orders.size() < v.hands && v.balance >= v.order;
            x += w + 2;
        }
    }

    private void cultButtons(CultMenu.View v) {
        for (Cult.Freedom f : Cult.Freedom.values()) button(Ui.RX0 + f.ordinal() * 59, 129, 58, 14, tr("freedom." + f.name().toLowerCase(java.util.Locale.ROOT)), Kind.SECONDARY, () -> send(Action.FREEDOM, f.ordinal(), "")).selected(f.ordinal() == v.freedom);
        if (v.crypt < 0) {
            primary(PW, tr("cult.seal"), () -> send(Action.SEAL, 0, ""));
            return;
        }
        button(Ui.RX0, 180, 42, 16, tr("cult.rite"), Kind.SECONDARY, () -> send(Action.RITE, 0, "")).active = v.rite == 0 && v.here && v.dark;
        UiButton gather = button(Ui.RX0 + 112, 180, 64, 16, tr("cult.gather"), Kind.SECONDARY, () -> send(Action.GATHER, 0, ""));
        gather.active = v.gather;
        gather.setTooltip(net.minecraft.client.gui.components.Tooltip.create(tr("cult.gather.text")));
        button(Ui.RX0 + 45, 180, 64, 16, tr("cult.grant", euro(v.upkeep)), Kind.SECONDARY, () -> send(Action.GRANT, 0, "")).active = v.balance >= v.upkeep;
        if (v.level > 2 && v.city < 0) {
            primary(PW, tr("cult.seal.shop"), () -> send(Action.SEAL, 0, ""));
            return;
        }
        primary(PW, v.level >= Cult.LEVELS ? tr("cult.max") : tr("cult.up", euro(v.price)), () -> send(Action.LEVEL, 0, "")).active = v.up.isEmpty() && v.balance >= v.price;
    }

    private void readyButtons(CultMenu.View v) {
        cells = Math.min(cells, Math.ceilDiv(v.slots, CELLS) - 1);
        if (v.slots > CELLS) button(Ui.LX1 - 50, Ui.TOP - 4, 50, 13, tr("ready.more", cells + 1, Math.ceilDiv(v.slots, CELLS)), Kind.SECONDARY, () -> {
            cells = (cells + 1) % Math.ceilDiv(v.slots, CELLS);
            rebuildWidgets();
        });
        for (int i = 0; i < CELLS && cells * CELLS + i < v.subjects.size(); i++) {
            Row r = v.subjects.get(cells * CELLS + i);
            int y = Ui.TOP + 12 + i * CARD + 25;
            button(Ui.LX1 - 54, y, 50, 12, tr("ready.claim"), Kind.SECONDARY, () -> send(Action.CLAIM, 0, r.id)).active = r.ripe && v.here;
            button(Ui.LX1 - 108, y, 50, 12, tr("ready.drop"), Kind.SECONDARY, () -> send(Action.DROP, 0, r.id));
        }
        for (int i = 0; i < Math.min(2, v.chosen.size()); i++) {
            Row r = v.chosen.get(i);
            int y = 163 + i * 27;
            button(Ui.LX1 - 54, y, 50, 11, tr("ready.send"), Kind.SECONDARY, () -> send(Action.SEND, 0, r.id));
            button(Ui.LX1 - 54, y + 12, 50, 11, tr("ready.free"), Kind.SECONDARY, () -> send(Action.FREE, 0, r.id));
        }
        for (int i = 0; i < v.found.size(); i++) {
            Row r = v.found.get(i);
            button(Ui.RX1 - 60, Ui.RTOP + 12 + i * FOUND + 11, 57, 12, tr("ready.take"), Kind.SECONDARY, () -> send(Action.TAKE, 0, r.id)).active = v.crypt > 0 && v.subjects.size() < v.slots;
        }
    }

    private void orderButtons(CultMenu.View v) {
        page = pager(page, v.targets.size(), by -> {
            page += by;
            target = page * PAGE;
        });
        Row r = v.targets.isEmpty() ? null : v.targets.get(Math.min(target, v.targets.size() - 1));
        for (Cult.Task t : god.tasks)
            button(Ui.RX0, Ui.RTOP + 24 + god.tasks.indexOf(t) * 26, 66, 14, tr("task." + t.key()), Kind.SECONDARY, () -> send(Action.ORDER, t.ordinal(), r == null ? "" : r.id)).active = r != null && v.orders.size() < v.hands && v.balance >= v.order;
        // Noviny patria zakladateľovi, iný boh do nich nepíše.
        if (god == God.FOUNDER) for (int i = 0; i < CultMenu.INKS.size(); i++) {
            int n = i;
            boolean on = v.wish == i;
            // Druhý klik na zvolený pocit ho zruší.
            button(Ui.RX0 + i * 44, 198, 43, 14, tr("ink." + i), Kind.SECONDARY, () -> send(Action.INK, on ? -1 : n, "")).selected(on);
        }
    }

    /** Prvý riadok práve otvorenej strany zoznamu a koľko ich má celý. */
    private int top() { return PAGE * (tab() == TAB_PEOPLE ? crowd : tab() == TAB_ARCHIVE ? files : page); }

    private static int rows(CultMenu.View v, int tab) { return tab == TAB_PEOPLE ? v.members.size() : tab == TAB_ARCHIVE ? v.secrets.size() : v.targets.size(); }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        CultMenu.View v = menu.view();
        double x = event.x() - gx(0), y = event.y() - gy(0);
        if (v != null && !choosing() && x >= Ui.LX0 && x < Ui.LX1 && tab() != TAB_CULT && tab() != TAB_READY) {
            int i = (int) Math.floor((y - Ui.TOP - 12) / ROW), n = Math.min(PAGE, rows(v, tab()) - top());
            if (i >= 0 && i < n) {
                pick(top() + i);
                return true;
            }
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    protected @Nullable Status status() {
        CultMenu.View v = menu.view();
        return v == null || v.message.isEmpty() ? null : new Status(Component.translatable(v.message), v.ok);
    }

    // ------------------------------------------------------------------ kreslenie

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        CultMenu.View v = menu.view();
        if (v == null) return;
        if (choosing()) {
            for (int i = 0; i < 3; i++) S.card(g, Ui.RX0, Ui.RTOP + 12 + i * CARD, Ui.RX1, Ui.RTOP + 12 + i * CARD + CARD - 3, false);
            return;
        }
        switch (tab) {
            case TAB_PEOPLE -> chosen(g, Math.min(member, v.members.size() - 1) - top());
            case TAB_ARCHIVE -> {
                if (!v.secrets.isEmpty()) chosen(g, Math.min(secret, v.secrets.size() - 1) - top());
            }
            case TAB_READY -> {
                for (int i = 0; i < Math.min(CELLS, v.slots); i++) S.card(g, Ui.LX0, Ui.TOP + 12 + i * CARD, Ui.LX1, Ui.TOP + 12 + i * CARD + CARD - 2, cells * CELLS + i < v.subjects.size() && v.subjects.get(cells * CELLS + i).ripe);
                for (int i = 0; i < Math.min(2, v.chosen.size()); i++) S.card(g, Ui.LX0, 161 + i * 27, Ui.LX1, 161 + i * 27 + 26, true);
                for (int i = 0; i < v.found.size(); i++) S.card(g, Ui.RX0, Ui.RTOP + 12 + i * FOUND, Ui.RX1, Ui.RTOP + 12 + i * FOUND + FOUND - 2, false);
            }
            case TAB_ORDERS -> {
                if (!v.targets.isEmpty()) chosen(g, target - top());
            }
            default -> { }
        }
    }

    private void chosen(GuiGraphicsExtractor g, int at) { if (at >= 0 && at < PAGE) S.card(g, Ui.LX0, Ui.TOP + 12 + at * ROW, Ui.LX1, Ui.TOP + 12 + at * ROW + ROW - 1, true); }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        CultMenu.View v = menu.view();
        if (v == null) return;
        if (choosing()) choose(g, v);
        else switch (tab) {
            case TAB_CULT -> cult(g, v);
            case TAB_PEOPLE -> people(g, v);
            case TAB_READY -> ready(g, v);
            case TAB_ARCHIVE -> archive(g, v);
            default -> orders(g, v);
        }
    }

    private void choose(GuiGraphicsExtractor g, CultMenu.View v) {
        portrait(g, "pope", Ui.LX0 + (PW - 99) / 2, Ui.TOP - 2, 112);
        Ui.wrap(g, font, tr("choose.text"), Ui.LX0, Ui.TOP + 112, PW, S.ink(), 5);
        Ui.label(g, font, tr("choose.who"), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
        for (int i = 0; i < 3; i++) {
            int y = Ui.RTOP + 12 + i * CARD;
            Ui.bold(g, font, tr("choose." + i), Ui.RX0 + 5, y + 4, PW - 10, S.ink());
            Ui.wrap(g, font, tr("choose." + i + ".text"), Ui.RX0 + 5, y + 15, PW - 10, S.inkSoft(), 2);
        }
    }

    private int bar(GuiGraphicsExtractor g, Component what, int percent, int x, int y, int color) {
        Ui.text(g, font, what, x, y, 62, S.ink());
        g.fill(x + 64, y + 2, x + 94, y + 7, S.ruleColor());
        g.fill(x + 64, y + 2, x + 64 + 30 * percent / 100, y + 7, color);
        Ui.labelRight(g, font, percent + " %", x + 124, y + 1, S.inkSoft());
        return y + 12;
    }

    private void cult(GuiGraphicsExtractor g, CultMenu.View v) {
        Row p = v.members.getFirst();
        portrait(g, "pope", Ui.LX0, Ui.TOP, 54);
        int x = Ui.LX0 + 52, y = Ui.TOP;
        Ui.bold(g, font, name(p), x, y, PW - 52, S.ink());
        Ui.text(g, font, tr("rank.pope"), x, y + 11, PW - 52, S.accent());
        Ui.text(g, font, tr("level." + v.level), x, y + 24, PW - 52, S.ink());
        bar(g, tr("cult.influence"), v.influence, x, y + 36, v.influence < 100 ? BAD : S.accent());
        Ui.text(g, font, tr("cult.people", v.members.size(), v.people), x, y + 48, PW - 52, S.ink());
        Ui.label(g, font, tr("cult.reports"), Ui.LX0, y = Ui.TOP + 70, PW, S.inkSoft());
        y += 12;
        for (CultMenu.Line l : v.reports) {
            if (y > 192) break;
            Skin.diamond(g, Ui.LX0 + 3, y + 4, 2, S.accent(), 0xFFFFFFFF);
            y += Ui.wrap(g, font, line(l), Ui.LX0 + 10, y, PW - 10, S.ink(), 2) + 3;
        }

        int r = Ui.RTOP;
        // Kým biskup nemá v meste obchod, je to jediný ďalší krok; text o povýšení počká.
        if (v.level > 2 && v.crypt > 0 && v.city < 0) {
            Ui.label(g, font, tr("cult.now"), Ui.RX0, r, PW, S.inkSoft());
            Ui.wrap(g, font, tr("cult.shop." + v.city), Ui.RX0, r + 12, PW, S.ink(), 5);
        } else if (v.level < Cult.LEVELS) {
            Ui.label(g, font, tr("cult.next", tr("level." + (v.level + 1))), Ui.RX0, r, PW, S.inkSoft());
            r += 12 + Ui.wrap(g, font, tr("level." + (v.level + 1) + ".text"), Ui.RX0, r + 12, PW, S.ink(), 4) + 4;
            r = check(g, r, tr("cult.need.crypt"), v.crypt >= v.level);
            r = check(g, r, tr("cult.need.taken", Math.min(v.taken, v.deeds), v.deeds), v.taken >= v.deeds);
            check(g, r, tr("cult.need.money", euro(v.price)), v.balance >= v.price);
        } else {
            Ui.label(g, font, tr("cult.now"), Ui.RX0, r, PW, S.inkSoft());
            Ui.wrap(g, font, tr("cult.done", v.taken, v.sent, v.done, euro(v.given)), Ui.RX0, r + 12, PW, S.ink(), 7);
        }
        if (v.level >= Cult.LEVELS && v.crypt > 0 && v.city >= 0) Ui.wrap(g, font, tr("cult.shop." + v.city), Ui.RX0, 84, PW, v.city > 0 ? S.inkSoft() : S.ink(), 3);
        Ui.label(g, font, tr("freedom"), Ui.RX0, 119, PW, S.inkSoft());
        Ui.wrap(g, font, tr("freedom." + v.freedom + ".text"), Ui.RX0, 146, PW, S.inkSoft(), 2);
        if (v.crypt < 0) Ui.wrap(g, font, tr("cult.nocrypt"), Ui.RX0, 170, PW, S.ink(), 2);
        else {
            Component rite = v.rite > 0 ? tr("cult.rite.wait", v.rite) : !v.here ? tr("cult.rite.come") : !v.dark ? tr("cult.rite.night") : tr("cult.rite.now");
            Ui.text(g, font, rite, Ui.RX0, 168, PW / 2, S.inkSoft());
            Ui.text(g, font, v.quiet > 0 ? tr("cult.quiet", v.quiet) : tr("cult.quiet.now"), Ui.RX0 + PW / 2 + 4, 168, PW / 2 - 4, v.quiet > 0 ? S.inkSoft() : BAD);
        }
    }

    private int check(GuiGraphicsExtractor g, int y, Component what, boolean ok) {
        Skin.diamond(g, Ui.RX0 + 3, y + 4, 2, ok ? S.accent() : S.ruleColor(), ok ? 0xFFFFFFFF : S.ruleColor());
        Ui.text(g, font, what, Ui.RX0 + 10, y, PW - 10, ok ? S.ink() : S.inkSoft());
        return y + 11;
    }

    private Component line(CultMenu.Line l) {
        List<Object> args = new ArrayList<>();
        for (String s : l.args) args.add(s.startsWith("#") ? Component.translatable(s.substring(1)) : s);
        return tr("report." + l.key, args.toArray());
    }

    private void people(GuiGraphicsExtractor g, CultMenu.View v) {
        Ui.label(g, font, tr("cult.people", v.members.size(), v.people), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        for (int i = 0; i < Math.min(PAGE, v.members.size() - top()); i++) {
            Row r = v.members.get(top() + i);
            int y = Ui.TOP + 12 + i * ROW;
            Ui.text(g, font, name(r), Ui.LX0 + 6, y + 4, 100, r.silent ? S.inkOff() : S.ink());
            Ui.labelRight(g, font, tr(r.silent ? "people.silent" : r.busy ? "people.busy" : "rank." + RANK[r.rank]).getString(), Ui.LX1 - 5, y + 5, r.silent ? BAD : S.accent());
        }
        boolean pages = v.members.size() > PAGE;
        int end = Ui.TOP + 16 + Math.min(PAGE, v.members.size()) * ROW;
        if (pages) Ui.text(g, font, tr("orders.page", crowd + 1, Math.ceilDiv(v.members.size(), PAGE)), Ui.LX0 + 74, 204, 40, S.inkSoft());
        else if (!v.vacancy.isEmpty()) Ui.wrap(g, font, tr("people.vacancy", tr("rank." + v.vacancy)), Ui.LX0, end, PW, S.inkSoft(), 2);
        else if (v.level < Cult.LEVELS) Ui.wrap(g, font, tr("people.alone"), Ui.LX0, end, PW, S.inkSoft(), 3);
        Row r = v.members.get(Math.min(member, v.members.size() - 1));
        String rank = RANK[r.rank];
        portrait(g, rank, Ui.RX0 + (PW - 85) / 2, Ui.RTOP - 4, 96);
        Ui.bold(g, font, name(r), Ui.RX0, 120, PW, S.ink());
        Ui.textRight(g, font, tr("rank." + rank).getString(), Ui.RX1, 120, S.accent());
        Ui.text(g, font, role(r), Ui.RX0, 131, PW, S.inkSoft());
        boolean cardinal = r.rank == Cult.Rank.CARDINAL.ordinal();
        Ui.wrap(g, font, !cardinal ? tr("rank." + rank + ".text") : v.power < 0 ? tr("power.none") : tr("power." + Cult.Power.values()[v.power].key() + ".text"), Ui.RX0, 142, PW, S.ink(), cardinal ? 2 : 3);
    }

    private void ready(GuiGraphicsExtractor g, CultMenu.View v) {
        Ui.label(g, font, tr("ready.now"), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        for (int i = 0; i < Math.min(CELLS, v.slots); i++) {
            int y = Ui.TOP + 12 + i * CARD;
            if (cells * CELLS + i >= v.subjects.size()) {
                Ui.wrap(g, font, tr(v.crypt < 1 ? "ready.nocrypt" : "ready.empty"), Ui.LX0 + 6, y + 9, PW - 12, S.inkSoft(), 2);
                continue;
            }
            Row r = v.subjects.get(cells * CELLS + i);
            Ui.bold(g, font, name(r), Ui.LX0 + 5, y + 3, 100, S.ink());
            Ui.textRight(g, font, emotion(r).getString() + " " + (r.ripe ? r.power : r.percent) + " %", Ui.LX1 - 5, y + 3, S.accent());
            g.fill(Ui.LX0 + 5, y + 15, Ui.LX1 - 5, y + 21, S.ruleColor());
            g.fill(Ui.LX0 + 5, y + 15, Ui.LX0 + 5 + (PW - 10) * r.percent / 100, y + 21, S.accent());
            Ui.text(g, font, r.ripe ? tr("ready.ripe") : tr("ready.days", r.days), Ui.LX0 + 5, y + 27, 60, S.ink());
        }
        int y = 149;
        Ui.label(g, font, tr("ready.chosen"), Ui.LX0, y, PW, S.inkSoft());
        if (v.chosen.isEmpty()) Ui.wrap(g, font, tr("ready.chosen.none"), Ui.LX0, y + 12, PW, S.inkSoft(), 5);
        for (int i = 0; i < Math.min(2, v.chosen.size()); i++) {
            Row r = v.chosen.get(i);
            Ui.bold(g, font, name(r), Ui.LX0 + 5, 164 + i * 27, PW - 64, S.ink());
            Ui.text(g, font, tr("ready.power", emotion(r), r.power), Ui.LX0 + 5, 175 + i * 27, PW - 64, S.accent());
        }
        Ui.label(g, font, v.ink.isEmpty() ? tr("ready.found") : tr("ready.found.ink", Component.translatable(v.ink), v.reach), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
        for (int i = 0; i < v.found.size(); i++) {
            Row r = v.found.get(i);
            int c = Ui.RTOP + 12 + i * FOUND;
            Ui.bold(g, font, name(r), Ui.RX0 + 5, c + 3, 100, S.ink());
            Ui.labelRight(g, font, emotion(r).getString() + " " + r.percent + " %", Ui.RX1 - 5, c + 3, S.accent());
            Component why = r.cause.isEmpty() ? tr(r.reader ? "ready.reads" : "ready.nature") : Component.translatable(r.cause, r.who);
            Ui.text(g, font, tr("ready.why", why, r.days), Ui.RX0 + 5, c + 14, PW - 68, S.inkSoft());
        }
    }

    /** Riadok rozkazu je krátky: meno cieľa celé, z poslaného človeka stačí priezvisko. */
    private static String surname(String who) {
        String all = Folk.name(who).getString();
        return all.substring(all.lastIndexOf(' ') + 1);
    }

    private void archive(GuiGraphicsExtractor g, CultMenu.View v) {
        Ui.label(g, font, tr("archive.count", v.secrets.size()), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        if (v.secrets.isEmpty()) {
            Ui.wrap(g, font, tr("archive.empty"), Ui.LX0, Ui.TOP + 14, PW, S.ink(), 6);
            return;
        }
        for (int i = 0; i < Math.min(PAGE, v.secrets.size() - top()); i++) {
            Row r = v.secrets.get(top() + i);
            int y = Ui.TOP + 12 + i * ROW;
            Ui.text(g, font, name(r), Ui.LX0 + 6, y + 4, 100, S.ink());
            Ui.labelRight(g, font, Ui.fit(font, emotion(r).getString(), 62), Ui.LX1 - 5, y + 5, S.accent());
        }
        Row r = v.secrets.get(Math.min(secret, v.secrets.size() - 1));
        Ui.bold(g, font, name(r), Ui.RX0, Ui.RTOP, PW, S.ink());
        Ui.text(g, font, role(r), Ui.RX0, Ui.RTOP + 11, PW, S.inkSoft());
        int y = Ui.RTOP + 30;
        y = fact(g, y, tr("archive.feels"), emotion(r));
        y = fact(g, y, tr("archive.wealth"), Component.literal(r.percent + " %"));
        fact(g, y, tr("archive.deep"), r.who.isEmpty() ? Component.translatable(r.cause, "") : Component.translatable(r.cause, r.who));
        Ui.wrap(g, font, tr("archive.use", euro(v.order)), Ui.RX0, 146, PW, S.inkSoft(), 3);
    }

    private int fact(GuiGraphicsExtractor g, int y, Component what, Component value) {
        Ui.label(g, font, what, Ui.RX0, y, PW, S.inkSoft());
        return y + 11 + Ui.wrap(g, font, value, Ui.RX0, y + 11, PW, S.ink(), 3) + 5;
    }

    private void orders(GuiGraphicsExtractor g, CultMenu.View v) {
        Ui.label(g, font, tr("orders.who"), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        for (int i = 0; i < PAGE && page * PAGE + i < v.targets.size(); i++) {
            Row r = v.targets.get(page * PAGE + i);
            int y = Ui.TOP + 12 + i * ROW;
            Ui.text(g, font, name(r), Ui.LX0 + 6, y + 4, 88, S.ink());
            Ui.labelRight(g, font, Ui.fit(font, Component.translatable(r.role).getString(), PW - 15 - Math.min(88, font.width(name(r)))), Ui.LX1 - 5, y + 5, S.inkSoft());
        }
        if (v.targets.isEmpty()) return;
        Row r = v.targets.get(Math.min(target, v.targets.size() - 1));
        Ui.bold(g, font, name(r), Ui.RX0, Ui.RTOP, PW - 60, S.ink());
        Ui.labelRight(g, font, tr("orders.price", euro(v.order)).getString(), Ui.RX1, Ui.RTOP + 1, S.inkSoft());
        Ui.text(g, font, tr(r.known ? "orders.known" : "orders.standing", role(r), r.percent), Ui.RX0, Ui.RTOP + 11, PW, S.inkSoft());
        for (Cult.Task t : god.tasks) Ui.wrap(g, font, tr("task." + t.key() + ".text"), Ui.RX0 + 71, Ui.RTOP + 24 + god.tasks.indexOf(t) * 26, PW - 71, S.ink(), 2);
        int y = 151;
        Ui.label(g, font, tr("orders.now", v.orders.size(), v.hands), Ui.RX0, y, PW, S.inkSoft());
        for (int i = 0; i < v.orders.size(); i++) {
            Row o = v.orders.get(i);
            Ui.text(g, font, o.who.isEmpty() ? tr("orders.stuck", tr("task." + Cult.Task.of(o.rank).key()), name(o)) : tr("orders.line", surname(o.who), tr("task." + Cult.Task.of(o.rank).key()), name(o), o.days), Ui.RX0, y + 9 + i * 9, PW, S.ink());
        }
        if (god == God.FOUNDER) Ui.label(g, font, tr("ink"), Ui.RX0, 187, PW, S.inkSoft());
        else {
            Ui.label(g, font, tr("souls"), Ui.RX0, 187, PW, S.inkSoft());
            Ui.text(g, font, tr("souls.count", v.souls, v.pledged), Ui.RX0, 198, PW, S.ink());
        }
    }
}
