package sk.realms.economy.client.ui;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import sk.realms.economy.RealmsEconomy;

/**
 * Mapa s domami: posúva sa ťahaním, približuje kolieskom. Domy sú na skutočných miestach nad skutočným terénom, alebo (pri
 * klientoch bez domu vo svete) v nakreslenej štvrti. Keď by sa domčeky prekrývali, spoja sa do jedného s počtom, takže mapa
 * ostane čitateľná aj pri stovkách domov.
 */
public final class TownMap {
    /** {@code state}: 0 platí, 1 škoda, 2 nezaplatené, 3 opravuje sa. */
    public record House(String title, int x, int z, int sx, int sz, int state) { }

    public static final int[] STATE = {0xFF3F8F3A, 0xFFD23A28, 0xFFE0A524, 0xFF3F7FC4};
    private static final int CELL = 10, LOT = 14, STREET = 7, BLOCK_W = LOT * 4 + STREET, BLOCK_H = LOT * 2 + STREET;
    private static final int PAPER = 0xFFDDC996;
    private static final double MIN_ZOOM = 0.12, MAX_ZOOM = 6;

    private final boolean plan;
    private List<House> houses = List.of();
    private final List<int[]> quarters = new ArrayList<>();
    private int filter = -1;
    private int selected = -1;
    private double cx, cz, zoom;
    private boolean fitted;
    private int x0, y0, x1, y1;

    private record Pin(int x, int y, List<Integer> members, int state) { }

    private final List<Pin> pins = new ArrayList<>();
    private int size = 9;

    public TownMap(boolean plan) { this.plan = plan; }

    public void set(List<House> next) {
        houses = next;
        if (selected >= next.size()) selected = -1;
    }

    /** Rozmiestni {@code n} domov do štvrte okolo námestia; vráti rohy ich pozemkov. */
    public List<int[]> lots(int n) {
        quarters.clear();
        List<int[]> blocks = new ArrayList<>();
        for (int bx = -14; bx <= 14; bx++) for (int bz = -14; bz <= 14; bz++) if (bx != 0 || bz != 0) blocks.add(new int[]{bx, bz});
        blocks.sort(java.util.Comparator.comparingDouble(b -> Math.hypot(b[0] * 0.8, b[1])));
        List<int[]> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int[] b = blocks.get(Math.min(blocks.size() - 1, i / 8));
            if (i % 8 == 0) quarters.add(b);
            out.add(new int[]{b[0] * BLOCK_W + i % 8 % 4 * LOT, b[1] * BLOCK_H + i % 8 / 4 * LOT});
        }
        return out;
    }

    public List<House> houses() { return houses; }
    public int selected() { return selected; }
    public void select(int i) { selected = i; }
    public int filter() { return filter; }
    public void filter(int state) { filter = filter == state ? -1 : state; }
    public int count(int state) { return (int) houses.stream().filter(h -> h.state == state).count(); }
    public void refit() { fitted = false; }

    private void fit() {
        fitted = true;
        if (houses.isEmpty()) {
            var p = Minecraft.getInstance().player;
            cx = plan || p == null ? 0 : p.getX();
            cz = plan || p == null ? 0 : p.getZ();
            zoom = 2;
            return;
        }
        double ax = 1e9, bx = -1e9, az = 1e9, bz = -1e9;
        for (House h : houses) {
            ax = Math.min(ax, h.x);
            bx = Math.max(bx, h.x + h.sx);
            az = Math.min(az, h.z);
            bz = Math.max(bz, h.z + h.sz);
        }
        cx = (ax + bx) / 2;
        cz = (az + bz) / 2;
        zoom = Math.max(MIN_ZOOM, Math.min(2.6, Math.min((x1 - x0 - 30) / (bx - ax + 6), (y1 - y0 - 34) / (bz - az + 6))));
    }

    private int px(double x) { return (int) Math.round((x0 + x1) / 2.0 + (x - cx) * zoom); }
    private int py(double z) { return (int) Math.round((y0 + y1) / 2.0 + (z - cz) * zoom); }

    public boolean inside(double mx, double my) { return mx > x0 && mx < x1 && my > y0 && my < y1; }

    public void drag(double dx, double dy) {
        cx -= dx / zoom;
        cz -= dy / zoom;
    }

    public void zoom(double mx, double my, double steps) {
        double before = zoom;
        zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom * Math.pow(1.25, steps)));
        double k = 1 / before - 1 / zoom; // miesto pod myšou ostane pod myšou
        cx += (mx - (x0 + x1) / 2.0) * k;
        cz += (my - (y0 + y1) / 2.0) * k;
    }

    public void zoomCentre(double steps) { zoom((x0 + x1) / 2.0, (y0 + y1) / 2.0, steps); }

    /** Klik na dom ho vyberie, klik na skupinu ju priblíži. */
    public boolean click(double mx, double my) {
        Pin best = null;
        double gap = size * 0.9;
        for (Pin p : pins) {
            double d = Math.hypot(p.x - mx, p.y - size / 2.0 - my);
            if (d < gap) {
                gap = d;
                best = p;
            }
        }
        if (best == null) return false;
        if (best.members.size() > 1 && zoom < MAX_ZOOM * 0.9) {
            cx = best.members.stream().mapToDouble(i -> houses.get(i).x + houses.get(i).sx / 2.0).average().orElse(cx);
            cz = best.members.stream().mapToDouble(i -> houses.get(i).z + houses.get(i).sz / 2.0).average().orElse(cz);
            zoom = Math.min(MAX_ZOOM, zoom * 2.2);
        } else {
            int at = best.members.indexOf(selected);
            selected = best.members.get((at + 1) % best.members.size());
        }
        return true;
    }

    public void draw(GuiGraphicsExtractor g, Font font, int left, int top, int right, int bottom, double mx, double my) {
        x0 = left;
        y0 = top;
        x1 = right;
        y1 = bottom;
        if (!fitted) fit();
        g.fill(x0 - 3, y0 - 3, x1 + 3, y1 + 3, 0xFF3A2414);
        g.fill(x0 - 2, y0 - 2, x1 + 2, y1 + 2, Ui.BRASS);
        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xFF3A2414);
        g.enableScissor(x0, y0, x1, y1);
        g.fill(x0, y0, x1, y1, plan ? 0xFFC9CF98 : PAPER);
        if (plan) quarters(g);
        else {
            for (int x = x0 + 6; x < x1; x += 12) for (int y = y0 + 6 + x / 12 % 2 * 6; y < y1; y += 12) g.fill(x, y, x + 1, y + 1, 0x409A7B45);
            Terrain.draw(g, this);
        }
        collect();
        Pin hot = null;
        for (Pin p : pins) if (Math.hypot(p.x - mx, p.y - size / 2.0 - my) < size * 0.7) hot = p;
        for (Pin p : pins) pin(g, font, p, p == hot);
        if (hot != null) name(g, font, hot);
        else for (Pin p : pins) if (p.members.contains(selected)) name(g, font, p);
        for (int i = 0; i < 6; i++) { // jemné stmavnutie okrajov
            int a = (6 - i) * 7 << 24 | 0x2A1808;
            g.fill(x0 + i, y0 + i, x1 - i, y0 + i + 1, a);
            g.fill(x0 + i, y1 - i - 1, x1 - i, y1 - i, a);
            g.fill(x0 + i, y0 + i + 1, x0 + i + 1, y1 - i - 1, a);
            g.fill(x1 - i - 1, y0 + i + 1, x1 - i, y1 - i - 1, a);
        }
        compass(g, font, x0 + 18, y0 + 20);
        if (!plan) scale(g, font);
        g.disableScissor();
    }

    /** Zoskupí domy, ktoré by sa na obrazovke prekrývali. */
    private void collect() {
        pins.clear();
        size = (int) Math.max(9, Math.min(30, zoom * 10));
        Map<Long, List<Integer>> cells = new LinkedHashMap<>();
        double step = Math.max(CELL, size * 0.8);
        for (int i = 0; i < houses.size(); i++) {
            House h = houses.get(i);
            if (filter >= 0 && h.state != filter) continue;
            long a = (long) Math.floor((h.x + h.sx / 2.0) * zoom / step), b = (long) Math.floor((h.z + h.sz / 2.0) * zoom / step);
            cells.computeIfAbsent(a << 32 ^ b & 0xFFFFFFFFL, k -> new ArrayList<>()).add(i);
        }
        for (List<Integer> m : cells.values()) {
            double x = 0, z = 0;
            int state = 0;
            for (int i : m) {
                House h = houses.get(i);
                x += h.x + h.sx / 2.0;
                z += h.z + h.sz / 2.0;
                if (h.state == 1 || state == 0 || state == 3 && h.state == 2) state = h.state;
            }
            int sx = px(x / m.size()), sy = py(z / m.size());
            if (sx > x0 - 40 && sx < x1 + 40 && sy > y0 - 40 && sy < y1 + 40) pins.add(new Pin(sx, sy + size / 2, m, state));
        }
        pins.sort(java.util.Comparator.comparingInt(Pin::y));
    }

    private void pin(GuiGraphicsExtractor g, Font font, Pin p, boolean hot) {
        House h = houses.get(p.members.getFirst());
        boolean on = p.members.contains(selected);
        if (p.members.size() == 1 && !plan && zoom > 1.4) { // skutočný pôdorys
            int a = px(h.x), b = py(h.z), c = px(h.x + h.sx), d = py(h.z + h.sz);
            g.fill(a - 1, b - 1, c + 1, d + 1, STATE[p.state] & 0xFFFFFF | 0xB0000000);
            g.fill(a, b, c, d, STATE[p.state] & 0xFFFFFF | 0x40000000);
        }
        float k = size / 14F * (p.members.size() > 1 ? 1.25F : 1);
        g.pose().pushMatrix();
        g.pose().translate(p.x, p.y);
        g.pose().scale(k, k);
        int roof = p.state == 1 ? 0xFF3A2C26 : new int[]{0xFF8C3A2E, 0xFF46587A, 0xFF6E4E2A, 0xFF7A3F5C}[Math.floorMod(h.x * 7 + h.z * 3, 4)];
        int edge = on ? 0xFFFFE27A : hot ? 0xFFFFF6DC : 0xFF2A1808;
        g.fill(-8, -1, 9, 1, 0x50000000);
        if (p.members.size() > 1) {
            house(g, -4, -3, roof, edge);
            house(g, 4, -2, 0xFF6E4E2A, edge);
        }
        house(g, 0, 0, roof, edge);
        g.fill(5, -17, 6, -6, 0xFF2A1808);
        g.fill(6, -17, 12, -12, 0xFF2A1808);
        g.fill(6, -16, 11, -13, STATE[p.state]);
        if (p.state == 1) {
            int f = (int) (System.currentTimeMillis() / 160 % 3);
            g.fill(-5, -13 - f, -1, -8, 0xFFE8571E);
            g.fill(-4, -11 - (f + 1) % 3, -2, -8, 0xFFFFC445);
            g.fill(1, -11 - (f + 2) % 3, 4, -7, 0xFFE8571E);
            g.fill(-6 + f, -19 - f, -3 + f, -16 - f, 0x70403A38);
            g.fill(-2 - f, -23 + f, 2 - f, -20 + f, 0x50403A38);
        } else if (p.state == 3) {
            for (int x : new int[]{-8, 7}) g.fill(x, -9, x + 1, 0, 0xFFC49E5C);
            g.fill(-8, -6, 8, -5, 0xFFC49E5C);
        }
        g.pose().popMatrix();
        if (p.members.size() > 1) {
            String n = Integer.toString(p.members.size());
            int w = Ui.width(font, n, Ui.BOLD) + 6, bx = p.x + (int) (4 * k), by = p.y - 6;
            g.fill(bx - 1, by - 1, bx + w + 1, by + 11, 0xFF2A1808);
            g.fill(bx, by, bx + w, by + 10, STATE[p.state]);
            g.text(font, Ui.in(Ui.BOLD, n), bx + 3, by + 1, 0xFFFFFFFF, false);
        }
    }

    /** Domček spredu, 14 px široký, spodok v (x, y). */
    private static void house(GuiGraphicsExtractor g, int x, int y, int roof, int edge) {
        g.fill(x - 6, y - 7, x + 6, y, edge);
        g.fill(x - 5, y - 7, x + 5, y - 1, 0xFFF0E4C6);
        for (int i = 0; i < 6; i++) {
            g.fill(x - 8 + i, y - 7 - i, x + 8 - i, y - 6 - i, edge);
            g.fill(x - 7 + i, y - 7 - i, x + 7 - i, y - 6 - i, i % 2 == 0 ? roof : roof & 0xFFFFFF | 0xE0000000);
        }
        g.fill(x - 1, y - 5, x + 2, y - 1, 0xFF5E3F1F);
        g.fill(x - 4, y - 5, x - 2, y - 3, 0xFF7FB4CC);
        g.fill(x + 3, y - 5, x + 5, y - 3, 0xFF7FB4CC);
    }

    private void name(GuiGraphicsExtractor g, Font font, Pin p) {
        House h = houses.get(p.members.contains(selected) ? selected : p.members.getFirst());
        String s = p.members.size() > 1 ? h.title + " + " + (p.members.size() - 1) : h.title;
        int w = Ui.width(font, s, Ui.BOLD) + 8, x = Math.max(x0 + 2, Math.min(x1 - w - 2, p.x - w / 2)), y = p.y + 3 + 13 > y1 ? p.y - size - 18 : p.y + 3;
        g.fill(x - 1, y - 1, x + w + 1, y + 13, 0xFF2A1808);
        g.fill(x, y, x + w, y + 12, 0xFFFBF2DA);
        g.text(font, Ui.in(Ui.BOLD, s), x + 4, y + 2, Ui.INK, false);
    }

    /** Nakreslená štvrť: ulice, trávniky, stromy a námestie s poisťovňou. */
    private void quarters(GuiGraphicsExtractor g) {
        for (int[] b : quarters) street(g, b[0], b[1]);
        street(g, 0, 0);
        for (int[] b : quarters) lawn(g, b[0], b[1], 0xFFA9BE77);
        lawn(g, 0, 0, 0xFFD9C79A);
        for (int[] b : quarters) {
            for (int i = 0; i < 6; i++) {
                int h = Math.floorMod(b[0] * 31 + b[1] * 17 + i * 53, 97);
                double x = b[0] * BLOCK_W + (i * 9 + h % 7) % (LOT * 4 - 3), z = b[1] * BLOCK_H + (h % 2 == 0 ? LOT - 1 : LOT * 2 - 2);
                int s = (int) Math.max(2, zoom * 3), tx = px(x), ty = py(z);
                g.fill(tx - s / 2 - 1, ty - s, tx + s / 2 + 1, ty, 0xFF4F7038);
                g.fill(tx - s / 2, ty - s - 1, tx + s / 2, ty - s / 2, 0xFF7A9A50);
            }
        }
        // Námestie: budova poisťovne so stĺpmi a dáždnikom na štíte.
        float k = (float) Math.max(0.5, zoom);
        g.pose().pushMatrix();
        g.pose().translate(px(LOT * 2), py(LOT * 2 - 3));
        g.pose().scale(k, k);
        g.fill(-19, -1, 20, 1, 0x50000000);
        g.fill(-18, -15, 18, 0, 0xFF2A1808);
        g.fill(-17, -14, 17, -1, 0xFFF0E9D8);
        for (int x = -15; x <= 12; x += 6) g.fill(x, -14, x + 3, -1, 0xFFCFC4A8);
        g.fill(-3, -8, 3, -1, 0xFF22365C);
        for (int i = 0; i < 7; i++) g.fill(-20 + i * 3, -15 - i, 20 - i * 3, -14 - i, i == 0 ? Ui.BRASS : 0xFF22365C);
        g.fill(-4, -19, 4, -17, 0xFFD23A28);
        g.fill(-1, -20, 1, -15, Ui.BRASS_LIGHT);
        g.pose().popMatrix();
    }

    private void street(GuiGraphicsExtractor g, int bx, int bz) {
        g.fill(px(bx * BLOCK_W - STREET), py(bz * BLOCK_H - STREET), px(bx * BLOCK_W + LOT * 4 + STREET), py(bz * BLOCK_H + LOT * 2 + STREET), 0xFFE2D0A0);
    }

    private void lawn(GuiGraphicsExtractor g, int bx, int bz, int color) {
        g.fill(px(bx * BLOCK_W) - 1, py(bz * BLOCK_H) - 1, px(bx * BLOCK_W + LOT * 4) + 1, py(bz * BLOCK_H + LOT * 2) + 1, 0xFFB49A64);
        g.fill(px(bx * BLOCK_W), py(bz * BLOCK_H), px(bx * BLOCK_W + LOT * 4), py(bz * BLOCK_H + LOT * 2), color);
    }

    private void compass(GuiGraphicsExtractor g, Font font, int x, int y) {
        for (int i = 0; i <= 10; i++) {
            int w = (10 - i) / 3;
            g.fill(x - w, y - i, x + w + 1, y - i + 1, 0xFF9B2C1F);
            g.fill(x - w, y + i, x + w + 1, y + i + 1, 0xFF2A1D10);
            g.fill(x - i, y - w / 2, x - i + 1, y + w / 2 + 1, 0xFF7A5C33);
            g.fill(x + i, y - w / 2, x + i + 1, y + w / 2 + 1, 0xFF7A5C33);
        }
        g.fill(x - 1, y - 1, x + 2, y + 2, Ui.BRASS_LIGHT);
    }

    private void scale(GuiGraphicsExtractor g, Font font) {
        int m = 10;
        while (m * zoom < 34) m *= m % 4 == 0 || m == 10 || m == 100 || m == 1000 ? 2 : 1;
        int w = (int) (m * zoom), x = x0 + 8, y = y1 - 8;
        g.fill(x - 2, y - 13, x + w + 3, y + 4, 0xB0FBF2DA);
        g.fill(x, y, x + w, y + 2, Ui.INK);
        g.fill(x, y - 3, x + 1, y, Ui.INK);
        g.fill(x + w - 1, y - 3, x + w, y, Ui.INK);
        Ui.text(g, font, m + " m", x + 4, y - 11, w, Ui.INK);
    }

    public static void close() { Terrain.close(); }

    /** Terén z načítaných častí sveta (ako mapa Minecraftu, 1 bod = 1 blok). Kreslí sa po kúskoch, aby okno nezaseklo hru. */
    private static final class Terrain {
        private static final int SIZE = 512, PER_FRAME = 20;
        private static final Identifier ID = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "town_map");
        private static DynamicTexture texture;
        private static boolean[] done;
        private static int ox, oz;

        static void draw(GuiGraphicsExtractor g, TownMap m) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) return;
            if (texture == null) {
                texture = new DynamicTexture("realms town map", SIZE, SIZE, true);
                mc.getTextureManager().register(ID, texture);
                done = new boolean[SIZE / 16 * (SIZE / 16)];
                ox = (mc.player.blockPosition().getX() >> 4) - SIZE / 32;
                oz = (mc.player.blockPosition().getZ() >> 4) - SIZE / 32;
            }
            int n = 0;
            for (int i = 0; i < done.length && n < PER_FRAME; i++) {
                if (done[i]) continue;
                int a = i % (SIZE / 16), b = i / (SIZE / 16);
                if (!(mc.level.getChunkSource().getChunk(ox + a, oz + b, ChunkStatus.FULL, false) instanceof LevelChunk chunk)) continue;
                paint(mc.level, chunk, a * 16, b * 16);
                done[i] = true;
                n++;
            }
            if (n > 0) texture.upload();
            g.blit(ID, m.px(ox * 16), m.py(oz * 16), m.px(ox * 16 + SIZE), m.py(oz * 16 + SIZE), 0, 1, 0, 1);
        }

        private static void paint(ClientLevel level, LevelChunk chunk, int px, int py) {
            NativeImage out = texture.getPixels();
            BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
            for (int x = 0; x < 16; x++) {
                int north = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, 0);
                for (int z = 0; z < 16; z++) {
                    int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                    q.set(chunk.getPos().getBlockX(x), y, chunk.getPos().getBlockZ(z));
                    BlockState s = chunk.getBlockState(q);
                    MapColor color = s.getMapColor(level, q);
                    while (color == MapColor.NONE && q.getY() > level.getMinY()) color = chunk.getBlockState(q.move(0, -1, 0)).getMapColor(level, q);
                    MapColor.Brightness light = y > north ? MapColor.Brightness.HIGH : y < north ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
                    if (!s.getFluidState().isEmpty()) light = (x + z) % 5 == 0 ? MapColor.Brightness.HIGH : MapColor.Brightness.NORMAL;
                    north = y;
                    // farby zmiešané s pergamenom, aby domčeky vynikli
                    if (color != MapColor.NONE) out.setPixel(px + x, py + z, ARGB.srgbLerp(0.38F, color.calculateARGBColor(light), PAPER));
                }
            }
        }

        static void close() {
            if (texture == null) return;
            Minecraft.getInstance().getTextureManager().release(ID);
            texture = null;
        }
    }
}
