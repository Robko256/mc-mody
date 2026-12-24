package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Locale;
import java.util.UUID;

/**
 * Tajomstvo z nevestinca. Vzniká výlučne z faktu, ktorý v hre naozaj platí ({@link Fact}); dom ho len začuje.
 * O koľko je pravdivé, hra nehovorí: ukáže stupeň a zdroj.
 */
public final class Secret {
    /** Čo sa dá o niekom vedieť. Všetko sú herné fakty, nikdy nie čet ani inventár hráča. */
    public enum Kind {
        /** Nesplácaný dlh. */ DEBT,
        /** Skrášlené knihy firmy. */ BOOKS,
        /** Úplatok. */ BRIBE,
        /** Firma je pred krachom. */ RUIN,
        /** Dohoda z pivnice. */ DEAL,
        /** Zatajená tržba domu. */ TILL,
        /** Ľudia držaní pre dlh. */ BONDS;

        public String translationKey() { return "realms_civilization.secret." + name().toLowerCase(Locale.ROOT); }
    }

    public enum Stage {
        RUMOUR(15), CHECKED(50), PROOF(100);

        /** Koľko percent plnej ceny za také tajomstvo niekto dá. */
        public final int worth;

        Stage(int worth) { this.worth = worth; }

        public String translationKey() { return "realms_civilization.secret.stage." + name().toLowerCase(Locale.ROOT); }
        public Stage up() { return values()[Math.min(ordinal() + 1, 2)]; }
    }

    /** Skutočnosť z hry: o kom (účet v knihe, prázdny = nemá z čoho platiť), čo a o akú sumu ide. {@code key} je jedinečný. */
    public record Fact(String key, Kind kind, String account, String name, long amount) {
        static final Codec<Fact> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("key").forGetter(Fact::key),
                Codec.STRING.xmap(Kind::valueOf, Kind::name).fieldOf("kind").forGetter(Fact::kind),
                Codec.STRING.fieldOf("account").forGetter(Fact::account),
                Codec.STRING.fieldOf("name").forGetter(Fact::name),
                Codec.LONG.fieldOf("amount").forGetter(Fact::amount)).apply(i, Fact::new));
    }

    public static final Codec<Secret> CODEC = RecordCodecBuilder.create(i -> i.group(
            net.minecraft.core.UUIDUtil.CODEC.fieldOf("id").forGetter(s -> s.id),
            Fact.CODEC.fieldOf("fact").forGetter(s -> s.fact),
            Codec.STRING.xmap(Stage::valueOf, Stage::name).fieldOf("stage").forGetter(s -> s.stage),
            Codec.STRING.fieldOf("source").forGetter(s -> s.source),
            Codec.LONG.fieldOf("day").forGetter(s -> s.day),
            Codec.INT.optionalFieldOf("knowers", 1).forGetter(s -> s.knowers),
            Codec.INT.optionalFieldOf("demands", 0).forGetter(s -> s.demands)).apply(i, Secret::new));

    /** Po toľkých dňoch už tajomstvo nikoho nezaujíma. */
    public static final int LIFE = 40;

    public final UUID id;
    public final Fact fact;
    public Stage stage;
    /** Kto to povedal (meno hosťa alebo miesto). */
    public String source;
    public final long day;
    /** Koľko strán to vie; s každou ďalšou cena klesá. */
    public int knowers;
    /** Koľkokrát už obeť dostala žiadosť. */
    public int demands;

    public Secret(UUID id, Fact fact, Stage stage, String source, long day, int knowers, int demands) {
        this.id = id;
        this.fact = fact;
        this.stage = stage;
        this.source = source;
        this.day = day;
        this.knowers = knowers;
        this.demands = demands;
    }

    /** Plná cena: desatina sumy, o ktorú ide, najmenej dve a najviac štyridsať denných miezd mesta. */
    public static long full(Fact f, long wage) { return Math.clamp(f.amount / 10, wage * 2, wage * 40); }

    /** Čo dnes dá kupec: podľa stupňa, veku a toho, koľko strán to už vie. */
    public long price(long wage, long today) {
        long left = Math.max(0, LIFE - (today - day));
        return full(fact, wage) * stage.worth / 100 * left / LIFE / Math.max(1, knowers);
    }
}
