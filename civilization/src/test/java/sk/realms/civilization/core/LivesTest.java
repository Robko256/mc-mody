package sk.realms.civilization.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import sk.realms.economy.mind.Happening;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Rumor;
import sk.realms.economy.people.Look;

/** Zrýchlené životy ľudí bez sveta: niečo sa v nich deje, peniaze nevznikajú a krivda voči hráčovi má svoj koniec. */
class LivesTest {
    private static final UUID TOWN = new UUID(1, 2);
    private static final String PLAYER = new UUID(9, 9).toString();
    private static final long WAGE = 240;

    private final Settlement s = new Settlement(TOWN, "", UUID.fromString(PLAYER), "X", new BlockPos(0, 64, 0), 48, 0);
    private final Map<UUID, Mind> minds = new HashMap<>();
    private final Fate.Book book = new Fate.Book();
    private final List<Citizen> all = new ArrayList<>();
    private final Map<Lives.Act, Integer> acts = new TreeMap<>();

    private void people(Random r, int n) {
        s.budget().open = true;
        for (int i = 0; i < n; i++) {
            boolean female = i % 2 == 0;
            Citizen c = new Citizen(new UUID(r.nextLong(), r.nextLong()), TOWN, "M" + i, "P" + i, female, Look.random(r, female), 20 + r.nextInt(30), 0, Role.SETTLER);
            c.years = 20 + r.nextInt(30);
            c.setHome(new BlockPos(i, 64, 0));
            c.setJob(i % 5 == 0 ? Job.NONE : Job.FARMER);
            c.purse = 200 + r.nextInt(1500);
            all.add(c);
        }
    }

    private Mind mind(UUID id) { return minds.computeIfAbsent(id, k -> new Mind()); }

    private Lives.Day day(long day, Random r) { return new Lives.Day(s, all, this::mind, PLAYER::equals, WAGE, day, r, book); }

    /** Deň osady: životy a pár rozhovorov, ako v hre. */
    private Lives.Day live(long day, Random r) {
        Lives.Day d = day(day, r);
        Lives.run(d);
        for (Lives.Deed x : d.deeds) acts.merge(x.act(), 1, Integer::sum);
        for (int i = 0; i < all.size() / 2; i++) {
            Citizen a = all.get(r.nextInt(all.size())), b = all.get(r.nextInt(all.size()));
            if (a == b) continue;
            Happening h = r.nextInt(3) == 0 ? Happening.QUARREL : Happening.FRIEND;
            mind(a.id()).happen(a.id(), h, b.id().toString(), b.fullName(), day);
            mind(b.id()).happen(b.id(), h, a.id().toString(), a.fullName(), day);
            Rumor.tell(mind(a.id()), a.id(), a.fullName(), mind(b.id()), b.id(), day, r);
        }
        return d;
    }

    @Test
    void peopleLiveWithoutThePlayer() {
        Random r = new Random(5);
        people(r, 40);
        long money = all.stream().mapToLong(c -> c.purse).sum();
        Map<String, Integer> steps = new TreeMap<>();
        for (long day = 1; day <= 120; day++) {
            live(day, r);
            assertEquals(money, all.stream().mapToLong(c -> c.purse).sum(), "Peniaze vznikli alebo zmizli");
            for (Citizen c : all) assertTrue(c.purse >= 0, "Záporné vrecko");
            for (Fate f : book.fates.values()) for (Fate.Step x : f.steps) if (x.day == day) steps.merge(x.key, 1, Integer::sum);
        }
        System.out.println("LIVES " + steps + " " + acts);
        for (String k : List.of("friend", "loan", "paid", "dream.love", "dream.friends", "left", "returned", "dream.peace")) assertTrue(steps.getOrDefault(k, 0) > 0, "Za 120 dní sa nestalo: " + k + " " + steps);
        assertTrue(all.stream().filter(c -> c.away).count() <= 4, "Priveľa ľudí je preč");
        assertTrue(book.fates.values().stream().noneMatch(f -> f.arc != null), "Bez hráča sa za ním nikto nevracia");
        for (Citizen c : all) if (c.partner != null) assertEquals(c.id(), all.stream().filter(o -> o.id().equals(c.partner)).findFirst().orElseThrow().partner, "Pár nie je obojstranný");
    }

    /** Vyhodený človek padne, odíde, vráti sa zmenený a udiera, kým sa to nevyrieši. */
    @Test
    void grudgeComesBack() {
        Random r = new Random(3);
        people(r, 12);
        Citizen c = all.get(3);
        mind(c.id()).happen(c.id(), Happening.HUMILIATED, PLAYER, "Hráč", 1);
        mind(c.id()).happen(c.id(), Happening.SACKED, PLAYER, "Hráč", 1);
        boolean away = false, back = false, strike = false;
        for (long day = 1; day < 40 && !strike; day++) {
            Lives.Day d = day(day, r);
            Lives.run(d);
            Fate f = book.of(c.id());
            away |= c.away;
            back |= f.arc != null && f.arc.stage == 2;
            strike = d.deeds.stream().anyMatch(x -> x.act() == Lives.Act.STRIKE && x.who() == c);
        }
        assertTrue(away && back && strike, "preč " + away + ", späť " + back + ", úder " + strike);
        Fate f = book.of(c.id());
        assertTrue(f.arc.foe && !f.garb.isEmpty());
        // Vymazaná spomienka: človek nevie, prečo sa hneval, a príbeh skončí.
        mind(c.id()).memories.clear();
        Lives.run(day(41, r));
        assertFalse(f.arc.live());
        assertEquals("", f.garb);
    }

    @Test
    void childInheritsGrudgeAndGratitude() {
        Random r = new Random(4);
        people(r, 6);
        Citizen dead = all.get(0), kid = all.get(1);
        kid.parents.add(dead.id());
        mind(dead.id()).happen(dead.id(), Happening.HUMILIATED, PLAYER, "Hráč", 1);
        mind(dead.id()).happen(dead.id(), Happening.BLACKMAILED, PLAYER, "Hráč", 1);
        List<Citizen> heirs = Lives.inherit(day(2, r), dead, mind(dead.id()));
        assertEquals(List.of(kid), heirs);
        assertTrue(mind(kid.id()).tie(PLAYER).trust < 0);
        assertEquals("heir_grudge", book.of(kid.id()).steps.getFirst().key);
        // Bez hráča by to bola len rodinná vec: cudzí hnev sa nededí.
        assertTrue(Lives.inherit(new Lives.Day(s, all, this::mind, id -> false, WAGE, 2, r, book), dead, mind(dead.id())).isEmpty());
    }

    /** Naraz sa za hráčom vracia najviac päť ľudí, nech ublížil komukoľvek. */
    @Test
    void onlyFiveReturnAtOnce() {
        Random r = new Random(8);
        people(r, 40);
        for (Citizen c : all) {
            mind(c.id()).happen(c.id(), Happening.HUMILIATED, PLAYER, "Hráč", 1);
            mind(c.id()).happen(c.id(), Happening.SACKED, PLAYER, "Hráč", 1);
        }
        for (long day = 1; day < 30; day++) {
            Lives.run(day(day, r));
            assertTrue(book.fates.values().stream().filter(f -> f.arc != null && f.arc.live()).count() <= Lives.ARCS);
        }
    }

    @Test
    void rumorsGrowAndHurt() {
        Random r = new Random(1);
        people(r, 30);
        mind(all.get(0).id()).learn(Rumor.Topic.THEFT, PLAYER, "Hráč", 1);
        TreeSet<Integer> stages = new TreeSet<>();
        for (int i = 0; i < 400; i++) {
            Citizen a = all.get(r.nextInt(30)), b = all.get(r.nextInt(30));
            if (a == b) continue;
            Rumor x = Rumor.tell(mind(a.id()), a.id(), a.fullName(), mind(b.id()), b.id(), 2, r);
            if (x != null) stages.add(x.stage);
        }
        assertTrue(stages.contains(3), "Klebeta nenarástla: " + stages);
        long know = all.stream().filter(c -> Rumor.best(mind(c.id()).heard, PLAYER, "", 2) != null).count();
        assertTrue(know > 20, "Vie to len " + know);
        assertTrue(all.stream().mapToInt(c -> mind(c.id()).tie(PLAYER).trust).average().orElse(0) < -8);
    }

    /** Každá veta, ktorú môže človek povedať alebo hráč čítať, má preklad v oboch jazykoch. */
    @Test
    void textsExist() throws IOException {
        List<String> keys = new ArrayList<>();
        sk.realms.civilization.world.Chatter.COUNT.forEach((k, n) -> {
            for (int i = 0; i < n; i++) keys.add("realms_civilization.speak." + k + "." + i);
        });
        for (Fate.Goal g : Fate.Goal.values()) {
            keys.add(g.key());
            keys.add("realms_civilization.life.step.dream." + g.name().toLowerCase(java.util.Locale.ROOT));
        }
        for (Fate.Path p : Fate.Path.values()) {
            keys.add("realms_civilization.life.step.path." + p.key());
            keys.add("realms_civilization.lives.back." + p.key());
            if (p != Fate.Path.PATRON) keys.add("realms_civilization.lives.hint." + p.key());
        }
        for (Fate.Hidden x : Fate.Hidden.values()) if (x != Fate.Hidden.NONE && x != Fate.Hidden.ACOLYTE) {
            keys.add("realms_civilization.lives.seen." + x.key());
            keys.add("realms_civilization.lives.secret." + x.key());
        }
        for (String c : List.of("settle", "work", "refuse", "mock", "accept", "decline", "report", "tell", "silent", "blackmail", "praise", "initiate", "scare", "support", "leave", "big", "small", "pass")) {
            keys.add("realms_civilization.lives.choice." + c);
            keys.add("realms_civilization.lives.choice." + c + ".text");
        }
        for (String c : List.of("settled", "hired", "stubborn", "refused", "mocked", "gift", "declined", "warn", "reported", "silent", "praised", "initiated", "unwilling", "scared", "defiant", "supported", "unaware", "bold", "blackmailed", "helped", "small", "passed")) keys.add("realms_civilization.lives.say." + c);
        for (String c : List.of("return", "friend", "secret", "seeker", "need")) keys.addAll(List.of("realms_civilization.lives." + c, "realms_civilization.lives." + c + ".hello"));
        for (String c : List.of("friend", "paid", "default", "unpaid", "loan", "gaveup", "refused_peace", "stole", "late", "refused", "split", "left", "returned", "let_go", "settled", "thanked", "tired", "fall", "vow", "grateful",
                "heir_grudge", "heir_thanks", "company", "seat", "seek", "revealed", "initiated", "scared", "mocked", "exposed", "helped")) keys.add("realms_civilization.life.step." + c);
        keys.add("realms_civilization.lives.secret.seeker.elite");
        for (String c : List.of("alone", "brave", "timid")) keys.add("realms_civilization.lives.hint.seeker." + c);
        for (LifeEvent.Kind k : LifeEvent.Kind.values()) keys.add(k.translationKey());
        for (String lang : List.of("sk_sk", "en_us")) {
            JsonObject o = JsonParser.parseString(Files.readString(Path.of(System.getProperty("realms.projectDir", "."), "src/main/resources/assets/realms_civilization/lang/" + lang + ".json"))).getAsJsonObject();
            for (String k : keys) assertNotNull(o.get(k), lang + " chýba " + k);
        }
    }
}
