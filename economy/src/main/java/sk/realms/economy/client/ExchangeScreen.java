package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.capital.BondBook;
import sk.realms.economy.capital.EmissionDesk;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.invest.FundType;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.menu.ExchangeMenu;
import sk.realms.economy.net.AmountRequest;
import sk.realms.economy.net.ExchangeRequest;
import sk.realms.economy.net.ExchangeSnapshot;
import sk.realms.economy.world.PowerText;
import sk.realms.economy.net.ExchangeSnapshot.Firm;
import sk.realms.economy.net.ExchangeSnapshot.Fund;
import sk.realms.economy.net.ExchangeSnapshot.Stock;
import sk.realms.economy.npc.FirmStyle;
import sk.realms.economy.npc.Sector;

/**
 * Burza mesta: Akcie (zoznam, graf, kúpa a predaj), Fondy (riziko, poplatky, vklad a výber), Portfólio (čo mám a či
 * zarábam), Moja firma (podmienky a vstup na burzu, dividenda) a Moje fondy (investičná spoločnosť nastavuje fondy).
 * Z maklérskej knihy ({@link ExchangeMenu#isRemote}) sú to Akcie, Fondy, Portfólio a Maklér: akcie sa obchodujú pokynom na
 * ďalší deň, správa firmy a fondov je len pri kurzovej tabuli.
 * Ceny a zostatky posiela server; suma na tlačidle je len výpočet z nich pre hráča.
 */
public class ExchangeScreen extends FramedScreen<ExchangeMenu> {
    public static final int TAB_STOCKS = 0, TAB_FUNDS = 1, TAB_PORTFOLIO = 2, TAB_FIRM = 3, TAB_MANAGE = 4, TAB_BROKER = 5;
    /** Riadok „Maklérske pokyny“ pod piatimi fondmi v záložke Moje fondy. */
    private static final int MANAGE_BROKER = FundType.values().length;
    /** Riadok „Emisie dlhopisov“ pod maklérskymi pokynmi. */
    public static final int MANAGE_DESK = MANAGE_BROKER + 1, MANAGE_BRANCH = MANAGE_BROKER + 2;
    /** Mesto, pri ktorom hráč prvýkrát klikol na zatvorenie pobočky (−1 = žiadne). */
    private int closing = -1;
    private static final int LX0 = Ui.LX0, LX1 = Ui.LX1, RX0 = Ui.RX0, RX1 = Ui.RX1, RW = Ui.RX1 - Ui.RX0;
    private static final int STOCK_ROWS = 11, FUND_ROWS = 6, HOLDING_ROWS = 8, BOX_Y = 176, BROKER_ROWS = 6, ORDER_ROWS = 7, PW_FUND = 112;

    /** Klikateľné miesto v obsahu (riadok zoznamu, zaškrtávacie políčko); obnovuje sa pri každom kreslení. */
    private record Zone(int x, int y, int w, int h, Runnable action) {
        boolean has(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final List<Zone> zones = new ArrayList<>();
    private String stock = "";
    private String fund = "";
    private String held = "";
    private String firm = "";
    private int manageType;
    private int field;
    private int stockPage, fundPage, holdingPage, brokerPage;
    private boolean confirm;
    private boolean statusHidden;
    private String typed = "";
    private EditBox box;
    UiButton main;
    private UiButton second;
    /** Záložky Fondy a Moja firma sa dajú prepnúť na dlhopisy. */
    private boolean bonds;
    private final BondPages bondPages = new BondPages(this);

    public ExchangeScreen(ExchangeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, false);
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("realms_economy.exchange." + key, args);
    }

    private static String money(long v) { return CounterScreen.money(v); }

    private static String percent(long bps) { return CounterScreen.percent((int) bps); }

    private static String change(long bps) { return MarketScreen.changeText(bps); }

    /** Cena akcie v centoch → „12,34 €“ (jediné miesto s centami: cena za kus, platí sa v celých eurách). */
    static String price(long cents) {
        return I18n.get("realms_economy.exchange.price", cents / 100, String.format("%02d", cents % 100));
    }

    private static int tone(long v) { return v > 0 ? Ui.GREEN : v < 0 ? Ui.RED : Ui.INK_SOFT; }

    private static String signed(long v) { return (v > 0 ? "+" : "") + money(v); }

    private ExchangeSnapshot.View view() { return menu.view(); }

    /** Prehľad zo servera. */
    public void refreshView() {
        if (view() != null && (!view().draft.isEmpty() || bondTab() && view().message.isEmpty())) {
            // Odpoveď na záujem investorov ani odhad klientov nesmie zobrať kurzor z políčka so sumou.
            refresh();
            return;
        }
        statusHidden = false;
        confirm = false;
        rebuildWidgets();
    }

    // ---------------------------------------------------------------- výber

    private Stock stock() {
        ExchangeSnapshot.View v = view();
        if (v == null || v.stocks.isEmpty()) return null;
        for (Stock s : v.stocks) if (s.id().equals(stock)) return s;
        return v.stocks.getFirst();
    }

    private Fund fund() {
        ExchangeSnapshot.View v = view();
        if (v == null || v.funds.isEmpty()) return null;
        for (Fund f : v.funds) if (f.id().equals(fund)) return f;
        return v.funds.getFirst();
    }

    private List<Firm> firms(boolean investment) {
        List<Firm> out = new ArrayList<>();
        if (view() != null) for (Firm f : view().firms) if (!investment || f.investment()) out.add(f);
        return out;
    }

    private Firm firm() {
        List<Firm> all = firms(false);
        for (Firm f : all) if (f.id().equals(firm)) return f;
        // Firma, o ktorú sa bojuje, má prednosť.
        for (Firm f : all) if (view().takeovers.stream().anyMatch(t -> t.id().equals(f.id()))) return f;
        return all.isEmpty() ? null : all.getFirst();
    }

    /** Investičná spoločnosť hráča (spravuje sa prvá; ďalšie sa vyberú v záložke Moja firma). */
    private Firm company() {
        List<Firm> all = firms(true);
        for (Firm f : all) if (f.id().equals(firm)) return f;
        return all.isEmpty() ? null : all.getFirst();
    }

    private Fund managed() {
        Firm c = company();
        if (c == null || manageType >= MANAGE_BROKER) return null;
        String id = c.id() + "_" + FundType.values()[manageType].key();
        for (Fund f : view().funds) if (f.id().equals(id)) return f;
        return null;
    }

    /** Fond vybraný v portfóliu; {@code null} = ukazuje sa rozdelenie peňazí. */
    private Fund held() {
        if (view() != null) for (Fund f : view().funds) if (f.id().equals(held) && f.value() > 0) return f;
        return null;
    }

    public void selectHeld(String id) { held = id; changed(); }
    public void selectStock(String id) { stock = id; changed(); }
    public void selectFund(String id) { fund = id; changed(); }
    public void selectFirm(String id) { firm = id; firmList = false; changed(); }

    /** Obrana pri prevzatí: dokúpiť, požiadať spojenca, dividenda, prijať ponuku. */
    public static final int DEFEND_BUY = 0, DEFEND_ALLY = 1, DEFEND_DIVIDEND = 2, DEFEND_SELL = 3;
    private int defence;
    private boolean firmList;

    public void selectDefence(int i) { defence = i; changed(); }

    /** Ponuka na prevzatie vybranej firmy; má prednosť pred zoznamom firiem, kým sa hráč k zoznamu nevráti. */
    private ExchangeSnapshot.Takeover takeover() {
        Firm f = firm();
        if (f == null || firmList) return null;
        for (ExchangeSnapshot.Takeover t : view().takeovers) if (t.id().equals(f.id())) return t;
        return null;
    }
    public void selectManaged(int type) { manageType = type; field = 0; closing = -1; changed(); }

    private boolean bondTab() { return bonds && !menu.isRemote() && (tab() == TAB_FUNDS || tab() == TAB_FIRM); }

    public void showBonds(boolean on) {
        bonds = on;
        changed();
    }

    String chosenFirm() { return firm; }

    BondPages bondPages() { return bondPages; }

    public void pickBond(int i) { bondPages.pickBond(i); }

    /** Prestaví tlačidlá a nechá napísanú sumu. */
    void rebuild() {
        statusHidden = true;
        rebuildWidgets();
    }

    UiButton act(int w, Component text, Runnable action) { return primary(w, text, action); }

    void small(int x, int y, int w, Component text, boolean on, Runnable action) {
        button(x, y, w, 16, text, on ? UiButton.Kind.CHOSEN : UiButton.Kind.SECONDARY, action);
    }

    /** Prepínač „Dlhopisy“ vpravo pri nadpise ľavej strany. */
    private void bondSwitch(GuiGraphicsExtractor g) {
        String text = BondPages.tr(bonds ? tab() == TAB_FUNDS ? "to_funds" : "to_shares" : "to_bonds").getString();
        int w = Ui.width(font, text);
        row(g, LX1 - w - 2, 37, w + 4, 12, false, () -> showBonds(!bonds));
        Ui.textRight(g, font, text, LX1, 38, Ui.STAMP);
    }

    void changed() {
        typed = "";
        confirm = false;
        statusHidden = true;
        rebuildWidgets();
    }

    /** Napíše hodnotu do políčka (aj pre scenár screenshotov). */
    public void type(String value) {
        typed = value;
        if (box != null) box.setValue(value);
        refresh();
    }

    void send(int action, String id, String target, int a, long amount) {
        ClientPacketDistributor.sendToServer(new ExchangeRequest(menu.containerId, action, id, target, a, amount));
    }

    long amount() {
        if (box == null || box.getValue().isEmpty()) return 0;
        long v = PlayerBankScreen.parse(box.getValue(), false);
        return v < 0 ? 0 : Math.min(v, AmountRequest.MAX);
    }

    // ---------------------------------------------------------------- rám

    @Override
    protected Skin skin() { return menu.isRemote() ? Skin.BOOK : Skin.EXCHANGE; }

    /** Obsah záložky podľa poradia: v knihe je na štvrtom mieste Maklér. */
    private int page(int tab) { return menu.isRemote() && tab == TAB_FIRM ? TAB_BROKER : tab; }

    @Override protected boolean ready() { return menu.view() != null; }

    @Override
    protected List<Component> tabs() {
        if (menu.isRemote()) return List.of(tr("tab.stocks"), tr("tab.funds"), tr("tab.portfolio"), tr("tab.broker"));
        return List.of(tr("tab.stocks"), tr("tab.funds"), tr("tab.portfolio"), tr("tab.firm"), tr("tab.manage"));
    }

    @Override
    protected void beforeTabChange(int from, int to) {
        typed = "";
        confirm = false;
        statusHidden = true;
        zones.clear();
    }

    @Override
    protected List<Chip> chips() {
        ExchangeSnapshot.View v = view();
        return v == null ? List.of() : List.of(new Chip(Component.literal(money(v.balance)), Ui.HEADER_TEXT));
    }

    @Override
    protected Status status() {
        ExchangeSnapshot.View v = view();
        if (v == null) return new Status(Component.translatable("realms_economy.counter.loading"), true);
        if (statusHidden || v.message.isEmpty()) return null;
        return new Status(Component.translatable(v.message, money(v.messageAmount)), v.messageOk);
    }

    @Override
    protected void initTab(int tab) {
        box = null;
        main = second = null;
        ExchangeSnapshot.View v = view();
        if (v == null) return;
        if (bondTab()) {
            if (tab == TAB_FIRM) bondPages.issueWidgets(v);
            else bondPages.buyWidgets(v);
            refresh();
            return;
        }
        switch (page(tab)) {
            case TAB_STOCKS -> {
                if (stock() == null) return;
                amountBox(RX0, BOX_Y, 52, 4);
                int[] quick = {10, 50, 100};
                for (int i = 0; i < quick.length; i++) {
                    int n = quick[i];
                    button(RX0 + 58 + i * 40, BOX_Y, 37, 16, Component.literal(Integer.toString(n)), UiButton.Kind.SECONDARY, () -> type(Integer.toString(n)));
                }
                main = primary(86, Component.empty(), () -> send(ExchangeRequest.BUY, stock().id(), "", 0, amount()));
                second = button(RX0 + 90, Ui.ACTION_Y, 86, Ui.ACTION_H, Component.empty(), UiButton.Kind.SECONDARY,
                        () -> send(ExchangeRequest.SELL, stock().id(), "", 0, amount()));
            }
            case TAB_FUNDS -> {
                if (fund() == null) return;
                amountBox(RX0, BOX_Y, 80, 9);
                main = primary(86, Component.empty(), () -> send(ExchangeRequest.INVEST, fund().id(), "", 0, amount()));
                second = button(RX0 + 90, Ui.ACTION_Y, 86, Ui.ACTION_H, Component.empty(), UiButton.Kind.SECONDARY,
                        () -> send(ExchangeRequest.REDEEM, fund().id(), "", 0, amount()));
            }
            case TAB_PORTFOLIO -> {
                Fund f = held();
                if (f == null) return;
                button(RX0, 69, 86, 16, tr("payout.pay"), f.payout() ? UiButton.Kind.CHOSEN : UiButton.Kind.SECONDARY,
                        () -> send(ExchangeRequest.PAYOUT, f.id(), "", 1, 0));
                button(RX0 + 90, 69, 86, 16, tr("payout.grow"), f.payout() ? UiButton.Kind.SECONDARY : UiButton.Kind.CHOSEN,
                        () -> send(ExchangeRequest.PAYOUT, f.id(), "", 0, 0));
                main = primary(PW_FUND, tr("payout.open"), () -> {
                    selectTab(TAB_FUNDS);
                    selectFund(f.id());
                });
                button(RX0 + PW_FUND + 4, Ui.ACTION_Y, RW - PW_FUND - 4, Ui.ACTION_H, tr("payout.back"), UiButton.Kind.SECONDARY, () -> selectHeld(""));
            }
            case TAB_FIRM -> {
                Firm f = firm();
                if (f == null) return;
                if (takeover() != null) {
                    if (defence == DEFEND_DIVIDEND) amountBox(RX0, 172, 80, 9);
                    main = primary(RW, Component.empty(), this::defend);
                    break;
                }
                amountBox(RX0, BOX_Y, 80, 9);
                if (f.listed()) {
                    main = primary(110, Component.empty(), () -> send(ExchangeRequest.DIVIDEND, f.id(), "", 0, amount()));
                    second = button(RX0 + 114, Ui.ACTION_Y, 62, Ui.ACTION_H, tr("firm.delist"), UiButton.Kind.SECONDARY,
                            () -> send(ExchangeRequest.DELIST, f.id(), "", 0, 0));
                } else {
                    main = primary(RW, Component.empty(), this::goPublic);
                }
            }
            case TAB_MANAGE -> {
                Firm c = company();
                if (c == null) return;
                if (manageType == MANAGE_BROKER) {
                    amountBox(RX0, 82, 60, 6);
                    box.setFilter(s -> s.matches(PlayerBankScreen.NUMBER));
                    button(RX0 + 66, 82, 110, 16, tr("manage.save"), UiButton.Kind.PRIMARY, () -> {
                        long fee = PlayerBankScreen.parse(typed, true);
                        typed = "";
                        if (fee != PlayerBankScreen.BAD) send(ExchangeRequest.BROKER_FEE, c.id(), "", 0, fee);
                    });
                } else if (manageType == MANAGE_DESK) {
                    ExchangeSnapshot.Desk d = desk();
                    if (d == null) return;
                    amountBox(RX0, 61, 60, 6);
                    box.setFilter(s -> s.matches(PlayerBankScreen.NUMBER));
                    button(RX0 + 66, 61, 110, 16, tr("manage.save"), UiButton.Kind.PRIMARY, () -> {
                        long fee = PlayerBankScreen.parse(typed, true);
                        typed = "";
                        if (fee != PlayerBankScreen.BAD) send(ExchangeRequest.DESK_FEE, c.id(), "", 0, fee);
                    });
                    for (int i = 0; i <= EmissionDesk.WORST; i++) {
                        int grade = i;
                        small(RX0 + i * 60, 92, 56, Component.literal(LedgerScreen.grade(i)), i == d.worst(), () -> send(ExchangeRequest.DESK_WORST, c.id(), "", 0, grade));
                    }
                } else if (manageType == MANAGE_BRANCH) {
                    ExchangeSnapshot.Branches b = branches();
                    if (b == null) return;
                    for (int i = 0; i < b.towns().size(); i++) {
                        ExchangeSnapshot.Town t = b.towns().get(i);
                        int city = i, y = 82 + i * TOWN_H;
                        if (t.nextCost() >= 0) {
                            button(RX0, y, t.level() > 0 ? 118 : RW, 16, tr(t.level() > 0 ? "branch.grow" : "branch.open", money(t.nextCost())), UiButton.Kind.PRIMARY, () -> {
                                closing = -1;
                                send(ExchangeRequest.BRANCH_OPEN, c.id(), "", city, 0);
                            });
                        }
                        if (t.level() > 0) button(RX0 + 122, y, RW - 122, 16, tr(closing == i ? "branch.sure" : "branch.close"), UiButton.Kind.SECONDARY, () -> {
                            boolean sure = closing == city;
                            closing = sure ? -1 : city;
                            if (sure) send(ExchangeRequest.BRANCH_CLOSE, c.id(), "", city, 0);
                            else changed();
                        });
                    }
                } else if (managed() == null) {
                    main = primary(RW, tr("manage.open"), () -> send(ExchangeRequest.CREATE_FUND, c.id(), "", manageType, 0));
                } else {
                    amountBox(RX0, fieldBoxY(), 60, 6);
                    box.setFilter(s -> s.matches(PlayerBankScreen.NUMBER));
                    button(RX0 + 66, fieldBoxY(), 110, 16, tr("manage.save"), UiButton.Kind.PRIMARY, this::saveField);
                }
            }
            default -> {
            }
        }
        refresh();
    }

    void amountBox(int x, int y, int w, int max) {
        box = addRenderableWidget(AmountInput.create(font, gx(x), gy(y), w, 16));
        box.setHint(Component.empty());
        box.setMaxLength(max);
        box.setValue(typed);
        box.setResponder(s -> {
            typed = s;
            confirm = false;
            asked = 0;
            refresh();
        });
    }

    /** Tiky od posledného písmena v poli poplatku; −1 = niet sa čo pýtať. */
    private int asked = -1;

    @Override
    protected void containerTick() {
        super.containerTick();
        if (asked < 0 || ++asked < 6) return;
        asked = -1;
        if (view() == null || page(tab()) != TAB_MANAGE || company() == null) return;
        ExchangeSnapshot.Offer o = offer();
        long fee = PlayerBankScreen.parse(typed, true);
        int at = manageField();
        if (o != null && at >= 0 && fee != PlayerBankScreen.BAD) send(ExchangeRequest.PREVIEW, o.id(), o.kind(), at, fee);
    }

    /** Ktorý poplatok sa práve píše; −1 = nastavenie, ktoré ľudí priamo nezaujíma. */
    private int manageField() {
        if (manageType == MANAGE_BROKER || manageType == MANAGE_DESK) return 0;
        Fund f = managed();
        int id = f == null ? -1 : settings(f).get(Math.min(field, settings(f).size() - 1)).id;
        return id < 4 ? id : -1;
    }

    /** Odhad klientov práve otvoreného fondu, makléra alebo emisií. */
    private ExchangeSnapshot.Offer offer() {
        Firm c = company();
        String kind = manageType == MANAGE_BROKER ? "broker" : manageType == MANAGE_DESK ? "desk" : "fund";
        String id = kind.equals("fund") ? managed() == null ? "" : managed().id() : c == null ? "" : c.id();
        for (ExchangeSnapshot.Offer o : view().offers) if (o.id().equals(id) && o.kind().equals(kind)) return o;
        return null;
    }

    /** Koľko ľudí by prišlo: pri písaní pre napísané číslo, inak pre dnešnú ponuku. */
    private int expected(ExchangeSnapshot.Offer o) { return drafted(o) ? view().draftClients : o.clients(); }

    private boolean drafted(ExchangeSnapshot.Offer o) {
        return view().draft.equals(o.id() + "/" + o.kind()) && view().draftField == manageField() && view().draftValue == PlayerBankScreen.parse(typed, true);
    }

    /** Najlepšia zmena poplatku; kliknutím sa vyplní do poľa. */
    private void tip(GuiGraphicsExtractor g, ExchangeSnapshot.Offer o, int y) {
        if (o == null) return;
        if (o.field() < 0) {
            Ui.text(g, font, tr("manage.tip_none"), RX0, y, RW, Ui.INK_SOFT);
            return;
        }
        String better = tr(o.kind().equals("desk") ? "manage.tip_share" : "manage.tip_people", o.better()).getString();
        String what = tr("manage." + (o.kind().equals("fund") ? List.of("entry", "manage", "perf", "exit").get(o.field()) : "fee")).getString();
        row(g, RX0 - 2, y - 1, RW + 4, 11, false, () -> {
            if (o.kind().equals("fund")) selectField(o.field());
            type(new java.math.BigDecimal(o.value()).movePointLeft(2).stripTrailingZeros().toPlainString().replace('.', ','));
        });
        Ui.text(g, font, tr("manage.tip", what, percent(o.value())), RX0, y, RW - Ui.width(font, better, Ui.BOLD) - 6, Ui.STAMP);
        Ui.boldRight(g, font, better, RX1, y, Ui.GREEN);
    }

    /** Vstup na burzu sa potvrdzuje druhým kliknutím (poplatok a predaj časti firmy). */
    public void goPublic() {
        if (!confirm) {
            confirm = true;
            refresh();
            return;
        }
        send(ExchangeRequest.LIST, firm().id(), "", 0, floatShares());
    }

    private void refresh() {
        ExchangeSnapshot.View v = view();
        if (v == null || main == null) return;
        if (bondTab()) {
            if (tab() == TAB_FIRM) bondPages.refreshIssue(v);
            else bondPages.refreshBuy(v);
            return;
        }
        long n = amount();
        switch (page(tab())) {
            case TAB_STOCKS -> {
                Stock s = stock();
                long cost = Math.max(1, (n * s.price() * (10_000 + v.spreadBps) + 999_999) / 1_000_000);
                long proceeds = n * s.price() * (10_000 - v.spreadBps) / 1_000_000;
                if (v.remote) {
                    // Pokyn: dnešná cena je len odhad, k nej poplatok makléra.
                    cost += (cost * v.brokerBps + 9_999) / 10_000;
                    proceeds -= Math.min(proceeds, (proceeds * v.brokerBps + 9_999) / 10_000);
                }
                main.setMessage(n > 0 ? tr(v.remote ? "buy_about" : "buy_for", money(cost)) : tr("buy"));
                main.active = !s.halted() && n > 0 && n <= s.available() && cost <= v.balance;
                second.setMessage(n > 0 ? tr(v.remote ? "sell_about" : "sell_for", money(proceeds)) : tr("sell"));
                second.active = !s.halted() && n > 0 && n <= s.shares() && proceeds > 0;
            }
            case TAB_FUNDS -> {
                Fund f = fund();
                main.setMessage(tr("fund.invest"));
                main.active = n >= InvestMarket.MIN_INVEST && n <= v.balance;
                second.setMessage(n == 0 || n >= f.value() ? tr("fund.redeem_all") : tr("fund.redeem"));
                second.active = f.value() > 0;
            }
            case TAB_FIRM -> {
                Firm f = firm();
                if (takeover() != null) {
                    refreshDefence(v, f, takeover(), n);
                    return;
                }
                if (f.listed()) {
                    main.setMessage(tr("firm.pay_dividend"));
                    main.active = n > 0 && n <= f.balance();
                    second.active = f.shares() == Listing.SHARES;
                } else {
                    main.setMessage(confirm ? tr("firm.confirm", money(v.listingFee)) : tr("firm.go_public"));
                    main.active = f.check() == 0 && floatShares() >= minFloat(v) && floatShares() <= Listing.SHARES;
                }
            }
            default -> {
            }
        }
    }

    /** Pri vstupe na burzu hráč píše, koľko percent firmy predá; burza ráta v akciách (1 % = 10 akcií). */
    private long floatShares() { return amount() * Listing.SHARES / 100; }

    private static long minFloat(ExchangeSnapshot.View v) { return Listing.SHARES * v.listingFloatBps / 10_000; }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (box != null && AmountInput.consumesKey(box, event)) return true;
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            double mx = event.x() - leftPos;
            double my = event.y() - topPos;
            for (Zone z : List.copyOf(zones)) {
                if (z.has(mx, my)) {
                    z.action.run();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    // ---------------------------------------------------------------- kreslenie

    void row(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean selected, Runnable action) {
        Zone z = new Zone(x, y, w, h, action);
        zones.add(z);
        if (selected) Ui.selected(g, x, y, x + w, y + h);
        else if (z.has(mouseX() - leftPos, mouseY() - topPos)) g.fill(x, y, x + w, y + h, Ui.HOVER);
    }

    private void check(GuiGraphicsExtractor g, int x, int y, int w, Component text, boolean on, Runnable action) {
        row(g, x, y - 1, w, 11, false, action);
        g.fill(x + 1, y + 1, x + 8, y + 8, Ui.INK_SOFT);
        g.fill(x + 2, y + 2, x + 7, y + 7, Ui.PAPER_HI);
        if (on) g.fill(x + 3, y + 3, x + 6, y + 6, Ui.STAMP);
        Ui.text(g, font, text, x + 11, y, w - 11, on ? Ui.INK : Ui.INK_SOFT);
    }

    void kv(GuiGraphicsExtractor g, Component label, String value, int x0, int x1, int y, int color) {
        int vw = Ui.width(font, value, Ui.BOLD);
        Ui.text(g, font, label, x0, y, x1 - x0 - vw - 5, Ui.INK_SOFT);
        Ui.boldRight(g, font, value, x1, y, color);
    }

    /** Riadok „ďalšie » 1/2“ pod zoznamom; vráti použitú stranu. */
    int pager(GuiGraphicsExtractor g, int page, int count, int rows, int y, java.util.function.IntConsumer turn) {
        int pages = Math.max(1, (count + rows - 1) / rows);
        int p = Math.floorMod(page, pages);
        if (pages > 1) {
            row(g, LX0 - 2, y - 1, Ui.PAGE_W + 4, 11, false, () -> turn.accept((p + 1) % pages));
            Ui.text(g, font, tr("more", p + 1, pages), LX0, y, Ui.PAGE_W, Ui.STAMP);
        }
        return p;
    }

    private static Component sector(int i) { return Component.translatable("realms_economy.npc.sector." + Sector.values()[i].key()); }

    private static Component style(int i) { return Component.translatable("realms_economy.npc.style." + FirmStyle.values()[i].key()); }

    private static Component fundName(int type) { return Component.translatable(FundType.values()[type].translationKey()); }

    /** Krátke meno NPC firmy do úzkych stĺpcov; hráčske firmy majú len jedno meno. */
    private static Component shortName(Stock s) { return Component.translatable(s.npc() ? s.name() + ".short" : s.name()); }

    private static Component manager(Fund f) { return f.company().isEmpty() ? tr("fund.city") : Component.literal(f.company()); }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        zones.clear();
        ExchangeSnapshot.View v = view();
        if (v == null) return;
        if (!v.remote && (tab == TAB_FUNDS || tab == TAB_FIRM)) bondSwitch(g);
        if (bondTab()) {
            if (tab == TAB_FIRM) bondPages.drawIssue(g, font, v);
            else bondPages.drawBuy(g, font, v);
            return;
        }
        switch (page(tab)) {
            case TAB_STOCKS -> drawStocks(g, v);
            case TAB_FUNDS -> drawFunds(g, v);
            case TAB_PORTFOLIO -> drawPortfolio(g, v);
            case TAB_FIRM -> drawFirm(g, v);
            case TAB_BROKER -> drawBroker(g, v);
            default -> drawManage(g, v);
        }
    }

    private void drawStocks(GuiGraphicsExtractor g, ExchangeSnapshot.View v) {
        Stock sel = stock();
        if (sel == null) {
            Ui.wrap(g, font, tr("stocks.empty"), LX0, Ui.TOP, Ui.PAGE_W, Ui.INK_SOFT, 4);
            return;
        }
        Ui.label(g, font, tr("col.firm"), LX0, Ui.TOP, 80, Ui.INK_SOFT);
        Ui.labelRight(g, font, tr("col.price").getString(), LX1 - 48, Ui.TOP, Ui.INK_SOFT);
        Ui.labelRight(g, font, tr("col.day").getString(), LX1, Ui.TOP, Ui.INK_SOFT);
        stockPage = pager(g, stockPage, v.stocks.size(), STOCK_ROWS, Ui.TOP + 12 + STOCK_ROWS * 11, p -> stockPage = p);
        for (int i = 0; i < STOCK_ROWS && stockPage * STOCK_ROWS + i < v.stocks.size(); i++) {
            Stock s = v.stocks.get(stockPage * STOCK_ROWS + i);
            int y = Ui.TOP + 11 + i * 11;
            row(g, LX0 - 2, y - 1, Ui.PAGE_W + 4, 11, s == sel, () -> selectStock(s.id()));
            String p = s.halted() ? "–" : price(s.price());
            int room = Ui.PAGE_W - 48 - Ui.width(font, p) - 4;
            Component full = Component.translatable(s.name());
            Ui.text(g, font, Ui.width(font, full.getString()) <= room ? full : shortName(s), LX0, y, room, s.shares() > 0 ? Ui.STAMP : Ui.INK);
            Ui.textRight(g, font, p, LX1 - 48, y, Ui.INK);
            Ui.textRight(g, font, s.halted() ? "–" : change(s.day()), LX1, y, tone(s.day()));
        }
        Ui.rule(g, LX0, LX1, 200);
        long idx = v.index.isEmpty() ? 0 : v.index.getLast();
        kv(g, tr("index_today"), change(idx), LX0, LX1, 205, tone(idx));
        if (v.crisisBps != 0) Ui.text(g, font, tr(v.crisisBps < 0 ? "crisis" : "boom"), LX0, 217, Ui.PAGE_W, v.crisisBps < 0 ? Ui.RED : Ui.GREEN);

        Ui.label(g, font, tr("stock.kind", sector(sel.sector()), style(sel.style())), RX0, Ui.RTOP, RW, Ui.INK_SOFT);
        Ui.title(g, font, Component.translatable(sel.name()), RX0, Ui.RTOP + 10, RW, Ui.INK);
        if (sel.halted()) {
            Ui.wrap(g, font, tr("stock.waiting"), RX0, 52, RW, Ui.INK_SOFT, 3);
        } else {
            int w = Ui.big(g, font, price(sel.price()), RX0, 47, RW, Ui.INK);
            Ui.text(g, font, tr("stock.week", change(sel.week())), RX0 + w + 8, 53, RW - w - 8, tone(sel.week()));
            Ui.lineChart(g, sel.history(), RX0, 72, RX1, 116, Ui.STAMP, false);
        }
        long profit = sel.profits().isEmpty() ? 0 : sel.profits().getLast();
        kv(g, tr("stock.profit"), sel.profits().isEmpty() ? "–" : signed(profit), RX0, RX1, 121, tone(profit));
        kv(g, tr("stock.dividend"), money(sel.dividend()), RX0, RX1, 132, Ui.INK);
        kv(g, tr("stock.debt"), money(sel.debt()), RX0, RX1, 143, sel.debt() > 0 ? Ui.RED : Ui.INK);
        kv(g, tr("stock.owned"), tr("stock.owned_of", sel.shares(), sel.available()).getString(), RX0, RX1, 154, Ui.INK);
        Ui.label(g, font, tr("stock.count"), RX0, BOX_Y - 10, RW, Ui.INK_SOFT);
        if (v.remote && status() == null) Ui.text(g, font, tr("broker.tomorrow", percent(v.brokerBps)), RX0, Ui.STATUS_Y, RW, Ui.INK_SOFT);
    }

    private void drawFunds(GuiGraphicsExtractor g, ExchangeSnapshot.View v) {
        Fund sel = fund();
        if (sel == null) {
            Ui.wrap(g, font, tr("stocks.empty"), LX0, Ui.TOP, Ui.PAGE_W, Ui.INK_SOFT, 4);
            return;
        }
        fundPage = pager(g, fundPage, v.funds.size(), FUND_ROWS, Ui.TOP + 4 + FUND_ROWS * 25, p -> fundPage = p);
        for (int i = 0; i < FUND_ROWS && fundPage * FUND_ROWS + i < v.funds.size(); i++) {
            Fund f = v.funds.get(fundPage * FUND_ROWS + i);
            int y = Ui.TOP + i * 25;
            row(g, LX0 - 2, y - 1, Ui.PAGE_W + 4, 24, f == sel, () -> selectFund(f.id()));
            long r = fundReturn(f);
            String rs = change(r);
            Ui.bold(g, font, fundName(f.type()), LX0, y, Ui.PAGE_W - Ui.width(font, rs) - 6, Ui.INK);
            Ui.textRight(g, font, rs, LX1, y, tone(r));
            Ui.text(g, font, manager(f), LX0, y + 11, 104, Ui.INK_SOFT);
            Ui.textRight(g, font, f.value() > 0 ? money(f.value()) : tr("fund.risk_short", f.risk()).getString(), LX1, y + 11,
                    f.value() > 0 ? Ui.STAMP : Ui.INK_SOFT);
        }
        Ui.text(g, font, tr("fund.return_hint"), LX0, 218, Ui.PAGE_W, Ui.INK_SOFT);

        Ui.label(g, font, manager(sel), RX0, Ui.RTOP, RW, Ui.INK_SOFT);
        Ui.title(g, font, fundName(sel.type()), RX0, Ui.RTOP + 10, RW, Ui.INK);
        Ui.wrap(g, font, tr("fund.desc." + FundType.values()[sel.type()].key()), RX0, 48, RW, Ui.INK, 2);
        Ui.lineChart(g, sel.history(), RX0, 72, RX1, 102, 0xFF8FB4E0, false);
        Ui.text(g, font, tr("fund.risk"), RX0, 107, 60, Ui.INK_SOFT);
        for (int i = 1; i <= 7; i++) {
            int x = RX1 - 7 * 11 + (i - 1) * 11;
            int c = i > sel.risk() ? Ui.RAIL : sel.risk() <= 2 ? Ui.GREEN : sel.risk() <= 4 ? Ui.BRASS_DARK : Ui.RED;
            g.fill(x, 107, x + 9, 115, Ui.INK_SOFT);
            g.fill(x + 1, 108, x + 8, 114, c);
        }
        kv(g, tr("fund.fee_entry"), percent(sel.entryBps()) + " / " + percent(sel.exitBps()), RX0, RX1, 119, Ui.INK);
        kv(g, tr("fund.fee_manage"), percent(sel.manageBps()) + " / " + percent(sel.perfBps()), RX0, RX1, 130, Ui.INK);
        FundType kind = FundType.values()[sel.type()];
        if (kind == FundType.BOND || kind == FundType.MIXED) kv(g, tr("fund.lent"), percent(sel.assets() <= 0 ? 0 : Math.min(10_000, sel.lent() * 10_000 / sel.assets())), RX0, RX1, 152, Ui.INK);
        kv(g, tr("fund.mine"), money(sel.value()), RX0, RX1, 141, sel.value() > 0 ? Ui.STAMP : Ui.INK);
        Ui.label(g, font, tr("fund.amount"), RX0, BOX_Y - 10, RW, Ui.INK_SOFT);
    }

    /** Zmena hodnoty podielu od začiatku histórie (najviac 28 dní). */
    private static long fundReturn(Fund f) {
        if (f.history().size() < 2) return 0;
        long first = f.history().getFirst();
        return first == 0 ? 0 : (f.nav() - first) * 10_000 / first;
    }

    private void drawPortfolio(GuiGraphicsExtractor g, ExchangeSnapshot.View v) {
        record Holding(Component name, long value, long gain, boolean on, Runnable open) {
        }
        List<Holding> all = new ArrayList<>();
        long stocks = 0, funds = 0, gain = 0;
        for (Stock s : v.stocks) {
            if (s.shares() <= 0) continue;
            long value = s.shares() * s.price() / 100;
            stocks += value;
            // Akcie, ktoré hráč dostal ako zakladateľ, nemajú kúpnu cenu – zisk sa pri nich neráta.
            long g0 = s.cost() > 0 ? value - s.cost() : 0;
            gain += g0;
            all.add(new Holding(shortName(s), value, g0, false, () -> {
                selectTab(TAB_STOCKS);
                selectStock(s.id());
            }));
        }
        for (Fund f : v.funds) {
            if (f.value() <= 0) continue;
            funds += f.value();
            gain += f.value() - f.cost();
            all.add(new Holding(fundName(f.type()), f.value(), f.value() - f.cost(), f == held(), () -> selectHeld(f.id())));
        }
        Ui.label(g, font, tr("portfolio.value"), LX0, Ui.TOP, Ui.PAGE_W, Ui.INK_SOFT);
        Ui.big(g, font, money(stocks + funds), LX0, Ui.TOP + 10, Ui.PAGE_W, Ui.INK);
        kv(g, tr("portfolio.gain"), signed(gain), LX0, LX1, 84, tone(gain));
        Ui.rule(g, LX0, LX1, 97);
        if (all.isEmpty()) Ui.wrap(g, font, tr("portfolio.empty"), LX0, 104, Ui.PAGE_W, Ui.INK_SOFT, 5);
        holdingPage = pager(g, holdingPage, all.size(), HOLDING_ROWS, 104 + HOLDING_ROWS * 12, p -> holdingPage = p);
        for (int i = 0; i < HOLDING_ROWS && holdingPage * HOLDING_ROWS + i < all.size(); i++) {
            Holding h = all.get(holdingPage * HOLDING_ROWS + i);
            int y = 103 + i * 12;
            row(g, LX0 - 2, y - 1, Ui.PAGE_W + 4, 12, h.on, h.open);
            Ui.text(g, font, h.name, LX0, y, Ui.PAGE_W - 46 - Ui.width(font, money(h.value)) - 4, Ui.INK);
            Ui.textRight(g, font, money(h.value), LX1 - 46, y, Ui.INK);
            Ui.textRight(g, font, signed(h.gain), LX1, y, tone(h.gain));
        }

        if (held() != null) {
            drawPayout(g, v, held());
            return;
        }
        Ui.label(g, font, tr("portfolio.split"), RX0, Ui.RTOP, RW, Ui.INK_SOFT);
        long total = Math.max(1, v.balance + stocks + funds);
        long[] parts = {v.balance, stocks, funds};
        int[] colors = {Ui.BRASS_DARK, Ui.STAMP, 0xFF8FB4E0};
        String[] keys = {"portfolio.cash", "portfolio.stocks", "portfolio.funds"};
        for (int i = 0; i < 3; i++) {
            int y = 38 + i * 30;
            kv(g, tr(keys[i]), money(parts[i]), RX0, RX1, y, Ui.INK);
            Ui.bar(g, RX0, y + 12, RW, 9, parts[i] / (double) total, colors[i]);
        }
        Ui.rule(g, RX0, RX1, 132);
        Ui.wrap(g, font, tr("portfolio.hint"), RX0, 139, RW, Ui.INK_SOFT, 7);
    }

    /** Čo sa deje s výnosom fondu a koľko z obchodov hráča sa smie premietnuť do cien pre fondy. */
    private void drawPayout(GuiGraphicsExtractor g, ExchangeSnapshot.View v, Fund f) {
        Ui.label(g, font, fundName(f.type()), RX0, Ui.RTOP, RW, Ui.INK_SOFT);
        int w = Ui.big(g, font, signed(f.dayGain()), RX0, 33, RW, tone(f.dayGain()));
        Ui.text(g, font, f.comingHours() >= 0 ? tr("payout.coming", f.comingHours()) : tr("payout.today"), RX0 + w + 7, 39, RW - w - 7, Ui.INK_SOFT);
        Ui.label(g, font, tr("payout.what"), RX0, 58, RW, Ui.INK_SOFT);
        Ui.wrap(g, font, tr(f.payout() ? "payout.pay_hint" : "payout.grow_hint"), RX0, 89, RW, Ui.INK_SOFT, 3);
        Ui.rule(g, RX0, RX1, 126);
        Ui.label(g, font, tr("payout.influence"), RX0, 131, RW, Ui.INK_SOFT);
        kv(g, tr("payout.my_share"), percent(v.influenceBps), RX0, RX1, 142, v.influenceBps > v.influenceCapBps ? Ui.RED : Ui.INK);
        Ui.bar(g, RX0, 154, RW, 7, Math.min(1, v.influenceBps / 10_000.0), v.influenceBps > v.influenceCapBps ? Ui.RED : Ui.GREEN);
        int cap = RX0 + RW * v.influenceCapBps / 10_000;
        g.fill(cap, 152, cap + 2, 163, Ui.INK);
        Ui.wrap(g, font, tr("payout.influence_hint", percent(v.influenceCapBps)), RX0, 166, RW, Ui.INK_SOFT, 3);
    }

    private static Component brokerName(String name) { return name.isEmpty() ? tr("fund.city") : Component.literal(name); }

    /** Vľavo makléri s poplatkom (klik = vybrať), vpravo moje pokyny od najnovšieho. */
    private void drawBroker(GuiGraphicsExtractor g, ExchangeSnapshot.View v) {
        brokerPage = pager(g, brokerPage, v.brokers.size(), BROKER_ROWS, Ui.TOP + 2 + BROKER_ROWS * 23, p -> brokerPage = p);
        for (int i = 0; i < BROKER_ROWS && brokerPage * BROKER_ROWS + i < v.brokers.size(); i++) {
            ExchangeSnapshot.Broker b = v.brokers.get(brokerPage * BROKER_ROWS + i);
            boolean mine = b.id().equals(v.broker);
            int y = Ui.TOP + i * 23;
            row(g, LX0 - 2, y - 1, Ui.PAGE_W + 4, 22, mine, () -> {
                statusHidden = false;
                send(ExchangeRequest.BROKER, b.id(), "", 0, 0);
            });
            Ui.bold(g, font, brokerName(b.name()), LX0, y, Ui.PAGE_W - 48, Ui.INK);
            Ui.textRight(g, font, percent(b.feeBps()), LX1, y, Ui.INK);
            Ui.text(g, font, tr(mine ? "broker.mine" : "broker.choose"), LX0, y + 10, Ui.PAGE_W, mine ? Ui.GREEN : Ui.INK_SOFT);
        }
        Ui.wrap(g, font, tr("broker.hint"), LX0, 196, Ui.PAGE_W, Ui.INK_SOFT, 3);

        Ui.label(g, font, tr("broker.orders"), RX0, Ui.RTOP, RW, Ui.INK_SOFT);
        if (v.orders.isEmpty()) Ui.wrap(g, font, tr("broker.no_orders"), RX0, 38, RW, Ui.INK_SOFT, 5);
        for (int i = 0; i < Math.min(ORDER_ROWS, v.orders.size()); i++) {
            ExchangeSnapshot.Order o = v.orders.get(i);
            int y = 36 + i * 26;
            boolean pending = o.doneDay() < 0;
            boolean ok = o.refusal() == 0;
            String right = pending || !ok ? "" : signed(o.buy() ? -o.amount() : o.amount());
            Ui.bold(g, font, tr(o.buy() ? "broker.buy" : "broker.sell", o.shares(), Component.translatable(o.npc() ? o.name() + ".short" : o.name())),
                    RX0, y, RW - Ui.width(font, right) - 6, Ui.INK);
            Ui.textRight(g, font, right, RX1, y, tone(o.buy() ? -1 : 1));
            if (pending) {
                String cancel = tr("broker.cancel").getString();
                int w = Ui.width(font, cancel);
                Ui.text(g, font, tr("broker.waiting"), RX0, y + 11, RW - w - 8, Ui.INK_SOFT);
                row(g, RX1 - w - 2, y + 10, w + 4, 11, false, () -> {
                    statusHidden = false;
                    send(ExchangeRequest.CANCEL_ORDER, "", "", 0, o.id());
                });
                Ui.textRight(g, font, cancel, RX1, y + 11, Ui.STAMP);
            } else {
                Ui.text(g, font, ok ? tr("broker.done", o.doneDay(), money(o.fee())) : Component.translatable(
                        InvestMarket.Refusal.values()[o.refusal()].translationKey()), RX0, y + 11, RW, ok ? Ui.GREEN : Ui.RED);
            }
        }
    }

    private void defend() {
        ExchangeSnapshot.Takeover t = takeover();
        if (t == null) return;
        switch (defence) {
            case DEFEND_BUY -> send(ExchangeRequest.BUY, t.id(), "", 0, t.buy());
            case DEFEND_ALLY -> send(ExchangeRequest.ALLY, t.id(), "", 0, 0);
            case DEFEND_DIVIDEND -> send(ExchangeRequest.DIVIDEND, t.id(), "", 0, amount());
            default -> {
                if (!confirm) {
                    confirm = true;
                    refresh();
                } else send(ExchangeRequest.TENDER, t.id(), "", 0, 0);
            }
        }
    }

    private void refreshDefence(ExchangeSnapshot.View v, Firm f, ExchangeSnapshot.Takeover t, long n) {
        switch (defence) {
            case DEFEND_BUY -> {
                main.setMessage(t.buy() > 0 ? tr("takeover.buy", t.buy(), money(t.cost())) : tr(t.owners().getFirst().shares() * 2 > Listing.SHARES ? "takeover.majority" : "takeover.no_shares"));
                main.active = t.buy() > 0 && t.cost() <= v.balance;
            }
            case DEFEND_ALLY -> {
                main.setMessage(tr("takeover.ask"));
                main.active = !t.asked();
            }
            case DEFEND_DIVIDEND -> {
                main.setMessage(tr("firm.pay_dividend"));
                main.active = n > 0 && n <= f.balance();
            }
            default -> {
                main.setMessage(confirm ? tr("takeover.confirm") : tr("takeover.sell", money(t.mine() * t.price() / 100)));
                main.active = t.mine() > 0;
            }
        }
    }

    private void drawTakeover(GuiGraphicsExtractor g, ExchangeSnapshot.View v, Firm f, ExchangeSnapshot.Takeover t) {
        Ui.label(g, font, tr("takeover.owners", f.name()), LX0, Ui.TOP, Ui.PAGE_W, Ui.INK_SOFT);
        int[] color = {Ui.GREEN, Ui.RED, Ui.BRASS, 0xFF8FB4E0};
        g.fill(LX0, 65, LX1, 79, Ui.INK);
        long before = 0;
        for (int i = 0; i < t.owners().size(); i++) {
            long shares = t.owners().get(i).shares();
            int from = LX0 + 1 + (int) (before * (Ui.PAGE_W - 2) / Listing.SHARES);
            before += shares;
            int to = LX0 + 1 + (int) (before * (Ui.PAGE_W - 2) / Listing.SHARES);
            if (to > from) g.fill(from, 66, before >= Listing.SHARES ? LX1 - 1 : Math.max(from, to - 1), 78, color[i]);
            kv(g, PowerText.word(t.owners().get(i).word()), percent(shares * 10_000 / Listing.SHARES), LX0, LX1, 84 + i * 12, i == 0 ? Ui.GREEN : i == 1 ? Ui.RED : Ui.INK);
        }
        Ui.rule(g, LX0, LX1, 135);
        Ui.label(g, font, tr("takeover.can"), LX0, 140, Ui.PAGE_W, Ui.INK_SOFT);
        for (int i = 0; i < 4; i++) {
            int at = i;
            check(g, LX0, 152 + i * 12, Ui.PAGE_W, tr("takeover.do." + i), defence == i, () -> selectDefence(at));
        }
        if (firms(false).size() > 1) {
            row(g, LX0 - 2, 209, Ui.PAGE_W + 4, 12, false, () -> {
                firmList = true;
                changed();
            });
            Ui.text(g, font, tr("takeover.others_firms"), LX0, 210, Ui.PAGE_W, Ui.STAMP);
        }
        Component bidder = PowerText.word(t.bidder());
        Ui.label(g, font, tr("takeover.wants", bidder), RX0, Ui.RTOP, RW, Ui.INK_SOFT);
        long market = 0;
        for (Stock s : v.stocks) if (s.id().equals(f.id())) market = s.price();
        int w = Ui.big(g, font, money(t.price() / 100), RX0, 33, RW, Ui.INK);
        Ui.text(g, font, tr("takeover.per_share", price(market)), RX0 + w + 7, 39, RW - w - 7, Ui.INK_SOFT);
        kv(g, tr("takeover.mine", t.mine()), money(t.mine() * t.price() / 100), RX0, RX1, 58, Ui.INK);
        kv(g, tr("takeover.until"), LedgerScreen.in(t.until() - v.day), RX0, RX1, 70, Ui.RED);
        long theirs = t.owners().get(1).shares();
        kv(g, tr("takeover.missing"), percent(Math.ceilDiv(Math.max(0, Listing.SHARES / 2 + 1 - theirs) * 100, Listing.SHARES) * 100), RX0, RX1, 82, Ui.INK);
        Ui.rule(g, RX0, RX1, 97);
        switch (defence) {
            case DEFEND_ALLY -> {
                Ui.label(g, font, tr("takeover.ally"), RX0, 102, RW, Ui.INK_SOFT);
                Ui.wrap(g, font, t.asked() ? tr("takeover.ally_asked", PowerText.word(t.ally())) : tr("takeover.ally_hint", percent(t.help() * 100L)), RX0, 114, RW, Ui.INK_SOFT, 5);
            }
            case DEFEND_DIVIDEND -> {
                Ui.label(g, font, tr("firm.dividend_amount"), RX0, 102, RW, Ui.INK_SOFT);
                Ui.wrap(g, font, tr("takeover.dividend_hint", money(f.balance())), RX0, 114, RW, Ui.INK_SOFT, 5);
            }
            default -> {
                Ui.label(g, font, tr("takeover.why"), RX0, 102, RW, Ui.INK_SOFT);
                Ui.wrap(g, font, tr("takeover.why_text", percent(v.offerBps)), RX0, 114, RW, Ui.INK_SOFT, 5);
            }
        }
        if (defence != DEFEND_DIVIDEND) Ui.wrap(g, font, tr("takeover.private"), RX0, 174, RW, Ui.STAMP, 2);
    }

    private void drawFirm(GuiGraphicsExtractor g, ExchangeSnapshot.View v) {
        if (takeover() != null) {
            drawTakeover(g, v, firm(), takeover());
            return;
        }
        List<Firm> all = firms(false);
        if (all.isEmpty()) {
            Ui.wrap(g, font, tr("firm.none"), LX0, Ui.TOP, Ui.PAGE_W, Ui.INK_SOFT, 5);
            Ui.wrap(g, font, tr("firm.why", money(v.listingFee)), RX0, Ui.RTOP, RW, Ui.INK, 12);
            return;
        }
        Firm f = firm();
        for (int i = 0; i < Math.min(6, all.size()); i++) {
            Firm o = all.get(i);
            int y = Ui.TOP + i * 24;
            row(g, LX0 - 2, y - 1, Ui.PAGE_W + 4, 23, o == f, () -> selectFirm(o.id()));
            Ui.bold(g, font, Component.literal(o.name()), LX0, y, Ui.PAGE_W, Ui.INK);
            boolean wanted = v.takeovers.stream().anyMatch(t -> t.id().equals(o.id()));
            Ui.text(g, font, tr(wanted ? "firm.is_wanted" : o.listed() ? "firm.is_listed" : o.check() == 0 ? "firm.is_ready" : "firm.not_ready"), LX0, y + 11, Ui.PAGE_W,
                    wanted ? Ui.RED : o.listed() || o.check() == 0 ? Ui.GREEN : Ui.INK_SOFT);
        }
        Ui.wrap(g, font, tr("firm.rule"), LX0, 201, Ui.PAGE_W, Ui.INK_SOFT, 3);

        Ui.label(g, font, tr(f.listed() ? "firm.on_exchange" : "firm.conditions"), RX0, Ui.RTOP, RW, Ui.INK_SOFT);
        Ui.title(g, font, Component.literal(f.name()), RX0, Ui.RTOP + 10, RW, Ui.INK);
        if (f.listed()) {
            Ui.big(g, font, money(f.value()), RX0, 50, RW, Ui.INK);
            Ui.text(g, font, tr("firm.market_value"), RX0, 74, RW, Ui.INK_SOFT);
            kv(g, tr("firm.my_share"), percent(f.shares() * 10_000 / Listing.SHARES), RX0, RX1, 90, Ui.INK);
            kv(g, tr("firm.account"), money(f.balance()), RX0, RX1, 101, Ui.INK);
            Ui.wrap(g, font, tr("firm.dividend_hint"), RX0, 117, RW, Ui.INK_SOFT, 4);
            Ui.label(g, font, tr("firm.dividend_amount"), RX0, BOX_Y - 10, RW, Ui.INK_SOFT);
            return;
        }
        long good = f.profits().stream().filter(p -> p > 0).count();
        boolean reports = f.profits().size() >= v.listingReports && good >= v.listingProfitable;
        condition(g, 50, tr("firm.cond_form"), "", f.jointStock());
        condition(g, 62, tr("firm.cond_capital", money(v.listingCapital)), money(f.capital()), f.capital() >= v.listingCapital);
        condition(g, 74, tr("firm.cond_reports", v.listingReports, v.listingProfitable * 100 / v.listingReports), f.profits().isEmpty() ? "–" : good * 100 / f.profits().size() + " %", reports);
        condition(g, 86, tr("firm.cond_fee", money(v.listingFee)), "", f.balance() >= v.listingFee || f.check() == 0);
        Ui.rule(g, RX0, RX1, 100);
        long n = floatShares();
        kv(g, tr("firm.estimate"), f.profits().isEmpty() ? "–" : money(f.value()), RX0, RX1, 105, Ui.INK);
        kv(g, tr("firm.sold_part"), n > 0 ? percent(Math.min(n, Listing.SHARES) * 10_000 / Listing.SHARES) : "–", RX0, RX1, 116, Ui.INK);
        kv(g, tr("firm.i_get"), n > 0 ? money(proceeds(v, f, Math.min(n, Listing.SHARES))) : "–",
                RX0, RX1, 127, Ui.STAMP);
        Ui.wrap(g, font, tr("firm.float_hint", minFloat(v) * 100 / Listing.SHARES), RX0, 141, RW, Ui.INK_SOFT, 2);
        Ui.label(g, font, tr("firm.float"), RX0, BOX_Y - 10, RW, Ui.INK_SOFT);
    }

    /** Koľko dostane firma za {@code n} akcií; rovnaké pravidlo ako {@code InvestMarket.proceeds}. */
    private static long proceeds(ExchangeSnapshot.View v, Firm f, long n) {
        long byValue = n * f.value() / Listing.SHARES * (10_000 - v.spreadBps) / 10_000;
        long cash = Math.max(0, f.balance());
        return Math.min(Math.min(byValue, cash), n >= Listing.SHARES ? cash : cash * n / (Listing.SHARES - n));
    }

    private void condition(GuiGraphicsExtractor g, int y, Component text, String value, boolean ok) {
        g.fill(RX0, y + 1, RX0 + 7, y + 8, ok ? Ui.GREEN : Ui.RED);
        g.fill(RX0 + 1, y + 2, RX0 + 6, y + 3, 0x60FFFFFF);
        kv(g, text, value, RX0 + 11, RX1, y, ok ? Ui.GREEN : Ui.RED);
    }

    // ---------------------------------------------------------------- moje fondy

    /** Pole nastavenia: číslo na serveri ({@link ExchangeRequest#SET_FUND}), kľúč, hodnota. Percentá bez desatín majú {@code whole}. */
    private record Setting(int id, String key, long value, int kind) {
        static final int BPS = 0, PERCENT = 1, COUNT = 2;
    }

    private static List<Setting> settings(Fund f) {
        List<Setting> s = new ArrayList<>(List.of(new Setting(0, "entry", f.entryBps(), Setting.BPS), new Setting(1, "manage", f.manageBps(), Setting.BPS),
                new Setting(2, "perf", f.perfBps(), Setting.BPS), new Setting(3, "exit", f.exitBps(), Setting.BPS)));
        switch (FundType.values()[f.type()]) {
            case BOND -> s.add(new Setting(4, "mix_bond", f.mix(), Setting.PERCENT));
            case MIXED -> {
                s.add(new Setting(4, "mix_mixed", f.mix(), Setting.PERCENT));
                s.add(new Setting(5, "mix_stocks", f.mixStocks(), Setting.PERCENT));
            }
            case EQUITY -> {
                s.add(new Setting(4, "mix_equity", f.mix(), Setting.PERCENT));
                s.add(new Setting(10, "top", f.top(), Setting.COUNT));
            }
            default -> {
            }
        }
        return s;
    }

    private static String format(Setting s) {
        return switch (s.kind) {
            case Setting.BPS -> percent(s.value);
            case Setting.PERCENT -> s.value + " %";
            default -> s.value == 0 ? tr("manage.all").getString() : Long.toString(s.value);
        };
    }

    private int fieldBoxY() {
        Fund f = managed();
        return 52 + (f == null ? 0 : settings(f).size()) * 11 + 4;
    }

    public void selectField(int i) {
        field = i;
        typed = "";
        rebuildWidgets();
    }

    public void saveField() {
        Fund f = managed();
        if (f == null) return;
        Setting s = settings(f).get(Math.min(field, settings(f).size() - 1));
        long v = PlayerBankScreen.parse(typed, s.kind == Setting.BPS);
        if (v == PlayerBankScreen.BAD || v < 0 && s.id > 3) return;
        typed = "";
        send(ExchangeRequest.SET_FUND, f.id(), "", s.id, v);
    }

    /** Emisná služba vybranej investičnej spoločnosti. */
    private ExchangeSnapshot.Desk desk() {
        Firm c = company();
        if (c != null) for (ExchangeSnapshot.Desk d : view().desks) if (d.company().equals(c.id())) return d;
        return null;
    }

    private void drawDesk(GuiGraphicsExtractor g, ExchangeSnapshot.View v, ExchangeSnapshot.Desk d) {
        Ui.label(g, font, tr("desk.deals"), LX0, 147, Ui.PAGE_W, Ui.INK_SOFT);
        if (d.deals().isEmpty()) Ui.wrap(g, font, tr("desk.no_deals"), LX0, 156, Ui.PAGE_W, Ui.INK_SOFT, 4);
        for (int i = 0; i < Math.min(5, d.deals().size()); i++) {
            ExchangeSnapshot.Deal x = d.deals().get(i);
            int y = 156 + i * 11;
            boolean bad = x.status() == BondBook.DEFAULT || x.late();
            String side = bad ? tr("desk.unpaid").getString() : x.status() == BondBook.PAID ? tr("desk.paid").getString() : money(x.raised());
            Ui.text(g, font, PowerText.word(x.word()), LX0, y, Ui.PAGE_W - Ui.width(font, side) - 6, Ui.INK);
            Ui.textRight(g, font, side, LX1, y, bad ? Ui.RED : x.status() == BondBook.PAID ? Ui.GREEN : Ui.INK);
        }
        Ui.label(g, font, tr("manage.settings_broker"), RX0, Ui.RTOP, RW, Ui.INK_SOFT);
        Ui.title(g, font, tr("desk"), RX0, Ui.RTOP + 10, RW, Ui.INK);
        Ui.label(g, font, tr("desk.fee", percent(d.feeBps()), percent(EmissionDesk.FEE_MIN), percent(EmissionDesk.FEE_MAX)), RX0, 50, RW, d.feeBps() > EmissionDesk.FEE_MAX ? Ui.RED : Ui.INK_SOFT);
        Ui.label(g, font, tr("desk.worst"), RX0, 82, RW, Ui.INK_SOFT);
        Ui.rule(g, RX0, RX1, 112);
        kv(g, tr("desk.name"), percent(d.name() * 100L), RX0, RX1, 117, d.name() >= v.cityDeskName ? Ui.GREEN : Ui.INK);
        kv(g, tr("desk.city", percent(v.cityDeskBps)), percent(v.cityDeskName * 100L), RX0, RX1, 128, Ui.INK_SOFT);
        kv(g, tr("desk.count"), Integer.toString(d.count()), RX0, RX1, 139, Ui.INK);
        kv(g, tr("desk.volume"), money(d.volume()), RX0, RX1, 150, Ui.INK);
        kv(g, tr("desk.earned"), money(d.earned()), RX0, RX1, 161, d.earned() > 0 ? Ui.GREEN : Ui.INK);
        kv(g, tr("desk.defaults"), Integer.toString(d.defaults()), RX0, RX1, 172, d.defaults() > 0 ? Ui.RED : Ui.INK);
        ExchangeSnapshot.Offer o = offer();
        if (o != null) kv(g, tr(drafted(o) ? "manage.share_draft" : "manage.share"), expected(o) + " %", RX0, RX1, 183, Ui.INK);
        tip(g, o, 194);
        Ui.wrap(g, font, tr("desk.hint"), RX0, 206, RW, Ui.INK_SOFT, 1);
    }

    private static final int TOWN_H = 57;

    private ExchangeSnapshot.Branches branches() {
        Firm c = company();
        if (c != null) for (ExchangeSnapshot.Branches b : view().branches) if (b.company().equals(c.id())) return b;
        return null;
    }

    private void drawBranches(GuiGraphicsExtractor g, ExchangeSnapshot.View v, ExchangeSnapshot.Branches b) {
        Ui.label(g, font, tr("branch.keep"), LX0, 147, Ui.PAGE_W, Ui.INK_SOFT);
        FundType[] types = FundType.values();
        for (int i = -1; i < types.length; i++) {
            final int type = i;
            boolean open = i < 0;
            for (Fund f : v.funds) if (i >= 0 && f.id().equals(b.company() + "_" + types[i].key())) open = true;
            if (!open) continue;
            int slot = i + 1;
            check(g, LX0 + (slot % 2) * 88, 159 + slot / 2 * 11, 88, i < 0 ? tr("branch.keep_off") : tr("branch.type_" + types[i].key()), b.keep() == i,
                    () -> send(ExchangeRequest.KEEP, b.company(), "", type + 1, 0));
        }
        kv(g, tr("branch.own"), money(b.own()), LX0, LX1, 196, b.own() > 0 ? Ui.GREEN : Ui.INK);
        Ui.label(g, font, tr("manage.settings_broker"), RX0, Ui.RTOP, RW, Ui.INK_SOFT);
        Ui.title(g, font, tr("branch"), RX0, Ui.RTOP + 10, RW, Ui.INK);
        for (int i = 0; i < b.towns().size(); i++) {
            ExchangeSnapshot.Town t = b.towns().get(i);
            int y = 49 + i * TOWN_H;
            Ui.bold(g, font, Component.translatable(sk.realms.economy.finance.TradeBook.City.values()[i].translationKey()), RX0, y, 100, Ui.STAMP);
            Ui.textRight(g, font, tr(t.level() == 0 ? "branch.none" : "branch.level", t.level()).getString(), RX1, y, Ui.INK_SOFT);
            if (t.level() == 0) {
                kv(g, tr("branch.capacity"), money(t.nextCapacity()), RX0, RX1, y + 11, Ui.INK);
            } else {
                kv(g, tr("branch.deposits", t.clients()), money(t.deposits()), RX0, RX1, y + 11, Ui.GREEN);
                kv(g, tr("branch.upkeep"), money(t.upkeep()) + " / " + money(t.capacity()), RX0, RX1, y + 22, Ui.INK);
            }
        }
        Ui.wrap(g, font, tr("branch.hint"), RX0, 163, RW, Ui.INK_SOFT, 5);
    }

    private void drawManage(GuiGraphicsExtractor g, ExchangeSnapshot.View v) {
        Firm c = company();
        if (c == null) {
            Ui.wrap(g, font, tr("manage.none"), LX0, Ui.TOP, Ui.PAGE_W, Ui.INK_SOFT, 8);
            Ui.wrap(g, font, tr("manage.why"), RX0, Ui.RTOP, RW, Ui.INK, 12);
            return;
        }
        Ui.bold(g, font, Component.literal(c.name()), LX0, Ui.TOP - 2, Ui.PAGE_W, Ui.STAMP);
        FundType[] types = FundType.values();
        for (int i = 0; i < types.length; i++) {
            final int index = i;
            Fund f = null;
            for (Fund o : v.funds) if (o.id().equals(c.id() + "_" + types[i].key())) f = o;
            int y = 62 + i * 10;
            row(g, LX0 - 2, y + 1, Ui.PAGE_W + 4, 10, i == manageType, () -> selectManaged(index));
            Ui.text(g, font, fundName(i), LX0, y, 100, Ui.INK);
            Ui.textRight(g, font, f == null ? tr("manage.closed").getString() : money(f.assets()), LX1, y, f == null ? Ui.INK_SOFT : Ui.GREEN);
        }
        kv(g, tr("manage.earned"), money(c.earnedWeek()), LX0, LX1, 217, c.earnedWeek() > 0 ? Ui.GREEN : Ui.INK);
        long fee = 0;
        int brokerClients = 0;
        for (ExchangeSnapshot.Broker b : v.brokers) {
            if (!b.id().equals(c.id())) continue;
            fee = b.feeBps();
            brokerClients = b.clients();
        }
        row(g, LX0 - 2, 113, Ui.PAGE_W + 4, 10, manageType == MANAGE_BROKER, () -> selectManaged(MANAGE_BROKER));
        Ui.text(g, font, tr("manage.broker"), LX0, 112, 120, Ui.INK);
        Ui.textRight(g, font, percent(fee), LX1, 112, Ui.GREEN);
        ExchangeSnapshot.Desk desk = desk();
        row(g, LX0 - 2, 123, Ui.PAGE_W + 4, 10, manageType == MANAGE_DESK, () -> selectManaged(MANAGE_DESK));
        Ui.text(g, font, tr("desk"), LX0, 122, 120, Ui.INK);
        Ui.textRight(g, font, desk == null ? "–" : percent(desk.feeBps()), LX1, 122, Ui.GREEN);
        ExchangeSnapshot.Branches abroad = branches();
        row(g, LX0 - 2, 133, Ui.PAGE_W + 4, 10, manageType == MANAGE_BRANCH, () -> selectManaged(MANAGE_BRANCH));
        Ui.text(g, font, tr("branch"), LX0, 132, 120, Ui.INK);
        Ui.textRight(g, font, abroad == null ? "–" : money(abroad.towns().stream().mapToLong(ExchangeSnapshot.Town::deposits).sum()), LX1, 132, Ui.GREEN);
        Ui.rule(g, LX0, LX1, 144);
        if (manageType == MANAGE_BRANCH) {
            if (abroad != null) drawBranches(g, v, abroad);
            return;
        }
        if (manageType == MANAGE_DESK) {
            if (desk != null) drawDesk(g, v, desk);
            return;
        }
        if (manageType == MANAGE_BROKER) {
            Ui.label(g, font, tr("manage.settings_broker"), RX0, Ui.RTOP, RW, Ui.INK_SOFT);
            Ui.title(g, font, tr("manage.broker"), RX0, Ui.RTOP + 10, RW, Ui.INK);
            kv(g, tr("manage.broker_fee"), percent(fee), RX0, RX1, 47, Ui.INK);
            kv(g, tr("manage.broker_clients"), Integer.toString(brokerClients), RX0, RX1, 58, Ui.INK);
            Ui.label(g, font, tr(fee > InvestMarket.MAX_BROKER_BPS ? "manage.over" : "manage.broker_range", percent(InvestMarket.MAX_BROKER_BPS)), RX0, 71, RW, fee > InvestMarket.MAX_BROKER_BPS ? Ui.RED : Ui.INK_SOFT);
            ExchangeSnapshot.Offer o = offer();
            if (o != null) {
                Ui.label(g, font, tr(drafted(o) ? "manage.people_draft" : "manage.people"), RX0, 106, RW, Ui.INK_SOFT);
                Ui.big(g, font, tr("manage.people_value", expected(o)).getString(), RX0, 116, RW, expected(o) < brokerClients ? Ui.RED : Ui.GREEN);
                Ui.label(g, font, tr("manage.keep"), RX0, 138, RW, Ui.INK_SOFT);
                tip(g, o, 148);
            }
            Ui.wrap(g, font, tr("manage.broker_hint"), RX0, 166, RW, Ui.INK_SOFT, 5);
            return;
        }
        Fund f = managed();
        Ui.label(g, font, f == null ? tr("manage.not_open") : offer() == null ? tr("manage.settings", f.clients()) : tr(drafted(offer()) ? "manage.settings_draft" : "manage.settings_goal", f.clients(), expected(offer())), RX0, Ui.RTOP, RW, Ui.INK_SOFT);
        Ui.title(g, font, fundName(manageType), RX0, Ui.RTOP + 10, RW, Ui.INK);
        if (f == null) {
            Ui.wrap(g, font, tr("fund.desc." + types[manageType].key()), RX0, 52, RW, Ui.INK, 3);
            Ui.wrap(g, font, tr("manage.open_hint"), RX0, 92, RW, Ui.INK_SOFT, 6);
            return;
        }
        List<Setting> settings = settings(f);
        field = Math.min(field, settings.size() - 1);
        for (int i = 0; i < settings.size(); i++) {
            Setting s = settings.get(i);
            final int index = i;
            int y = 51 + i * 11;
            row(g, RX0 - 2, y - 1, RW + 4, 11, i == field, () -> selectField(index));
            kv(g, tr("manage." + s.key), format(s), RX0, RX1, y, s.id < 4 && s.value > InvestMarket.FUND_USUAL[s.id] ? Ui.RED : Ui.INK);
        }
        int below = fieldBoxY() + 24;
        FundType type = types[f.type()];
        if (type == FundType.EQUITY) {
            Ui.label(g, font, tr("manage.rule"), LX0, 146, Ui.PAGE_W, Ui.INK_SOFT);
            int cw = 88;
            boolean manual = !f.picks().isEmpty();
            check(g, LX0, 154, cw, tr("manage.whole"), f.wholeMarket(), () -> send(ExchangeRequest.SET_FUND, f.id(), "", 7, 1));
            for (int i = -1; i < Sector.values().length; i++) {
                final int s = i;
                check(g, LX0, 176 + i * 10, cw, i < 0 ? tr("manage.all_sectors") : sector(i), !f.wholeMarket() && !manual && f.sector() == i,
                        () -> send(ExchangeRequest.SET_FUND, f.id(), "", 8, s));
            }
            for (int i = -1; i < FirmStyle.values().length; i++) {
                final int s = i;
                check(g, LX0 + cw, 176 + i * 10, cw, i < 0 ? tr("manage.all_styles") : style(i), !f.wholeMarket() && !manual && f.style() == i,
                        () -> send(ExchangeRequest.SET_FUND, f.id(), "", 9, s));
            }
            Ui.label(g, font, tr("manage.picks"), RX0, below - 2, RW, Ui.INK_SOFT);
            for (int i = 0; i < Math.min(12, v.stocks.size()); i++) {
                Stock s = v.stocks.get(i);
                check(g, RX0 + (i % 2) * 89, below + 9 + i / 2 * 11, 87, shortName(s), f.picks().contains(s.id()),
                        () -> send(ExchangeRequest.PICK, f.id(), s.id(), 0, 0));
            }
        } else {
            Ui.wrap(g, font, tr("fund.desc." + type.key()), LX0, 146, Ui.PAGE_W, Ui.INK_SOFT, 4);
            if (type == FundType.MIXED) {
                check(g, RX0, below, RW, tr("manage.hedge"), f.hedge(), () -> send(ExchangeRequest.SET_FUND, f.id(), "", 6, f.hedge() ? 0 : 1));
                Ui.wrap(g, font, tr("manage.hedge_hint", 100 - f.mix() - f.mixStocks()), RX0, below + 14, RW, Ui.INK_SOFT, 3);
                tip(g, offer(), below + 52);
            } else {
                Ui.label(g, font, tr("manage.keep"), RX0, below, RW, Ui.INK_SOFT);
                tip(g, offer(), below + 11);
                Ui.wrap(g, font, tr("manage.fee_hint"), RX0, below + 26, RW, Ui.INK_SOFT, 3);
            }
        }
    }
}
