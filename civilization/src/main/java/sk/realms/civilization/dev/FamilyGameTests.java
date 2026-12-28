package sk.realms.civilization.dev;

import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Fitting;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.LifeEvent;
import sk.realms.civilization.core.MigrationMode;
import sk.realms.civilization.core.People;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.menu.CivMenu;
import sk.realms.civilization.menu.Place;
import sk.realms.civilization.net.CivSnapshot;
import sk.realms.civilization.world.CitizenEntity;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.WorkService;

/** GameTesty míľnika C4: rodiny, škola, ošetrovňa, chronika a postavy. Dlhé behy rokov sú v JUnit teste PeopleTest. */
final class FamilyGameTests {
    private FamilyGameTests() {
    }

    static void add(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("civ_family_days", () -> WorkGameTests.loud(FamilyGameTests::days));
        tests.register("civ_family_school", () -> WorkGameTests.loud(FamilyGameTests::school));
        tests.register("civ_family_infirmary", () -> WorkGameTests.loud(FamilyGameTests::infirmary));
        tests.register("civ_family_save", () -> WorkGameTests.loud(FamilyGameTests::save));
        tests.register("civ_family_bodies", () -> WorkGameTests.loud(FamilyGameTests::bodies));
    }

    private static List<Citizen> people(GameTestHelper h, Settlement s) { return WorkGameTests.state(h).citizensOf(s); }

    private static Citizen child(GameTestHelper h, Settlement s, int age, Citizen parent) {
        Citizen c = new Citizen(UUID.randomUUID(), s.id(), "Eva", parent.lastName(), true, 1, age, h.getLevel().getGameTime(), Role.SETTLER);
        c.parents.add(parent.id());
        WorkGameTests.state(h).addCitizen(c);
        return c;
    }

    /** Štyridsať dní osady v nenačítanom svete: sobáše, deti s posteľou u rodičov, zápis v kronike, nikto sa nestratí. */
    private static void days(GameTestHelper h) {
        Settlement s = WorkGameTests.farTown(h, 16, 60);
        WorkGameTests.store(s, Items.BREAD, 4000);
        for (int day = 1; day <= 40; day++) CivilizationService.runDay(h.getLevel(), s, day);
        List<Citizen> all = people(h, s);
        long weddings = s.events().stream().filter(e -> e.kind() == LifeEvent.Kind.WEDDING).count();
        long children = s.events().stream().filter(e -> e.kind() == LifeEvent.Kind.BIRTH).count();
        h.assertTrue(weddings >= 2 && children >= 2, "Za 40 dní len " + weddings + " svadieb a " + children + " detí");
        h.assertTrue(all.size() >= 16 + children, "Ľudí je " + all.size() + ", narodených " + children);
        for (Citizen c : all) {
            h.assertTrue(c.home() != null, c.fullName() + " nemá posteľ");
            // Dieťa narodené v posledný deň dostane dôvody spokojnosti až na ďalší.
            boolean newborn = s.events().stream().anyMatch(e -> e.kind() == LifeEvent.Kind.BIRTH && e.day() == 40 && e.who().equals(c.fullName()));
            // Najhorší prípad: chorý (−12) bez práce (−8) v osade bez stráží (−5) so smútkom v srdci (−3) = 44.
            h.assertTrue(c.mood >= 44 && (newborn || !c.why.isEmpty()), "Spokojnosť " + c.mood + " s dôvodmi " + c.why);
            if (c.partner == null) continue;
            Citizen p = WorkGameTests.state(h).citizen(c.partner);
            h.assertTrue(p != null && c.id().equals(p.partner), "Manželstvo nie je obojstranné");
        }
        h.assertTrue(all.stream().map(Citizen::home).distinct().count() == all.size(), "Dvaja v jednej posteli");
        // Dieťa zje polovicu, kto je na cestách (docs/civilization/40), z osady neje.
        long kids = all.stream().filter(c -> c.child() && !c.away).count(), grown = all.stream().filter(c -> !c.child() && !c.away).count();
        long need = CivilizationService.need(all, 6);
        h.assertTrue(need == grown * 6 + kids * 3, "Spotreba nesedí: " + need + ", dospelých " + grown + ", detí " + kids + " z " + all.size());
        // Príchod rodiny: nikdy viac ľudí než postelí.
        s.setMigration(MigrationMode.OPEN);
        for (int day = 41; day <= 90; day++) {
            CivilizationService.runDay(h.getLevel(), s, day);
            h.assertTrue(people(h, s).size() <= s.beds().size(), "Viac ľudí ako postelí: " + people(h, s).size());
        }
        h.assertTrue(s.events().size() <= 240 && s.events().stream().anyMatch(e -> e.kind() == LifeEvent.Kind.ARRIVED && e.years() > 1), "Neprišla žiadna rodina");
        WorkGameTests.done(h, s);
    }

    /** Učiteľ sa priradí len keď sú žiaci; dieťa nedostane prácu, senior ide do dôchodku, ak ho nenechal hráč. */
    private static void school(GameTestHelper h) {
        Settlement s = WorkGameTests.farTown(h, 6, 20);
        WorkGameTests.store(s, Items.BREAD, 1000);
        Site school = WorkGameTests.place(h, s, Blueprint.Kind.SCHOOL);
        second(h, s);
        h.assertTrue(people(h, s).stream().noneMatch(c -> c.job() == Job.TEACHER), "Učiteľ bez detí");
        Citizen parent = people(h, s).get(2), kid = child(h, s, 7, parent), baby = child(h, s, 2, parent);
        Citizen old = new Citizen(UUID.randomUUID(), s.id(), "Ján", "Starý", false, 0, 66, h.getLevel().getGameTime(), Role.SETTLER);
        WorkGameTests.state(h).addCitizen(old);
        old.setJob(Job.BUILDER);
        second(h, s);
        h.assertTrue(people(h, s).stream().filter(c -> c.job() == Job.TEACHER).count() == 1, "Pre jedno dieťa má byť jeden učiteľ");
        h.assertTrue(old.job() == Job.NONE, "Senior nešiel do dôchodku");
        h.assertTrue(!WorkService.choose(WorkGameTests.state(h), s, kid, Job.BUILDER) && kid.job() == Job.NONE, "Dieťa dostalo prácu");
        h.assertTrue(WorkService.choose(WorkGameTests.state(h), s, old, Job.TEACHER), "Seniora nejde vybrať");
        second(h, s);
        h.assertTrue(old.job() == Job.TEACHER && school.workplace().status == sk.realms.civilization.core.Workplace.Status.TEACHING, "Škola neučí: " + school.workplace().status);
        for (int day = 1; day <= 10; day++) CivilizationService.runDay(h.getLevel(), s, day);
        h.assertTrue(kid.schooling >= 15 && baby.schooling == 0, "Vzdelanie " + kid.schooling + " a " + baby.schooling);
        WorkGameTests.done(h, s);
    }

    /** Chorý nepracuje a leží v ošetrovni; s liečiteľom sa uzdraví skôr než bez neho. */
    private static void infirmary(GameTestHelper h) {
        Settlement s = WorkGameTests.farTown(h, 8, 20);
        WorkGameTests.store(s, Items.BREAD, 1000);
        Site x = WorkGameTests.place(h, s, Blueprint.Kind.INFIRMARY);
        BlockPos bed = x.origin().above();
        s.beds().add(bed);
        second(h, s);
        Citizen healer = people(h, s).stream().filter(c -> c.job() == Job.HEALER).findFirst().orElse(null);
        h.assertTrue(healer != null, "Ošetrovňa nemá liečiteľa");
        Citizen ill = people(h, s).stream().filter(c -> c != healer).findFirst().orElseThrow();
        // Nikto iný v teste náhodou neochorie (ani liečiteľ, bez neho lôžka nefungujú).
        for (Citizen c : people(h, s)) c.health = 200;
        ill.sick = 4;
        healer.sick = 0;
        h.assertTrue(ill.output() == 0 && !ill.worker(), "Chorý pracuje");
        CivilizationService.runDay(h.getLevel(), s, 1);
        h.assertTrue(!s.beds().contains(bed) && s.careBeds.contains(bed), "Lôžko ošetrovne sa ráta na bývanie");
        h.assertTrue(ill.sick == 2 && bed.equals(ill.careBed) && bed.equals(ill.bed()), "Chorý neleží v ošetrovni, dni: " + ill.sick);
        healer.sick = 0;
        CivilizationService.runDay(h.getLevel(), s, 2);
        h.assertTrue(ill.sick == 0 && ill.careBed == null && ill.home() != null && ill.home().equals(ill.bed()), "Vyliečený ostal v ošetrovni");
        WorkGameTests.done(h, s);
    }

    private static void second(GameTestHelper h, Settlement s) { WorkService.second(h.getLevel(), s, 1000, h.getLevel().getGameTime()); }

    /** Rodina, kronika a prehľad prežijú uloženie aj sieť. */
    private static void save(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        Settlement s = WorkGameTests.town(h, new BlockPos(2_500_000, 64, 2_500_000), 48, player.getUUID(), 4, 8);
        WorkGameTests.store(s, Items.BREAD, 500);
        Citizen a = people(h, s).get(2), b = people(h, s).get(3);
        People.marry(a, b);
        Citizen kid = child(h, s, 5, a);
        kid.parents.add(b.id());
        CivilizationService.runDay(h.getLevel(), s, 1);
        s.record(new LifeEvent(3, LifeEvent.Kind.DEATH, "Ján Starý", "", 81));
        var ops = h.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        var one = Settlement.CODEC.encodeStart(ops, s).getOrThrow();
        h.assertTrue(Settlement.CODEC.parse(ops, one).getOrThrow().events().equals(s.events()), "Kronika sa po uložení zmenila");
        CivSnapshot snap = new CivMenu(1, player.getInventory(), s.id(), Place.CHRONICLE, null).buildSnapshot(player);
        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess());
        CivSnapshot.STREAM_CODEC.encode(buf, snap);
        CivSnapshot back = CivSnapshot.STREAM_CODEC.decode(buf);
        h.assertTrue(back.citizens().equals(snap.citizens()) && back.events().equals(snap.events()) && buf.readableBytes() == 0, "Prehľad sa sieťou zmenil");
        CivSnapshot.CitizenLine line = back.citizens().stream().filter(c -> c.id().equals(kid.id())).findFirst().orElseThrow();
        h.assertTrue(line.life().parents().equals(List.of(a.id(), b.id())) && back.events().getFirst().years() == 81 && !line.life().why().isEmpty(), "V prehľade chýba rodina");
        WorkGameTests.done(h, s);
    }

    /** Dieťa je menšie, senior si sadne na lavičku, svadobčania majú miesto na námestí. */
    private static void bodies(GameTestHelper h) {
        WorkGameTests.ground(h, 40);
        WorkGameTests.awake(h, 40);
        ServerLevel level = h.getLevel();
        BlockPos center = h.absolutePos(new BlockPos(20, 2, 20));
        h.setBlock(20, 2, 20, Blocks.STONE);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setPos(center.getX() + 3, center.getY(), center.getZ());
        Settlement s = WorkGameTests.town(h, center, 18, player.getUUID(), 4, 0);
        Citizen kid = child(h, s, 6, people(h, s).getFirst());
        Citizen old = new Citizen(UUID.randomUUID(), s.id(), "Ján", "Starý", false, 0, 70, level.getGameTime(), Role.SETTLER);
        WorkGameTests.state(h).addCitizen(old);
        BlockPos bench = center.offset(6, 0, 0);
        level.setBlockAndUpdate(bench, sk.realms.civilization.content.CivContent.STREET_BENCH.get().defaultBlockState());
        Fitting f = new Fitting(Fitting.Kind.BENCH, bench, Direction.NORTH, false);
        f.done = true;
        s.fittings().add(f);
        for (int i = 0; i < 3; i++) CivilizationService.ensureBodies(level, s);
        CitizenEntity small = (CitizenEntity) level.getEntity(kid.body()), elder = (CitizenEntity) level.getEntity(old.body());
        CitizenEntity adult = (CitizenEntity) level.getEntity(people(h, s).get(1).body());
        h.assertTrue(small.stage() == 0 && small.getAttributeValue(Attributes.SCALE) < 0.75 && small.getBbHeight() < adult.getBbHeight() * 0.8, "Dieťa nie je menšie");
        h.assertTrue(elder.stage() == 3, "Senior nemá šediny");
        for (Citizen c : people(h, s)) if (c.body() != null && level.getEntity(c.body()) instanceof CitizenEntity e) h.assertTrue(e.age() == c.age(CivilizationService.time(level.getServer())), c.fullName() + ": telo má iný vek než karta");
        // Ten istý záznam o štyridsať rokov neskôr: telo vyrástlo a zostarlo s ním.
        Citizen later = new Citizen(kid.id(), s.id(), kid.firstName(), kid.lastName(), kid.female(), kid.skin(), 6, CivilizationService.time(level.getServer()) - 60L * Citizen.TICKS_PER_YEAR, Role.SETTLER);
        CitizenEntity grown = sk.realms.civilization.content.CivContent.CITIZEN.get().create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        grown.refresh(later);
        h.assertTrue(grown.age() == 66 && grown.stage() == 3 && grown.skin() == small.skin() && grown.getBbHeight() > small.getBbHeight() * 1.3, "Človek nezostarol");
        elder.snapTo(bench.getX() + 0.5, bench.getY(), bench.getZ() + 1.5);
        h.succeedWhen(() -> {
            h.assertTrue(elder.sitting() && elder.distanceToSqr(bench.getX() + 0.5, bench.getY() + 0.5, bench.getZ() + 0.5) < 0.5, "Senior nesedí na lavičke");
            CivilizationService.removeSettlement(level, s);
        });
    }
}
