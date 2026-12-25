package sk.realms.religion.world;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import sk.realms.economy.mind.Folk;
import sk.realms.religion.core.Cult;

/** Čo pápež povie svojmu bohu pri príchode: najviac tri vety, najdôležitejšia prvá. */
public final class CultVoice {
    private static final int LINES = 3;

    private CultVoice() {
    }

    public static List<Component> lines(Cult c) {
        List<Component> out = new ArrayList<>();
        for (Cult.Subject s : c.subjects) if (s.ripe()) out.add(tr("ripe", Folk.name(s.name)));
        if (c.gift(c.day)) out.add(tr("gift"));
        if (c.done > c.heard) c.reports.stream().filter(r -> r.key.startsWith("done.")).findFirst().ifPresent(r -> out.add(tr("done", Component.translatable("realms_religion.report." + r.key, r.args.stream().map(CultEvents::word).toArray()))));
        long silent = c.members.stream().filter(m -> m.silent).count();
        if (silent > 0) out.add(tr("silent", silent));
        else if (c.quiet(c.day) <= Cult.WEEK) out.add(tr("money", Math.max(0, c.quiet(c.day))));
        if (c.site != null && c.level < Cult.LEVELS && c.ready() == Cult.Refusal.NONE) out.add(tr("level"));
        if (out.isEmpty()) out.add(c.orders.isEmpty() ? tr("waits") : tr("works", Folk.name(c.orders.getFirst().doerName), Folk.name(c.orders.getFirst().name)));
        return out.size() > LINES ? List.copyOf(out.subList(0, LINES)) : out;
    }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_religion.voice." + key, args); }
}
