package sk.realms.economy.client;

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
import sk.realms.economy.menu.CasinoMenu;
import sk.realms.economy.net.CasinoRequest;
import sk.realms.economy.net.CasinoSnapshot.View;

/** Automat: tri valce sa zastavujú jeden po druhom, pod nimi je, čo ktorý obrázok platí. */
final class SlotsScreen extends CasinoScreen.Table {
    private static final long[] STOPS = {900, 1500, 2200};
    private int seen = -1, stopped;
    private long start, before;

    SlotsScreen(CasinoMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    private boolean spinning() { return Util.getMillis() - start < STOPS[2]; }

    @Override
    public void refreshView() {
        View v = view();
        if (seen >= 0 && v.round > seen) {
            start = Util.getMillis();
            stopped = 0;
            before = v.chips - v.won - v.potWon;
        }
        seen = v.round;
        super.refreshView();
    }

    @Override long chipsShown() { return spinning() ? before : view().chips; }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (start == 0 || !loaded()) return;
        while (stopped < 3 && Util.getMillis() - start >= STOPS[stopped]) {
            stopped++;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(stopped == 3 && view().won > 0 ? SoundEvents.PLAYER_LEVELUP : SoundEvents.WOODEN_BUTTON_CLICK_OFF, 1.1F, .5F));
        }
        if (stopped == 3) start = 0;
        refresh();
    }

    @Override
    void gameWidgets(View v) {
        if (shut()) return;
        stakes(v, 83);
        main = primary(PW, Component.empty(), () -> send(CasinoRequest.PULL, "", 0, stake()));
    }

    @Override
    protected void refresh() {
        if (main == null) return;
        main.active = !spinning();
        main.setMessage(spinning() ? tr("spinning") : tr("pull", money(stake())));
    }

    @Override
    void game(GuiGraphicsExtractor g, View v) {
        long now = Util.getMillis();
        Odds.Machine m = Odds.Machine.values()[v.machine];
        g.fill(LX0, 54, LX1, 108, 0xFFC4922A);
        g.fill(LX0 + 2, 56, LX1 - 2, 106, 0xFF5A1322);
        boolean win = !spinning() && v.won > 0;
        for (int i = 0; i < 3; i++) {
            int x = LX0 + 6 + i * 56;
            g.fill(x, 60, x + 52, 102, win ? 0xFFFFE9A8 : 0xFFF7F0DF);
            boolean rolls = now - start < STOPS[i];
            // Obrázky bežia zhora nadol a na výsledku zastanú; orezanie drží rám valca.
            double roll = rolls ? (STOPS[i] - (now - start)) / 62.0 : 0;
            int own = v.reels.size() == 3 ? v.reels.get(i) : 5, whole = (int) Math.floor(roll);
            g.enableScissor(x, 60, x + 52, 102);
            for (int k = -1; k <= 1; k++) sign(g, m.symbols[Math.floorMod(own + whole + k + 1, 6)], x + 10, (int) Math.round(65 + (roll - whole - k - 1) * 36), 32);
            g.disableScissor();
            g.fill(x, 60, x + 52, 63, 0x40000000);
            g.fill(x, 99, x + 52, 102, 0x40000000);
        }
        label(g, Component.translatable(m.key()), LX0, 114);
        for (int i = 0; i < 6; i++) {
            int x = LX0 + i % 3 * 60, y = 125 + i / 3 * 16;
            for (int k = 0; k < 3; k++) sign(g, m.symbols[i], x + k * 10, y - 1, 12);
            Ui.bold(g, font, Component.literal(m.pays[i] + "×"), x + 34, y + 2, 26, Ui.INK);
        }
        say(g, Plain.cost(v.back, v.plain), LX0, 162, PW);
        if (shut()) {
            closed(g, v, Ui.RTOP);
            return;
        }
        label(g, tr("pot"), RX0, Ui.RTOP);
        Ui.big(g, font, money(v.pot), RX0, 34, PW, GOLD);
        if (v.potGoal > 0) {
            Ui.bar(g, RX0, 55, PW, 3, v.pot / (double) v.potGoal, GOLD);
            Ui.text(g, font, v.pot >= v.potGoal ? tr("pot.full") : tr("pot.from", money(v.potGoal)), RX0, 61, PW, Ui.INK_SOFT);
        }
        label(g, tr("stake"), RX0, 74);
        if (!spinning() && v.round > 0) kv(g, tr(v.won > 0 ? "won" : "lost"), money(v.won > 0 ? v.won + v.potWon : v.stake), RX0, RX1, 105, v.won > 0 ? GOLD : Ui.RED);
        else kv(g, tr("pays.best"), money(stake() * m.best()), RX0, RX1, 105, Ui.INK);
        kv(g, tr("chance.some"), Plain.num(v.chance) + " %", RX0, RX1, 118, v.luck > 0 ? GOLD : v.luck < 0 ? Ui.RED : Ui.INK);
        say(g, Plain.chance(v.chance, v.luck), RX0, 134, PW);
    }

    @Override
    String played(CasinoState.Played p) {
        StringBuilder s = new StringBuilder();
        for (char c : p.note().toCharArray()) s.append(s.isEmpty() ? "" : ", ").append(tr("sign." + Odds.SYMBOLS.get(Math.floorMod(c - 'a', Odds.SYMBOLS.size()))).getString());
        return s.toString();
    }
}
