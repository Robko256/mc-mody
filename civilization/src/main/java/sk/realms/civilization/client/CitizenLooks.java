package sk.realms.civilization.client;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Look;

/** Zloží textúru obyvateľa z vrstiev (tools/art/civ/postavy.py) a pamätá si naposledy použité. */
final class CitizenLooks {
    private static final int MAX = 256, W = 128, H = 64;
    private static final int[] TONES = {0xF8DCC4, 0xEFC6A4, 0xE2B08A, 0xCD9468, 0xB07848, 0x925E36, 0x704526, 0x4F301C};
    private static final int[] HAIRS = {0x2A201C, 0x43301F, 0x5E4026, 0x7C5430, 0xA6743C, 0xD2A858, 0xE8CE8C, 0xA84A26};
    private static final int[] EYES = {0x5A3A20, 0x3E6E9C, 0x4E7A46, 0x6E6A60};
    private static final int[] CLOTHS = {0xB24A3C, 0x3F6A9A, 0x5E8A4A, 0xD0A040, 0x7C5A96, 0x3E8A86, 0xC87840, 0x8A4258,
            0x6C7C8C, 0xC8B48C, 0x4A5A7C, 0x9C6A44, 0xA8B45C, 0xD08C94, 0x56704C, 0xB8644C};
    private static final int[] PANTS = {0x5C4A38, 0x4A4E58, 0x6E6048, 0x3E4438};
    private static final Map<String, NativeImage> LAYERS = new HashMap<>();
    private static final Map<Integer, Identifier> CACHE = new LinkedHashMap<>(64, 0.75F, true);

    private CitizenLooks() {
    }

    /** 0 bez brady, 1 fúzy, 2 krátka, 3 dlhá brada. */
    static int beard(int look, int stage) { return Look.female(look) || stage == 0 ? 0 : Look.beard(look); }

    static Identifier texture(int look, Job job, int stage) { return texture(look, job, stage, 0); }

    /** {@code evening}: 0 cez deň, 1 večer v paláci (bez pracovného odevu a s rekvizitami), 2 navyše tanečný odev. */
    static Identifier texture(int look, Job job, int stage, int evening) {
        int key = look & 0xFFFFF | job.ordinal() << 20 | stage << 25 | evening << 27;
        Identifier id = CACHE.get(key);
        if (id != null) return id;
        if (CACHE.size() >= MAX) {
            var old = CACHE.entrySet().iterator();
            Minecraft.getInstance().getTextureManager().release(old.next().getValue());
            old.remove();
        }
        id = Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "dynamic/citizen_" + Integer.toHexString(key));
        NativeImage image = compose(look, job, stage, evening);
        Identifier name = id;
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(name::toString, image));
        CACHE.put(key, id);
        return id;
    }

    private static NativeImage compose(int look, Job job, int stage, int evening) {
        NativeImage im = new NativeImage(W, H, true);
        String who = Look.female(look) ? "f" : "m";
        int hair = HAIRS[Look.hair(look)];
        if (stage == 2) hair = mix(hair, 0xB4B0A8, 0.4F);
        if (stage == 3) hair = mix(hair, 0xE4E0D8, 0.85F);
        int cloth = CLOTHS[Look.cloth(look)];
        paint(im, "skin", TONES[Look.tone(look)]);
        if (stage == 3) paint(im, "age", 0xFFFFFF);
        paint(im, "eyes", 0xFFFFFF);
        paint(im, "iris", EYES[Look.eyes(look)]);
        paint(im, "mouth", 0xFFFFFF);
        if (Look.female(look)) paint(im, "lashes", 0xFFFFFF);
        paint(im, "brow", hair);
        paint(im, "pants", PANTS[Look.cloth(look) & 3]);
        paint(im, "cloth_" + who + Look.cut(look), cloth);
        paint(im, "belt_" + who + Look.cut(look), 0xFFFFFF);
        paint(im, "boots", 0xFFFFFF);
        int beard = beard(look, stage);
        if (beard > 0) paint(im, "beard_" + beard, hair);
        paint(im, "hair_" + who + Look.style(look), hair);
        if (evening > 0) paint(im, "props", 0xFFFFFF);
        if (job == Job.HOST) paint(im, (evening == 2 ? "job_dancer_" : "job_host_") + who, 0xFFFFFF);
        else if (evening == 0 && (job.workplace() || job == Job.BUILDER)) paint(im, "job_" + job.key(), 0xFFFFFF);
        return im;
    }

    private static int mix(int a, int b, float t) {
        int out = 0;
        for (int sh = 0; sh <= 16; sh += 8) out |= (int) ((a >> sh & 255) * (1 - t) + (b >> sh & 255) * t) << sh;
        return out;
    }

    /** Nanesie vrstvu vynásobenú farbou; polopriehľadné body sa zmiešajú s podkladom. */
    private static void paint(NativeImage im, String layer, int tint) {
        NativeImage l = LAYERS.computeIfAbsent(layer, CitizenLooks::read);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            int p = l.getPixel(x, y), a = p >>> 24;
            if (a == 0) continue;
            int under = im.getPixel(x, y), color = 0;
            for (int sh = 0; sh <= 16; sh += 8) {
                int v = (p >> sh & 255) * (tint >> sh & 255) / 255;
                color |= (v * a + (under >> sh & 255) * (255 - a)) / 255 << sh;
            }
            im.setPixel(x, y, 0xFF000000 | color);
        }
    }

    private static NativeImage read(String layer) {
        Identifier id = Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "textures/entity/citizen/" + layer + ".png");
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(id)) {
            return NativeImage.read(in);
        } catch (IOException e) {
            RealmsCivilization.LOGGER.error("Chýba vrstva vzhľadu {}", id, e);
            return new NativeImage(W, H, true);
        }
    }
}
