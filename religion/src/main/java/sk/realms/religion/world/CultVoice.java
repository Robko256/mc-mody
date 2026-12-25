package sk.realms.religion.world;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import sk.realms.economy.mind.Folk;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.Words;

/** Čo pápež povie svojmu bohu pri príchode: najviac tri vety, najdôležitejšia prvá. */
public final class CultVoice {
    private static final int LINES = 3;

    private CultVoice() {
    }

    public static List<Component> lines(Cult c) {
        List<Component> out = new ArrayList<>();
        for (Cult.Subject s : c.subjects) if (s.ripe()) out.add(tr(c, "ripe", Folk.name(s.name)));
        if (c.gift(c.day)) out.add(tr(c, "gift"));
        if (c.done > c.heard) c.reports.stream().filter(r -> r.key.startsWith("done.")).findFirst().ifPresent(r -> out.add(tr(c, "done", Words.tr(c, "report." + r.key, r.args.stream().map(CultEvents::word).toArray()))));
        long silent = c.members.stream().filter(m -> m.silent).count();
        if (silent > 0) out.add(tr(c, "silent", silent));
        else if (c.quiet(c.day) <= Cult.WEEK) out.add(tr(c, "money", Math.max(0, c.quiet(c.day))));
        if (c.site != null && c.level < Cult.LEVELS && c.ready() == Cult.Refusal.NONE) out.add(tr(c, "level"));
        if (out.isEmpty()) out.add(c.orders.isEmpty() ? tr(c, "waits") : tr(c, "works", Folk.name(c.orders.getFirst().doerName), Folk.name(c.orders.getFirst().name)));
        return out.size() > LINES ? List.copyOf(out.subList(0, LINES)) : out;
    }

    private static Component tr(Cult c, String key, Object... args) { return Words.tr(c, "voice." + key, args); }
}
