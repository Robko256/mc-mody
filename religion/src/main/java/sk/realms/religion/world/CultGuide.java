package sk.realms.religion.world;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.world.HubService;
import sk.realms.religion.core.Cult;
import sk.realms.religion.menu.CultMenu;

/** Kapitola sprievodcu a položka hlavného menu; vidí ich len boh, ktorý má kult. */
public final class CultGuide {
    private CultGuide() {
    }

    private static Predicate<ServerPlayer> mine(Predicate<Cult> test) {
        return p -> {
            Cult c = CultService.cult(p);
            return c != null && test.test(c);
        };
    }

    public static void register() {
        String guide = "realms_religion.guide", hub = "realms_religion.hub";
        Guide.add(new Guide.Chapter(guide, List.of(
                Guide.step("pope", mine(c -> c.level > 0)).opens(CultMenu::open),
                Guide.step("crypt", mine(c -> c.site != null && c.site.built > 0)).opens(CultMenu::open),
                Guide.step("subject", mine(c -> !c.subjects.isEmpty() || c.taken > 0)).opens(CultMenu::open),
                Guide.step("claim", mine(c -> c.taken > 0)).opens(CultMenu::open),
                Guide.step("level", mine(c -> c.level > 1)).opens(CultMenu::open),
                Guide.step("bishop", mine(c -> c.city != null && c.city.built > 0)).opens(CultMenu::open),
                Guide.step("cocoon", mine(c -> c.inner() == null || !c.inner().cocoons.isEmpty() || c.count(Cult.Rank.CARDINAL) > 0)).opens(p -> CultMenu.open(p, CultMenu.COCOONS)),
                Guide.step("night", mine(c -> c.inner() == null || c.inner().mood != null)).opens(p -> CultMenu.open(p, CultMenu.NIGHT)),
                Guide.step("cardinal", mine(c -> c.power != null || c.count(Cult.Rank.CARDINAL) > 0)).opens(p -> CultMenu.open(p, CultMenu.PEOPLE)),
                Guide.tip("depth"),
                Guide.tip("traitor"),
                Guide.tip("omen"),
                Guide.tip("church"),
                Guide.tip("bishops"),
                Guide.tip("voice"),
                Guide.tip("office"),
                Guide.tip("town"),
                Guide.tip("archive"),
                Guide.tip("archcardinal"),
                Guide.tip("rite"),
                Guide.tip("throne"),
                Guide.tip("march"),
                Guide.tip("gift"),
                Guide.tip("wall"),
                Guide.tip("gather"),
                Guide.tip("hide"),
                Guide.tip("money"))).after(CultService::god));
        Guide.secret(guide);
        HubService.secret(hub);
        HubService.add(new HubService.Entry(hub, CultService::god, CultMenu::open));
        HubService.notes((p, notes) -> {
            Cult c = CultService.god(p) ? CultService.cult(p) : null;
            if (c == null) return;
            String tab = hub + "#realms_religion.tab.";
            notes.put(tab + "cult", "realms_religion.hub.note.level|" + c.level);
            notes.put(tab + "people", "realms_religion.hub.note.count|" + c.members.size());
            notes.put(tab + "ready", "realms_religion.hub.note.count|" + c.subjects.stream().filter(Cult.Subject::ripe).count());
            if (c.level < 3) notes.put(tab + "archive", "-");
            if (c.inner() == null || c.level < 2) {
                notes.put(tab + "cocoons", "-");
                notes.put(tab + "night", "-");
            } else notes.put(tab + "cocoons", "realms_religion.hub.note.count|" + c.inner().cocoons.size());
        });
    }
}
