package sk.realms.economy.config;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;
import sk.realms.economy.commerce.CommerceRules;
import sk.realms.economy.commerce.ShopProduct;

/** Nastavenia predajní, trhovísk, udalostí a dodávky vopred (súbor {@code serverconfig/realms_economy-obchod.toml}). */
public final class CommerceConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> PRODUCTS;
    private static final ModConfigSpec.IntValue OWNER;
    private static final ModConfigSpec.IntValue WORKER;
    private static final ModConfigSpec.LongValue RENT;
    private static final ModConfigSpec.IntValue RADIUS;
    private static final ModConfigSpec.LongValue UPKEEP;
    private static final ModConfigSpec.IntValue TENANT;
    private static final ModConfigSpec.IntValue EVENT;
    private static final ModConfigSpec.IntValue FORWARD;
    private static final ModConfigSpec.IntValue INFLUENCE;
    private static final ModConfigSpec.IntValue SKILL, MATERIALS_1, MATERIALS_2, SERVE_UNIT, RENT_BPS, WHOLESALE;

    static {
        CommerceRules d = CommerceRules.DEFAULTS;
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Predajne hráčov").push("shop");
        PRODUCTS = b.comment("Tovar, ktorý domácnosti kupujú: predmet;FOOD alebo CRAFTS;stotiny dennej potreby na kus.")
                .defineListAllowEmpty("products", d.products().stream().map(ShopProduct::toConfig).toList(), () -> "", o -> o instanceof String);
        OWNER = b.comment("Koľko zákazníkov denne obslúži majiteľ sám.").defineInRange("serve_owner", d.serveOwner(), 0, 10_000);
        WORKER = b.comment("Koľko zákazníkov denne pridá jeden predavač.").defineInRange("serve_worker", d.serveWorker(), 1, 10_000);
        RENT = b.comment("Nájom jedného pultu za deň.").defineInRange("rent", d.shopRent(), 0L, 100_000L);
        SERVE_UNIT = b.comment("Jeden obslúžený zákazník kúpi toľkoto dennej potreby (35 = 35 %, asi tri chleby). Drahší tovar zaberie viac kapacity.").defineInRange("serve_unit_pct", d.serveUnit(), 1, 1_000);
        RENT_BPS = b.comment("Nájom predajne z dennej tržby (100 = 1 %). Platí sa mestu, ktoré ho vracia domácnostiam.").defineInRange("rent_turnover_bps", d.rentBps(), 0, 9_000);
        WHOLESALE = b.comment("Veľkoobchod: mestskí výrobcovia dodajú tovar predajni za toľko % bežnej ceny (0 = len z trhoviska).").defineInRange("wholesale_pct", d.wholesalePct(), 0, 100);
        SKILL = b.comment("O koľko % viac ľudí obslúži majster než nevyučený predavač.").defineInRange("skill_serve_pct", d.skillServePct(), 0, 200);
        MATERIALS_1 = b.comment("Lepšie suroviny: príplatok z bežnej ceny predaného kusu (100 = 1 %).").defineInRange("materials_better_bps", d.materialsBps().get(1), 0, 10_000);
        MATERIALS_2 = b.comment("Najlepšie suroviny: príplatok z bežnej ceny predaného kusu (100 = 1 %).").defineInRange("materials_best_bps", d.materialsBps().get(2), 0, 10_000);
        b.pop();
        b.comment("Súkromné trhoviská").push("marketplace");
        RADIUS = b.comment("Do koľkých blokov od brány patria stánky trhovisku.").defineInRange("radius", d.placeRadius(), 4, 128);
        UPKEEP = b.comment("Údržba a stráž jedného stánku za 7 dní.").defineInRange("stall_upkeep", d.stallUpkeep(), 0L, 100_000L);
        TENANT = b.comment("Akú časť tržieb urobí mestská firma v stánku (100 = 1 %).").defineInRange("tenant_trade_bps", d.tenantTradeBps(), 0, 10_000);
        b.pop();
        b.comment("Trh mesta").push("market");
        EVENT = b.comment("Šanca novej udalosti na trhu za deň (100 = 1 %).").defineInRange("event_chance_bps", d.eventBps(), 0, 10_000);
        FORWARD = b.comment("Záloha dodávky vopred z oboch strán (100 = 1 %).").defineInRange("forward_deposit_bps", d.forwardBps(), 0, 10_000);
        INFLUENCE = b.comment("Najväčší podiel jedného hráča na obchode, ktorý sa počíta do fondov (100 = 1 %).").defineInRange("fund_influence_cap_bps", d.influenceBps(), 1, 10_000);
        b.pop();
        SPEC = b.build();
    }

    private CommerceConfig() {
    }

    private static List<? extends String> parsedFrom;
    private static List<ShopProduct> parsed = ShopProduct.DEFAULTS;

    public static CommerceRules rules() { return rulesRaw().scaled(sk.realms.economy.core.PriceLevel.bps()); }

    private static CommerceRules rulesRaw() {
        CommerceRules d = CommerceRules.DEFAULTS;
        if (!SPEC.isLoaded()) return d;
        List<? extends String> lines = PRODUCTS.get();
        if (lines != parsedFrom) {
            parsed = ShopProduct.parseAll(lines);
            parsedFrom = lines;
        }
        return new CommerceRules(parsed, OWNER.get(), WORKER.get(), RENT.get(), List.of(0, MATERIALS_1.get(), MATERIALS_2.get()), d.equipmentCost(), d.advertCost(), RADIUS.get(),
                UPKEEP.get(), TENANT.get(), EVENT.get(), FORWARD.get(), INFLUENCE.get(), SKILL.get(), SERVE_UNIT.get(), RENT_BPS.get(), WHOLESALE.get());
    }
}
