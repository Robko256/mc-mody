package sk.realms.economy.casino;

import java.util.List;
import sk.realms.economy.casino.CasinoState.Game;

/**
 * Percento ľudskou rečou (zakladateľ 26. 12.): čo číslo približne znamená v eurách alebo v počte hier zo 100 a k čomu sa dá prirovnať.
 * Vety sú kľúče prekladu pod {@code realms_economy.casino.plain.}; okno ich prepočíta hneď, ako sa pohne jazdec.
 */
public final class Plain {
    /** {@code warn} = číslo škodí tomu, kto sa rozhoduje. */
    public record Say(String key, List<Object> args, String like, List<Object> likeArgs, boolean warn) { }

    /** Značky na stupnici automatov: lotéria, skutočné automaty v Nevade (UNLV 2025: 92,85 %), kasíno nezarobí. */
    public static final int LOTTERY = 6_000, VEGAS = 9_285, EVEN = 10_000;

    private Plain() {
    }

    private static Say say(String key, String like, boolean warn, Object... args) { return new Say(key, List.of(args), like, List.of(), warn); }

    /** Šanca hosťa v bázických bodoch: koľko hier zo 100 vyhrá a či je to viac alebo menej ako hod mincou. */
    public static Say chance(double percent, int luck) {
        long n = Math.round(percent);
        String like = luck > 0 && percent > 40 ? "luck" : luck < 0 && percent > 40 ? "unluck" : percent < 4 ? "wheel" : percent < 40 ? "rare" : percent < 49.4 ? "coin_less" : percent < 50.6 ? "coin" : percent < 80 ? "coin_more" : "doors";
        return n < 1 || percent < 4 ? new Say("one_in", List.of(Math.max(2, Math.round(100 / Math.max(.01, percent)))), like, List.of(), false) : new Say("of_100", List.of(n), like, List.of(), luck < 0);
    }

    /** Ťahať alebo stáť v blackjacku: čo je menej zlé. */
    public static Say draw(double busts, double stands) {
        long out = Math.round(busts);
        return new Say(out == 0 ? "bust_never" : "bust_of", out == 0 ? List.of() : List.of(out), out == 0 ? "bust_free" : stands >= 50 ? "stand_good" : busts < 45 ? "draw_good" : "stand_even", out == 0 ? List.of() : List.of(Math.round(stands)), busts > 50);
    }

    /** Poker: koľko zo 100 takých hier hráč vyhrá a či sa dorovnanie oplatí voči banku. */
    public static Say poker(double chance, long call, long pot) {
        double price = call <= 0 ? 0 : call * 100.0 / (pot + call);
        return new Say("of_100", List.of(Math.round(chance)), call <= 0 ? "poker_free" : chance > price * 1.3 ? "poker_good" : chance > price ? "poker_even" : "poker_bad", call <= 0 ? List.of() : List.of(Math.round(price)), call > 0 && chance <= price);
    }

    /** Koľko hosť nechá v kasíne z 1 000 € stávok. */
    public static Say cost(int back, int plainBack) {
        long keep = Math.round((10_000 - back) / 10.0), usual = Math.round((10_000 - plainBack) / 10.0);
        if (keep < 0) return new Say("gives", List.of(-keep), "without_luck", List.of(usual), false);
        return back == plainBack ? new Say("keeps", List.of(keep), "ticket", List.of(), false) : new Say("keeps", List.of(keep), back > plainBack ? "without_luck" : "without_unluck", List.of(usual), back < plainBack);
    }

    /** Návratnosť, ktorú určuje zakladateľ. */
    public static Say back(Game g, int bps) {
        if (g == Game.POKER) return say("rake", bps <= 500 ? "rake_usual" : bps <= 1_000 ? "rake_high" : "rake_mad", bps > 1_000, num(bps / 100.0));
        double r = bps / 100.0;
        if (bps > EVEN) return say("you_pay", "giveaway", true, num(r - 100));
        String like = bps == EVEN ? "even" : bps < 7_000 ? "lottery" : bps < 8_800 ? "stingy" : bps < 9_500 ? "vegas" : "roulette";
        return new Say("you_keep", List.of(num(r), num(100 - r)), like, bps == EVEN ? List.of() : List.of(Odds.lasts(bps)), bps < 7_000);
    }

    /** Ako na návratnosť zareagujú ľudia; prípona kľúča {@code people.} a či je to zlé. */
    public static int people(int bps) { return bps >= EVEN ? 4 : bps >= 9_000 ? 3 : bps >= 8_200 ? 2 : bps >= 7_000 ? 1 : 0; }

    public static Say pot(int cut, long goal, long daily) {
        long days = daily <= 0 ? -1 : (goal + daily - 1) / daily;
        return new Say("pot", List.of(num(cut / 100.0)), days < 0 ? "pot_never" : days > 40 ? "pot_year" : days > 6 ? "pot_weeks" : "pot_soon", days < 0 ? List.of() : List.of(days), false);
    }

    public static Say loan(int bps, long sum) { return new Say("loan", List.of(num(100 + bps / 100.0)), bps > 3_000 ? "loan_shark" : "loan_like", List.of(sum, Math.round(sum * bps / 10_000.0)), bps > 3_000); }

    /** To isté očami toho, kto si požičiava. */
    public static Say borrow(int bps, long sum) { return new Say("borrow", List.of(num(100 + bps / 100.0)), bps > 3_000 ? "borrow_shark" : "borrow_like", List.of(sum, Math.round(sum * bps / 10_000.0)), bps > 3_000); }

    public static Say pledge(int bps) { return say("pledge", bps < 5_000 ? "pledge_low" : bps > 10_000 ? "pledge_over" : "pledge_shop", bps > 10_000, num(bps / 100.0)); }

    public static Say will(int percent) { return new Say(percent >= 80 ? "will_sure" : percent >= 45 ? "will_maybe" : "will_no", List.of(), "will_of", List.of(percent), percent < 45); }

    public static Say dare(int bonus) { return say("dare", bonus <= 100 ? "dare_beer" : "dare_much", bonus > 260, num(bonus / 10.0)); }

    /** Kasa voči najväčšej výhre naraz. */
    public static Say cover(long till, long win) {
        long pct = win <= 0 ? 999 : till * 100 / win;
        return say("cover", pct >= 200 ? "cover_two" : pct >= 100 ? "cover_one" : "cover_no", pct < 100, pct);
    }

    /** Číslo bez zbytočných núl, s desatinnou čiarkou. */
    public static String num(double v) {
        double r = Math.round(v * 100) / 100.0;
        return r == Math.rint(r) ? Long.toString((long) r) : Double.toString(r).replace('.', ',');
    }
}
