package sk.realms.economy.power;

/**
 * Čísla míľnika 4 (config {@code realms_economy-noviny.toml}); ladia sa v audite.
 *
 * @param issueDays        raz za koľko dní vyjde vydanie
 * @param cityPrice        cena mestských novín
 * @param people           koľko čitateľov má priemerná domácnosť
 * @param paperCenti       papier a atrament na jeden výtlačok (stotiny eura)
 * @param readerPrice      predplatné pre hráča na 7 dní v násobku ceny (percentá bežnej ceny štyroch vydaní)
 * @param licenseFee       spravodajská licencia
 * @param licenseReach     koľko mesta musia noviny čítať, aby ju dostali (bázické body)
 * @param adValueCenti     koľko je pre firmu hodný jeden čitateľ inzerátu (stotiny eura)
 * @param moveBps          základná šanca magnáta na ťah za deň
 * @param offerBps         od akého podielu musí kupujúci ponúknuť cenu všetkým
 * @param offerDays        koľko dní má majiteľ na obranu
 * @param spendBps         koľko z hotovosti magnát týždenne minie v meste (služobníctvo, hostiny; bázické body)
 * @param cashCap          nad túto hotovosť míňa polovicu prebytku týždenne (stavby, dary mestu)
 */
public record PowerRules(int issueDays, long cityPrice, int people, int paperCenti, int readerPrice, long licenseFee, int licenseReach,
                         int adValueCenti, int moveBps, int offerBps, int offerDays,
                         int spendBps, long cashCap) {
    public PowerRules scaled(int bps) {
        if (bps == 10_000) return this;
        java.util.function.LongUnaryOperator f = v -> sk.realms.economy.core.PriceLevel.scale(v, bps);
        return new PowerRules(issueDays, f.applyAsLong(cityPrice), people, (int) f.applyAsLong(paperCenti), readerPrice,
                f.applyAsLong(licenseFee), licenseReach, (int) f.applyAsLong(adValueCenti), moveBps, offerBps, offerDays, spendBps, f.applyAsLong(cashCap));
    }

    public static final PowerRules DEFAULTS = new PowerRules(2, 2, 3, 120, 65, 4_000, 3_000, 60, 1_600, 3_000, 7, 300, 60_000);
}
