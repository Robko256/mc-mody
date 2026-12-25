package sk.realms.religion.world;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.api.EliteApi;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.CultData;
import sk.realms.religion.core.God;

/** Práca Prízrakovho kultu: herci mu požičajú tvár, kryjú ho, keď mu ju niekto strhne, čistia povesť jeho postáv a robia škandály. */
public final class Stage {
    /** Koľko ľudí škandál zasiahne bez Režiséra, o koľko % cieľu prestanú veriť a o koľko viac uveria očistenej postave. */
    static final int AUDIENCE = 6, SHAME = 35, CLEAN = 5;

    private Stage() {
    }

    /** Povie Prízrakovi, koľko hercov ho kryje; vráti, o koľko sekúnd si po strhnutí nasadí ďalšiu tvár. */
    static int count(MinecraftServer server) { return EliteApi.actors(server, CultData.get(server).cult(God.PHANTOM.seat).pledged.size()); }

    /**
     * Herec hrá medzi ľuďmi, s ktorými žije: čo zlé si pamätajú o vymyslených postavách Prízraka, zabudnú, a k ich menám majú
     * bližšie. Skutočných ľudí, ktorých tvár ukradol, sa to netýka. Vráti počet divákov.
     */
    static int play(MinecraftServer server, UUID person) {
        Folk.Person p = Folk.find(server, person);
        if (p == null) return 0;
        long day = Minds.day(server);
        List<Folk.Person> crowd = CultService.around(server, p, CultService.CROWD);
        Map<String, String> roles = EliteApi.roles(server);
        for (Folk.Person o : crowd) {
            Mind m = Minds.edit(server, o.id());
            m.memories.removeIf(x -> x.weight < 0 && roles.containsKey(x.about));
            roles.forEach((id, name) -> m.bond(id, Folk.name(name).getString(), Math.max(0, -m.tie(id).trust) + CLEAN, Math.max(0, -m.tie(id).affection) + CLEAN, day));
        }
        return crowd.size();
    }

    /**
     * Škandál: ľudia okolo cieľa mu prestanú veriť a vina, ktorú dávali postavám Prízraka, padne naňho. Pocity nevkladá, tie
     * patria zakladateľovi. Vráti koniec kľúča správy.
     */
    static String scandal(MinecraftServer server, Cult c, Folk.Person p, List<String> args) {
        long day = Minds.day(server);
        List<Folk.Person> crowd = CultService.around(server, p, AUDIENCE + c.wide());
        if (crowd.isEmpty()) return "scandal.alone";
        Map<String, String> roles = EliteApi.roles(server);
        for (Folk.Person o : crowd) {
            Mind m = Minds.edit(server, o.id());
            int blame = 0;
            for (Map.Entry<String, String> r : roles.entrySet()) {
                int t = m.tie(r.getKey()).trust;
                if (t >= 0) continue;
                blame -= t;
                m.bond(r.getKey(), Folk.name(r.getValue()).getString(), -t, 0, day);
            }
            m.bond(p.id().toString(), p.name(), -SHAME - blame, -SHAME / 2, day);
        }
        args.add(Integer.toString(crowd.size()));
        c.reap(1);
        return "scandal";
    }

    /** Prízrakovi niekto strhol tvár: herci rozptýlia svedkov a odkážu mu, kedy môže vyjsť s ďalšou. */
    static void torn(MinecraftServer server, String face) {
        Cult c = CultData.get(server).cult(God.PHANTOM.seat);
        if (c.pledged.isEmpty()) return;
        c.report(Minds.day(server), "torn", face, Integer.toString(count(server)));
        CultData.get(server).setDirty();
    }
}
