package sk.realms.economy.dev;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.content.BuildingContent;
import sk.realms.economy.content.VenueVisitor;
import sk.realms.economy.menu.PersonMenu;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Happening;
import sk.realms.economy.mind.MindData;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Offer;
import sk.realms.economy.mind.PersonTalk;
import sk.realms.economy.mind.Townsfolk;
import sk.realms.economy.mind.Trait;
import sk.realms.economy.net.PersonSnapshot;
import sk.realms.economy.power.MagnateBook;
import sk.realms.economy.world.PowerService;

/** GameTesty myslí: adresár mešťanov, rozhovor, ponuka moci, hľadanie a uloženie. */
public final class MindGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsEconomy.MODID);

    static {
        TESTS.register("mind_talk", () -> MindGameTests::talk);
        TESTS.register("mind_offer", () -> MindGameTests::offer);
        TESTS.register("mind_body", () -> MindGameTests::body);
        TESTS.register("mind_folk", () -> MindGameTests::folk);
        TESTS.register("mind_save_reload", () -> MindGameTests::saveReload);
    }

    private MindGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    /** Mešťan podľa poradia; každý test má svojho, aby si nezavadzali. */
    private static UUID face(MinecraftServer server, int n) { return List.copyOf(Folk.all(server).keySet()).get(n); }

    private static void talk(GameTestHelper t) {
        ServerPlayer p = t.makeMockServerPlayerInLevel();
        // Telo sa vo svete nájde len na načítanom mieste; tam, kde sa hráč objaví, načítané byť nemusí.
        p.snapTo(t.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1)).getCenter());
        t.startSequence().thenWaitUntil(() -> t.assertTrue(t.getLevel().isPositionEntityTicking(p.blockPosition()), "miesto hráča ešte nie je načítané")).thenExecute(() -> talk(t, p)).thenSucceed();
    }

    private static void talk(GameTestHelper t, ServerPlayer p) {
        MinecraftServer server = t.getLevel().getServer();
        VenueVisitor v = BuildingContent.VISITOR.get().create(t.getLevel(), EntitySpawnReason.EVENT);
        v.person = face(server, 1);
        v.setNoAi(true);
        v.snapTo(p.position());
        UUID far = face(server, 2);
        t.assertTrue(PersonTalk.talk(p, v.person) == null, "bez blízkosti sa hovoriť nedá");
        t.getLevel().addFreshEntity(v);
        t.assertTrue(PersonTalk.talk(p, v.person) != null, "s človekom vedľa mňa sa dá hovoriť");
        t.assertTrue(Minds.of(server, v.person).tie(p.getUUID().toString()).trust > 0, "rozhovor zvýši dôveru");
        int trust = Minds.of(server, v.person).tie(p.getUUID().toString()).trust;
        java.util.Set<String> said = new java.util.HashSet<>();
        for (int i = 0; i < 8; i++) said.add(PersonTalk.talk(p, v.person));
        t.assertTrue(!said.contains(null) && said.size() >= 6, "človek hovorí ďalej a neopakuje sa: " + said);
        t.assertTrue(Minds.of(server, v.person).tie(p.getUUID().toString()).trust == trust, "dôvera rastie len raz za deň");
        t.assertTrue(Minds.met(p), "krok sprievodcu je splnený");
        t.assertFalse(PersonMenu.open(p, far), "karta cudzieho človeka na diaľku");
        t.assertTrue(PersonMenu.open(p, v.person) && p.containerMenu instanceof PersonMenu, "karta človeka");
        Minds.happen(server, v.person, Happening.LOST_JOB);
        PersonSnapshot.View view = PersonTalk.view(p, v.person);
        t.assertTrue(view.memories.isEmpty() && view.traits.size() == 2 && view.wish.isEmpty(), "cudzí vidí len povrch");
        v.discard();
    }

    /** Telo každého mešťana sedí s jeho záznamom: vek, pohlavie aj výška; v meste sú deti aj starí. */
    private static void body(GameTestHelper t) {
        MinecraftServer server = t.getLevel().getServer();
        int kids = 0, old = 0;
        for (Folk.Person who : new Townsfolk().all(server)) {
            VenueVisitor v = BuildingContent.VISITOR.get().create(t.getLevel(), EntitySpawnReason.EVENT);
            v.person = who.id();
            t.assertTrue(v.age() == who.age(), who.name() + ": telo má " + v.age() + ", okno " + who.age());
            t.assertTrue(sk.realms.economy.people.Look.female(v.look()) == who.female(), who.name() + ": iné pohlavie než v okne");
            t.assertTrue(Math.abs(v.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.SCALE) - sk.realms.economy.people.Life.growth(who.age())) < 0.001, who.name() + ": výška nesedí s vekom");
            if (who.age() < 16) kids++;
            if (who.age() >= 62) old++;
            v.discard();
        }
        t.assertTrue(kids >= 3 && old >= 3, "v meste chýbajú deti (" + kids + ") alebo starí (" + old + ")");
        t.succeed();
    }

    private static void offer(GameTestHelper t) {
        MinecraftServer server = t.getLevel().getServer();
        UUID id = face(server, 5);
        // Svet je spoločný so skúškami iných modov: moc Elity tu vie nechať vnútený hnev a človek by potom ponuku zvažoval inak.
        sk.realms.economy.mind.Mind own = Minds.edit(server, id);
        own.feelings.clear();
        own.ties.clear();
        own.grip = null;
        // Priemerná povaha: odvážny a ctižiadostivý mešťan by riskantnú ponuku nemusel odmietnuť ani po hádke.
        for (Trait x : Trait.values()) Minds.edit(server, id).setTrait(x, 50);
        String me = UUID.randomUUID().toString();
        Minds.happen(server, id, Happening.QUARREL, me, "Skúšobný");
        Offer risky = new Offer(me, "Skúšobný", 30, 100);
        t.assertTrue(Minds.offer(server, id, risky).verdict() == Offer.Verdict.REFUSE, "po hádke odmietne");
        Minds.impose(server, id, Emotion.LOYALTY, 100, me, "Skúšobný", 2);
        t.assertTrue(Minds.offer(server, id, risky).verdict() == Offer.Verdict.ACCEPT, "vnútená lojalita ho zlomí");
        t.assertTrue(Minds.bind(server, id, me, "skuska", 30) && !Minds.bind(server, id, "niekto iný", "x", 0), "patrí len jednému pánovi");
        t.assertTrue(!Minds.order(server, id, "niekto iný", "skuska", "") && Minds.order(server, id, me, "skuska", "x") && Minds.of(server, id).grip.order.equals("skuska"), "príkazy berie len od svojho pána");
        Minds.release(server, id, null);
        t.assertTrue(Minds.offer(server, id, risky).verdict() == Offer.Verdict.ACCEPT, "po premene už neodmietne");
        t.assertTrue(Minds.obeys(server, id, me) && Minds.unbind(server, id) && !Minds.obeys(server, id, me), "puto sa dá ukončiť");
        t.succeed();
    }

    private static void folk(GameTestHelper t) {
        MinecraftServer server = t.getLevel().getServer();
        // Testy iných modov (Elite) mohli v spoločnom svete niekoho zabiť; mŕtvi mešťania v adresári už nie sú.
        // Jedinečné mená sľubujú len mešťania; obyvatelia osád z iných testov v adresári sa môžu volať rovnako.
        var town = new sk.realms.economy.mind.Townsfolk().all(server);
        t.assertTrue(town.size() >= 30 && Folk.all(server).keySet().containsAll(town.stream().map(Folk.Person::id).toList()), "mešťania sú v adresári: " + town.size());
        t.assertTrue(town.stream().map(Folk.Person::name).distinct().count() == town.size(), "mená sa neopakujú");
        UUID id = face(server, 9);
        Minds.impose(server, id, Emotion.ENVY, 97, "", "", 1);
        List<Folk.Found> found = Folk.search(server, new Folk.Query("", "", Emotion.ENVY, 90, 0, 0), 10);
        t.assertTrue(found.size() == 1 && found.getFirst().person().id().equals(id), "hľadanie podľa emócie: " + found);
        t.assertTrue(Folk.search(server, new Folk.Query(Folk.find(server, id).name().substring(0, 4), "", null, 0, 0, 0), 10).size() >= 1, "hľadanie podľa mena");
        Minds.release(server, id, null);
        List<MagnateBook.Magnate> magnates = PowerService.state(server).magnates.active();
        for (MagnateBook.Magnate m : magnates) t.assertTrue(Folk.find(server, Townsfolk.magnate(m.id)).standing() > 50, "magnát je tiež človek");
        t.succeed();
    }

    private static void saveReload(GameTestHelper t) {
        MinecraftServer server = t.getLevel().getServer();
        UUID id = face(server, 12);
        Minds.happen(server, id, Happening.LOSS, "", "Žofia Čierna");
        Tag tag = MindData.CODEC.encodeStart(NbtOps.INSTANCE, MindData.get(server)).getOrThrow();
        MindData back = MindData.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        t.assertTrue(back.mind(id).level(Emotion.SADNESS, Minds.day(server)) > 30, "smútok prežije uloženie");
        t.assertTrue(back.mind(id).memories.stream().anyMatch(m -> m.who.equals("Žofia Čierna")), "spomienka prežije uloženie");
        t.succeed();
    }
}
