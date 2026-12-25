package sk.realms.economy.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * Tlačidlo jednotného rámca REALMS. Druhy podľa významu:
 * <ul>
 *   <li>{@link Kind#PRIMARY} biele – hlavná akcia záložky (jedna na záložku), sloveso a suma,</li>
 *   <li>{@link Kind#SECONDARY} priesvitné – vedľajšia akcia, rýchle sumy, stránkovanie; vybrané je podčiarknuté farbou miesta,</li>
 *   <li>{@link Kind#DANGER} červené – nevratná akcia, vždy s potvrdením,</li>
 *   <li>{@link Kind#CHOSEN} práve zvolená možnosť z viacerých vedľa seba (biele ostáva len pre hlavnú akciu).</li>
 * </ul>
 * a {@link Kind#TAB} pre záložky hore. Text, ktorý sa nezmestí, sa skráti s „…“.
 */
public class UiButton extends Button {
    public enum Kind { PRIMARY, SECONDARY, CHOSEN, DANGER, TAB }

    private final Kind kind;
    private boolean selected;

    public UiButton(int x, int y, int w, int h, Component message, Kind kind, OnPress onPress) {
        super(x, y, w, h, message, onPress, DEFAULT_NARRATION);
        this.kind = kind;
        this.selected = kind == Kind.CHOSEN;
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

    /** Miesto určuje farbu podčiarknutia. */
    private Skin skin = Skin.BOOK;

    public UiButton skin(Skin skin) {
        this.skin = skin;
        return this;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        int x0 = getX();
        int y0 = getY();
        int x1 = x0 + getWidth();
        int y1 = y0 + getHeight();
        boolean hot = active && isHoveredOrFocused();
        Font font = Minecraft.getInstance().font;
        if (kind == Kind.TAB) {
            skin.tab(g, font, x0, y0, x1, y1, selected, hot, getMessage().getString());
            return;
        }
        boolean main = kind == Kind.PRIMARY && active, danger = kind == Kind.DANGER;
        g.fill(x0, y0, x1, y1, main ? hot ? 0xFFFFFFFF : 0xFFE9E9E5 : !active ? 0x0CFFFFFF : danger ? hot ? 0x50F08A8A : 0x26F08A8A : hot ? 0x3CFFFFFF : selected ? Ui.LIT : 0x1CFFFFFF);
        if (selected) g.fill(x0, y1 - 2, x1, y1, skin.accent());
        int text = !active ? Ui.INK_DISABLED : main ? Ui.OUTLINE : danger ? Ui.RED : Ui.INK;
        String label = Ui.fit(font, getMessage().getString(), getWidth() - 6, Ui.BOLD);
        g.text(font, Ui.in(Ui.BOLD, label), x0 + (getWidth() - Ui.width(font, label, Ui.BOLD)) / 2, y0 + (getHeight() - 9) / 2, text, false);
    }
}
