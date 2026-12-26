package sk.realms.economy.client.people;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.people.Look;

/** Zloží textúru človeka z vrstiev (tools/art/civ/postavy.py) a pamätá si naposledy použité. */
public final class PersonLooks {
    private static final int MAX = 256, W = 128, H = 64;
    private static final int[] TONES = {0xF8DCC4, 0xEFC6A4, 0xE2B08A, 0xCD9468, 0xB07848, 0x925E36, 0x704526, 0x4F301C};
    private static final int[] HAIRS = {0x2A201C, 0x43301F, 0x5E4026, 0x7C5430, 0xA6743C, 0xD2A858, 0xE8CE8C, 0xA84A26};
    private static final int[] EYES = {0x5A3A20, 0x3E6E9C, 0x4E7A46, 0x6E6A60};
    private static final int[] CLOTHS = {0xB24A3C, 0x3F6A9A, 0x5E8A4A, 0xD0A040, 0x7C5A96, 0x3E8A86, 0xC87840, 0x8A4258,
            0x6C7C8C, 0xC8B48C, 0x4A5A7C, 0x9C6A44, 0xA8B45C, 0xD08C94, 0x56704C, 0xB8644C};
    private static final int[] PANTS = {0x5C4A38, 0x4A4E58, 0x6E6048, 0x3E4438};
    private static final int[] HATS = {0x5A4632, 0x3A3A40, 0x6A5A3C, 0x7A2E2A};
    private static final Map<String, NativeImage> LAYERS = new HashMap<>();
    private static final Map<Key, Identifier> CACHE = new LinkedHashMap<>(64, 0.75F, true);
    private static int next;

    private record Key(int look, int stage, Outfit outfit, boolean props) {
    }

    private PersonLooks() {
    }

    /** 0 bez brady, 1 fúzy, 2 krátka, 3 dlhá brada. */
    public static int beard(int look, int stage) { return Look.female(look) || stage == 0 ? 0 : Look.beard(look); }

    /** Plášť: daný odevom, inak ho nosí jeden zo siedmich ľudí. */
    static boolean cloak(int look, Outfit o) { return o.cloak() > 0 || o.cloak() == 0 && Look.trait(look, 3, 7); }

    /** Mešec na opasku. */
    static boolean pouch(int look, Outfit o) { return o.pouch() || Look.trait(look, 4, 4); }

    /** Šatka na hlave: častejšie staršie ženy. */
    static boolean scarf(int look, Outfit o, int stage) {
        return o.head() == Outfit.BY_PERSON && Look.female(look) && stage > 0 && Look.trait(look, 5, stage >= 2 ? 2 : 6);
    }

    /** Pokrývka hlavy: z odevu, inak podľa človeka (čapica, klobúk alebo nič). */
    static int head(int look, Outfit o, int stage) {
        if (o.head() != Outfit.BY_PERSON) return o.head();
        if (stage == 0 || scarf(look, o, stage)) return Outfit.BARE;
        int r = Look.roll(look, 6, 8);
        return Look.female(look) ? r == 0 ? Outfit.BRIMMED : Outfit.BARE : r < 2 ? Outfit.CAP : r == 2 ? Outfit.BRIMMED : Outfit.BARE;
    }

    /** {@code props}: rekvizity večera v paláci (kreslí tools/art/civ/tanec.py). */
    public static Identifier texture(int look, int stage, Outfit outfit, boolean props) {
        Key key = new Key(look & 0xFFFFF, stage, outfit, props);
        Identifier id = CACHE.get(key);
        if (id != null) return id;
        if (CACHE.size() >= MAX) {
            var old = CACHE.entrySet().iterator();
            Minecraft.getInstance().getTextureManager().release(old.next().getValue());
            old.remove();
        }
        id = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "dynamic/person_" + next++);
        NativeImage image = compose(look, stage, outfit, props);
        Identifier name = id;
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(name::toString, image));
        CACHE.put(key, id);
        return id;
    }

    private static NativeImage compose(int look, int stage, Outfit o, boolean props) {
        NativeImage im = new NativeImage(W, H, true);
        String who = Look.female(look) ? "f" : "m";
        // Každý má o kúsok iný odtieň vlasov.
        int shade = Look.roll(look, 19, 7) - 3, hair = mix(HAIRS[Look.hair(look)], shade < 0 ? 0x1A1210 : 0xF0DCC0, Math.abs(shade) * 0.05F);
        if (stage == 2) hair = mix(hair, 0xB4B0A8, 0.4F);
        if (stage == 3) hair = mix(hair, 0xE4E0D8, 0.85F);
        int cloth = CLOTHS[Look.cloth(look)];
        paint(im, "skin", TONES[Look.tone(look)]);
        if (Look.patches(look)) paint(im, "patches", 0xFFFFFF);
        paint(im, "nose_" + Look.nose(look), 0xFFFFFF);
        if (Look.freckles(look)) paint(im, "freckles", 0xFFFFFF);
        if (stage == 3) paint(im, "age", 0xFFFFFF);
        paint(im, "eyes", 0xFFFFFF);
        paint(im, "iris", EYES[Look.eyes(look)]);
        paint(im, "mouth_" + Look.mouth(look), 0xFFFFFF);
        if (Look.female(look)) paint(im, "lashes", 0xFFFFFF);
        paint(im, "brow_" + Look.brow(look), hair);
        if (stage > 0 && Look.scar(look)) paint(im, "scar", 0xFFFFFF);
        paint(im, "pants", PANTS[Look.cloth(look) & 3]);
        paint(im, "cloth_" + who + Look.cut(look), cloth);
        paint(im, "belt_" + who + Look.cut(look), 0xFFFFFF);
        paint(im, "boots", 0xFFFFFF);
        int beard = beard(look, stage);
        if (beard > 0) paint(im, "beard_" + beard, hair);
        paint(im, "hair_" + who + Look.style(look), hair);
        if (sk.realms.economy.people.Life.glasses(look, sk.realms.economy.people.Life.typical(stage))) paint(im, "glasses", 0xFFFFFF);
        if (scarf(look, o, stage)) paint(im, "scarf", CLOTHS[(Look.cloth(look) + 5) & 15]);
        if (o.head() == Outfit.BY_PERSON) {
            int head = head(look, o, stage);
            if (head == Outfit.CAP) paint(im, "plaincap", mix(cloth, 0x2A2A28, 0.5F));
            if (head == Outfit.BRIMMED) paint(im, "plainhat", Look.female(look) ? 0xDCC27A : HATS[Look.roll(look, 7, HATS.length)]);
        }
        paint(im, "cloak", o.cloak() > 0 ? o.cloak() : mix(CLOTHS[(Look.cloth(look) + 7) & 15], 0x30302C, 0.45F));
        paint(im, "gear", 0xFFFFFF);
        if (o.pack()) paint(im, "straps", 0xFFFFFF);
        if (props) paint(im, "props", 0xFFFFFF);
        if (!o.layer().isEmpty()) paint(im, "job_" + o.layer(), 0xFFFFFF);
        return im;
    }

    private static int mix(int a, int b, float t) {
        int out = 0;
        for (int sh = 0; sh <= 16; sh += 8) out |= (int) ((a >> sh & 255) * (1 - t) + (b >> sh & 255) * t) << sh;
        return out;
    }

    /** Nanesie vrstvu vynásobenú farbou; polopriehľadné body sa zmiešajú s podkladom. */
    private static void paint(NativeImage im, String layer, int tint) {
        NativeImage l = LAYERS.computeIfAbsent(layer, PersonLooks::read);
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
        Identifier id = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "textures/entity/person/" + layer + ".png");
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(id)) {
            return NativeImage.read(in);
        } catch (IOException e) {
            RealmsEconomy.LOGGER.error("Chýba vrstva vzhľadu {}", id, e);
            return new NativeImage(W, H, true);
        }
    }
}
