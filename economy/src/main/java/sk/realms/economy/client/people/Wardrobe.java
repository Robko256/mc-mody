package sk.realms.economy.client.people;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.people.Look;

/**
 * Šatník ľudí mesta (moderný stredovek a antika): podľa vzhľadu, veku a povolania vyberie odev, farby, účes, tvár a vec do ruky.
 * Nič sa neukladá, ten istý človek vyzerá vždy rovnako.
 */
public final class Wardrobe {
    private static final int MAX = 1024;
    private static final int[] TONES = {0xF8DCC4, 0xEFC6A4, 0xE2B08A, 0xCD9468, 0xB07848, 0x925E36, 0x704526, 0x4F301C};
    private static final int[] HAIRS = {0x2A201C, 0x43301F, 0x5E4026, 0x7C5430, 0xA6743C, 0xD2A858, 0xE8CE8C, 0xA84A26};
    /** Odvážne farbené vlasy malej časti mladých. */
    private static final int[] DYES = {0xD8326A, 0x3F6FD0, 0x8A4AD0, 0xE8E4DC, 0xE0602A, 0x2FA0A8};
    private static final int[] EYES = {0x4A2E1A, 0x3E6E9C, 0x4E7A46, 0x6E6A60};
    private static final int[] DARK = {0x22242C, 0x2F3A57, 0x3A2028, 0x24403E, 0x3E2E4E, 0x4A3222, 0x5A1C28, 0x2E3E2C};
    private static final int[] RICH = {0xB3202F, 0x1F6F86, 0xD8A03C, 0x7A3A8A, 0xC8622A, 0x3F6FB0, 0xD8506A, 0x4F7A4A, 0x9A3A4E, 0x2F8F8A, 0xB87A3A, 0x5F5FA8};
    private static final int[] LIGHT = {0xF2EDE0, 0xE8D0B8, 0xE8A0B8, 0xAFC8E0, 0xF0D890, 0xD8C8E4, 0xC8DCC8, 0xF0C0A0};

    /** Odevy ľudí bez práce. */
    static final String[] MEN = {"bankar", "uctovnik", "kupec", "versovnik", "rytier", "lutnista", "lagos", "chudak", "svihak", "svihak", "zapasnik", "filozof", "par1", "par1", "par2", "par2", "kapucniak", "lodiar", "ucenec", "gotik"};
    static final String[] WOMEN = {"pravnicka", "konzulka", "dedicka", "doskarka", "punkerka", "gotik", "ohnostrojka", "atletka", "studentka", "maskara", "sari", "kimono", "vdova", "tanecnica", "cestovatelka", "cestovatelka", "remeselnicka", "mamka", "mamka", "ucitelka"};
    static final String[] OLD_MEN = {"filozof", "bankar", "chudak", "ucenec", "uctovnik", "par2"}, OLD_WOMEN = {"starena", "starena", "dedicka", "vdova", "bylinkarka", "sari"};
    static final String[] BOYS = {"chlapec", "chlapec", "skolak", "kapucniak"}, GIRLS = {"dievca", "dievca", "skolak", "kapucniak"};
    /** Práca (vrstva odevu z {@link Outfits}): odevy mužov | odevy žien. */
    static final Map<String, String> JOBS = Map.ofEntries(Map.entry("clerk", "uctovnik,bankar,svihak|pravnicka,uctovnik"), Map.entry("priest", "knaz|knaz"), Map.entry("scholar", "ucenec,filozof|ucenec,studentka"),
            Map.entry("smith", "kovac|kovac"), Map.entry("builder", "stavitel|stavitel"), Map.entry("mason", "kamenar|kamenar"), Map.entry("farmer", "rolnik|rolnik"), Map.entry("cook", "kuchar|kuchar"),
            Map.entry("fisher", "rybar|rybar"), Map.entry("forester", "lesnik|lesnik"), Map.entry("carpenter", "tesar|remeselnicka,tesar"), Map.entry("trader", "kupec,korenar,lagos|sari,cestovatelka,korenar,dedicka"),
            Map.entry("baker", "pekar|pekar"), Map.entry("brewer", "pivovarnik|pivovarnik"), Map.entry("courier", "posol|posol"), Map.entry("guard", "strazkyna|strazkyna"), Map.entry("healer", "lekarka|lekarka"),
            Map.entry("herbalist", "korenar|bylinkarka"), Map.entry("keeper", "skladnik,hasic|skladnik,hasic"), Map.entry("miner", "banik|banik"), Map.entry("shipwright", "lodiar,kapitan|lodiar,kapitan"),
            Map.entry("steward", "bankar,svihak|konzulka"), Map.entry("teacher", "ucenec,uctovnik|ucitelka"), Map.entry("innkeeper", "pivovarnik,svihak|krcmarka"),
            Map.entry("bather", "filozof,lagos|atletka,sari"), Map.entry("gladiator", "rytier,zapasnik|atletka"));
    /** Čo má kto v ruke, keď ju má voľnú; prázdne miesto = nič. */
    static final Map<String, String> PROPS = Map.ofEntries(Map.entry("pravnicka", "kufor,kniha,zvitok"), Map.entry("bankar", "kufor,kufor,"), Map.entry("uctovnik", "pocitadlo,doska,kniha"), Map.entry("konzulka", "zvitok,"),
            Map.entry("svihak", "palica,pohar,"), Map.entry("dedicka", "macka,kabelka,"), Map.entry("vdova", "kabelka,sviecka,"), Map.entry("strazkyna", "halapartna"), Map.entry("stavitel", "kladivo,doska"), Map.entry("lekarka", "doska,"),
            Map.entry("posol", "list,zvitok"), Map.entry("kapitan", "zvitok,"), Map.entry("doskarka", "doskakolies"), Map.entry("versovnik", "list,"), Map.entry("lutnista", "lutna"), Map.entry("studentka", "kniha"), Map.entry("ucitelka", "kniha,doska"),
            Map.entry("ucenec", "kniha,zvitok"), Map.entry("filozof", "palica,zvitok"), Map.entry("korenar", "podnos"), Map.entry("kupec", "doska,zvitok"), Map.entry("lagos", "podnos,"), Map.entry("krcmarka", "pohar,podnos"), Map.entry("bylinkarka", "kosik,kvety"),
            Map.entry("skladnik", "doska,"), Map.entry("hasic", "vedro"), Map.entry("rolnik", "kosik,"), Map.entry("tesar", "kladivo"), Map.entry("kovac", "kladivo"), Map.entry("kamenar", "kladivo"), Map.entry("remeselnicka", "kladivo,doska"),
            Map.entry("cestovatelka", "kniha,kabelka,"), Map.entry("mamka", "kosik,kvety,"), Map.entry("par1", "kvety,,"), Map.entry("par2", "pohar,,"), Map.entry("knaz", "zezlo,kniha"), Map.entry("chudak", "palica,,"), Map.entry("skolak", "kniha,"),
            Map.entry("kapucniak", "doskakolies,,"), Map.entry("sari", "kvety,kosik,"), Map.entry("kimono", "kvety,"), Map.entry("maskara", "kvety,,"), Map.entry("starena", "palica,kosik"), Map.entry("rybar", "vedro"), Map.entry("banik", "vedro,"));
    static final String[][] HAIR_F = {{"bob", "korunka", "kudry"}, {"copy", "dvacopy", "pazik"}, {"vlny", "polovica", "undercut"}, {"rovne", "vlny", "ulizane"}, {"drdol", "uzol", "kratke"}, {"cop", "vrkoc", "bob"}, {"rovne", "strapate", "ciro"}, {"afro", "dredy", "kudry"}};
    static final String[][] HAIR_M = {{"kratke", "ulizane", "fade"}, {"fade", "undercut", "kratke"}, {"strapate", "kudry", "kratke"}, {"vlny", "mullet", "polovica"}, {"ulizane", "pleska", "kratke"}, {"undercut", "fade", "ciro"}, {"uzol", "cop", "strapate"}, {"afro", "dredy", "kudry"}};
    /** Čo sa zmestí pod klobúk. */
    private static final List<String> UNDER = List.of("kratke", "fade", "vlny", "bob", "copy", "cop", "dredy", "undercut", "rovne", "dvacopy", "vrkoc", "pazik", "mullet", "polovica", "ulizane");

    private static final Map<Key, Dress> CACHE = new LinkedHashMap<>(64, 0.75F, true);

    private record Key(int look, int stage, String job) {
    }

    /** Hotový človek: odev, hlava s tvárou, vlasy, vec do ruky a farby priehradiek. */
    public record Dress(PersonMesh.Part outfit, List<PersonMesh.Part> face, PersonMesh.@Nullable Part hair, PersonMesh.@Nullable Part prop, int[] tints) {
    }

    private Wardrobe() {
    }

    public static Dress of(int look, int stage, Outfit outfit) {
        return CACHE.size() > MAX ? clear(look, stage, outfit) : CACHE.computeIfAbsent(new Key(look & 0xFFFFF, stage, outfit.layer()), k -> make(look, stage, outfit.layer()));
    }

    private static Dress clear(int look, int stage, Outfit outfit) {
        CACHE.clear();
        return of(look, stage, outfit);
    }

    private static String pick(int look, int salt, String... from) { return from[Look.roll(look, salt, from.length)]; }

    static String outfit(int look, int stage, String job) {
        boolean female = Look.female(look);
        if (stage == 0) return pick(look, 30, female ? GIRLS : BOYS);
        String of = JOBS.get(job);
        if (of != null) return pick(look, 30, of.split("\\|")[female ? 1 : 0].split(","));
        if (stage == 3) return pick(look, 30, female ? OLD_WOMEN : OLD_MEN);
        return Look.trousers(look) ? pick(look, 30, "uctovnik", "par1", "versovnik", "cestovatelka", "doskarka", "stavitel") : pick(look, 30, female ? WOMEN : MEN);
    }

    static Dress make(int look, int stage, String job) {
        PersonMesh mesh = PersonMesh.get();
        boolean female = Look.female(look), grown = stage > 0;
        String name = outfit(look, stage, job);
        PersonMesh.Part outfit = mesh.part("odev_" + name);
        int[] tints = new int[PersonMesh.SLOTS];
        // Pleť dvoch ľudí toho istého odtieňa sa ešte trochu líši.
        int tone = Look.tone(look), warm = Look.roll(look, 31, 3) - 1;
        tints[PersonMesh.SKIN] = tint(warm == 0 ? TONES[tone] : mix(TONES[tone], TONES[Math.clamp(tone + warm, 0, 7)], 0.4F));
        int shade = Look.roll(look, 19, 7) - 3, hair = mix(HAIRS[Look.hair(look)], shade < 0 ? 0x1A1210 : 0xF0DCC0, Math.abs(shade) * 0.05F);
        if (stage == 1 && PersonLooks.beard(look, stage) == 0 && Look.trait(look, 32, 9)) hair = DYES[Look.roll(look, 33, DYES.length)];
        if (stage == 2) hair = mix(hair, 0xB4B0A8, 0.4F);
        if (stage == 3) hair = mix(hair, 0xE4E0D8, 0.85F);
        tints[PersonMesh.HAIR] = tint(hair);
        tints[PersonMesh.IRIS] = tint(EYES[Look.eyes(look)]);
        // Tretina odevov ostane v pôvodných farbách, ostatné dostanú iné z tej istej skupiny (tmavé za tmavé), aby kontrast sedel; výstroj bojovníkov sa nefarbí.
        for (int i = 0; i < 3; i++) {
            int c = i < outfit.colors().length ? outfit.colors()[i] : 0xFFFFFF;
            if (i < outfit.colors().length && !job.equals("gladiator") && !Look.trait(look, 34, 3) && (i == 0 || Look.trait(look, 35 + i, 2))) {
                int light = ((c >> 16 & 255) * 3 + (c >> 8 & 255) * 6 + (c & 255)) / 10;
                int[] from = light < 62 ? DARK : light > 190 ? LIGHT : RICH;
                c = from[Look.roll(look, 38 + i, from.length)];
            }
            tints[PersonMesh.CLOTH + i] = tint(c);
        }
        List<PersonMesh.Part> face = new ArrayList<>();
        face.add(mesh.part("hlava_lebka"));
        face.add(mesh.part("hlava_oboc" + Look.brow(look)));
        if (female) face.add(mesh.part("hlava_riasy"));
        if (female && grown && Look.trait(look, 41, 2)) face.add(mesh.part("hlava_pery" + Look.roll(look, 42, 3)));
        else face.add(mesh.part("hlava_usta" + Look.mouth(look)));
        if (Look.trait(look, 43, female || !grown ? 3 : 8) && tone < 6) face.add(mesh.part("hlava_rumenec"));
        if (Look.freckles(look)) face.add(mesh.part("hlava_pehy"));
        if (Look.patches(look)) face.add(mesh.part("hlava_skvrny"));
        if (grown && Look.scar(look)) face.add(mesh.part("hlava_jazva"));
        if (stage == 3) face.add(mesh.part("hlava_vrasky"));
        if (Look.glasses(look, stage)) face.add(mesh.part("hlava_okuliare" + Look.roll(look, 44, 2)));
        int beard = PersonLooks.beard(look, stage);
        if (beard > 0) face.add(mesh.part("hlava_" + (beard == 1 ? "fuzy" : beard == 3 ? "brada2" : "brada" + Look.roll(look, 45, 2))));
        String style = pick(look, 46, (female ? HAIR_F : HAIR_M)[Look.style(look)]);
        boolean bald = !female && grown && Look.trait(look, 47, stage == 1 ? 14 : stage == 2 ? 6 : 3);
        if (bald) style = stage == 1 ? null : "pleska";
        if (style != null && outfit.covers() && !UNDER.contains(style)) style = female ? "vlny" : "kratke";
        String prop = PROPS.containsKey(name) ? pick(look, 48, PROPS.get(name).split(",", -1)) : "";
        if (stage == 3 && !Look.trait(look, 49, 3)) prop = "palica";
        return new Dress(outfit, List.copyOf(face), style == null || outfit.hides() ? null : mesh.part("hlava_vlas_" + style), prop.isEmpty() ? null : mesh.part("vec_" + prop), tints);
    }

    /** Textúra priehradky má svetlý bod na 224, aby v nej bolo miesto aj na odlesk. Svetlá farba sa zosvetlí len toľko, aby nestratila odtieň. */
    private static int tint(int rgb) {
        int top = Math.max(224, Math.max(rgb >> 16 & 255, Math.max(rgb >> 8 & 255, rgb & 255))), out = 0xFF;
        for (int sh = 16; sh >= 0; sh -= 8) out = out << 8 | (rgb >> sh & 255) * 255 / top;
        return out;
    }

    private static int mix(int a, int b, float t) {
        int out = 0;
        for (int sh = 0; sh <= 16; sh += 8) out |= (int) ((a >> sh & 255) * (1 - t) + (b >> sh & 255) * t) << sh;
        return out;
    }
}
