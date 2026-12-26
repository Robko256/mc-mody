package sk.realms.economy.world;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import sk.realms.economy.commerce.PlaceBook;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.MarketRules;
import sk.realms.economy.core.TxResult;

/**
 * Herné operácie trhoviska pre hráča. Predaj berie tovar najprv zo skladu trhoviska, chýbajúce kusy z inventára:
 * tie sa najprv zničia a zapíšu do skladu (záznam), až potom sa obchoduje – všetko v jednom serverovom kroku, takže
 * tovar nikdy nie je naraz v inventári aj v zázname. Nepredané kusy ostanú v sklade (dajú sa vyzdvihnúť).
 * Kúpený tovar čaká v sklade, kým ho hráč nevyzdvihne (docs/economy/05, bod 4).
 */
public final class MarketService {
    private MarketService() {
    }

    public static MarketRules rules() {
        return EconomyConfig.marketRules();
    }

    private static MinecraftServer server(ServerPlayer p) {
        return p.level().getServer();
    }

    private static EconomyState state(ServerPlayer p) {
        return EconomyService.state(server(p));
    }

    public static CityMarket.Ctx ctx(ServerPlayer p) {
        MinecraftServer s = server(p);
        CityMarket.Ctx c = state(p).marketCtx(rules(), EconomyService.day(s), EconomyService.time(s));
        PlaceBook.Place place = place(p);
        return place == null ? c : c.at(CommerceService.state(s).places.venue(place));
    }

    public static Item item(String id) {
        Identifier key = Identifier.tryParse(sk.realms.economy.commerce.Wares.icon(id));
        if (key == null) return Items.AIR;
        return BuiltInRegistries.ITEM.getValue(key);
    }

    /** Názov tovaru; služby a nápoje, ktoré nie sú predmetom, majú vlastný. */
    public static net.minecraft.network.chat.Component name(String id) {
        return sk.realms.economy.commerce.Wares.intangible(id) ? net.minecraft.network.chat.Component.translatable(sk.realms.economy.commerce.Wares.nameKey(id)) : new ItemStack(item(id)).getHoverName();
    }

    /** Čistý tovar (bez vlastných mien, poškodenia a pod.) – len taký sa dá na trhu predať. */
    private static boolean plain(ItemStack stack, Item item) {
        return stack.is(item) && stack.getComponentsPatch().isEmpty();
    }

    public static long countInInventory(ServerPlayer p, Item item) {
        long n = 0;
        for (ItemStack stack : p.getInventory().getNonEquipmentItems()) if (plain(stack, item)) n += stack.getCount();
        return n;
    }

    static void removeFromInventory(ServerPlayer p, Item item, long units) {
        Inventory inv = p.getInventory();
        long left = units;
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack stack = inv.getItem(i);
            if (plain(stack, item)) {
                int n = (int) Math.min(left, stack.getCount());
                stack.shrink(n);
                left -= n;
            }
        }
        inv.setChanged();
    }

    /** Koľko kusov sa ešte zmestí do inventára (bez odhadzovania na zem). */
    static long space(ServerPlayer p, Item item) {
        Inventory inv = p.getInventory();
        int max = new ItemStack(item).getMaxStackSize();
        long free = 0;
        for (ItemStack stack : inv.getNonEquipmentItems()) {
            if (stack.isEmpty()) free += max;
            else if (plain(stack, item)) free += Math.max(0, Math.min(max, stack.getMaxStackSize()) - stack.getCount());
        }
        return free;
    }

    /** Súkromné trhovisko, pri ktorého stánku hráč stojí; {@code null} = mestské. */
    public static PlaceBook.@org.jspecify.annotations.Nullable Place place(ServerPlayer p) {
        return p.containerMenu instanceof sk.realms.economy.menu.MarketMenu m ? CommerceService.placeOfStall(server(p), m.where()) : null;
    }

    /** Prečo hráč pri tomto stánku predávať nemôže ({@code null} = môže). */
    private static EconomyService.Outcome closed(ServerPlayer p) {
        PlaceBook.Place place = place(p);
        if (place == null) return null;
        var c = FinanceService.ctx(server(p));
        String id = p.getUUID().toString();
        PlaceBook places = CommerceService.state(server(p)).places;
        for (PlaceBook.Stall s : place.stalls.values()) {
            if (s.owner.equals(id) && s.owes > 0 && !places.collect(c, place, s)) return new EconomyService.Outcome(false, "realms_economy.commerce.refusal.rent_owed", s.owes, 0);
        }
        return places.maySell(c, place, id, p.getGameProfile().name()) ? null : new EconomyService.Outcome(false, "realms_economy.commerce.refusal.not_invited", 0, 0);
    }

    /** Vloží predmety do inventára; volajúci si vopred overil miesto ({@link #space}). */
    static void give(ServerPlayer p, Item item, long units) {
        int max = new ItemStack(item).getMaxStackSize();
        for (long left = units; left > 0; ) {
            int n = (int) Math.min(left, max);
            p.getInventory().add(new ItemStack(item, n));
            left -= n;
        }
    }

    private static EconomyService.Outcome fail(TxResult.Reject reason) {
        return new EconomyService.Outcome(false, reason.translationKey(), 0, 0);
    }

    private static EconomyService.Outcome outcome(CityMarket.Result r, String key) {
        if (!r.ok()) return fail(r.reason());
        return new EconomyService.Outcome(true, key, r.amount(), (int) Math.min(Integer.MAX_VALUE, r.units()));
    }

    /** Presunie chýbajúce kusy z inventára do skladu (pred predajom). Vráti false, ak hráč tovar nemá. */
    private static boolean stock(ServerPlayer p, CityMarket market, String good, long units) {
        String owner = p.getUUID().toString();
        long need = units - market.warehouseOf(owner, good);
        if (need <= 0) return true;
        Item item = item(good);
        if (countInInventory(p, item) < need) return false;
        removeFromInventory(p, item, need);
        market.addToWarehouse(owner, good, need);
        return true;
    }

    private static MarketGood good(int index) {
        MarketRules r = rules();
        return index >= 0 && index < r.goods().size() ? r.goods().get(index) : null;
    }

    /** Okamžitý nákup (najlacnejšia ponuka: mesto alebo hráč). {@code limit} = najvyššia cena za kus v stotinách, 0 = bez limitu. */
    public static EconomyService.Outcome buy(ServerPlayer p, int goodIndex, long units, long limit) {
        MarketGood g = good(goodIndex);
        if (g == null) return fail(TxResult.Reject.NOT_ACCEPTED);
        Account account = EconomyService.account(p);
        CityMarket.Result r = state(p).market().buyNow(ctx(p), p.getUUID().toString(), account.id(), g.id(), units, limit > 0 ? limit : Long.MAX_VALUE);
        return outcome(r, "realms_economy.market.msg.bought");
    }

    /** Okamžitý predaj (najvyššia ponuka: výkup mesta alebo hráč). */
    public static EconomyService.Outcome sell(ServerPlayer p, int goodIndex, long units, long limit) {
        MarketGood g = good(goodIndex);
        if (g == null) return fail(TxResult.Reject.NOT_ACCEPTED);
        if (units <= 0 || units > CityMarket.MAX_UNITS) return fail(TxResult.Reject.NON_POSITIVE_AMOUNT);
        EconomyService.Outcome closed = closed(p);
        if (closed != null) return closed;
        CityMarket market = state(p).market();
        if (!stock(p, market, g.id(), units)) return fail(TxResult.Reject.NO_GOODS);
        Account account = EconomyService.account(p);
        CityMarket.Result r = market.sellNow(ctx(p), p.getUUID().toString(), account.id(), g.id(), units, Math.max(0, limit));
        return outcome(r, "realms_economy.market.msg.sold");
    }

    /** Limitná objednávka (časť sa môže vykonať hneď, zvyšok čaká v knihe). */
    public static EconomyService.Outcome order(ServerPlayer p, int goodIndex, CityMarket.Side side, long units, long price) {
        MarketGood g = good(goodIndex);
        if (g == null) return fail(TxResult.Reject.NOT_ACCEPTED);
        if (units <= 0 || units > CityMarket.MAX_UNITS || price <= 0) return fail(TxResult.Reject.NON_POSITIVE_AMOUNT);
        CityMarket market = state(p).market();
        String owner = p.getUUID().toString();
        if (market.ordersOf(owner).size() >= rules().maxOrders()) return fail(TxResult.Reject.ORDER_LIMIT);
        EconomyService.Outcome closed = side == CityMarket.Side.SELL ? closed(p) : null;
        if (closed != null) return closed;
        if (side == CityMarket.Side.SELL && !stock(p, market, g.id(), units)) return fail(TxResult.Reject.NO_GOODS);
        Account account = EconomyService.account(p);
        CityMarket.Result r = market.placeOrder(ctx(p), owner, account.id(), g.id(), side, units, price);
        if (!r.ok()) return fail(r.reason());
        String key = r.rested() == 0 ? (side == CityMarket.Side.BUY ? "realms_economy.market.msg.bought" : "realms_economy.market.msg.sold")
                : "realms_economy.market.msg.order_placed";
        long units1 = r.rested() == 0 ? r.units() : r.rested();
        return new EconomyService.Outcome(true, key, r.rested() == 0 ? r.amount() : price, (int) units1);
    }

    /** Sklad a zásoby nie sú v knihe – po každej akcii treba dáta sveta označiť na uloženie. */
    public static void markDirty(ServerPlayer p) {
        EconomySavedData.get(server(p)).setDirty();
    }

    public static EconomyService.Outcome cancel(ServerPlayer p, long orderId) {
        CityMarket.Result r = state(p).market().cancel(ctx(p), p.getUUID().toString(), orderId);
        return outcome(r, "realms_economy.market.msg.order_cancelled");
    }

    /** Vyzdvihne zo skladu tovar do inventára (koľko sa zmestí). */
    public static EconomyService.Outcome collect(ServerPlayer p, int goodIndex) {
        MarketGood g = good(goodIndex);
        if (g == null) return fail(TxResult.Reject.NOT_ACCEPTED);
        CityMarket market = state(p).market();
        String owner = p.getUUID().toString();
        if (market.warehouseOf(owner, g.id()) <= 0) return fail(TxResult.Reject.NO_GOODS);
        Item item = item(g.id());
        long room = space(p, item);
        if (room <= 0) return new EconomyService.Outcome(false, "realms_economy.market.msg.no_space", 0, 0);
        long taken = market.takeFromWarehouse(owner, g.id(), room);
        give(p, item, taken);
        return new EconomyService.Outcome(true, "realms_economy.market.msg.collected", 0, (int) taken);
    }
}
