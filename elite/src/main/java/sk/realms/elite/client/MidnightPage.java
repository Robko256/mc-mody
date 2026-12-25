package sk.realms.elite.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.PaperScreen;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.power.PressBook;
import sk.realms.economy.world.PowerText;
import sk.realms.elite.core.Order;
import sk.realms.elite.net.PressPage;

/** Tajná strana v novinách Elity: čím je číslo napísané, koľko mesta číta a čo sa stane zajtra. Bez údajov zo servera neexistuje. */
public final class MidnightPage implements PaperScreen.Secret {
    static final MidnightPage PAGE = new MidnightPage();
    private static final int PW = Ui.PAGE_W, VIOLET = 0xFFB294FF, PINK = 0xFFFF8AD0;
    private static @Nullable PressPage page;
    /** Riadky iných modov (napr. kult) pod zajtrajšími správami. */
    private static List<Component> extra = List.of();

    private MidnightPage() {
    }

    static void set(@Nullable PressPage p, List<Component> lines) {
        page = p;
        extra = lines;
    }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.press." + key, args); }

    @Override
    public boolean open(PressBook.Issue issue) {
        PressPage p = page;
        return p != null && p.open && issue.paper.equals(p.company);
    }

    @Override
    public Component title() { return tr("page"); }

    @Override
    public void draw(GuiGraphicsExtractor g, PressBook.Issue issue) {
        PressPage p = page;
        if (p == null) return;
        Font font = Minecraft.getInstance().font;
        // Hmyz, ktorým je číslo napísané.
        if (p.inked >= 0) EliteScreen.pic(g, EliteScreen.INKS[p.inked], Ui.LX0 + 56, Ui.TOP, 64, 64);
        int y = Ui.TOP + 73;
        Ui.label(g, font, tr("page.issue", p.no), Ui.LX0, y, PW, Ui.INK_SOFT);
        Ui.title(g, font, tr("ink." + p.inked), Ui.LX0, y + 11, PW, p.inked < 0 ? Ui.INK : p.inked < 2 ? VIOLET : PINK);
        y += 28 + Ui.wrap(g, font, p.inked < 0 ? tr("page.plain") : tr("page.felt", p.people), Ui.LX0, y + 28, PW, Ui.INK, 2) + 6;
        Ui.text(g, font, tr("page.readers"), Ui.LX0, y, 120, Ui.INK);
        Ui.boldRight(g, font, p.reach + " %", Ui.LX1, y, VIOLET);
        Ui.bar(g, Ui.LX0, y + 11, PW, 7, p.reach / 100.0, VIOLET);
        Ui.text(g, font, tr("page.others"), Ui.LX0, y + 24, 120, Ui.INK_SOFT);
        Ui.boldRight(g, font, p.rivals + " %", Ui.LX1, y + 24, Ui.INK_SOFT);

        Ui.label(g, font, tr("page.tomorrow"), Ui.RX0, Ui.TOP + 2, PW, Ui.INK_SOFT);
        int ry = Ui.TOP + 14;
        for (PressBook.Story s : p.tomorrow) {
            if (ry > (extra.isEmpty() ? 140 : 90)) break;
            Ui.bold(g, font, PowerText.story(s, "title"), Ui.RX0, ry, PW, VIOLET);
            ry += 12 + Ui.wrap(g, font, PowerText.story(s, "body"), Ui.RX0, ry + 12, PW, Ui.INK, 4) + 6;
        }
        if (p.tomorrow.isEmpty()) ry += Ui.wrap(g, font, tr("page.quiet"), Ui.RX0, ry, PW, Ui.INK_SOFT, 3) + 6;
        if (!extra.isEmpty()) {
            Ui.rule(g, Ui.RX0, Ui.RX1, ry);
            ry += 6;
            for (Component line : extra) if (ry < 160) ry += Ui.wrap(g, font, line, Ui.RX0, ry, PW, Ui.INK, 2) + 4;
        }
        Ui.rule(g, Ui.RX0, Ui.RX1, 176);
        Ui.label(g, font, tr("page.next"), Ui.RX0, 181, PW, Ui.INK_SOFT);
        Ui.bold(g, font, tr("ink." + p.ink), Ui.RX0, 193, PW, p.ink < 0 ? Ui.INK : p.ink < 2 ? VIOLET : PINK);
        Ui.wrap(g, font, tr("page.only"), Ui.RX0, 207, PW, Ui.INK_SOFT, 1);
    }
}
