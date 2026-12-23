package sk.realms.economy.invest;

import java.util.Locale;

/** Päť bežných fondov (docs/economy/14 a 22). Prvé, druhé a štvrté bežia na herných dátach, zvyšné na firmách z burzy. */
public enum FundType {
    MONEY,
    BOND,
    MIXED,
    EQUITY,
    REAL_ESTATE;

    public String key() { return name().toLowerCase(Locale.ROOT); }

    public String translationKey() { return "realms_economy.fund.type." + key(); }
}
