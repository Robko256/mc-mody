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

    /** Stužka: farba podľa poradia sekcie. */
    private int ribbonColor = Ui.RIBBON[0];

    /** Vzhľad miesta – určuje tvar záložky. */
    private Skin skin = Skin.BOOK;

    public UiButton skin(Skin skin) {
        this.skin = skin;
        return this;
    }

    /** Obrázok pred názvom záložky (12×12 bodov). */
    private net.minecraft.resources.@org.jspecify.annotations.Nullable Identifier icon;

    public UiButton icon(net.minecraft.resources.@org.jspecify.annotations.Nullable Identifier icon) {
        this.icon = icon;
        return this;
    }

    public UiButton ribbon(int color) {
        this.ribbonColor = color;
        return this;
    }

    /** Skosenie ako v Minecrafte: svetlý ľavý horný okraj, tmavý pravý dolný. */
    private static void bevel(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int face, int light, int dark, int edge) {
        g.fill(x0 + 1, y0, x1 - 1, y1, edge);
        g.fill(x0, y0 + 1, x1, y1 - 1, edge);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, face);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, light);
        g.fill(x0 + 1, y0 + 1, x0 + 2, y1 - 1, light);
        g.fill(x0 + 1, y1 - 2, x1 - 1, y1 - 1, dark);
        g.fill(x1 - 2, y0 + 1, x1 - 1, y1 - 1, dark);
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
            skin.tab(g, font, x0, y0, x1, y1, selected, hot, ribbonColor, getMessage().getString());
            if (icon != null) g.blit(icon, x0 + 3, y0 + (selected ? -1 : 2), x0 + 15, y0 + (selected ? 11 : 14), 0, 1, 0, 1);
            return;
        }
        int text;
        if (skin.dark()) {
            if (skin == Skin.ELITE) {
                // Tmavý vzhľad (Elita): hlavné tlačidlo je brúsený kryštál v striebre, vedľajšie lakované, vybrané má ružovú linku.
                boolean main = kind == Kind.PRIMARY, danger = kind == Kind.DANGER;
                int edge = !active ? 0xFF3A3248 : main || selected ? 0xFFDCD3E8 : hot ? 0xFFB9A9D0 : 0xFF75698A;
                int up = !active ? 0xFF1E1728 : main ? (hot ? 0xFFA972FF : 0xFF8A45F5) : danger ? 0xFF9A1450 : selected ? 0xFF5A2A96 : hot ? 0xFF43306A : 0xFF302144;
                int down = !active ? 0xFF150F1E : main ? (hot ? 0xFF5A1FD0 : 0xFF3F128C) : danger ? 0xFF4A0828 : selected ? 0xFF2C1250 : 0xFF1A1126;
                g.fill(x0 + 2, y0, x1 - 2, y1, edge);
                g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, edge);
                g.fill(x0, y0 + 2, x1, y1 - 2, edge);
                g.fillGradient(x0 + 1, y0 + 2, x1 - 1, y1 - 2, up, down);
                g.fill(x0 + 2, y0 + 1, x1 - 2, y0 + 2, active ? 0x70FFFFFF : 0x14FFFFFF);
                if (active && main) {
                    g.fill(x0 + 2, y0 + 2, x1 - 2, y0 + getHeight() / 2, 0x20FFFFFF);
                    Skin.diamond(g, x0 + 8, y0 + getHeight() / 2, 2, 0xFFFF4FB8, 0xFFFFC0E6);
                    Skin.diamond(g, x1 - 9, y0 + getHeight() / 2, 2, 0xFFFF4FB8, 0xFFFFC0E6);
                }
                if (selected && active) g.fill(x0 + 2, y1 - 3, x1 - 2, y1 - 1, 0xFFFF4FB8);
            } else {
                // Tmavý vzhľad (Nekromant): hlavné tlačidlo vo farbe miesta, vedľajšie tmavé, vybrané má svetlú linku.
                int face = !active ? skin.tone(0, 0xFF1C181D, 0xFF181C1F)
                        : kind == Kind.PRIMARY ? hot ? skin.tone(0, 0xFFC2283F, 0xFF169E95) : skin.tone(0, 0xFF9C1A30, 0xFF0F7A74)
                        : kind == Kind.DANGER ? skin == Skin.OATH || skin == Skin.MIND ? hot ? 0xFFA62E20 : 0xFF7E2118 : hot ? 0xFF9A1450 : 0xFF7A0A3E
                        : selected ? skin.tone(0, 0xFF5A1A27, 0xFF114A4A) : hot ? skin.tone(0, 0xFF423843, 0xFF36424A) : skin.tone(0, 0xFF2E272F, 0xFF262E34);
                bevel(g, x0, y0, x1, y1, face, active ? 0x40FFFFFF : 0x10FFFFFF, 0x50000000, selected || kind == Kind.PRIMARY ? skin.tone(0, 0xFFD9CFBB, 0xFFD9CFBB) : skin.tone(0, 0xFF5A5460, 0xFF5A5460));
                if (selected && active) g.fill(x0 + 1, y1 - (getHeight() < 14 ? 2 : 3), x1 - 1, y1 - 1, skin.tone(0, 0xFFFF4A62, 0xFF35E6D5));
            }
            text = !active ? skin.inkOff() : kind == Kind.PRIMARY ? 0xFFFFFFFF : skin.ink();
            String label = Ui.fit(font, getMessage().getString(), getWidth() - 6, Ui.BOLD);
            g.text(font, Ui.in(Ui.BOLD, label), x0 + (getWidth() - Ui.width(font, label, Ui.BOLD)) / 2, y0 + (getHeight() - 9) / 2, text, false);
            return;
        }
        switch (kind) {
            case PRIMARY -> {
                if (active) bevel(g, x0, y0, x1, y1, hot ? Ui.STAMP_HI : Ui.STAMP, 0x60FFFFFF, Ui.STAMP_DARK, Ui.INK_DARK);
                else bevel(g, x0, y0, x1, y1, Ui.DISABLED, 0x40FFFFFF, 0x30000000, Ui.CARD_EDGE);
                text = active ? 0xFFFBEED2 : Ui.INK_DISABLED;
            }
            case DANGER -> {
                if (active) bevel(g, x0, y0, x1, y1, hot ? 0xFF3A2A1A : Ui.INK, 0x40FFFFFF, 0xFF000000, Ui.INK_DARK);
                else bevel(g, x0, y0, x1, y1, Ui.DISABLED, 0x40FFFFFF, 0x30000000, Ui.CARD_EDGE);
                text = active ? Ui.RED_CHIP : Ui.INK_DISABLED;
            }
            default -> {
                int face = !active ? Ui.PAPER_DIM : (selected ? Ui.ROW_SELECTED : (hot ? Ui.PAPER_HI : 0xFFE9D6AA));
                bevel(g, x0, y0, x1, y1, face, 0xFFFFF6DC, 0xFFB39563, selected ? Ui.STAMP : Ui.WOOD_SOFT);
                if (selected && active) g.fill(x0 + 1, y1 - 3, x1 - 1, y1 - 1, Ui.STAMP);
                text = active ? (selected ? Ui.STAMP_DARK : Ui.INK) : Ui.INK_DISABLED;
            }
        }
        String label = Ui.fit(font, getMessage().getString(), getWidth() - 6, Ui.BOLD);
        int tx = x0 + (getWidth() - Ui.width(font, label, Ui.BOLD)) / 2;
        g.text(font, Ui.in(Ui.BOLD, label), tx, y0 + (getHeight() - 9) / 2, text, false);
    }
}
