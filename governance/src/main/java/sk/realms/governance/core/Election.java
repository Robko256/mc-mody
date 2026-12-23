package sk.realms.governance.core;

import java.util.ArrayList;
import java.util.List;

/** Výsledok jedného kola volieb. Mená a farby sú v zázname, lebo strana medzitým môže zaniknúť. */
public final class Election {
    public record Line(int party, String name, int color, int votes, int seats) {
    }

    public long day;
    /** Voľba hlavy štátu; inak voľby do rady. */
    public boolean head;
    public int round = 1;
    public int electorate;
    /** Od najväčšieho počtu hlasov. */
    public List<Line> lines = new ArrayList<>();
    /** Nerozhodlo sa, nasleduje druhé kolo. */
    public boolean open;

    public int percent(Line l) { return electorate == 0 ? 0 : Math.round(100F * l.votes / electorate); }
}
