package sk.realms.religion.dev;

import java.util.Map;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.content.BuildingContent;
import sk.realms.economy.content.VenueVisitor;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.core.TxType;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.NpcService;
import sk.realms.elite.api.EliteApi;
import sk.realms.elite.world.EliteService;
import sk.realms.religion.content.CocoonEntity;
import sk.realms.religion.world.InnerService;
import sk.realms.religion.core.Inner;
import sk.realms.religion.RealmsReligion;
import sk.realms.religion.content.Courier;
import sk.realms.religion.content.CultContent;
import sk.realms.elite.core.Order;
import sk.realms.elite.dimen.Dimen;
import sk.realms.elite.dimen.DimenService;
import sk.realms.elite.judge.Judge;
import sk.realms.elite.judge.JudgeService;
import sk.realms.elite.necro.NecroService;
import sk.realms.elite.trial.Trial;
import sk.realms.religion.content.CryptFurniture;
import sk.realms.religion.content.Cultist;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.Cult.Refusal;
import sk.realms.religion.core.CultData;
import sk.realms.religion.core.God;
import sk.realms.religion.crypt.Crypt;
import sk.realms.religion.crypt.CryptPlan;
import sk.realms.religion.menu.CultMenu;
import sk.realms.religion.world.CryptLife;
import sk.realms.religion.world.CultService;
import sk.realms.religion.world.DoorMarks;
import sk.realms.religion.world.People;

/** GameTesty kultu. Zakladateľ aj kult sú vo svete jeden, preto má každý test vlastné prostredie a začína odznova. */
public final class CultGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsReligion.MODID);

    static {
        TESTS.register("cult_found", () -> CultGameTests::found);
        TESTS.register("cult_crypt", () -> CultGameTests::crypt);
        TESTS.register("cult_subject", () -> CultGameTests::subject);
        TESTS.register("cult_money", () -> CultGameTests::money);
        TESTS.register("cult_orders", () -> CultGameTests::orders);
        TESTS.register("cult_life", () -> CultGameTests::life);
        TESTS.register("cult_small", () -> CultGameTests::small);
        // Mesto je z Civilization, preto naozaj beží len s -PvsetkyMody.
        TESTS.register("town_powers", () -> net.neoforged.fml.ModList.get().isLoaded("realms_civilization") ? h -> TownPowerGameTests.town(h) : GameTestHelper::succeed);
        TESTS.register("church", () -> net.neoforged.fml.ModList.get().isLoaded("realms_civilization") ? h -> ChurchGameTests.church(h) : GameTestHelper::succeed);
        TESTS.register("cult_town", () -> CultGameTests::town);
        TESTS.register("cult_dark", () -> CultGameTests::dark);
        TESTS.register("cult_shop", () -> CultGameTests::shop);
        TESTS.register("cult_inner", () -> CultGameTests::inner);
        TESTS.register("cult_council", () -> CultGameTests::council);
        TESTS.register("cult_mark", () -> CultGameTests::mark);
        TESTS.register("cult_necro", () -> CultGameTests::necro);
        TESTS.register("cult_judge", () -> CultGameTests::judge);
        TESTS.register("cult_dimen", () -> CultGameTests::dimen);
        TESTS.register("cult_phantom", () -> CultGameTests::phantom);
        TESTS.register("cult_secret", () -> CultGameTests::secret);
    }

    private CultGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    private static MinecraftServer server(GameTestHelper t) { return t.getLevel().getServer(); }

    /** Nový zakladateľ a prázdny kult; ľudia z predošlého testu sú voľní. */
    private static ServerPlayer founder(GameTestHelper t) {
        MinecraftServer s = server(t);
        clear(t);
        ServerPlayer p = t.makeMockServerPlayerInLevel();
        EliteService.dismiss(s);
        EliteService.appoint(p);
        EconomyService.state(s).ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, EconomyService.account(p).id(), 5 * sk.realms.economy.core.PriceLevel.live(Cult.FOUNDING))), "test", null, 0, 0);
        return p;
    }

    private static void clear(GameTestHelper t) {
        // Bez miesta kult svoje telá stiahne; inak by ich ďalšia sekunda postavila znova a našli by ich skúšky iných modov.
        for (Cult c : CultData.get(server(t)).cults()) {
            c.site = c.city = null;
            CryptLife.tick(server(t), c);
            sk.realms.religion.world.ShopLife.tick(server(t), c);
        }
        // Telá z predošlého testu môžu stáť hneď vedľa nasledujúceho.
        var old = new java.util.ArrayList<net.minecraft.world.entity.Entity>();
        t.getLevel().getAllEntities().forEach(e -> { if (e instanceof Cultist || e instanceof sk.realms.religion.content.Townsman) old.add(e); });
        old.forEach(net.minecraft.world.entity.Entity::discard);
        for (UUID id : Folk.all(server(t)).keySet()) {
            if (Minds.of(server(t), id).grip != null) Minds.unbind(server(t), id);
            Minds.release(server(t), id, null);
            // Zážitky z predošlého testu by zmenili, koho pápež vyberie.
            var m = Minds.edit(server(t), id);
            m.feelings.clear();
            m.memories.clear();
            m.ties.clear();
        }
        CultData.get(server(t)).reset();
        Crypt.reset();
        sk.realms.religion.crypt.Shop.reset();
    }

    private static void pope(GameTestHelper t, ServerPlayer p) { t.assertTrue(CultService.found(p) == Refusal.NONE, "pápež sa nezrodil"); }

    /** Doplní kultu ľudí až po jeho úroveň. */
    private static void people(GameTestHelper t, Cult c) {
        while (c.vacancy() != null) {
            Folk.Person who = People.subjects(server(t), c, 1).getFirst().person();
            t.assertTrue(c.join(who.id().toString(), who.name(), c.day) == Refusal.NONE, "nikto sa nepridal");
        }
    }

    /** Biskup a kardináli zakladateľa: menuje a svätí ich on, preto ich test určí sám a kult si potom doplní kňazov. */
    private static void high(GameTestHelper t, Cult c) {
        Inner in = c.inner();
        if (in == null) return;
        if (c.level >= 3 && c.count(Cult.Rank.BISHOP) == 0) t.assertTrue(c.promote(priest(c)) == Refusal.NONE, "biskup sa nedá vymenovať");
        for (Cult.Power w : Cult.Power.values()) {
            people(t, c);
            if (c.count(Cult.Rank.CARDINAL) >= Inner.seats(c.level)) break;
            in.bury(c, UUID.randomUUID().toString(), "Zosnulý", List.of(), c.day - 20);
            t.assertTrue(in.ordain(c, priest(c), w, c.day) == Refusal.NONE, "kardinál sa nedá vysvätiť");
        }
        people(t, c);
        for (Cult.Member m : c.members) if (m.rank == Cult.Rank.CARDINAL) m.fused = 0;
    }

    private static String priest(Cult c) { return c.members.stream().filter(m -> m.rank == Cult.Rank.PRIEST).findFirst().orElseThrow().id; }

    /** Skala vo výške nad testom, aby krypta neprekopala podlahu testovacieho sveta. */
    private static BlockPos rock(GameTestHelper t) {
        ServerLevel level = t.getLevel();
        BlockPos top = t.absolutePos(new BlockPos(0, 60, 0));
        for (BlockPos p : BlockPos.betweenClosed(top.offset(-28, -14, -28), top.offset(42, 0, 42))) level.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        clearing(level, top.offset(-28, 1, -28), top.offset(42, 14, 42));
        return top;
    }

    /** Pozemky testov sú blízko seba: nad skalou mohla zostať chatrč alebo obchod zo susedného testu. */
    private static void clearing(ServerLevel level, BlockPos from, BlockPos to) {
        for (BlockPos p : BlockPos.betweenClosed(from, to)) if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static void rich(GameTestHelper t, ServerPlayer p, long sum) {
        EconomyService.state(server(t)).ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, EconomyService.account(p).id(), sum)), "test", null, 0, 0);
    }

    private static void found(GameTestHelper t) {
        ServerPlayer p = founder(t);
        pope(t, p);
        Cult c = CultService.cult(server(t));
        t.assertTrue(c.level == 1 && c.pope().id.equals(Cult.popeId(0)) && !c.born, "kult nevznikol");
        t.assertTrue(Folk.find(server(t), c.pope().uuid()) == null, "pápež je obyčajný človek");
        c.lost(Cult.popeId(0), c.day);
        t.assertTrue(c.pope() != null, "pápež zomrel");
        t.assertTrue(p.getInventory().contains(s -> s.is(CultContent.SEALS.getFirst().get())), "chýba pečať krypty");
        t.assertTrue(CultService.found(p) == Refusal.HAS_POPE, "dvaja pápeži");
        ServerPlayer other = t.makeMockServerPlayerInLevel();
        t.assertTrue(CultService.found(other) == Refusal.NOT_YOURS, "kult ovládol cudzí");
        clear(t);
        t.succeed();
    }

    private static void crypt(GameTestHelper t) {
        ServerPlayer p = founder(t);
        pope(t, p);
        ServerLevel level = t.getLevel();
        BlockPos top = rock(t);
        Cult c = CultService.cult(server(t));
        // Pod zemou stojí cudzia stavba: tam sa kopať nesmie.
        level.setBlock(top.offset(0, -8, 20), Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS);
        t.assertTrue(Crypt.found(level, c, top, Direction.SOUTH) == Refusal.PLACE, "krypta prekopala cudziu truhlicu");
        level.setBlock(top.offset(0, -8, 20), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        t.assertTrue(Crypt.found(level, c, top, Direction.SOUTH) == Refusal.NONE, "krypta sa nezačala");
        Crypt.finish(server(t), c);
        t.assertTrue(c.site.built == 1, "pivnica nestojí");
        for (int z = 3; z <= 12; z++) t.assertTrue(level.getBlockState(top.offset(0, 3 - z, z)).isAir() && level.getBlockState(top.offset(0, 4 - z, z)).isAir(), "schody sú zasypané pri " + z);
        c.taken = 1;
        c.grant(0, true, c.day);
        Crypt.finish(server(t), c);
        t.assertTrue(c.site.built == 2 && level.getBlockState(Crypt.pos(c.site, new BlockPos(0, CryptPlan.FLOOR + 2, 31))).is(CultContent.ALTAR), "v sieni chýba oltár");
        for (CryptPlan.Stand s : CryptPlan.members()) free(t, level, c, s);
        free(t, level, c, CryptPlan.pope(2));
        free(t, level, c, CryptPlan.subject(2, 0));
        free(t, level, c, CryptPlan.subject(2, 1));
        Vec3 in = Crypt.pos(c.site, .5, CryptPlan.FLOOR + 1, 20), out = Crypt.pos(c.site, .5, 1, -3);
        t.assertTrue(Crypt.inside(c.site, level, in) && !Crypt.inside(c.site, level, out), "krypta nevie, kto je dnu");
        c.influence = 50;
        Crypt.lights(server(t), c);
        long lit = CryptPlan.of(2, God.FOUNDER).entrySet().stream().filter(e -> e.getValue().is(CultContent.CANDELABRUM)).filter(e -> level.getBlockState(Crypt.pos(c.site, e.getKey())).getValue(sk.realms.religion.content.CryptFurniture.LIT)).count();
        t.assertTrue(lit == 3, "svietniky neukazujú vplyv: " + lit);
        for (int turn = 0; turn < 4; turn++) {
            Cult.Site s = new Cult.Site();
            s.turn = turn;
            s.built = 1;
            s.world = level.dimension().identifier().toString();
            BlockPos a = Crypt.pos(s, new BlockPos(3, -11, 20));
            Vec3 b = Crypt.pos(s, 3.5, -11, 20.5);
            t.assertTrue(a.equals(BlockPos.containing(b)) && Crypt.inside(s, level, b.add(0, 1, 0)), "otočenie " + turn + " nesedí");
        }
        clear(t);
        t.succeed();
    }

    private static void free(GameTestHelper t, ServerLevel level, Cult c, CryptPlan.Stand s) {
        BlockPos at = BlockPos.containing(Crypt.pos(c.site, s.x(), s.y(), s.z()));
        t.assertTrue(level.getBlockState(at).getCollisionShape(level, at).isEmpty() && level.getBlockState(at.above()).isAir() && !level.getBlockState(at.below()).isAir(), "zlé miesto pre človeka " + s + ": " + level.getBlockState(at));
    }

    private static void subject(GameTestHelper t) {
        ServerPlayer p = founder(t);
        pope(t, p);
        Cult c = CultService.cult(server(t));
        Folk.Person angry = People.targets(server(t), c, 40).getLast();
        Minds.impose(server(t), angry.id(), Emotion.INJUSTICE, 90, "", "", 30);
        t.assertTrue(People.subjects(server(t), c, 1).getFirst().person().id().equals(angry.id()), "pápež prehliadol najzlomenejšieho");
        t.assertTrue(CultService.take(p, angry.id()) == Refusal.NO_CRYPT, "príprava bez krypty");
        BlockPos top = rock(t);
        t.assertTrue(Crypt.found(t.getLevel(), c, top, Direction.EAST) == Refusal.NONE, "krypta na východ sa nezačala");
        Crypt.finish(server(t), c);
        t.assertTrue(CultService.take(p, angry.id()) == Refusal.NONE && c.subject(angry.id().toString()).emotion == Emotion.INJUSTICE, "príprava sa nezačala");
        c.subject(angry.id().toString()).ready = 100;
        t.assertTrue(CultService.claim(p, angry.id()) == Refusal.COME, "vzal si ho na diaľku");
        Vec3 in = Crypt.pos(c.site, .5, CryptPlan.FLOOR + 1, 18.5);
        p.snapTo(in.x, in.y, in.z);
        t.assertTrue(CultService.claim(p, angry.id()) == Refusal.NONE, "pripraveného si nevzal");
        t.assertTrue(Minds.obeys(server(t), angry.id(), p.getUUID().toString()) && c.taken == 1, "vyvolený neposlúcha");
        t.assertTrue(CultService.send(p, angry.id(), true) == Refusal.NONE, "nevyslal ho");
        long day = EconomyService.day(server(t));
        long caught = Folk.all(server(t)).keySet().stream().filter(id -> Minds.of(server(t), id).imposed(Emotion.INJUSTICE, null, day) > 40).count();
        t.assertTrue(caught > 5, "jeho pocit nikoho nechytil: " + caught);
        t.assertTrue(Minds.of(server(t), angry.id()).grip == null, "vyslaný ostal spútaný");
        clear(t);
        t.succeed();
    }

    private static void money(GameTestHelper t) {
        ServerPlayer p = founder(t);
        pope(t, p);
        Cult c = CultService.cult(server(t));
        Ledger ledger = EconomyService.state(server(t)).ledger();
        long start = CultService.balance(p);
        if (start < 500) t.assertTrue(CultService.grant(p, false) == Refusal.NO_MONEY, "dar bez peňazí");
        rich(t, p, 200_000);
        long before = CultService.balance(p), homes = NpcService.city(server(t)).groups().stream().mapToLong(g -> ledger.balance(g.accountId())).sum(), sum = c.upkeep(PriceLevel::live);
        t.assertTrue(CultService.grant(p, false) == Refusal.NONE, "dar neprešiel");
        t.assertTrue(CultService.balance(p) == before - sum, "dar stál inú sumu");
        t.assertTrue(NpcService.city(server(t)).groups().stream().mapToLong(g -> ledger.balance(g.accountId())).sum() == homes + sum, "peniaze zmizli zo sveta");
        t.assertTrue(CultService.grant(p, true) == Refusal.NO_CRYPT, "povýšenie bez krypty");
        c.site = new Cult.Site();
        c.site.world = "minecraft:overworld";
        c.site.built = 1;
        c.taken = 1;
        t.assertTrue(CultService.grant(p, true) == Refusal.FEW, "povýšenie bez ľudí");
        people(t, c);
        long price = CultService.price(p);
        t.assertTrue(price >= PriceLevel.live(5_000) && price >= CultService.wealth(p) * 5 / 100, "cena úrovne je nízka: " + price);
        t.assertTrue(CultService.grant(p, true) == Refusal.NONE && c.level == 2, "kult nepovýšil");
        clear(t);
        t.succeed();
    }

    private static void orders(GameTestHelper t) {
        ServerPlayer p = founder(t);
        pope(t, p);
        rich(t, p, 100_000);
        Cult c = CultService.cult(server(t));
        String me = p.getUUID().toString();
        t.assertTrue(CultService.order(p, Cult.Task.FAVOUR, People.targets(server(t), c, 1).getFirst().id()) == Refusal.HANDS, "pápež pracoval sám");
        people(t, c);
        Folk.Person who = People.targets(server(t), c, 1).getFirst();
        t.assertTrue(CultService.order(p, Cult.Task.FAVOUR, who.id()) == Refusal.NONE, "príkaz neprešiel");
        t.assertTrue(CultService.order(p, Cult.Task.CALM, who.id()) == Refusal.FULL, "pápež na prvej úrovni robí dve veci naraz");
        int trust = Minds.of(server(t), who.id()).tie(me).trust;
        c.day -= 5;
        t.runAfterDelay(25, () -> {
            t.assertTrue(c.orders.isEmpty() && c.done == 1, "príkaz sa nesplnil");
            t.assertTrue(Minds.of(server(t), who.id()).tie(me).trust > trust, "nezískal ho na našu stranu");
            // Noviny Elity: číslo s hnevom zrýchli prípravu na hnev a na tajnej strane je riadok o kulte.
            EliteApi.printed(server(t), Emotion.ANGER, 2, 40, List.of(who.id()));
            t.assertTrue(c.press(Emotion.ANGER, EconomyService.day(server(t))) == 40, "EliNews kultu nepomohli");
            t.assertTrue(!EliteApi.page(server(t)).isEmpty(), "na tajnej strane chýba kult");
            clear(t);
            t.succeed();
        });
    }

    /** Zrod pápeža, trón a nočný sprievod. */
    private static void life(GameTestHelper t) {
        ServerPlayer p = founder(t);
        pope(t, p);
        ServerLevel level = t.getLevel();
        Cult c = CultService.cult(server(t));
        t.assertTrue(Crypt.found(level, c, rock(t), Direction.SOUTH) == Refusal.NONE, "krypta sa nezačala");
        c.level = 2;
        people(t, c);
        // Na diaľku: zavolať a poveriť ktoréhokoľvek člena; poverený dostane ďalší príkaz ako prvý.
        Cult.Member far = c.members.getLast();
        t.assertTrue(CultService.call(p, far.id) == Refusal.NONE && CultService.call(p, "nikto") == Refusal.NOBODY, "volanie na diaľku");
        c.favour(far.id);
        t.assertTrue(c.favoured.equals(far.id), "poverenie sa nezapísalo");
        c.favour(far.id);
        t.assertTrue(c.favoured.isEmpty(), "poverenie sa nezrušilo");
        c.rite = c.day;
        Crypt.finish(server(t), c);
        BlockPos throne = Crypt.pos(c.site, CryptPlan.THRONE);
        t.assertTrue(level.getBlockState(throne).is(CultContent.THRONE), "v sieni nie je trón");
        Vec3 in = Crypt.pos(c.site, .5, CryptPlan.FLOOR + 1, 22);
        p.snapTo(in.x, in.y, in.z);
        CryptLife.tick(server(t), c);
        t.assertTrue(c.born, "pápež sa v krypte nezrodil");
        List<Cultist> all = level.getEntitiesOfClass(Cultist.class, new AABB(throne).inflate(30));
        t.assertTrue(all.size() == 8 && all.stream().allMatch(Cultist::kneels), "pri príchode boha nekľačia: " + all.size());
        for (int i = 0; i < 8; i++) CryptLife.tick(server(t), c);
        t.assertTrue(all.stream().noneMatch(Cultist::kneels), "kľačia, aj keď boh len stojí");
        ServerPlayer other = t.makeMockServerPlayerInLevel();
        CultService.sit(other, throne, Direction.NORTH);
        t.assertTrue(!other.isPassenger(), "na trón si sadol cudzí");
        CultService.sit(p, throne, Direction.NORTH);
        CryptLife.tick(server(t), c);
        t.assertTrue(p.isPassenger() && all.stream().allMatch(Cultist::kneels), "pred trónom nekľačia");
        p.stopRiding();
        CryptLife.start(server(t), level, c);
        BlockPos door = Crypt.pos(c.site, new BlockPos(0, 1, 1));
        t.assertTrue(level.getBlockState(door).getValue(BlockStateProperties.OPEN), "sprievodu nikto neotvoril");
        for (int i = 0; i < 260; i++) CryptLife.walk(server(t), c);
        List<Cultist> walking = level.getEntitiesOfClass(Cultist.class, new AABB(throne).inflate(60)).stream().filter(b -> b.role() > 1).toList();
        t.assertTrue(walking.size() == 6, "v sprievode nie sú všetci: " + walking.size());
        for (Cultist b : walking) t.assertTrue(level.getBlockState(b.blockPosition()).getBlock() instanceof net.minecraft.world.level.block.DoorBlock || level.getBlockState(b.blockPosition().above()).getCollisionShape(level, b.blockPosition().above()).isEmpty(), "sprievod ide cez stenu " + Crypt.turn(Direction.SOUTH) + b.position().subtract(Vec3.atLowerCornerOf(door)));
        for (int i = 0; i < 500; i++) CryptLife.walk(server(t), c);
        t.assertTrue(!level.getBlockState(door).getValue(BlockStateProperties.OPEN), "dvere ostali otvorené");
        for (int i = 0; i < 6; i++) {
            Vec3 at = Crypt.pos(c.site, CryptPlan.members().get(i).x(), CryptPlan.members().get(i).y(), CryptPlan.members().get(i).z());
            t.assertTrue(walking.stream().anyMatch(b -> b.position().distanceTo(at) < .3), "miesto " + i + " ostalo prázdne");
        }
        // Denný život: v krypte nestoja ako sochy, niekto odíde zo svojho miesta a kráča, nie skáče.
        double away = 0, leap = 0;
        for (int second = 0; second < 200; second++) {
            CryptLife.tick(server(t), c);
            for (int tick = 0; tick < 20; tick++) {
                Vec3 was = walking.getFirst().position();
                CryptLife.walk(server(t), c);
                leap = Math.max(leap, walking.getFirst().position().distanceTo(was));
            }
            for (Cultist b : walking) away = Math.max(away, java.util.stream.IntStream.range(0, 6).mapToDouble(i -> b.position().distanceTo(Crypt.pos(c.site, CryptPlan.members().get(i).x(), CryptPlan.members().get(i).y(), CryptPlan.members().get(i).z()))).min().orElse(0));
        }
        t.assertTrue(away > 1.5 && leap < .2, "ľudia v krypte sa nehýbu alebo skáču: " + away + " " + leap);
        clear(t);
        CryptLife.tick(server(t), c);
        t.succeed();
    }

    /** Veriaci a fanatici cez deň chodia po meste, večer tam nie sú. */
    private static void town(GameTestHelper t) {
        ServerPlayer p = founder(t);
        pope(t, p);
        ServerLevel level = t.getLevel();
        Cult c = CultService.cult(server(t));
        t.assertTrue(Crypt.found(level, c, rock(t), Direction.SOUTH) == Refusal.NONE, "krypta sa nezačala");
        c.level = 2;
        people(t, c);
        BlockPos square = Crypt.pos(c.site, new BlockPos(60, 0, 0));
        // Ľudia kráčajú len v tikajúcich kusoch sveta.
        var chunks = java.util.stream.IntStream.range(0, 16).mapToObj(i -> new int[]{(square.getX() >> 4) - 1 + i % 4, (square.getZ() >> 4) - 1 + i / 4}).toList();
        chunks.forEach(k -> level.setChunkForced(k[0], k[1], true));
        for (int x = -13; x <= 13; x++) for (int z = -13; z <= 13; z++) level.setBlockAndUpdate(square.offset(x, 0, z), Blocks.STONE.defaultBlockState());
        p.snapTo(square.getX() + .5, square.getY() + 1, square.getZ() + .5);
        long expected = c.members.stream().filter(m -> m.rank == Cult.Rank.BELIEVER || m.rank == Cult.Rank.FANATIC).count();
        var town = new sk.realms.religion.world.TownLife();
        var area = new AABB(square).inflate(20);
        Map<UUID, Vec3> start = new HashMap<>();
        // Na cestu sa človek pýta až zo zeme, preto sa sekundy kultu posúvajú počas skutočných tikov. Čaká sa, kým niekto naozaj prejde blok;
        // na GitHube raz do tiku 160 nikto neprešiel a príčina sa nenašla, preto správa o páde opisuje stav postáv.
        boolean[] done = {false};
        for (int tick = 20; tick < 560; tick += 2) t.runAfterDelay(tick, () -> {
            if (done[0]) return;
            town.second(server(t), c, List.of(square.above()), false);
            level.getEntitiesOfClass(sk.realms.religion.content.Townsman.class, area).forEach(w -> start.putIfAbsent(w.getUUID(), w.position()));
            done[0] = t.getTick() >= 150 && level.getEntitiesOfClass(sk.realms.religion.content.Townsman.class, area).stream().anyMatch(w -> w.position().distanceTo(start.get(w.getUUID())) > 1);
            if (!done[0] && t.getTick() < 550) return;
            done[0] = true;
            var walkers = level.getEntitiesOfClass(sk.realms.religion.content.Townsman.class, area);
            t.assertTrue(walkers.size() == Math.min(expected, 8) && walkers.stream().allMatch(w -> w.person != null), "v meste nie sú veriaci: " + walkers.size() + " z " + expected);
            t.assertTrue(walkers.stream().anyMatch(w -> w.position().distanceTo(start.get(w.getUUID())) > 1), "nikto sa nepohol: " + walkers.stream().map(w -> w.tickCount + " tikov, " + (w.onGround() ? "na zemi" : "vo vzduchu") + ", " + (w.getNavigation().isDone() ? "bez cesty" : "s cestou") + ", kus sveta " + (level.isPositionEntityTicking(w.blockPosition()) ? "tiká" : "stojí")).toList());
            town.second(server(t), c, List.of(square.above()), true);
            t.assertTrue(walkers.stream().allMatch(w -> w.isRemoved()), "v noci ostali v meste");
            chunks.forEach(k -> level.setChunkForced(k[0], k[1], false));
            clear(t);
            t.succeed();
        });
    }

    /** Dar, stena vyvolených, úklon, tajný východ a list po more. */
    private static void small(GameTestHelper t) {
        ServerPlayer p = founder(t);
        pope(t, p);
        ServerLevel level = t.getLevel();
        Cult c = CultService.cult(server(t));
        t.assertTrue(Crypt.found(level, c, rock(t), Direction.SOUTH) == Refusal.NONE, "krypta sa nezačala");
        c.level = 2;
        people(t, c);
        c.rite = c.day;
        c.born = true;
        c.gifted = c.day - Cult.WEEK;
        Crypt.finish(server(t), c);
        // Dar: stojí v sieni, cudzí ho nevezme, peniaze prídu z domácností a druhýkrát už nie sú.
        BlockPos chest = Crypt.pos(c.site, CryptPlan.gift(2));
        Vec3 near = Crypt.pos(c.site, .5, CryptPlan.FLOOR + 1, 28);
        p.snapTo(near.x, near.y, near.z);
        CryptLife.tick(server(t), c);
        t.assertTrue(level.getBlockState(chest).is(CultContent.GIFT), "v sieni nie je dar");
        ServerPlayer other = t.makeMockServerPlayerInLevel();
        t.assertTrue(CultService.collect(other, chest) == 0 && level.getBlockState(chest).is(CultContent.GIFT), "dar vzal cudzí");
        long before = CultService.balance(p), all = EconomyService.state(server(t)).ledger().moneySupply(), sum = CultService.collect(p, chest);
        t.assertTrue(sum > 0 && CultService.balance(p) == before + sum, "dar neprišiel na účet: " + sum);
        t.assertTrue(EconomyService.state(server(t)).ledger().moneySupply() == all, "dar vyrobil peniaze");
        t.assertTrue(level.getBlockState(chest).isAir() && CultService.collect(p, chest) == 0, "dar sa dá vziať dvakrát");
        // Úklon: raz pri príchode, potom sa narovná a znova pozdraví, až keď boh odíde a vráti sa.
        for (int i = 0; i < 8; i++) CryptLife.tick(server(t), c);
        CryptPlan.Stand at = CryptPlan.members().get(4);
        Cultist who = level.getEntitiesOfClass(Cultist.class, new AABB(BlockPos.containing(Crypt.pos(c.site, at.x(), at.y(), at.z()))).inflate(1)).getFirst();
        who.greet(20);
        who.greet(2);
        t.assertTrue(who.bows(), "nepozdravil");
        for (int i = 0; i < 4; i++) who.greet(2);
        t.assertTrue(!who.bows(), "klania sa stále");
        // Stena vyvolených: sviečka s menom horí a po štyroch týždňoch zhasne.
        t.assertTrue(CultService.take(p, People.subjects(server(t), c, 1).getFirst().person().id()) == Refusal.NONE, "nikto na prípravu");
        c.subjects.getFirst().ready = 100;
        t.assertTrue(CultService.claim(p, c.subjects.getFirst().uuid()) == Refusal.NONE, "nedal sa vziať");
        BlockPos niche = Crypt.pos(c.site, CryptPlan.niche(0)), plate = Crypt.pos(c.site, CryptPlan.niche(0).offset(0, -1, 1));
        t.assertTrue(level.getBlockState(niche).getBlock() instanceof net.minecraft.world.level.block.CandleBlock, "na stene nie je sviečka");
        t.assertTrue(level.getBlockEntity(plate) instanceof net.minecraft.world.level.block.entity.SignBlockEntity e && !e.getFrontText().getMessage(1, false).getString().isBlank(), "pod sviečkou nie je meno");
        t.assertTrue(level.getBlockState(Crypt.pos(c.site, CryptPlan.niche(1))).isAir(), "horí sviečka navyše");
        c.dawn(c.day + Cult.BURN);
        sk.realms.religion.crypt.Wall.show(server(t), c);
        t.assertTrue(level.getBlockState(niche).isAir() && level.getBlockState(plate).isAir(), "sviečka horí navždy");
        // Tajný východ: držané tlačidlo po sadnutí nič neurobí, nový klik prenesie do chatrče.
        t.assertTrue(!CultService.leave(p), "východ funguje aj bez trónu");
        CultService.sit(p, Crypt.pos(c.site, CryptPlan.THRONE), Direction.NORTH);
        t.assertTrue(p.isPassenger() && !CultService.leave(p), "preniesol ho klik, ktorým si sadol");
        t.runAfterDelay(15, () -> {
            t.assertTrue(CultService.leave(p), "tajný východ nefunguje");
            Vec3 out = Crypt.pos(c.site, .5, 1, CryptPlan.EXIT_Z);
            t.assertTrue(!p.isPassenger() && p.position().distanceTo(out) < 1, "východ nevedie do chatrče");
            t.assertTrue(level.getBlockState(p.blockPosition()).isAir() && level.getBlockState(p.blockPosition().above()).isAir() && !level.getBlockState(p.blockPosition().below()).isAir(), "východ vedie do steny");
            sk.realms.religion.world.Mail.send(p, God.FOUNDER, List.of(net.minecraft.network.chat.Component.literal("list")));
            // V okolí môže sedieť aj mora na okne domu z inej skúšky, tá nikam neletí.
            List<Courier> moths = level.getEntitiesOfClass(Courier.class, new AABB(p.blockPosition()).inflate(30));
            Courier moth = moths.stream().filter(m -> p.getUUID().equals(m.god) && !m.perched()).findFirst().orElseThrow();
            for (int i = 0; i < 200 && !moth.delivered(); i++) moth.tick();
            t.assertTrue(moth.delivered() && moth.distanceTo(p) < 4, "mora nedoletela: " + moth.delivered() + ", ďaleko " + moth.distanceTo(p) + ", v okolí mor " + moths.size() + ", tiky " + moth.tickCount + ", preč " + moth.getRemovalReason());
            moth.discard();
            clear(t);
            CryptLife.tick(server(t), c);
            t.succeed();
        });
    }

    /** Úkryt pred cudzím, mimoriadna zbierka a spoveď. */
    private static void dark(GameTestHelper t) {
        ServerPlayer p = founder(t);
        pope(t, p);
        ServerLevel level = t.getLevel();
        Cult c = CultService.cult(server(t));
        t.assertTrue(Crypt.found(level, c, rock(t), Direction.SOUTH) == Refusal.NONE, "krypta sa nezačala");
        c.level = 2;
        people(t, c);
        c.rite = c.day;
        c.born = true;
        Crypt.finish(server(t), c);
        Vec3 in = Crypt.pos(c.site, .5, CryptPlan.FLOOR + 1, 22), out = Crypt.pos(c.site, .5, 1, -6);
        AABB hall = new AABB(BlockPos.containing(in)).inflate(16);
        p.snapTo(out.x, out.y, out.z);
        // Telo má stále UUID; kým svet neuvoľní to z krypty predošlého testu, nové sa pridá až pri ďalšej sekunde, rovnako ako v hre.
        t.startSequence().thenWaitUntil(() -> {
            if (level.getEntitiesOfClass(Cultist.class, hall).size() < 8) CryptLife.tick(server(t), c);
            t.assertTrue(level.getEntitiesOfClass(Cultist.class, hall).size() == 8, "v krypte nie sú ľudia");
        }).thenExecute(() -> strangers(t, p, c, hall, in)).thenSucceed();
    }

    private static void strangers(GameTestHelper t, ServerPlayer p, Cult c, AABB hall, Vec3 in) {
        ServerLevel level = t.getLevel();
        ServerPlayer other = t.makeMockServerPlayerInLevel();
        other.snapTo(in.x, in.y, in.z);
        CryptLife.tick(server(t), c);
        BlockPos lamp = Crypt.pos(c.site, new BlockPos(3, CryptPlan.FLOOR + 2, 33));
        t.assertTrue(c.dark && level.getEntitiesOfClass(Cultist.class, hall).isEmpty() && !level.getBlockState(lamp).getValue(BlockStateProperties.LIT), "pred cudzím sa neukryli");
        t.assertTrue(c.reports.getFirst().key.equals("stranger"), "boh o cudzom nevie");
        t.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, hall).isEmpty(), "z krypty padajú veci: " + level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, hall.inflate(20)));
        // S bohom po boku je cudzí hosť.
        p.snapTo(in.x, in.y, in.z);
        CryptLife.tick(server(t), c);
        t.assertTrue(!c.dark && level.getEntitiesOfClass(Cultist.class, hall).size() == 8 && level.getBlockState(lamp).getValue(BlockStateProperties.LIT), "po úkryte sa nerozsvietilo");
        other.discard();
        // Zbierka: peniaze hneď, vplyv o 10 % nižší, druhýkrát až o týždeň.
        long before = CultService.balance(p), all = EconomyService.state(server(t)).ledger().moneySupply();
        t.assertTrue(CultService.gather(p) == Refusal.NONE && CultService.balance(p) > before && c.influence == 90, "zbierka nevyšla");
        t.assertTrue(EconomyService.state(server(t)).ledger().moneySupply() == all, "zbierka vyrobila peniaze");
        t.assertTrue(CultService.gather(p) == Refusal.GATHERED, "zbierka dvakrát za týždeň");
        clear(t);
        CryptLife.tick(server(t), c);
    }

    /** 3. úroveň: archív pod kryptou, krycí obchod, biskup za závesom a jeho úkryt pred cudzím. */
    private static void shop(GameTestHelper t) {
        ServerPlayer p = founder(t);
        pope(t, p);
        ServerLevel level = t.getLevel();
        MinecraftServer server = server(t);
        Cult c = CultService.cult(server);
        BlockPos top = rock(t);
        t.assertTrue(Crypt.found(level, c, top, Direction.SOUTH) == Refusal.NONE, "krypta sa nezačala");
        c.level = 3;
        people(t, c);
        high(t, c);
        c.rite = c.day;
        c.born = true;
        Crypt.finish(server, c);
        t.assertTrue(c.members.size() == c.most() && c.count(Cult.Rank.BISHOP) == 1, "kult nemá biskupa: " + c.members.size());
        for (Cult.Rank r : Cult.Rank.values()) for (int n = 0; CryptPlan.place(c.level, r, n) != null; n++) free(t, level, c, CryptPlan.place(c.level, r, n));
        for (int i = 0; i < 4; i++) free(t, level, c, CryptPlan.subject(3, i));
        // Do archívu sa dá prejsť a skrine sa rozsvecujú podľa počtu tajomstiev.
        for (int x = 5; x <= 13; x++) free(t, level, c, new CryptPlan.Stand(x + .5, CryptPlan.FLOOR + 1, 31.5, 1));
        List<Folk.Person> who = People.targets(server, c, 4);
        for (Folk.Person o : who) c.learn(o.id().toString());
        sk.realms.religion.crypt.Wall.show(server, c);
        long lit = CryptPlan.SHELVES.stream().filter(x -> level.getBlockState(Crypt.pos(c.site, x)).getValue(BlockStateProperties.LIT)).count();
        t.assertTrue(lit == 2, "štyri tajomstvá majú rozsvietiť dve skrine: " + lit);
        // Obchod: nie pri krypte, inde áno; biskup tam sedí a kult zvládne tretí príkaz.
        t.assertTrue(sk.realms.religion.crypt.Shop.found(level, c, top.offset(10, 0, 0), Direction.SOUTH) == Refusal.NEAR, "obchod stojí pri krypte");
        BlockPos town = top.offset(0, 0, -70);
        for (BlockPos b : BlockPos.betweenClosed(town.offset(-8, -4, -8), town.offset(8, 0, 20))) level.setBlock(b, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        clearing(level, town.offset(-8, 1, -8), town.offset(8, 14, 20));
        t.assertTrue(c.hands() == 2, "tretí príkaz bez biskupa v meste");
        t.assertTrue(sk.realms.religion.crypt.Shop.found(level, c, town, Direction.SOUTH) == Refusal.NONE, "obchod sa nezačal");
        sk.realms.religion.crypt.Shop.finish(server, c);
        t.assertTrue(c.city.built == 1 && c.hands() == 3, "obchod nestojí");
        for (CryptPlan.Stand s : List.of(sk.realms.religion.crypt.ShopPlan.BISHOP, sk.realms.religion.crypt.ShopPlan.GUARD, sk.realms.religion.crypt.ShopPlan.SELLER)) {
            BlockPos at = BlockPos.containing(Crypt.pos(c.city, s.x(), s.y(), s.z()));
            t.assertTrue(level.getBlockState(at.above()).isAir() && level.getBlockState(at).getCollisionShape(level, at).max(Direction.Axis.Y) <= s.y() - 1 + .1, "v obchode je zlé miesto " + s + ": " + level.getBlockState(at));
        }
        // Od dverí cez uličku a záves až k stolu sa dá prejsť.
        for (int[] w : new int[][]{{0, 2}, {0, 3}, {0, 4}, {1, 4}, {2, 4}, {2, 5}, {2, 6}, {3, 6}, {3, 7}, {3, 8}, {2, 8}}) for (int y = 1; y <= 2; y++) {
            BlockPos at = Crypt.pos(c.city, new BlockPos(w[0], y, w[1]));
            var shape = level.getBlockState(at).getCollisionShape(level, at);
            t.assertTrue(shape.isEmpty() || shape.max(Direction.Axis.Y) < .1, "cesta za záves je zahradená " + w[0] + "," + w[1] + ": " + level.getBlockState(at));
        }
        // Obchod je ďaleko od testu: ľudí v ňom vidno, až keď svet začne kus mesta naozaj obsluhovať.
        List<ChunkPos> part = ChunkPos.rangeClosed(ChunkPos.containing(town.offset(-16, 0, -16)), ChunkPos.containing(town.offset(16, 0, 32))).toList();
        part.forEach(x -> level.setChunkForced(x.x(), x.z(), true));
        t.startSequence().thenWaitUntil(() -> t.assertTrue(part.stream().allMatch(x -> level.areEntitiesLoaded(x.pack()) && level.isPositionEntityTicking(x.getWorldPosition())), "mesto sa nenačítalo"))
                .thenExecute(() -> shopPeople(t, p, c, town)).thenExecute(() -> part.forEach(x -> level.setChunkForced(x.x(), x.z(), false))).thenSucceed();
    }

    /** Biskup, strážca a predavač v hotovom obchode, úkryt pred cudzím a okno s archívom. */
    private static void shopPeople(GameTestHelper t, ServerPlayer p, Cult c, BlockPos town) {
        ServerLevel level = t.getLevel();
        MinecraftServer server = server(t);
        AABB house = new AABB(Crypt.pos(c.city, new BlockPos(0, 1, 7))).inflate(9);
        Vec3 out = Crypt.pos(c.city, .5, 1, -3), in = Crypt.pos(c.city, 1.5, 1, 9);
        p.snapTo(out.x, out.y, out.z);
        sk.realms.religion.world.ShopLife.tick(server, c);
        t.assertTrue(level.getEntitiesOfClass(Cultist.class, house).size() == 2 && level.getEntitiesOfClass(VenueVisitor.class, house, x -> !(x instanceof sk.realms.religion.content.Townsman)).size() == 1, "v obchode nie je biskup, strážca a predavač: " + level.getEntities((net.minecraft.world.entity.Entity) null, house, x -> true).stream().map(x -> x.getType().toShortString() + " " + x.blockPosition().subtract(town).toShortString()).toList() + " " + c.members.stream().map(m -> m.rank + (m.silent ? " ticho" : "") + (sk.realms.religion.crypt.Shop.stand(c, m) == null ? "" : " obchod")).toList());
        ServerPlayer other = t.makeMockServerPlayerInLevel();
        other.snapTo(in.x, in.y, in.z);
        sk.realms.religion.world.ShopLife.tick(server, c);
        t.assertTrue(level.getEntitiesOfClass(Cultist.class, house).isEmpty() && level.getEntitiesOfClass(VenueVisitor.class, house, x -> !(x instanceof sk.realms.religion.content.Townsman)).size() == 1, "biskup sa pred cudzím neukryl");
        t.assertTrue(c.reports.getFirst().key.equals("stranger.shop"), "boh o cudzom v obchode nevie");
        CultService.read(other, other.blockPosition(), CultMenu.ARCHIVE);
        t.assertTrue(!(other.containerMenu instanceof CultMenu), "cudzí otvoril archív");
        other.discard();
        p.snapTo(in.x, in.y, in.z);
        sk.realms.religion.world.ShopLife.tick(server, c);
        Cultist bishop = level.getEntitiesOfClass(Cultist.class, house).stream().filter(b -> b.role() == Cult.Rank.BISHOP.ordinal()).findFirst().orElseThrow();
        CultService.speak(p, bishop);
        t.assertTrue(p.containerMenu instanceof CultMenu && CultMenu.view(p).secrets.size() == 4, "biskup neotvoril okno s archívom");
        t.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, house.inflate(6)).isEmpty(), "z obchodu padajú veci");
        clear(t);
        sk.realms.religion.world.ShopLife.tick(server, c);
        CryptLife.tick(server, c);
    }

    /** Najvyššie úrovne: kabinet kardinála, znak jeho moci, sieň zasadnutí a príkaz, ktorý zasiahne aj okolie cieľa. */
    /** Vyvolený ide do kukly, z nej je kardinál, symbiont sa dá vziať späť, kukla zhorieť a nočný obrad naladí mesto. */
    private static void inner(GameTestHelper t) {
        ServerPlayer p = founder(t);
        pope(t, p);
        ServerLevel level = t.getLevel();
        MinecraftServer server = server(t);
        Cult c = CultService.cult(server);
        Inner in = java.util.Objects.requireNonNull(c.inner());
        BlockPos top = rock(t);
        t.assertTrue(Crypt.found(level, c, top, Direction.SOUTH) == Refusal.NONE, "krypta sa nezačala");
        c.level = 4;
        people(t, c);
        Crypt.finish(server, c);
        for (int i = 0; i < Inner.COCOONS; i++) t.assertTrue(level.getBlockState(BlockPos.containing(Crypt.pos(c.site, CryptPlan.cocoon(i).x(), CryptPlan.cocoon(i).y(), CryptPlan.cocoon(i).z()))).isAir(), "kukla visí v stene");
        for (CryptPlan.Stand at : List.of(CryptPlan.kneeler(), CryptPlan.accused())) t.assertTrue(level.getBlockState(BlockPos.containing(Crypt.pos(c.site, at.x(), at.y() + 1, at.z()))).isAir(), "pred oltárom nie je miesto");
        Folk.Person who = People.subjects(server, c, 60).stream().map(People.Pick::person).filter(x -> !People.magnate(x)).findFirst().orElseThrow();
        Cult.Chosen h = new Cult.Chosen();
        h.id = who.id().toString();
        h.name = who.name();
        c.chosen.add(h);
        Refusal outside = InnerService.wrap(p, who.id());
        t.assertTrue(outside == Refusal.COME, "zakuklil mimo krypty: " + outside);
        p.setPos(Crypt.pos(c.site, .5, CryptPlan.FLOOR + 1, 24));
        t.assertTrue(InnerService.wrap(p, who.id()) == Refusal.NONE, "vyvolený nešiel do kukly");
        t.assertTrue(in.cocoon(h.id) != null && c.chosen(h.id) == null, "kukla je prázdna");
        String priest = priest(c);
        t.assertTrue(InnerService.ordain(p, priest, Cult.Power.LAW) == Refusal.NO_COCOON, "vysvätil z nezrelej kukly");
        in.cocoons.getFirst().since -= Inner.NIGHTS;
        t.assertTrue(InnerService.ordain(p, priest, Cult.Power.LAW) == Refusal.NONE && c.count(Cult.Rank.CARDINAL) == 1, "vysviacka zlyhala");
        t.assertTrue(InnerService.recall(p, UUID.fromString(priest)) == Refusal.NONE && c.count(Cult.Rank.CARDINAL) == 0 && in.cocoon(priest) != null, "symbiont sa nevrátil do kukly");
        CryptLife.tick(server, c);
        t.assertTrue(level.getEntitiesOfClass(CocoonEntity.class, new net.minecraft.world.phys.AABB(top).inflate(40)).size() == 1, "kukla v krypte nevisí");
        in.cocoons.getFirst().since -= Inner.NIGHTS;
        t.assertTrue(InnerService.burn(p, priest) == Refusal.NONE && in.cocoons.isEmpty(), "kukla nezhorela");
        clear(t);
        CryptLife.tick(server, c);
        t.succeed();
    }

    private static void council(GameTestHelper t) {
        ServerPlayer p = founder(t);
        pope(t, p);
        ServerLevel level = t.getLevel();
        MinecraftServer server = server(t);
        Cult c = CultService.cult(server);
        BlockPos top = rock(t);
        t.assertTrue(Crypt.found(level, c, top, Direction.SOUTH) == Refusal.NONE, "krypta sa nezačala");
        c.level = 5;
        people(t, c);
        Crypt.finish(server, c);
        high(t, c);
        sk.realms.religion.crypt.Wall.show(server, c);
        t.assertTrue(c.members.size() == c.most() && c.count(Cult.Rank.ARCHCARDINAL) == 1 && c.count(Cult.Rank.CARDINAL) == 4 && c.count(Cult.Rank.BISHOP) == 1, "chýba vysoká hodnosť");
        for (Cult.Rank r : Cult.Rank.values()) for (int n = 0; CryptPlan.place(c.level, r, n) != null; n++) free(t, level, c, CryptPlan.place(c.level, r, n));
        for (int i = 0; i < 6; i++) free(t, level, c, CryptPlan.subject(5, i));
        // Zo siene cez kabinet až k stolu sa dá prejsť.
        for (int x = -6; x >= -17; x--) free(t, level, c, new CryptPlan.Stand(x + .5, CryptPlan.FLOOR + 1, 31.5, 1));
        t.assertTrue(Crypt.inside(c.site, level, Crypt.pos(c.site, -21, CryptPlan.FLOOR + 1, 35)), "sieň zasadnutí nepatrí ku krypte");
        for (Cult.Power w : Cult.Power.values()) {
            CryptPlan.Stand at = CryptPlan.cardinal(5, w);
            t.assertTrue(at != null, "kardinál nemá miesto: " + w);
            if (at != null) free(t, level, c, at);
            t.assertTrue(c.holds(w) && level.getBlockState(Crypt.pos(c.site, CryptPlan.POWERS.get(w.ordinal()))).getValue(BlockStateProperties.LIT), "zle svieti znak " + w);
        }
        rich(t, p, 100_000);
        Folk.Person who = People.targets(server, c, 60).stream().filter(x -> Folk.all(server).values().stream().anyMatch(o -> !o.id().equals(x.id()) && !c.has(o.id().toString()) && o.roles().stream().anyMatch(a -> x.roles().stream().anyMatch(b -> b.place().equals(a.place()))))).findFirst().orElseThrow();
        t.assertTrue(CultService.order(p, Cult.Task.RAGE, who.id()) == Refusal.NONE, "príkaz sa nezadal");
        c.orders.getFirst().left = .5;
        c.day = EconomyService.day(server) - 1;
        CultService.daily(server);
        t.assertTrue(c.reports.stream().anyMatch(r -> r.key.equals("wide") && Integer.parseInt(r.args.get(1)) > 0), "príkaz nezasiahol okolie");
        clear(t);
        CryptLife.tick(server, c);
        t.succeed();
    }

    /** Znak pred dverami: vznikne pri dome vyhliadnutého a po troch dňoch zmizne. */
    private static void mark(GameTestHelper t) {
        ServerPlayer p = founder(t);
        pope(t, p);
        ServerLevel level = t.getLevel();
        Cult c = CultService.cult(server(t));
        // Magnát nemá vo svete telo, preto ani dom so znakom; podľa nálady po iných testoch môže byť prvý v zozname.
        Folk.Person who = People.subjects(server(t), c, 40).stream().map(People.Pick::person).filter(x -> !People.magnate(x)).findFirst().orElseThrow();
        t.assertTrue(!DoorMarks.draw(server(t), c, who.id()), "znak bez domu");
        BlockPos top = rock(t), door = top.offset(5, 1, 5);
        for (int y = 0; y < 2; y++) level.setBlock(door.above(y), Blocks.OAK_DOOR.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, y == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        // Pred dverami vedie hlinený chodník ako v každej dedine.
        for (Direction d : Direction.Plane.HORIZONTAL) level.setBlock(door.below().relative(d), Blocks.DIRT_PATH.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        VenueVisitor body = BuildingContent.VISITOR.get().create(level, EntitySpawnReason.EVENT);
        body.person = who.id();
        body.snapTo(door.getX() + 2.5, door.getY(), door.getZ() + .5);
        level.addFreshEntity(body);
        t.assertTrue(DoorMarks.draw(server(t), c, who.id()) && c.marks.size() == 1, "znak sa nenakreslil");
        BlockPos at = new BlockPos(c.marks.getFirst().x, c.marks.getFirst().y, c.marks.getFirst().z);
        t.assertTrue(level.getBlockState(at).is(CultContent.MARK) && at.distManhattan(door) == 1, "znak nie je pred dverami");
        if (level.isDarkOutside()) {
            DoorMarks.perch(server(t), c);
            t.assertTrue(level.getEntitiesOfClass(Courier.class, new AABB(door).inflate(8)).stream().filter(Courier::perched).count() == 1, "na dome nesedí mora");
        }
        long day = EconomyService.day(server(t));
        t.assertTrue(Folk.all(server(t)).keySet().stream().filter(id -> Minds.of(server(t), id).imposed(Emotion.FEAR, null, day) > 20).count() > 3, "susedia si nič nevšimli");
        c.day += Cult.MARK_DAYS;
        DoorMarks.clean(server(t), c);
        t.assertTrue(c.marks.isEmpty() && level.getBlockState(at).isAir(), "znak ostal navždy");
        body.discard();
        clear(t);
        t.succeed();
    }

    /** Kult Nekromanta: ten istý základ, vlastná podoba a duše; zakladateľov kult pri tom ostáva nedotknutý. */
    private static void necro(GameTestHelper t) {
        ServerPlayer p = founder(t);
        pope(t, p);
        ServerLevel level = t.getLevel();
        MinecraftServer server = server(t);
        Cult first = CultService.cult(server), c = CultData.get(server).cult(God.NECROMANCER.seat);
        t.assertTrue(Trial.play(p, God.NECROMANCER.seat) == Order.Refusal.NONE && CultService.cult(p) == c, "Nekromant nevelí svojmu kultu");
        t.assertTrue(CultService.found(p) == Refusal.NONE && c.pope().id.equals(Cult.popeId(4)) && c.level == 1 && first.level == 1, "Kostený pápež nevstal");
        t.assertTrue(p.getInventory().contains(s -> s.is(CultContent.SEALS.get(God.NECROMANCER.ordinal()).get())), "chýba pečať kostnice");
        BlockPos top = rock(t);
        t.assertTrue(Crypt.found(level, c, top, Direction.SOUTH) == Refusal.NONE, "kostnica sa nezačala");
        c.level = 5;
        people(t, c);
        Crypt.finish(server, c);
        BlockPos altar = Crypt.pos(c.site, new BlockPos(0, CryptPlan.FLOOR + 2, 31));
        t.assertTrue(level.getBlockState(altar).is(CultContent.ALTAR) && level.getBlockState(altar).getValue(CryptFurniture.GOD) == God.NECROMANCER.ordinal(), "oltár nepatrí Nekromantovi");
        t.assertTrue(CryptPlan.of(5, God.NECROMANCER).values().stream().noneMatch(s -> s.is(Blocks.PURPUR_BLOCK) || s.is(Blocks.AMETHYST_BLOCK) || s.is(Blocks.PURPLE_CARPET)), "v kostnici ostal purpur");
        for (Cult.Rank r : Cult.Rank.values()) for (int n = 0; CryptPlan.place(c.level, r, n) != null; n++) free(t, level, c, CryptPlan.place(c.level, r, n));
        for (int i = 0; i < 6; i++) free(t, level, c, CryptPlan.subject(5, i));

        Folk.Person sad = People.targets(server, c, 60).stream().filter(x -> !People.magnate(x)).findFirst().orElseThrow();
        Minds.impose(server, sad.id(), Emotion.SADNESS, 95, "", "", 30);
        t.assertTrue(People.subjects(server, c, 60).stream().anyMatch(x -> x.person().id().equals(sad.id())), "pápež nevidí smútiaceho");
        t.assertTrue(CultService.take(p, sad.id()) == Refusal.NONE, "príprava sa nezačala");
        t.assertTrue(CultData.get(server).taken(sad.id().toString()) && !first.has(sad.id().toString()), "človek patrí zlému kultu");
        c.subject(sad.id().toString()).ready = 100;
        Vec3 in = Crypt.pos(c.site, .5, CryptPlan.FLOOR + 1, 18.5);
        p.snapTo(in.x, in.y, in.z);
        int souls = NecroService.necro(server).souls;
        t.assertTrue(CultService.claim(p, sad.id()) == Refusal.NONE && c.pledged.containsKey(sad.id().toString()), "dušu nezasvätil");
        t.assertTrue(NecroService.necro(server).souls >= souls + 6 && Folk.find(server, sad.id()) != null, "duše neprišli, alebo človek zmizol");
        t.assertTrue(CultService.send(p, sad.id(), true) == Refusal.NONE && Minds.of(server, sad.id()).grip == null, "zasvätený sa nevrátil do života");
        int before = NecroService.necro(server).souls;
        rich(t, p, 200_000);
        Folk.Person who = People.targets(server, c, 60).getFirst();
        t.assertTrue(CultService.order(p, Cult.Task.FUNERAL, who.id()) == Refusal.NONE, "pohreb sa nedá prikázať");
        c.orders.getFirst().left = .5;
        c.day = EconomyService.day(server) - 1;
        CultService.daily(server);
        t.assertTrue(c.reports.stream().anyMatch(r -> r.key.equals("done.funeral")) && NecroService.necro(server).souls >= before + Cult.FUNERAL, "pohreb nepriniesol duše");
        // Po smrti zasväteného príde celá duša, nikdy nie vojak.
        int cage = NecroService.necro(server).cage.size(), loose = NecroService.necro(server).souls;
        CultService.lost(server, sad.id());
        t.assertTrue(!c.pledged.containsKey(sad.id().toString()) && (NecroService.necro(server).cage.size() == cage + 1 || NecroService.necro(server).souls > loose), "duša po smrti neprišla");
        var ops = com.mojang.serialization.JsonOps.INSTANCE;
        CultData back = CultData.CODEC.parse(ops, CultData.CODEC.encodeStart(ops, CultData.get(server)).getOrThrow()).getOrThrow();
        t.assertTrue(back.cult(4).members.size() == c.members.size() && back.cult(4).souls == c.souls && back.cult(0).level == 1, "kulty sa neuložili");
        CultMenu.open(p);
        t.assertTrue(p.containerMenu instanceof CultMenu && CultMenu.view(p).seat == 4, "okno neukazuje jeho kult");
        clear(t);
        CryptLife.tick(server, c);
        EliteService.dismiss(server);
        t.succeed();
    }

    /** Kult Sudcu: prisažný svedok, zmierenie skutočnou prísahou a znak, o ktorom vie okolie svedka. */
    private static void judge(GameTestHelper t) {
        ServerPlayer p = founder(t);
        ServerLevel level = t.getLevel();
        MinecraftServer server = server(t);
        Cult c = CultData.get(server).cult(God.JUDGE.seat);
        t.assertTrue(Trial.play(p, God.JUDGE.seat) == Order.Refusal.NONE && CultService.cult(p) == c, "Sudca nevelí svojmu kultu");
        t.assertTrue(CultService.found(p) == Refusal.NONE && c.pope().id.equals(Cult.popeId(1)), "Zapečatený pápež nevznikol");
        t.assertTrue(p.getInventory().contains(s -> s.is(CultContent.SEALS.get(God.JUDGE.ordinal()).get())), "chýba pečať súdnej siene");
        t.assertTrue(Crypt.found(level, c, rock(t), Direction.SOUTH) == Refusal.NONE, "sieň sa nezačala");
        c.level = 5;
        people(t, c);
        Crypt.finish(server, c);
        t.assertTrue(CryptPlan.of(5, God.JUDGE).values().stream().noneMatch(s -> s.is(Blocks.PURPUR_BLOCK) || s.is(Blocks.AMETHYST_BLOCK) || s.is(Blocks.PURPLE_CARPET) || s.is(Blocks.GOLD_BLOCK)), "v sieni je cudzí alebo drahý blok");
        for (Cult.Rank r : Cult.Rank.values()) for (int n = 0; CryptPlan.place(c.level, r, n) != null; n++) free(t, level, c, CryptPlan.place(c.level, r, n));
        for (int i = 0; i < 6; i++) free(t, level, c, CryptPlan.subject(5, i));

        List<Folk.Person> all = People.targets(server, c, 60).stream().filter(x -> !People.magnate(x) && Minds.of(server, x.id()).grip == null).toList();
        Folk.Person hurt = all.get(0), a = all.get(1), b = all.get(2);
        long day = EconomyService.day(server);
        Minds.impose(server, hurt.id(), Emotion.INJUSTICE, 95, "", "", 30);
        t.assertTrue(People.pick(server, c, hurt).emotion() == Emotion.INJUSTICE && CultService.take(p, hurt.id()) == Refusal.NONE, "pápež nevidí krivdu");
        c.subject(hurt.id().toString()).ready = 100;
        Vec3 in = Crypt.pos(c.site, .5, CryptPlan.FLOOR + 1, 18.5);
        p.snapTo(in.x, in.y, in.z);
        t.assertTrue(CultService.claim(p, hurt.id()) == Refusal.NONE && c.pledged.containsKey(hurt.id().toString()), "neprisahal");
        t.assertTrue(Minds.of(server, hurt.id()).level(Emotion.INJUSTICE, day) == 0, "krivda ho ešte ťaží");
        t.assertTrue(CultService.send(p, hurt.id(), true) == Refusal.NONE && Minds.of(server, hurt.id()).grip == null, "svedok sa nevrátil do života");

        rich(t, p, 200_000);
        Minds.edit(server, a.id()).bond(b.id().toString(), b.name(), -90, -90, day);
        t.assertTrue(CultService.order(p, Cult.Task.PEACE, a.id()) == Refusal.NONE, "zmierenie sa nedá prikázať");
        c.orders.getFirst().left = .5;
        c.day = day - 1;
        CultService.daily(server);
        t.assertTrue(c.reports.stream().anyMatch(r -> r.key.equals("done.peace")) && c.souls == 1, "nezmierili sa: " + c.reports.stream().map(r -> r.key).toList());
        Judge.Oath oath = JudgeService.judge(server).active().stream().filter(o -> o.has(a.id().toString()) && o.has(b.id().toString())).findFirst().orElse(null);
        t.assertTrue(oath != null && oath.kind == Judge.Kind.PEACE && oath.days == 28, "prísaha nie je v Sudcovej knihe");
        // Kto nemá slobodnú vôľu, neprisahá ani kultu.
        Minds.bind(server, b.id(), "niekto", "test", 0);
        t.assertTrue(JudgeService.truce(server, b, hurt, 5) == Judge.Refusal.BOUND, "ovládnutý prisahal");
        Minds.unbind(server, b.id());

        // Znak porušenia pozná svedok, hoci pri tom nebol.
        int before = Minds.of(server, hurt.id()).tie(a.id().toString()).trust;
        sk.realms.elite.api.EliteApi.marked(server, a.id().toString(), a.name());
        t.assertTrue(Minds.of(server, hurt.id()).tie(a.id().toString()).trust < before && c.reports.getFirst().key.equals("told"), "svedok o znaku nevie");
        CultService.lost(server, hurt.id());
        t.assertTrue(c.pledged.isEmpty() && c.reports.getFirst().key.equals("witness"), "mŕtvy ostal svedkom");
        CultMenu.open(p);
        t.assertTrue(p.containerMenu instanceof CultMenu && CultMenu.view(p).seat == 1, "okno neukazuje jeho kult");
        JudgeService.judge(server).oaths.remove(oath);
        clear(t);
        CryptLife.tick(server, c);
        EliteService.dismiss(server);
        t.succeed();
    }

    /** Kult Prízraka: divadlo, herec požičia tvár a kryje boha, hra očistí postavu, škandál zničí povesť cieľa. */
    private static void phantom(GameTestHelper t) {
        ServerPlayer p = founder(t);
        ServerLevel level = t.getLevel();
        MinecraftServer server = server(t);
        Cult c = CultData.get(server).cult(God.PHANTOM.seat);
        t.assertTrue(Trial.play(p, God.PHANTOM.seat) == Order.Refusal.NONE && CultService.cult(p) == c, "Prízrak nevelí svojmu kultu");
        t.assertTrue(CultService.found(p) == Refusal.NONE && c.pope().id.equals(Cult.popeId(3)), "Pápež Bez tváre nevznikol");
        t.assertTrue(p.getInventory().contains(s -> s.is(CultContent.SEALS.get(God.PHANTOM.ordinal()).get())), "chýba pečať divadla");
        t.assertTrue(Crypt.found(level, c, rock(t), Direction.SOUTH) == Refusal.NONE, "divadlo sa nezačalo");
        c.level = 5;
        people(t, c);
        Crypt.finish(server, c);
        t.assertTrue(CryptPlan.of(5, God.PHANTOM).values().stream().noneMatch(s -> s.is(Blocks.PURPUR_BLOCK) || s.is(Blocks.AMETHYST_BLOCK) || s.is(Blocks.PURPLE_CARPET)), "v divadle je cudzí blok");
        for (Cult.Rank r : Cult.Rank.values()) for (int n = 0; CryptPlan.place(c.level, r, n) != null; n++) free(t, level, c, CryptPlan.place(c.level, r, n));
        for (int i = 0; i < 6; i++) free(t, level, c, CryptPlan.subject(5, i));

        sk.realms.elite.phantom.Phantom ph = sk.realms.elite.phantom.PhantomService.phantom(server);
        List<Folk.Person> all = People.targets(server, c, 60).stream().filter(x -> !People.magnate(x) && Minds.of(server, x.id()).grip == null).toList();
        Folk.Person liar = all.get(0);
        long day = EconomyService.day(server);
        Minds.impose(server, liar.id(), Emotion.ENVY, 95, "", "", 30);
        t.assertTrue(People.pick(server, c, liar).emotion() == Emotion.ENVY && CultService.take(p, liar.id()) == Refusal.NONE, "pápež nevidí závistlivého");
        c.subject(liar.id().toString()).ready = 100;
        c.swear("00000000-0000-0000-0000-00000000000b", "Starý herec");
        Vec3 in = Crypt.pos(c.site, .5, CryptPlan.FLOOR + 1, 18.5);
        p.snapTo(in.x, in.y, in.z);
        t.assertTrue(CultService.claim(p, liar.id()) == Refusal.NONE && c.pledged.size() == 2, "herec nehrá");
        t.assertTrue(ph.torn() == sk.realms.elite.phantom.Phantom.TORN - 2 * sk.realms.elite.phantom.Phantom.COVER, "herci Prízraka nekryjú: " + ph.torn());
        t.assertTrue(Minds.of(server, liar.id()).level(Emotion.ENVY, day) == 0, "stále závidí");

        // Susedia herca si o vymyslenej postave pamätajú zlé; po hre jej zasa veria.
        String role = sk.realms.elite.api.EliteApi.roles(server).keySet().iterator().next();
        Folk.Person seen = all.stream().skip(1).filter(o -> o.roles().stream().anyMatch(r -> liar.roles().stream().anyMatch(q -> q.place().equals(r.place())))).findFirst().orElseThrow();
        Minds.edit(server, seen.id()).bond(role, "Matej Hruška", -60, -40, day);
        t.assertTrue(CultService.send(p, liar.id(), true) == Refusal.NONE && Minds.of(server, seen.id()).tie(role).trust > 0, "postava ostala s pokazenou povesťou");

        rich(t, p, 200_000);
        Folk.Person target = all.stream().skip(1).filter(o -> !o.id().equals(seen.id()) && o.roles().stream().anyMatch(r -> seen.roles().stream().anyMatch(q -> q.place().equals(r.place())))).findFirst().orElseThrow();
        t.assertTrue(CultService.order(p, Cult.Task.RAGE, target.id()) == Refusal.NOT_YOURS, "plní príkaz iného boha");
        t.assertTrue(CultService.order(p, Cult.Task.SCANDAL, target.id()) == Refusal.NONE, "škandál sa nedá prikázať");
        java.util.Map<UUID, Integer> before = new java.util.HashMap<>();
        for (Folk.Person o : all) before.put(o.id(), Minds.of(server, o.id()).tie(target.id().toString()).trust);
        c.orders.getFirst().left = .5;
        c.day = day - 1;
        CultService.daily(server);
        t.assertTrue(c.reports.stream().anyMatch(r -> r.key.equals("done.scandal")) && c.souls == 1, "škandál nebol: " + c.reports.stream().map(r -> r.key).toList());
        t.assertTrue(all.stream().filter(o -> Minds.of(server, o.id()).tie(target.id().toString()).trust <= before.get(o.id()) - 30).count() > 0, "okolie cieľu stále verí");

        sk.realms.elite.api.EliteApi.torn(server, "Matej Hruška");
        t.assertTrue(c.reports.getFirst().key.equals("torn"), "herci nehlásia strhnutú tvár");
        CultService.lost(server, liar.id());
        t.assertTrue(c.pledged.size() == 1 && ph.torn() == sk.realms.elite.phantom.Phantom.TORN - sk.realms.elite.phantom.Phantom.COVER, "mŕtvy ostal hercom");
        CultMenu.open(p);
        t.assertTrue(p.containerMenu instanceof CultMenu && CultMenu.view(p).seat == 3, "okno neukazuje jeho kult");
        c.pledged.clear();
        sk.realms.elite.phantom.PhantomService.actors(server, 0);
        clear(t);
        CryptLife.tick(server, c);
        EliteService.dismiss(server);
        t.succeed();
    }

    /** Kult Dimenzionistu: strážcovia posilnia sieť brán, pútnik zmapuje okolie a kult odlúči dvoch blízkych. */
    private static void dimen(GameTestHelper t) {
        ServerPlayer p = founder(t);
        ServerLevel level = t.getLevel();
        MinecraftServer server = server(t);
        Cult c = CultData.get(server).cult(God.DIMENSIONIST.seat);
        t.assertTrue(Trial.play(p, God.DIMENSIONIST.seat) == Order.Refusal.NONE && CultService.cult(p) == c, "Dimenzionista nevelí svojmu kultu");
        t.assertTrue(CultService.found(p) == Refusal.NONE && c.pope().id.equals(Cult.popeId(2)), "Pápež Brán nevznikol");
        t.assertTrue(p.getInventory().contains(s -> s.is(CultContent.SEALS.get(God.DIMENSIONIST.ordinal()).get())), "chýba pečať hvezdárne");
        t.assertTrue(Crypt.found(level, c, rock(t), Direction.SOUTH) == Refusal.NONE, "hvezdáreň sa nezačala");
        c.level = 5;
        people(t, c);
        Crypt.finish(server, c);
        t.assertTrue(CryptPlan.of(5, God.DIMENSIONIST).values().stream().noneMatch(s -> s.is(Blocks.PURPUR_BLOCK) || s.is(Blocks.AMETHYST_BLOCK) || s.is(Blocks.PURPLE_CARPET) || s.is(Blocks.LAPIS_BLOCK)), "v hvezdárni je cudzí alebo drahý blok");
        for (Cult.Rank r : Cult.Rank.values()) for (int n = 0; CryptPlan.place(c.level, r, n) != null; n++) free(t, level, c, CryptPlan.place(c.level, r, n));
        for (int i = 0; i < 6; i++) free(t, level, c, CryptPlan.subject(5, i));

        List<Folk.Person> all = People.targets(server, c, 60).stream().filter(x -> !People.magnate(x) && Minds.of(server, x.id()).grip == null).toList();
        Folk.Person bored = all.get(0), a = all.get(1), b = all.get(2);
        long day = EconomyService.day(server);
        Minds.impose(server, bored.id(), Emotion.FRUSTRATION, 95, "", "", 30);
        t.assertTrue(People.pick(server, c, bored).emotion() == Emotion.FRUSTRATION && CultService.take(p, bored.id()) == Refusal.NONE, "pápež nevidí nespokojného");
        c.subject(bored.id().toString()).ready = 100;
        c.swear("00000000-0000-0000-0000-00000000000a", "Starý strážca");
        Vec3 in = Crypt.pos(c.site, .5, CryptPlan.FLOOR + 1, 18.5);
        p.snapTo(in.x, in.y, in.z);
        t.assertTrue(CultService.claim(p, bored.id()) == Refusal.NONE && c.pledged.size() == 2, "strážca bránu neprijal");
        t.assertTrue(DimenService.dimen(server).strength() == Dimen.STRENGTH + 1, "dvaja strážcovia sieť neposilnili");
        t.assertTrue(Minds.of(server, bored.id()).level(Emotion.FRUSTRATION, day) == 0, "stále je nespokojný");
        int known = c.confessed.size();
        t.assertTrue(CultService.send(p, bored.id(), true) == Refusal.NONE && c.confessed.size() > known && c.confessed.size() <= known + 5, "pútnik nič nezmapoval");

        rich(t, p, 200_000);
        Minds.edit(server, a.id()).bond(b.id().toString(), b.name(), 90, 90, day);
        Minds.edit(server, b.id()).bond(a.id().toString(), a.name(), 90, 90, day);
        int was = Minds.of(server, a.id()).tie(b.id().toString()).trust, back = Minds.of(server, b.id()).tie(a.id().toString()).trust;
        t.assertTrue(CultService.order(p, Cult.Task.PEACE, a.id()) == Refusal.NOT_YOURS, "plní príkaz iného boha");
        t.assertTrue(CultService.order(p, Cult.Task.PART, a.id()) == Refusal.NONE, "odlúčenie sa nedá prikázať");
        c.orders.getFirst().left = .5;
        c.day = day - 1;
        CultService.daily(server);
        t.assertTrue(c.reports.stream().anyMatch(r -> r.key.equals("done.part")) && c.souls == 1, "neodlúčili sa: " + c.reports.stream().map(r -> r.key).toList());
        t.assertTrue(Minds.of(server, a.id()).tie(b.id().toString()).trust <= was - 40 && Minds.of(server, b.id()).tie(a.id().toString()).trust <= back - 40, "stále si veria");

        // Strážca hlási cudzieho v bráne raz za deň; po smrti strážcu sieť zoslabne.
        sk.realms.elite.api.EliteApi.crossed(server, "Hosť", "Prístav");
        sk.realms.elite.api.EliteApi.crossed(server, "Hosť", "Prístav");
        t.assertTrue(c.reports.stream().filter(r -> r.key.equals("crossed")).count() == 1, "strážca hlási zle");
        CultService.lost(server, bored.id());
        t.assertTrue(c.pledged.size() == 1 && c.reports.getFirst().key.equals("witness") && DimenService.dimen(server).strength() == Dimen.STRENGTH, "mŕtvy ostal strážcom");
        CultMenu.open(p);
        t.assertTrue(p.containerMenu instanceof CultMenu && CultMenu.view(p).seat == 2, "okno neukazuje jeho kult");
        c.pledged.clear();
        DimenService.guards(server, 0);
        clear(t);
        CryptLife.tick(server, c);
        EliteService.dismiss(server);
        t.succeed();
    }

    private static void secret(GameTestHelper t) {
        ServerPlayer p = founder(t);
        pope(t, p);
        ServerPlayer other = t.makeMockServerPlayerInLevel();
        CultMenu.open(other);
        t.assertTrue(!(other.containerMenu instanceof CultMenu), "okno kultu sa otvorilo cudziemu");
        CultMenu.View v = CultMenu.view(other);
        t.assertTrue(v.members.isEmpty() && v.level == 0, "cudzí dostal údaje o kulte");
        t.assertTrue(Guide.chapters(other).stream().noneMatch(c -> c.key().startsWith("realms_religion")), "cudzí vidí kapitolu kultu");
        t.assertTrue(Guide.chapters(p).stream().anyMatch(c -> c.key().startsWith("realms_religion")), "zakladateľ kapitolu nevidí");
        CultMenu.open(p);
        t.assertTrue(p.containerMenu instanceof CultMenu, "zakladateľ okno neotvoril");
        clear(t);
        t.succeed();
    }
}
