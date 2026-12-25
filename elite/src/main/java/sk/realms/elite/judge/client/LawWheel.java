package sk.realms.elite.judge.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.elite.judge.Judge.Power;
import sk.realms.elite.judge.JudgeNetwork;

/** Koleso šiestich mocí Sudcu na zlatom kruhu zákona: drž kláves, ukáž smer a pusti. V strede je súdna sieň (okno). */
public final class LawWheel extends Screen {
    private static final int R = 74, N = Power.values().length;
    private final JudgeNetwork.Hud hud;
    /** 0–5 moc, 6 = okno, −1 = nič. */
    private int picked = -1;

    public LawWheel(JudgeNetwork.Hud hud) {
        super(Component.translatable("realms_elite.judge.wheel"));
        this.hud = hud;
    }

    static Component tr(String key, Object... args) { return Component.translatable("realms_elite.judge." + key, args); }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) { g.fill(0, 0, width, height, 0x600B0A0D); }

    private static double angle(int i) { return -Math.PI / 2 + i * Math.PI * 2 / N; }

    private int cy() { return height / 2 - 10; }

    private int at(double mx, double my) {
        double dx = mx - width / 2.0, dy = my - cy(), d = Math.hypot(dx, dy);
        if (d < 26) return N;
        return d > R + 50 ? -1 : Math.floorMod((int) Math.round((Math.atan2(dy, dx) + Math.PI / 2) / (Math.PI * 2 / N)), N);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        picked = at(mouseX, mouseY);
        int cx = width / 2, cy = cy();
        double now = (System.currentTimeMillis() % 1000000L) / 1000.0;
        // Dvojitý zlatý kruh s ozubením, ktoré sa pomaly otáča.
        Ui.disc(g, cx, cy, R + 2, R - 3, 0xFF0B0A0D);
        Ui.disc(g, cx, cy, R + 1, R - 1, 0xFFC99A3A);
        Ui.disc(g, cx, cy, R - 7, R - 8, 0xFF8A6526);
        for (int i = 0; i < 72; i++) {
            double m = i * Math.PI / 36 + now * 0.05;
            int x = cx + (int) Math.round(Math.cos(m) * (R - 4)), y = cy + (int) Math.round(Math.sin(m) * (R - 4));
            g.fill(x - 1, y - 1, x + 1, y + 1, i % 6 == 0 ? 0xFFFFF0C4 : 0xFF8A6526);
        }
        for (int i = 0; i < N; i++) {
            int x = cx + (int) Math.round(Math.cos(angle(i)) * R), y = cy + (int) Math.round(Math.sin(angle(i)) * R);
            boolean on = i == picked, chosen = i == hud.selected();
            Ui.disc(g, x, y, 26, 0, 0xFF0B0A0D);
            Ui.disc(g, x, y, 25, 0, on ? 0xFFF2CF7A : chosen ? 0xFFC99A3A : 0xFF6E5324);
            Ui.disc(g, x, y, 23, 0, 0xFF0B0A0D);
            Ui.disc(g, x, y, 22, 0, on ? 0xFF4A3D22 : 0xFF1F1D24);
            int wait = JudgeClient.wait(i), lasts = JudgeClient.lasts(i);
            g.blit(RenderPipelines.GUI_TEXTURED, JudgeClient.icon(Power.of(i).key()), x - 16, y - 16, 0, 0, 32, 32, 32, 32, wait != 0 && lasts == 0 ? 0x60FFFFFF : -1);
            String t = lasts > 0 ? Integer.toString((lasts + 19) / 20) : wait < 0 ? tr("wheel.days", -wait).getString() : wait > 0 ? Integer.toString((wait + 19) / 20) : "";
            if (t.isEmpty()) continue;
            int w = Ui.width(font, t, Ui.BOLD);
            g.fill(x - w / 2 - 3, y + 6, x + w / 2 + 3, y + 18, 0xD00B0A0D);
            Ui.bold(g, font, Component.literal(t), x - w / 2, y + 8, 60, lasts > 0 ? 0xFFFFE9A8 : 0xFFFFFFFF);
        }
        Ui.disc(g, cx, cy, 24, 0, 0xFF0B0A0D);
        Ui.disc(g, cx, cy, 23, 0, picked == N ? 0xFFF2CF7A : 0xFF8A6526);
        Ui.disc(g, cx, cy, 21, 0, picked == N ? 0xFF4A3D22 : 0xFF1F1D24);
        g.blit(RenderPipelines.GUI_TEXTURED, JudgeClient.icon("hall"), cx - 16, cy - 16, 0, 0, 32, 32, 32, 32);

        int w = 270, x0 = cx - w / 2, y0 = cy + R + 34;
        Skin.OATH.panel(g, x0, y0, x0 + w, y0 + 36, picked >= 0);
        String key = picked < 0 ? "wheel" : picked == N ? "wheel.open" : "power." + Power.of(picked).key();
        Ui.bold(g, font, tr(key), x0 + 8, y0 + 6, w - 16, 0xFFFFFFFF);
        Ui.text(g, font, tr(key + ".short"), x0 + 8, y0 + 20, w - 14, Skin.OATH.ink());
    }

    private void choose(int i) {
        onClose();
        if (i == N) JudgeClient.send(JudgeNetwork.Action.OPEN, 0);
        else if (i >= 0) JudgeClient.send(JudgeNetwork.Action.SELECT, i);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        choose(at(event.x(), event.y()));
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (JudgeClient.KEY.matches(event)) {
            choose(picked);
            return true;
        }
        return super.keyReleased(event);
    }
}
