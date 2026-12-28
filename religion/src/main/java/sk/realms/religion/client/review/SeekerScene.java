package sk.realms.religion.client.review;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Fate;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.LivesService;
import sk.realms.economy.client.PaperScreen;
import sk.realms.economy.content.PowerItems;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.menu.PersonMenu;
import sk.realms.economy.menu.PowerMenu;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Trait;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.FinanceService;
import sk.realms.economy.world.PowerService;
import sk.realms.elite.world.EliteService;

/** Pátrač po Elite so všetkými modmi naraz: karta človeka a tajná strana EliNews (REVIEW_SCENE=patraci). */
final class SeekerScene {
    private static final BlockPos HALL = new BlockPos(300, -60, 300);
    private final ReviewCapture c;

    SeekerScene(ReviewCapture c) { this.c = c; }

    private static List<Citizen> people(net.minecraft.server.MinecraftServer srv) {
        var state = CivilizationService.state(srv);
        Settlement s = state.at(HALL).orElseThrow();
        return state.citizensOf(s);
    }

    private static void must(boolean ok) { if (!ok) throw new IllegalStateException("Príprava scény zlyhala"); }

    private void days(int n) { c.server(srv -> srv.getCommands().performPrefixedCommand(ReviewCapture.player(srv).createCommandSourceStack(), "pretoc " + n)); }

    void script() {
        c.command("gamemode creative @a", "tp @a 300.5 -60 306.5 180 5", "time set 5000");
        c.waitTicks(60);
        c.command("setblock 300 -60 300 realms_civilization:town_hall[facing=south]");
        c.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            var eco = EconomyService.state(srv);
            String account = EconomyService.account(p).id();
            long day = EconomyService.day(srv);
            eco.ledger().transfer(TxType.NPC_SEED, Ledger.ISSUANCE, account, 180_000, "review", null, day, 0);
            EliteService.appoint(p);
            var r = eco.companies().found(new FoundingRequest("EliNews", CompanyType.PUBLISHER, LegalForm.LLC, OwnerKind.PLAYER, p.getUUID().toString(), account, 40_000, "city", "city", "review-patraci"), day, 0);
            must(r.company() != null && PowerService.state(srv).press.open(FinanceService.ctx(srv), r.company().id(), "minecraft:overworld|0|64|0").ok());
        });
        days(14);
        c.waitTicks(340);
        // Osada až po prvých číslach novín, bez domov by dva týždne nevydržala.
        c.server(srv -> {
            Settlement s = CivilizationService.found(ReviewCapture.player(srv), HALL, 48);
            for (int skin = 0; skin < 6; skin++) CivilizationService.devAddCitizen(srv, s, skin * 2 % 11, Role.SETTLER);
        });
        days(1);
        c.waitTicks(120);
        c.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            List<Citizen> all = people(srv);
            for (Citizen x : all) must(LivesService.fate(srv, x.id()) != null);
            Fate seeker = LivesService.fate(srv, all.get(0).id()), foe = LivesService.fate(srv, all.get(1).id()), friend = LivesService.fate(srv, all.get(2).id());
            seeker.hidden = Fate.Hidden.SEEKER;
            seeker.exposed = false;
            seeker.trail = 62;
            var mind = Minds.edit(srv, all.get(0).id());
            mind.traits = new java.util.EnumMap<>(java.util.Map.of(Trait.HONESTY, 40, Trait.STUBBORN, 40));
            foe.arc = new Fate.Arc();
            foe.arc.foe = true;
            foe.arc.about = p.getUUID().toString();
            foe.arc.who = p.getGameProfile().name();
            foe.arc.next = Minds.day(srv) + 30;
            friend.hidden = Fate.Hidden.ACOLYTE;
        });
        days(1);
        c.waitTicks(120);
        c.command("time set 5000");
        c.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            var paper = PowerService.state(srv).press.papers.values().stream().filter(x -> !x.city()).findFirst().orElseThrow();
            PowerMenu.open(p, PowerMenu.Kind.READ, null, null, PowerItems.json(paper.latest()));
        });
        c.until("noviny", mc -> mc.screen instanceof PaperScreen);
        c.waitTicks(10);
        c.client("tajná strana", mc -> ((PaperScreen) mc.screen).selectTab(PaperScreen.TAB_SECRET));
        c.waitTicks(8);
        c.guiMenu("patraci_strana", "EliNews: kto po Elite pátra a kto sa chystá na zakladateľa");
        c.client("zavrieť", mc -> mc.player.closeContainer());
        c.waitTicks(5);
        c.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            Citizen who = people(srv).getFirst();
            var body = p.level().getEntity(who.body());
            p.teleportTo(body.getX(), body.getY(), body.getZ() + 2);
            must(PersonMenu.open(p, who.id()));
        });
        c.waitTicks(20);
        c.guiMenu("patraci_karta", "Pátrač: zasvätiť, odplašiť alebo nechať tak");
        c.server(srv -> PersonMenu.choose(ReviewCapture.player(srv), people(srv).getFirst().id(), 24));
        c.waitTicks(20);
        c.guiMenu("patraci_zasvateny", "Po zasvätení");
        c.server(srv -> must(LivesService.fate(srv, people(srv).getFirst().id()).hidden == Fate.Hidden.ACOLYTE));
    }
}
