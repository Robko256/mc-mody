package sk.realms.elite.necro;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.necro.Necro.Kind;
import sk.realms.elite.necro.Necro.Refusal;
import sk.realms.elite.necro.Necro.State;
import sk.realms.elite.necro.Necro.Unit;

/** GameTesty Nekromanta. Je vo svete jeden, preto má každý test vlastné prostredie (beží sám) a na konci po sebe uprace. */
public final class NecroGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsElite.MODID);

    static {
        TESTS.register("necro_army", () -> NecroGameTests::army);
        TESTS.register("necro_gear", () -> NecroGameTests::gear);
        TESTS.register("necro_fall", () -> NecroGameTests::fall);
        TESTS.register("necro_scythe", () -> NecroGameTests::scythe);
        TESTS.register("necro_limit", () -> NecroGameTests::limit);
    }

    private NecroGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    private static MinecraftServer server(GameTestHelper helper) { return helper.getLevel().getServer(); }

    private static Necro necro(GameTestHelper helper) { return NecroService.necro(server(helper)); }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        p.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    private static ServerPlayer appointed(GameTestHelper helper) {
        clear(helper);
        ServerPlayer p = player(helper);
        helper.assertTrue(NecroService.appoint(p) == Refusal.NONE, "Nekromant sa nedal určiť");
        return p;
    }

    private static void clear(GameTestHelper helper) {
        NecroService.dismiss(server(helper));
        Necro n = necro(helper);
        n.units.clear();
        n.cage.clear();
        n.souls = 0;
        n.command = Necro.Command.DEFEND;
        NecroService.reset();
    }

    private static void done(GameTestHelper helper) {
        clear(helper);
        helper.succeed();
    }

    private static Mob victim(GameTestHelper helper, EntityType<? extends Mob> type) {
        Mob m = helper.spawn(type, new BlockPos(2, 1, 2));
        m.setNoAi(true);
        return m;
    }

    /** Zabije bytosť a vráti jej dušu. */
    private static NecroService.Loose soul(GameTestHelper helper, Mob m) {
        int before = NecroService.souls().size();
        m.kill(helper.getLevel());
        helper.assertTrue(NecroService.souls().size() == before + 1, "po smrti neostala duša");
        return NecroService.souls().getLast();
    }

    /** Telo dostane priamo, aby test nezávisel od vyťaženia servera. */
    private static Mob soldier(GameTestHelper helper, ServerPlayer p, Kind kind) {
        Unit u = necro(helper).raise(kind, 0);
        helper.assertTrue(NecroArmy.embody(p, u, p.position().add(0, 0, 1), false), "vojak nevstal");
        return NecroArmy.loaded().stream().filter(m -> Bond.of(m).unit() == u.id).findFirst().orElseThrow();
    }

    private static long items(GameTestHelper helper, ServerPlayer p, net.minecraft.world.item.Item item) {
        long dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(16), e -> e.getItem().is(item)).size();
        return dropped + p.getInventory().countItem(item);
    }

    /** Duša kravy ide do zásoby, zo zombie vstane vojak a poslúcha len svojho pána. */
    private static void army(GameTestHelper helper) {
        ServerPlayer p = appointed(helper);
        Necro n = necro(helper);
        // Krava vstane vo vlastnom tele, jej duša sa dá aj uložiť.
        helper.assertTrue(NecroService.raise(p, soul(helper, victim(helper, EntityType.COW))) == Refusal.NONE && n.units.size() == 1 && n.units.getFirst().kind == Necro.Kind.OTHER.ordinal(), "krava mala vstať");
        clear(helper);
        p = appointed(helper);
        NecroService.Loose cow = soul(helper, victim(helper, EntityType.COW));
        helper.assertTrue(NecroService.take(p, cow) == Refusal.NONE && n.souls == 1 && NecroService.souls().isEmpty(), "duša sa neuložila");
        NecroService.Loose zombie = soul(helper, victim(helper, EntityType.ZOMBIE));
        helper.assertTrue(NecroService.raise(p, zombie) == Refusal.NONE && n.units.size() == 1 && n.souls == 1, "zombie nevstal alebo stál dušu zo zásoby");
        Mob unit = soldier(helper, p, Kind.ZOMBIE);
        helper.assertTrue(!NecroArmy.allowed(p, p) && !NecroArmy.allowed(p, unit), "vojak smie napadnúť svojich");
        unit.setTarget(p);
        helper.assertTrue(unit.getTarget() == null, "vojak si vybral cieľ sám");
        Mob enemy = victim(helper, EntityType.HUSK);
        helper.assertTrue(NecroArmy.attack(p, enemy) && unit.getTarget() == enemy, "vojak nešiel do útoku");
        float health = p.getHealth();
        p.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(unit), 5);
        helper.assertTrue(p.getHealth() == health, "vojak zranil Nekromanta");
        enemy.discard();
        done(helper);
    }

    /** Výzbroj je po celý čas len raz: v ruke, na vojakovi, v zálohe a po páde na zemi. */
    private static void gear(GameTestHelper helper) {
        ServerPlayer p = appointed(helper);
        Mob unit = soldier(helper, p, Kind.ZOMBIE);
        p.getInventory().clearContent();
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        p.setItemInHand(InteractionHand.MAIN_HAND, sword);
        helper.assertTrue(NecroArmy.equip(p, unit, p.getMainHandItem()) && items(helper, p, Items.DIAMOND_SWORD) == 0 && unit.getMainHandItem().is(Items.DIAMOND_SWORD), "meč neprešiel k vojakovi");
        Unit u = necro(helper).unit(Bond.of(unit).unit());
        NecroArmy.recall(p, u.id);
        helper.assertTrue(u.state == State.RESERVE && unit.isRemoved() && items(helper, p, Items.DIAMOND_SWORD) == 0, "odvolaný vojak stratil alebo zdvojil meč");
        helper.assertTrue(NecroArmy.embody(p, u, p.position().add(0, 0, 1), false), "vojak sa nevrátil");
        Mob again = NecroArmy.loaded().getFirst();
        helper.assertTrue(again.getMainHandItem().is(Items.DIAMOND_SWORD), "vojak sa vrátil bez meča");
        // Kópia tela zo starého uloženia sveta do hry nevstúpi.
        Mob copy = EntityType.ZOMBIE.create(helper.getLevel(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        copy.snapTo(p.getX(), p.getY(), p.getZ(), 0, 0);
        copy.setData(NecroContent.BOND, new Bond(p.getUUID(), u.id, u.body - 1, 0, 0));
        copy.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        helper.assertTrue(!helper.getLevel().addFreshEntity(copy), "staré telo vstúpilo do sveta");
        again.kill(helper.getLevel());
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(items(helper, p, Items.DIAMOND_SWORD) == 1, "po páde nie je meč práve jeden");
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(16)).forEach(ItemEntity::discard);
            done(helper);
        });
    }

    /** Padlý vojak neostaví dušu, odpočíva a zobudí ho až dosť duší. */
    private static void fall(GameTestHelper helper) {
        ServerPlayer p = appointed(helper);
        Necro n = necro(helper);
        Mob unit = soldier(helper, p, Kind.SKELETON);
        helper.assertTrue(unit.getMainHandItem().is(Items.BOW), "kostlivec nemá viazaný luk");
        unit.kill(helper.getLevel());
        helper.assertTrue(n.count(Kind.SKELETON, State.RESTING) == 1 && NecroService.souls().isEmpty(), "padlý neodpočíva alebo po ňom ostala duša");
        helper.assertTrue(NecroArmy.send(p, Kind.SKELETON) == Refusal.RESTING && NecroArmy.wake(p, Kind.SKELETON) == Refusal.NO_SOULS, "odpočívajúci vojak vstal zadarmo");
        n.souls = Necro.WAKE_COST;
        helper.assertTrue(NecroArmy.wake(p, Kind.SKELETON) == Refusal.NONE && n.souls == 0 && n.count(Kind.SKELETON, State.RESERVE) == 1, "prebudenie nefunguje");
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(items(helper, p, Items.BOW) == 0, "viazaný luk vypadol");
            done(helper);
        });
    }

    /** Kosa je jedna: nová zruší starú a v cudzej ruke nemá moc. */
    private static void scythe(GameTestHelper helper) {
        ServerPlayer p = appointed(helper), other = player(helper);
        Necro n = necro(helper);
        helper.assertTrue(p.getInventory().contains(s -> ScytheItem.valid(s, n)), "Nekromant nedostal Kosu");
        ItemStack mine = ScytheItem.make(n);
        helper.assertTrue(NecroService.call(p) == Refusal.ALREADY && NecroService.call(other) == Refusal.NOT_NECROMANCER, "Kosu dostal niekto navyše");
        other.setItemInHand(InteractionHand.MAIN_HAND, mine);
        helper.assertTrue(!NecroService.armed(other), "Kosa slúži cudziemu");
        p.getInventory().clearContent();
        helper.assertTrue(NecroService.call(p) == Refusal.TOO_SOON, "Kosa sa dá privolať dvakrát za deň");
        n.calledAt -= Necro.DAY;
        helper.assertTrue(NecroService.call(p) == Refusal.NONE && !ScytheItem.valid(mine, n), "stará Kosa ostala platná");
        helper.assertTrue(NecroService.appoint(other) == Refusal.TAKEN && NecroService.dismiss(server(helper)) == Refusal.NONE && !NecroService.is(p), "pozícia sa nedá uvoľniť");
        done(helper);
    }

    /** Strop armády platí a odvolanie všetkých ho uvoľní. */
    private static void limit(GameTestHelper helper) {
        ServerPlayer p = appointed(helper);
        Necro n = necro(helper);
        int fit = NecroConfig.personal() / Kind.WITHER_SKELETON.points;
        for (int i = 0; i < fit; i++) soldier(helper, p, Kind.WITHER_SKELETON);
        helper.assertTrue(n.room(Kind.WITHER_SKELETON, NecroConfig.personal(), NecroConfig.server(), 0) == Refusal.PERSONAL_LIMIT, "armáda prekročila strop");
        helper.assertTrue(n.room(Kind.ZOMBIE, 1000, NecroConfig.server(), NecroConfig.server()) == Refusal.SERVER_LIMIT, "neplatí spoločný strop");
        helper.assertTrue(NecroArmy.recallAll(server(helper)) == Refusal.NONE && NecroArmy.loaded().isEmpty() && n.activePoints() == 0 && n.count(Kind.WITHER_SKELETON, State.RESERVE) == fit, "vojaci sa nevrátili do zálohy");
        done(helper);
    }
}
