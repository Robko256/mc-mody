package sk.realms.economy.npc;

import java.util.Map;
import sk.realms.economy.core.company.CompanyType;

/**
 * Mená a typy NPC firiem pre register mesta. Register drží jedno meno (bez prekladu), preto sú tu slovenské mená;
 * v GUI NPC ekonomiky sa naďalej zobrazuje preložený kľúč {@link NpcFirm#nameKey()}.
 */
final class NpcNames {
    private NpcNames() {
    }

    private static final Map<String, String> FOUNDING = Map.of(
            "zlaty_klas", "Mlyny Zlatý klas",
            "rybarske_cechy", "Rybárske cechy",
            "zelezne_vrchy", "Železné vrchy",
            "strieborna_zila", "Strieborná žila",
            "kovacsky_cech", "Kováčsky cech",
            "modra_nit", "Tkáčovňa Modrá niť",
            "kamenarsky_dom", "Kamenársky dom",
            "pristavne_sklady", "Prístavné sklady");

    private static final Map<String, CompanyType> FOUNDING_TYPE = Map.of(
            "zlaty_klas", CompanyType.FARM,
            "rybarske_cechy", CompanyType.FISHERY,
            "modra_nit", CompanyType.TAILOR,
            "pristavne_sklady", CompanyType.TRANSPORT);

    private static final Map<String, String> FOUNDERS = Map.ofEntries(
            Map.entry("novak", "Novák"), Map.entry("horvath", "Horváth"), Map.entry("kovac", "Kováč"),
            Map.entry("balaz", "Baláž"), Map.entry("toth", "Tóth"), Map.entry("simko", "Šimko"),
            Map.entry("varga", "Varga"), Map.entry("lukac", "Lukáč"), Map.entry("molnar", "Molnár"),
            Map.entry("hudak", "Hudák"), Map.entry("polak", "Polák"), Map.entry("kral", "Kráľ"));

    static String registryName(NpcFirm f) {
        String known = FOUNDING.get(f.id());
        if (known != null) return known;
        String prefix = switch (f.sector()) {
            case FOOD -> "Potraviny";
            case MINING -> "Baňa";
            case CRAFTS -> "Dielňa";
            case HOUSING -> "Stavby";
        };
        String arg = f.nameArg();
        String founder = FOUNDERS.getOrDefault(arg.substring(arg.lastIndexOf('.') + 1), arg);
        return (prefix + " " + founder).trim();
    }

    static CompanyType companyType(NpcFirm f) {
        CompanyType known = FOUNDING_TYPE.get(f.id());
        if (known != null) return known;
        return switch (f.sector()) {
            case FOOD -> CompanyType.FARM;
            case MINING -> CompanyType.MINING;
            case CRAFTS -> CompanyType.WORKSHOP;
            case HOUSING -> CompanyType.CONSTRUCTION;
        };
    }
}
