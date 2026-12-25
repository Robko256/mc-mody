package sk.realms.civilization.client;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.resources.Identifier;
import sk.realms.civilization.core.Job;
import sk.realms.economy.client.people.Outfit;
import sk.realms.economy.client.people.PersonLooks;
import sk.realms.economy.people.Look;

/** Odev obyvateľa podľa práce; postavu a textúru skladá spoločný kód ľudí REALMS v Economy ({@link PersonLooks}). */
final class CitizenLooks {
    private static final Map<Job, Outfit> BY_JOB = new EnumMap<>(Job.class);
    private static final Outfit EVENING = new Outfit("", Outfit.BARE, false, -1, false, false);

    static {
        for (Job j : Job.values()) {
            if (!j.workplace() && j != Job.BUILDER && j != Job.STEWARD) continue;
            int head = j == Job.FARMER ? Outfit.BRIMMED : j == Job.COOK ? Outfit.TALL : j == Job.INNKEEPER ? Outfit.BY_PERSON : Outfit.CAP;
            Outfit o = Outfit.of(j.key(), head);
            switch (j) {
                case TEACHER, HEALER, HERBALIST -> o = o.withRobe();
                case STEWARD -> o = o.withRobe().withCloak(0x2A4A40).withPouch();
                case PRIEST -> o = o.withRobe().withCloak(0xE8E2D0);
                case SCHOLAR -> o = o.withRobe().withCloak(0x3A3E66);
                case GUARD -> o = o.withCloak(0x8A2A2E);
                case TRADER -> o = o.withCloak(0x6A5238).withPouch();
                case CLERK, INNKEEPER -> o = o.withPouch();
                case KEEPER -> o = o.withCloak(0);
                default -> { }
            }
            if (j == Job.COURIER || j == Job.MINER || j == Job.FORESTER || j == Job.HERBALIST || j == Job.FISHER) o = o.withPack();
            BY_JOB.put(j, o);
        }
    }

    private CitizenLooks() {
    }

    /** {@code evening}: 0 cez deň, 1 večer v paláci (bez pracovného odevu a s rekvizitami), 2 navyše tanečný odev. */
    static Outfit outfit(int look, Job job, int evening) {
        if (job == Job.HOST) return Outfit.of((evening == 2 ? "dancer_" : "host_") + (Look.female(look) ? "f" : "m"), Outfit.BARE);
        return evening > 0 ? EVENING : BY_JOB.getOrDefault(job, Outfit.PLAIN);
    }

    static Identifier texture(int look, Job job, int stage, int evening) {
        return PersonLooks.texture(look, stage, outfit(look, job, evening), evening > 0);
    }
}
