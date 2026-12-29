package sk.realms.economy.client.people;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.people.Life;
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
    private static final int[] DYES = {0xD8326A, 0x3F6FD0, 0x8A4AD0, 0xE0602A, 0xB02838};
    private static final int[] EYES = {0x4A2E1A, 0x3E6E9C, 0x5A7A8A, 0x6E6A60};
    private static final int[] DARK = {0x22242C, 0x2F3A57, 0x3A2028, 0x2A3444, 0x3E2E4E, 0x4A3222, 0x5A1C28, 0x3E3A34};
    private static final int[] RICH = {0xB3202F, 0x2A5F96, 0xD8A03C, 0x7A3A8A, 0xC8622A, 0x3F6FB0, 0xD8506A, 0x8A6A4A, 0x9A3A4E, 0x3A7AA8, 0xB87A3A, 0x5F5FA8};
    private static final int[] LIGHT = {0xF2EDE0, 0xE8D0B8, 0xE8A0B8, 0xAFC8E0, 0xF0D890, 0xD8C8E4, 0xD8D0C0, 0xF0C0A0};

    /** Odevy ľudí bez práce podľa obdobia života ({@link Life.Phase}): muži a ženy. Batoľa, dieťa, dospievajúci, mladý, dospelý, zrelý, senior, starec. */
    static final String[][] MEN = {{"batola", "batola", "tunika"}, {"chlapec", "chlapec", "skolak", "tunika", "ucnik", "pastierik", "kapucniak"}, {"skolak", "ucnik", "ucnik", "student", "student", "kapucniak", "pastierik", "tunika"},
            {"student", "versovnik", "rytier", "lutnista", "svihak", "zapasnik", "par1", "par1", "par2", "kapucniak", "lodiar", "gotik", "ucenec"},
            {"bankar", "uctovnik", "kupec", "versovnik", "rytier", "lagos", "svihak", "svihak", "zapasnik", "par1", "par2", "par2", "lodiar", "ucenec", "gotik", "chudak"},
            {"bankar", "bankar", "uctovnik", "kupec", "kupec", "lagos", "par2", "svihak", "filozof", "ucenec", "patricij", "chudak"},
            {"dedko", "dedko", "patricij", "filozof", "bankar", "ucenec", "uctovnik", "chudak"}, {"dedko", "dedko", "dedko", "patricij", "patricij", "filozof", "filozof", "ucenec"}};
    static final String[][] WOMEN = {{"batolka", "batolka", "batola"}, {"dievca", "dievca", "skolak", "dcera", "dcera", "peplos", "kapucniak"}, {"slecna", "slecna", "dcera", "peplos", "studentka", "skolak", "dievca"},
            {"slecna", "studentka", "peplos", "doskarka", "punkerka", "gotik", "ohnostrojka", "atletka", "maskara", "sari", "kimono", "tanecnica", "cestovatelka"},
            {"pravnicka", "konzulka", "dedicka", "punkerka", "gotik", "ohnostrojka", "atletka", "sari", "kimono", "tanecnica", "cestovatelka", "remeselnicka", "mamka", "mamka", "ucitelka", "peplos"},
            {"pravnicka", "konzulka", "konzulka", "dedicka", "dedicka", "sari", "kimono", "cestovatelka", "remeselnicka", "mamka", "ucitelka", "vdova"},
            {"babka", "starena", "dedicka", "vdova", "bylinkarka", "sari", "ucitelka"}, {"babka", "babka", "babka", "starena", "starena", "vdova", "sari"}};
    /** Práca (vrstva odevu z {@link Outfits}): odevy mužov | odevy žien. */
    static final Map<String, String> JOBS = Map.ofEntries(Map.entry("beggar", "chudak|chudak"), Map.entry("magnate", "patricij,svihak|dedicka"), Map.entry("clerk", "uctovnik,bankar,svihak|pravnicka,uctovnik"), Map.entry("priest", "farar|farar"), Map.entry("seminarian", "seminarista|seminarista"), Map.entry("archbishop", "arcibiskup|arcibiskup"), Map.entry("bishop", "biskup|biskup"), Map.entry("cardinal", "kardinal|kardinal"), Map.entry("pope", "papez|papez"), Map.entry("exorcist", "exorcista|exorcista"), Map.entry("benedictine", "benediktin|benediktin"), Map.entry("franciscan", "frantiskan|frantiskan"), Map.entry("dominican", "dominikan|dominikan"), Map.entry("jesuit", "jezuita|jezuita"), Map.entry("scholar", "ucenec,filozof|ucenec,studentka"),
            Map.entry("smith", "kovac|kovac"), Map.entry("builder", "stavitel|stavitel"), Map.entry("mason", "kamenar|kamenar"), Map.entry("farmer", "rolnik|rolnik"), Map.entry("cook", "kuchar|kuchar"),
            Map.entry("fisher", "rybar|rybar"), Map.entry("forester", "lesnik|lesnik"), Map.entry("carpenter", "tesar|remeselnicka,tesar"), Map.entry("trader", "kupec,korenar,lagos|sari,cestovatelka,korenar,dedicka"),
            Map.entry("baker", "pekar|pekar"), Map.entry("brewer", "pivovarnik|pivovarnik"), Map.entry("courier", "posol|posol"), Map.entry("guard", "strazkyna|strazkyna"), Map.entry("healer", "lekarka|lekarka"),
            Map.entry("herbalist", "korenar|bylinkarka"), Map.entry("keeper", "skladnik,hasic|skladnik,hasic"), Map.entry("miner", "banik|banik"), Map.entry("shipwright", "lodiar,kapitan|lodiar,kapitan"),
            Map.entry("steward", "bankar,svihak|konzulka"), Map.entry("teacher", "ucenec,uctovnik|ucitelka"), Map.entry("innkeeper", "pivovarnik,svihak|krcmarka"),
            Map.entry("bather", "filozof,lagos|atletka,sari"), Map.entry("gladiator", "rytier,zapasnik|atletka"));
    /** Čo má kto v ruke, keď ju má voľnú; prázdne miesto = nič. */
    static final Map<String, String> PROPS = Map.ofEntries(Map.entry("pravnicka", "kufor,kniha,zvitok"), Map.entry("bankar", "kufor,kufor,"), Map.entry("uctovnik", "pocitadlo,doska,kniha"), Map.entry("konzulka", "zvitok,"),
            Map.entry("svihak", "pohar,list,"), Map.entry("dedicka", "macka,kabelka,"), Map.entry("vdova", "kabelka,sviecka,"), Map.entry("strazkyna", "halapartna"), Map.entry("stavitel", "kladivo,doska"), Map.entry("lekarka", "doska,"),
            Map.entry("posol", "list,zvitok"), Map.entry("kapitan", "zvitok,"), Map.entry("doskarka", "doskakolies"), Map.entry("versovnik", "list,"), Map.entry("lutnista", "lutna"), Map.entry("studentka", "kniha"), Map.entry("ucitelka", "kniha,doska"),
            Map.entry("ucenec", "kniha,zvitok"), Map.entry("filozof", "zvitok,kniha"), Map.entry("korenar", "podnos"), Map.entry("kupec", "doska,zvitok"), Map.entry("lagos", "podnos,"), Map.entry("krcmarka", "pohar,podnos"), Map.entry("bylinkarka", "kosik,kvety"),
            Map.entry("skladnik", "doska,"), Map.entry("hasic", "vedro"), Map.entry("rolnik", "kosik,"), Map.entry("tesar", "kladivo"), Map.entry("kovac", "kladivo"), Map.entry("kamenar", "kladivo"), Map.entry("remeselnicka", "kladivo,doska"),
            Map.entry("cestovatelka", "kniha,kabelka,"), Map.entry("mamka", "kosik,kvety,"), Map.entry("par1", "kvety,,"), Map.entry("par2", "pohar,,"), Map.entry("knaz", "zezlo,kniha"), Map.entry("biskup", "zezlo"), Map.entry("arcibiskup", "zezlo"), Map.entry("farar", "kniha"), Map.entry("exorcista", "kniha"), Map.entry("benediktin", "kniha"), Map.entry("frantiskan", "kosik"), Map.entry("dominikan", "zvitok"), Map.entry("jezuita", "kniha"), Map.entry("kardinal", "kniha,zvitok"), Map.entry("papez", "zezlo"), Map.entry("chudak", "kosik,,"), Map.entry("skolak", "kniha,"),
            Map.entry("kapucniak", "doskakolies,,"), Map.entry("sari", "kvety,kosik,"), Map.entry("kimono", "kvety,"), Map.entry("maskara", "kvety,,"), Map.entry("starena", "kosik,kvety,"), Map.entry("babka", "kosik,kvety,"), Map.entry("dedko", "kniha,pohar,"), Map.entry("patricij", "zvitok,"), Map.entry("student", "kniha,zvitok,"), Map.entry("slecna", "kvety,kniha,"), Map.entry("dcera", "kosik,,"), Map.entry("pastierik", "kosik,,"), Map.entry("ucnik", "kladivo,,"), Map.entry("rybar", "vedro"), Map.entry("banik", "vedro,"));
    /** Účesy dospelých: osem druhov podľa človeka ({@link Look#style}), posledný sú drobné kučery. Každých asi desať rokov si človek vyberie iný. */
    static final String[][] HAIR_F = {{"bob", "korunka", "kudry", "mikado", "vlk"}, {"copy", "dvacopy", "pazik", "uzliky", "konsky"}, {"vlny", "polovica", "undercut", "lokne", "konsky"}, {"rovne", "vlny", "ulizane", "patka", "bob"},
            {"drdol", "uzol", "kratke", "mikado", "culik"}, {"cop", "vrkoc", "bob", "konsky", "lokne"}, {"rovne", "strapate", "ciro", "vlk", "pazik"}, {"afro", "dredy", "kudry", "uzliky", "lokne"}};
    static final String[][] HAIR_M = {{"kratke", "ulizane", "fade", "patka", "cesar"}, {"fade", "undercut", "kratke", "cesar", "patka"}, {"strapate", "kudry", "kratke", "vlk", "patka"}, {"vlny", "mullet", "polovica", "vlk", "cop"},
            {"ulizane", "patka", "kratke", "cesar", "fade"}, {"undercut", "fade", "ciro", "strapate", "mullet"}, {"uzol", "cop", "strapate", "vlk", "culik"}, {"afro", "dredy", "kudry", "fade", "cesar"}};
    /** Účesy detí a starých: rovné vlasy | kučery. */
    private static final String[][] BABY = {{"chmyri", "chmyri", "palmicka", "kratke"}, {"chmyri", "kudry", "palmicka"}};
    private static final String[][] KID_F = {{"copy", "dvacopy", "uzliky", "culik", "pazik", "bob", "vrkoc", "palmicka"}, {"uzliky", "kudry", "afro", "copy"}}, KID_M = {{"misa", "misa", "strapate", "kratke", "patka", "pazik"}, {"kudry", "afro", "fade"}};
    private static final String[][] OLD_F = {{"drdol", "sivycop", "sivycop", "trvala", "trvala", "korunka", "bob", "kratke"}, {"trvala", "kudry", "sivycop"}}, OLD_M = {{"kratke", "ulizane", "patka", "cesar", "vlny"}, {"kratke", "kudry", "cesar"}};
    /** Čo sa zmestí pod klobúk. */
    private static final List<String> UNDER = List.of("kratke", "fade", "vlny", "bob", "copy", "cop", "dredy", "undercut", "rovne", "dvacopy", "vrkoc", "pazik", "mullet", "polovica", "ulizane", "cesar", "patka", "culik", "ustup", "veniec", "sivycop", "chmyri", "vlk");

    private static final Map<Key, Dress> CACHE = new LinkedHashMap<>(64, 0.75F, true);

    private record Key(int look, int age, String job) {
    }

    /** Hotový človek: odev, hlava s tvárou, vlasy, vec do ruky a farby priehradiek. */
    public record Dress(PersonMesh.Part outfit, List<PersonMesh.Part> face, PersonMesh.@Nullable Part hair, PersonMesh.@Nullable Part prop, int[] tints) {
    }

    private Wardrobe() {
    }

    public static Dress of(int look, int age, Outfit outfit) {
        return CACHE.size() > MAX ? clear(look, age, outfit) : CACHE.computeIfAbsent(new Key(look & 0xFFFFF, age, outfit.layer()), k -> make(look, age, outfit.layer()));
    }

    private static Dress clear(int look, int age, Outfit outfit) {
        CACHE.clear();
        return of(look, age, outfit);
    }

    private static String pick(int look, int salt, String... from) { return from[Look.roll(look, salt, from.length)]; }

    static String outfit(int look, int age, String job) {
        boolean female = Look.female(look);
        int phase = Life.phase(age).ordinal(), turn = Life.style(look, age);
        String of = JOBS.get(job);
        if (of != null && age >= Life.ADULT) return pick(look, 30, of.split("\\|")[female ? 1 : 0].split(","));
        if (phase >= Life.Phase.YOUNG.ordinal() && phase < Life.Phase.SENIOR.ordinal() && Look.trousers(look)) return phase == Life.Phase.MATURE.ordinal() ? pick(look, 60 + turn, "uctovnik", "cestovatelka", "stavitel") : pick(look, 60 + turn, "uctovnik", "par1", "versovnik", "cestovatelka", "doskarka", "stavitel");
        return pick(look, 60 + turn, (female ? WOMEN : MEN)[phase]);
    }

    /** Účes podľa obdobia života; {@code null} = oholená hlava. */
    static @Nullable String style(int look, int age) {
        boolean female = Look.female(look);
        int curls = Look.style(look) == Look.COILS ? 1 : 0, turn = Life.style(look, age), bald = Life.bald(look, age);
        Life.Phase phase = Life.phase(age);
        if (bald > 0) return age >= 30 && Look.trait(look, 47, 4) ? null : bald == 1 ? "ustup" : Look.trait(look, 55, 2) ? "veniec" : "pleska";
        return switch (phase) {
            case TODDLER -> age < 2 ? "chmyri" : pick(look, 80, BABY[curls]);
            case CHILD -> pick(look, 80 + turn, (female ? KID_F : KID_M)[curls]);
            case SENIOR, ELDER -> pick(look, 80 + turn, (female ? OLD_F : OLD_M)[curls]);
            // Mladí majú účesy dospelých, len každý svoj druh.
            default -> pick(look, 80 + turn, (female ? HAIR_F : HAIR_M)[Look.style(look)]);
        };
    }

    /** Fúzy a brada: od osemnástich, plná až neskôr; muž ich počas života mení. */
    static @Nullable String beard(int look, int age) {
        int kind = PersonLooks.beard(look, Life.stage(age));
        if (kind == 0 || age < 18) return null;
        int r = Look.roll(look, 100 + Life.style(look, age), 6);
        if (age < 24) return kind == 1 ? "fuzy" : "strnisko";
        if (kind == 3 && age >= 40 && r < 4) return "brada2";
        return switch ((kind + r) % 6) {
            case 0 -> "strnisko";
            case 1 -> "fuzy";
            case 2 -> "kozia";
            case 3 -> "bokom";
            case 4 -> "brada0";
            default -> "brada1";
        };
    }

    static Dress make(int look, int age, String job) {
        PersonMesh mesh = PersonMesh.get();
        boolean female = Look.female(look), grown = age >= Life.ADULT;
        String name = outfit(look, age, job);
        PersonMesh.Part outfit = mesh.part("odev_" + name);
        int[] tints = new int[PersonMesh.SLOTS];
        // Pleť dvoch ľudí toho istého odtieňa sa ešte trochu líši.
        int tone = Look.tone(look), warm = Look.roll(look, 31, 3) - 1;
        tints[PersonMesh.SKIN] = tint(warm == 0 ? TONES[tone] : mix(TONES[tone], TONES[Math.clamp(tone + warm, 0, 7)], 0.4F));
        int shade = Look.roll(look, 19, 7) - 3, hair = mix(HAIRS[Look.hair(look)], shade < 0 ? 0x1A1210 : 0xF0DCC0, Math.abs(shade) * 0.05F);
        // Vyššie duchovenstvo je hladko oholené, aby brada nesplynula s rúchom.
        String beard = job.equals("bishop") || job.equals("archbishop") || job.equals("cardinal") || job.equals("pope") ? null : beard(look, age);
        // Deti mávajú vlasy o odtieň svetlejšie a stmavnú im.
        if (age < 12) hair = mix(hair, 0xE0B878, 0.18F * (12 - age) / 12);
        if (age >= Life.ADULT && age < 34 && beard == null && Look.trait(look, 32, 9)) hair = DYES[Look.roll(look, 33, DYES.length)];
        hair = mix(hair, 0xE6E2DA, 0.92F * Life.grey(look, age));
        tints[PersonMesh.HAIR] = tint(hair);
        tints[PersonMesh.IRIS] = tint(EYES[Look.eyes(look)]);
        // Tretina odevov ostane v pôvodných farbách, ostatné dostanú iné z tej istej skupiny (tmavé za tmavé), aby kontrast sedel; výstroj bojovníkov sa nefarbí.
        int turn = Life.style(look, age) * 10;
        for (int i = 0; i < 3; i++) {
            int c = i < outfit.colors().length ? outfit.colors()[i] : 0xFFFFFF;
            if (i < outfit.colors().length && !job.equals("gladiator") && !Look.trait(look, 134 + turn, 3) && (i == 0 || Look.trait(look, 135 + turn + i, 2))) {
                int light = ((c >> 16 & 255) * 3 + (c >> 8 & 255) * 6 + (c & 255)) / 10;
                int[] from = light < 62 ? DARK : light > 190 ? LIGHT : RICH;
                c = from[Look.roll(look, 138 + turn + i, from.length)];
            }
            tints[PersonMesh.CLOTH + i] = tint(c);
        }
        List<PersonMesh.Part> face = new ArrayList<>();
        face.add(mesh.part("hlava_lebka"));
        face.add(mesh.part("hlava_oboc" + (female ? 2 : Look.brow(look))));
        if (female) face.add(mesh.part("hlava_riasy"));
        if (female && grown && Look.trait(look, 41, 2)) face.add(mesh.part("hlava_pery" + Look.roll(look, 42, 3)));
        else face.add(mesh.part("hlava_usta" + Look.mouth(look)));
        if (Look.trait(look, 43, female || !grown ? 3 : 8) && tone < 6) face.add(mesh.part("hlava_rumenec"));
        if (Look.freckles(look)) face.add(mesh.part("hlava_pehy"));
        if (Look.patches(look)) face.add(mesh.part("hlava_skvrny"));
        if (grown && Look.scar(look)) face.add(mesh.part("hlava_jazva"));
        int lines = Life.wrinkles(look, age);
        if (lines > 0) face.add(mesh.part(lines == 3 ? "hlava_vrasky" : "hlava_vrasky" + lines));
        if (age >= 58) face.add(mesh.part("hlava_viecka"));
        if (age >= 66 && Look.trait(look, 56, 2)) face.add(mesh.part("hlava_flaky"));
        if (Life.glasses(look, age)) face.add(mesh.part("hlava_okuliare" + Look.roll(look, 44, 2)));
        if (beard != null) face.add(mesh.part("hlava_" + beard));
        String style = style(look, age);
        if (style != null && outfit.covers() && !UNDER.contains(style)) style = female ? "vlny" : "kratke";
        String prop = PROPS.containsKey(name) ? pick(look, 48, PROPS.get(name).split(",", -1)) : "";
        if (Life.cane(look, age)) prop = "palica";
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
