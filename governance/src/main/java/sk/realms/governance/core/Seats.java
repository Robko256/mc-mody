package sk.realms.governance.core;

/**
 * Počet kresiel rady: 1 kreslo na celých 20 obyvateľov, vždy nepárne, najmenej 1, najviac 149. Prepočítané 23. 12. 2026 na žiadosť
 * zakladateľa (pôvodne 100): pri 600 obyvateľoch je kresiel 29, takže kreslo získa už strana s asi 3 % hlasov, nie až s 15 %.
 */
public final class Seats {
    public static final int PER = 20, MAX = 149;

    private Seats() {
    }

    public static int forPopulation(int population) {
        int n = Math.max(0, population) / PER;
        if (n % 2 == 0) n--;
        return Math.max(1, Math.min(MAX, n));
    }
}
