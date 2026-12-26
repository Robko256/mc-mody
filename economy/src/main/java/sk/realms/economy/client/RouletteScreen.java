package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.casino.CasinoState;
import sk.realms.economy.casino.Odds;
import sk.realms.economy.casino.Plain;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.CasinoMenu;
import sk.realms.economy.net.CasinoRequest;
import sk.realms.economy.net.CasinoSnapshot.View;

/** Ruleta: vľavo koleso a posledné čísla, vpravo pole stávok. Výsledok príde zo servera hneď, koleso ho len pomaly odhalí. */
final class RouletteScreen extends CasinoScreen.Table {
    private static final long SPIN = 4200;
    private static final String[] GROUPS = {"low", "even", "red", "black", "odd", "high"};
    private int bet = Odds.RED, seen = -1;
    private long start, before;

    RouletteScreen(CasinoMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    private boolean spinning() { return Util.getMillis() - start < SPIN; }

    @Override
    public void refreshView() {
        View v = view();
        if (seen >= 0 && v.round > seen) {
            start = Util.getMillis();
            before = v.chips + v.stake - v.won;
        }
        seen = v.round;
        super.refreshView();
    }

    @Override long chipsShown() { return spinning() ? before - view().stake : view().chips; }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (start == 0 || !loaded()) return;
        if (!spinning()) {
            start = 0;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(view().won > 0 ? SoundEvents.PLAYER_LEVELUP : SoundEvents.WOODEN_BUTTON_CLICK_OFF, 1.2F, .5F));
        }
        refresh();
    }

    private Component name(int b) { return b < Odds.LOW ? Component.literal(Integer.toString(b)) : tr("bet." + GROUPS[b - Odds.LOW]); }

    @Override
    void gameWidgets(View v) {
        if (shut()) return;
        stakes(v, 111);
        main = primary(PW, Component.empty(), () -> send(CasinoRequest.SPIN, "", bet, stake()));
    }

    @Override
    protected void refresh() {
        if (main == null) return;
        main.active = !spinning();
        main.setMessage(spinning() ? tr("spinning") : tr("bet.on", money(stake()), name(bet)));
    }

    @Override
    void game(GuiGraphicsExtractor g, View v) {
        long now = Util.getMillis();
        double part = Math.min(1, (now - start) / (double) SPIN), ease = 1 - Math.pow(1 - part, 3);
        int shown = Math.max(0, v.number), at = 0;
        for (int i = 0; i < Odds.WHEEL.length; i++) if (Odds.WHEEL[i] == shown) at = i;
        double wheel = -at * Math.PI * 2 / 37 - (1 - ease) * Math.PI * 6, ball = (1 - ease) * Math.PI * 14, far = part < .75 ? 42 : 42 - Math.min(1, (part - .75) * 8) * 10;
        g.pose().pushMatrix();
        g.pose().translate(LX0 + 48, 104);
        g.pose().rotate((float) wheel);
        g.blit(WHEEL, -48, -48, 48, 48, 0, 1, 0, 1);
        g.pose().popMatrix();
        if (v.number >= 0) {
            int bx = LX0 + 48 + (int) Math.round(Math.sin(ball) * far), by = 104 - (int) Math.round(Math.cos(ball) * far);
            g.fill(bx - 1, by - 2, bx + 2, by + 3, 0xFFFFFFFF);
            g.fill(bx - 2, by - 1, bx + 3, by + 2, 0xFFFFFFFF);
        }
        int x = LX0 + 108;
        List<Integer> last = v.spins;
        if (spinning() && !last.isEmpty() && last.getFirst() == v.number) last = last.subList(1, last.size());
        Ui.label(g, font, tr("fell"), x, 58, 60, Ui.INK_SOFT);
        if (spinning() || v.number < 0) Ui.big(g, font, "–", x, 68, 60, Ui.INK_SOFT);
        else Ui.big(g, font, Integer.toString(v.number), x, 68, 60, v.number == 0 ? GOLD : Odds.red(v.number) ? Ui.RED : Ui.INK);
        Ui.label(g, font, tr("earlier"), x, 98, 60, Ui.INK_SOFT);
        for (int i = 0; i < Math.min(6, last.size()); i++) pocket(g, last.get(i), x + i % 3 * 22, 108 + i / 3 * 17, 20, 15);
        say(g, Plain.cost(v.back, v.plain), LX0, 162, PW);
        if (shut()) {
            closed(g, v, Ui.RTOP);
            return;
        }
        // pole stávok
        label(g, tr("bet.where"), RX0, Ui.RTOP);
        spot(g, 0, RX0, 34, 15, 47);
        for (int c = 0; c < 12; c++) for (int r = 0; r < 3; r++) {
            int x0 = RX0 + 16 + c * 160 / 12, x1 = RX0 + 16 + (c + 1) * 160 / 12;
            spot(g, c * 3 + 3 - r, x0, 34 + r * 16, x1 - x0 - 1, 15);
        }
        for (int i = 0; i < 6; i++) spot(g, Odds.LOW + i, RX0 + i * PW / 6, 83, PW / 6, 14);
        label(g, tr("stake"), RX0, 101);
        double chance = Odds.chance(bet, v.back) * 100;
        long win = stake() * Odds.pays(bet);
        if (!spinning() && v.number >= 0 && v.round > 0) {
            boolean won = v.won > 0;
            kv(g, tr(won ? "won" : "lost"), money(won ? v.won : v.stake), RX0, RX1, 131, won ? GOLD : Ui.RED);
        } else kv(g, tr("win.gets"), money(win), RX0, RX1, 131, Ui.INK);
        kv(g, tr("chance"), Plain.num(chance) + " %", RX0, RX1, 143, v.luck > 0 ? GOLD : v.luck < 0 ? Ui.RED : Ui.INK);
        say(g, Plain.chance(chance, v.luck), RX0, 158, PW);
    }

    private void pocket(GuiGraphicsExtractor g, int n, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, n == 0 ? POCKET_ZERO : Odds.red(n) ? POCKET_RED : POCKET_BLACK);
        Ui.snug(g, font, Integer.toString(n), x + w / 2, y + (h - 8) / 2, w, Ui.INK, Ui.BOLD);
    }

    private void spot(GuiGraphicsExtractor g, int b, int x, int y, int w, int h) {
        boolean hot = zone(x, y, w, h, () -> keep(() -> bet = b));
        if (b == bet) g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFFFFFFFF);
        if (b < Odds.LOW) pocket(g, b, x, y, w, h);
        else {
            g.fill(x + (b == bet ? 0 : 1), y, x + w, y + h, b == Odds.RED ? POCKET_RED : b == Odds.BLACK ? POCKET_BLACK : 0xFF2A2430);
            Ui.snug(g, font, name(b).getString(), x + w / 2, y + 3, w - 2, Ui.INK, Ui.BOLD);
        }
        if (hot) g.fill(x, y, x + w, y + h, 0x30FFFFFF);
    }

    @Override String played(CasinoState.Played p) { return tr("mine.roulette", p.note(), money(p.stake())).getString(); }
}
