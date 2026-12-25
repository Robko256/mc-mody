package sk.realms.religion.world;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import sk.realms.economy.mind.Folk;
import sk.realms.religion.core.Cult;

/** Čo o kulte stojí na tajnej strane EliNews: tri krátke riadky, ktoré vidia len členovia Elity. */
public final class CultPage {
    private CultPage() {
    }

    public static List<Component> lines(Cult c) {
        List<Component> out = new ArrayList<>();
        Cult.Member p = c.pope();
        if (p == null) return out;
        long ripe = c.subjects.stream().filter(Cult.Subject::ripe).count();
        out.add(tr("pope", Folk.name(p.name), c.members.size(), c.level));
        out.add(ripe > 0 ? tr("ripe", ripe) : tr("subjects", c.subjects.size(), c.taken));
        out.add(c.quiet(c.day) <= 0 ? tr("quiet", c.influence) : c.orders.isEmpty() ? tr("waits") : tr("order", Folk.name(c.orders.getFirst().name)));
        return out;
    }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_religion.page." + key, args); }
}
