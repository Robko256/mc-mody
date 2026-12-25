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
    private static final int PW = Ui.PAGE_W, NIGHT = 0xFF1A1030, VIOLET = 0xFF5C1FC4, PINK = 0xFFC2187E;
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
        // Nočné okno s hmyzom, ktorým je číslo napísané.
        g.fill(Ui.LX0, Ui.TOP, Ui.LX1, Ui.TOP + 66, 0xFF75698A);
        g.fillGradient(Ui.LX0 + 1, Ui.TOP + 1, Ui.LX1 - 1, Ui.TOP + 65, NIGHT, p.inked < 0 ? 0xFF2B2440 : p.inked < 2 ? 0xFF3F128C : 0xFF7A1258);
        for (int i = 0; i < 26; i++) g.fill(Ui.LX0 + 5 + i * 47 % 164, Ui.TOP + 4 + i * 29 % 56, Ui.LX0 + 6 + i * 47 % 164, Ui.TOP + 5 + i * 29 % 56, 0xFFCDB4F5);
        if (p.inked >= 0) EliteScreen.pic(g, EliteScreen.INKS[p.inked], Ui.LX0 + 60, Ui.TOP + 5, 56, 56);
        int y = Ui.TOP + 73;
        Ui.label(g, font, tr("page.issue", p.no), Ui.LX0, y, PW, Ui.INK_SOFT);
        Ui.title(g, font, tr("ink." + p.inked), Ui.LX0, y + 11, PW, p.inked < 0 ? Ui.INK : p.inked < 2 ? VIOLET : PINK);
        y += 28 + Ui.wrap(g, font, p.inked < 0 ? tr("page.plain") : tr("page.felt", p.people), Ui.LX0, y + 28, PW, Ui.INK, 2) + 6;
        Ui.text(g, font, tr("page.readers"), Ui.LX0, y, 120, Ui.INK);
        Ui.boldRight(g, font, p.reach + " %", Ui.LX1, y, VIOLET);
        Ui.bar(g, Ui.LX0, y + 11, PW, 7, p.reach / 100.0, VIOLET);
        Ui.text(g, font, tr("page.others"), Ui.LX0, y + 24, 120, Ui.INK_SOFT);
        Ui.boldRight(g, font, p.rivals + " %", Ui.LX1, y + 24, Ui.INK_SOFT);

        Ui.label(g, font, tr("page.tomorrow"), Ui.RX0, Ui.RTOP, PW, Ui.INK_SOFT);
        int ry = Ui.RTOP + 12;
        for (PressBook.Story s : p.tomorrow) {
            if (ry > (extra.isEmpty() ? 160 : 70)) break;
            Ui.bold(g, font, PowerText.story(s, "title"), Ui.RX0, ry, PW, VIOLET);
            ry += 12 + Ui.wrap(g, font, PowerText.story(s, "body"), Ui.RX0, ry + 12, PW, Ui.INK, 4) + 6;
        }
        if (p.tomorrow.isEmpty()) ry += Ui.wrap(g, font, tr("page.quiet"), Ui.RX0, ry, PW, Ui.INK_SOFT, 3) + 6;
        if (!extra.isEmpty()) {
            Ui.rule(g, Ui.RX0, Ui.RX1, ry);
            ry += 6;
            for (Component line : extra) if (ry < 165) ry += Ui.wrap(g, font, line, Ui.RX0, ry, PW, Ui.INK, 2) + 4;
        }
        Ui.rule(g, Ui.RX0, Ui.RX1, 176);
        Ui.label(g, font, tr("page.next"), Ui.RX0, 181, PW, Ui.INK_SOFT);
        Ui.bold(g, font, tr("ink." + p.ink), Ui.RX0, 193, PW, p.ink < 0 ? Ui.INK : p.ink < 2 ? VIOLET : PINK);
        Ui.wrap(g, font, tr("page.only"), Ui.RX0, 207, PW, Ui.INK_SOFT, 1);
    }
}
