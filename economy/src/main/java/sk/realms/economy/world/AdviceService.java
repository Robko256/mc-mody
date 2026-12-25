package sk.realms.economy.world;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.commerce.Advisor;
import sk.realms.economy.commerce.Commerce;
import sk.realms.economy.commerce.CommerceRules;
import sk.realms.economy.commerce.CommerceState;
import sk.realms.economy.commerce.ShopBook;
import sk.realms.economy.config.CommerceConfig;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.net.PowerSnapshot;

/** Rady podniku nad stavom sveta ({@link Advisor}): prehľad firiem hráča a vykonanie rady jedným kliknutím. */
public final class AdviceService {
    private AdviceService() {
    }

    /** Firmy hráča s radami, podľa abecedy. */
    public static List<PowerSnapshot.Desk> desks(ServerPlayer p) {
        List<PowerSnapshot.Desk> out = new ArrayList<>();
        for (Company co : CompanyService.companiesOf(p)) if (co.active()) out.add(new PowerSnapshot.Desk(co.id(), co.name(), report(p.level().getServer(), co)));
        out.sort(java.util.Comparator.comparing(PowerSnapshot.Desk::name, String.CASE_INSENSITIVE_ORDER));
        return out;
    }

    public static Advisor.Report report(MinecraftServer server, Company co) {
        CommerceState st = CommerceService.state(server);
        Finance.Ctx c = FinanceService.ctx(server);
        CommerceRules r = CommerceConfig.rules();
        return Advisor.of(c, r, st.port(() -> c, r), co, st.shops.shops.get(co.id()));
    }

    static void fill(PowerSnapshot.View v, ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        v.desks = desks(p);
        Finance.Ctx c = FinanceService.ctx(server);
        CommerceRules r = CommerceConfig.rules();
        for (PowerSnapshot.Desk d : v.desks) {
            ShopBook.Shop s = CommerceService.state(server).shops.shops.get(d.id());
            Company co = c.companies().company(d.id()).orElse(null);
            if (s == null || co == null) continue;
            v.effects.put("name|" + d.id(), Advisor.nameCurve(c, r, s));
            for (ShopBook.Line l : s.lines) v.effects.put("shopprice|" + d.id() + "|" + l.item, Advisor.priceCurve(c, r, co, s, l));
        }
    }

    /** {@code id} = „firma|kľúč“; rada sa počíta znova, takže zastaraný klik nič nepokazí. Čo sa nedá urobiť samo, otvorí správne okno. */
    public static EconomyService.@Nullable Outcome act(ServerPlayer p, String id, int index) {
        int cut = id.indexOf('|');
        Company co = cut < 0 ? null : CompanyService.owned(p, id.substring(0, cut)).filter(Company::active).orElse(null);
        if (co == null) return null;
        MinecraftServer server = p.level().getServer();
        List<Advisor.Tip> tips = report(server, co).tips();
        if (index < 0 || index >= tips.size() || !tips.get(index).key().equals(id.substring(cut + 1))) return null;
        Advisor.Tip tip = tips.get(index);
        ShopBook book = CommerceService.state(server).shops;
        ShopBook.Shop s = book.shops.get(co.id());
        Finance.Ctx c = FinanceService.ctx(server);
        CommerceRules r = CommerceConfig.rules();
        Commerce.Result result = s == null ? null : switch (tip.key()) {
            case "stock" -> book.refill(c, s, tip.args().getFirst().substring(2), Long.parseLong(tip.args().get(1)));
            case "raise" -> book.price(s, tip.args().getFirst().substring(2), Long.parseLong(tip.args().get(2).substring(2)));
            case "materials" -> book.materials(r, s, s.materials + 1);
            case "equipment" -> book.upgrade(c, r, s);
            case "advert" -> book.advert(r, s, s.advert + 1);
            default -> null;
        };
        if (result == null) {
            if (tip.go() == Advisor.Go.SHOP && s != null && !s.places.isEmpty()) HubService.open(p, HubService.Target.SHOP.ordinal(), co.id());
            else if (tip.go() != Advisor.Go.NONE) HubService.open(p, HubService.Target.FIRM.ordinal(), co.id());
            return null;
        }
        CommerceService.dirty(server);
        return new EconomyService.Outcome(result.ok(), result.ok() ? "realms_economy.advice.done" : result.refusal().translationKey(), result.amount(), 0);
    }
}
