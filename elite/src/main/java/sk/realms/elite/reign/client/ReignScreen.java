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
import sk.realms.elite.core.Akuma;
import sk.realms.elite.core.Kind;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Senti;
import sk.realms.elite.reign.ReignMenu;
import sk.realms.elite.reign.ReignMenu.Action;

/** Moc zakladateľa: Ľudia (kohokoľvek nájsť a vojsť za ním), Akumovia (koho z človeka urobiť, s obrázkom a popisom), Služobníci (rozkazy) a sedemnásť Amokov. */
public class ReignScreen extends FramedScreen<ReignMenu> {
    public static final int PEOPLE = 0, OFFER = 1, SERVANTS = 2, SENTI = 3;
    private static final Skin S = Skin.ELITE;
    private static final int PW = Ui.PAGE_W, HALF = PW / 2 - 2, ROW = 17, ROWS = 7, TILE = 35, COLS = 5, AKUMA = 0xFFB57BFF, AMOK = 0xFF5C8BFF;

    private ReignMenu.View shown;
    private String query = "";
    private @Nullable EditBox typed;
    private int scroll, power = -1, senti, seen = 1;
    private boolean memory, held, ultra;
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
            int to = v.tab;
            v.tab = -1;
            memory = held = false;
            selectTab(to);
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

    /** Podoby v poradí, v akom sa k človeku hodia; z tvora vznikne jediná. Bez vybraného hostiteľa všetky. */
    private static List<Integer> choices(ReignMenu.View v) {
        if (v.beast > 0) return List.of(v.beast - 1);
        ReignMenu.Detail d = v.detail;
        List<Integer> out = new ArrayList<>();
        for (Akuma k : Akuma.values()) if (d == null || k.human()) out.add(k.ordinal());
        if (d != null && !d.fits.isEmpty()) out.sort(java.util.Comparator.comparingInt(i -> -d.fits.get(i)));
        return out;
    }

    /** Vybraná podoba; kým si Argos nevyberie, tá, ktorá sa hodí najviac. */
    private int power(ReignMenu.View v) {
        List<Integer> all = choices(v);
        return all.contains(power) ? power : all.getFirst();
    }

    private void offer(ReignMenu.View v) {
        ReignMenu.Detail d = v.detail;
        int k = power(v);
        boolean fits = v.beast > 0 || d != null && !d.row.player && d.adult && d.row.servant == 0;
        small(Ui.RX0, 180, PW, tr(ultra ? "ultra.on" : "ultra.off"), ultra, () -> {
            ultra = !ultra;
            rebuildWidgets();
        }).active = fits;
        primary(PW, tr("offer"), () -> send(Action.OFFER, k, ultra ? "1" : "")).active = fits && v.magic && v.moths > 0 && !v.taken.contains(k) && v.taken.size() < Akuma.LIMIT;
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
        if (held && s.senti > 0) {
            held(s);
            return;
        }
        int third = (PW - 8) / 3;
        for (Reign.Order o : Reign.Order.values()) {
            int i = o.ordinal();
            small(Ui.RX0 + i % 3 * (third + 4), 117 + i / 3 * 17, third, tr("order." + o.key()), s.order == i, () -> send(Action.ORDER, i)).active = s.magic && !s.driven && (!o.aims() || !v.aim.isEmpty() || o == Reign.Order.USE && kind(s) != null && !kind(s).aims()) && (o != Reign.Order.USE || kind(s) != null);
        }
        int y = 162;
        if (s.akuma == 0) {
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
        small(Ui.RX0, 180, HALF, tr(s.purpose ? "purpose.off" : "purpose.on"), false, () -> send(Action.PURPOSE, 0));
        small(Ui.RX0 + HALF + 4, 180, HALF, s.deputy.isEmpty() ? tr("deputy") : tr("deputy.off"), false, () -> send(Action.DEPUTY, 0)).active = !s.deputy.isEmpty() || v.detail != null && v.detail.row.player;
        primary(PW, tr("take"), () -> {
            if (s.being) {
                send(Action.END, 0);
                return;
            }
            memory = true;
            choice.clear();
            rebuildWidgets();
        });
    }

    /** Druh, ktorým sa riadi. */
    private static @Nullable Kind kind(ReignMenu.Slot s) { return s.senti > 0 ? Senti.of(s.senti - 1) : s.akuma > 0 ? Akuma.of(s.akuma - 1) : null; }

    private static int tint(ReignMenu.Slot s) { return s.akuma > 0 ? AKUMA : AMOK; }

    private static String face(Kind k) { return (k instanceof Akuma ? "akuma_" : "amok_") + k.key(); }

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
        if (v != null && tab() == OFFER && x - leftPos <= Ui.SPINE) {
            scroll = Math.clamp(scroll - (int) Math.signum(dy), 0, Math.max(0, (choices(v).size() + COLS - 1) / COLS - 4));
            return true;
        }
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
            if (tab() == OFFER && x / TILE < COLS && y / 44 < 4 && (y / 44 + scroll) * COLS + x / TILE < choices(v).size()) {
                power = choices(v).get((y / 44 + scroll) * COLS + x / TILE);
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
    public void choose(int p, boolean strong) {
        power = p;
        ultra = strong;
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
        if (tab == OFFER) {
            List<Integer> all = choices(v);
            for (int i = scroll * COLS; i < Math.min(all.size(), (scroll + 4) * COLS); i++) {
                int x = Ui.LX0 + i % COLS * TILE, y = Ui.TOP + (i / COLS - scroll) * 44;
                S.card(g, x, y, x + TILE - 2, y + 42, all.get(i) == power(v));
            }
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
        List<Integer> all = choices(v);
        int on = power(v);
        for (int i = scroll * COLS; i < Math.min(all.size(), (scroll + 4) * COLS); i++) {
            int x = Ui.LX0 + i % COLS * TILE, y = Ui.TOP + (i / COLS - scroll) * 44, n = all.get(i);
            Akuma k = Akuma.of(n);
            // Koho už má, toho druhýkrát nevytvorí.
            PlumeClient.draw(g, face(k), x + 1, y + 1, 31, v.taken.contains(n) ? 0x50FFFFFF : -1);
            Ui.snug(g, font, Component.translatable(k.tag()).getString(), x + (TILE - 2) / 2, y + 32, TILE - 3, n == on ? 0xFFFFFFFF : S.inkSoft(), Ui.BODY);
        }
        int rows = (all.size() + COLS - 1) / COLS;
        if (rows > 4) {
            // Koľko je ešte pod okrajom.
            int h = 4 * 44 - 2, bar = h * 4 / rows, top = Ui.TOP + (h - bar) * scroll / (rows - 4);
            g.fill(Ui.LX1 + 2, Ui.TOP, Ui.LX1 + 4, Ui.TOP + h, Ui.RAIL);
            g.fill(Ui.LX1 + 2, top, Ui.LX1 + 4, top + bar, AKUMA);
        }
        Akuma k = Akuma.of(on);
        PlumeClient.draw(g, face(k), Ui.RX0, Ui.RTOP - 2, 44, -1);
        Ui.title(g, font, Component.translatable(k.tag()), Ui.RX0 + 50, Ui.RTOP + 4, PW - 50, AKUMA);
        Ui.wrap(g, font, Component.translatable(k.tag() + ".wrong"), Ui.RX0 + 50, Ui.RTOP + 20, PW - 50, S.inkSoft(), 2);
        int y = Ui.RTOP + 47;
        y += Ui.wrap(g, font, Component.translatable(k.tag() + ".text"), Ui.RX0, y, PW, S.ink(), 5) + 3;
        y += Ui.wrap(g, font, tr("akuma.weak", Component.translatable(k.tag() + ".weak")), Ui.RX0, y, PW, S.inkSoft(), 3) + 3;
        Component who = d == null && v.beast == 0 ? tr("offer.nobody") : v.beast > 0 ? tr("offer.beast", Folk.name(v.aim)) : d.row.player ? tr("offer.player") : d.row.servant > 0 ? tr("offer.taken", Folk.name(d.row.name)) : !d.adult ? tr("refusal.child")
                : v.taken.contains(on) ? tr("refusal.same") : v.taken.size() >= Akuma.LIMIT ? tr("refusal.three") : answer(d, on);
        Ui.wrap(g, font, who, Ui.RX0, Math.max(y, 152), PW, AKUMA, 2);
    }

    /** Čo by na ponuku povedal a prečo; ultrakuma sa nepýta. */
    private Component answer(ReignMenu.Detail d, int k) {
        int verdict = d.verdicts.isEmpty() ? 0 : d.verdicts.get(k);
        if (ultra) return tr("offer.ultra", Folk.name(d.row.name));
        Component c = Component.translatable("realms_elite.reign.verdict." + verdict, Folk.name(d.row.name), d.fits.get(k));
        if (verdict == 0 || d.reasons.isEmpty()) return c;
        Component why = Component.empty();
        for (String x : d.reasons.get(k)) why = why.copy().append(why.getString().isEmpty() ? "" : ", ").append(Component.translatable("realms_economy.mind.reason." + x));
        return c.copy().append(" ").append(why);
    }

    private Component state(ReignMenu.Slot s) {
        if (s.driven) return tr("state.driven");
        if (s.halted) return tr("state.halted");
        if (s.down > 0) return tr("state.down", s.down);
        if (s.purpose && s.target.isEmpty() && kind(s) != null) return Component.translatable(kind(s).tag() + ".fate");
        return s.target.isEmpty() ? tr("state." + Reign.Order.of(s.order).key()) : tr("state." + Reign.Order.of(s.order).key(), Folk.name(s.target));
    }

    private void drawServants(GuiGraphicsExtractor g, ReignMenu.View v) {
        ReignMenu.Slot s = slot();
        if (memory && s != null) {
            drawMemory(g, s);
            return;
        }
        if (held && s != null && s.senti > 0) {
            drawHeld(g, s);
            return;
        }
        for (int i = 0; i < Math.min(ROWS, v.slots.size() - scroll); i++) {
            ReignMenu.Slot o = v.slots.get(i + scroll);
            int y = listTop() + i * ROW + 3;
            Skin.diamond(g, Ui.LX0 + 7, y + 5, 2, tint(o), 0xFFFFFFFF);
            Ui.text(g, font, Folk.name(o.name), Ui.LX0 + 14, y, 92, S.ink());
            Ui.textRight(g, font, (o.akuma > 0 ? Component.translatable(kind(o).tag()) : tr(o.halted ? "state.halted.short" : o.purpose ? "state.purpose.short" : "state." + Reign.Order.of(o.order).key() + ".short")).getString(), Ui.LX1 - 5, y, o.halted ? 0xFFFF7A6A : S.inkSoft());
        }
        if (s == null) {
            Ui.wrap(g, font, tr("empty"), Ui.LX0, Ui.TOP, PW, S.inkSoft(), 6);
            Ui.title(g, font, tr("tab.servants"), Ui.RX0, Ui.RTOP, PW, AKUMA);
            Ui.wrap(g, font, tr("empty.text"), Ui.RX0, Ui.RTOP + 20, PW, S.ink(), 9);
            return;
        }
        if (kind(s) != null) PlumeClient.draw(g, face(kind(s)), Ui.RX0, Ui.RTOP - 2, 38, -1);
        Ui.title(g, font, Folk.name(s.name), Ui.RX0 + 44, Ui.RTOP, PW - 44, tint(s));
        Ui.text(g, font, s.akuma > 0 ? Component.translatable(kind(s).tag()) : kind(s) == null ? Component.empty() : feels(kind(s)), Ui.RX0 + 44, Ui.RTOP + 15, 80, S.inkSoft());
        Ui.textRight(g, font, s.blocks < 0 ? tr("elsewhere").getString() : tr("blocks", s.blocks).getString(), Ui.RX1, Ui.RTOP + 15, S.inkSoft());
        g.fill(Ui.RX0 + 44, Ui.RTOP + 28, Ui.RX1, Ui.RTOP + 33, Ui.RAIL);
        g.fill(Ui.RX0 + 44, Ui.RTOP + 28, Ui.RX0 + 44 + (PW - 44) * s.health / 100, Ui.RTOP + 33, tint(s));
        Ui.wrap(g, font, state(s), Ui.RX0, Ui.RTOP + 48, PW, S.ink(), 2);
        if (s.akuma == 0) {
            Ui.wrap(g, font, senti(s), Ui.RX0, Ui.RTOP + 71, PW, S.inkSoft(), 2);
            Ui.text(g, font, v.aim.isEmpty() ? tr("aim.none") : tr("aim", Folk.name(v.aim)), Ui.RX0, 150, PW, v.aim.isEmpty() ? S.inkOff() : S.ink());
            return;
        }
        Ui.wrap(g, font, tr("akuma.weak", Component.translatable(kind(s).tag() + ".weak")), Ui.RX0, Ui.RTOP + 71, PW, S.inkSoft(), 2);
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
    private static Component feels(Kind k) {
        Component c = Component.empty();
        for (Emotion e : k.feels()) c = c.copy().append(c.getString().isEmpty() ? "" : " + ").append(Component.translatable(e.key()));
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
