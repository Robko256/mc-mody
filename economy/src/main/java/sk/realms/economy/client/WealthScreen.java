package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.menu.CommerceMenu;
import sk.realms.economy.net.CommerceSnapshot.View;
import sk.realms.economy.net.CommerceSnapshot.Wealth;
import sk.realms.economy.power.StandingBook;
import sk.realms.economy.power.Valuation.Firm;
import sk.realms.economy.power.Valuation.Item;
import sk.realms.economy.world.PowerText;

/** Majetok hráča: hore súčet a jeho vývoj, vľavo z čoho sa skladá, vpravo firmy s cenou; klik na firmu ukáže, ako cena vznikla. */
public class WealthScreen extends WideScreen {
    private static final int GOLD = 0xFFFFCB5C, PINK = 0xFFFF8A80, GAP = 4, HEAD = 56;
    private static final String[] PARTS = {"cash", "firms", "shares", "funds", "goods", "debt"};
    private static final String[] ICONS = {"coins", "house", "stats", "loan", "crate", "scales"};
    private static final int[] TONES = {0xFFE9E4D6, GOLD, 0xFF8FB4FF, 0xFFC79BFF, 0xFFE0955A, PINK};
    private int part = StandingBook.FIRMS, first;
    private @Nullable String on;

    public WealthScreen(CommerceMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "wealth"); }

    @Override protected int wide() { return 600; }
    @Override protected Skin skin() { return Skin.BANK; }
    @Override protected void wide(View v) { }

    /** Vyberie zložku majetku (aj pre snímky). */
    public void part(int i) {
        part = i;
        first = 0;
        on = null;
    }

    /** Ukáže výpočet ceny firmy (aj pre snímky). */
    public void choose(int i) {
        part(StandingBook.FIRMS);
        List<Firm> all = view().wealth.sheet.firms;
        if (i < all.size()) on = all.get(i).id();
    }

    private List<Item> items(Wealth w) { return w.sheet.items.stream().filter(i -> i.part() == part).toList(); }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (loaded() && dy != 0 && view().wealth != null) first = Math.max(0, first - (int) Math.signum(dy));
        return super.mouseScrolled(x, y, dx, dy);
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        Wealth w = v.wealth;
        if (w == null) return;
        header(g, tr("title").getString(), (w.place > 0 ? tr("place", w.place) : tr("under")).getString(), "", GOLD);
        head(g, w);
        int y = top + HEAD + GAP, left = (x1 - x0) * 38 / 100, x = x0 + left + 2 * GAP;
        parts(g, w, y, left);
        Firm f = on == null ? null : w.sheet.firms.stream().filter(k -> k.id().equals(on)).findFirst().orElse(null);
        if (f != null) detail(g, w, f, x, y);
        else if (part == StandingBook.FIRMS) firms(g, w, x, y);
        else items(g, w, x, y);
    }

    /** Celý majetok veľkým číslom a jeho vývoj za posledný mesiac. */
    private void head(GuiGraphicsExtractor g, Wealth w) {
        long all = w.sheet.parts.total();
        String s = money(Math.round(all * grown(0, 900)));
        int mid = x0 + (x1 - x0) * 52 / 100;
        float k = Math.min(1.9F, (mid - x0 - 10) / (float) Math.max(1, Ui.width(font, money(all), Ui.BIG)));
        g.pose().pushMatrix();
        g.pose().translate(x0, top + 6);
        g.pose().scale(k, k);
        Ui.big(g, font, s, 0, 0, 1000, all < 0 ? PINK : Ui.INK);
        g.pose().popMatrix();
        int n = w.history.size();
        // Dnes a pred týždňom; prvý týždeň sa porovnáva s najstarším známym dňom.
        long was = w.history.get(Math.max(0, n - 8)), change = all - was;
        Ui.text(g, font, n < 2 ? tr("fresh") : tr("week", signed(change)), x0, top + 36, mid - x0 - 8, n < 2 ? Ui.INK_SOFT : change < 0 ? PINK : GOLD);
        if (n > 1) Ui.lineChart(g, w.history, mid, top + 2, x1, top + HEAD - 8, GOLD, false);
        else Ui.wrap(g, font, tr("chart"), mid, top + 14, x1 - mid, Ui.INK_SOFT, 3);
    }

    private void parts(GuiGraphicsExtractor g, Wealth w, int y, int width) {
        int n = PARTS.length, h = Math.min(32, (bottom - y - (n - 1) * 3) / n);
        long max = 1;
        for (int i = 0; i < n; i++) max = Math.max(max, Math.abs(w.sheet.parts.part(i)));
        for (int i = 0; i < n; i++) {
            int at = i, ry = y + i * (h + 3);
            long value = w.sheet.parts.part(i);
            boolean mine = part == i, hot = zone(x0, ry, width, h, loud(() -> part(at)));
            g.fill(x0, ry, x0 + width, ry + h, mine || hot ? HOT : CARD);
            if (mine) g.fill(x0, ry, x0 + 2, ry + h, skin().accent());
            int k = Math.min(16, h - 6), line = ry + h - 5, ty = ry + (h - 13) / 2;
            pic(g, HubPages.icon(ICONS[i]), x0 + 8, ry + (h - k) / 2, k, k);
            String s = money(value);
            int tx = x0 + 32, right = x0 + width - 8;
            Ui.boldRight(g, font, s, right, ty, value == 0 ? Ui.INK_DISABLED : value < 0 ? PINK : Ui.INK);
            Ui.tight(g, font, Component.translatable("realms_economy.standing.part." + PARTS[i]).getString(), tx, ty, right - tx - Ui.width(font, s, Ui.BOLD) - 6, value == 0 ? Ui.INK_DISABLED : Ui.INK, Ui.BODY);
            g.fill(tx, line, right, line + 2, 0x20FFFFFF);
            if (value != 0) g.fill(tx, line, tx + Math.max(2, (int) ((right - tx) * (Math.abs(value) / (double) max) * grown(150 + i * 70, 700))), line + 2, TONES[i]);
        }
    }

    private void firms(GuiGraphicsExtractor g, Wealth w, int x, int y) {
        List<Firm> all = w.sheet.firms;
        if (all.isEmpty()) {
            Ui.wrap(g, font, tr("no_firm"), x, y + 4, x1 - x, Ui.INK_SOFT, 5);
            return;
        }
        int h = Math.min(44, Math.max(30, (bottom - y - 3 * GAP) / 4)), rows = Math.max(1, (bottom - y + GAP) / (h + GAP)), pw = h * 3 / 2;
        first = Math.max(0, Math.min(first, all.size() - rows));
        for (int i = 0; i < Math.min(rows, all.size()); i++) {
            Firm f = all.get(first + i);
            int ry = y + i * (h + GAP), sx = x + (int) ((1 - grown(i * 70, 420)) * 30);
            boolean hot = zone(x, ry, x1 - x, h, loud(() -> on = f.id()));
            g.fill(sx, ry, x1, ry + h, hot ? HOT : CARD);
            pic(g, house(f), sx, ry, pw, h);
            String s = money(f.value());
            int right = x1 - 9, tx = sx + pw + 9, mid = ry + h / 2;
            Ui.boldRight(g, font, s, right, mid - 4, f.value() < 0 ? PINK : GOLD);
            int room = right - Ui.width(font, s, Ui.BOLD) - 8 - tx;
            Ui.tight(g, font, name(f), tx, mid - 11, room, Ui.INK, Ui.BOLD);
            Ui.tight(g, font, (f.share() >= 0 ? tr("listed", percent(f.share() * 10L)) : tr("earns", signed(f.profit()))).getString(), tx, mid + 2, room, f.profit() < 0 ? PINK : Ui.INK_SOFT, Ui.BODY);
        }
        rail(g, all.size(), rows, y, h);
    }

    private void items(GuiGraphicsExtractor g, Wealth w, int x, int y) {
        List<Item> all = items(w);
        if (all.isEmpty()) {
            Ui.wrap(g, font, tr("none." + PARTS[part]), x, y + 4, x1 - x, Ui.INK_SOFT, 5);
            return;
        }
        int h = 22, rows = Math.max(1, (bottom - y + 3) / (h + 3));
        first = Math.max(0, Math.min(first, all.size() - rows));
        for (int i = 0; i < Math.min(rows, all.size()); i++) {
            Item it = all.get(first + i);
            int ry = y + i * (h + 3), tx = x + 9;
            g.fill(x, ry, x1, ry + h, CARD);
            if (it.word().startsWith("i:")) {
                ware(g, it.word().substring(2), x + 5, ry + 3, 16);
                tx += 18;
            }
            String s = money(part == StandingBook.DEBT ? -it.value() : it.value());
            Ui.boldRight(g, font, s, x1 - 9, ry + 7, part == StandingBook.DEBT ? PINK : Ui.INK);
            String name = PowerText.word(it.word()).getString();
            Ui.tight(g, font, it.count() > 0 ? tr("count", name, number(it.count())).getString() : name, tx, ry + 7, x1 - 17 - tx - Ui.width(font, s, Ui.BOLD), Ui.INK, Ui.BODY);
        }
        rail(g, all.size(), rows, y, h - 1);
    }

    private static String number(long n) { return String.format(java.util.Locale.ROOT, "%,d", n).replace(',', ' '); }

    /** Koľko riadkov je mimo okna. */
    private void rail(GuiGraphicsExtractor g, int all, int rows, int y, int h) {
        if (all <= rows) return;
        int track = rows * (h + GAP) - GAP, bar = Math.max(8, track * rows / all), at = (track - bar) * first / (all - rows);
        g.fill(x1 + 4, y, x1 + 6, y + track, CARD);
        g.fill(x1 + 4, y + at, x1 + 6, y + at + bar, SOFT);
    }

    /** Ako vznikla cena firmy: dve karty (čo vlastní, čo zarába), platí väčšia, potom cenné papiere a dlhy. */
    private void detail(GuiGraphicsExtractor g, Wealth w, Firm f, int x, int y) {
        int h = 34, pw = 51;
        boolean back = zone(x, y, x1 - x, h, loud(() -> on = null));
        g.fill(x, y, x1, y + h, back ? HOT : CARD);
        pic(g, house(f), x, y, pw, h);
        String s = money(Math.round(f.value() * grown(0, 600)));
        Ui.boldRight(g, font, s, x1 - 9, y + 13, f.value() < 0 ? PINK : GOLD);
        int room = x1 - 17 - x - pw - 9 - Ui.width(font, money(f.value()), Ui.BOLD);
        Ui.tight(g, font, name(f), x + pw + 9, y + 6, room, Ui.INK, Ui.BOLD);
        Ui.tight(g, font, tr("back").getString(), x + pw + 9, y + 19, room, back ? Ui.INK : Ui.INK_SOFT, Ui.BODY);
        y += h + GAP;
        if (f.share() >= 0) {
            Ui.wrap(g, font, tr("listed.text", percent(f.share() * 10L)), x + 2, y + 4, x1 - x - 4, Ui.INK_SOFT, 5);
            return;
        }
        List<Object[]> foot = new ArrayList<>();
        if (f.invested() > 0) foot.add(new Object[] {"invested", signed(f.invested()), Ui.INK});
        if (f.debt() > 0) foot.add(new Object[] {"debt", signed(-f.debt()), PINK});
        int ch = Math.min(88, bottom - y - foot.size() * 13 - 4), cw = (x1 - x - GAP) / 2;
        List<String[]> own = new ArrayList<>();
        // Podnik v spoločnej peňaženke vlastné peniaze nemá, sú na účte majiteľa.
        if (f.cash() > 0 || f.owns() == 0) own.add(new String[] {f.type().equals("BANK") ? "bank" : "cash", money(f.cash())});
        if (f.stock() > 0) own.add(new String[] {"stock", money(f.stock())});
        if (f.kit() > 0) own.add(new String[] {"kit", money(f.kit())});
        if (f.building() > 0) own.add(new String[] {"building", money(f.building())});
        side(g, x, y, cw, ch, "owns", f.owns(), own, !f.byProfit());
        side(g, x + cw + GAP, y, cw, ch, "earning", f.earns(), List.of(new String[] {"profit", signed(f.profit())}, new String[] {"times", "× " + w.weeks}), f.byProfit());
        y += ch + 5;
        for (Object[] r : foot) {
            Ui.boldRight(g, font, (String) r[1], x1 - 9, y, (int) r[2]);
            Ui.text(g, font, tr("detail." + r[0]), x + 9, y, x1 - x - 90, Ui.INK_SOFT);
            y += 13;
        }
    }

    private void side(GuiGraphicsExtractor g, int x, int y, int w, int h, String key, long sum, List<String[]> rows, boolean wins) {
        g.fill(x, y, x + w, y + h, wins ? WHITE : CARD);
        int ink = wins ? Ui.OUTLINE : Ui.INK, soft = wins ? 0xFF4A4D55 : Ui.INK_SOFT, ry = y + 34;
        Ui.tight(g, font, tr("detail." + key).getString(), x + 8, y + 7, w - 14, soft, Ui.BODY);
        Ui.tight(g, font, money(sum), x + 8, y + 19, w - 14, ink, Ui.BOLD);
        for (String[] r : rows) {
            if (ry + 10 > y + h) return;
            Ui.textRight(g, font, r[1], x + w - 8, ry, ink);
            Ui.tight(g, font, tr("detail." + r[0]).getString(), x + 8, ry, w - 22 - Ui.width(font, r[1]), soft, Ui.BODY);
            ry += 12;
        }
    }

    private String name(Firm f) { return f.name().isEmpty() ? tr("casino").getString() : f.name(); }

    private static Identifier house(Firm f) {
        return f.type().equals("CASINO") ? Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "textures/gui/venue/kasino1.png") : Trades.house(CompanyType.valueOf(f.type()));
    }
}
