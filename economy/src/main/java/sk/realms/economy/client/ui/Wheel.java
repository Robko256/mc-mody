package sk.realms.economy.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Spoločné koleso výberu: podrž kláves, ukáž smer a pusti. V strede sa nič nestane, takže sa dá vždy rozmyslieť. Ide aj číslami 1–9 (0 = stred),
 * kolieskom a kliknutím. Voľba s hlbšou podobou má za okrajom oblúk: kto potiahne až zaň, vyberie ju. Hra pod kolesom beží ďalej.
 * <p>
 * Dieliky sú hladké obrázky ({@code <priečinok>/pokoj.png}, {@code <i>.png} pre vybraný, {@code hlbka_<i>.png}); kreslí ich
 * {@code tools/art/elite/koleso/koleso.cjs} v bodoch obrazovky 1920 × 1080 a rovnakých bodoch počíta aj toto okno. Bez obrázkov
 * ({@code art} = null) leží každá voľba na hladkom krúžku, čo stačí pre zoznam, ktorého dĺžka sa mení.
 */
public abstract class Wheel extends Screen {
    /** Vzhľad: priečinok dielikov, posun prvého dielika (0 = hore, 0,5 = vpravo od vrchu), farba času a stredu, vzdialenosť obrázka voľby od stredu. */
    public record Look(@Nullable Identifier art, double offset, int tint, int... mid) {
        int mid(int i) { return mid[i % mid.length]; }
    }

    /** Polovica obrázka celého kolesa, polomer stredu, body návrhu na jeden bod rozhrania. */
    private static final int HALF = 460, CORE = 74;
    private static final float UNIT = 3;
    private static final double OPEN_MS = 160;
    private static final Identifier DOT = Identifier.fromNamespaceAndPath("realms_economy", "textures/gui/koleso/plocha.png"), RING = Identifier.fromNamespaceAndPath("realms_economy", "textures/gui/koleso/kruh.png"),
            GEM = Identifier.fromNamespaceAndPath("realms_economy", "textures/gui/koleso/stred.png");
    /** Snímky na kontrolu: ukáže na voľbu bez myši (−1 = vypnuté); {@link #pointDeep} jej hlbšiu podobu. */
    public static int point = -1;
    public static boolean pointDeep;
    protected final int count;
    private final @Nullable KeyMapping key;
    protected final Look look;
    private final int selected;
    private final float[] grown;
    private final long born = System.nanoTime();
    private long last = born;
    /** 0 až count − 1 voľba, count = stred, −1 = nič. */
    private int picked = -1;
    private boolean deep;
    /** Voľba číslom alebo kolieskom platí, kým sa myš nepohne. */
    private int typed = -2;
    private double typedX, typedY;
    private float unit = 1 / UNIT;
    private int cy;
    private boolean moved;
    private double startX = Double.NaN, startY;

    /** @param key kláves, ktorého pustenie vyberá; {@code null} = vyberá sa len kliknutím */
    protected Wheel(Component title, @Nullable KeyMapping key, Look look, int count, int selected) {
        super(title);
        this.key = key;
        this.look = look;
        this.count = count;
        this.selected = selected;
        grown = new float[count + 1];
    }

    // ------------------------------------------------------------------ čo dodá modul

    /** Obrázok voľby 32 × 32 so stredom v počiatku. */
    protected abstract void icon(GuiGraphicsExtractor g, int i, int tint);

    /** Stred kolesa so stredom v počiatku, v bodoch návrhu. */
    protected void center(GuiGraphicsExtractor g, boolean on) { image(g, GEM, 0, 0, 100, on ? -1 : look.tint); }

    /** Názov a jedna veta; {@code count} = stred, −1 = ešte nič nevybral. */
    protected abstract Component name(int i, boolean deep);

    protected abstract Component about(int i, boolean deep);

    /** Má voľba aj hlbšiu podobu za okrajom? Vráti polomer okraja dielika v bodoch návrhu, 0 = nemá. */
    protected int rim(int i) { return 0; }

    /** Zväčšenie obrázka voľby; čím viac volieb, tým menší. */
    protected float zoom() { return look.art == null && count > 12 ? 1.7F : count > 14 ? 1.75F : count > 9 ? 1.9F : 2.45F; }

    /** Tiky do ďalšieho použitia; záporné = čaká sa na iný deň. */
    protected int wait(int i, boolean deep) { return 0; }

    protected int lasts(int i) { return 0; }

    /** Text namiesto sekúnd, keď sa čaká na iný deň. */
    protected Component days(int wait) { return Component.empty(); }

    /** Riadok pod názvom, kým ešte nič nevybral (napríklad klávesy člena). */
    protected void idle(GuiGraphicsExtractor g, int cx, int y) { }

    /** Má stred čo ponúknuť? Vyberá sa len kliknutím alebo nulou, nikdy pustením klávesu. */
    protected boolean hub() { return true; }

    protected abstract void done(int i, boolean deep);

    // ------------------------------------------------------------------ rozmery

    protected final double angle(double i) { return -Math.PI / 2 + (i + look.offset) * Math.PI * 2 / count; }

    @Override
    protected void init() {
        float f = Math.min(Math.min(height / 360F, width / 480F), 1.35F);
        unit = f / UNIT;
        cy = Math.round(height * 0.4167F);
        Window w = Minecraft.getInstance().getWindow();
        if (!moved) GLFW.glfwSetCursorPos(w.handle(), w.getScreenWidth() / 2.0, (double) cy * w.getScreenHeight() / height);
    }

    private double far(double mx, double my) { return Math.hypot(mx - width / 2.0, my - cy) / unit; }

    private int at(double mx, double my) {
        if (point >= 0) return Math.min(point, count);
        if (typed != -2) {
            if (Math.hypot(mx - typedX, my - typedY) < 4) return typed;
            typed = -2;
        }
        if (Double.isNaN(startX)) {
            startX = mx;
            startY = my;
        }
        if (!moved && Math.hypot(mx - startX, my - startY) < 3) return -1;
        moved = true;
        // Vyberá smer, nie vzdialenosť: stačí trhnúť myšou.
        if (far(mx, my) < CORE) return hub() ? count : -1;
        return Math.floorMod((int) Math.round((Math.atan2(my - cy, mx - width / 2.0) + Math.PI / 2) / (Math.PI * 2 / count) - look.offset), count);
    }

    private boolean deep(int i, double mx, double my) {
        if (i < 0 || i >= count || rim(i) == 0) return false;
        return point >= 0 ? pointDeep : typed == -2 && far(mx, my) > rim(i) * 1.06 + 10;
    }

    /** Obal dielika v bodoch návrhu; presne tak ho počíta aj koleso.cjs. */
    private int[] box(int i) {
        double step = Math.PI * 2 / count, m = angle(i), a0 = m - step / 2, a1 = m + step / 2;
        double[] b = {1e9, 1e9, -1e9, -1e9};
        reach(b, a0);
        reach(b, a1);
        for (int q = -4; q <= 4; q++) if (q * Math.PI / 2 > a0 && q * Math.PI / 2 < a1) reach(b, q * Math.PI / 2);
        return new int[] {(int) Math.floor(b[0] + 1e-6) - 4, (int) Math.floor(b[1] + 1e-6) - 4, (int) Math.ceil(b[2] - 1e-6) + 4, (int) Math.ceil(b[3] - 1e-6) + 4};
    }

    private static void reach(double[] b, double a) {
        for (int r : new int[] {60, HALF}) {
            double x = r * Math.cos(a), y = r * Math.sin(a);
            b[0] = Math.min(b[0], x);
            b[1] = Math.min(b[1], y);
            b[2] = Math.max(b[2], x);
            b[3] = Math.max(b[3], y);
        }
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        float open = open();
        g.fill(0, 0, width, height, (int) (0xA6 * open) << 24 | 0x05060D);
        // Dole je len názov a veta: výbava pod nimi zhasne.
        int top = height * 7 / 10, full = height * 17 / 20, dark = (int) (0xF0 * open) << 24 | 0x05060D;
        g.fillGradient(0, top, width, full, 0x0005060D, dark);
        g.fill(0, full, width, height, dark);
    }

    private float open() { return (float) Math.min(1, (System.nanoTime() - born) / 1e6 / OPEN_MS); }

    private static int fade(int color, float a) { return Mth.clamp((int) ((color >>> 24) * a), 0, 255) << 24 | color & 0xFFFFFF; }

    // ------------------------------------------------------------------ kreslenie

    /** Štvorcový obrázok so stredom v bode; rozmer v bodoch, v ktorých sa práve kreslí. */
    public static void image(GuiGraphicsExtractor g, Identifier id, int x, int y, int size, int tint) { g.blit(RenderPipelines.GUI_TEXTURED, id, x - size / 2, y - size / 2, 0, 0, size, size, size, size, tint); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        int was = picked;
        boolean before = deep;
        picked = at(mouseX, mouseY);
        deep = deep(picked, mouseX, mouseY);
        if ((picked != was || deep != before) && picked >= 0) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), deep ? 1.4F : 1.9F, 0.1F));
        long now = System.nanoTime();
        float step = Math.min(1, (now - last) / 1e6F / 60), open = open(), k = 1 - (1 - open) * (1 - open);
        last = now;
        for (int i = 0; i <= count; i++) grown[i] += ((i == picked ? 1 : 0) - grown[i]) * step;
        int cx = width / 2;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(cx, cy);
        pose.scale(unit * (0.86F + 0.14F * k));
        if (look.art != null) image(g, look.art.withSuffix("/pokoj.png"), 0, 0, 2 * HALF, fade(-1, k));
        // Vybraná voľba sa kreslí posledná, aby jej okraj nikto neprekryl.
        for (int i = 0; i < count; i++) if (i != picked) option(g, i, k);
        if (picked >= 0 && picked < count) option(g, picked, k);
        pose.pushMatrix();
        pose.scale(1 + 0.12F * grown[count]);
        center(g, picked == count);
        pose.popMatrix();
        pose.popMatrix();
        if (open > 0.4F) {
            if (count <= 8) names(g, cx);
            info(g, cx);
        }
    }

    private void option(GuiGraphicsExtractor g, int i, float open) {
        double m = angle(i);
        float on = grown[i];
        int wait = wait(i, i == picked && deep), lasts = lasts(i);
        var pose = g.pose();
        double d = look.mid(i) * (1 + 0.06 * on);
        float x = (float) (Math.cos(m) * d), y = (float) (Math.sin(m) * d);
        if (look.art != null && on > 0.02F) {
            int[] b = box(i);
            int w = b[2] - b[0], h = b[3] - b[1];
            g.blit(RenderPipelines.GUI_TEXTURED, look.art.withSuffix("/" + i + ".png"), b[0], b[1], 0, 0, w, h, w, h, fade(-1, on * open));
            if (rim(i) > 0) g.blit(RenderPipelines.GUI_TEXTURED, look.art.withSuffix("/hlbka_" + i + ".png"), b[0], b[1], 0, 0, w, h, w, h, fade(i == picked && deep ? -1 : 0x70000000 | look.tint & 0xFFFFFF, on * open));
        }
        pose.pushMatrix();
        pose.translate(x, y);
        if (look.art == null) {
            int size = Mth.clamp((int) (Math.PI * 2 * look.mid(i) / count * 0.98), 60, 132);
            image(g, DOT, 0, 0, size, fade(on > 0.5F ? look.tint : 0xE00C1230, open));
            image(g, RING, 0, 0, size, fade(on > 0.5F ? -1 : 0xA0000000 | look.tint & 0xFFFFFF, open));
        }
        pose.scale(zoom() * (1 + 0.22F * on));
        icon(g, i, fade(wait != 0 && lasts == 0 ? 0x50FFFFFF : on > 0.5F || i == selected ? -1 : 0xDCFFFFFF, open));
        pose.popMatrix();
        String t = lasts > 0 ? clock(lasts) : wait < 0 ? days(wait).getString() : wait > 0 ? clock(wait) : "";
        if (t.isEmpty()) return;
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(UNIT);
        Ui.snug(g, font, t, 0, wait != 0 && lasts == 0 ? -4 : 11, 60, lasts > 0 ? look.tint | 0xFF000000 : -1, Ui.BOLD);
        pose.popMatrix();
    }

    /** Mená okolo kolesa, aby sa nemuselo hádať z obrázkov; vybraná voľba má svoje dole veľké. */
    private void names(GuiGraphicsExtractor g, int cx) {
        for (int i = 0; i < count; i++) {
            if (i == picked) continue;
            double m = angle(i), cos = Math.cos(m), d = (look.mid(i) / 0.7 * 1.13 + 18) * unit;
            // Dole stojí názov vybranej moci, spodné meno by sa oň opieralo.
            if (picked >= 0 && Math.sin(m) > 0.95) continue;
            int x = cx + (int) Math.round(cos * d), y = cy + (int) Math.round(Math.sin(m) * d) - 4;
            String t = name(i, false).getString();
            int color = wait(i, false) != 0 && lasts(i) == 0 ? 0xFF7D8298 : 0xFFC4C9DA;
            if (Math.abs(cos) < 0.2) Ui.snug(g, font, t, cx, y, 120, color, Ui.BODY);
            else {
                int room = Math.min(110, cos < 0 ? x - 4 : width - 4 - x), w = Math.min(room, Ui.width(font, t));
                Ui.tight(g, font, t, cos < 0 ? x - w : x, y, room, color, Ui.BODY);
            }
        }
    }

    private void info(GuiGraphicsExtractor g, int cx) {
        int y = Math.round(height * 0.835F), w = Math.min(420, width - 16);
        float big = height >= 300 ? 1.7F : 1.35F;
        if (picked >= 0 && picked < count && rim(picked) > 0) {
            // Meno hlbšej podoby stojí pri oblúku, za ktorý treba potiahnuť.
            double m = angle(picked), d = (rim(picked) * 1.06 + 44) * unit;
            Component t = name(picked, true);
            int tw = Ui.width(font, t.getString(), Ui.BOLD), x = cx + (int) Math.round(Math.cos(m) * d), ty = cy + (int) Math.round(Math.sin(m) * d) - 4;
            Ui.bold(g, font, t, Math.cos(m) < 0 ? x - tw : x, Math.max(2, ty), tw + 4, deep ? -1 : 0xFFB9C0D6);
        }
        String name = name(picked, deep).getString();
        g.pose().pushMatrix();
        g.pose().translate(cx, y);
        g.pose().scale(big);
        Ui.snug(g, font, name, 0, 0, (int) (w / big), -1, Ui.BOLD);
        g.pose().popMatrix();
        y += Math.round(9 * big) + 4;
        if (picked < 0) {
            idle(g, cx, y);
            return;
        }
        Component about = about(picked, deep);
        var lines = font.split(Ui.in(Ui.BODY, about), w);
        for (int i = 0; i < Math.min(2, lines.size()); i++) g.text(font, lines.get(i), cx - font.width(lines.get(i)) / 2, y + i * Ui.LINE, 0xFFD5D8E6, false);
        y += Math.min(2, lines.size()) * Ui.LINE + 2;
        String state = "";
        if (picked < count) {
            int wait = wait(picked, deep), lasts = lasts(picked);
            state = lasts > 0 ? text("lasts", clock(lasts)) : wait < 0 ? days(wait).getString() : wait > 0 ? text("wait", clock(wait)) : "";
        } else if (key != null) state = text("click");
        if (!state.isEmpty()) Ui.snug(g, font, state, cx, y, w, look.tint | 0xFF000000, Ui.BODY);
    }

    /** Hladký krúžok pre znak na obrazovke; obruč sa plní odspodu, kým je moc pripravená ({@code ready} 0 až 1). */
    public static void medal(GuiGraphicsExtractor g, int cx, int cy, int size, float ready, int color) {
        image(g, DOT, cx, cy, size, 0xB8070A18);
        image(g, RING, cx, cy, size, 0x40FFFFFF);
        int h = Math.round(size * Mth.clamp(ready, 0, 1)), y = cy - size / 2 + size - h;
        if (h > 0) g.blit(RenderPipelines.GUI_TEXTURED, RING, cx - size / 2, y, 0, size - h, size, h, size, size, color | 0xFF000000);
    }

    /** Kláves v rámčeku; vráti jeho šírku. */
    public static int cap(GuiGraphicsExtractor g, Font font, String key, int x, int y) {
        int tw = Ui.width(font, key, Ui.BOLD), w = Math.max(11, tw + 6);
        g.fill(x, y, x + w, y + 11, 0xB00A0C18);
        g.fill(x + 1, y, x + w - 1, y + 1, 0xC8FFFFFF);
        g.fill(x + 1, y + 10, x + w - 1, y + 11, 0xC8FFFFFF);
        g.fill(x, y + 1, x + 1, y + 10, 0xC8FFFFFF);
        g.fill(x + w - 1, y + 1, x + w, y + 10, 0xC8FFFFFF);
        Ui.bold(g, font, Component.literal(key), x + (w - tw + 1) / 2, y + 2, tw + 4, -1);
        return w;
    }

    private static String text(String key, Object... args) { return Component.translatable("realms_economy.wheel." + key, args).getString(); }

    /** Do dvoch minút sekundy, potom minúty. */
    private static String clock(int ticks) { return ticks > 2400 ? (ticks + 1199) / 1200 + " min" : (ticks + 19) / 20 + " s"; }

    // ------------------------------------------------------------------ ovládanie

    private void choose(int i, boolean deep) {
        onClose();
        if (i >= 0) done(i, deep);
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
        if (digit >= 0 && digit <= Math.min(9, count) && (digit > 0 || hub())) {
            choose(digit == 0 ? count : digit - 1, false);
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
        int i = at(event.x(), event.y());
        // Kliknutie do stredu platí aj bez pohnutia myšou.
        if (i < 0 && hub() && far(event.x(), event.y()) < CORE) i = count;
        choose(i, deep(i, event.x(), event.y()));
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (key != null && key.matches(event)) {
            choose(picked == count ? -1 : picked, deep);
            return true;
        }
        return super.keyReleased(event);
    }
}
