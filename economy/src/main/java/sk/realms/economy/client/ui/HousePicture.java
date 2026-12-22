package sk.realms.economy.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import sk.realms.economy.net.FinanceSnapshot.Sketch;

/** Nákres skutočnej stavby spredu z textúr jej blokov: na oblohe a tráve, so zničenými miestami. */
public final class HousePicture {
    private HousePicture() {
    }

    /** Vyplní obdĺžnik oblohou a zemou a dom postaví do stredu v najväčšej veľkosti, ktorá sa zmestí. */
    public static void draw(GuiGraphicsExtractor g, Sketch s, int x0, int y0, int x1, int y1) {
        g.fill(x0, y0, x1, y1, Ui.INK_SOFT);
        g.fillGradient(x0 + 1, y0 + 1, x1 - 1, y1 - 1, 0xFF9CC3DE, 0xFFE9EEDC);
        int ground = y1 - 6;
        for (int i = 0; i < 3; i++) { // obláčiky
            int cx = x0 + 8 + i * (x1 - x0) * 2 / 5, cy = y0 + 5 + i * 5 % 9;
            if (cx + 16 < x1 - 2) {
                g.fill(cx, cy + 2, cx + 16, cy + 5, 0xB0FFFFFF);
                g.fill(cx + 4, cy, cx + 12, cy + 2, 0xB0FFFFFF);
            }
        }
        g.fill(x0 + 1, ground, x1 - 1, y1 - 1, 0xFF7D9B4E);
        g.fill(x0 + 1, ground, x1 - 1, ground + 1, 0xFF9ABB62);
        if (s == null || s.w() <= 0) return;
        int c = Math.max(1, Math.min((x1 - x0 - 6) / s.w(), (ground - y0 - 3) / s.h()));
        int left = (x0 + x1 - c * s.w()) / 2, top = ground - c * s.h();
        TextureAtlasSprite[] sprites = s.blocks().stream().map(HousePicture::sprite).toArray(TextureAtlasSprite[]::new);
        g.enableScissor(x0 + 1, y0 + 1, x1 - 1, y1 - 1);
        for (int i = 0; i < s.cells().length(); i++) {
            int x = left + i % s.w() * c, y = top + i / s.w() * c;
            boolean gone = s.marks().charAt(i) == 'x';
            if (s.cells().charAt(i) != ' ') {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, sprites[s.cells().charAt(i) - '!'], x, y, c, c, gone ? 0xFF4A3530 : 0xFFFFFFFF);
            }
            if (gone) {
                g.fill(x, y, x + c, y + c, 0x90A01C10);
                if (c >= 4) g.fill(x + c / 2, y + c / 4, x + c / 2 + 1, y + c - c / 4, 0xFFFFB24A);
            } else if (s.marks().charAt(i) == 'o') {
                g.fill(x, y, x + c, y + c, 0x502FB24A);
            }
        }
        g.disableScissor();
    }

    private static TextureAtlasSprite sprite(String id) {
        boolean upper = id.endsWith("^");
        BlockState state = BuiltInRegistries.BLOCK.getValue(Identifier.parse(upper ? id.substring(0, id.length() - 1) : id)).defaultBlockState();
        if (upper && state.hasProperty(DoorBlock.HALF)) state = state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
        return Minecraft.getInstance().getModelManager().getBlockStateModelSet().getParticleMaterial(state).sprite();
    }
}
