package sk.realms.elite.reign.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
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
import sk.realms.elite.RealmsElite;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Senti;
import sk.realms.elite.reign.ReignMenu;
import sk.realms.elite.reign.ReignMenu.Action;

/** Moc zakladateľa: Ľudia (kohokoľvek nájsť a vojsť za ním), Ponuka moci, Služobníci (rozkazy) a sedemnásť Amokov. */
public class ReignScreen extends FramedScreen<ReignMenu> {
    public static final int PEOPLE = 0, OFFER = 1, SERVANTS = 2, SENTI = 3;
    private static final Skin S = Skin.ELITE;
    private static final int PW = Ui.PAGE_W, HALF = PW / 2 - 2, ROW = 17, ROWS = 7, CELL = 44, TILE = 35, COLS = 5, AKUMA = 0xFFB57BFF, AMOK = 0xFF5C8BFF;

    private ReignMenu.View shown;
    private String query = "", freedom = "20", days = "";
    private @Nullable EditBox typed;
    private int scroll, power, senti, seen = 1;
    private boolean memory, held;
    /** Vybraný v zozname tých, ktorých má amok v moci. */
    private String mark = "";
    /** Čo so spomienkou pri odobratí moci (nechať, vymazať, zmeniť). */
    private final Map<Integer, Integer> choice = new HashMap<>();

    public ReignScreen(ReignMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.reign." + key, args); }

    private void send(Action action, int number, String data) { ClientPacketDistributor.sendToServer(new ReignMenu.Request(menu.containerId, action.ordinal(), number, data)); }

    private void send(Action action, int number) { send(action, number, ""); }

    private static Identifier art(String name) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/gui/" + name + ".png"); }

    private static void pic(GuiGraphicsExtractor g, String name, int x, int y, int w, int h) { g.blit(art(name), x, y, x + w, y + h, 0, 1, 0, 1); }

    @Override
    protected Skin skin() { return S; }

    @Override protected boolean ready() { return menu.view() != null; }

    @Override
    protected List<Component> tabs() { return List.of(tr("tab.people"), tr("tab.offer"), tr("tab.servants"), tr("tab.senti")); }

    @Override
    protected Component subtitle() {
        ReignMenu.View v = menu.view();
        return v == null ? tr("title") : tr("stock", v.moths);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        ReignMenu.View v = menu.view();
        if (v == shown) return;
        boolean typing = typed != null && typed.isFocused();
        shown = v;
        if (v != null && v.tab >= 0 && v.tab != tab()) {
            v.tab = -1;
            memory = held = false;
            selectTab(SERVANTS);
            return;
        }
        rebuildWidgets();
        if (typing && typed != null) setFocused(typed);
    }

    @Override
    protected void beforeTabChange(int from, int to) {
        memory = held = false;
        scroll = 0;
    }

    private ReignMenu.@Nullable Slot slot() {
        ReignMenu.View v = menu.view();
        if (v != null) for (ReignMenu.Slot s : v.slots) if (s.id == v.select) return s;
        return null;
    }

    private UiButton small(int x, int y, int w, Component text, boolean on, Runnable action) { return button(x, y, w, 14, text, on ? UiButton.Kind.CHOSEN : UiButton.Kind.SECONDARY, action); }

    /** Políčko na písanie; číslo bez stropu v okne, rozsah posúdi server. */
    private EditBox box(int x, int y, int w, String value, boolean digits, Component hint, java.util.function.Consumer<String> changed) {
        EditBox b = new EditBox(font, gx(x), gy(y), w, 14, hint);
        b.setMaxLength(digits ? 4 : 24);
        if (digits) b.setFilter(s -> s.isEmpty() || s.chars().allMatch(Character::isDigit));
        b.setHint(Ui.in(Ui.BODY, hint).withStyle(s -> s.withColor(Ui.INK_DISABLED & 0xFFFFFF).withoutShadow()));
        b.setValue(value);
        b.setResponder(changed);
        return addRenderableWidget(b);
    }

    private static int number(String s, int empty) {
        try {
            return s.isEmpty() ? empty : Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return empty;
        }
    }

    // ------------------------------------------------------------------ tlačidlá

    @Override
    protected void initTab(int tab) {
        ReignMenu.View v = menu.view();
        typed = null;
        if (v == null) return;
        switch (tab) {
            case PEOPLE -> people(v);
            case OFFER -> offer(v);
            case SERVANTS -> servants(v);
            // Voľné miesto za posledným amokom.
            case SENTI -> {
                if (v.ruins > 0) button(Ui.LX0 + 2 * TILE, Ui.TOP + 3 * 44 + 20, 3 * TILE - 2, 16, tr("ruins"), UiButton.Kind.PRIMARY, () -> send(Action.RESTORE, 0));
            }
            default -> { }
        }
    }

    private void people(ReignMenu.View v) {
        typed = box(Ui.LX0, Ui.TOP, PW, query, false, tr("search"), s -> {
            if (s.equals(query)) return;
            query = s;
            scroll = 0;
            search();
        });
        Component look = tr("seen." + seen);
        if (v.away) {
            button(Ui.RX0, 158, PW, 16, look, UiButton.Kind.SECONDARY, this::seen).active = v.projecting;
            primary(PW, tr("back"), () -> send(Action.BACK, 0));
            return;
        }
        ReignMenu.Detail d = v.detail;
        if (d == null) {
            button(Ui.RX0, 136, PW, 16, look, UiButton.Kind.SECONDARY, this::seen);
            button(Ui.RX0, 158, PW, 16, tr("project.here"), UiButton.Kind.SECONDARY, () -> send(Action.PROJECT, seen));
            primary(PW, tr("home"), () -> send(Action.HOME, 0)).active = v.magic;
            return;
        }
        button(Ui.RX0, 142, HALF, 16, tr("travel"), UiButton.Kind.SECONDARY, () -> send(Action.TRAVEL, 0)).active = d.placed && v.magic;
        button(Ui.RX0 + HALF + 4, 142, HALF, 16, tr("project"), UiButton.Kind.SECONDARY, () -> send(Action.PROJECT, seen)).active = d.placed;
        button(Ui.RX0, 162, HALF, 16, look, UiButton.Kind.SECONDARY, this::seen);
        button(Ui.RX0 + HALF + 4, 162, HALF, 16, tr(d.row.servant > 0 ? "to_servant" : "to_offer"), UiButton.Kind.SECONDARY, () -> {
            if (d.row.servant > 0) send(Action.SELECT, d.row.servant);
            selectTab(d.row.servant > 0 ? SERVANTS : OFFER);
        }).active = !d.row.player && (d.adult || d.row.servant > 0);
        primary(PW, tr("enter"), () -> send(Action.ENTER, 0));
    }

    private void seen() {
        seen = (seen + 1) % 3;
        if (menu.view() != null && menu.view().projecting) send(Action.SEEN, seen);
        rebuildWidgets();
    }

    /** Napísaný pocit (aspoň tri písmená) hľadá podľa emócie, inak podľa mena alebo miesta. */
    private void search() {
        String s = query.strip().toLowerCase(Locale.ROOT);
        int emotion = -1;
        if (s.length() >= 3) for (Emotion e : Emotion.values()) if (Component.translatable(e.key()).getString().toLowerCase(Locale.ROOT).startsWith(s)) emotion = e.ordinal();
        send(Action.SEARCH, emotion, query);
    }

    private void offer(ReignMenu.View v) {
        ReignMenu.Detail d = v.detail;
        boolean fits = d != null && !d.row.player && d.adult && d.row.servant == 0;
        box(Ui.RX0 + 118, 122, 58, freedom, true, tr("percent"), s -> freedom = s);
        box(Ui.RX0 + 118, 140, 58, days, true, tr("forever"), s -> days = s);
        button(Ui.RX0, 178, PW, 16, tr("sway"), UiButton.Kind.SECONDARY, () -> send(Action.SWAY, 0)).active = fits && d.verdicts.get(power) != 0;
        primary(PW, tr("offer"), () -> send(Action.OFFER, power, number(freedom, 0) + "," + number(days, 0))).active = fits && v.magic && v.moths > 0;
    }

    private void servants(ReignMenu.View v) {
        ReignMenu.Slot s = slot();
        if (s == null) return;
        if (memory) {
            button(Ui.RX0, 178, PW, 16, tr("memory.back"), UiButton.Kind.SECONDARY, () -> {
                memory = false;
                rebuildWidgets();
            });
            primary(PW, tr("end"), () -> {
                StringBuilder b = new StringBuilder();
                for (int id : s.memories) b.append(b.isEmpty() ? "" : ",").append(id).append(':').append(choice.getOrDefault(id, 0));
                memory = false;
                send(Action.END, 0, b.toString());
            });
            return;
        }
        if (held && s.being) {
            held(s);
            return;
        }
        int third = (PW - 8) / 3;
        for (Reign.Order o : Reign.Order.values()) {
            int i = o.ordinal();
            small(Ui.RX0 + i % 3 * (third + 4), 117 + i / 3 * 17, third, tr("order." + o.key()), s.order == i, () -> send(Action.ORDER, i)).active = s.magic && !s.driven && (!o.aims() || !v.aim.isEmpty() || o == Reign.Order.USE && s.senti > 0 && !Senti.of(s.senti - 1).aims()) && (o != Reign.Order.USE || s.powers != 0);
        }
        int y = 162;
        if (s.being) {
            small(Ui.RX0, y, HALF, tr("come"), false, () -> send(Action.COME, 0)).active = v.magic && !v.away;
            small(Ui.RX0 + HALF + 4, y, HALF, tr("drive"), false, () -> send(Action.DRIVE, 0)).active = s.magic && !v.away && s.down <= 0 && !s.halted;
            small(Ui.RX0, 180, HALF, tr(s.halted ? "wake" : s.purpose ? "purpose.off" : "purpose.on"), false, () -> send(s.halted ? Action.WAKE : Action.PURPOSE, 0));
            small(Ui.RX0 + HALF + 4, 180, HALF, tr("held." + mode(s)), false, () -> {
                held = true;
                mark = "";
                scroll = 0;
                rebuildWidgets();
            }).active = !s.halted && s.senti > 0;
            primary(PW, tr("fade"), () -> send(Action.END, 0));
            return;
        }
        small(Ui.RX0, y, HALF, tr("come"), false, () -> send(Action.COME, 0)).active = v.magic && !v.away && !s.driven;
        small(Ui.RX0 + HALF + 4, y, HALF, tr("drive"), false, () -> send(Action.DRIVE, 0)).active = s.magic && !v.away && s.down <= 0;
        small(Ui.RX0, 180, HALF, tr(s.magic ? "civil" : "magic"), false, () -> send(Action.SHIFT, 0)).active = !s.driven;
        small(Ui.RX0 + HALF + 4, 180, HALF, s.deputy.isEmpty() ? tr("deputy") : tr("deputy.off"), false, () -> send(Action.DEPUTY, 0)).active = !s.deputy.isEmpty() || v.detail != null && v.detail.row.player;
        primary(PW, tr("take"), () -> {
            memory = true;
            choice.clear();
            rebuildWidgets();
        });
    }

    /** Čo sa s amokom dá robiť navyše: vyberať dlhy, obsadiť hru, určiť firmu alebo púšťať ľudí. */
    private static String mode(ReignMenu.Slot s) {
        return switch (Senti.of(s.senti - 1)) {
            case SAINT -> "debts";
            case THEATRE -> "plays";
            case BUTLER -> "rivals";
            default -> "people";
        };
    }

    private void held(ReignMenu.Slot s) {
        Senti k = Senti.of(s.senti - 1);
        primary(PW, tr("held.back"), () -> {
            held = false;
            scroll = 0;
            rebuildWidgets();
        });
        switch (k) {
            case SAINT -> {
                for (Emotion e : Emotion.values()) small(Ui.RX0 + e.ordinal() % 2 * (HALF + 4), 82 + e.ordinal() / 2 * 17, HALF, Component.translatable(e.key()), false, () -> send(Action.COLLECT, e.ordinal())).active = !s.people.isEmpty();
            }
            case THEATRE -> {
                for (int i = 0; i < 4; i++) {
                    int play = i;
                    button(Ui.RX0, 100 + i * 20, PW, 16, tr("held.play." + i), UiButton.Kind.SECONDARY, () -> send(Action.PLAY, play)).active = s.people.isEmpty();
                }
            }
            case BUTLER -> button(Ui.RX0, 178, PW, 16, tr("held.rival"), UiButton.Kind.SECONDARY, () -> send(Action.RIVAL, 0, mark)).active = !mark.isEmpty() && !mark.equals(s.told);
            default -> {
                boolean world = k == Senti.RED_MOON || k == Senti.DEVOURER, moon = k == Senti.RED_MOON;
                ReignMenu.Held one = s.people.stream().filter(h -> h.id.equals(mark)).findFirst().orElse(null);
                boolean any = s.holds > 0, his = one != null && one.held;
                if (world) button(Ui.RX0, 118, PW, 16, tr("held.inside"), UiButton.Kind.SECONDARY, () -> send(Action.INSIDE, 0));
                button(Ui.RX0, 138, moon ? HALF : PW, 16, tr("held.free"), UiButton.Kind.SECONDARY, () -> send(Action.FREE, 0, mark)).active = his;
                button(Ui.RX0, 158, moon ? HALF : PW, 16, tr("held.free.all"), UiButton.Kind.SECONDARY, () -> send(Action.FREE, 0)).active = any;
                if (!moon) return;
                button(Ui.RX0 + HALF + 4, 138, HALF, 16, tr("held.erase"), UiButton.Kind.SECONDARY, () -> send(Action.ERASE, 0, mark)).active = his;
                button(Ui.RX0 + HALF + 4, 158, HALF, 16, tr("held.erase.all"), UiButton.Kind.SECONDARY, () -> send(Action.ERASE, 0)).active = any;
            }
        }
    }

    private void drawHeld(GuiGraphicsExtractor g, ReignMenu.Slot s) {
        Senti k = Senti.of(s.senti - 1);
        for (int i = 0; i < Math.min(ROWS, s.people.size() - scroll); i++) {
            ReignMenu.Held h = s.people.get(i + scroll);
            int y = Ui.TOP + i * ROW + 3;
            boolean chosen = h.id.equals(s.told);
            Skin.diamond(g, Ui.LX0 + 7, y + 5, 2, h.held || chosen ? AMOK : S.inkOff(), 0xFFFFFFFF);
            Ui.text(g, font, Folk.name(h.name), Ui.LX0 + 14, y, 100, S.ink());
            Component right = switch (k) {
                case BUTLER -> Component.literal(sk.realms.economy.client.CounterScreen.money(h.n));
                case RED_MOON -> h.player ? tr("player") : tr("held.mad", h.n);
                case DEVOURER -> h.player ? tr("player") : tr("held.day", h.n, 7);
                case MUSE -> h.held ? tr("held.gone") : tr("held.day", h.n, 7);
                case SAINT -> tr("held.owes");
                default -> h.player ? tr("player") : Component.empty();
            };
            Ui.textRight(g, font, right.getString(), Ui.LX1 - 5, y, S.inkSoft());
        }
        if (s.people.isEmpty()) Ui.wrap(g, font, tr("held.none"), Ui.LX0, Ui.TOP + 4, PW, S.inkSoft(), 3);
        else if (s.people.size() > ROWS) Ui.textRight(g, font, scroll + 1 + "–" + Math.min(s.people.size(), scroll + ROWS) + " / " + s.people.size(), Ui.LX1, 194, S.inkOff());
        PlumeClient.draw(g, "amok_" + k.key(), Ui.RX0, Ui.RTOP - 2, 38, -1);
        Ui.title(g, font, Folk.name(s.name), Ui.RX0 + 44, Ui.RTOP, PW - 44, AMOK);
        Ui.text(g, font, tr("held.count", s.people.size()), Ui.RX0 + 44, Ui.RTOP + 15, PW - 44, S.inkSoft());
        if (k != Senti.SAINT) Ui.wrap(g, font, tr("held.text." + (k == Senti.RED_MOON ? "moon" : k == Senti.DEVOURER ? "belly" : mode(s))), Ui.RX0, Ui.RTOP + 40, PW, S.ink(), k == Senti.BUTLER ? 6 : 4);
    }

    // ------------------------------------------------------------------ klik a klávesy

    @Override
    public boolean keyPressed(KeyEvent event) {
        // Kým sa píše, klávesy (E, čísla) nezatvárajú okno.
        if (getFocused() instanceof EditBox b && !event.isEscape() && (b.keyPressed(event) || b.canConsumeInput())) return true;
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        ReignMenu.View v = menu.view();
        int size = v == null ? 0 : tab() == PEOPLE ? v.rows.size() : tab() == SERVANTS && held && slot() != null ? slot().people.size() : tab() == SERVANTS && !memory ? v.slots.size() : 0;
        if (size <= ROWS || x - leftPos > Ui.SPINE) return super.mouseScrolled(x, y, dx, dy);
        scroll = Math.clamp(scroll - (int) Math.signum(dy), 0, size - ROWS);
        return true;
    }

    private int listTop() { return tab() == PEOPLE ? Ui.TOP + 19 : Ui.TOP; }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        ReignMenu.View v = menu.view();
        int x = (int) event.x() - leftPos - Ui.LX0, y = (int) event.y() - topPos - listTop();
        if (v != null && x >= 0 && x <= PW && y >= 0) {
            if (tab() == OFFER && x / CELL < 4 && y / 48 < 3) {
                power = y / 48 * 4 + x / CELL;
                rebuildWidgets();
                return true;
            }
            if (tab() == SENTI && x / TILE < COLS && y / 44 * COLS + x / TILE < Senti.values().length) {
                senti = y / 44 * COLS + x / TILE;
                return true;
            }
            if (tab() == SERVANTS && held && slot() != null) {
                if (y / ROW < ROWS && y / ROW + scroll < slot().people.size()) {
                    mark = slot().people.get(y / ROW + scroll).id;
                    rebuildWidgets();
                    return true;
                }
                return super.mouseClicked(event, doubleClick);
            }
            if (tab() == SERVANTS && memory && slot() != null) {
                if (y / 24 < slot().memories.size() && y / 24 < 6) {
                    choice.merge(slot().memories.get(y / 24), 1, (a, b) -> (a + b) % 3);
                    return true;
                }
            } else if (tab() <= SERVANTS && tab() != OFFER && y / ROW < ROWS) {
                int i = y / ROW + scroll;
                if (tab() == PEOPLE && i < v.rows.size()) {
                    boolean same = v.rows.get(i).id.equals(v.who);
                    send(Action.PICK, 0, same ? "" : v.rows.get(i).id);
                    return true;
                }
                if (tab() == SERVANTS && i < v.slots.size()) {
                    send(Action.SELECT, v.slots.get(i).id);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    // Pre snímanie z hry.
    public void choose(int p, String free) {
        power = p;
        freedom = free;
        rebuildWidgets();
    }

    public void senti(int k) { senti = k; }

    public void held(boolean on) {
        held = on;
        rebuildWidgets();
    }

    public void ask(Action action, int number, String data) { send(action, number, data); }

    @Override
    protected Status status() {
        ReignMenu.View v = menu.view();
        return v == null || v.message.isEmpty() ? null : new Status(Component.translatable(v.message), v.ok);
    }

    // ------------------------------------------------------------------ kreslenie

    private void line(GuiGraphicsExtractor g, int y, Component left, String right) {
        Ui.text(g, font, left, Ui.RX0, y, PW - 60, S.inkSoft());
        Ui.textRight(g, font, right, Ui.RX1, y, S.ink());
    }

    private static Component where(String role, String place) { return role.isEmpty() ? Component.literal(place) : Component.translatable(role).append(place.isEmpty() ? "" : " · " + place); }

    private static int color(int emotion) { return Emotion.values()[emotion].good ? AMOK : AKUMA; }

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        super.drawTabBackground(g, tab);
        ReignMenu.View v = menu.view();
        if (v == null) return;
        if (tab == PEOPLE || tab == SERVANTS && !memory) {
            boolean in = tab == SERVANTS && held && slot() != null;
            int n = tab == PEOPLE ? v.rows.size() : in ? slot().people.size() : v.slots.size(), top = listTop();
            for (int i = 0; i < Math.min(ROWS, n - scroll); i++) {
                boolean on = tab == PEOPLE ? v.rows.get(i + scroll).id.equals(v.who) : in ? slot().people.get(i + scroll).id.equals(mark) : v.slots.get(i + scroll).id == v.select;
                int y = top + i * ROW;
                boolean over = mouseX() - leftPos >= Ui.LX0 && mouseX() - leftPos <= Ui.LX1 && mouseY() - topPos >= y && mouseY() - topPos < y + ROW - 1;
                S.card(g, Ui.LX0, y, Ui.LX1, y + ROW - 2, on || over);
            }
        }
        if (tab == SENTI) for (int i = 0; i < Senti.values().length; i++) {
            int x = Ui.LX0 + i % COLS * TILE, y = Ui.TOP + i / COLS * 44;
            S.card(g, x, y, x + TILE - 2, y + 42, i == senti);
        }
        if (tab == OFFER) for (int i = 0; i < 12; i++) {
            int x = Ui.LX0 + i % 4 * CELL, y = Ui.TOP + i / 4 * 48;
            S.card(g, x, y, x + CELL - 2, y + 46, i == power);
        }
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        ReignMenu.View v = menu.view();
        if (v == null) return;
        switch (tab) {
            case PEOPLE -> drawPeople(g, v);
            case OFFER -> drawOffer(g, v);
            case SERVANTS -> drawServants(g, v);
            default -> drawSenti(g, v);
        }
    }

    private void drawPeople(GuiGraphicsExtractor g, ReignMenu.View v) {
        for (int i = 0; i < Math.min(ROWS, v.rows.size() - scroll); i++) {
            ReignMenu.Row r = v.rows.get(i + scroll);
            int y = listTop() + i * ROW + 3;
            if (r.servant > 0 || r.player) Skin.diamond(g, Ui.LX0 + 7, y + 5, 2, r.player ? S.ink() : AKUMA, 0xFFFFFFFF);
            Ui.text(g, font, Folk.name(r.name), Ui.LX0 + 14, y, 88, S.ink());
            if (r.emotion >= 0) {
                String s = Component.translatable(Emotion.values()[r.emotion].key()).getString();
                Ui.textRight(g, font, Ui.fit(font, s, 66), Ui.LX1 - 5, y, color(r.emotion));
            } else if (r.player) Ui.textRight(g, font, tr("player").getString(), Ui.LX1 - 5, y, S.inkSoft());
        }
        if (v.rows.isEmpty()) Ui.wrap(g, font, tr("nobody"), Ui.LX0, listTop() + 4, PW, S.inkSoft(), 3);
        else if (v.rows.size() > ROWS) Ui.textRight(g, font, scroll + 1 + "–" + Math.min(v.rows.size(), scroll + ROWS) + " / " + v.rows.size(), Ui.LX1, 194, S.inkOff());
        if (v.away) {
            Ui.title(g, font, tr(v.projecting ? "away.astral" : "away.agent"), Ui.RX0, Ui.RTOP, PW, AKUMA);
            Ui.wrap(g, font, tr(v.projecting ? "away.astral.text" : "away.agent.text"), Ui.RX0, Ui.RTOP + 20, PW, S.ink(), 9);
            return;
        }
        ReignMenu.Detail d = v.detail;
        if (d == null) {
            Ui.title(g, font, tr("anyone"), Ui.RX0, Ui.RTOP, PW, AKUMA);
            Ui.wrap(g, font, tr("anyone.text"), Ui.RX0, Ui.RTOP + 20, PW, S.ink(), 8);
            return;
        }
        Ui.title(g, font, Folk.name(d.row.name), Ui.RX0, Ui.RTOP, PW, AKUMA);
        Ui.text(g, font, where(d.row.role, d.row.place), Ui.RX0, Ui.RTOP + 15, PW, S.inkSoft());
        if (d.row.player) {
            Ui.wrap(g, font, tr("player.text"), Ui.RX0, Ui.RTOP + 32, PW, S.ink(), 7);
            return;
        }
        Ui.text(g, font, tr("about", d.age, d.wealth, d.standing), Ui.RX0, Ui.RTOP + 27, PW, S.inkSoft());
        int y = Ui.RTOP + 42;
        for (int i = 0; i < Math.min(3, d.emotions.size()); i++, y += 12) {
            Component c = Component.translatable(Emotion.values()[d.emotions.get(i)].key());
            if (!d.about.get(i).isEmpty()) c = c.copy().append(" · ").append(Folk.name(d.about.get(i)));
            Ui.text(g, font, c, Ui.RX0, y, 116, S.ink());
            g.fill(Ui.RX0 + 120, y + 3, Ui.RX1, y + 7, Ui.RAIL);
            g.fill(Ui.RX0 + 120, y + 3, Ui.RX0 + 120 + 56 * d.levels.get(i) / 100, y + 7, color(d.emotions.get(i)));
        }
        if (d.emotions.isEmpty()) Ui.text(g, font, tr("calm"), Ui.RX0, y, PW, S.inkSoft());
        y = Ui.RTOP + 80;
        // Dve povahové črty, ktorými sa od ostatných líši najviac.
        List<Trait> t = new ArrayList<>(List.of(Trait.values()));
        t.sort(java.util.Comparator.comparingInt(x -> -Math.abs(d.traits.get(x.ordinal()) - 50)));
        for (int i = 0; i < 2; i++) line(g, y + i * 11, Component.translatable(t.get(i).key()), d.traits.get(t.get(i).ordinal()) + " %");
        if (!d.placed) Ui.text(g, font, tr("unplaced"), Ui.RX0, Ui.RTOP + 105, PW, S.inkOff());
    }

    private void drawOffer(GuiGraphicsExtractor g, ReignMenu.View v) {
        ReignMenu.Detail d = v.detail;
        for (int i = 0; i < 12; i++) {
            int x = Ui.LX0 + i % 4 * CELL, y = Ui.TOP + i / 4 * 48;
            pic(g, "agent_" + Reign.Power.of(i).key(), x + 5, y + 2, 32, 32);
            Ui.snug(g, font, tr("power." + Reign.Power.of(i).key()).getString(), x + (CELL - 2) / 2, y + 35, CELL - 4, i == power ? 0xFFFFFFFF : S.inkSoft(), Ui.BODY);
        }
        Reign.Power p = Reign.Power.of(power);
        Ui.title(g, font, tr("power." + p.key()), Ui.RX0, Ui.RTOP, PW, AKUMA);
        Ui.wrap(g, font, tr("power." + p.key() + ".text"), Ui.RX0, Ui.RTOP + 17, PW, S.ink(), 4);
        line(g, Ui.RTOP + 64, tr("body"), tr("body.value", p.health / 2, p.damage / 2.0F).getString());
        line(g, Ui.RTOP + 75, tr("rest.of"), p.rest + " s");
        Ui.text(g, font, tr("freedom"), Ui.RX0, 125, 114, S.inkSoft());
        Ui.text(g, font, tr("days"), Ui.RX0, 143, 114, S.inkSoft());
        if (d == null || d.row.player) {
            Ui.wrap(g, font, tr(d == null ? "offer.nobody" : "offer.player"), Ui.RX0, 158, PW, S.inkOff(), 2);
            return;
        }
        int verdict = d.verdicts.isEmpty() ? 0 : d.verdicts.get(power);
        Component c = Component.translatable("realms_elite.reign.verdict." + verdict, Folk.name(d.row.name), d.scores.isEmpty() ? 0 : d.scores.get(power));
        if (!d.reasons.isEmpty() && verdict != 0) {
            Component why = Component.empty();
            for (String k : d.reasons.get(power)) why = why.copy().append(why.getString().isEmpty() ? "" : ", ").append(Component.translatable("realms_economy.mind.reason." + k));
            c = c.copy().append(" ").append(why);
        }
        if (d.row.servant > 0) c = tr("offer.taken", Folk.name(d.row.name));
        else if (!d.adult) c = tr("refusal.child");
        Ui.wrap(g, font, c, Ui.RX0, 157, PW, verdict == 0 && d.row.servant == 0 ? AMOK : S.ink(), 2);
    }

    private Component state(ReignMenu.Slot s) {
        if (s.driven) return tr("state.driven");
        if (s.halted) return tr("state.halted");
        if (s.being && s.purpose && s.down <= 0) return Component.translatable("realms_elite.senti." + Senti.of(s.senti - 1).key() + ".fate");
        if (s.left >= 0) return tr(s.anchor == Reign.BROKEN ? "state.broken" : "state.loose", s.left / 60, String.format("%02d", s.left % 60));
        if (s.down > 0) return tr("state.down", s.down);
        if (!s.magic) return tr("state.civil");
        return s.target.isEmpty() ? tr("state." + Reign.Order.of(s.order).key()) : tr("state." + Reign.Order.of(s.order).key(), Folk.name(s.target));
    }

    private void drawServants(GuiGraphicsExtractor g, ReignMenu.View v) {
        ReignMenu.Slot s = slot();
        if (memory && s != null) {
            drawMemory(g, s);
            return;
        }
        if (held && s != null) {
            drawHeld(g, s);
            return;
        }
        for (int i = 0; i < Math.min(ROWS, v.slots.size() - scroll); i++) {
            ReignMenu.Slot o = v.slots.get(i + scroll);
            int y = listTop() + i * ROW + 3;
            Skin.diamond(g, Ui.LX0 + 7, y + 5, 2, o.being ? AMOK : AKUMA, 0xFFFFFFFF);
            Ui.text(g, font, Folk.name(o.name), Ui.LX0 + 14, y, 92, S.ink());
            Ui.textRight(g, font, (o.being ? tr(o.halted ? "state.halted.short" : o.purpose ? "state.purpose.short" : "state." + Reign.Order.of(o.order).key() + ".short") : tr("power." + Reign.Power.of(o.identity).key())).getString(), Ui.LX1 - 5, y, o.left >= 0 || o.halted ? 0xFFFF7A6A : S.inkSoft());
        }
        if (s == null) {
            Ui.wrap(g, font, tr("empty"), Ui.LX0, Ui.TOP, PW, S.inkSoft(), 6);
            Ui.title(g, font, tr("tab.servants"), Ui.RX0, Ui.RTOP, PW, AKUMA);
            Ui.wrap(g, font, tr("empty.text"), Ui.RX0, Ui.RTOP + 20, PW, S.ink(), 9);
            return;
        }
        if (s.being) PlumeClient.draw(g, "amok_" + Senti.of(s.senti - 1).key(), Ui.RX0, Ui.RTOP - 2, 38, -1);
        else pic(g, "agent_" + Reign.Power.of(s.identity).key(), Ui.RX0, Ui.RTOP - 2, 38, 38);
        Ui.title(g, font, Folk.name(s.name), Ui.RX0 + 44, Ui.RTOP, PW - 44, s.being ? AMOK : AKUMA);
        Ui.text(g, font, s.being ? feels(Senti.of(s.senti - 1)) : tr("power." + Reign.Power.of(s.identity).key()), Ui.RX0 + 44, Ui.RTOP + 15, 80, S.inkSoft());
        Ui.textRight(g, font, s.blocks < 0 ? tr("elsewhere").getString() : tr("blocks", s.blocks).getString(), Ui.RX1, Ui.RTOP + 15, S.inkSoft());
        g.fill(Ui.RX0 + 44, Ui.RTOP + 28, Ui.RX1, Ui.RTOP + 33, Ui.RAIL);
        g.fill(Ui.RX0 + 44, Ui.RTOP + 28, Ui.RX0 + 44 + (PW - 44) * s.health / 100, Ui.RTOP + 33, s.being ? AMOK : AKUMA);
        Ui.wrap(g, font, state(s), Ui.RX0, Ui.RTOP + 48, PW, s.left >= 0 ? 0xFFFF7A6A : S.ink(), 2);
        if (s.being) {
            Ui.wrap(g, font, senti(s), Ui.RX0, Ui.RTOP + 71, PW, S.inkSoft(), 2);
            Ui.text(g, font, v.aim.isEmpty() ? tr("aim.none") : tr("aim", Folk.name(v.aim)), Ui.RX0, 150, PW, v.aim.isEmpty() ? S.inkOff() : S.ink());
            return;
        }
        Component ready = Component.empty();
        for (Reign.Power p : Reign.Power.values()) if ((s.powers >> p.ordinal() & 1) != 0) {
            int rest = s.rest.length > p.ordinal() ? s.rest[p.ordinal()] : 0;
            ready = ready.copy().append(ready.getString().isEmpty() ? "" : ", ").append(tr("power." + p.key())).append(rest > 0 ? " " + rest + " s" : "");
        }
        Ui.text(g, font, tr("will.is", s.freedom).copy().append(" · ").append(s.until < 0 ? tr("forever.is") : tr("days.is", s.until)), Ui.RX0, Ui.RTOP + 71, PW, S.inkSoft());
        if (s.powers != 0) Ui.text(g, font, tr("ready", ready), Ui.RX0, Ui.RTOP + 81, PW, S.inkSoft());
        Ui.text(g, font, v.aim.isEmpty() ? tr("aim.none") : tr("aim", Folk.name(v.aim)), Ui.RX0, 150, PW, v.aim.isEmpty() ? S.inkOff() : S.ink());
    }

    private void drawMemory(GuiGraphicsExtractor g, ReignMenu.Slot s) {
        for (int i = 0; i < Math.min(6, s.memories.size()); i++) {
            int y = Ui.TOP + i * 24, c = choice.getOrDefault(s.memories.get(i), 0);
            S.card(g, Ui.LX0, y, Ui.LX1, y + 22, c != 0);
            Ui.text(g, font, Component.translatable(s.keys.get(i), Folk.name(s.whos.get(i))), Ui.LX0 + 6, y + 2, PW - 12, c == 1 ? S.inkOff() : S.ink());
            Ui.text(g, font, tr("memory." + c), Ui.LX0 + 6, y + 12, PW - 12, c == 0 ? S.inkSoft() : c == 1 ? 0xFFFF7A6A : AMOK);
        }
        if (s.memories.isEmpty()) Ui.wrap(g, font, tr("memory.none"), Ui.LX0, Ui.TOP, PW, S.inkSoft(), 3);
        Ui.title(g, font, Folk.name(s.name), Ui.RX0, Ui.RTOP, PW, AKUMA);
        Ui.wrap(g, font, tr("memory.text"), Ui.RX0, Ui.RTOP + 20, PW, S.ink(), 9);
    }

    /** Z akého citu vzniklo. */
    private static Component feels(Senti k) {
        Component c = Component.empty();
        for (Emotion e : k.feels) c = c.copy().append(c.getString().isEmpty() ? "" : " + ").append(Component.translatable(e.key()));
        return c;
    }

    /** Koľko ľudí drží, ako ďaleko je údel a kto drží jeho predmet. */
    private static Component senti(ReignMenu.Slot s) {
        Component c = tr(s.deputy.isEmpty() ? "senti.yours" : "senti.holder", s.deputy);
        if (s.holds > 0) c = c.copy().append(" · ").append(tr("senti.holds", s.holds));
        if (s.progress > 0) c = c.copy().append(" · ").append(tr(s.purpose ? "senti.progress" : "senti.full", Math.min(100, s.progress)));
        return c;
    }

    private void drawSenti(GuiGraphicsExtractor g, ReignMenu.View v) {
        for (int i = 0; i < Senti.values().length; i++) {
            int x = Ui.LX0 + i % COLS * TILE, y = Ui.TOP + i / COLS * 44;
            PlumeClient.draw(g, "amok_" + Senti.of(i).key(), x + 1, y + 1, 31, -1);
            Ui.snug(g, font, Component.translatable("realms_elite.senti." + Senti.of(i).key()).getString(), x + (TILE - 2) / 2, y + 32, TILE - 3, i == senti ? 0xFFFFFFFF : S.inkSoft(), Ui.BODY);
        }
        if (v.ruins + v.mending > 0) {
            Component c = Component.literal((v.ruins > 0 ? v.ruins : v.mending) + " ").append(tr(v.ruins > 0 ? "ruins.count" : "ruins.mending"));
            Ui.snug(g, font, c.getString(), Ui.LX0 + 2 * TILE + (3 * TILE - 2) / 2, Ui.TOP + 3 * 44 + 6, 3 * TILE - 6, S.inkSoft(), Ui.BODY);
        }
        Senti k = Senti.of(senti);
        String key = "realms_elite.senti." + k.key();
        Ui.title(g, font, Component.translatable(key), Ui.RX0, Ui.RTOP, PW, AMOK);
        Ui.text(g, font, feels(k), Ui.RX0, Ui.RTOP + 15, PW, S.inkSoft());
        int y = Ui.RTOP + 30;
        y = part(g, null, Component.translatable(key + ".text"), y);
        y = part(g, tr("senti.fate"), Component.translatable(key + ".fate"), y);
        part(g, tr("senti.weak"), Component.translatable(key + ".weak"), y);
        Ui.wrap(g, font, tr("senti.stock", v.living, Senti.values().length), Ui.RX0, 194, PW, S.inkSoft(), 2);
    }

    private int part(GuiGraphicsExtractor g, @Nullable Component label, Component text, int y) {
        if (label != null) {
            Ui.label(g, font, label, Ui.RX0, y, PW, S.inkSoft());
            y += 11;
        }
        return y + Ui.wrap(g, font, text, Ui.RX0, y, PW, S.ink(), 5) + 4;
    }
}
