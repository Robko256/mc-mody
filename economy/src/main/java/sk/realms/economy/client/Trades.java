package sk.realms.economy.client;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.Identifier;
import sk.realms.economy.core.company.CompanyType;

/** 26 podnikov po skupinách a ich ikony (docs/economy/60). Texty sú pod {@code realms_economy.trade.<typ>}. */
final class Trades {
    /** Skupina na obrazovke: kľúč názvu a typy v poradí. */
    record Group(String key, List<CompanyType> types) { }

    static final List<Group> GROUPS = List.of(
            new Group("raw", List.of(CompanyType.FARM, CompanyType.FISHERY, CompanyType.FORESTRY, CompanyType.MINING)),
            new Group("make", List.of(CompanyType.BAKERY, CompanyType.BREWERY, CompanyType.TAILOR, CompanyType.WORKSHOP)),
            new Group("sell", List.of(CompanyType.SHOP, CompanyType.DEPARTMENT_STORE, CompanyType.MARKETPLACE, CompanyType.TRANSPORT)),
            new Group("serve", List.of(CompanyType.TAVERN, CompanyType.RESTAURANT, CompanyType.HOTEL, CompanyType.CLINIC, CompanyType.SECURITY)),
            new Group("build", List.of(CompanyType.CONSTRUCTION, CompanyType.DEVELOPER, CompanyType.PUBLISHER)),
            new Group("money", List.of(CompanyType.BANK, CompanyType.INVESTMENT_COMPANY, CompanyType.MONEYLENDER, CompanyType.BAILIFF, CompanyType.AUDITOR, CompanyType.HOLDING)));

    /** Predmet sveta, alebo (s krížikom) spoločná ikona menu. */
    private static final Map<CompanyType, String> ICONS = Map.ofEntries(Map.entry(CompanyType.FARM, "wheat"), Map.entry(CompanyType.FISHERY, "cod"),
            Map.entry(CompanyType.FORESTRY, "iron_axe"), Map.entry(CompanyType.MINING, "iron_pickaxe"), Map.entry(CompanyType.BAKERY, "bread"),
            Map.entry(CompanyType.BREWERY, "honey_bottle"), Map.entry(CompanyType.TAILOR, "shears"), Map.entry(CompanyType.WORKSHOP, "#hammer"),
            Map.entry(CompanyType.SHOP, "lantern"), Map.entry(CompanyType.DEPARTMENT_STORE, "#crate"), Map.entry(CompanyType.MARKETPLACE, "#tent"),
            Map.entry(CompanyType.TRANSPORT, "#cart"), Map.entry(CompanyType.TAVERN, "potion"), Map.entry(CompanyType.RESTAURANT, "cooked_beef"),
            Map.entry(CompanyType.HOTEL, "#key"), Map.entry(CompanyType.CLINIC, "golden_apple"), Map.entry(CompanyType.SECURITY, "iron_sword"),
            Map.entry(CompanyType.CONSTRUCTION, "brick"), Map.entry(CompanyType.DEVELOPER, "#house"), Map.entry(CompanyType.PUBLISHER, "#news"),
            Map.entry(CompanyType.BANK, "#coins"), Map.entry(CompanyType.INVESTMENT_COMPANY, "#stats"), Map.entry(CompanyType.MONEYLENDER, "#loan"),
            Map.entry(CompanyType.BAILIFF, "#gavel"), Map.entry(CompanyType.AUDITOR, "#scales"), Map.entry(CompanyType.HOLDING, "#crown"));

    private Trades() {
    }

    static String key(CompanyType t) { return "realms_economy.trade." + t.name().toLowerCase(Locale.ROOT); }

    static String name(CompanyType t) { return I18n.get(key(t)); }

    static String text(CompanyType t, String part) { return I18n.get(key(t) + "." + part); }

    /** Obrázok budovy, v akej taký podnik býva. */
    static Identifier house(CompanyType t) {
        String kind = t.name().toLowerCase(Locale.ROOT);
        var all = sk.realms.economy.world.VenuePlan.of(kind);
        var own = all.stream().filter(i -> i.mainKind().equals(kind)).findFirst().or(() -> all.stream().findFirst());
        return Identifier.fromNamespaceAndPath(sk.realms.economy.RealmsEconomy.MODID, "textures/gui/venue/" + own.map(sk.realms.economy.world.VenuePlan.Info::id).orElse("kancelaria1") + ".png");
    }

    static Identifier icon(CompanyType t) {
        String i = ICONS.getOrDefault(t, "#office");
        return i.startsWith("#") ? HubPages.icon(i.substring(1)) : HubPages.item("minecraft", i);
    }
}
