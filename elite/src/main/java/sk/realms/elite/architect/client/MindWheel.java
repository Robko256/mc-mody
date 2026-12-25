package sk.realms.elite.architect.client;

import static sk.realms.elite.architect.client.ArchitectClient.tr;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.elite.architect.Architect.Command;
import sk.realms.elite.architect.Architect.Power;
import sk.realms.elite.architect.ArchitectNetwork;

/** Okrúhle bludisko šiestich mocí: drž kláves, ukáž smer a pusti. Od stredu k vybranej moci svieti cesta; v strede je mesto mysle (okno). */
public final class MindWheel extends Screen {
    private static final int R = 74, N = Power.values().length;
    private static final int DARK = 0xFF071216, WHITE = 0xFFF3EEE3, TEAL = 0xFF5FD0C6, COPPER = 0xFFC98A55;
    private final ArchitectNetwork.Hud hud;
    /** 0–5 moc, 6 = okno, −1 = nič. */
    private int picked = -1;

    public MindWheel(ArchitectNetwork.Hud hud) {
        super(tr("wheel"));
        this.hud = hud;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) { g.fill(0, 0, width, height, 0x60071216); }

    private static double angle(int i) { return -Math.PI / 2 + i * Math.PI * 2 / N; }

    private int cy() { return height / 2 - 10; }

    private int at(double mx, double my) {
        double dx = mx - width / 2.0, dy = my - cy(), d = Math.hypot(dx, dy);
        if (d < 26) return N;
        return d > R + 50 ? -1 : Math.floorMod((int) Math.round((Math.atan2(dy, dx) + Math.PI / 2) / (Math.PI * 2 / N)), N);
    }

    /** Oblúk steny bludiska. */
    private static void wall(GuiGraphicsExtractor g, int cx, int cy, int r, double from, double to, int color, int shade) {
        for (double m = from; m < to; m += 0.9 / r) {
            int x = cx + (int) Math.round(Math.cos(m) * r), y = cy + (int) Math.round(Math.sin(m) * r);
            g.fill(x - 2, y - 2, x + 2, y + 2, shade);
        }
        for (double m = from; m < to; m += 0.9 / r) {
            int x = cx + (int) Math.round(Math.cos(m) * r), y = cy + (int) Math.round(Math.sin(m) * r);
            g.fill(x - 1, y - 1, x + 1, y + 1, color);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        picked = at(mouseX, mouseY);
        int cx = width / 2, cy = cy();
        double now = (System.currentTimeMillis() % 1000000L) / 1000.0, slice = Math.PI * 2 / N;
        Ui.disc(g, cx, cy, R + 6, 0, 0xA0102229);
        // Tri kruhy stien; medzery vedú vždy k mociam, k vybranej sa rozsvieti cesta.
        for (int i = 0; i < N; i++) {
            double m = angle(i);
            wall(g, cx, cy, 34, m + 0.24, m + slice - 0.24, WHITE, DARK);
            wall(g, cx, cy, 44, m - slice / 2 + 0.2, m + slice / 2 - 0.2 - (i % 2) * 0.35, WHITE, DARK);
            wall(g, cx, cy, R, m + 0.36, m + slice - 0.36, COPPER, DARK);
            if (i == picked || i == hud.selected()) for (int r = 24; r < R - 24; r += 3) {
                double lit = i == picked ? 0.5 + 0.5 * Math.sin(now * 9 - r * 0.3) : 0.35;
                int x = cx + (int) Math.round(Math.cos(m) * r), y = cy + (int) Math.round(Math.sin(m) * r);
                g.fill(x - 1, y - 1, x + 2, y + 2, (int) (80 + 175 * lit) << 24 | 0x5FD0C6);
            }
        }
        for (int i = 0; i < N; i++) {
            int x = cx + (int) Math.round(Math.cos(angle(i)) * R), y = cy + (int) Math.round(Math.sin(angle(i)) * R);
            boolean on = i == picked, chosen = i == hud.selected();
            Ui.disc(g, x, y, 26, 0, DARK);
            Ui.disc(g, x, y, 25, 0, on ? WHITE : chosen ? TEAL : 0xFF8D5A35);
            Ui.disc(g, x, y, 23, 0, DARK);
            Ui.disc(g, x, y, 22, 0, on ? 0xFF24525B : 0xFF152C34);
            int wait = ArchitectClient.wait(i), lasts = ArchitectClient.lasts(i);
            ArchitectClient.draw(g, ArchitectClient.icon(Power.of(i).key()), x - 16, y - 16, 32, wait > 0 && lasts == 0 ? 0x60FFFFFF : -1);
            String t = lasts > 0 ? Integer.toString((lasts + 19) / 20) : wait > 0 ? Integer.toString((wait + 19) / 20) : "";
            if (t.isEmpty()) continue;
            int w = Ui.width(font, t, Ui.BOLD);
            g.fill(x - w / 2 - 3, y + 6, x + w / 2 + 3, y + 18, 0xD0071216);
            Ui.bold(g, font, Component.literal(t), x - w / 2, y + 8, 60, lasts > 0 ? 0xFFD8FFFB : 0xFFFFFFFF);
        }
        Ui.disc(g, cx, cy, 24, 0, DARK);
        Ui.disc(g, cx, cy, 23, 0, picked == N ? WHITE : TEAL);
        Ui.disc(g, cx, cy, 21, 0, picked == N ? 0xFF24525B : 0xFF152C34);
        ArchitectClient.draw(g, ArchitectClient.icon("palace"), cx - 16, cy - 16, 32, -1);

        int w = 270, x0 = cx - w / 2, y0 = cy + R + 34;
        Skin.MIND.panel(g, x0, y0, x0 + w, y0 + 36, picked >= 0);
        String key = picked < 0 ? "wheel" : picked == N ? "wheel.open" : "power." + Power.of(picked).key();
        Ui.bold(g, font, picked == Power.ORDER.ordinal() ? tr("wheel.order", tr("command." + Command.of(hud.command()).key())) : tr(key), x0 + 8, y0 + 6, w - 16, 0xFFFFFFFF);
        Ui.text(g, font, tr(key + ".short"), x0 + 8, y0 + 20, w - 14, Skin.MIND.ink());
    }

    private void choose(int i) {
        onClose();
        if (i == N) ArchitectClient.send(ArchitectNetwork.Action.OPEN, 0);
        else if (i >= 0) ArchitectClient.send(ArchitectNetwork.Action.SELECT, i);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        choose(at(event.x(), event.y()));
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (ArchitectClient.KEY.matches(event)) {
            choose(picked);
            return true;
        }
        return super.keyReleased(event);
    }
}
