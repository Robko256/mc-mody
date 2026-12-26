package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.CommerceMenu;
import sk.realms.economy.net.CommerceRequest;
import sk.realms.economy.net.CommerceSnapshot.Stall;
import sk.realms.economy.net.CommerceSnapshot.View;

/** Súkromné trhovisko: Prehľad (stánky a zárobok), Poplatky, Predajcovia. Návštevník vidí stánky a pravidlá. */
public class MarketplaceScreen extends CommerceScreen {
    public static final int TAB_OVERVIEW = 0, TAB_FEES = 1, TAB_SELLERS = 2;
    private int page;
    private boolean storage;

    public MarketplaceScreen(CommerceMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "place"); }

    @Override
    protected Skin skin() { return Skin.MARKET; }

    @Override
    protected List<Component> tabs() {
        View v = view();
        if (v == null || !v.mine) return List.of(tr(v != null && v.name.isEmpty() ? "tab.new" : "tab.overview"));
        return List.of(tr("tab.overview"), tr("tab.fees"), tr("tab.sellers"));
    }

    @Override
    protected Component subtitle() { return view() == null || view().name.isEmpty() ? super.subtitle() : Component.literal(view().name); }

    @Override
    protected void widgets(int tab, View v) {
        if (v.name.isEmpty()) {
            openWidgets(v, CommerceRequest.OPEN_PLACE);
            return;
        }
        if (!v.mine) return;
        switch (tab) {
            case TAB_FEES -> {
                for (int i = 0; i <= 3; i++) {
                    int bps = i * 100;
                    button(LX0 + i * 31, 64, 28, 16, Component.literal(i + " %"), v.feeBps == bps ? UiButton.Kind.CHOSEN : UiButton.Kind.SECONDARY,
                            () -> send(CommerceRequest.FEE, "", 0, 0, bps));
                }
                ownPercent(LX0 + 124, 64, bps -> send(CommerceRequest.FEE, "", 0, 0, Math.min(bps, sk.realms.economy.commerce.PlaceBook.FEE_HARD)));
                button(RX0, 35, 86, 16, tr("rent"), storage ? UiButton.Kind.SECONDARY : UiButton.Kind.CHOSEN, () -> pick(() -> storage = false));
                button(RX0 + 90, 35, 86, 16, tr("storage"), storage ? UiButton.Kind.CHOSEN : UiButton.Kind.SECONDARY, () -> pick(() -> storage = true));
                amountBox(RX0, 176, 80, 5);
                main = primary(PW, tr("save"), () -> send(storage ? CommerceRequest.STORAGE : CommerceRequest.RENT, "", 0, 0, amount()));
            }
            case TAB_SELLERS -> {
                box = addRenderableWidget(new EditBox(font, gx(RX0), gy(176), PW, 16, tr("name")));
                box.setMaxLength(16);
                box.setValue(typed);
                box.setResponder(s -> {
                    typed = s;
                    refresh();
                });
                main = primary(PW, tr("invite"), () -> send(CommerceRequest.INVITE, box.getValue(), 0, 0, 0));
            }
            default -> {
            }
        }
    }

    @Override
    protected void refresh() {
        View v = view();
        if (main == null || !v.mine) return;
        if (tab() == TAB_FEES) main.active = !typed.isEmpty() && amount() != (storage ? v.storage : v.rent);
        if (tab() == TAB_SELLERS) {
            main.active = !typed.isBlank();
            main.setMessage(tr(v.invited.contains(typed.trim().toLowerCase(java.util.Locale.ROOT)) ? "uninvite" : "invite"));
        }
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        if (v.name.isEmpty()) {
            drawOpen(g, v);
            return;
        }
        switch (tab) {
            case TAB_FEES -> drawFees(g, v);
            case TAB_SELLERS -> drawSellers(g, v);
            default -> drawOverview(g, v);
        }
    }

    private void drawOverview(GuiGraphicsExtractor g, View v) {
        if (v.stalls.isEmpty()) empty(g, tr("no_stalls", v.radius));
        page = pager(g, page, v.stalls.size(), 6, Ui.TOP + 6 * 25, p -> page = p);
        for (int i = 0; i < 6 && page * 6 + i < v.stalls.size(); i++) {
            Stall s = v.stalls.get(page * 6 + i);
            boolean tenant = !s.tenant().isEmpty(), free = !tenant && s.mine() && v.mine;
            String note = tenant ? tr("tenant").getString() : free ? tr("rent_week", money(v.rent)).getString()
                    : s.goods().isEmpty() ? tr("nothing").getString() : String.join(", ", s.goods().stream().map(LedgerScreen::item).toList());
            two(g, Ui.TOP + i * 25, tenant ? npc(s.tenant()) : free ? tr("free").getString() : s.owner(), note,
                    v.mine && tenant ? money(s.week() + s.last()) : "", v.mine && s.owes() > 0 ? tr("owes", money(s.owes())).getString() : v.mine && tenant ? tr("two_weeks").getString() : "",
                    Ui.INK, s.owes() > 0 ? Ui.RED : Ui.INK_SOFT, false, () -> { });
        }
        if (!v.mine) {
            label(g, tr("rules"), RX0, Ui.RTOP);
            big(g, percent(v.feeBps), tr("fee_note"), 33, Ui.INK);
            right(g, tr("city_fee"), percent(v.cityFeeBps), 60, Ui.INK);
            right(g, tr("rent_label"), money(v.rent), 72, Ui.INK);
            right(g, tr("storage_label"), money(v.storage), 84, Ui.INK);
            Ui.rule(g, RX0, RX1, 99);
            Ui.wrap(g, font, tr(v.opened ? "open_all" : "open_invited"), RX0, 105, PW, Ui.INK, 3);
            Ui.wrap(g, font, tr("shared"), RX0, 142, PW, Ui.INK_SOFT, 5);
            return;
        }
        long[] sum = new long[5];
        for (int i = 0; i < 5; i++) sum[i] = v.lastWeek.get(i);
        long profit = sum[1] + sum[2] + sum[3] - sum[4];
        label(g, tr("earned"), RX0, Ui.RTOP);
        big(g, signed(profit), tr(profit < 0 ? "loss" : "profit"), 33, tone(profit));
        right(g, tr("turnover"), money(sum[0]), 60, Ui.INK);
        right(g, tr("fees"), money(sum[1]), 72, Ui.INK);
        right(g, tr("rents"), money(sum[2]), 84, Ui.INK);
        right(g, tr("storages"), money(sum[3]), 96, Ui.INK);
        right(g, tr("upkeep"), minus(sum[4]), 108, sum[4] > 0 ? Ui.RED : Ui.INK);
        Ui.rule(g, RX0, RX1, 123);
        label(g, tr("this_week"), RX0, 129);
        right(g, tr("turnover"), money(v.week.get(0)), 141, Ui.INK);
        right(g, tr("fees"), money(v.week.get(1)), 153, Ui.INK);
        Ui.wrap(g, font, tr("week_hint", days(7 - v.day % 7)), RX0, 170, PW, Ui.INK_SOFT, 3);
    }

    private void drawFees(GuiGraphicsExtractor g, View v) {
        label(g, tr("my_fee"), LX0, Ui.TOP);
        left(g, tr("city_fee"), percent(v.cityFeeBps), 88, Ui.INK);
        Ui.rule(g, LX0, LX1, 103);
        Ui.wrap(g, font, tr("fee_hint"), LX0, 109, PW, Ui.INK_SOFT, 7);
        label(g, tr("rent_storage"), RX0, Ui.RTOP);
        big(g, money(storage ? v.storage : v.rent), tr(storage ? "per_100" : "per_stall"), 60, Ui.INK);
        Ui.wrap(g, font, tr(storage ? "storage_hint" : "rent_hint"), RX0, 86, PW, Ui.INK_SOFT, 7);
        label(g, Component.translatable("realms_economy.finance.amount"), RX0, 165);
    }

    private void drawSellers(GuiGraphicsExtractor g, View v) {
        label(g, tr("who"), LX0, Ui.TOP);
        check(g, LX0, 66, PW, tr("who_all"), v.opened, () -> send(CommerceRequest.ACCESS, "", 1, 0, 0));
        check(g, LX0, 80, PW, tr("who_invited"), !v.opened, () -> send(CommerceRequest.ACCESS, "", 0, 0, 0));
        Ui.rule(g, LX0, LX1, 97);
        Ui.wrap(g, font, tr("who_hint"), LX0, 103, PW, Ui.INK_SOFT, 6);
        label(g, tr("invited"), RX0, Ui.RTOP);
        if (v.invited.isEmpty()) Ui.wrap(g, font, tr("nobody"), RX0, 36, PW, Ui.INK_SOFT, 3);
        for (int i = 0; i < Math.min(10, v.invited.size()); i++) {
            String name = v.invited.get(i);
            row(g, RX0 - 2, 35 + i * 12, PW + 4, 12, name.equals(typed), () -> type(name));
            Ui.text(g, font, name, RX0, 36 + i * 12, PW, Ui.INK);
        }
        label(g, tr("name"), RX0, 165);
    }
}
