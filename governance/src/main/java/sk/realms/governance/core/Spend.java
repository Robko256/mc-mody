package sk.realms.governance.core;

/** Na čo štát míňa. Podiel je v % z denného príjmu; zvyšok ostáva v pokladnici. {@code left}: 100 = priorita štátu, 0 = priorita trhu. */
public enum Spend {
    /** Dávky chudobným domácnostiam. */
    WELFARE(95, 20),
    /** Školy a lekári: platy strednej triedy. */
    SERVICES(75, 30),
    /** Cesty a stavby: zákazky remeselným firmám. */
    WORKS(50, 20),
    /** Pomoc najslabším firmám. */
    SUPPORT(20, 0),
    /** Stráže a výber daní: menej podvodov. */
    ORDER(35, 10);

    public static final int STEP = 10;

    public final int left;
    /** Podiel, s ktorým začína nový štát; peniaze, ktoré len ležia v pokladnici, mestu chýbajú. */
    public final int start;

    Spend(int left, int start) {
        this.left = left;
        this.start = start;
    }
}
