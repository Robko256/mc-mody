package sk.realms.elite.judge.client;

import static sk.realms.elite.judge.client.LawWheel.tr;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.mind.Folk;
import sk.realms.elite.judge.Judge;
import sk.realms.elite.judge.Judge.Kind;
import sk.realms.elite.judge.Judge.Penalty;
import sk.realms.elite.judge.Judge.Power;
import sk.realms.elite.judge.Judge.Rule;
import sk.realms.elite.judge.Judge.State;
import sk.realms.elite.judge.JudgeMenu;
import sk.realms.elite.judge.JudgeNetwork;
import sk.realms.elite.judge.JudgeNetwork.Action;

/** Súdna sieň: prísahy, písanie novej, moci, pravidlá tribunálu a ovládanie. Obyčajný účastník vidí len prvú stranu. */
public class JudgeScreen extends FramedScreen<JudgeMenu> {
    public static final int TAB_OATHS = 0, TAB_WRITE = 1, TAB_POWERS = 2, TAB_TRIBUNAL = 3, TAB_HOW = 4;
    private static final Skin S = Skin.OATH;
    private static final int PW = Ui.PAGE_W, ROW = 23, ROWS = 6, CARD = 57, KIND = 19, KIND_Y = 52;
    private JudgeMenu.View shown;
    private int page, chosen;
    private @Nullable EditBox days, goal, bail;

    public JudgeScreen(JudgeMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private void send(Action action, long number) { ClientPacketDistributor.sendToServer(new JudgeNetwork.Request(menu.containerId, action.ordinal(), number, "")); }

    /** Najprv odošle rozpísané čísla, potom samotné želanie. */
    private void write(Action action, long number) {
        flush(days, Action.DAYS);
        flush(goal, Action.GOAL);
        flush(bail, Action.BAIL);
        send(action, number);
    }

    private void flush(@Nullable EditBox box, Action action) { if (box != null) send(action, number(box)); }

    private static long number(EditBox box) {
        try {
            return box.getValue().isEmpty() ? 0 : Long.parseLong(box.getValue());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    @Override
    protected Skin skin() { return S; }

    @Override protected boolean ready() { return menu.view() != null; }

    @Override
    protected List<Component> tabs() {
        JudgeMenu.View v = menu.view();
        return v == null || !v.judge ? List.of(tr("tab.oaths")) : List.of(tr("tab.oaths"), tr("tab.write"), tr("tab.powers"), tr("tab.tribunal"), tr("tab.how"));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (menu.view() == shown) return;
        boolean first = shown == null;
        shown = menu.view();
        if (first && shown.write) selectTab(TAB_WRITE);
        else rebuildWidgets();
    }

    private List<JudgeMenu.Row> oaths() { return menu.view() == null ? List.of() : menu.view().oaths; }

    /** Ponuka má prednosť pred všetkým, čo je v zozname. */
    private JudgeMenu.@Nullable Row row() {
        JudgeMenu.View v = menu.view();
        if (v == null) return null;
        if (v.offer != null) return v.offer;
        for (JudgeMenu.Row r : v.oaths) if (r.id == chosen) return r;
        return v.oaths.isEmpty() ? null : v.oaths.getFirst();
    }

    private static int listY(int i) { return Ui.TOP + i * ROW; }

    private static int cardX(int i) { return i < 3 ? Ui.LX0 : Ui.RX0; }

    private static int cardY(int i) { return i < 3 ? Ui.TOP - 1 + i * (CARD + 1) : Ui.RTOP + 8 + (i - 3) * (CARD + 3); }

    private static ItemStack item(String id) {
        Identifier key = Identifier.tryParse(id);
        return key == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.getOptional(key).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    // ------------------------------------------------------------------ prvky

    @Override
    protected void initTab(int tab) {
        JudgeMenu.View v = menu.view();
        days = goal = bail = null;
        if (v == null) return;
        switch (tab) {
            case TAB_OATHS -> initOaths(v);
            case TAB_WRITE -> initWrite(v);
            case TAB_POWERS -> {
                for (Power p : Power.values()) {
                    int i = p.ordinal();
                    button(cardX(i) + PW - 56, cardY(i) + 4, 52, 12, tr(i == v.selected ? "powers.chosen" : "powers.choose"), UiButton.Kind.SECONDARY, () -> send(Action.SELECT, i)).selected(i == v.selected);
                }
            }
            case TAB_TRIBUNAL -> {
                for (Rule r : Rule.values()) {
                    int i = r.ordinal();
                    boolean on = (v.rules & 1 << i) != 0;
                    button(cardX(i) + PW - 56, cardY(i) + 4, 52, 12, tr(on ? "tribunal.on" : "tribunal.off"), UiButton.Kind.SECONDARY, () -> send(Action.RULE, i)).selected(on);
                }
            }
            default -> { }
        }
    }

    private void initOaths(JudgeMenu.View v) {
        int pages = Math.max(1, (v.oaths.size() + ROWS - 1) / ROWS), half = (PW - 4) / 2;
        page = Math.clamp(page, 0, pages - 1);
        if (pages > 1) {
            button(Ui.LX0, Ui.ACTION_Y, half, Ui.ACTION_H, tr("oaths.newer"), UiButton.Kind.SECONDARY, () -> turn(-1)).active = page > 0;
            button(Ui.LX0 + half + 4, Ui.ACTION_Y, half, Ui.ACTION_H, tr("oaths.older"), UiButton.Kind.SECONDARY, () -> turn(1)).active = page < pages - 1;
        }
        JudgeMenu.Row r = row();
        if (r == null) return;
        if (r == v.offer) {
            button(Ui.RX0, Ui.ACTION_Y, half, Ui.ACTION_H, tr("offer.no"), UiButton.Kind.DANGER, () -> send(Action.NO, 0));
            button(Ui.RX0 + half + 4, Ui.ACTION_Y, half, Ui.ACTION_H, tr("offer.yes"), UiButton.Kind.PRIMARY, () -> send(Action.YES, 0));
            return;
        }
        if (r.release) button(Ui.RX0, Ui.ACTION_Y, r.fulfil ? half : PW, Ui.ACTION_H, tr("oaths.release"), UiButton.Kind.SECONDARY, () -> send(Action.RELEASE, r.id));
        if (r.fulfil) button(r.release ? Ui.RX0 + half + 4 : Ui.RX0, Ui.ACTION_Y, r.release ? half : PW, Ui.ACTION_H, tr(r.kind == Kind.DEBT.ordinal() ? "oaths.pay" : "oaths.deliver"), UiButton.Kind.PRIMARY, () -> send(Action.FULFIL, r.id));
    }

    private void turn(int by) {
        page += by;
        rebuildWidgets();
    }

    private EditBox field(int x, int y, int w, long value, String key, int digits) {
        EditBox b = addRenderableWidget(new EditBox(font, gx(x), gy(y), w, 14, tr(key)));
        b.setMaxLength(digits);
        b.setFilter(s -> s.chars().allMatch(c -> c >= '0' && c <= '9'));
        b.setValue(Long.toString(value));
        return b;
    }

    private void initWrite(JudgeMenu.View v) {
        if (v.draft == null) return;
        Kind kind = Kind.of(v.draft.kind);
        int y = KIND_Y + KIND * Kind.WRITTEN + 14;
        days = field(Ui.LX0, y, 40, v.draft.days, "write.days", 2);
        boolean players = v.first >= 0 && v.second >= 0 && v.people.get(v.first).player && v.people.get(v.second).player;
        if (players) bail = field(Ui.LX0 + 46, y, 62, v.draft.bail, "write.bail", 7);
        if (kind.due()) goal = field(Ui.LX0 + 114, y, 62, v.draft.goal, "write.goal", kind == Kind.DELIVERY ? 3 : 7);
        if (kind == Kind.DELIVERY) button(Ui.LX0 + 22, y + 19, PW - 22, 14, tr("write.item"), UiButton.Kind.SECONDARY, () -> write(Action.ITEM, 0));
        button(Ui.LX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr("write.swap"), UiButton.Kind.SECONDARY, () -> write(Action.SWAP, 0)).active = v.first >= 0 && v.second >= 0;
        people(v, Action.FIRST, 33, v.first);
        people(v, Action.SECOND, 74, v.second);
        int third = (PW - 4) / 3;
        // Človek z osady si odnesie vždy len znak, ten sa nevyberá.
        if (v.first >= 0 && v.people.get(v.first).player) for (Penalty p : Penalty.values())
            button(Ui.RX0 + p.ordinal() * (third + 2), 180, third, 14, tr("penalty." + p.key()), UiButton.Kind.SECONDARY, () -> write(Action.PENALTY, p.ordinal())).selected(p.ordinal() == v.draft.penalty);
        button(Ui.RX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr("write.propose"), UiButton.Kind.PRIMARY, () -> write(Action.PROPOSE, 0)).active = v.first >= 0 && v.second >= 0;
    }

    private void people(JudgeMenu.View v, Action action, int y, int at) {
        int third = (PW - 4) / 3;
        for (int i = 0; i < v.people.size(); i++) {
            int k = i;
            JudgeMenu.Person p = v.people.get(i);
            button(Ui.RX0 + i % 3 * (third + 2), y + i / 3 * 15, third, 14, p.you ? tr("write.you") : first(p.name, third - 8), UiButton.Kind.SECONDARY, () -> write(action, k)).selected(i == at);
        }
    }

    /** Celé meno, a keď sa na tlačidlo nezmestí, len krstné. */
    private Component first(String name, int w) {
        Component full = Folk.name(name);
        String s = full.getString();
        int cut = s.indexOf(' ');
        return cut < 0 || Ui.width(font, s, Ui.BOLD) <= w ? full : Component.literal(s.substring(0, cut));
    }

    @Override
    protected void beforeTabChange(int from, int to) {
        if (from == TAB_WRITE) {
            flush(days, Action.DAYS);
            flush(goal, Action.GOAL);
            flush(bail, Action.BAIL);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        JudgeMenu.View v = menu.view();
        double x = event.x() - gx(0), y = event.y() - gy(0);
        if (v != null && x >= Ui.LX0 && x < Ui.LX1) {
            if (tab() == TAB_OATHS && v.offer == null) for (int i = 0; i < ROWS && page * ROWS + i < v.oaths.size(); i++) if (y >= listY(i) && y < listY(i) + ROW - 1) {
                chosen = v.oaths.get(page * ROWS + i).id;
                rebuildWidgets();
                return true;
            }
            if (tab() == TAB_WRITE) for (int i = 0; i < Kind.WRITTEN; i++) if (y >= KIND_Y + i * KIND && y < KIND_Y + (i + 1) * KIND - 1) {
                write(Action.KIND, i);
                return true;
            }
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        for (EditBox b : new EditBox[]{days, goal, bail}) if (b != null && b.isFocused() && !event.isEscape()) {
            if (event.isConfirmation()) flushAll();
            else b.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    private void flushAll() {
        flush(goal, Action.GOAL);
        flush(bail, Action.BAIL);
        flush(days, Action.DAYS);
    }

    @Override
    protected Status status() {
        JudgeMenu.View v = menu.view();
        if (v == null || v.message.isEmpty()) return null;
        return new Status(v.why.isEmpty() ? Component.translatable(v.message) : tr("refusal.refused.why", Component.translatable(v.why)), v.ok);
    }

    // ------------------------------------------------------------------ kresba

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        JudgeMenu.View v = menu.view();
        if (v == null) return;
        if (tab == TAB_POWERS) for (int i = 0; i < Power.values().length; i++) S.card(g, cardX(i), cardY(i), cardX(i) + PW, cardY(i) + CARD, i == v.selected);
        if (tab == TAB_TRIBUNAL) for (int i = 0; i < Rule.values().length; i++) S.card(g, cardX(i), cardY(i), cardX(i) + PW, cardY(i) + CARD, (v.rules & 1 << i) != 0);
        if (tab == TAB_OATHS) {
            JudgeMenu.Row now = row();
            for (int i = 0; i < ROWS && page * ROWS + i < v.oaths.size(); i++) S.card(g, Ui.LX0, listY(i), Ui.LX1, listY(i) + ROW - 2, v.oaths.get(page * ROWS + i) == now);
            if (now != null) sheet(g, Ui.RX0, Ui.RTOP, Ui.RX1, 194);
        }
        if (tab == TAB_WRITE && v.draft != null) {
            for (int i = 0; i < Kind.WRITTEN; i++) S.card(g, Ui.LX0, KIND_Y + i * KIND, Ui.LX1, KIND_Y + (i + 1) * KIND - 2, i == v.draft.kind);
            sheet(g, Ui.RX0, 107, Ui.RX1, 166);
        }
    }

    /** Slonovinový list prísahy so zlatými valčekmi; písmo na ňom je tmavé. */
    private static void sheet(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        g.fill(x0 + 3, y0 + 2, x1 - 3, y1 - 2, 0xFF8A6526);
        g.fillGradient(x0 + 4, y0 + 2, x1 - 4, y1 - 2, 0xFFF6EFDD, 0xFFE4D7B9);
        for (int y : new int[]{y0, y1 - 4}) {
            g.fill(x0, y, x1, y + 4, 0xFF0B0A0D);
            g.fill(x0 + 1, y, x1 - 1, y + 3, 0xFFC99A3A);
            g.fill(x0 + 1, y, x1 - 1, y + 1, 0xFFF2CF7A);
        }
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        JudgeMenu.View v = menu.view();
        if (v == null) return;
        switch (tab) {
            case TAB_OATHS -> oaths(g, v);
            case TAB_WRITE -> writing(g, v);
            case TAB_POWERS -> {
                for (Power p : Power.values()) {
                    Component wait = p.daily() ? p.days() == 1 ? tr("powers.daily") : tr("powers.days", p.days()) : tr("powers.wait", p.wait);
                    big(g, p.ordinal(), p.key(), "power." + p.key(), p.lasts > 0 ? tr("powers.lasts", p.lasts, wait) : wait);
                }
            }
            case TAB_TRIBUNAL -> {
                for (Rule r : Rule.values()) big(g, r.ordinal(), r.key(), "rule." + r.key(), null);
                Ui.label(g, font, tr("tribunal.count", Integer.bitCount(v.rules), Judge.RULES), Ui.RX0, Ui.ACTION_Y + 12, PW, S.inkSoft());
            }
            default -> how(g, v);
        }
    }

    private void big(GuiGraphicsExtractor g, int i, String icon, String key, @Nullable Component foot) {
        int x = cardX(i), y = cardY(i);
        g.blit(RenderPipelines.GUI_TEXTURED, JudgeClient.icon(icon), x + 5, y + 6, 0, 0, 32, 32, 32, 32);
        Ui.bold(g, font, tr(key), x + 42, y + 6, PW - 100, 0xFFFFFFFF);
        Ui.wrap(g, font, tr(key + ".text"), x + 42, y + 18, PW - 46, S.ink(), 3);
        if (foot != null) Ui.label(g, font, foot, x + 42, y + CARD - 9, PW - 46, S.inkSoft());
    }

    static Component sentence(JudgeMenu.Row r) {
        Kind k = Kind.of(r.kind);
        return tr("text." + k.key(), Folk.name(r.a), Folk.name(r.b), r.goal, item(r.item).getHoverName(), r.x, r.z, r.place, r.rate, Judge.BORDER);
    }

    private static String icon(int kind) {
        Kind k = Kind.of(kind);
        return k.key();
    }

    private void oaths(GuiGraphicsExtractor g, JudgeMenu.View v) {
        for (int i = 0; i < ROWS && page * ROWS + i < v.oaths.size(); i++) {
            JudgeMenu.Row r = v.oaths.get(page * ROWS + i);
            int y = listY(i);
            boolean live = r.state == State.ACTIVE.ordinal();
            g.blit(RenderPipelines.GUI_TEXTURED, JudgeClient.icon(icon(r.kind)), Ui.LX0 + 4, y + 3, 0, 0, 16, 16, 32, 32, 32, 32, live ? -1 : 0x90FFFFFF);
            Ui.bold(g, font, tr("kind." + Kind.of(r.kind).key()), Ui.LX0 + 24, y + 2, PW - 82, live ? 0xFFFFFFFF : S.inkSoft());
            Ui.label(g, font, Component.empty().append(Folk.name(r.a)).append(" · ").append(Folk.name(r.b)), Ui.LX0 + 24, y + 12, PW - 30, S.inkSoft());
            String s = (live ? tr("oaths.left", r.left) : tr("state." + State.values()[r.state].name().toLowerCase(java.util.Locale.ROOT))).getString();
            Ui.labelRight(g, font, s, Ui.LX1 - 5, y + 3, live ? S.accent() : r.state == State.BROKEN.ordinal() ? 0xFFFF7A4C : S.inkSoft());
        }
        JudgeMenu.Row r = row();
        if (r == null) {
            Ui.wrap(g, font, tr(v.judge ? "oaths.empty" : "oaths.none"), Ui.LX0, Ui.TOP + 4, PW, S.ink(), 6);
            return;
        }
        boolean offer = r == v.offer;
        int x = Ui.RX0 + 12, w = PW - 24, y = Ui.RTOP + 10;
        g.blit(RenderPipelines.GUI_TEXTURED, JudgeClient.icon(icon(r.kind)), x, y, 0, 0, 32, 32, 32, 32);
        Ui.label(g, font, offer ? tr("offer.head") : tr("oaths.head"), x + 38, y + 4, w - 38, 0xFF8A6526);
        Ui.bold(g, font, tr("kind." + Kind.of(r.kind).key()), x + 38, y + 15, w - 38, 0xFF2A2115);
        y += 40;
        y += Ui.wrap(g, font, sentence(r), x, y, w, 0xFF2A2115, 5) + 6;
        Kind k = Kind.of(r.kind);
        if (k.due() && !offer) {
            g.fill(x, y, x + w, y + 7, 0xFF8A6526);
            g.fill(x + 1, y + 1, x + w - 1, y + 6, 0xFFD9C9A0);
            g.fill(x + 1, y + 1, x + 1 + (int) ((w - 2) * Math.min(r.done, r.goal) / Math.max(1, r.goal)), y + 6, 0xFFC99A3A);
            Ui.label(g, font, tr("oaths.done", r.done, r.goal), x, y + 10, w, 0xFF6E5324);
            y += 22;
        }
        List<Component> facts = new ArrayList<>();
        if (k != Kind.DUEL) facts.add(offer ? tr("oaths.days", r.days) : r.state == State.ACTIVE.ordinal() ? tr("oaths.term", r.left) : tr("ended." + State.values()[r.state].name().toLowerCase(java.util.Locale.ROOT) + ".short", Folk.name(r.breaker)));
        if (r.bail > 0) facts.add(tr("oaths.bail", r.bail));
        if (k != Kind.WARD && k != Kind.DUEL) facts.add(tr("oaths.penalty", tr("penalty." + Penalty.of(r.penalty).key() + ".text")));
        for (Component c : facts) {
            Skin.diamond(g, x + 3, y + 4, 2, 0xFFC99A3A, 0xFF8A6526);
            y += Ui.wrap(g, font, c, x + 10, y, w - 10, 0xFF4A3B22, 3) + 3;
        }
    }

    private void writing(GuiGraphicsExtractor g, JudgeMenu.View v) {
        JudgeMenu.Row d = v.draft;
        if (d == null) return;
        Kind kind = Kind.of(d.kind);
        for (int i = 0; i < Kind.WRITTEN; i++) {
            int y = KIND_Y + i * KIND;
            g.blit(RenderPipelines.GUI_TEXTURED, JudgeClient.icon(Kind.of(i).key()), Ui.LX0 + 4, y + 1, 0, 0, 15, 15, 32, 32, 32, 32);
            Ui.bold(g, font, tr("kind." + Kind.of(i).key()), Ui.LX0 + 24, y + 5, 62, i == d.kind ? 0xFFFFFFFF : S.ink());
            Ui.label(g, font, tr("kind." + Kind.of(i).key() + ".short"), Ui.LX0 + 88, y + 5, PW - 92, S.inkSoft());
        }
        int y = KIND_Y + KIND * Kind.WRITTEN + 3;
        Ui.label(g, font, tr("write.days"), Ui.LX0, y, 44, S.inkSoft());
        if (bail != null) Ui.label(g, font, tr("write.bail"), Ui.LX0 + 46, y, 66, S.inkSoft());
        if (goal != null) Ui.label(g, font, tr(kind == Kind.DELIVERY ? "write.pieces" : "write.goal"), Ui.LX0 + 114, y, 62, S.inkSoft());
        if (kind == Kind.DELIVERY) g.item(item(d.item), Ui.LX0 + 1, y + 29);
        Ui.label(g, font, tr(kind.mutual() ? "write.first.both" : "write.first"), Ui.RX0, 23, PW, S.inkSoft());
        Ui.label(g, font, tr(kind.mutual() ? "write.second.both" : "write.second"), Ui.RX0, 64, PW, S.inkSoft());
        boolean full = v.first >= 0 && v.second >= 0;
        // Náhľad vety berie čísla rovno z políčok, aby Sudca hneď videl, čo dáva podpísať.
        d.goal = goal == null ? d.goal : number(goal);
        boolean hint = kind == Kind.TAX && d.place.isEmpty();
        Ui.wrap(g, font, full && !hint ? sentence(d) : tr(hint ? "write.office" : "write.empty"), Ui.RX0 + 10, 115, PW - 20, 0xFF2A2115, 4);
        boolean player = full && v.people.get(v.first).player;
        Ui.label(g, font, tr(player ? "write.penalty" : "write.penalty.mark"), Ui.RX0, 170, PW, S.inkSoft());
    }

    private void how(GuiGraphicsExtractor g, JudgeMenu.View v) {
        Ui.label(g, font, tr("how"), Ui.LX0, Ui.TOP, PW, S.inkSoft());
        Ui.label(g, font, tr("how.limits"), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
        int y = Ui.TOP + 12;
        for (int i = 0; i < 9; i++) {
            if (i == 4) y = Ui.RTOP + 12;
            int x = i < 4 ? Ui.LX0 : Ui.RX0;
            Skin.diamond(g, x + 3, y + 4, 2, S.accent(), 0xFFFFFFFF);
            y += Ui.wrap(g, font, i == 0 ? tr("how.0", JudgeClient.KEY.getTranslatedKeyMessage()) : tr("how." + i), x + 10, y, PW - 10, S.ink(), 4) + 5;
        }
        Ui.bold(g, font, tr("how.count", v.kept, v.broken), Ui.RX0, Ui.ACTION_Y + 4, PW, 0xFFFFFFFF);
    }
}
