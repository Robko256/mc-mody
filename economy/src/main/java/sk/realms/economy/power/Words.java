package sk.realms.economy.power;

import java.util.List;
import java.util.Map;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.npc.NpcFirm;

/**
 * Slová do správ: stav sveta drží len kľúče a čísla, vetu zloží až klient vo svojom jazyku. Predpona hovorí, čo to je:
 * {@code k:} kľúč prekladu, {@code f:} meno mestskej firmy, {@code i:} tovar, {@code m:} suma, {@code p:} percentá (bázické body),
 * {@code t:} meno, ktoré sa neprekladá.
 */
public final class Words {
    private Words() {
    }

    public static String text(String s) { return "t:" + s; }

    public static String key(String key) { return "k:realms_economy." + key; }

    public static String money(long v) { return "m:" + v; }

    public static String percent(long bps) { return "p:" + bps; }

    /** Podiely a zmeny sa píšu v celých percentách; desatiny majú len úroky. */
    public static String whole(long bps) { return percent(Math.round(bps / 100.0) * 100); }

    public static String item(String id) { return "i:" + id; }

    public static String firm(NpcFirm f) { return "f:" + f.nameKey() + "|" + f.nameArg(); }

    public static String bank(NpcBank b) { return b == null ? text("?") : b.isPlayer() ? text(b.displayName()) : key(b.nameKey()); }

    public static String listing(Finance.Ctx c, Listing l) {
        if (!l.npc) return text(l.name);
        NpcFirm f = c.npc().firm(l.id);
        return f == null ? "f:" + l.name + "|" : firm(f);
    }

    /** Meno účtu: hráč, firma, banka alebo magnát. */
    public static String account(Finance.Ctx c, MagnateBook magnates, String account) {
        MagnateBook.Magnate m = magnates.byAccount(account);
        if (m != null) return m.word();
        if (account.startsWith("company:")) return company(c, account.substring(8));
        return c.ledger().hasAccount(account) ? text(c.ledger().account(account).name()) : text("?");
    }

    public static String company(Finance.Ctx c, String id) {
        for (NpcFirm f : c.npc().firms()) if (f.companyId().equals(id)) return firm(f);
        return text(c.companies().company(id).map(sk.realms.economy.core.company.Company::name).orElse("?"));
    }

    static String get(Map<String, String> data, String key) { return data.getOrDefault(key, ""); }

    static List<String> of(String... words) { return List.of(words); }

    static long day(EconomyState s) { return s.lastProcessedDay(); }
}
