package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.HousePicture;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.TownMap;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.finance.InsuranceBook;
import sk.realms.economy.menu.FinanceMenu;
import sk.realms.economy.net.FinanceRequest;
import sk.realms.economy.net.FinanceSnapshot;
import sk.realms.economy.net.FinanceSnapshot.Claim;
import sk.realms.economy.net.FinanceSnapshot.House;
import sk.realms.economy.net.FinanceSnapshot.Insurer;
import sk.realms.economy.net.FinanceSnapshot.Item;
import sk.realms.economy.net.FinanceSnapshot.MyInsurer;
import sk.realms.economy.net.FinanceSnapshot.Policy;
import sk.realms.economy.net.FinanceSnapshot.View;
import sk.realms.economy.net.FinanceSnapshot.Zone;
import sk.realms.economy.net.SurveyOverlay;

/** Poisťovňa: Mapa (vlastné domy a klienti), Poistiť (obhliadka a cena), Zmluvy, Škody (oprava alebo peniaze) a Moja poisťovňa (vlastné podmienky). */
public class InsuranceScreen extends FinanceScreen {
    public static final int TAB_MAP = 0, TAB_SIGN = 1, TAB_POLICIES = 2, TAB_CLAIMS = 3, TAB_MINE = 4;
    private static final String[] TERMS = {"base", "wood", "dark", "lava", "water", "claim", "deductible"};
    private int insurer, insurerPage, policy, policyPage, claim, claimPage, mine, term, part;
    private final TownMap town = new TownMap(false), quarter = new TownMap(true);
    private boolean clients, wide;

    public InsuranceScreen(FinanceMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "ins"); }

    @Override
    protected Skin skin() { return Skin.INSURANCE; }

    @Override
    protected List<Component> tabs() { return List.of(tr("tab.map"), tr("tab.sign"), tr("tab.policies"), tr("tab.claims"), tr("tab.mine")); }

    // ---------------------------------------------------------------- mapa

    private TownMap map() { return clients ? quarter : town; }

    public void showClients(boolean on) { pick(() -> clients = on); }

    public void showWide(boolean on) {
        pick(() -> {
            wide = on;
            map().refit();
        });
    }

    public void selectHouse(int i) { pick(() -> map().select(i)); }

    @Override
    protected boolean fullPage() { return wide && tab() == TAB_MAP; }

    @Override
    public void refreshView() {
        View v = view();
        if (v != null) {
            town.set(v.houses.stream().map(h -> new TownMap.House((h.mine() ? tr("kind." + h.kind()).getString() : h.who()), h.x(), h.z(), h.sx(), h.sz(), h.state())).toList());
            quarter.set(quarter(v));
        }
        super.refreshView();
    }

    /** Domácnosti z mesta nemajú dom vo svete, preto stoja v nakreslenej štvrti; koľko z nich malo škodu, je skutočný údaj. */
    private List<TownMap.House> quarter(View v) {
        MyInsurer m = at(v.mine, mine);
        int n = m == null ? 0 : m.clients();
        List<int[]> lots = quarter.lots(n);
        List<TownMap.House> out = new java.util.ArrayList<>();
        for (int i = 0; i < n; i++) {
            boolean hurt = i * 7 % n < m.damaged() && n % 7 != 0 || n % 7 == 0 && i < m.damaged();
            out.add(new TownMap.House(tr("household", i + 1).getString(), lots.get(i)[0], lots.get(i)[1], 12, 12, hurt ? 1 : 0));
        }
        return out;
    }

    private void mapWidgets(View v) {
        int bottom = mapY1() + 17, right = fullPage() ? width - leftPos - 10 : RX1;
        button(right - 16, bottom, 16, 16, Component.literal("+"), UiButton.Kind.SECONDARY, () -> map().zoomCentre(2));
        button(right - 34, bottom, 16, 16, Component.literal("−"), UiButton.Kind.SECONDARY, () -> map().zoomCentre(-2));
        button(right - 122, bottom, 86, 16, tr(wide ? "map.back" : "map.wide"), UiButton.Kind.SECONDARY, () -> showWide(!wide));
        if (!wide) {
            button(RX0, 24, 86, 16, tr("map.town", v.houses.size()), clients ? UiButton.Kind.SECONDARY : UiButton.Kind.PRIMARY, () -> showClients(false));
            button(RX0 + 90, 24, 86, 16, tr("map.clients", quarter.houses().size()), clients ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> showClients(true));
        }
        House h = clients ? null : town.selected() < 0 ? null : at(v.houses, town.selected());
        if (h == null || !h.mine()) return;
        boolean hurt = h.state() == 1 || h.state() == 3;
        main = button(right - 212, bottom, 86, 16, tr(hurt ? "map.claim" : "map.policy"), UiButton.Kind.PRIMARY, () -> {
            wide = false;
            for (int i = 0; i < v.policies.size(); i++) if (v.policies.get(i).id() == h.policy()) policy = i;
            for (int i = 0; i < v.claims.size(); i++) if (v.claims.get(i).policy() == h.policy() && v.claims.get(i).zone() == h.zone()) claim = i;
            selectTab(hurt ? TAB_CLAIMS : TAB_POLICIES);
        });
    }

    private int mapX0() { return fullPage() ? 12 - leftPos : LX0 + 3; }
    private int mapX1() { return fullPage() ? width - leftPos - 12 : RX1 - 3; }
    private int mapY0() { return fullPage() ? 12 - topPos : 50; }
    private int mapY1() { return fullPage() ? height - topPos - 46 : 187; }

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        if (tab != TAB_MAP || view() == null) return;
        if (fullPage()) {
            g.fill(-leftPos, -topPos, width - leftPos, height - topPos, 0xFF2E1F14);
            g.fill(-leftPos + 4, mapY1() + 5, width - leftPos - 4, height - topPos - 4, skin().paper());
        }
        else g.fill(Ui.SPINE - 1, 46, Ui.SPINE + 1, Ui.H - 5, skin().paper()); // mapa je cez obe strany
        map().draw(g, font, mapX0(), mapY0(), mapX1(), mapY1(), mouseX() - leftPos, mouseY() - topPos);
        if (map().houses().isEmpty()) {
            int x = (mapX0() + mapX1()) / 2 - 110, y = (mapY0() + mapY1()) / 2 - 20;
            g.fill(x - 6, y - 6, x + 226, y + 40, 0xE8FBF2DA);
            Ui.wrap(g, font, tr(clients ? view().mine.isEmpty() ? "map.no_clients" : "map.soon" : "map.empty"), x, y, 220, Ui.INK, 3);
        }
    }

    private void drawMap(GuiGraphicsExtractor g, View v) {
        TownMap m = map();
        int y = mapY1() + 6, x = mapX0();
        for (int state = 0; state < 4; state++) { // legenda je zároveň filter
            int s = state, n = m.count(state);
            String text = tr("map.state." + state).getString() + " " + n;
            int w = Ui.width(font, text) + 18;
            row(g, x - 2, y - 1, w, 11, m.filter() == state, () -> pick(() -> m.filter(s)));
            g.fill(x, y + 1, x + 7, y + 8, Ui.INK);
            g.fill(x + 1, y + 2, x + 6, y + 7, TownMap.STATE[state]);
            Ui.text(g, font, text, x + 10, y, w, n == 0 ? Ui.INK_SOFT : Ui.INK);
            x += w + 6;
        }
        int info = mapY1() + 19, w = fullPage() || main == null ? 240 : 150;
        x = mapX0();
        if (m.selected() < 0) {
            Ui.wrap(g, font, tr(clients ? "map.hint_clients" : "map.hint"), x, info, w, Ui.INK_SOFT, 2);
        } else if (clients) {
            Ui.bold(g, font, Component.literal(m.houses().get(m.selected()).title()), x, info, w, Ui.INK);
            Ui.text(g, font, tr("map.npc", money(InsuranceBook.npcValue())), x, info + 11, w, Ui.INK_SOFT);
        } else {
            House h = v.houses.get(m.selected());
            Ui.bold(g, font, Component.literal(m.houses().get(m.selected()).title() + " · " + money(h.value())), x, info, w, Ui.INK);
            Ui.text(g, font, h.mine() ? tr("map.weekly", money(h.premium())) : tr("map.client", money(h.premium())), x, info + 11, w, Ui.INK_SOFT);
            if (h.mine()) picture(g, v, h);
        }
    }

    /** Kresba vybraného domu v rohu mapy. */
    private void picture(GuiGraphicsExtractor g, View v, House h) {
        FinanceSnapshot.Sketch s = null;
        for (Claim c : v.claims) if (s == null && c.policy() == h.policy() && c.zone() == h.zone() && c.status() <= InsuranceBook.REPAIRING) s = c.sketch();
        for (Policy p : v.policies) if (s == null && p.id() == h.policy() && h.zone() < p.zones().size()) s = p.zones().get(h.zone()).sketch();
        if (s == null) return;
        int x1 = mapX1() - 6, y0 = mapY0() + 6;
        g.fill(x1 - 93, y0 - 1, x1 + 1, y0 + 69, 0xFF3A2414);
        HousePicture.draw(g, s, x1 - 92, y0, x1, y0 + 68);
    }

    private double pressX, pressY;
    private boolean dragging;

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        pressX = event.x();
        pressY = event.y();
        dragging = false;
        if (super.mouseClicked(event, doubleClick)) return true;
        return tab() == TAB_MAP && map().inside(event.x() - leftPos, event.y() - topPos);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (tab() == TAB_MAP && map().inside(pressX - leftPos, pressY - topPos)) {
            if (Math.hypot(event.x() - pressX, event.y() - pressY) > 3) dragging = true;
            if (dragging) map().drag(dx, dy);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (tab() == TAB_MAP && !dragging && map().inside(pressX - leftPos, pressY - topPos) && map().inside(event.x() - leftPos, event.y() - topPos)) {
            if (!map().click(event.x() - leftPos, event.y() - topPos)) map().select(-1);
            changed();
        }
        dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (tab() == TAB_MAP && map().inside(x - leftPos, y - topPos)) {
            map().zoom(x - leftPos, y - topPos, scrollY);
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape() && fullPage()) {
            showWide(false);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void removed() {
        TownMap.close();
        super.removed();
    }

    public void selectInsurer(int i) { pick(() -> insurer = i); }
    public void selectClaim(int i) { pick(() -> claim = i); }

    @Override
    protected void widgets(int tab, View v) {
        switch (tab) {
            case TAB_MAP -> mapWidgets(v);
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
                if (typed.isEmpty()) typed = term == 0 ? java.math.BigDecimal.valueOf(m.terms().get(0), 2).stripTrailingZeros().toPlainString().replace('.', ',') : Integer.toString(m.terms().get(term));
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
            case TAB_MAP -> drawMap(g, v);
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
            Zone now = at(v.survey, part);
            HousePicture.draw(g, now.sketch(), LX0, 64, LX0 + 86, 128);
            label(g, tr("found"), LX0 + 92, 64);
            int y = 76;
            y = risk(g, SurveyOverlay.WOOD, "wood", now.wood(), in.terms().get(1), y);
            y = risk(g, SurveyOverlay.DARK, "dark", now.dark(), in.terms().get(2), y);
            y = risk(g, SurveyOverlay.LAVA, "lava", now.lava(), in.terms().get(3), y);
            y = risk(g, SurveyOverlay.WATER, "water", now.water(), -in.terms().get(4), y);
            if (y == 76) Ui.wrap(g, font, tr("safe"), LX0 + 92, y, 84, Ui.GREEN, 3);
            for (int i = 0; i < v.survey.size(); i++) {
                int at = i;
                Zone z = v.survey.get(i);
                one(g, 133 + i * 12, tr("part", tr("kind." + z.kind()), z.sx(), z.sz()).getString(), money(z.value()), Ui.INK, i == part, () -> pick(() -> part = at));
            }
            // Čo by ušetrilo svetlo: rozdiel poistného bez prirážky za tmu.
            long value = Math.max(1, v.survey.stream().mapToLong(Zone::value).sum()), dark = v.survey.stream().filter(Zone::dark).mapToLong(Zone::value).sum();
            long save = in.base() * (dark * in.terms().get(2) / value) / 100;
            Component tip = save > 0 ? tr("tip_light", money(save)) : v.survey.size() < InsuranceBook.MAX_ZONES ? tr("tip_part") : null;
            if (tip != null) Ui.wrap(g, font, tip, LX0, 135 + v.survey.size() * 12, PW, save > 0 ? Ui.GREEN : Ui.INK_SOFT, v.survey.size() > 3 ? 1 : 2);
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

    /** Riziko s rovnakou farbou, akou svieti na stavbe pri obhliadke. */
    private int risk(GuiGraphicsExtractor g, int kind, String key, boolean on, int pct, int y) {
        if (!on) return y;
        int x = LX0 + 92;
        g.fill(x, y + 1, x + 7, y + 8, Ui.INK);
        g.fill(x + 1, y + 2, x + 6, y + 7, SurveyRenderer.COLOR[kind]);
        kv(g, tr("risk." + key), (pct > 0 ? "+" : pct < 0 ? "−" : "") + Math.abs(pct) + " %", x + 10, LX1, y, pct > 0 ? Ui.RED : Ui.GREEN);
        return y + 13;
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
        int n = p.zones().size(), w = n == 1 ? 110 : (PW - (n - 1) * 4) / n;
        for (int i = 0; i < n; i++) {
            Zone z = p.zones().get(i);
            int x = RX0 + i * (w + 4);
            HousePicture.draw(g, z.sketch(), x, 101, x + w, 151);
            if (n == 1) {
                Ui.bold(g, font, tr("kind." + z.kind()), x + w + 6, 103, PW - w - 6, Ui.INK);
                Ui.text(g, font, z.sx() + " × " + z.sz(), x + w + 6, 115, PW - w - 6, Ui.INK_SOFT);
                Ui.text(g, font, tr("height", z.sy()), x + w + 6, 127, PW - w - 6, Ui.INK_SOFT);
            } else {
                g.fill(x + 1, 140, x + w - 1, 150, 0xC0FBF2DA);
                Ui.text(g, font, n > 2 ? money(z.value()) : tr("kind." + z.kind()).getString() + " " + money(z.value()), x + 3, 140, w - 4, Ui.INK);
            }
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
        int gap = (PW - 14) / (steps.length - 1);
        g.fill(RX0 + 6, 95, RX0 + 6 + gap * (steps.length - 1), 97, Ui.RULE);
        g.fill(RX0 + 6, 95, RX0 + 6 + gap * now, 97, Ui.GREEN);
        for (int i = 0; i < steps.length; i++) {
            int x = RX0 + i * gap;
            boolean done = i < now || i == 0 || i == now && now == steps.length - 1;
            g.fill(x, 90, x + 13, 102, Ui.INK_SOFT);
            g.fill(x + 1, 91, x + 12, 101, done ? Ui.GREEN : i == now ? Ui.BRASS : Ui.PAPER_HI);
            if (done) {
                Ui.segment(g, x + 3, 96, x + 5, 98, 0xFFFFFFFF);
                Ui.segment(g, x + 5, 98, x + 9, 93, 0xFFFFFFFF);
            }
        }
        Component step = c.status() == InsuranceBook.REPAIRING ? tr("step.building_pct", c.repaired() * 100 / Math.max(1, c.total())) : tr("step." + steps[now]);
        Ui.bold(g, font, step, RX0, 105, PW, now == steps.length - 1 ? Ui.GREEN : Ui.STAMP);
        HousePicture.draw(g, c.sketch(), RX0, 119, RX1, 166);
        if (c.status() == InsuranceBook.NEW) Ui.wrap(g, font, tr("settle_hint." + c.payout()), RX0, 170, PW, Ui.INK_SOFT, 2);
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
        right(g, tr("paid_claims"), minus(m.claims()), 70, Ui.RED);
        right(g, tr("capital"), money(m.capital()), 82, Ui.INK);
        right(g, tr("insured"), money(m.insured()), 94, Ui.INK);
        label(g, tr("how_pay"), RX0, 111);
        Ui.wrap(g, font, tr("payout_hint." + m.terms().get(7)), RX0, 143, PW, Ui.INK_SOFT, 4);
        boolean re = m.terms().get(8) > 0;
        check(g, RX0, 192, PW, tr("reinsure"), re, () -> send(FinanceRequest.SET_TERM, m.id(), "", 8, 0, re ? 0 : 1));
        Ui.text(g, font, tr("reinsure_hint"), RX0 + 12, 204, PW - 12, Ui.INK_SOFT);
    }
}
