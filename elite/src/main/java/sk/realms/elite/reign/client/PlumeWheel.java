package sk.realms.elite.reign.client;

import static sk.realms.elite.reign.client.PlumeClient.tr;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.elite.core.Flock.Might;
import sk.realms.elite.core.Senti;
import sk.realms.elite.reign.PlumeNetwork;

/**
 * Koleso zakladateľa: vľavo štyri moci mory, vpravo štyri páva; drž kláves, ukáž smer a pusti. To isté koleso s pätnástimi miestami sa
 * otvorí, keď použije pierko: vyberie, aké sentimonštrum z neho vystúpi.
 */
public final class PlumeWheel extends Screen {
    private static final int DARK = 0xFF0B0E18, WHITE = 0xFFFFFFFF, SILVER = 0xFFC8D0E0;
    private final boolean feathers;
    private final int n, radius, disc;
    /** Vybrané miesto, n = stred, −1 = nič. */
    private int picked = -1;

    public PlumeWheel(boolean feathers) {
        super(tr(feathers ? "senti.wheel" : "might.wheel"));
        this.feathers = feathers;
        n = feathers ? Senti.values().length : Might.values().length;
        radius = feathers ? 90 : 78;
        disc = feathers ? 17 : 24;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) { g.fill(0, 0, width, height, 0x70080A12); }

    /** Prvá moc páva je hore vpravo, posledná moc mory hore vľavo. */
    private double angle(double i) { return -Math.PI / 2 + (i + (feathers ? 0 : 0.5)) * Math.PI * 2 / n; }

    private int cy() { return height / 2 - 20; }

    private int at(double mx, double my) {
        double dx = mx - width / 2.0, dy = my - cy(), d = Math.hypot(dx, dy);
        if (d < 28) return n;
        return d > radius + 46 ? -1 : Math.floorMod((int) Math.round((Math.atan2(dy, dx) + Math.PI / 2) / (Math.PI * 2 / n) - (feathers ? 0 : 0.5)), n);
    }

    private static int color(boolean blue, boolean on) { return blue ? on ? 0xFF2A4FD8 : 0xFF14225E : on ? 0xFF6E32C8 : 0xFF341A5C; }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        picked = at(mouseX, mouseY);
        int cx = width / 2, cy = cy();
        Ui.disc(g, cx, cy, radius + disc + 5, 0, 0xB00B0E18);
        Ui.disc(g, cx, cy, radius + disc + 5, radius + disc + 4, SILVER);
        // Od stredu k vybranému miestu vedie pierko alebo cesta mory z bodiek.
        if (picked >= 0 && picked < n) for (int i = 0; i < 8; i++) {
            double r = 34 + i * (radius - disc - 36) / 7.0;
            int x = cx + (int) Math.round(Math.cos(angle(picked)) * r), y = cy + (int) Math.round(Math.sin(angle(picked)) * r);
            g.fill(x - 1, y - 1, x + 1, y + 1, feathers || picked < 4 ? PlumeClient.BLUE : PlumeClient.MOTH);
        }
        for (int i = 0; i < n; i++) {
            int x = cx + (int) Math.round(Math.cos(angle(i)) * radius), y = cy + (int) Math.round(Math.sin(angle(i)) * radius), wait = feathers ? 0 : PlumeClient.wait(i);
            boolean on = i == picked, blue = feathers || i < 4, chosen = !feathers && PlumeClient.now != null && i == PlumeClient.now.selected();
            Ui.disc(g, x, y, disc + 1, 0, DARK);
            Ui.disc(g, x, y, disc, 0, on ? WHITE : chosen ? PlumeClient.GOLD : blue ? 0xFF3E5BB8 : 0xFF6B48A0);
            Ui.disc(g, x, y, disc - 2, 0, color(blue, on));
            int s = disc * 2 - (feathers ? 8 : 14);
            PlumeClient.draw(g, feathers ? "senti_" + Senti.of(i).key() : Might.of(i).key(), x - s / 2, y - s / 2, s, wait != 0 ? 0x60FFFFFF : -1);
            if (wait == 0) continue;
            String t = wait > 0 ? Integer.toString(wait) : tr("might.days", -wait).getString();
            int w = Ui.width(font, t, Ui.BOLD);
            g.fill(x - w / 2 - 3, y + 6, x + w / 2 + 3, y + 18, 0xD00B0E18);
            Ui.bold(g, font, Component.literal(t), x - w / 2, y + 8, 60, WHITE);
        }
        Ui.disc(g, cx, cy, 27, 0, picked == n ? WHITE : SILVER);
        Ui.disc(g, cx, cy, 25, 0, DARK);
        if (feathers) PlumeClient.draw(g, "pierko", cx - 18, cy - 18, 36, -1);
        else {
            PlumeClient.draw(g, "akuma", cx - 23, cy - 12, 24, -1);
            PlumeClient.draw(g, "pierko", cx - 1, cy - 12, 24, -1);
        }
        int w = 300, x0 = cx - w / 2, y0 = Math.min(height - 48, cy + radius + disc + 12);
        Skin.ELITE.panel(g, x0, y0, x0 + w, y0 + 46, picked >= 0);
        String key = picked < 0 ? feathers ? "senti.wheel" : "might.wheel" : picked == n ? feathers ? "senti.wheel.close" : "might.open" : feathers ? "senti." + Senti.of(picked).key() : "might." + Might.of(picked).key();
        Ui.bold(g, font, tr(key), x0 + 8, y0 + 5, w - 16, WHITE);
        Ui.wrap(g, font, tr(key + ".text"), x0 + 8, y0 + 17, w - 14, Skin.ELITE.ink(), 3);
    }

    private void choose(int i) {
        onClose();
        if (feathers && i >= 0 && i < n) PlumeClient.send(PlumeNetwork.SUMMON, i);
        else if (!feathers && i == n) PlumeClient.send(PlumeNetwork.OPEN, 0);
        else if (!feathers && i >= 0) PlumeClient.send(PlumeNetwork.SELECT, i);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        choose(at(event.x(), event.y()));
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (!feathers && PlumeClient.KEY.matches(event)) {
            choose(picked);
            return true;
        }
        return super.keyReleased(event);
    }
}
