package sk.realms.governance.core;

/**
 * Štátna vlajka: rozloženie, tri farby a znak. Obrázok 36 × 24 bodov počíta {@link #pixel}, aby bola vlajka rovnaká na
 * obrazovke aj na stožiari a netreba ju nikam ukladať ako obrázok.
 */
public final class Flag {
    public static final int W = 36, H = 24;

    public enum Layout {
        PLAIN, STRIPES, PALE, HALVES, CROSS, SALTIRE, BORDER, QUARTERS, CHEVRON, DIAGONAL
    }

    public enum Emblem {
        NONE(),
        CROWN("#....#....#", "##..###..##", "###.###.###", "###########", "###########", ".#########.", ".#.#.#.#.#.", ".#########."),
        SUN(".....#.....", ".#...#...#.", "..#.###.#..", "...#####...", "..#######..", "##.#####.##", "..#######..", "...#####...", "..#.###.#..", ".#...#...#.", ".....#....."),
        STAR(".....#.....", "....###....", "....###....", "###########", ".#########.", "..#######..", "...#####...", "..#######..", "..###.###..", ".##.....##."),
        TOWER("##.##.##.##", "###########", ".#########.", "..#######..", "..###.###..", "..###.###..", "..#######..", "..##...##..", ".###...###.", "####...####"),
        TREE("....###....", "..#######..", ".#########.", "###########", "###########", ".#########.", "...#####...", ".....#.....", "....###....", "..#######.."),
        ANCHOR("....###....", "....#.#....", "....###....", "..#######..", ".....#.....", "#....#....#", "##...#...##", "##...#...##", ".####.####.", "...#####..."),
        COIN("...#####...", "..#.....#..", ".#..###..#.", "#..#...#..#", "#.####....#", "#..#......#", "#.####....#", "#..#...#..#", ".#..###..#.", "..#.....#..", "...#####..."),
        SCALES(".....#.....", "###########", "#....#....#", "#....#....#", "##...#...##", "###..#..###", ".....#.....", ".....#.....", "....###....", "..#######.."),
        SWORDS("#.........#", "##.......##", ".##.....##.", "..##...##..", "...##.##...", "....###....", "...##.##...", "#.##...##.#", ".##.....##.", "##.#...#.##"),
        SKULL("..#######..", ".#########.", "###########", "##..###..##", "##..###..##", "#####.#####", ".#########.", "..#.#.#.#..", "..#######.."),
        BOOK(".####.####.", "#....#....#", "#.##.#.##.#", "#....#....#", "#.##.#.##.#", "#....#....#", "#.##.#.##.#", "#....#....#", "#####.#####", ".....#.....");

        private final String[] rows;

        Emblem(String... rows) { this.rows = rows; }

        public boolean at(int x, int y) {
            y -= (11 - rows.length) / 2;
            return y >= 0 && y < rows.length && x >= 0 && x < rows[y].length() && rows[y].charAt(x) == '#';
        }
    }

    /** Farby vlajok; čitateľné vedľa seba a ladiace so stavebnými blokmi miest. */
    public static final int[] COLORS = {0xF2EBDC, 0x9B2C1F, 0x1F3E6E, 0x2C5A34, 0xD9A92B, 0x1E1A1C, 0x6B2F6E, 0xC4652A, 0x3F8EA8, 0x8C877D, 0x6B4527, 0xD98CA0};

    public Layout layout = Layout.HALVES;
    public Emblem emblem = Emblem.CROWN;
    public int a = 2, b = 0, c = 1, mark = 4;

    public Flag() {
    }

    public static Flag of(Layout layout, int a, int b, int c, Emblem emblem, int mark) {
        Flag f = new Flag();
        f.layout = layout;
        f.a = a;
        f.b = b;
        f.c = c;
        f.emblem = emblem;
        f.mark = mark;
        return f;
    }

    public Flag clean() {
        if (layout == null) layout = Layout.PLAIN;
        if (emblem == null) emblem = Emblem.NONE;
        a = Math.floorMod(a, COLORS.length);
        b = Math.floorMod(b, COLORS.length);
        c = Math.floorMod(c, COLORS.length);
        mark = Math.floorMod(mark, COLORS.length);
        return this;
    }

    /** Krátky zápis pre blok vlajky. */
    public String code() { return layout.ordinal() + "," + emblem.ordinal() + "," + a + "," + b + "," + c + "," + mark; }

    public static Flag parse(String code) {
        String[] p = code.split(",");
        if (p.length != 6) return null;
        try {
            int l = Integer.parseInt(p[0]), e = Integer.parseInt(p[1]);
            return of(Layout.values()[Math.floorMod(l, Layout.values().length)], Integer.parseInt(p[2]), Integer.parseInt(p[3]), Integer.parseInt(p[4]),
                    Emblem.values()[Math.floorMod(e, Emblem.values().length)], Integer.parseInt(p[5])).clean();
        } catch (NumberFormatException bad) {
            return null;
        }
    }

    /** Farba bodu (0xRRGGBB); (0, 0) je vľavo hore pri stožiari. */
    public int pixel(int x, int y) {
        if (emblem != Emblem.NONE && emblem.at(x - (W - 11) / 2, y - (H - 11) / 2)) return COLORS[mark];
        double dx = x + 0.5 - W / 2.0, dy = y + 0.5 - H / 2.0;
        int i = switch (layout) {
            case PLAIN -> a;
            case STRIPES -> y < H / 3 ? a : y < 2 * H / 3 ? b : c;
            case PALE -> x < W / 3 ? a : x < 2 * W / 3 ? b : c;
            case HALVES -> y < H / 2 ? a : b;
            case CROSS -> Math.abs(dx) < 3 || Math.abs(dy) < 3 ? b : a;
            case SALTIRE -> Math.abs(Math.abs(dx) * H / W - Math.abs(dy)) < 2.6 ? b : a;
            case BORDER -> x < 3 || y < 3 || x >= W - 3 || y >= H - 3 ? b : a;
            case QUARTERS -> dx < 0 == dy < 0 ? a : b;
            case CHEVRON -> x + 0.5 < H / 2.0 - Math.abs(dy) ? c : y < H / 2 ? a : b;
            case DIAGONAL -> dx * H / W + dy < 0 ? a : b;
        };
        return COLORS[i];
    }
}
