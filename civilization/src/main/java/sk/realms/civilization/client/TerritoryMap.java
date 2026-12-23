package sk.realms.civilization.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import sk.realms.civilization.RealmsCivilization;

/** Mapa územia osady: jeden bod textúry je jeden blok. Terén sa prekreslí pri otvorení a potom raz za pár sekúnd. */
final class TerritoryMap {
    static final int VIEW = 160;
    private static final Identifier ID = Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "dynamic/territory");
    private static final int PAPER = 0xFFDDC996;

    private DynamicTexture texture;
    private int size, minX, minZ, x, y;
    private long painted = -1;

    /** Určí výrez: stred a polomer územia, ľavý horný roh v okne. */
    void place(BlockPos center, int radius, int x, int y) {
        this.x = x;
        this.y = y;
        int now = radius * 2 + 1;
        if (now != size || minX != center.getX() - radius || minZ != center.getZ() - radius) painted = -1;
        size = now;
        minX = center.getX() - radius;
        minZ = center.getZ() - radius;
    }

    int px(int blockX) { return x + (blockX - minX) * VIEW / size; }
    int py(int blockZ) { return y + (blockZ - minZ) * VIEW / size; }
    int blockX(double mx) { return minX + Math.max(0, Math.min(size - 1, (int) ((mx - x) * size / VIEW))); }
    int blockZ(double my) { return minZ + Math.max(0, Math.min(size - 1, (int) ((my - y) * size / VIEW))); }
    boolean inside(double mx, double my) { return mx >= x && mx < x + VIEW && my >= y && my < y + VIEW; }

    void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        if (painted < 0 || level.getGameTime() - painted > 100) {
            if (texture == null || texture.getPixels().getWidth() != size) {
                texture = new DynamicTexture("realms territory", size, size, true);
                mc.getTextureManager().register(ID, texture);
            }
            paint(level, texture.getPixels());
            texture.upload();
            painted = level.getGameTime();
        }
        g.blit(ID, x, y, x + VIEW, y + VIEW, 0, 1, 0, 1);
    }

    private void paint(ClientLevel level, NativeImage out) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = 0; dx < size; dx++) {
            int north = Integer.MIN_VALUE;
            for (int dz = 0; dz < size; dz++) {
                int bx = minX + dx, bz = minZ + dz;
                LevelChunk chunk = level.getChunkSource().getChunkNow(bx >> 4, bz >> 4);
                if (chunk == null) {
                    out.setPixel(dx, dz, PAPER);
                    continue;
                }
                int h = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, bx & 15, bz & 15);
                BlockState s = chunk.getBlockState(p.set(bx, h, bz));
                MapColor color = s.getMapColor(level, p);
                while (color == MapColor.NONE && p.getY() > level.getMinY()) color = chunk.getBlockState(p.move(0, -1, 0)).getMapColor(level, p);
                MapColor.Brightness light = north == Integer.MIN_VALUE || h == north ? MapColor.Brightness.NORMAL : h > north ? MapColor.Brightness.HIGH : MapColor.Brightness.LOW;
                north = h;
                out.setPixel(dx, dz, color == MapColor.NONE ? PAPER : ARGB.srgbLerp(0.25F, color.calculateARGBColor(light), PAPER));
            }
        }
    }

    void close() {
        if (texture != null) Minecraft.getInstance().getTextureManager().release(ID);
        texture = null;
        painted = -1;
    }
}
