package sk.realms.economy.world;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.economy.commerce.ShopBook;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.invest.Fund;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.invest.Listing;

/** Kapitoly sprievodcu pre Economy: od prvých eur po vlastnú banku. Každý krok sa pozná zo stavu sveta. */
public final class EconomyGuide {
    private EconomyGuide() {
    }

    public static void register() {
        Guide.add(new Guide.Chapter("realms_economy.guide.start", List.of(
                Guide.tip("where"),
                Guide.step("money", p -> EconomyService.account(p).balance() > 0 || !CompanyService.companiesOf(p).isEmpty()),
                Guide.step("card", p -> BankService.home(p).activeCard(p.getUUID().toString()) > 0).opens(p -> HubService.open(p, HubService.Target.CARD.ordinal(), "")),
                Guide.step("people", sk.realms.economy.mind.Minds::met),
                Guide.tip("cash"),
                Guide.tip("credit"),
                Guide.tip("notebook"),
                Guide.tip("time"))));
        Guide.add(new Guide.Chapter("realms_economy.guide.firm", List.of(
                Guide.step("found", p -> !CompanyService.companiesOf(p).isEmpty()).opens(EconomyGuide::registry),
                Guide.step("shop", shop(s -> !s.places.isEmpty())),
                Guide.step("price", shop(s -> s.priced)).at(EconomyGuide::counter),
                Guide.step("evening", shop(s -> s.tried != null)).opens(p -> HubService.open(p, HubService.Target.EVENING.ordinal(), "")),
                Guide.step("staff", p -> CompanyService.companiesOf(p).stream().anyMatch(c -> !EconomyService.state(server(p)).companies().employees(c.id()).isEmpty())).at(EconomyGuide::counter),
                // Tri dni v zisku po sebe; cestu k nim ukazujú Rady v hlavnom menu (docs/economy/53).
                Guide.step("profit", shop(s -> s.profits.size() >= 3 && s.profits.subList(s.profits.size() - 3, s.profits.size()).stream().allMatch(v -> v > 0))).opens(sk.realms.economy.menu.HubMenu::open),
                Guide.tip("poster"))).after(p -> Guide.did("realms_economy.guide.start", "money", p)));
        Guide.add(new Guide.Chapter("realms_economy.guide.invest", List.of(
                Guide.step("fund", p -> market(p).funds.values().stream().anyMatch(f -> held(f, p))),
                Guide.step("wealth", p -> GuideTrack.kept(p).getBooleanOr(HubService.SEEN_WEALTH, false)).opens(p -> HubService.open(p, HubService.Target.WEALTH.ordinal(), "")),
                Guide.step("shares", p -> market(p).listings.values().stream().anyMatch(l -> holds(l, p))),
                Guide.tip("loan"),
                Guide.tip("trade"))).after(p -> Guide.did("realms_economy.guide.firm", "found", p)));
        Guide.add(new Guide.Chapter("realms_economy.guide.big", List.of(
                Guide.step("exchange", p -> CompanyService.companiesOf(p).stream().anyMatch(c -> market(p).listings.containsKey(c.id()))),
                Guide.step("paper", owns(CompanyType.PUBLISHER)).opens(EconomyGuide::registry),
                Guide.step("funds", owns(CompanyType.INVESTMENT_COMPANY)).opens(EconomyGuide::registry),
                Guide.step("vault", VaultService::owns),
                Guide.step("bank", owns(CompanyType.BANK)).opens(EconomyGuide::registry))).after(p -> Guide.finished("realms_economy.guide.firm", p)));
    }

    private static void registry(ServerPlayer p) { HubService.open(p, HubService.Target.FIRM.ordinal(), ""); }

    /** Prvý pult predajne hráča v tomto svete. */
    private static @org.jspecify.annotations.Nullable String counterKey(ServerPlayer p) {
        var shops = CommerceService.state(server(p)).shops.shops;
        for (Company c : CompanyService.companiesOf(p)) {
            ShopBook.Shop s = shops.get(c.id());
            if (s != null && !s.places.isEmpty()) return c.id();
        }
        return null;
    }

    private static net.minecraft.core.@org.jspecify.annotations.Nullable BlockPos counter(ServerPlayer p) {
        String firm = counterKey(p);
        if (firm == null) return null;
        String place = CommerceService.state(server(p)).shops.shops.get(firm).places.iterator().next();
        return CommerceService.levelAt(server(p), place) == p.level() ? CommerceService.posOf(place) : null;
    }

    private static MinecraftServer server(ServerPlayer p) { return p.level().getServer(); }

    private static InvestMarket market(ServerPlayer p) { return InvestService.market(server(p)); }

    private static Predicate<ServerPlayer> owns(CompanyType type) {
        return p -> CompanyService.companiesOf(p).stream().anyMatch(c -> c.active() && c.type() == type);
    }

    private static Predicate<ServerPlayer> shop(Predicate<ShopBook.Shop> test) {
        return p -> {
            var shops = CommerceService.state(server(p)).shops.shops;
            for (Company c : CompanyService.companiesOf(p)) {
                ShopBook.Shop s = shops.get(c.id());
                if (s != null && test.test(s)) return true;
            }
            return false;
        };
    }

    private static boolean held(Fund f, ServerPlayer p) {
        Fund.Holding h = f.holders.get(Ledger.playerAccountId(p.getUUID()));
        return h != null && h.units > 0;
    }

    private static boolean holds(Listing l, ServerPlayer p) {
        String account = Ledger.playerAccountId(p.getUUID());
        if (!l.npc) return l.holders.getOrDefault(account, 0L) > 0 && CompanyService.companiesOf(p).stream().noneMatch(c -> c.id().equals(l.id));
        var f = NpcService.city(server(p)).firm(l.id);
        return f != null && f.owners().getOrDefault(account, 0) > 0;
    }
}
