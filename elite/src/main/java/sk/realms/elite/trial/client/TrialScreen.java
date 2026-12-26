package sk.realms.elite.trial.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.elite.client.Looks;
import sk.realms.elite.trial.Seat;
import sk.realms.elite.trial.Trial;
import sk.realms.elite.trial.TrialMenu;
import sk.realms.elite.trial.TrialNetwork.Action;

/** Výber člena Elity na skúšanie: vľavo sedem pozícií, v strede ty v jeho podobe, vpravo text a jedno tlačidlo. */
public class TrialScreen extends FramedScreen<TrialMenu> {
    private static final Skin S = Skin.ELITE;
    private static final int ROW = 23;
    /** Zoznam vľavo, veľká postava v strede, text a tlačidlá vpravo. */
    private static final int LIST_X1 = 156, TX0 = 278, TW = Ui.W - 2 - TX0, NAME_Y = 64, LOOKS_Y = 142;
    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII"};
    /** Zvolená pozícia; −1 = tá, ktorou zakladateľ práve je. */
    private int pick = -1;
    private TrialMenu.View shown;

    public TrialScreen(TrialMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.trial." + key, args); }

    private static Component name(int seat) { return Component.translatable("realms_elite.seat." + Seat.of(seat).key()); }

    @Override
    protected Skin skin() { return S; }

    @Override protected boolean ready() { return menu.view() != null; }

    @Override
    protected List<Component> tabs() { return List.of(); }

    @Override
    protected Component heading() { return title; }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (menu.view() != shown) {
            shown = menu.view();
            rebuildWidgets();
        }
    }

    private int picked(TrialMenu.View v) { return pick < 0 ? v.playing : pick; }

    /** Zvolí pozíciu (klik v zozname, aj pre snímanie). */
    public void pick(int seat) {
        pick = seat;
        rebuildWidgets();
    }

    @Override
    protected void initTab(int tab) {
        TrialMenu.View v = menu.view();
        if (v == null || v.stages.isEmpty()) return;
        int seat = picked(v), looks = Trial.LOOKS[seat].length;
        boolean free = v.holders.get(seat).isEmpty() || seat == 0;
        for (int i = 0; free && looks > 1 && i < looks; i++) {
            int color = i;
            button(TX0, LOOKS_Y + i * 18, TW, 15, Component.translatable("realms_elite.look." + Looks.NAMES[Trial.LOOKS[seat][i]]), UiButton.Kind.SECONDARY, () -> TrialClient.send(Action.COLOR, seat << 4 | color))
                    .selected(i == v.colors.get(seat));
        }
        if (seat == v.playing) {
            if (seat == 0) main(tr("window.mine"), () -> TrialClient.send(Action.WINDOW, 0));
            else {
                button(TX0, Ui.ACTION_Y - 20, TW, Ui.ACTION_H, tr("window"), UiButton.Kind.SECONDARY, () -> TrialClient.send(Action.WINDOW, 0)).active = v.stages.get(seat) == Trial.Stage.PLAYABLE.ordinal();
                main(tr("back"), () -> TrialClient.send(Action.PLAY, 0));
            }
        } else main(seat == 0 ? tr("back") : tr("play"), () -> TrialClient.send(Action.PLAY, seat)).active = free && v.stages.get(seat) != Trial.Stage.PLANNED.ordinal();
    }

    private UiButton main(Component text, Runnable action) { return button(TX0, Ui.ACTION_Y, TW, Ui.ACTION_H, text, UiButton.Kind.PRIMARY, action); }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        TrialMenu.View v = menu.view();
        int rx = (int) event.x() - leftPos, ry = (int) event.y() - topPos - Ui.TOP;
        if (v != null && !v.stages.isEmpty() && rx >= Ui.LX0 && rx < LIST_X1 && ry >= 0 && ry / ROW < v.stages.size() && ry % ROW < ROW - 2) {
            int seat = ry / ROW;
            // Dvojklik na voľného člena ho rovno vyskúša.
            if (doubleClick && seat == picked(v) && seat != v.playing && v.stages.get(seat) != Trial.Stage.PLANNED.ordinal()) TrialClient.send(Action.PLAY, seat);
            else pick(seat);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    protected Status status() {
        TrialMenu.View v = menu.view();
        return v == null || v.message.isEmpty() ? null : new Status(Component.translatable(v.message), false);
    }

    /** Krátky stav pozície: kto ju má, alebo ako je člen hotový. */
    private Component state(TrialMenu.View v, int seat) {
        if (seat == v.playing) return tr("state.now");
        String who = v.holders.get(seat);
        if (seat == 0) return tr("state.you");
        if (!who.isEmpty()) return who.equals("?") ? tr("state.taken") : Component.literal(who);
        return tr("state." + Trial.Stage.values()[v.stages.get(seat)].name().toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        TrialMenu.View v = menu.view();
        if (v == null || v.stages.isEmpty()) return;
        int seat = picked(v);
        int mx = mouseX() - leftPos, my = mouseY() - topPos;
        for (int i = 0; i < v.stages.size(); i++) {
            int y = Ui.TOP + i * ROW;
            boolean now = i == v.playing, on = i == seat, off = v.stages.get(i) == Trial.Stage.PLANNED.ordinal(), over = mx >= Ui.LX0 && mx < LIST_X1 && my >= y && my < y + ROW - 2;
            if (on) g.fill(Ui.LX0 - 8, y, Ui.LX0 - 6, y + ROW - 3, Seat.of(i).light);
            String st = state(v, i).getString();
            int ink = on || over ? S.ink() : off ? S.inkOff() : 0xFFD5D7DB;
            Ui.bold(g, font, name(i), Ui.LX0, y + 5, LIST_X1 - Ui.LX0 - 6 - Ui.width(font, st), ink);
            Ui.textRight(g, font, st, LIST_X1, y + 5, now ? Seat.of(i).light : off ? S.inkOff() : S.inkSoft());
        }
        Seat s = Seat.of(seat);
        figure(g, v, seat, s);
        Ui.label(g, font, tr("seat", ROMAN[seat]), TX0, NAME_Y - 11, TW, S.inkSoft());
        Ui.title(g, font, name(seat), TX0, NAME_Y, TW, S.ink());
        Component text = !v.holders.get(seat).isEmpty() && seat != 0 ? tr("text.taken") : Component.translatable("realms_elite.seat." + s.key() + (seat == v.playing && seat != 0 ? ".now" : ".text"));
        Ui.wrap(g, font, text, TX0, NAME_Y + 21, TW, S.ink(), 6);
    }

    /** Svet je za postavou svetlejší než v iných oknách. */
    @Override
    protected int middle() { return 0x8C; }

    /** Hráč v podobe člena; otáča sa za myšou, ale vždy ukazuje tvár. */
    private void figure(GuiGraphicsExtractor g, TrialMenu.View v, int seat, Seat s) {
        int x0 = 148, x1 = 286, mid = (x0 + x1) / 2;
        int[] looks = Trial.LOOKS[seat];
        if (looks.length == 0) {
            Skin.diamond(g, mid, 110, 16, s.color & 0xFFFFFF | 0x66000000, s.light & 0xFFFFFF | 0x66000000);
            Component c = tr("no_figure");
            Ui.wrap(g, font, c, mid - 45, 142, 96, S.inkSoft(), 2);
            return;
        }
        if (minecraft == null || minecraft.player == null) return;
        Looks.preview = looks[Math.floorMod(v.colors.get(seat), looks.length)];
        try {
            g.pose().pushMatrix();
            g.pose().translate(-leftPos, -topPos);
            // Masky, mesto na hlave a váhy siahajú vysoko, preto je postava menšia a stojí nižšie.
            boolean tall = seat == Trial.PHANTOM || seat == Trial.MIND_ARCHITECT || seat == Trial.JUDGE || seat == Trial.PACK_LORD;
            int y0 = topPos + (tall ? 10 : 8), y1 = topPos + (tall ? 256 : 234), cx = leftPos + mid, cy = (y0 + y1) / 2;
            float mx = Math.clamp(mouseX(), cx - 26, cx + 26), my = Math.clamp(mouseY(), cy - 14, cy + 10);
            InventoryScreen.extractEntityInInventoryFollowsMouse(g, leftPos + x0, y0, leftPos + x1, y1, tall ? 52 : 76, 0.0625F, mx, my, minecraft.player);
            g.pose().popMatrix();
        } finally {
            Looks.preview = -1;
        }
    }
}
