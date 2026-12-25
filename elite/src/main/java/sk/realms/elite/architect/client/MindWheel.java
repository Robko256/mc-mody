package sk.realms.elite.architect.client;

import static sk.realms.elite.architect.client.ArchitectClient.tr;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.Wheel;
import sk.realms.elite.architect.Architect.Command;
import sk.realms.elite.architect.Architect.Power;
import sk.realms.elite.architect.ArchitectNetwork;

/** Okrúhle bludisko šiestich mocí. Od stredu k vybranej moci svieti cesta; v strede je mesto mysle (okno). */
public final class MindWheel extends Wheel {
    private static final int DARK = 0xFF071216, WHITE = 0xFFF3EEE3, TEAL = 0xFF5FD0C6, COPPER = 0xFFC98A55;
    private final ArchitectNetwork.Hud hud;

    public MindWheel(ArchitectNetwork.Hud hud) {
        super(tr("wheel"), ArchitectClient.KEY, Skin.MIND, new Paint(DARK, 0xFF8D5A35, TEAL, WHITE, 0xFF152C34, 0xFF24525B, 0xFFD8FFFB), Power.values().length, hud.selected());
        this.hud = hud;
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

    /** Tri kruhy stien; medzery vedú vždy k mociam, k vybranej sa rozsvieti cesta. */
    @Override
    protected void decor(GuiGraphicsExtractor g, int cx, int cy, int r, double seconds, int picked) {
        double slice = Math.PI * 2 / count;
        Ui.disc(g, cx, cy, r + 6, 0, 0xA0102229);
        for (int i = 0; i < count; i++) {
            double m = angle(i);
            wall(g, cx, cy, (int) (r * 0.44), m + 0.24, m + slice - 0.24, WHITE, DARK);
            wall(g, cx, cy, (int) (r * 0.58), m - slice / 2 + 0.2, m + slice / 2 - 0.2 - (i % 2) * 0.35, WHITE, DARK);
            wall(g, cx, cy, r, m + 0.36, m + slice - 0.36, COPPER, DARK);
            if (i == picked || i == hud.selected()) for (int d = 24; d < r - 24; d += 3) {
                double lit = i == picked ? 0.5 + 0.5 * Math.sin(seconds * 9 - d * 0.3) : 0.35;
                int x = cx + (int) Math.round(Math.cos(m) * d), y = cy + (int) Math.round(Math.sin(m) * d);
                g.fill(x - 1, y - 1, x + 2, y + 2, (int) (80 + 175 * lit) << 24 | 0x5FD0C6);
            }
        }
    }

    @Override
    protected void icon(GuiGraphicsExtractor g, int i, int tint) { ArchitectClient.draw(g, ArchitectClient.icon(i == count ? "palace" : Power.of(i).key()), -16, -16, 32, tint); }

    private String key(int i) { return i < 0 ? "wheel" : i == count ? "wheel.open" : "power." + Power.of(i).key(); }

    @Override
    protected Component name(int i) { return i == Power.ORDER.ordinal() ? tr("wheel.order", tr("command." + Command.of(hud.command()).key())) : tr(key(i)); }

    @Override
    protected Component about(int i) { return tr(key(i) + ".short"); }

    @Override
    protected int wait(int i) { return ArchitectClient.wait(i); }

    @Override
    protected int full(int i, boolean lasting) { return (lasting ? Power.of(i).lasts : Power.of(i).wait) * 20; }

    @Override
    protected void done(int i) {
        if (i == count) ArchitectClient.send(ArchitectNetwork.Action.OPEN, 0);
        else ArchitectClient.send(ArchitectNetwork.Action.SELECT, i);
    }

    @Override
    protected int lasts(int i) { return ArchitectClient.lasts(i); }
}
