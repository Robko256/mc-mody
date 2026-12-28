package sk.realms.civilization.world;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Fate;
import sk.realms.civilization.core.Job;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Rumor;
import sk.realms.economy.mind.Say;

/** Čo ľudia osady hovoria: klebeta, vlastný cieľ, starosť, práca alebo počasie. Texty {@code realms_civilization.speak.*}. */
public final class Chatter {
    /** Koľko podôb má ktorá veta; rovnaký počet musí byť v prekladoch (kontroluje test). */
    public static final Map<String, Integer> COUNT = new HashMap<>();

    static {
        for (Fate.Goal g : Fate.Goal.values()) COUNT.put("goal." + low(g), 6);
        for (Job j : Job.values()) if (j != Job.NONE && j != Job.HOST) COUNT.put("job." + j.key(), 4);
        for (Fate.Path p : Fate.Path.values()) COUNT.put("meet." + p.key(), 4);
        for (Fate.Hidden x : Fate.Hidden.values()) if (x != Fate.Hidden.NONE && x != Fate.Hidden.ACOLYTE) COUNT.put("caught." + x.key(), 3);
        COUNT.putAll(Map.of("jobless", 6, "hungry", 5, "homeless", 5, "poor", 6, "debt", 5, "grief", 5, "friend", 6, "evening", 8, "rain", 5, "noon", 8));
        COUNT.putAll(Map.of("fall", 5, "listen", 8, "mate", 3, "elder", 6));
    }

    private Chatter() {
    }

    private static String low(Enum<?> e) { return e.name().toLowerCase(java.util.Locale.ROOT); }

    public static String one(String base, long salt) { return "realms_civilization.speak." + base + "." + Say.pick(COUNT.get(base), salt); }

    /** Veta pre toho, kto stojí pri ňom; {@code not} = ID poslucháča (o ňom samom sa pred ním nehovorí). */
    public static String line(MinecraftServer server, Citizen c, @Nullable Fate f, String not, Random r) {
        long day = Minds.day(server), salt = r.nextLong();
        if (r.nextInt(100) < 38) {
            Rumor x = Rumor.best(Minds.of(server, c.id()).heard, null, not, day);
            if (x != null) return x.text();
        }
        if (f != null && f.arc != null && f.arc.stage == 0 && f.arc.foe) return one("fall", salt) + "|" + f.arc.who;
        if (r.nextInt(100) < 55) {
            String worry = worry(server, c, f, salt);
            if (worry != null) return worry;
        }
        if (f != null && f.goal != null && r.nextInt(100) < 45) return one("goal." + low(f.goal), salt) + (f.name.isEmpty() ? "" : "|" + f.name);
        int clock = WorkService.clock(server.overworld());
        int k = r.nextInt(100);
        if (server.overworld().isRaining() && k < 30) return one("rain", salt);
        if (c.elder() && k < 60) return one("elder", salt);
        if (k < 55 && COUNT.containsKey("job." + c.job().key())) return one("job." + c.job().key(), salt);
        return one(clock >= WorkService.EVENING ? "evening" : k < 75 ? "noon" : "listen", salt);
    }

    private static @Nullable String worry(MinecraftServer server, Citizen c, @Nullable Fate f, long salt) {
        if (c.grief > 0) return one("grief", salt);
        if (c.hungry()) return one("hungry", salt);
        if (c.home() == null) return one("homeless", salt);
        if (f != null && f.debt != null) return one("debt", salt) + "|" + f.debt.who;
        if (c.job() == Job.NONE && !c.elder()) return one("jobless", salt);
        return c.poor ? one("poor", salt) : null;
    }
}
