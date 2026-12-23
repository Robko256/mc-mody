package sk.realms.economy.invest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sk.realms.economy.npc.FirmStyle;
import sk.realms.economy.npc.Sector;

/** Firma na burze: {@link #SHARES} akcií. NPC firmy majú vlastníkov v {@code NpcFirm.owners()}, hráčske tu. */
public final class Listing {
    public static final long SHARES = 1_000;
    public static final int HISTORY = 28;

    /** NPC: id firmy z NPC ekonomiky; hráč: id firmy v registri. */
    public String id;
    public boolean npc;
    public String name = "";
    public Sector sector = Sector.CRAFTS;
    public FirmStyle style = FirmStyle.STABLE;
    /** Akcionári hráčskej firmy (účet → počet akcií). Pri NPC firme prázdne. */
    public Map<String, Long> holders = new LinkedHashMap<>();
    /** Koľko hráč zaplatil za akcie, ktoré ešte drží (účet → eurá; pre zisk alebo stratu v portfóliu). */
    public Map<String, Long> costs = new LinkedHashMap<>();
    /** Cena a hodnota akcie v centoch. */
    public long price = 5_000;
    public long value = 5_000;
    /** Nálada trhu: cena = hodnota × (1 + mood). */
    public double mood;
    /** Vplyv dnešných objednávok hráčov na náladu (strop ±2 % za deň). */
    public double orderImpact;
    public List<Long> history = new ArrayList<>();
    /** Zisky posledných výkazov (najnovší posledný). */
    public List<Long> profits = new ArrayList<>();
    public long debt;
    public long dividend;
    public long reportDay = -1;
    public boolean halted;

    public long changeBps() {
        if (history.size() < 2) return 0;
        long prev = history.get(history.size() - 2);
        return prev == 0 ? 0 : (price - prev) * 10_000 / prev;
    }

    public long changeBps(int days) {
        if (history.size() < 2) return 0;
        long prev = history.get(Math.max(0, history.size() - 1 - days));
        return prev == 0 ? 0 : (price - prev) * 10_000 / prev;
    }
}
