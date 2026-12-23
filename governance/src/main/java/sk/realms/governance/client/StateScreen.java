package sk.realms.governance.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.client.LedgerScreen;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.governance.core.Constitution;
import sk.realms.governance.core.Flag;
import sk.realms.governance.core.Holder;
import sk.realms.governance.core.Motion;
import sk.realms.governance.core.Party;
import sk.realms.governance.core.Person;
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
    protected long balance() { return state() == null ? view().funds : view().treasury; }

    @Override
    protected Status message() { return view().message.isEmpty() ? null : new Status(Component.translatable(view().message), view().ok); }

    @Override
    protected Component tr(String key, Object... args) { return Component.translatable("realms_governance." + key, args); }

    protected String text(String key, Object... args) { return I18n.get("realms_governance." + key, args); }

    protected static String key(Enum<?> e) { return e.name().toLowerCase(Locale.ROOT); }

    protected String holder(Constitution c, Holder h) { return h == Holder.HEAD ? headTitle(c) : h == Holder.COUNCIL ? councilName(c) : text("holder." + key(h)); }

    protected String headTitle(Constitution c) { return c.headTitle.isEmpty() ? text("title." + key(c.form)) : c.headTitle; }

    protected String councilName(Constitution c) { return c.councilName.isEmpty() ? text("assembly." + key(c.form)) : c.councilName; }

    protected String motionName(Motion m) {
        if (m.tax != null) return text("motion.tax", text("tax." + key(m.tax)), m.option);
        return m.person != null ? text("motion." + key(m.kind), m.person.name) : m.law != null ? text("motion.law", text("law." + key(m.law))) : text("motion." + key(m.kind));
    }

    protected void send(Action action, int number, String text) { ClientPacketDistributor.sendToServer(GovNetwork.Request.of(menu.containerId, action, number, text)); }

    /** Prechod do ostatných dvoch okien štátu. */
    protected void switchButtons() {
        int x = LX0;
        for (Window w : Window.values()) {
            if (w == menu.window()) continue;
            button(x, Ui.ACTION_Y, 86, Ui.ACTION_H, tr("to_" + key(w)), UiButton.Kind.SECONDARY, () -> send(Action.SWITCH, w.ordinal(), ""));
            x += 90;
        }
    }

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
