package sk.realms.elite.reign.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * Hlava Argosa nad mestom: každý bod je jedna mora so svojím miestom, sklonom a farbou. Čierna koruna, maska z dvoch krídel so
 * svetlým lemom, šikmé biele oči, fialová tvár s lícami a ústa, ktoré sa otvárajú, keď hovorí. Okolo krúžia ďalšie mory.
 */
final class Visage {
    /** Rozostup môr; tvár siaha od −1 do 1. */
    private static final float STEP = 0.056F, MOUTH = -0.66F;
    private static final int LOOSE = 240;

    /** {@code color} 0 = tmavá mora s vlastnou kresbou; {@code jaw} = ako veľmi klesá s ústami; {@code loose} = krúži okolo hlavy. */
    record Mote(float x, float y, float z, Vector3f side, Vector3f up, Vector3f out, int color, float size, float jaw, boolean loose) { }

    private Visage() {
    }

    private static boolean mask(float x, float y) {
        float a = Math.abs(x);
        boolean top = y > -0.02F + a * 0.1F && y < 0.34F + a * 0.62F && a > 0.05F && a < 1.25F - Math.max(0, 0.5F - y) * 0.35F;
        return top || y <= 0.06F && y > -0.42F + Math.abs(a - 0.5F) * 0.9F && a > 0.14F && a < 0.86F;
    }

    private static boolean rim(float x, float y) { return !(mask(x + 0.075F, y) && mask(x - 0.075F, y) && mask(x, y + 0.075F) && mask(x, y - 0.075F)); }

    /** Šikmé oko: vnútorný kútik nízko, vonkajší vysoko a ostrý. */
    private static boolean eye(float x, float y) {
        float a = Math.abs(x) - 0.42F, b = y - 0.16F - a * 0.42F;
        return a * a / 0.068F + b * b / (a > 0 ? 0.0075F : 0.0095F) < 1;
    }

    private static boolean skull(float x, float y) {
        float w = y > 0 ? 0.84F : 0.84F - (float) Math.pow(-y, 2.2) * 0.42F;
        return Math.pow(Math.abs(x) / w, 2.6) + Math.pow(Math.max(0, y) / 1.12F, 3) < 1 && y > -1.05F;
    }

    static List<Mote> motes() {
        Random r = new Random(1912);
        List<Mote> out = new ArrayList<>();
        for (float y = -1.12F; y < 1.3F; y += STEP) for (float x = -1.3F; x < 1.31F; x += STEP) {
            float a = x + (r.nextFloat() - 0.5F) * 0.03F, b = y + (r.nextFloat() - 0.5F) * 0.03F, wide = Math.abs(a);
            boolean mask = mask(a, b);
            if (!mask && !skull(a, b)) continue;
            float z = -a * a * 0.5F - Math.abs(b * b * b) * 0.2F;
            // Ústa sú tmavá čiara; všetko pod nimi je čeľusť.
            float line = b - MOUTH + wide * 0.1F, jaw = line < 0.02F ? 1 : 0;
            if (Math.abs(line) < 0.05F && wide < 0.36F) {
                add(out, r, a, b, z + 0.02F, 0, 1, line < 0 ? 1 : 0, false);
                continue;
            }
            // Za ústami je tma, inak by cez otvorené ústa bolo vidieť oblohu.
            if (Math.abs(line + 0.05F) < 0.1F && wide < 0.36F) add(out, r, a, b, z - 0.16F, 0, 1.2F, 0, false);
            boolean rim = mask && rim(a, b);
            if (eye(a, b)) add(out, r, a, b, z + 0.05F, 0xFFFFFF, 0.9F, 0, false);
            else if (rim) add(out, r, a, b, z + 0.05F, shade(0xB07CFF, 0.8F + r.nextFloat() * 0.35F), 0.85F, 0, false);
            else if (!mask && b < 0.1F) {
                // Líca svetlé, spodok a kraje v tieni, chrbát nosa len ako jemné svetlo.
                float cheek = (float) Math.exp(-(Math.pow((wide - 0.42F) / 0.2F, 2) + Math.pow((b + 0.44F) / 0.16F, 2))), nose = wide < 0.08F && b > -0.42F ? 0.3F : 0, k = 0.66F - wide * 0.4F + cheek * 0.36F + nose - (b < -0.9F ? 0.12F : 0);
                add(out, r, a, b, z + nose * 0.2F, shade(0x9A62FF, Math.max(0.16F, k) * (0.8F + r.nextFloat() * 0.4F)), 0.9F, jaw, false);
            } else add(out, r, a, b, z, 0, 1, jaw, false);
        }
        for (int i = 0; i < LOOSE; i++) {
            float at = r.nextFloat() * Mth.TWO_PI, far = 1.2F + r.nextFloat() * r.nextFloat() * 1.5F;
            if (Math.sin(at) < -0.7) continue;
            add(out, r, Mth.cos(at) * far, Mth.sin(at) * far * 1.05F, r.nextFloat() * 0.5F - 0.3F, 0, 0.8F + r.nextFloat() * 0.5F, 0, true);
        }
        return out;
    }

    private static void add(List<Mote> out, Random r, float x, float y, float z, int color, float size, float jaw, boolean loose) {
        var turn = new org.joml.Quaternionf().rotateXYZ((r.nextFloat() - 0.5F) * 0.9F, (r.nextFloat() - 0.5F) * 0.9F, r.nextFloat() * Mth.TWO_PI);
        out.add(new Mote(x, y, z, turn.transform(new Vector3f(1, 0, 0)), turn.transform(new Vector3f(0, 1, 0)), turn.transform(new Vector3f(0, 0, 1)), color, size, jaw, loose));
    }

    private static int shade(int c, float k) { return (int) Math.min(255, (c >> 16 & 255) * k) << 16 | (int) Math.min(255, (c >> 8 & 255) * k) << 8 | (int) Math.min(255, (c & 255) * k); }
}
