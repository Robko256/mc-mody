package sk.realms.economy.finance;

import java.util.ArrayList;
import java.util.List;

/**
 * Poistená časť stavby: kváder so stavom blokov z obhliadky. Bunky sú očíslované x + z·šírka + y·šírka·hĺbka;
 * 0 = nepoistené (vzduch alebo vylúčené), inak index palety + 1. Ukladajú sa ako text „hodnota*počet“ (RLE).
 */
public final class Zone {
    public static final int MAX_SIDE = 32;
    public static final int MAX_VOLUME = 16_384;

    public String dim = "";
    public int x, y, z, sx, sy, sz;
    /** Stavy blokov ako text a ich cena v stotinách eura. */
    public List<String> palette = new ArrayList<>();
    public List<Integer> prices = new ArrayList<>();
    public String cells = "";
    /** Hodnota v celých eurách. */
    public long value;
    public boolean wood, dark, lava, water;
    private transient int[] decoded;

    public static Zone of(String dim, int x, int y, int z, int sx, int sy, int sz) {
        Zone r = new Zone();
        r.dim = dim;
        r.x = x;
        r.y = y;
        r.z = z;
        r.sx = sx;
        r.sy = sy;
        r.sz = sz;
        r.decoded = new int[sx * sy * sz];
        return r;
    }

    public static boolean fits(int sx, int sy, int sz) {
        return sx > 0 && sy > 0 && sz > 0 && sx <= MAX_SIDE && sy <= MAX_SIDE && sz <= MAX_SIDE && sx * sy * sz <= MAX_VOLUME;
    }

    public int size() { return sx * sy * sz; }

    public int index(int bx, int by, int bz) {
        int dx = bx - x, dy = by - y, dz = bz - z;
        return dx < 0 || dy < 0 || dz < 0 || dx >= sx || dy >= sy || dz >= sz ? -1 : dx + dz * sx + dy * sx * sz;
    }

    public int cellX(int i) { return x + i % sx; }
    public int cellZ(int i) { return z + i / sx % sz; }
    public int cellY(int i) { return y + i / (sx * sz); }

    public int cell(int i) { return data()[i]; }
    public boolean insured(int i) { return i >= 0 && i < size() && data()[i] > 0; }
    public String stateOf(int i) { return palette.get(data()[i] - 1); }
    public int priceOf(int i) { return prices.get(data()[i] - 1); }

    /** Naplní bunku pri obhliadke; po naplnení zavolaj {@link #seal()}. */
    public void put(int i, String state, int price) {
        int p = palette.indexOf(state);
        if (p < 0) {
            p = palette.size();
            palette.add(state);
            prices.add(price);
        }
        data()[i] = p + 1;
    }

    /** Vyradí bunku zo zmluvy (majiteľ blok zobral, zničil alebo dostal peniaze). */
    public void exclude(int i) {
        if (!insured(i)) return;
        data()[i] = 0;
        seal();
    }

    public void seal() {
        int[] d = data();
        StringBuilder out = new StringBuilder();
        long cents = 0;
        for (int i = 0; i < d.length; ) {
            int n = 1;
            while (i + n < d.length && d[i + n] == d[i]) n++;
            out.append(d[i]).append('*').append(n).append(';');
            if (d[i] > 0) cents += (long) prices.get(d[i] - 1) * n;
            i += n;
        }
        cells = out.toString();
        value = cents / 100;
    }

    private int[] data() {
        if (decoded == null) {
            decoded = new int[size()];
            int at = 0;
            for (String run : cells.split(";")) {
                int star = run.indexOf('*');
                if (star < 0) continue;
                int v = Integer.parseInt(run.substring(0, star));
                int n = Integer.parseInt(run.substring(star + 1));
                for (int k = 0; k < n && at < decoded.length; k++) decoded[at++] = v;
            }
        }
        return decoded;
    }

    public boolean overlaps(Zone o) {
        return dim.equals(o.dim) && x < o.x + o.sx && o.x < x + sx && y < o.y + o.sy && o.y < y + sy && z < o.z + o.sz && o.z < z + sz;
    }
}
