package sk.realms.civilization.client;

import net.minecraft.resources.Identifier;
import sk.realms.civilization.core.Job;
import sk.realms.economy.client.people.Outfit;
import sk.realms.economy.client.people.Outfits;
import sk.realms.economy.client.people.PersonLooks;
import sk.realms.economy.people.Look;

/** Odev obyvateľa podľa práce; postavu a textúru skladá spoločný kód ľudí REALMS v Economy ({@link PersonLooks}). */
final class CitizenLooks {
    private static final Outfit EVENING = new Outfit("", Outfit.BARE, false, -1, false, false);

    private CitizenLooks() {
    }

    /** {@code evening}: 0 cez deň, 1 večer v paláci (bez pracovného odevu a s rekvizitami), 2 navyše tanečný odev. */
    static Outfit outfit(int look, Job job, int evening) {
        if (job == Job.HOST) return Outfit.of((evening == 2 ? "dancer_" : "host_") + (Look.female(look) ? "f" : "m"), Outfit.BARE);
        return evening > 0 ? EVENING : Outfits.of(job.key());
    }

    static Identifier texture(int look, Job job, int stage, int evening) {
        return PersonLooks.texture(look, stage, outfit(look, job, evening), evening > 0);
    }
}
