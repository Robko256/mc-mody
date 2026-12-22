package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import sk.realms.economy.capital.BondBook;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.net.ExchangeRequest;
import sk.realms.economy.net.ExchangeSnapshot.Bond;
import sk.realms.economy.net.ExchangeSnapshot.Issuer;
import sk.realms.economy.net.ExchangeSnapshot.Survey;
import sk.realms.economy.net.ExchangeSnapshot.View;
import sk.realms.economy.world.PowerText;

/** Dlhopisy na burze: vydanie (záložka Moja firma) a kúpa cudzích (záložka Fondy). Kreslí do okna {@link ExchangeScreen}. */
final class BondPages {
    private static final int LX0 = Ui.LX0, LX1 = Ui.LX1, RX0 = Ui.RX0, RX1 = Ui.RX1, PW = Ui.PAGE_W, ROWS = 5;
    private final ExchangeScreen s;
    private int rate = 1, days = 1, bond, page;
    private String issuer = "", asked = "";

    BondPages(ExchangeScreen s) { this.s = s; }

    static Component tr(String key, Object... args) { return Component.translatable("realms_economy.bonds." + key, args); }

    private static String money(long v) { return CounterScreen.money(v); }

    private static String percent(long bps) { return CounterScreen.percent((int) bps); }

    private Issuer issuer(View v) {
        List<Issuer> all = v.issuers.stream().filter(Issuer::may).toList();
        for (Issuer i : all) if (i.id().equals(issuer)) return i;
        // Firma vybraná na záložke Moja firma platí aj tu, kým hráč neklikne na inú.
        for (Issuer i : all) if (i.id().equals(s.chosenFirm())) return i;
        return all.isEmpty() ? null : all.getFirst();
    }

    private static String name(View v, Issuer i) { return v.firms.stream().filter(f -> f.id().equals(i.id())).map(f -> f.name()).findFirst().orElse(i.id()); }

    private Bond bond(View v) { return v.bonds.isEmpty() ? null : v.bonds.get(Math.max(0, Math.min(v.bonds.size() - 1, bond))); }

    void pickBond(int i) {
        bond = i;
        s.changed();
    }

    void pickRate(int i) {
        rate = i;
        s.rebuild();
    }

    void pickDays(int i) {
        days = i;
        s.rebuild();
    }

    private int terms() { return BondBook.RATES[rate] * 1_000 + BondBook.DAYS[days]; }

    /** Odpoveď servera patrí k tomu, čo je práve nastavené. */
    private Survey survey(View v) {
        Issuer i = issuer(v);
        Survey x = v.survey;
        return x != null && i != null && x.company().equals(i.id()) && x.amount() == s.amount() && x.rateBps() == BondBook.RATES[rate] && x.days() == BondBook.DAYS[days] ? x : null;
    }

    // ---------------------------------------------------------------- vydanie

    void issueWidgets(View v) {
        Issuer i = issuer(v);
        if (i == null) return;
        s.amountBox(LX0, 65, 92, 7);
        for (int k = 0; k < 3; k++) {
            int at = k;
            s.small(LX0 + k * 60, 105, 56, Component.literal(percent(BondBook.RATES[k])), k == rate, () -> pickRate(at));
            s.small(LX0 + k * 60, 142, 56, tr("days", BondBook.DAYS[k]), k == days, () -> pickDays(at));
        }
        if (i.grade() < 0) s.small(LX0, 196, PW, tr("audit", money(v.auditFee)), false, () -> s.send(ExchangeRequest.AUDIT, i.id(), "", 0, 0));
        s.main = s.act(PW, tr("issue"), () -> s.send(ExchangeRequest.BOND_ISSUE, i.id(), "", terms(), s.amount()));
    }

    void refreshIssue(View v) {
        Issuer i = issuer(v);
        if (i == null || s.main == null) return;
        long n = s.amount();
        String now = i.id() + terms() + ":" + n;
        if (n >= BondBook.MIN && !now.equals(asked)) {
            asked = now;
            s.send(ExchangeRequest.BOND_ASK, i.id(), "", terms(), n);
        }
        Survey x = survey(v);
        s.main.active = x != null && x.total() >= BondBook.MIN;
    }

    void drawIssue(GuiGraphicsExtractor g, Font font, View v) {
        Issuer i = issuer(v);
        if (i == null) {
            Ui.wrap(g, font, tr("no_firm"), LX0, Ui.TOP, PW, Ui.INK_SOFT, 6);
            Ui.wrap(g, font, tr("what"), RX0, 35, PW, Ui.INK, 12);
            return;
        }
        Ui.label(g, font, tr("how_much"), LX0, Ui.TOP, PW, Ui.INK_SOFT);
        Ui.label(g, font, tr("rate"), LX0, 93, PW, Ui.INK_SOFT);
        Ui.label(g, font, tr("when"), LX0, 130, PW, Ui.INK_SOFT);
        Ui.rule(g, LX0, LX1, 167);
        List<Issuer> all = v.issuers.stream().filter(Issuer::may).toList();
        if (all.size() > 1) s.row(g, LX0 - 2, 172, PW + 4, 12, false, () -> {
            issuer = all.get((all.indexOf(i) + 1) % all.size()).id();
            s.rebuild();
        });
        s.kv(g, tr("grade", name(v, i) + (all.size() > 1 ? " »" : "")), LedgerScreen.grade(i.grade()), LX0, LX1, 173, LenderScreen.gradeColor(i.grade()));
        if (i.grade() >= 0) Ui.wrap(g, font, tr("grade_hint"), LX0, 188, PW, Ui.INK_SOFT, 3);
        else Ui.text(g, font, tr("no_grade"), LX0, 184, PW, Ui.INK_SOFT);

        long n = s.amount();
        Survey x = survey(v);
        Ui.label(g, font, tr("interest_of"), RX0, Ui.RTOP, PW, Ui.INK_SOFT);
        String sum = x == null ? "–" : money(x.total());
        int w = Ui.big(g, font, sum, RX0, 33, PW, x != null && x.total() < n ? Ui.BRASS_DARK : Ui.INK);
        if (n > 0) Ui.text(g, font, tr("of", money(n)), RX0 + w + 7, 39, PW - w - 7, Ui.INK_SOFT);
        s.kv(g, tr("homes"), x == null ? "–" : money(x.homes()), RX0, RX1, 58, Ui.INK);
        s.kv(g, tr("funds"), x == null ? "–" : money(x.funds()), RX0, RX1, 70, Ui.INK);
        s.kv(g, x == null || x.magnate().isEmpty() ? tr("magnate") : PowerText.word(x.magnate()), x == null ? "–" : money(x.magnateMoney()), RX0, RX1, 82, Ui.INK);
        Ui.rule(g, RX0, RX1, 97);
        long raised = x == null ? n : Math.min(n, x.total());
        s.kv(g, tr("cost", BondBook.DAYS[days]), money(raised * BondBook.RATES[rate] / 10_000 * (BondBook.DAYS[days] / BondBook.PERIOD)), RX0, RX1, 103, Ui.RED);
        s.kv(g, tr("bank"), i.bankBps() > 0 ? percent(i.bankBps()) : "–", RX0, RX1, 115, Ui.INK);
        s.kv(g, tr("debt"), money(i.debt()), RX0, RX1, 127, i.debt() > 0 ? Ui.RED : Ui.INK);
        Ui.wrap(g, font, tr(n > 0 && n < BondBook.MIN ? "minimum" : "risk", money(BondBook.MIN)), RX0, 145, PW, Ui.INK_SOFT, 5);
    }

    // ---------------------------------------------------------------- kúpa

    void buyWidgets(View v) {
        Bond b = bond(v);
        if (b == null || b.free() < BondBook.STEP) return;
        s.amountBox(RX0, 176, 80, 7);
        s.main = s.act(PW, tr("buy"), () -> s.send(ExchangeRequest.BOND_BUY, "", Long.toString(b.id()), 0, s.amount()));
    }

    void refreshBuy(View v) {
        Bond b = bond(v);
        long n = s.amount();
        if (s.main != null && b != null) s.main.active = n >= BondBook.STEP && n % BondBook.STEP == 0 && n <= b.free() && n <= v.balance;
    }

    void drawBuy(GuiGraphicsExtractor g, Font font, View v) {
        Ui.label(g, font, tr("offers"), LX0, Ui.TOP, PW, Ui.INK_SOFT);
        Bond sel = bond(v);
        if (sel == null) {
            Ui.wrap(g, font, tr("no_offer"), LX0, 65, PW, Ui.INK_SOFT, 6);
            Ui.wrap(g, font, tr("what"), RX0, 35, PW, Ui.INK, 12);
            return;
        }
        page = s.pager(g, page, v.bonds.size(), ROWS, 200, p -> page = p);
        for (int k = 0; k < ROWS && page * ROWS + k < v.bonds.size(); k++) {
            int at = page * ROWS + k, y = 65 + k * 26;
            Bond b = v.bonds.get(at);
            s.row(g, LX0 - 2, y - 1, PW + 4, 24, b == sel, () -> pickBond(at));
            String r = percent(b.rateBps()), side = b.mine() > 0 ? tr("mine", money(b.mine())).getString() : b.free() > 0 ? tr("free", money(b.free())).getString() : "";
            Ui.bold(g, font, PowerText.word(b.word()), LX0, y, PW - Ui.width(font, r, Ui.BOLD) - 5, Ui.INK);
            Ui.boldRight(g, font, r, LX1, y, Ui.INK);
            Ui.text(g, font, status(b), LX0, y + 11, PW - Ui.width(font, side) - 5, b.status() == BondBook.DEFAULT || b.late() ? Ui.RED : Ui.INK_SOFT);
            Ui.textRight(g, font, side, LX1, y + 11, b.mine() > 0 ? Ui.STAMP : Ui.INK_SOFT);
        }
        Ui.text(g, font, tr("per_28"), LX0, 214, PW, Ui.INK_SOFT);

        Ui.label(g, font, tr(sel.company().isEmpty() ? "borrows" : "my_firm"), RX0, Ui.RTOP, PW, Ui.INK_SOFT);
        Ui.title(g, font, PowerText.word(sel.word()), RX0, 33, PW, Ui.INK);
        s.kv(g, tr("mark"), LedgerScreen.grade(sel.grade()), RX0, RX1, 54, LenderScreen.gradeColor(sel.grade()));
        s.kv(g, tr("rate"), percent(sel.rateBps()), RX0, RX1, 66, Ui.INK);
        s.kv(g, tr("raised"), money(sel.raised()), RX0, RX1, 78, Ui.INK);
        s.kv(g, tr("returns"), tr("day", sel.due()).getString(), RX0, RX1, 90, Ui.INK);
        s.kv(g, tr("next"), sel.status() == BondBook.RUNNING ? tr("day", sel.next()).getString() : "–", RX0, RX1, 102, Ui.INK);
        s.kv(g, tr("i_have"), money(sel.mine()), RX0, RX1, 114, sel.mine() > 0 ? Ui.STAMP : Ui.INK);
        Ui.rule(g, RX0, RX1, 129);
        Component why = sel.status() == BondBook.DEFAULT ? tr("why.default") : sel.late() ? tr("why.late") : sel.grade() < 0 ? tr("why.unknown") : sel.grade() >= 3 ? tr("why.weak") : tr("why.fine");
        Ui.wrap(g, font, why, RX0, 133, PW, Ui.INK_SOFT, 3);
        if (sel.free() >= BondBook.STEP) Ui.label(g, font, tr("lend"), RX0, 166, PW, Ui.INK_SOFT);
    }

    private static Component status(Bond b) {
        return b.status() == BondBook.DEFAULT ? tr("status.default") : b.status() == BondBook.PAID ? tr("status.paid") : b.late() ? tr("status.late") : tr("status.mark", LedgerScreen.grade(b.grade()));
    }
}
