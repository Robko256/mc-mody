package sk.realms.elite.reign.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntitySpawnReason;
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
import sk.realms.economy.people.Look;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.core.Reign;
import sk.realms.elite.reign.FormEntity;
import sk.realms.elite.reign.ReignContent;
import sk.realms.elite.reign.ReignMenu;
import sk.realms.elite.reign.ReignMenu.Action;

/** Moc zakladateľa: Ľudia (kohokoľvek nájsť a vojsť za ním), Ponuka moci, Služobníci (rozkazy) a Stvorenie bytosti. */
public class ReignScreen extends FramedScreen<ReignMenu> {
    public static final int PEOPLE = 0, OFFER = 1, SERVANTS = 2, CREATE = 3;
    private static final Skin S = Skin.ELITE;
    private static final int PW = Ui.PAGE_W, HALF = PW / 2 - 2, ROW = 17, ROWS = 7, CELL = 44, AKUMA = 0xFFB57BFF, AMOK = 0xFFFF5CC0;
    private static final String[] ICONS = {"tab_people", "tab_offer", "tab_servants", "tab_create"};

    private ReignMenu.View shown;
    private String query = "", freedom = "20", days = "", name = "", size = "100", will = "20", life = "";
    private @Nullable EditBox typed;
    private int scroll, power, form, face = 1, stage = 1, nature, powers, seen = 1;
    private boolean female, once, memory;
    /** Čo so spomienkou pri odobratí moci (nechať, vymazať, zmeniť). */
    private final Map<Integer, Integer> choice = new HashMap<>();
    private final Map<Integer, FormEntity> dolls = new HashMap<>();

    public ReignScreen(ReignMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.reign." + key, args); }

    private void send(Action action, int number, String data) { ClientPacketDistributor.sendToServer(new ReignMenu.Request(menu.containerId, action.ordinal(), number, data)); }

    private void send(Action action, int number) { send(action, number, ""); }

    private static Identifier art(String name) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/gui/" + name + ".png"); }

    private static void pic(GuiGraphicsExtractor g, String name, int x, int y, int w, int h) { g.blit(art(name), x, y, x + w, y + h, 0, 1, 0, 1); }

    @Override
    protected Skin skin() { return S; }

    @Override
    protected List<Component> tabs() { return List.of(tr("tab.people"), tr("tab.offer"), tr("tab.servants"), tr("tab.create")); }

    @Override
    protected Identifier tabIcon(int index) { return art(ICONS[index]); }

    @Override
    protected Component subtitle() {
        ReignMenu.View v = menu.view();
        return v == null ? tr("title") : tr("stock", v.moths, v.butterflies);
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
            memory = false;
            selectTab(SERVANTS);
            return;
        }
        rebuildWidgets();
        if (typing && typed != null) setFocused(typed);
    }

    @Override
    protected void beforeTabChange(int from, int to) {
        memory = false;
        scroll = 0;
    }

    private ReignMenu.@Nullable Slot slot() {
        ReignMenu.View v = menu.view();
        if (v != null) for (ReignMenu.Slot s : v.slots) if (s.id == v.select) return s;
        return null;
    }

    private UiButton small(int x, int y, int w, Component text, boolean on, Runnable action) { return button(x, y, w, 14, text, on ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, action); }

    /** Políčko na písanie; číslo bez stropu v okne, rozsah posúdi server. */
    private EditBox box(int x, int y, int w, String value, boolean digits, Component hint, java.util.function.Consumer<String> changed) {
        EditBox b = new EditBox(font, gx(x), gy(y), w, 14, hint);
        b.setMaxLength(digits ? 4 : 24);
        if (digits) b.setFilter(s -> s.isEmpty() || s.chars().allMatch(Character::isDigit));
        // Bez tieňa, na svetlom políčku by sa rozmazal.
        b.setHint(hint.copy().withStyle(s -> s.withColor(0x8A7A60).withoutShadow()));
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
            default -> create(v);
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
        int third = (PW - 8) / 3;
        for (Reign.Order o : Reign.Order.values()) {
            int i = o.ordinal();
            small(Ui.RX0 + i % 3 * (third + 4), 117 + i / 3 * 17, third, tr("order." + o.key()), s.order == i, () -> send(Action.ORDER, i)).active = s.magic && !s.driven && (!o.aims() || !v.aim.isEmpty()) && (o != Reign.Order.USE || s.powers != 0);
        }
        int y = 162;
        if (s.being) {
            small(Ui.RX0, y, HALF, tr("come"), false, () -> send(Action.COME, 0)).active = v.magic && !v.away;
            small(Ui.RX0 + HALF + 4, y, HALF, s.deputy.isEmpty() ? tr("deputy") : tr("deputy.off"), false, () -> send(Action.DEPUTY, 0)).active = !s.deputy.isEmpty() || v.detail != null && v.detail.row.player;
            button(Ui.RX0, 180, PW, 14, tr("reshape"), UiButton.Kind.SECONDARY, () -> {
                nature = s.nature;
                will = "" + s.freedom;
                powers = s.powers;
                form = s.form;
                selectTab(CREATE);
            }).active = s.held;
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

    private void create(ReignMenu.View v) {
        box(Ui.LX0, Ui.TOP, PW, name, false, tr("name"), s -> name = s);
        int quarter = (PW - 12) / 4, third = (PW - 8) / 3;
        for (Reign.Form f : Reign.Form.values()) small(Ui.LX0 + f.ordinal() * (quarter + 4), Ui.TOP + 18, quarter, tr("form." + f.key()), form == f.ordinal(), () -> {
            form = f.ordinal();
            rebuildWidgets();
        });
        if (form == 0) {
            small(Ui.LX0 + 92, Ui.TOP + 38, 84, tr(female ? "woman" : "man"), false, () -> {
                female = !female;
                face();
            });
            small(Ui.LX0 + 92, Ui.TOP + 55, 84, tr("stage." + stage), false, () -> {
                stage = stage % 3 + 1;
                rebuildWidgets();
            });
            small(Ui.LX0 + 92, Ui.TOP + 72, 84, tr("face"), false, this::face);
        }
        box(Ui.LX0 + 140, Ui.TOP + 92, 36, size, true, tr("percent"), s -> size = s);
        box(Ui.LX0 + 140, Ui.TOP + 109, 36, will, true, tr("percent"), s -> will = s);
        box(Ui.LX0 + 126, Ui.TOP + 126, 50, life, true, tr("forever"), s -> life = s);
        small(Ui.LX0, 200, PW, tr(once ? "once" : "stays"), once, () -> {
            once = !once;
            rebuildWidgets();
        });
        for (Reign.Nature n : Reign.Nature.values()) small(Ui.RX0 + n.ordinal() * (quarter + 4), Ui.RTOP + 12, quarter, tr("nature." + n.key()), nature == n.ordinal(), () -> {
            nature = n.ordinal();
            rebuildWidgets();
        });
        for (Reign.Power p : Reign.Power.values()) {
            int i = p.ordinal(), bit = 1 << i;
            small(Ui.RX0 + i % 3 * (third + 4), Ui.RTOP + 46 + i / 3 * 17, third, tr("power." + p.key()), (powers & bit) != 0, () -> {
                powers ^= bit;
                power = i;
                rebuildWidgets();
            });
        }
        ReignMenu.Slot s = slot();
        if (s != null && s.being && s.held) button(Ui.RX0, 180, PW, 16, tr("reshape.of", Folk.name(s.name)), UiButton.Kind.SECONDARY, () -> send(Action.RESHAPE, 0, nature + "," + number(will, 0) + "," + powers));
        primary(PW, tr("create"), () -> send(Action.CREATE, 0, form + "," + (female ? 1 : 0) + "," + face + "," + stage + "," + number(size, 100) + "," + nature + "," + number(will, 0) + "," + number(life, 0) + "," + (once ? 1 : 0) + "," + powers + "|" + name)).active = v.butterflies > 0;
    }

    private void face() {
        face = Look.random(new java.util.Random(), female);
        rebuildWidgets();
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
        int size = v == null ? 0 : tab() == PEOPLE ? v.rows.size() : tab() == SERVANTS && !memory ? v.slots.size() : 0;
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

    public void draft(String n, int f, boolean w, int nat, int mask) {
        name = n;
        form = f;
        female = w;
        nature = nat;
        powers = mask;
        face();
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
            int n = tab == PEOPLE ? v.rows.size() : v.slots.size(), top = listTop();
            for (int i = 0; i < Math.min(ROWS, n - scroll); i++) {
                boolean on = tab == PEOPLE ? v.rows.get(i + scroll).id.equals(v.who) : v.slots.get(i + scroll).id == v.select;
                int y = top + i * ROW;
                boolean over = mouseX() - leftPos >= Ui.LX0 && mouseX() - leftPos <= Ui.LX1 && mouseY() - topPos >= y && mouseY() - topPos < y + ROW - 1;
                S.card(g, Ui.LX0, y, Ui.LX1, y + ROW - 2, on || over);
            }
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
            default -> drawCreate(g);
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
            g.fill(Ui.RX0 + 120, y + 3, Ui.RX1, y + 7, 0xFF0E0916);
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
        for (int i = 0; i < Math.min(ROWS, v.slots.size() - scroll); i++) {
            ReignMenu.Slot o = v.slots.get(i + scroll);
            int y = listTop() + i * ROW + 3;
            Skin.diamond(g, Ui.LX0 + 7, y + 5, 2, o.being ? AMOK : AKUMA, 0xFFFFFFFF);
            Ui.text(g, font, Folk.name(o.name), Ui.LX0 + 14, y, 92, S.ink());
            Ui.textRight(g, font, tr(o.being ? "form." + Reign.Form.of(o.form).key() : "power." + Reign.Power.of(o.identity).key()).getString(), Ui.LX1 - 5, y, o.left >= 0 ? 0xFFFF7A6A : S.inkSoft());
        }
        if (s == null) {
            Ui.wrap(g, font, tr("empty"), Ui.LX0, Ui.TOP, PW, S.inkSoft(), 6);
            Ui.title(g, font, tr("tab.servants"), Ui.RX0, Ui.RTOP, PW, AKUMA);
            Ui.wrap(g, font, tr("empty.text"), Ui.RX0, Ui.RTOP + 20, PW, S.ink(), 9);
            return;
        }
        if (s.being) doll(g, Ui.RX0, Ui.RTOP - 2, Ui.RX0 + 38, Ui.RTOP + 46, s.form, s.look, s.stage);
        else pic(g, "agent_" + Reign.Power.of(s.identity).key(), Ui.RX0, Ui.RTOP - 2, 38, 38);
        Ui.title(g, font, Folk.name(s.name), Ui.RX0 + 44, Ui.RTOP, PW - 44, s.being ? AMOK : AKUMA);
        Ui.text(g, font, tr(s.being ? "form." + Reign.Form.of(s.form).key() : "power." + Reign.Power.of(s.identity).key()), Ui.RX0 + 44, Ui.RTOP + 15, 80, S.inkSoft());
        Ui.textRight(g, font, s.blocks < 0 ? tr("elsewhere").getString() : tr("blocks", s.blocks).getString(), Ui.RX1, Ui.RTOP + 15, S.inkSoft());
        g.fill(Ui.RX0 + 44, Ui.RTOP + 28, Ui.RX1, Ui.RTOP + 33, 0xFF0E0916);
        g.fill(Ui.RX0 + 44, Ui.RTOP + 28, Ui.RX0 + 44 + (PW - 44) * s.health / 100, Ui.RTOP + 33, s.being ? AMOK : AKUMA);
        Ui.wrap(g, font, state(s), Ui.RX0, Ui.RTOP + 48, PW, s.left >= 0 ? 0xFFFF7A6A : S.ink(), 2);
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

    private void drawCreate(GuiGraphicsExtractor g) {
        doll(g, Ui.LX0, Ui.TOP + 34, Ui.LX0 + 88, Ui.TOP + 92, form, face, stage);
        Reign.Form f = Reign.Form.of(form);
        Ui.text(g, font, tr("size"), Ui.LX0, Ui.TOP + 95, 136, S.inkSoft());
        Ui.text(g, font, tr("freedom"), Ui.LX0, Ui.TOP + 112, 136, S.inkSoft());
        Ui.text(g, font, tr("life"), Ui.LX0, Ui.TOP + 129, 136, S.inkSoft());
        if (form != 0) Ui.wrap(g, font, tr("form." + f.key() + ".text"), Ui.LX0 + 92, Ui.TOP + 38, 84, S.inkSoft(), 4);
        Ui.label(g, font, tr("nature"), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
        Ui.label(g, font, tr("powers"), Ui.RX0, Ui.RTOP + 34, PW, S.inkSoft());
        Ui.wrap(g, font, powers == 0 ? tr("powers.none") : tr("power." + Reign.Power.of(power).key() + ".text"), Ui.RX0, Ui.RTOP + 116, PW, S.ink(), 4);
    }

    /** Bytosť naživo v okne; postava existuje len tu. */
    private void doll(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int form, int look, int stage) {
        FormEntity e = dolls.computeIfAbsent(form, f -> {
            var type = switch (Reign.Form.of(f)) {
                case HUMAN -> ReignContent.HUMAN;
                case GUARD -> ReignContent.GUARD;
                case HOUND -> ReignContent.HOUND;
                case RAVEN -> ReignContent.RAVEN;
            };
            return type.get().create(minecraft.level, EntitySpawnReason.LOAD);
        });
        if (e == null) return;
        e.show(look, stage);
        int s = (int) ((y1 - y0 - 4) / Math.max(1.2F, e.getBbHeight()));
        g.pose().pushMatrix();
        g.pose().translate(-leftPos, -topPos);
        InventoryScreen.extractEntityInInventoryFollowsMouse(g, leftPos + x0, topPos + y0, leftPos + x1, topPos + y1, s, 0.0625F, mouseX(), mouseY(), e);
        g.pose().popMatrix();
    }
}
