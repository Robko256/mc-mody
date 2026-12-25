package sk.realms.economy.client.people;

/**
 * Odev podľa práce. {@code layer} je vrstva textúry ({@code job_<layer>.png}, prázdne = bežný odev), {@code head} pokrývka hlavy
 * (0 podľa človeka, 1 čapica, 2 vysoká čiapka, 3 klobúk so strieškou, 4 vždy bez), {@code cloak} farba plášťa (−1 bez, 0 len niektorí ľudia).
 */
public record Outfit(String layer, int head, boolean robe, int cloak, boolean pack, boolean pouch) {
    public static final int BY_PERSON = 0, CAP = 1, TALL = 2, BRIMMED = 3, BARE = 4;
    public static final Outfit PLAIN = new Outfit("", BY_PERSON, false, 0, false, false);

    public static Outfit of(String layer, int head) { return new Outfit(layer, head, false, -1, false, false); }

    public Outfit withRobe() { return new Outfit(layer, head, true, cloak, pack, pouch); }
    public Outfit withCloak(int color) { return new Outfit(layer, head, robe, color, pack, pouch); }
    public Outfit withPack() { return new Outfit(layer, head, robe, cloak, true, pouch); }
    public Outfit withPouch() { return new Outfit(layer, head, robe, cloak, pack, true); }
}
