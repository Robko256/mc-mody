package sk.realms.economy.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * Tlačidlo jednotného rámca REALMS. Tri druhy podľa významu (pravidlo 5 návrhu UI):
 * <ul>
 *   <li>{@link Kind#PRIMARY} mosadzné – hlavná akcia záložky (jedna na záložku), sloveso a suma,</li>
 *   <li>{@link Kind#SECONDARY} bledé – vedľajšia akcia, rýchle sumy, stránkovanie,</li>
 *   <li>{@link Kind#DANGER} červené – nevratná akcia, vždy s potvrdením,</li>
 * </ul>
 * a {@link Kind#TAB} pre záložky v ľavom páse. Text, ktorý sa nezmestí, sa skráti s „…“.
 */
public class UiButton extends Button {
    public enum Kind { PRIMARY, SECONDARY, DANGER, TAB }

    private final Kind kind;
    private boolean selected;

    public UiButton(int x, int y, int w, int h, Component message, Kind kind, OnPress onPress) {
        super(x, y, w, h, message, onPress, DEFAULT_NARRATION);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    /** Záložka: vybraná splýva s obsahom. Ostatné druhy: zvýraznený stav (napr. zvolená farba). */
    public UiButton selected(boolean selected) {
        this.selected = selected;
        return this;
    }

    public boolean isSelected() {
        return selected;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        int x0 = getX();
        int y0 = getY();
        int x1 = x0 + getWidth();
        int y1 = y0 + getHeight();
        boolean hot = active && isHoveredOrFocused();
        int text;
        switch (kind) {
            case PRIMARY -> {
                g.fill(x0, y0, x1, y1, Ui.INK_DARK);
                g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, active ? (hot ? Ui.BRASS_HI : Ui.BRASS) : Ui.DISABLED);
                if (active) {
                    g.fill(x0 + 1, y1 - 2, x1 - 1, y1 - 1, Ui.BRASS_DARK);
                    g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, Ui.BRASS_LIGHT);
                }
                text = active ? Ui.INK_DARK : Ui.INK_DISABLED;
            }
            case DANGER -> {
                g.fill(x0, y0, x1, y1, Ui.INK_DARK);
                g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, active ? (hot ? Ui.RED_HI : Ui.RED) : Ui.DISABLED);
                if (active) g.fill(x0 + 1, y1 - 2, x1 - 1, y1 - 1, Ui.RED_DARK);
                text = active ? 0xFFFFFFFF : Ui.INK_DISABLED;
            }
            case TAB -> {
                g.fill(x0, y0, x1, y1, selected ? Ui.WOOD : Ui.WOOD_SOFT);
                g.fill(x0 + 1, y0 + 1, selected ? x1 : x1 - 1, y1 - 1, selected ? Ui.PAPER : (hot ? Ui.TAB_HI : Ui.TAB));
                text = Ui.INK;
            }
            default -> {
                g.fill(x0, y0, x1, y1, selected ? Ui.INK_DARK : Ui.WOOD_SOFT);
                g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, !active ? Ui.PAPER_DIM : (selected ? Ui.ROW_SELECTED : (hot ? Ui.PAPER_HI : Ui.PAPER)));
                text = active ? Ui.INK : Ui.INK_DISABLED;
            }
        }
        Font font = Minecraft.getInstance().font;
        String label = Ui.fit(font, getMessage().getString(), getWidth() - (kind == Kind.TAB ? 5 : 6));
        int tx = kind == Kind.TAB ? x0 + 4 : x0 + (getWidth() - font.width(label)) / 2;
        g.text(font, label, tx, y0 + (getHeight() - 8) / 2, text, false);
    }
}
