package sk.realms.economy.world;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import sk.realms.economy.finance.Zone;
import sk.realms.economy.net.FinanceSnapshot.Sketch;

/** Pohľad na poistenú časť spredu, zložený z blokov obhliadky (nie zo sveta, preto funguje aj na diaľku). Predok je stena s dverami. */
final class HouseSketch {
    private HouseSketch() {
    }

    /** {@code broken}: zničené bunky, prvých {@code repaired} z nich už stavbári vrátili. */
    static Sketch of(Zone z, List<Integer> broken, int repaired) {
        int side = front(z);
        boolean alongX = side < 2;
        int w = alongX ? z.sx : z.sz, depth = alongX ? z.sz : z.sx;
        Set<Integer> gone = new HashSet<>(broken.subList(Math.min(repaired, broken.size()), broken.size()));
        Set<Integer> back = new HashSet<>(broken.subList(0, Math.min(repaired, broken.size())));
        List<String> blocks = new ArrayList<>();
        StringBuilder cells = new StringBuilder(), marks = new StringBuilder();
        for (int v = z.sy - 1; v >= 0; v--) {
            for (int u = 0; u < w; u++) {
                char cell = ' ', mark = ' ';
                for (int d = 0; d < depth; d++) {
                    int i = switch (side) {
                        case 0 -> u + (z.sz - 1 - d) * z.sx; // juh: x zľava doprava
                        case 1 -> z.sx - 1 - u + d * z.sx; // sever
                        case 2 -> z.sx - 1 - d + (z.sz - 1 - u) * z.sx; // východ
                        default -> d + u * z.sx; // západ
                    } + v * z.sx * z.sz;
                    if (gone.contains(i)) mark = 'x';
                    else if (mark == ' ' && back.contains(i)) mark = 'o';
                    if (cell != ' ' || !z.insured(i)) continue;
                    String state = z.stateOf(i);
                    int bracket = state.indexOf('[');
                    String id = bracket < 0 ? state : state.substring(0, bracket);
                    if (id.endsWith("_door") && state.contains("half=upper")) id += "^";
                    int p = blocks.indexOf(id);
                    if (p < 0 && blocks.size() < 90) {
                        p = blocks.size();
                        blocks.add(id);
                    }
                    if (p >= 0) cell = (char) ('!' + p);
                }
                cells.append(cell);
                marks.append(mark);
            }
        }
        return new Sketch(w, z.sy, blocks, cells.toString(), marks.toString());
    }

    /** 0 juh, 1 sever, 2 východ, 3 západ: strana, ku ktorej sú najbližšie dvere. */
    private static int front(Zone z) {
        int best = 0, gap = Integer.MAX_VALUE;
        for (int p = 0; p < z.palette.size(); p++) {
            if (!z.palette.get(p).contains("_door[")) continue;
            for (int i = 0; i < z.size(); i++) {
                if (z.cell(i) != p + 1) continue;
                int x = z.cellX(i) - z.x, q = z.cellZ(i) - z.z;
                int[] d = {z.sz - 1 - q, q, z.sx - 1 - x, x};
                for (int s = 0; s < 4; s++) {
                    if (d[s] < gap) {
                        gap = d[s];
                        best = s;
                    }
                }
            }
        }
        return best;
    }

    /** Čím stavba je, podľa toho, čo v nej stojí: kľúč názvu pre okno poisťovne. */
    static String kind(Zone z) {
        for (String s : z.palette) if (s.contains("_bed[")) return "house";
        for (String s : z.palette) if (s.contains("furnace") || s.contains("smoker") || s.contains("anvil") || s.contains("crafting") || s.contains("loom") || s.contains("stonecutter")) return "workshop";
        for (String s : z.palette) if (s.contains("barrel") || s.contains("chest[") || s.contains("hay_block")) return "store";
        for (String s : z.palette) if (s.contains("_door[")) return "house";
        return "building";
    }
}
