package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.finance.InsuranceBook;
import sk.realms.economy.menu.FinanceMenu;
import sk.realms.economy.net.FinanceRequest;
import sk.realms.economy.net.FinanceSnapshot.Claim;
import sk.realms.economy.net.FinanceSnapshot.Insurer;
import sk.realms.economy.net.FinanceSnapshot.Item;
import sk.realms.economy.net.FinanceSnapshot.MyInsurer;
import sk.realms.economy.net.FinanceSnapshot.Policy;
import sk.realms.economy.net.FinanceSnapshot.View;
import sk.realms.economy.net.FinanceSnapshot.Zone;

/** Poisťovňa: Poistiť (obhliadka a cena), Zmluvy, Škody (oprava alebo peniaze) a Moja poisťovňa (vlastné podmienky). */
public class InsuranceScreen extends FinanceScreen {
    public static final int TAB_SIGN = 0, TAB_POLICIES = 1, TAB_CLAIMS = 2, TAB_MINE = 3;
    private static final String[] TERMS = {"base", "wood", "dark", "lava", "water", "claim", "deductible"};
    private int insurer, insurerPage, policy, policyPage, claim, claimPage, mine, term;

    public InsuranceScreen(FinanceMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "ins"); }

    @Override
    protected Skin skin() { return Skin.INSURANCE; }

    @Override
    protected List<Component> tabs() { return List.of(tr("tab.sign"), tr("tab.policies"), tr("tab.claims"), tr("tab.mine")); }

    public void selectInsurer(int i) { pick(() -> insurer = i); }
    public void selectClaim(int i) { pick(() -> claim = i); }

    @Override
    protected void widgets(int tab, View v) {
        switch (tab) {
            case TAB_SIGN -> {
                if (v.survey.isEmpty()) return;
                main = primary(PW, Component.empty(), () -> send(FinanceRequest.SIGN, at(v.insurers, insurer).id(), "", 0, 0, 0));
                button(LX0, Ui.ACTION_Y, 110, Ui.ACTION_H, tr("clear"), UiButton.Kind.SECONDARY, () -> send(FinanceRequest.CLEAR_SURVEY, "", "", 0, 0, 0));
            }
            case TAB_POLICIES -> {
                Policy p = at(v.policies, policy);
                if (p == null) return;
                String id = Long.toString(p.id());
                if (p.unpaid() >= 0) main = primary(110, tr("pay", money(p.premium())), () -> send(FinanceRequest.PAY_POLICY, id, "", 0, 0, 0));
                second = side(p.unpaid() >= 0 ? 62 : PW, Component.empty(), () -> confirmed(() -> send(FinanceRequest.CANCEL_POLICY, id, "", 0, 0, 0)));
            }
            case TAB_CLAIMS -> {
                Claim c = at(v.claims, claim);
                if (c == null || c.status() != InsuranceBook.NEW) return;
                String id = Long.toString(c.id());
                boolean repair = c.payout() != InsuranceBook.MONEY, cash = c.payout() != InsuranceBook.REPAIR;
                if (repair) main = primary(cash ? 86 : PW, tr("repair"), () -> send(FinanceRequest.SETTLE, id, "", 0, 0, 0));
                if (cash && repair) second = side(86, tr("cash"), () -> send(FinanceRequest.SETTLE, id, "", 1, 0, 0));
                else if (cash) main = primary(PW, tr("cash"), () -> send(FinanceRequest.SETTLE, id, "", 1, 0, 0));
            }
            default -> {
                MyInsurer m = at(v.mine, mine);
                if (m == null) return;
                amountBox(LX0, 180, 80, 5);
                box.setFilter(s -> s.matches("[0-9]*([.,][0-9]{0,2})?"));
                button(LX0 + 86, 180, 90, 16, tr("save"), UiButton.Kind.PRIMARY, () -> {
                    long n = PlayerBankScreen.parse(typed, term == 0);
                    if (n >= 0 && !typed.isEmpty()) send(FinanceRequest.SET_TERM, m.id(), "", term, 0, n);
                });
                for (int i = 0; i < 3; i++) {
                    int pay = i;
                    button(RX0 + i * 60, 122, 56, 16, tr("payout." + i), m.terms().get(7) == i ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY,
                            () -> send(FinanceRequest.SET_TERM, m.id(), "", 7, 0, pay));
                }
            }
        }
    }

    @Override
    protected void refresh() {
        View v = view();
        if (tab() == TAB_SIGN && main != null) {
            Insurer i = at(v.insurers, insurer);
            main.setMessage(tr("sign", money(i.premium())));
            main.active = !v.remote && i.room() && v.balance >= i.premium();
        }
        if (tab() == TAB_POLICIES && second != null) second.setMessage(tr(confirm ? "cancel_sure" : "cancel"));
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        switch (tab) {
            case TAB_SIGN -> drawSign(g, v);
            case TAB_POLICIES -> drawPolicies(g, v);
            case TAB_CLAIMS -> drawClaims(g, v);
            default -> drawMine(g, v);
        }
    }

    private void drawSign(GuiGraphicsExtractor g, View v) {
        Insurer in = at(v.insurers, insurer);
        if (in == null) return;
        label(g, tr("what"), LX0, Ui.TOP);
        if (v.survey.isEmpty()) {
            Ui.wrap(g, font, tr("how"), LX0, 65, PW, Ui.INK, 11);
        } else {
            for (int i = 0; i < v.survey.size(); i++) {
                Zone z = v.survey.get(i);
                Ui.text(g, font, tr("part", i + 1, z.sx(), z.sz(), z.sy()), LX0, 65 + i * 12, 116, Ui.INK);
                Ui.boldRight(g, font, money(z.value()), LX1, 65 + i * 12, Ui.INK);
            }
            Ui.rule(g, LX0, LX1, 117);
            label(g, tr("found"), LX0, 122);
            int y = 134;
            y = risk(g, v, "wood", v.survey.stream().anyMatch(Zone::wood), in.terms().get(1), y);
            y = risk(g, v, "dark", v.survey.stream().anyMatch(Zone::dark), in.terms().get(2), y);
            y = risk(g, v, "lava", v.survey.stream().anyMatch(Zone::lava), in.terms().get(3), y);
            y = risk(g, v, "water", v.survey.stream().anyMatch(Zone::water), -in.terms().get(4), y);
            if (y == 134) Ui.text(g, font, tr("safe"), LX0, y, PW, Ui.GREEN);
        }
        label(g, tr("insurer"), RX0, Ui.RTOP);
        int shown = 4;
        int from = Math.floorMod(insurerPage, Math.max(1, (v.insurers.size() + shown - 1) / shown)) * shown;
        for (int i = 0; i < shown && from + i < v.insurers.size(); i++) {
            int at = from + i;
            Insurer x = v.insurers.get(at);
            row(g, RX0 - 2, 33 + i * 12, PW + 4, 12, at == insurer, () -> selectInsurer(at));
            right(g, name(x.name()), v.survey.isEmpty() ? percent(x.terms().getFirst()) : money(x.premium()), 34 + i * 12, Ui.INK);
        }
        if (v.insurers.size() > shown) {
            row(g, RX0 - 2, 81, PW + 4, 12, false, () -> insurerPage++);
            Ui.text(g, font, common("more"), RX0, 82, PW, Ui.STAMP);
        }
        int y = v.insurers.size() > shown ? 95 : 38 + v.insurers.size() * 12;
        Ui.rule(g, RX0, RX1, y);
        y += 6;
        if (!v.survey.isEmpty()) {
            big(g, money(in.premium()), tr("per_week"), y, Ui.INK);
            y += 24;
            right(g, tr("base_of", percent(in.terms().getFirst())), money(in.base()), y, Ui.INK);
            right(g, tr("surcharge"), (in.surcharge() > 0 ? "+" : "") + in.surcharge() + " %", y + 12, in.surcharge() > 0 ? Ui.RED : Ui.GREEN);
            y += 26;
        }
        right(g, tr("pays"), tr("payout_long." + in.terms().get(7)).getString(), y, Ui.STAMP);
        right(g, tr("deductible"), in.terms().get(6) + " %", y + 12, Ui.INK);
        if (y < 140) Ui.wrap(g, font, tr("covered"), RX0, y + 28, PW, Ui.INK_SOFT, 4);
        if (!in.room()) Ui.text(g, font, tr("full"), RX0, 186, PW, Ui.RED);
    }

    private int risk(GuiGraphicsExtractor g, View v, String key, boolean on, int pct, int y) {
        if (!on) return y;
        left(g, tr("risk." + key), (pct > 0 ? "+" : pct < 0 ? "−" : "") + Math.abs(pct) + " %", y, pct > 0 ? Ui.RED : Ui.GREEN);
        return y + 12;
    }

    private Component name(String insurer) { return insurer.isEmpty() ? Component.translatable("realms_economy.insurance.city") : Component.literal(insurer); }

    private void drawPolicies(GuiGraphicsExtractor g, View v) {
        if (v.policies.isEmpty()) {
            empty(g, tr("no_policy"));
            return;
        }
        label(g, tr("my_policies"), LX0, Ui.TOP);
        int page = pager(g, policyPage, v.policies.size(), 4, 172, p -> policyPage = p);
        for (int i = 0; i < 4 && page * 4 + i < v.policies.size(); i++) {
            int at = page * 4 + i;
            Policy p = v.policies.get(at);
            boolean late = p.unpaid() >= 0;
            two(g, 65 + i * 26, name(p.insurer()).getString(), tr("parts", p.zones().size()).getString(), money(p.value()),
                    tr(late ? "state.unpaid" : v.day < p.starts() ? "state.soon" : "state.on").getString(), Ui.INK, late ? Ui.RED : Ui.GREEN, at == policy, () -> pick(() -> policy = at));
        }
        Policy p = at(v.policies, policy);
        label(g, tr("policy_no", p.id()), RX0, Ui.RTOP);
        big(g, money(p.premium()), tr("per_week"), 34, Ui.INK);
        right(g, tr("value"), money(p.value()), 58, Ui.INK);
        right(g, tr(v.day < p.starts() ? "starts" : "next_pay"), in((v.day < p.starts() ? p.starts() : p.nextPay()) - v.day), 70, Ui.INK);
        right(g, tr("past_claims"), Integer.toString(p.claims()), 82, p.claims() > 0 ? Ui.RED : Ui.INK);
        Ui.rule(g, RX0, RX1, 97);
        for (int i = 0; i < p.zones().size(); i++) {
            Zone z = p.zones().get(i);
            right(g, tr("part", i + 1, z.sx(), z.sz(), z.sy()), money(z.value()), 103 + i * 12, Ui.INK);
        }
        Ui.wrap(g, font, tr(p.unpaid() >= 0 ? "unpaid_hint" : "resurvey_hint"), RX0, 157, PW, p.unpaid() >= 0 ? Ui.RED : Ui.INK_SOFT, 3);
    }

    private void drawClaims(GuiGraphicsExtractor g, View v) {
        if (v.claims.isEmpty()) {
            empty(g, tr("no_claim"));
            return;
        }
        label(g, tr("happened"), LX0, Ui.TOP);
        int page = pager(g, claimPage, v.claims.size(), 2, 117, p -> claimPage = p);
        for (int i = 0; i < 2 && page * 2 + i < v.claims.size(); i++) {
            int at = page * 2 + i;
            Claim c = v.claims.get(at);
            two(g, 65 + i * 26, common("cause." + c.cause()).getString(), tr("claim_at", c.zone() + 1, c.day()).getString(), money(c.value()),
                    tr("status." + c.status()).getString(), Ui.INK, c.status() == InsuranceBook.REJECTED ? Ui.RED : c.status() == InsuranceBook.NEW ? Ui.STAMP : Ui.GREEN,
                    at == claim, () -> selectClaim(at));
        }
        Claim c = at(v.claims, claim);
        Ui.rule(g, LX0, LX1, 130);
        label(g, tr("destroyed", c.total()), LX0, 135);
        for (int i = 0; i < Math.min(4, c.items().size()); i++) {
            Item it = c.items().get(i);
            left(g, Component.literal(item(it.block()) + " × " + it.count()), money(it.value()), 147 + i * 12, Ui.INK);
        }
        label(g, tr("covers"), RX0, Ui.RTOP);
        big(g, money(c.status() == InsuranceBook.PAID ? c.paid() : c.value() - c.deductible()), tr("of", money(c.value())), 34, Ui.GREEN);
        right(g, tr("deductible"), money(c.deductible()), 58, Ui.INK);
        right(g, tr("pays"), tr("payout_long." + c.payout()).getString(), 70, Ui.STAMP);
        Ui.rule(g, RX0, RX1, 85);
        boolean cash = c.status() == InsuranceBook.PAID;
        String[] steps = cash ? new String[]{"seen", "money"} : new String[]{"seen", "agreed", "building", "done"};
        int now = switch (c.status()) { case InsuranceBook.NEW -> 0; case InsuranceBook.REPAIRING -> 2; default -> steps.length - 1; };
        g.fill(RX0 + 6, 96, RX0 + 8, 92 + (steps.length - 1) * 19, Ui.RULE);
        for (int i = 0; i < steps.length; i++) {
            int y = 91 + i * 19;
            boolean done = i < now || i == 0 || i == now && now == steps.length - 1;
            g.fill(RX0 + 1, y, RX0 + 13, y + 12, Ui.INK_SOFT);
            g.fill(RX0 + 2, y + 1, RX0 + 12, y + 11, done ? Ui.GREEN : i == now ? Ui.BRASS : Ui.PAPER_HI);
            Ui.text(g, font, tr("step." + steps[i]), RX0 + 20, y + 1, 110, done ? Ui.GREEN : Ui.INK);
            if (i == 2 && c.status() == InsuranceBook.REPAIRING) Ui.boldRight(g, font, c.repaired() + " / " + c.total(), RX1, y + 1, Ui.STAMP);
        }
        if (c.status() == InsuranceBook.NEW) Ui.wrap(g, font, tr("settle_hint." + c.payout()), RX0, 168, PW, Ui.INK_SOFT, 3);
    }

    private void drawMine(GuiGraphicsExtractor g, View v) {
        MyInsurer m = at(v.mine, mine);
        if (m == null) {
            empty(g, tr("no_mine"));
            return;
        }
        label(g, tr("terms"), LX0, Ui.TOP);
        for (int i = 0; i < TERMS.length; i++) {
            int at = i, n = m.terms().get(i);
            row(g, LX0 - 2, 64 + i * 12, PW + 4, 12, i == term, () -> pick(() -> term = at));
            left(g, tr("term." + TERMS[i]), i == 0 ? percent(n) : (i == 4 ? "−" : i == 6 ? "" : "+") + n + " %", 65 + i * 12, i == 4 ? Ui.GREEN : Ui.INK);
        }
        Ui.wrap(g, font, tr("term_hint." + TERMS[term]), LX0, 152, PW, Ui.INK_SOFT, 2);
        if (v.mine.size() > 1) {
            row(g, LX0 - 2, 202, PW + 4, 12, false, () -> pick(() -> mine = (mine + 1) % v.mine.size()));
            Ui.text(g, font, tr("next_mine", v.mine.size()), LX0, 203, PW, Ui.STAMP);
        }
        label(g, tr("week", m.name()), RX0, Ui.RTOP);
        long profit = m.premiums() - m.claims();
        big(g, signed(profit), tr("profit"), 34, tone(profit));
        right(g, tr("premiums", m.clients() + m.policies()), money(m.premiums()), 58, Ui.INK);
        right(g, tr("paid_claims"), "−" + money(m.claims()), 70, Ui.RED);
        right(g, tr("capital"), money(m.capital()), 82, Ui.INK);
        right(g, tr("insured"), money(m.insured()), 94, Ui.INK);
        label(g, tr("how_pay"), RX0, 111);
        Ui.wrap(g, font, tr("payout_hint." + m.terms().get(7)), RX0, 143, PW, Ui.INK_SOFT, 4);
        boolean re = m.terms().get(8) > 0;
        check(g, RX0, 192, PW, tr("reinsure"), re, () -> send(FinanceRequest.SET_TERM, m.id(), "", 8, 0, re ? 0 : 1));
        Ui.text(g, font, tr("reinsure_hint"), RX0 + 12, 204, PW - 12, Ui.INK_SOFT);
    }
}
