package sk.realms.elite.phantom.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.elite.phantom.Phantom.Power;
import sk.realms.elite.phantom.PhantomNetwork;

/** Koleso šiestich klamov: drž kláves, ukáž smer a pusti. V strede je sieň zrkadiel (okno). Hra pod ním beží ďalej. */
public final class MaskWheel extends Screen {
    private static final int R = 74, N = Power.values().length;
    private final PhantomNetwork.Hud hud;
    /** 0–5 klam, 6 = okno, −1 = nič. */
    private int picked = -1;

    public MaskWheel(PhantomNetwork.Hud hud) {
        super(Component.translatable("realms_elite.phantom.wheel"));
        this.hud = hud;
    }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.phantom." + key, args); }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) { g.fill(0, 0, width, height, 0x6008070A); }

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
        double now = (System.currentTimeMillis() % 100000L) / 1000.0;
        // Dym za klamami; každý klam leží na čiernej lakovanej doske.
        for (int i = 0; i < 40; i++) {
            double m = i * 0.7 + now * 0.12, d = R + Math.sin(i * 2.3 + now * 0.5) * 24;
            int size = 8 + i % 4 * 5, x = cx + (int) (Math.cos(m) * d), y = cy + (int) (Math.sin(m) * d);
            g.fill(x - size / 2, y - size / 2, x + size / 2, y + size / 2, i % 6 == 0 ? 0x30D9D5E2 : 0x5025222C);
        }
        for (int i = 0; i < N; i++) {
            int x = cx + (int) Math.round(Math.cos(angle(i)) * R), y = cy + (int) Math.round(Math.sin(angle(i)) * R);
            boolean on = i == picked, now6 = i == hud.selected();
            Ui.disc(g, x, y, 25, 0, 0xFF08070A);
            Ui.disc(g, x, y, 24, 0, on ? 0xFF4B4657 : 0xFF1C1923);
            Ui.disc(g, x, y, 24, 22, on ? 0xFFFFFFFF : now6 ? 0xFFD9D5E2 : 0xFF6E6979);
            int wait = PhantomClient.wait(i), lasts = PhantomClient.lasts(i);
            g.blit(RenderPipelines.GUI_TEXTURED, PhantomClient.icon(Power.of(i).key()), x - 16, y - 16, 0, 0, 32, 32, 32, 32, wait != 0 ? 0x60FFFFFF : -1);
            String t = lasts > 0 ? Integer.toString((lasts + 19) / 20) : wait < 0 ? tr("wheel.tomorrow").getString() : wait > 0 ? Integer.toString((wait + 19) / 20) : "";
            if (!t.isEmpty()) Ui.bold(g, font, Component.literal(t), x - Ui.width(font, t, Ui.BOLD) / 2, y - 4, 60, lasts > 0 ? 0xFFFFE9A8 : 0xFFFFFFFF);
        }
        Ui.disc(g, cx, cy, 22, 0, picked == N ? 0xFF4B4657 : 0xF01C1923);
        Ui.disc(g, cx, cy, 22, 20, picked == N ? 0xFFFFFFFF : 0xFF8C8798);
        g.blit(RenderPipelines.GUI_TEXTURED, PhantomClient.icon("hall"), cx - 16, cy - 16, 0, 0, 32, 32, 32, 32);

        int w = 250, x0 = cx - w / 2, y0 = cy + R + 34;
        Skin.MASK.panel(g, x0, y0, x0 + w, y0 + 36, picked >= 0);
        String key = picked < 0 ? "wheel" : picked == N ? "wheel.open" : "power." + Power.of(picked).key();
        Ui.bold(g, font, tr(key), x0 + 8, y0 + 6, w - 16, 0xFFFFFFFF);
        Ui.text(g, font, tr(key + ".short"), x0 + 8, y0 + 20, w - 14, Skin.MASK.ink());
    }

    private void choose(int i) {
        onClose();
        if (i == N) PhantomClient.send(PhantomNetwork.Action.OPEN, 0);
        else if (i >= 0) PhantomClient.send(PhantomNetwork.Action.SELECT, i);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        choose(at(event.x(), event.y()));
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (PhantomClient.KEY.matches(event)) {
            choose(picked);
            return true;
        }
        return super.keyReleased(event);
    }
}
