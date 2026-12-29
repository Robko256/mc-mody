package sk.realms.elite.reign;

/**
 * Vec, z ktorej sa skladá výjav moci: skutočný 3D model (tools/art/elite/vyjavy.py), nie častica ani plochý obrázok. Kreslí ich
 * {@code reign/client/Acts}; čo sa s nimi deje, určuje {@link Arcana} (kŕdeľ, vlna, let, reťaz, výjav na mieste).
 */
public enum Act {
    // Lieta vo vzduchu a trepoce sa.
    MORA(Way.FLIES, 0.95F, 32), MORA_BIELA(Way.FLIES, 0.95F, 32), PERO(Way.DRIFTS, 0.9F, 34), LIST(Way.DRIFTS, 0.7F, 30), BUBLINA(Way.DRIFTS, 0.8F, 26), SRDCE(Way.DRIFTS, 0.8F, 28),
    // Má váhu: vyletí, dopadne na zem a zostane ležať.
    MINCA(Way.FALLS, 0.6F, 34), KAMEN(Way.FALLS, 0.75F, 34), JANTAR(Way.FALLS, 0.7F, 30), CREPINA(Way.FALLS, 0.6F, 32), CREPINA_MODRA(Way.FALLS, 0.6F, 32), RUZA(Way.FALLS, 0.9F, 44), CEPEL(Way.FALLS, 0.7F, 28),
    // Vyrastie zo zeme alebo do nej dopadne.
    LAD(Way.STANDS, 1.1F, 40), STIT(Way.STANDS, 1.1F, 46), MEC(Way.STANDS, 1.1F, 40),
    // Spojivo medzi dvoma miestami.
    NIT(Way.LINKS, 1, 30), RETAZ(Way.LINKS, 0.9F, 36), SLUZ(Way.LINKS, 1.1F, 150), IHLA(Way.FLIES, 0.9F, 22), KOTVA(Way.PLAYS, 1.6F, 40),
    // Výjav na jednom mieste.
    KRIZ(Way.PLAYS, 1.3F, 50), SEK(Way.PLAYS, 1.8F, 9), SEK_OCEL(Way.PLAYS, 1.6F, 9), FLASA(Way.PLAYS, 0.9F, 34), PRSTEN(Way.PLAYS, 1.2F, 40), PASCA(Way.PLAYS, 1, 34), MRAK(Way.PLAYS, 1.8F, 50), SVATOZIARA(Way.PLAYS, 1.6F, 44),
    HODINY(Way.PLAYS, 4, 60), MASKA(Way.PLAYS, 1, 34);

    public enum Way { FLIES, DRIFTS, FALLS, STANDS, LINKS, PLAYS }

    public final Way way;
    /** Mierka modelu (1 = 16 bodov na blok) a dĺžka výjavu v tikoch. */
    public final float size;
    public final int life;

    Act(Way way, float size, int life) {
        this.way = way;
        this.size = size;
        this.life = life;
    }

    private static final Act[] ALL = values();

    public static Act of(int i) { return ALL[Math.floorMod(i, ALL.length)]; }

    public String model() { return name().toLowerCase(java.util.Locale.ROOT); }
}
