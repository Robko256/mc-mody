package sk.realms.economy.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import sk.realms.economy.power.PowerRules;

/** Nastavenia novín, magnátov a prevzatí (súbor {@code serverconfig/realms_economy-noviny.toml}). */
public final class PowerConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue ISSUE, PEOPLE, PAPER, READER, REACH, ADVERT, MOVE, OFFER, OFFER_DAYS, SPEND;
    private static final ModConfigSpec.LongValue CITY, LICENSE, CASH_CAP;

    static {
        PowerRules d = PowerRules.DEFAULTS;
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Noviny").push("press");
        ISSUE = b.comment("Raz za koľko herných dní vyjde vydanie").defineInRange("issue_days", d.issueDays(), 1, 28);
        CITY = b.comment("Cena Mestských novín v eurách").defineInRange("city_price", d.cityPrice(), 1, 1_000L);
        PEOPLE = b.comment("Koľko čitateľov má priemerná domácnosť").defineInRange("people_per_household", d.people(), 1, 10);
        PAPER = b.comment("Papier a atrament na jeden výtlačok v stotinách eura").defineInRange("paper_centi", d.paperCenti(), 0, 10_000);
        READER = b.comment("Predplatné pre hráča na 7 dní v % bežnej ceny vydaní").defineInRange("subscription_pct", d.readerPrice(), 1, 100);
        LICENSE = b.comment("Spravodajská licencia v eurách").defineInRange("license_fee", d.licenseFee(), 0, 1_000_000L);
        REACH = b.comment("Koľko mesta musí noviny čítať, aby licenciu dostali (stotiny %)").defineInRange("license_reach_bps", d.licenseReach(), 0, 10_000);
        ADVERT = b.comment("Koľko je pre firmu hodný jeden čitateľ inzerátu v stotinách eura").defineInRange("advert_value_centi", d.adValueCenti(), 0, 10_000);
        b.pop();
        b.comment("Magnáti a prevzatia").push("magnates");
        MOVE = b.comment("Základná šanca magnáta na jeden z dvoch ťahov za deň (stotiny %); mení ju povaha, peniaze a príležitosť").defineInRange("move_chance_bps", d.moveBps(), 0, 10_000);
        OFFER = b.comment("Od akého podielu musí kupujúci ponúknuť rovnakú cenu všetkým (stotiny %)").defineInRange("offer_share_bps", d.offerBps(), 500, 5_000);
        OFFER_DAYS = b.comment("Koľko herných dní trvá ponuka na prevzatie").defineInRange("offer_days", d.offerDays(), 1, 56);
        SPEND = b.comment("Koľko z hotovosti magnát týždenne minie v meste (stotiny %)").defineInRange("weekly_spending_bps", d.spendBps(), 0, 10_000);
        CASH_CAP = b.comment("Nad túto hotovosť v eurách minie magnát týždenne polovicu prebytku").defineInRange("cash_cap", d.cashCap(), 0, 1_000_000_000L);
        b.pop();
        SPEC = b.build();
    }

    private PowerConfig() {
    }

    public static PowerRules rules() { return rulesRaw().scaled(sk.realms.economy.core.PriceLevel.bps()); }

    private static PowerRules rulesRaw() {
        if (!SPEC.isLoaded()) return PowerRules.DEFAULTS;
        return new PowerRules(ISSUE.get(), CITY.get(), PEOPLE.get(), PAPER.get(), READER.get(), LICENSE.get(), REACH.get(), ADVERT.get(), MOVE.get(), OFFER.get(), OFFER_DAYS.get(),
                SPEND.get(), CASH_CAP.get());
    }
}
