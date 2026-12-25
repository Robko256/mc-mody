package sk.realms.elite.beast.client;

import static sk.realms.elite.beast.client.BeastClient.tr;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.elite.beast.BeastNetwork;
import sk.realms.elite.beast.Beastlord.Aspect;
import sk.realms.elite.beast.Beastlord.Command;
import sk.realms.elite.beast.Beastlord.Power;

/** Koleso ôsmich mocí v kruhu z parohov: drž kláves, ukáž smer a pusti. V strede je svorka (okno). */
public final class PackWheel extends Screen {
    private static final int R = 80, N = Power.values().length;
    private static final int DARK = 0xFF140B0A, WHITE = 0xFFFFF6E8, BONE = 0xFFEFE2C6, SHADE = 0xFFA88F6A, FIRE = 0xFFFF8A3C;
    private final BeastNetwork.Hud hud;
    /** 0–7 moc, 8 = okno, −1 = nič. */
    private int picked = -1;

    public PackWheel(BeastNetwork.Hud hud) {
        super(tr("wheel"));
        this.hud = hud;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) { g.fill(0, 0, width, height, 0x60140B0A); }

    private static double angle(double i) { return -Math.PI / 2 + i * Math.PI * 2 / N; }

    private int cy() { return height / 2 - 12; }

    private int at(double mx, double my) {
        double dx = mx - width / 2.0, dy = my - cy(), d = Math.hypot(dx, dy);
        if (d < 28) return N;
        return d > R + 50 ? -1 : Math.floorMod((int) Math.round((Math.atan2(dy, dx) + Math.PI / 2) / (Math.PI * 2 / N)), N);
    }

    /** Kosť ako rad štvorčekov, ktorý sa ku koncu zužuje. */
    private static void bone(GuiGraphicsExtractor g, int cx, int cy, double a0, double r0, double a1, double r1, double thick) {
        int n = 26;
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i <= n; i++) {
            double k = i / (double) n, a = a0 + (a1 - a0) * k, r = r0 + (r1 - r0) * k, t = thick * (1 - k * 0.65) + (pass == 0 ? 1 : 0);
            int x = (int) Math.round(cx + Math.cos(a) * r), y = (int) Math.round(cy + Math.sin(a) * r), s = Math.max(1, (int) Math.round(t));
            g.fill(x - s, y - s, x + s, y + s, pass == 0 ? DARK : k > 0.75 ? WHITE : (i & 3) == 0 ? SHADE : BONE);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        picked = at(mouseX, mouseY);
        int cx = width / 2, cy = cy();
        Ui.disc(g, cx, cy, R + 4, 0, 0xA0221412);
        // Medzi mocami rastú od stredu parohy; pri vybranej sa skláňajú k nej.
        for (int i = 0; i < N; i++) {
            double m = angle(i + 0.5), pull = picked == i ? -0.12 : picked == (i + 1) % N ? 0.12 : 0;
            bone(g, cx, cy, m, 32, m + pull, R + 16, 2.6);
            bone(g, cx, cy, m, 50, m - 0.2 + pull, R - 14, 1.8);
            bone(g, cx, cy, m, 50, m + 0.2 + pull, R - 14, 1.8);
        }
        for (int i = 0; i < N; i++) {
            int x = cx + (int) Math.round(Math.cos(angle(i)) * R), y = cy + (int) Math.round(Math.sin(angle(i)) * R);
            boolean on = i == picked, chosen = i == hud.selected();
            Ui.disc(g, x, y, 25, 0, DARK);
            Ui.disc(g, x, y, 24, 0, on ? WHITE : chosen ? FIRE : 0xFF6B4A33);
            Ui.disc(g, x, y, 22, 0, DARK);
            Ui.disc(g, x, y, 21, 0, on ? 0xFF9A4A22 : 0xFF553426);
            int wait = BeastClient.wait(i), lasts = BeastClient.lasts(i);
            BeastClient.draw(g, BeastClient.icon(Power.of(i) == Power.ASPECT ? Aspect.of(hud.aspect()).key() : Power.of(i).key()), x - 16, y - 16, 32, wait > 0 && lasts == 0 ? 0x60FFFFFF : -1);
            String t = lasts > 2400 ? (lasts + 1199) / 1200 + " min" : lasts > 0 ? Integer.toString((lasts + 19) / 20) : wait > 0 ? Integer.toString((wait + 19) / 20) : "";
            if (t.isEmpty()) continue;
            int w = Ui.width(font, t, Ui.BOLD);
            g.fill(x - w / 2 - 3, y + 6, x + w / 2 + 3, y + 18, 0xD0140B0A);
            Ui.bold(g, font, Component.literal(t), x - w / 2, y + 8, 60, lasts > 0 ? 0xFFFFD08A : 0xFFFFFFFF);
        }
        Ui.disc(g, cx, cy, 26, 0, DARK);
        Ui.disc(g, cx, cy, 25, 0, picked == N ? WHITE : FIRE);
        Ui.disc(g, cx, cy, 23, 0, picked == N ? 0xFF9A4A22 : 0xFF553426);
        BeastClient.draw(g, BeastClient.icon("lovec"), cx - 19, cy - 19, 38, -1);

        int w = 280, x0 = cx - w / 2, y0 = cy + R + 34;
        Skin.PACK.panel(g, x0, y0, x0 + w, y0 + 36, picked >= 0);
        String key = picked < 0 ? "wheel" : picked == N ? "wheel.open" : "power." + Power.of(picked).key();
        Component title = picked == Power.ORDER.ordinal() ? tr("wheel.order", tr("command." + Command.of(hud.command()).key())) : picked == Power.ASPECT.ordinal() ? tr("wheel.aspect", tr("aspect." + Aspect.of(hud.aspect()).key())) : tr(key);
        Ui.bold(g, font, title, x0 + 8, y0 + 6, w - 16, 0xFFFFFFFF);
        Ui.text(g, font, tr(key + ".short"), x0 + 8, y0 + 20, w - 14, Skin.PACK.ink());
    }

    private void choose(int i) {
        onClose();
        if (i == N) BeastClient.send(BeastNetwork.Action.OPEN, 0);
        else if (i >= 0) BeastClient.send(BeastNetwork.Action.SELECT, i);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        choose(at(event.x(), event.y()));
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (BeastClient.KEY.matches(event)) {
            choose(picked);
            return true;
        }
        return super.keyReleased(event);
    }
}
