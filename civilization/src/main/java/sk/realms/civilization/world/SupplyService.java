package sk.realms.civilization.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import net.minecraft.world.item.ItemStackTemplate;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Shipment;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Stock;
import sk.realms.civilization.core.Workplace;

/**
 * Doprava osady. Hotový tovar čaká na pracovisku a kuriéri skladu ho odvážajú; pravdou je zásielka s časom príchodu,
 * postava ju len predvádza. Bez kuriérov (alebo keď nestíhajú) si tovar odnesú sami pracovníci, výroba teda nikdy nestojí.
 */
public final class SupplyService {
    /** Koľko kusov sa na pracovisku nahromadí, kým ich začnú nosiť pracovníci. */
    public static final int PILE = 256;
    /** Rýchlosť kuriéra v stotinách bloku za sekundu mimo cesty a po ceste. */
    private static final int WALK = 250, ROAD = 325;

    private SupplyService() {
    }

    public static int load(Citizen c) { return 32 + c.skill(sk.realms.civilization.core.Job.COURIER) * 32 / 100; }

    private static boolean makes(Site x) { return x.kind() != Blueprint.Kind.WAREHOUSE && x.kind() != Blueprint.Kind.TAVERN && x.kind() != Blueprint.Kind.MARKET && x.kind().care() == 0; }

    /** Koľko kuriérov má na jeden sklad zmysel. */
    static int useful(List<Site> places) {
        int makers = 0, stores = 0;
        for (Site x : places) {
            if (makes(x)) makers++;
            if (x.kind() == Blueprint.Kind.WAREHOUSE) stores++;
        }
        return stores == 0 ? 0 : (makers + 3 * stores - 1) / (3 * stores);
    }

    /** Pridá tovar na kopu pracoviska; {@code false} = kopa je plná. */
    static boolean pack(Workplace w, ItemStackTemplate item, int n, Stock.Reason reason) {
        if (w.waiting() + n > PILE) return false;
        for (int i = 0; i < w.outbox.size(); i++) {
            Workplace.Parcel p = w.outbox.get(i);
            if (p.reason() != reason || !p.item().equals(item)) continue;
            w.outbox.set(i, new Workplace.Parcel(item, p.count() + n, reason));
            return true;
        }
        w.outbox.add(new Workplace.Parcel(item, n, reason));
        return true;
    }

    /** Všetko z kopy aj z ciest skladu ide hneď do zásob (zbúraná budova, osada bez kuriérov). */
    public static void release(Settlement s, Site x, long day) {
        Workplace w = x.workplace();
        for (Workplace.Parcel p : w.outbox) s.stock().add(p.item(), p.count(), p.reason(), day);
        for (Shipment p : w.shipments) s.stock().add(p.item(), p.count(), p.reason(), day);
        w.outbox.clear();
        w.shipments.clear();
    }

    static void second(Settlement s, List<Site> all, List<Site> places, boolean open, long day, long time) {
        List<Site> stores = places.stream().filter(x -> x.kind() == Blueprint.Kind.WAREHOUSE).toList();
        s.couriers = stores.stream().anyMatch(x -> x.workplace().staff.stream().anyMatch(c -> c.sick == 0));
        s.way.clear();
        s.trips.clear();
        if (!s.couriers) {
            for (Site x : all) if (x.kind() != null && (!x.workplace().outbox.isEmpty() || !x.workplace().shipments.isEmpty())) release(s, x, day);
            return;
        }
        // Zatvorené alebo búrané pracovisko: tovar, ktorý na ňom ostal, ide hneď do zásob.
        for (Site x : all) if (!places.contains(x) && (!x.workplace().outbox.isEmpty() || !x.workplace().shipments.isEmpty())) release(s, x, day);
        for (Site store : stores) deliver(s, store.workplace(), day, time);
        if (open) for (Site store : stores) send(s, store, places, time);
        for (Site store : stores) for (Shipment p : store.workplace().shipments) {
            boolean loaded = p.loaded(time);
            Site from = null;
            for (Site x : places) if (x.id().equals(p.from())) from = x;
            s.trips.put(p.courier(), new Settlement.Trip(loaded || from == null ? store.desk() : from.desk(), loaded ? p.item() : null));
        }
        for (Site x : places) {
            for (Workplace.Parcel p : x.workplace().outbox) s.way.merge(p.item().create().getItem(), (long) p.count(), Long::sum);
            for (Shipment p : x.workplace().shipments) s.way.merge(p.item().create().getItem(), (long) p.count(), Long::sum);
        }
    }

    private static void deliver(Settlement s, Workplace w, long day, long time) {
        for (Iterator<Shipment> i = w.shipments.iterator(); i.hasNext(); ) {
            Shipment p = i.next();
            if (p.arrive() > time) continue;
            s.stock().add(p.item(), p.count(), p.reason(), day);
            w.today += p.count();
            i.remove();
        }
    }

    /** Voľný kuriér ide po najdôležitejší a potom najväčší náklad. */
    private static void send(Settlement s, Site store, List<Site> places, long time) {
        Workplace w = store.workplace();
        for (Citizen c : w.staff) {
            if (c.sick > 0 || w.shipments.stream().anyMatch(p -> p.courier().equals(c.id()))) continue;
            List<Site> full = new ArrayList<>(places.stream().filter(x -> !x.workplace().outbox.isEmpty()).toList());
            if (full.isEmpty()) return;
            full.sort(Comparator.<Site, sk.realms.civilization.core.Priority>comparing(x -> x.workplace().priority).thenComparing(x -> -x.workplace().waiting()));
            Site from = full.getFirst();
            List<Workplace.Parcel> pile = from.workplace().outbox;
            int best = 0;
            for (int i = 1; i < pile.size(); i++) if (pile.get(i).count() > pile.get(best).count()) best = i;
            Workplace.Parcel p = pile.get(best);
            int n = Math.min(p.count(), load(c));
            if (n == p.count()) pile.remove(best);
            else pile.set(best, new Workplace.Parcel(p.item(), p.count() - n, p.reason()));
            w.shipments.add(new Shipment(c.id(), from.id(), p.item(), n, p.reason(), time, time + travel(s, store, from)));
            c.worked = true;
        }
    }

    /** Cesta tam a späť v tickoch; po ceste osady je o tretinu rýchlejšia. */
    static long travel(Settlement s, Site store, Site from) {
        double d = Math.sqrt(store.desk().distSqr(from.desk()));
        boolean road = s.roads().stream().anyMatch(r -> r.site.equals(from.id()));
        return Math.max(120, (long) (2 * d * 100 / (road ? ROAD : WALK) * 20));
    }
}
