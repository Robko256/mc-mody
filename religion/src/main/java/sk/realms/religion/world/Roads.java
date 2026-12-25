package sk.realms.religion.world;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.api.EliteApi;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.CultData;
import sk.realms.religion.core.God;

/** Práca Dimenzionistovho kultu: strážcovia držia jeho sieť brán, pútnici mapujú ľudí a kult vie postaviť medzi dvoch vzdialenosť. */
public final class Roads {
    /** Koľko tajomstiev prinesie jeden pútnik, o koľko % sa ochladia rozdelení a o koľko ich okolie. */
    static final int MAPPED = 5, APART = 45, CHILL = 12;

    private Roads() {
    }

    /** Povie Dimenzionistovej sieti, koľko strážcov brán žije. */
    static void count(MinecraftServer server) { EliteApi.guards(server, CultData.get(server).cult(God.DIMENSIONIST.seat).pledged.size()); }

    /** Pútnik zmapuje ľudí, s ktorými žije: do archívu pribudnú tí s najhlbším zážitkom, ktorých archív ešte nepozná. Vráti ich počet. */
    static int map(MinecraftServer server, Cult c, UUID person) {
        Folk.Person p = Folk.find(server, person);
        if (p == null) return 0;
        List<Folk.Person> found = CultService.around(server, p, CultService.CROWD).stream().filter(o -> !c.knows(o.id().toString()))
                .sorted(Comparator.comparingInt((Folk.Person o) -> -depth(server, o)).thenComparing(Folk.Person::id)).limit(MAPPED).toList();
        for (Folk.Person o : found) c.learn(o.id().toString());
        return found.size();
    }

    private static int depth(MinecraftServer server, Folk.Person p) { return Minds.of(server, p.id()).memories.stream().mapToInt(m -> Math.abs(m.weight)).max().orElse(0); }

    /**
     * Kult postaví medzi človeka a toho, komu najviac verí, vzdialenosť: prestanú si veriť. S Kartografom ochladne voči nemu aj
     * jeho okolie. Pocity nevkladá, tie patria zakladateľovi. Vráti koniec kľúča správy.
     */
    static String part(MinecraftServer server, Cult c, Folk.Person p, List<String> args) {
        long day = Minds.day(server);
        for (Folk.Person o : CultService.around(server, p, c.wide())) Minds.edit(server, o.id()).bond(p.id().toString(), p.name(), -CHILL, -CHILL, day);
        Folk.Person friend = People.friend(server, p);
        if (friend == null) return "part.alone";
        args.add(friend.name());
        Mind a = Minds.edit(server, p.id()), b = Minds.edit(server, friend.id());
        a.bond(friend.id().toString(), friend.name(), -APART, -APART, day);
        b.bond(p.id().toString(), p.name(), -APART, -APART, day);
        c.reap(1);
        return "part";
    }

    /** Bránou prešiel cudzí: strážca to povie, každého najviac raz za deň pri jednej bráne. */
    static void crossed(MinecraftServer server, String who, String gate) {
        Cult c = CultData.get(server).cult(God.DIMENSIONIST.seat);
        if (c.pledged.isEmpty()) return;
        long day = Minds.day(server);
        if (c.reports.stream().anyMatch(r -> r.day == day && r.key.equals("crossed") && r.args.equals(List.of(who, gate)))) return;
        c.report(day, "crossed", who, gate);
        CultData.get(server).setDirty();
    }
}
