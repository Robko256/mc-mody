package sk.realms.religion.dev;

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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.core.TxType;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Trait;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.NpcService;
import sk.realms.elite.api.EliteApi;
import sk.realms.elite.world.EliteService;
import sk.realms.religion.RealmsReligion;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.Cult.Refusal;
import sk.realms.religion.core.CultData;
import sk.realms.religion.crypt.Crypt;
import sk.realms.religion.crypt.CryptPlan;
import sk.realms.religion.menu.CultMenu;
import sk.realms.religion.world.CultService;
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
        return p;
    }

    private static void clear(GameTestHelper t) {
        for (UUID id : Folk.all(server(t)).keySet()) {
            if (Minds.of(server(t), id).grip != null) Minds.unbind(server(t), id);
            Minds.release(server(t), id, null);
        }
        CultData.get(server(t)).reset();
        Crypt.reset();
    }

    private static Folk.Person pope(GameTestHelper t, ServerPlayer p) {
        Folk.Person who = People.popes(server(t), CultService.cult(server(t)), 4).getFirst();
        t.assertTrue(CultService.found(p, who.id()) == Refusal.NONE, "pápež sa nedal vymenovať");
        return who;
    }

    /** Skala vo výške nad testom, aby krypta neprekopala podlahu testovacieho sveta. */
    private static BlockPos rock(GameTestHelper t) {
        ServerLevel level = t.getLevel();
        BlockPos top = t.absolutePos(new BlockPos(0, 60, 0));
        for (BlockPos p : BlockPos.betweenClosed(top.offset(-14, -14, -14), top.offset(40, 0, 40))) level.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        return top;
    }

    private static void rich(GameTestHelper t, ServerPlayer p, long sum) {
        EconomyService.state(server(t)).ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, EconomyService.account(p).id(), sum)), "test", null, 0, 0);
    }

    private static void found(GameTestHelper t) {
        ServerPlayer p = founder(t);
        Folk.Person who = pope(t, p);
        Cult c = CultService.cult(server(t));
        t.assertTrue(c.level == 1 && c.pope().id.equals(who.id().toString()), "kult nevznikol");
        t.assertTrue(Minds.of(server(t), who.id()).trait(who.id(), Trait.WIT) >= 95, "pápež nie je mimoriadne bystrý");
        t.assertTrue(Minds.obeys(server(t), who.id(), p.getUUID().toString()), "pápež neposlúcha svojho boha");
        t.assertTrue(p.getInventory().contains(s -> s.is(CultContent.SEAL.get())), "chýba pečať krypty");
        t.assertTrue(CultService.found(p, who.id()) == Refusal.HAS_POPE, "dvaja pápeži");
        ServerPlayer other = t.makeMockServerPlayerInLevel();
        t.assertTrue(CultService.found(other, who.id()) == Refusal.NOT_YOURS, "kult ovládol cudzí");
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
        t.assertTrue(Crypt.found(level, top, Direction.SOUTH) == Refusal.PLACE, "krypta prekopala cudziu truhlicu");
        level.setBlock(top.offset(0, -8, 20), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        t.assertTrue(Crypt.found(level, top, Direction.SOUTH) == Refusal.NONE, "krypta sa nezačala");
        Crypt.finish(server(t));
        t.assertTrue(c.site.built == 1, "pivnica nestojí");
        for (int z = 3; z <= 12; z++) t.assertTrue(level.getBlockState(top.offset(0, 3 - z, z)).isAir() && level.getBlockState(top.offset(0, 4 - z, z)).isAir(), "schody sú zasypané pri " + z);
        c.taken = 1;
        c.grant(0, true, c.day);
        Crypt.finish(server(t));
        t.assertTrue(c.site.built == 2 && level.getBlockState(Crypt.pos(c.site, new BlockPos(0, CryptPlan.FLOOR + 2, 31))).is(CultContent.ALTAR), "v sieni chýba oltár");
        for (CryptPlan.Stand s : CryptPlan.members()) free(t, level, c, s);
        free(t, level, c, CryptPlan.pope(2));
        free(t, level, c, CryptPlan.subject(2, 0));
        free(t, level, c, CryptPlan.subject(2, 1));
        Vec3 in = Crypt.pos(c.site, .5, CryptPlan.FLOOR + 1, 20), out = Crypt.pos(c.site, .5, 1, -3);
        t.assertTrue(Crypt.inside(c.site, level, in) && !Crypt.inside(c.site, level, out), "krypta nevie, kto je dnu");
        c.influence = 50;
        Crypt.lights(server(t));
        long lit = CryptPlan.of(2).entrySet().stream().filter(e -> e.getValue().is(CultContent.CANDELABRUM)).filter(e -> level.getBlockState(Crypt.pos(c.site, e.getKey())).getValue(sk.realms.religion.content.CryptFurniture.LIT)).count();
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
        t.assertTrue(Crypt.found(t.getLevel(), top, Direction.EAST) == Refusal.NONE, "krypta na východ sa nezačala");
        Crypt.finish(server(t));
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
        Folk.Person who = People.targets(server(t), c, 1).getFirst();
        String me = p.getUUID().toString();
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
