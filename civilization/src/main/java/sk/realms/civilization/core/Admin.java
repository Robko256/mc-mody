package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;

/** Správa mesta (C7): správcovia, ich návrhy a denník, hradby a bilancia stráží. */
public final class Admin {
    public static final int LOG = 60, MAX_PROPOSALS = 6, MAX_LIMIT = 1_000_000;

    /** Úrad, ktorý môže viesť správca. */
    public enum Office {
        CITY, STORE, BUILD;

        public String translationKey() { return "realms_civilization.office." + name().toLowerCase(Locale.ROOT); }
    }

    /** Koľko voľnosti má správca. */
    public enum Freedom {
        ADVISES, BUDGET, ACTS;

        public String translationKey() { return "realms_civilization.freedom." + name().toLowerCase(Locale.ROOT); }

        public static Freedom of(String name) {
            for (Freedom f : values()) if (f.name().equals(name)) return f;
            return null;
        }
    }

    /** Čo správca navrhol alebo urobil. Význam {@code what} a {@code amount} závisí od úkonu. */
    public enum Act {
        /** Príchod ľudí; {@code amount} = poradie {@code MigrationMode}. */ MIGRATION,
        /** Mzdy na {@code amount} %. */ WAGE,
        /** Územie na polomer {@code amount}. */ EXPAND,
        /** Usadí hosťa {@code what} = „id|meno“. */ GUEST,
        /** Tržnica nakúpi tovar {@code what} do zásoby {@code amount}. */ BUY,
        /** Tržnica predá prebytok {@code what}, ostane {@code amount}. */ SELL,
        /** Postaví budovu podľa plánu {@code what}. */ BUILD;

        public String translationKey() { return "realms_civilization.act." + name().toLowerCase(Locale.ROOT); }
    }

    /** Správca úradu; {@code limit} = koľko eur smie denne minúť pri voľnosti {@code BUDGET}. */
    public record Steward(UUID who, Freedom freedom, int limit) {
        static final Codec<Steward> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("who").forGetter(Steward::who),
                Codec.STRING.xmap(Freedom::valueOf, Freedom::name).fieldOf("freedom").forGetter(Steward::freedom),
                Codec.INT.fieldOf("limit").forGetter(Steward::limit)).apply(i, Steward::new));
    }

    /** Návrh čakajúci na hráča; {@code cost} sú eurá, {@code at} a {@code facing} len pri stavbe. */
    public record Proposal(UUID id, Office office, Act act, String what, int amount, long cost, Optional<BlockPos> at, int facing) {
        static final Codec<Proposal> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Proposal::id),
                Codec.STRING.xmap(Office::valueOf, Office::name).fieldOf("office").forGetter(Proposal::office),
                Codec.STRING.xmap(Act::valueOf, Act::name).fieldOf("act").forGetter(Proposal::act),
                Codec.STRING.fieldOf("what").forGetter(Proposal::what),
                Codec.INT.fieldOf("amount").forGetter(Proposal::amount),
                Codec.LONG.fieldOf("cost").forGetter(Proposal::cost),
                BlockPos.CODEC.optionalFieldOf("at").forGetter(Proposal::at),
                Codec.INT.optionalFieldOf("facing", 0).forGetter(Proposal::facing)).apply(i, Proposal::new));

        public static Proposal of(Office office, Act act, String what, int amount, long cost) {
            return new Proposal(UUID.randomUUID(), office, act, what, amount, cost, Optional.empty(), 0);
        }

        /** Ten istý zámer (bez ohľadu na cenu a presné miesto)? */
        public boolean same(Proposal o) { return act == o.act && what.equals(o.what); }
    }

    /** Zápis v denníku; {@code asked} = rozhodol hráč, inak správca sám. */
    public record Entry(long day, Office office, Act act, String what, int amount, long cost, boolean asked) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("day").forGetter(Entry::day),
                Codec.STRING.xmap(Office::valueOf, Office::name).fieldOf("office").forGetter(Entry::office),
                Codec.STRING.xmap(Act::valueOf, Act::name).fieldOf("act").forGetter(Entry::act),
                Codec.STRING.fieldOf("what").forGetter(Entry::what),
                Codec.INT.fieldOf("amount").forGetter(Entry::amount),
                Codec.LONG.fieldOf("cost").forGetter(Entry::cost),
                Codec.BOOL.fieldOf("asked").forGetter(Entry::asked)).apply(i, Entry::new));
    }

    public static final Codec<Admin> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING.xmap(Office::valueOf, Office::name), Steward.CODEC).optionalFieldOf("stewards", Map.of()).forGetter(a -> a.stewards),
            Proposal.CODEC.listOf().optionalFieldOf("proposals", List.of()).forGetter(a -> a.proposals),
            Entry.CODEC.listOf().optionalFieldOf("log", List.of()).forGetter(a -> a.log),
            Wall.CODEC.optionalFieldOf("wall").forGetter(a -> Optional.ofNullable(a.wall)),
            Codec.INT.optionalFieldOf("repelled", 0).forGetter(a -> a.repelled),
            Codec.STRING.xmap(Law::valueOf, Law::name).optionalFieldOf("house_law", Law.ALLOWED).forGetter(a -> a.houses),
            House.Letter.CODEC.optionalFieldOf("letter").forGetter(a -> Optional.ofNullable(a.letter)),
            Codec.STRING.xmap(Law::valueOf, Law::name).optionalFieldOf("alcohol_law", Law.ALLOWED).forGetter(a -> a.alcohol),
            Codec.STRING.xmap(Law::valueOf, Law::name).optionalFieldOf("substance_law", Law.BANNED).forGetter(a -> a.substances),
            Ring.CODEC.optionalFieldOf("ring").forGetter(a -> Optional.ofNullable(a.ring))
    ).apply(i, (stewards, proposals, log, wall, repelled, houses, letter, alcohol, substances, ring) -> {
        Admin a = new Admin();
        a.stewards.putAll(stewards);
        a.proposals.addAll(proposals);
        a.log.addAll(log);
        a.wall = wall.orElse(null);
        a.repelled = repelled;
        a.houses = houses;
        a.letter = letter.orElse(null);
        a.alcohol = alcohol;
        a.substances = substances;
        a.ring = ring.orElse(null);
        return a;
    }));

    public final Map<Office, Steward> stewards = new EnumMap<>(Office.class);
    public final List<Proposal> proposals = new ArrayList<>();
    public final List<Entry> log = new ArrayList<>();
    public Wall wall;
    /** Koľko nestvôr stráže zabili. */
    public int repelled;
    /** Zákon osady o nevestincoch; prepína ho hráč v radnici, kým zákony nerobí Governance. */
    public Law houses = Law.ALLOWED;
    public Law alcohol = Law.ALLOWED, substances = Law.BANNED;
    /** Podsvetie osady; vznikne, keď ho prvýkrát treba. */
    private Ring ring;
    public Ring ring() { return ring == null ? ring = new Ring() : ring; }
    /** Niekto vydiera majiteľa osady. */
    public House.Letter letter;

    public enum Law {
        ALLOWED, TAXED, BANNED;

        /** Daň z tržby, ktorú dom prizná. */
        public static final int TAX = 20;

        public String translationKey() { return "realms_civilization.law." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    public void write(Entry e) {
        log.add(e);
        while (log.size() > LOG) log.removeFirst();
    }

    public Office officeOf(UUID citizen) {
        for (var e : stewards.entrySet()) if (e.getValue().who.equals(citizen)) return e.getKey();
        return null;
    }
}
