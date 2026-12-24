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
                Guide.step("card", p -> BankService.home(p).activeCard(p.getUUID().toString()) > 0),
                Guide.tip("cash"),
                Guide.tip("notebook"),
                Guide.tip("time"))));
        Guide.add(new Guide.Chapter("realms_economy.guide.firm", List.of(
                Guide.step("found", p -> !CompanyService.companiesOf(p).isEmpty()),
                Guide.step("shop", shop(s -> !s.places.isEmpty())),
                Guide.step("goods", shop(s -> !s.lines.isEmpty())),
                Guide.step("staff", p -> CompanyService.companiesOf(p).stream().anyMatch(c -> !EconomyService.state(server(p)).companies().employees(c.id()).isEmpty())),
                Guide.tip("customers"))));
        Guide.add(new Guide.Chapter("realms_economy.guide.invest", List.of(
                Guide.step("fund", p -> market(p).funds.values().stream().anyMatch(f -> held(f, p))),
                Guide.step("shares", p -> market(p).listings.values().stream().anyMatch(l -> holds(l, p))),
                Guide.tip("loan"),
                Guide.tip("trade"),
                Guide.tip("insure"))));
        Guide.add(new Guide.Chapter("realms_economy.guide.big", List.of(
                Guide.step("exchange", p -> CompanyService.companiesOf(p).stream().anyMatch(c -> market(p).listings.containsKey(c.id()))),
                Guide.step("paper", owns(CompanyType.PUBLISHER)),
                Guide.step("funds", owns(CompanyType.INVESTMENT_COMPANY)),
                Guide.step("insurer", owns(CompanyType.INSURANCE)),
                Guide.step("bank", owns(CompanyType.BANK)))));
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
