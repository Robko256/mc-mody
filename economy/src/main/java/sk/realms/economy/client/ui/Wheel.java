package sk.realms.economy.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/**
 * Spoločné koleso výberu: podrž kláves, ukáž smer a pusti. Ide aj číslami 1–9 (0 = stred) a kolieskom myši. Hra pod ním beží ďalej.
 * Modul dodá len farby, výzdobu, obrázky a texty; rozmery, pohyb, časomieru a ovládanie rieši toto okno, a zmestí sa pri každej veľkosti rozhrania.
 */
public abstract class Wheel extends Screen {
    /** Farby: tieň, obruč, obruč platnej voľby, obruč pod myšou, výplň, výplň pod myšou, plynúci čas. */
    public record Paint(int dark, int rim, int chosen, int on, int fill, int fillOn, int time) {
    }

    /** Rozmery pri plnej veľkosti: vzdialenosť volieb od stredu, polomer voľby a stredu, okraj a výška popisu. */
    private static final int REACH = 80, NODE = 26, CORE = 25, GAP = 6, INFO = 52;
    private static final double OPEN_MS = 190;
    protected final Skin skin;
    protected final int count;
    private final KeyMapping key;
    private final Paint paint;
    private final int selected;
    private final float[] grown;
    private final long born = System.nanoTime();
    private long last = born;
    /** 0 až count − 1 voľba, count = stred, −1 = nič. */
    private int picked = -1;
    /** Voľba číslom alebo kolieskom platí, kým sa myš nepohne. */
    private int typed = -2;
    private double typedX, typedY;
    private int r = REACH, cy;
    private boolean moved;
    private double startX = Double.NaN, startY;

    protected Wheel(Component title, KeyMapping key, Skin skin, Paint paint, int count, int selected) {
        super(title);
        this.key = key;
        this.skin = skin;
        this.paint = paint;
        this.count = count;
        this.selected = selected;
        grown = new float[count + 1];
    }

    // ------------------------------------------------------------------ čo dodá modul

    /** Výzdoba pod voľbami; {@code r} = skutočný polomer, {@code seconds} beží pre pomalé pohyby. */
    protected abstract void decor(GuiGraphicsExtractor g, int cx, int cy, int r, double seconds, int picked);

    /** Obrázok 32 × 32 so stredom v počiatku. */
    protected abstract void icon(GuiGraphicsExtractor g, int i, int tint);

    /** Názov a vysvetlenie; {@code count} = stred, −1 = ešte nič nevybral. */
    protected abstract Component name(int i);

    protected abstract Component about(int i);

    /** Tiky do ďalšieho použitia; záporné = čaká sa na iný deň. */
    protected int wait(int i) { return 0; }

    protected int lasts(int i) { return 0; }

    /** Celé čakanie alebo trvanie v tikoch (pre ubúdajúci oblúk). */
    protected int full(int i, boolean lasting) { return 0; }

    /** Text namiesto sekúnd, keď sa čaká na iný deň. */
    protected Component days(int wait) { return Component.empty(); }

    protected abstract void done(int i);

    // ------------------------------------------------------------------ rozmery

    protected final double angle(double i) { return -Math.PI / 2 + i * Math.PI * 2 / count; }

    @Override
    protected void init() {
        // Koleso aj popis sa musia zmestiť; pri veľkom rozhraní sa koleso zmenší.
        r = Mth.clamp((height - INFO - 3 * GAP) / 2 - NODE, 44, REACH);
        int whole = 2 * (r + node()) + GAP + INFO;
        cy = (height - whole) / 2 + r + node();
        Window w = Minecraft.getInstance().getWindow();
        if (!moved) GLFW.glfwSetCursorPos(w.handle(), w.getScreenWidth() / 2.0, (double) cy * w.getScreenHeight() / height);
    }

    private float scale() { return r / (float) REACH; }

    private int node() { return Math.round(NODE * Math.max(0.72F, scale())); }

    private int at(double mx, double my) {
        if (typed != -2) {
            if (Math.hypot(mx - typedX, my - typedY) < 4) return typed;
            typed = -2;
        }
        if (Double.isNaN(startX)) {
            startX = mx;
            startY = my;
        }
        if (!moved && Math.hypot(mx - startX, my - startY) < 3) return count;
        moved = true;
        double dx = mx - width / 2.0, dy = my - cy, d = Math.hypot(dx, dy);
        if (d < (CORE + 2) * scale()) return count;
        return d > r + 90 ? -1 : Math.floorMod((int) Math.round((Math.atan2(dy, dx) + Math.PI / 2) / (Math.PI * 2 / count)), count);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        int veil = (int) (0x70 * open());
        g.fill(0, 0, width, height, veil << 24 | paint.dark & 0xFFFFFF);
    }

    private float open() { return (float) Math.min(1, (System.nanoTime() - born) / 1e6 / OPEN_MS); }

    /** Rozbehne sa rýchlo a jemne prejde za cieľ. */
    private static float spring(float t) {
        float k = t - 1;
        return 1 + 2.2F * k * k * k + 1.2F * k * k;
    }

    // ------------------------------------------------------------------ kreslenie

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        int was = picked;
        picked = at(mouseX, mouseY);
        if (picked != was && was >= 0 && picked >= 0) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.9F, 0.1F));
        long now = System.nanoTime();
        float step = Math.min(1, (now - last) / 1e6F / 70), open = open(), out = spring(open);
        last = now;
        int cx = width / 2;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(cx, cy);
        pose.scale(0.7F + 0.3F * out);
        decor(g, 0, 0, r, (now / 1000000L % 1000000L) / 1000.0, picked);
        pose.popMatrix();
        for (int i = 0; i <= count; i++) grown[i] += ((i == picked ? 1 : 0) - grown[i]) * step;
        // Vybraná voľba sa kreslí posledná, aby jej okraj nikto neprekryl.
        for (int i = 0; i < count; i++) if (i != picked) option(g, cx, i, out);
        core(g, cx, out);
        if (picked >= 0 && picked < count) option(g, cx, picked, out);
        if (open > 0.5F) info(g, cx);
    }

    private void option(GuiGraphicsExtractor g, int cx, int i, float out) {
        double m = angle(i), d = r * out;
        float size = Math.max(0.72F, scale()) * (0.6F + 0.4F * out) * (1 + 0.14F * grown[i]);
        boolean on = i == picked, chosen = i == selected;
        int wait = wait(i), lasts = lasts(i);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate((float) (cx + Math.cos(m) * d), (float) (cy + Math.sin(m) * d));
        pose.scale(size);
        Ui.disc(g, 0, 0, NODE, 0, paint.dark);
        Ui.disc(g, 0, 0, NODE - 1, 0, on ? paint.on : chosen ? paint.chosen : paint.rim);
        Ui.disc(g, 0, 0, NODE - 3, 0, paint.dark);
        Ui.disc(g, 0, 0, NODE - 4, 0, on ? paint.fillOn : paint.fill);
        int full = wait != 0 || lasts > 0 ? full(i, lasts > 0) : 0;
        if (full > 0) arc(g, Math.clamp((lasts > 0 ? lasts : wait) / (float) full, 0, 1), lasts > 0 ? paint.time : 0xFFFFFFFF);
        icon(g, i, wait != 0 && lasts == 0 ? 0x58FFFFFF : -1);
        String t = lasts > 0 ? clock(lasts) : wait < 0 ? days(wait).getString() : wait > 0 ? clock(wait) : "";
        if (!t.isEmpty()) {
            int w = Ui.width(font, t, Ui.BOLD);
            g.fill(-w / 2 - 3, 6, w - w / 2 + 3, 18, 0xD0000000 | paint.dark & 0xFFFFFF);
            Ui.bold(g, font, Component.literal(t), -w / 2, 8, 70, lasts > 0 ? paint.time : 0xFFFFFFFF);
        }
        pose.popMatrix();
    }

    /** Koľko času ešte ostáva: oblúk, ktorý sa odvíja od vrchu. */
    private static void arc(GuiGraphicsExtractor g, float part, int color) {
        int n = 64;
        for (int k = 0; k < n * part; k++) {
            double m = -Math.PI / 2 + k * Math.PI * 2 / n;
            int x = (int) Math.round(Math.cos(m) * (NODE - 2.5)), y = (int) Math.round(Math.sin(m) * (NODE - 2.5));
            g.fill(x - 1, y - 1, x + 1, y + 1, color);
        }
    }

    private void core(GuiGraphicsExtractor g, int cx, float out) {
        boolean on = picked == count;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(cx, cy);
        pose.scale(Math.max(0.6F, scale()) * (0.6F + 0.4F * out) * (1 + 0.1F * grown[count]));
        Ui.disc(g, 0, 0, CORE, 0, paint.dark);
        Ui.disc(g, 0, 0, CORE - 1, 0, on ? paint.on : paint.chosen);
        Ui.disc(g, 0, 0, CORE - 3, 0, on ? paint.fillOn : paint.fill);
        icon(g, count, -1);
        pose.popMatrix();
    }

    private void info(GuiGraphicsExtractor g, int cx) {
        int w = Math.min(300, width - 12), x = cx - w / 2, y = Math.min(height - INFO - 2, cy + r + node() + GAP);
        // Pod textom býva čet, preto plný podklad.
        g.fill(x, y, x + w, y + INFO, 0xF0000000 | paint.dark & 0xFFFFFF);
        skin.panel(g, x, y, x + w, y + INFO, picked >= 0);
        String state = "";
        int ink = skin.accent();
        if (picked >= 0 && picked < count) {
            int wait = wait(picked), lasts = lasts(picked);
            state = lasts > 0 ? text("lasts", clock(lasts)) : wait < 0 ? days(wait).getString() : wait > 0 ? text("wait", clock(wait)) : text("ready");
            if (wait != 0 && lasts == 0) ink = skin.inkSoft();
        }
        int sw = state.isEmpty() ? 0 : Ui.width(font, state) + 10;
        Ui.bold(g, font, name(picked), x + 8, y + 6, w - 16 - sw, 0xFFFFFFFF);
        if (sw > 0) Ui.textRight(g, font, state, x + w - 8, y + 6, ink);
        int lines = Ui.wrap(g, font, about(picked), x + 8, y + 19, w - 16, skin.ink(), 2);
        if (lines <= 11) Ui.label(g, font, Component.translatable("realms_economy.wheel.keys", count), x + 8, y + INFO - 12, w - 16, skin.inkSoft());
    }

    private static String text(String key, Object... args) { return Component.translatable("realms_economy.wheel." + key, args).getString(); }

    /** Do dvoch minút sekundy, potom minúty. */
    private static String clock(int ticks) { return ticks > 2400 ? (ticks + 1199) / 1200 + " min" : (ticks + 19) / 20 + " s"; }

    // ------------------------------------------------------------------ ovládanie

    private void choose(int i) {
        onClose();
        if (i >= 0) done(i);
    }

    private void type(int i) {
        Minecraft mc = Minecraft.getInstance();
        typed = i;
        typedX = mc.mouseHandler.getScaledXPos(mc.getWindow());
        typedY = mc.mouseHandler.getScaledYPos(mc.getWindow());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int digit = event.key() - InputConstants.KEY_0;
        if (digit >= 0 && digit <= Math.min(9, count)) {
            choose(digit == 0 ? count : digit - 1);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        int from = picked >= 0 && picked < count ? picked : selected >= 0 ? selected : 0;
        type(Math.floorMod(from + (dy > 0 ? -1 : 1), count));
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        choose(at(event.x(), event.y()));
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (key.matches(event)) {
            choose(picked);
            return true;
        }
        return super.keyReleased(event);
    }
}
