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

/** Výber člena Elity na skúšanie: vľavo sedem pozícií, vpravo ty v jeho podobe a jedno tlačidlo. */
public class TrialScreen extends FramedScreen<TrialMenu> {
    private static final Skin S = Skin.ELITE;
    private static final int PW = Ui.PAGE_W, ROW = 20, FIG_Y0 = 34, FIG_Y1 = 146;
    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII"};
    /** Zvolená pozícia; −1 = tá, ktorou zakladateľ práve je. */
    private int pick = -1;
    private TrialMenu.View shown;

    public TrialScreen(TrialMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.trial." + key, args); }

    private static Component name(int seat) { return Component.translatable("realms_elite.seat." + Seat.of(seat).key()); }

    @Override
    protected Skin skin() { return S; }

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
        int seat = picked(v), half = PW / 2 - 2, looks = Trial.LOOKS[seat].length;
        boolean free = v.holders.get(seat).isEmpty() || seat == 0;
        for (int i = 0; free && looks > 1 && i < looks; i++) {
            int color = i, w = PW / looks - 4;
            button(Ui.RX0 + 4 + i * (w + 4) - (i > 0 ? 2 : 0), FIG_Y1 - 17, w, 13, Component.translatable("realms_elite.look." + Looks.NAMES[Trial.LOOKS[seat][i]]),
                    i == v.colors.get(seat) ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> TrialClient.send(Action.COLOR, seat << 4 | color));
        }
        if (seat == v.playing) {
            if (seat == 0) primary(PW, tr("window.mine"), () -> TrialClient.send(Action.WINDOW, 0));
            else {
                button(Ui.RX0, Ui.ACTION_Y, half, Ui.ACTION_H, tr("window"), UiButton.Kind.SECONDARY, () -> TrialClient.send(Action.WINDOW, 0)).active = v.stages.get(seat) == Trial.Stage.PLAYABLE.ordinal();
                button(Ui.RX0 + half + 4, Ui.ACTION_Y, half, Ui.ACTION_H, tr("back"), UiButton.Kind.PRIMARY, () -> TrialClient.send(Action.PLAY, 0));
            }
        } else primary(PW, seat == 0 ? tr("back") : tr("play"), () -> TrialClient.send(Action.PLAY, seat)).active = free && v.stages.get(seat) != Trial.Stage.PLANNED.ordinal();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        TrialMenu.View v = menu.view();
        int rx = (int) event.x() - leftPos, ry = (int) event.y() - topPos - Ui.TOP;
        if (v != null && !v.stages.isEmpty() && rx >= Ui.LX0 && rx < Ui.LX1 && ry >= 0 && ry / ROW < v.stages.size() && ry % ROW < ROW - 2) {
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
        for (int i = 0; i < v.stages.size(); i++) {
            int y = Ui.TOP + i * ROW;
            Seat s = Seat.of(i);
            boolean now = i == v.playing, off = v.stages.get(i) == Trial.Stage.PLANNED.ordinal();
            S.card(g, Ui.LX0, y, Ui.LX1, y + ROW - 2, i == seat);
            if (now) g.fill(Ui.LX0, y, Ui.LX0 + 2, y + ROW - 2, s.light);
            Skin.diamond(g, Ui.LX0 + 10, y + 9, off ? 2 : 3, off ? 0xFF4A3066 : s.color, off ? 0xFF6B5A88 : s.light);
            String st = state(v, i).getString();
            Ui.bold(g, font, name(i), Ui.LX0 + 19, y + 5, PW - 30 - Ui.width(font, st), off ? S.inkOff() : S.ink());
            Ui.textRight(g, font, st, Ui.LX1 - 5, y + 5, now ? s.light : off ? S.inkOff() : S.inkSoft());
        }
        Seat s = Seat.of(seat);
        Ui.label(g, font, tr("seat", ROMAN[seat]), Ui.RX0, Ui.RTOP, PW, S.inkSoft());
        figure(g, v, seat, s);
        Ui.title(g, font, name(seat), Ui.RX0, FIG_Y1 + 4, PW, s.light);
        Component text = !v.holders.get(seat).isEmpty() && seat != 0 ? tr("text.taken") : Component.translatable("realms_elite.seat." + s.key() + (seat == v.playing && seat != 0 ? ".now" : ".text"));
        Ui.wrap(g, font, text, Ui.RX0, FIG_Y1 + 19, PW, S.ink(), 3);
    }

    /** Podstavec vo farbe člena; kreslí sa pod tlačidlami farieb. */
    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        TrialMenu.View v = menu.view();
        if (v == null || v.stages.isEmpty()) return;
        Seat s = Seat.of(picked(v));
        int x0 = Ui.RX0, x1 = Ui.RX1;
        S.card(g, x0, FIG_Y0, x1, FIG_Y1, false);
        for (int i = 0; i < 40; i++) g.fill(x0 + 1, FIG_Y1 - 2 - i, x1 - 1, FIG_Y1 - 1 - i, 0x48 - i * 2 + (i >= 36 ? i * 2 - 0x48 : 0) << 24 | s.color & 0xFFFFFF);
    }

    /** Hráč v podobe člena; otáča sa za myšou, ale vždy ukazuje tvár. */
    private void figure(GuiGraphicsExtractor g, TrialMenu.View v, int seat, Seat s) {
        int x0 = Ui.RX0, x1 = Ui.RX1, mid = (x0 + x1) / 2;
        int[] looks = Trial.LOOKS[seat];
        if (looks.length == 0) {
            Skin.diamond(g, mid, FIG_Y0 + 46, 16, s.color & 0xFFFFFF | 0x66000000, s.light & 0xFFFFFF | 0x66000000);
            Component c = tr("no_figure");
            Ui.text(g, font, c, mid - Ui.width(font, c.getString()) / 2, FIG_Y0 + 76, PW, S.inkSoft());
            return;
        }
        if (minecraft == null || minecraft.player == null) return;
        Looks.preview = looks[Math.floorMod(v.colors.get(seat), looks.length)];
        try {
            g.pose().pushMatrix();
            g.pose().translate(-leftPos, -topPos);
            // Masky, mesto na hlave a váhy siahajú vysoko, preto je postava menšia a stojí nižšie.
            boolean tall = seat == Trial.PHANTOM || seat == Trial.MIND_ARCHITECT || seat == Trial.JUDGE;
            int y0 = topPos + FIG_Y0 + (tall ? 2 : 8), y1 = topPos + FIG_Y1 - (looks.length > 1 ? 16 : tall ? -22 : 4), cx = leftPos + mid, cy = (y0 + y1) / 2;
            float mx = Math.clamp(mouseX(), cx - 26, cx + 26), my = Math.clamp(mouseY(), cy - 14, cy + 10);
            InventoryScreen.extractEntityInInventoryFollowsMouse(g, leftPos + x0 + 2, y0, leftPos + x1 - 2, y1, tall ? 38 : looks.length > 1 ? 40 : 44, 0.0625F, mx, my, minecraft.player);
            g.pose().popMatrix();
        } finally {
            Looks.preview = -1;
        }
    }
}
