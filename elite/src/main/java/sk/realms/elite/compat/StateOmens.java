package sk.realms.elite.compat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.core.Deed;
import sk.realms.elite.core.Supreme;
import sk.realms.elite.supreme.Realms;
import sk.realms.governance.core.Person;
import sk.realms.governance.core.State;
import sk.realms.governance.core.Treaty;
import sk.realms.governance.core.War;
import sk.realms.governance.world.GovService;

/** Štáty očami Supreme. Zlo smie chcieť len tam, kde nevládne zakladateľ ani iný skutočný hráč. */
final class StateOmens implements Realms {
    private static State state(MinecraftServer server, String id) {
        for (State s : GovService.realm(server).states) if (s.id.toString().equals(id)) return s;
        return null;
    }

    private static boolean npc(State s) { return s.headPerson != null; }

    @Override
    public List<Supreme.Target> targets(MinecraftServer server, UUID founder, Deed d) {
        List<Supreme.Target> out = new ArrayList<>();
        if (d == Deed.WAR) return GovService.realm(server).states.isEmpty() ? out : List.of(Supreme.Target.NONE);
        for (State s : GovService.realm(server).states) {
            boolean mine = s.isHead(founder);
            boolean fits = switch (d) {
                case UNREST, CHANCELLOR -> npc(s) && (d == Deed.UNREST || s.chancellor != null);
                case JOY, TREASURY, TREATY -> mine || npc(s);
                case PEACE -> wars(server, s) > 0;
                case SEAT -> !s.council.isEmpty();
                default -> false;
            };
            // Kancelára, ktorý má odísť, si cieľ pamätá v čísle miesta.
            if (fits) out.add(new Supreme.Target(s.id + (d == Deed.CHANCELLOR ? "|" + s.chancellor.name : ""), d == Deed.CHANCELLOR ? s.chancellor.name + " (" + s.name + ")" : s.name));
        }
        return out;
    }

    @Override
    public long value(MinecraftServer server, UUID founder, Deed d, String target) {
        if (d == Deed.WAR) return wars(server);
        int bar = target.indexOf('|');
        State s = state(server, bar < 0 ? target : target.substring(0, bar));
        if (s == null) return Supreme.World.GONE;
        return switch (d) {
            case JOY -> s.mood;
            case UNREST -> s.unrest;
            case PEACE -> wars(server, s);
            case TREASURY -> Math.max(0, EconomyService.state(server).ledger().balance(s.account()));
            case CHANCELLOR -> s.chancellor != null && s.chancellor.name.equals(target.substring(bar + 1)) ? 0 : 1;
            case TREATY -> GovService.realm(server).treaties.stream().filter(t -> t.status == Treaty.Status.ACTIVE && t.of(s.id.toString())).count();
            case SEAT -> {
                long day = Minds.day(server), n = 0;
                for (Person p : s.council) {
                    if (p.id == null) continue;
                    Mind m = Minds.of(server, p.id);
                    if (m.grip != null && m.grip.master.equals(founder.toString()) || m.level(Emotion.LOYALTY, day) >= 50 || m.tie(founder.toString()).trust >= 60) n++;
                }
                yield n;
            }
            default -> Supreme.World.GONE;
        };
    }

    private static long wars(MinecraftServer server, State s) { return GovService.realm(server).wars.stream().filter(w -> w.open() && w.of(s.id.toString())).count(); }

    @Override
    public long wars(MinecraftServer server) { return GovService.realm(server).wars.stream().filter(War::open).count(); }
}
