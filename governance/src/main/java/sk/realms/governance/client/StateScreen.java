package sk.realms.governance.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.ToIntFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.LedgerScreen;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.governance.core.Constitution;
import sk.realms.governance.core.Flag;
import sk.realms.governance.core.Holder;
import sk.realms.governance.core.Law;
import sk.realms.governance.core.Motion;
import sk.realms.governance.core.Party;
import sk.realms.governance.core.Person;
import sk.realms.governance.core.Power;
import sk.realms.governance.core.Realm;
import sk.realms.governance.core.State;
import sk.realms.governance.menu.GovMenu;
import sk.realms.governance.menu.Window;
import sk.realms.governance.net.GovNetwork;
import sk.realms.governance.net.GovNetwork.Action;
import sk.realms.governance.net.GovView;

/** Spoločný základ okien štátu: údaje zo servera, texty modu, políčka a polkruh kresiel. */
public abstract class StateScreen extends LedgerScreen<GovMenu> {
    private static final int GOOD = 60, WEAK = 40;

    protected StateScreen(GovMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "state"); }

    protected GovView view() { return menu.view(); }

    protected State state() { return view().state; }

    protected boolean head() { return loaded() && view().head; }

    @Override
    protected boolean loaded() { return menu.view() != null; }

    @Override
    protected long balance() { return stateMoney() ? view().treasury : view().funds; }

    /** Číslo vpravo hore je pokladnica štátu (inak účet hráča). */
    protected boolean stateMoney() { return state() != null; }

    /** Štítok vždy povie, čie peniaze ukazuje; keď je miesta málo, rámec nechá len sumu vo farbe. */
    @Override
    protected java.util.List<Chip> chips() {
        if (!loaded()) return java.util.List.of();
        boolean st = state() != null && stateMoney();
        return java.util.List.of(new Chip(tr(st ? "chip.state" : view().purse ? "chip.town" : "chip.account", money(balance())), st ? Ui.GREEN_CHIP : Ui.HEADER_TEXT));
    }

    @Override
    protected Status message() { return view().message.isEmpty() ? null : new Status(Component.translatable(view().message), view().ok); }

    @Override
    protected Component tr(String key, Object... args) { return Component.translatable("realms_governance." + key, args); }

    protected String text(String key, Object... args) { return I18n.get("realms_governance." + key, args); }

    protected static String key(Enum<?> e) { return e.name().toLowerCase(Locale.ROOT); }

    protected String holder(Constitution c, Holder h) { return h == Holder.HEAD ? headTitle(c) : h == Holder.COUNCIL ? councilName(c) : text("holder." + key(h)); }

    protected String headTitle(Constitution c) { return c.headTitle.isEmpty() ? text("title." + key(c.form)) : c.headTitle; }

    protected String councilName(Constitution c) { return c.councilName.isEmpty() ? text("assembly." + key(c.form)) : c.councilName; }

    protected String landOf(String key) {
        for (GovView.Land l : view().lands) if (l.key().equals(key)) return land(l.name());
        return land("@" + key);
    }

    protected String motionName(Motion m) {
        if (m.treaty != null) return text("motion.treaty." + m.option, text("treaty." + key(m.treaty)), landOf(m.other));
        if (m.kind == Motion.Kind.WAR) return text("motion.war", landOf(m.other));
        if (m.kind == Motion.Kind.DUTY) return text("motion.duty", landOf(m.other), m.option);
        if (m.kind == Motion.Kind.EMBARGO) return text("motion.embargo." + m.option, landOf(m.other));
        if (m.kind == Motion.Kind.LEAGUE) return text("motion.league." + Math.min(5, m.option), m.option == Motion.INVITE ? landOf(m.other) : m.text);
        if (m.tax != null) return text("motion.tax", text("tax." + key(m.tax)), m.option);
        return m.person != null ? text("motion." + key(m.kind), m.person.name) : m.law != null ? text("motion.law", text("law." + key(m.law))) : text("motion." + key(m.kind));
    }

    /** Meno cudzej krajiny príde ako kľúč so zavináčom, mestskej firmy s mriežkou, ostatné mená priamo. */
    static String land(String word) { return word.startsWith("@") ? I18n.get("realms_economy.trade.city." + word.substring(1)) : word.startsWith("#") ? I18n.get(word.substring(1)) : word; }

    protected void send(Action action, int number, String text) { ClientPacketDistributor.sendToServer(GovNetwork.Request.of(menu.containerId, action, number, text)); }

    /** Prechod do ostatných okien štátu: dva riadky dole na ľavej strane, tlačidlá v riadku rovnako široké. */
    protected void switchButtons() {
        List<Window> all = java.util.Arrays.stream(Window.values()).filter(w -> w != menu.window()).toList();
        int first = (all.size() + 1) / 2, gap = 3;
        for (int i = 0; i < all.size(); i++) {
            Window w = all.get(i);
            int in = i < first ? first : all.size() - first, at = i < first ? i : i - first, wide = (PW - gap * (in - 1)) / in, x = LX0 + at * (wide + gap);
            button(x, Ui.ACTION_Y + (i < first ? 0 : Ui.ACTION_H + 2), at == in - 1 ? LX1 - x : wide, Ui.ACTION_H, tr("to_" + key(w)), UiButton.Kind.SECONDARY, () -> send(Action.SWITCH, w.ordinal(), ""));
        }
    }

    protected boolean may() { return view().propose == Realm.Refusal.NONE; }

    protected boolean iDecide(Power p) { return minecraft.player.getUUID().equals(Realm.decidingPlayer(state(), Realm.decider(state(), p))); }

    protected String myId() { return minecraft.player.getUUID().toString(); }

    protected @Nullable Motion open(Law l) { return state().motions.stream().filter(m -> m.law == l && m.status == Motion.Status.OPEN).findFirst().orElse(null); }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (getFocused() instanceof EditBox b && b != box && b.isFocused() && !event.isEscape()) {
            b.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    protected void field(int x, int y, int w, int max, String value, String hint, Consumer<String> changed) {
        EditBox b = addRenderableWidget(new EditBox(font, gx(x), gy(y), w, 16, tr("field")));
        b.setMaxLength(max);
        b.setValue(value);
        b.setHint(Component.literal(hint).withStyle(st -> st.withColor(Ui.INK_DISABLED).withoutShadow()));
        b.setResponder(s -> {
            changed.accept(s);
            refresh();
        });
    }

    protected int title(GuiGraphicsExtractor g, String text, int y) {
        Ui.title(g, font, Component.literal(text), RX0, y, PW, Ui.INK);
        return y + 17;
    }

    protected int para(GuiGraphicsExtractor g, Component text, int y, int lines) { return y + Ui.wrap(g, font, text, RX0, y, PW, Ui.INK_SOFT, lines); }

    protected void line(GuiGraphicsExtractor g, String label, String value, int y) { right(g, Component.literal(label), value, y, Ui.INK); }

    /** Stupnica s 11 políčkami; kliknutím sa vyberie hodnota, tmavá značka je platná hodnota. */
    protected void scale(GuiGraphicsExtractor g, int x0, int y, int step, int now, int valid, boolean edit, int color, IntConsumer change) {
        for (int i = 0; i <= 10; i++) {
            int x = x0 + i * 16, value = i * step;
            g.fill(x, y, x + 15, y + 9, Ui.CARD_EDGE);
            g.fill(x + 1, y + 1, x + 14, y + 8, i == 0 ? now == 0 ? Ui.INK_SOFT : Ui.PAPER_CARD : value <= now ? color : Ui.PAPER_CARD);
            if (value == valid) g.fill(x + 2, y + 9, x + 13, y + 11, Ui.INK);
            if (edit) row(g, x, y - 1, 16, 12, false, () -> change.accept(value));
        }
    }

    /** Pod návrhom: čo sa už hlasuje, kto rozhodne alebo prečo hráč nesmie. */
    protected void note(GuiGraphicsExtractor g, @Nullable Motion m, Power p, int y) {
        if (m != null) para(g, tr("money.open", motionName(m), view().estimates.getOrDefault(m.id, 0)), y, 3);
        else if (may()) para(g, tr("decides", holder(state().constitution, Realm.decider(state(), p))), y, 2);
        else para(g, tr("refusal." + key(view().propose)), y, 2);
    }

    /** Zákon s vysvetlením a výberom znenia klikom. */
    protected void rule(GuiGraphicsExtractor g, Law l, int option, IntConsumer change) {
        State s = state();
        int y = para(g, tr("law." + key(l) + ".text"), title(g, text("law." + key(l)), Ui.RTOP), 4) + 5;
        for (int o = 0; o < l.order.length; o++) {
            int value = o;
            if (may()) check(g, RX0, y, PW, tr("law." + key(l) + "." + o), option == o, () -> change.accept(value));
            else Ui.text(g, font, tr("law." + key(l) + "." + o), RX0 + 12, y, PW - 12, o == s.law(l) ? Ui.INK : Ui.INK_DISABLED);
            y += 12;
        }
        y = para(g, tr("law." + key(l) + "." + (may() ? option : s.law(l)) + ".text"), y + 5, 4) + 8;
        note(g, open(l), Power.LAWS, y);
    }

    protected static int colour(int percent) { return percent >= GOOD ? 0xFF4E8A3A : percent >= WEAK ? 0xFFD9A92B : 0xFF9B2C1F; }

    /** Farba strany; 0 = bez strany. */
    protected int partyColour(int id) {
        Party p = state().party(id);
        return p == null ? 0xFFB9AE98 : rgb(p.color);
    }

    protected static int rgb(int index) { return 0xFF000000 | Flag.COLORS[Math.floorMod(index, Flag.COLORS.length)]; }

    protected static void swatch(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x, y, x + 8, y + 8, Ui.INK);
        g.fill(x + 1, y + 1, x + 7, y + 7, color);
    }

    /** Vo volenej rade farba strany, inak oddanosť hlave štátu. */
    protected void seats(GuiGraphicsExtractor g) {
        State s = state();
        if (s.council.stream().noneMatch(p -> p.party > 0)) {
            seats(g, s.council.stream().sorted(java.util.Comparator.comparingInt(p -> -p.loyalty)).toList(), p -> colour(p.loyalty));
            return;
        }
        // Zľava doprava podľa programu: štát vľavo, trh vpravo, aby susedili podobné strany.
        ToIntFunction<Person> place = p -> s.party(p.party) == null ? 50 : s.party(p.party).market;
        seats(g, s.council.stream().sorted(java.util.Comparator.comparingInt(place).thenComparingInt(p -> p.party)).toList(), p -> partyColour(p.party));
    }

    private void seats(GuiGraphicsExtractor g, List<Person> sorted, ToIntFunction<Person> colour) {
        int n = sorted.size(), rows = n < 8 ? 1 : n < 24 ? 2 : n < 50 ? 3 : n < 90 ? 4 : 6, size = n < 50 ? 8 : n < 90 ? 6 : 4;
        double inner = n < 8 ? 40 : 58 - rows * (size + 1.6), total = 0;
        for (int r = 0; r < rows; r++) total += inner + r * (size + 1.6);
        // Kreslá sa rozdelia medzi rady podľa ich dĺžky a zoradia podľa uhla, aby farby tvorili výseky.
        List<double[]> places = new ArrayList<>();
        int left = n;
        for (int r = 0; r < rows; r++) {
            double radius = inner + r * (size + 1.6);
            int k = r == rows - 1 ? left : (int) Math.round(n * radius / total);
            left -= k;
            for (int i = 0; i < k; i++) {
                double a = k == 1 ? Math.PI / 2 : Math.PI * i / (k - 1);
                places.add(new double[]{a, radius});
            }
        }
        places.sort(java.util.Comparator.comparingDouble(p -> p[0]));
        int cx = (LX0 + LX1) / 2, cy = 106;
        for (int i = 0; i < n; i++) {
            double[] p = places.get(i);
            int x = (int) Math.round(cx - Math.cos(p[0]) * p[1] * 1.3) - size / 2, y = (int) Math.round(cy - Math.sin(p[0]) * p[1] * .85) - size / 2;
            g.fill(x, y, x + size, y + size, Ui.INK);
            g.fill(x + 1, y + 1, x + size - 1, y + size - 1, colour.applyAsInt(sorted.get(i)));
        }
    }

    /** Stlačí hlavné tlačidlo; len pre snímky náhľadu. */
    public void pressMain() { if (main != null && main.active) main.onPress(new net.minecraft.client.input.MouseButtonInfo(0, 0)); }
}
