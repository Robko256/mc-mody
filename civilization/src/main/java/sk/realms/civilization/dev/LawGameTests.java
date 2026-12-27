package sk.realms.civilization.dev;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Focus;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Law;
import sk.realms.civilization.core.Purses;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.world.CitizenEntity;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.LawService;
import sk.realms.civilization.world.MoneyService;
import sk.realms.civilization.world.WorkService;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.TxType;
import sk.realms.economy.menu.PersonMenu;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Reactions;
import sk.realms.economy.mind.Trait;
import sk.realms.economy.world.EconomyService;

/** Svedkovia a stráž (docs/civilization/38): peniaze sedia, svedok vie len to, čo videl, dohoda aj pokuta prípad uzavrú. */
final class LawGameTests {
    private LawGameTests() {
    }

    static void add(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("civ_law_pocket", () -> WorkGameTests.loud(LawGameTests::pocket));
        tests.register("civ_law_silence", () -> WorkGameTests.loud(LawGameTests::silence));
        tests.register("civ_law_guard", () -> WorkGameTests.loud(LawGameTests::guard));
        tests.register("civ_law_street", () -> WorkGameTests.loud(LawGameTests::street));
    }

    private static MinecraftServer server(GameTestHelper h) { return h.getLevel().getServer(); }

    private static Ledger ledger(GameTestHelper h) { return EconomyService.state(server(h)).ledger(); }

    /** Osada na rovine, každý človek má 400 €. */
    private static Settlement town(GameTestHelper h, UUID owner, int people) {
        WorkGameTests.ground(h, 24);
        WorkGameTests.awake(h, 24);
        Settlement s = WorkGameTests.town(h, h.absolutePos(new BlockPos(12, 2, 12)), 11, owner, people, 0);
        MoneyService.open(server(h), s);
        ledger(h).post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, Purses.treasury(s), 400L * people + 5_000)), "test", null, 0, 0);
        for (Citizen c : WorkGameTests.state(h).citizensOf(s)) h.assertTrue(Purses.gain(MoneyService.bank(server(h)), s, c, Purses.treasury(s), TxType.TRANSFER, 400, "test"), "Úspory sa nepripísali");
        return s;
    }

    private static void fund(GameTestHelper h, ServerPlayer p, long sum) {
        ledger(h).post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, EconomyService.account(p).id(), sum)), "test", null, 0, 0);
    }

    /** Telo obyvateľa na mieste (x, z), otočené k bodu. */
    private static CitizenEntity body(GameTestHelper h, Settlement s, Citizen c, double x, double z, double toX, double toZ, boolean still) {
        ServerLevel level = h.getLevel();
        if (c.body() != null && level.getEntity(c.body()) != null) level.getEntity(c.body()).discard();
        CitizenEntity e = CivContent.CITIZEN.get().create(level, EntitySpawnReason.EVENT);
        e.bind(c, s);
        BlockPos o = h.absolutePos(new BlockPos(0, 2, 0));
        float yaw = (float) Math.toDegrees(Math.atan2(x - toX, toZ - z));
        e.snapTo(o.getX() + x, o.getY(), o.getZ() + z, yaw, 0);
        e.setYHeadRot(yaw);
        e.setYBodyRot(yaw);
        e.setNoAi(still);
        c.setBody(e.getUUID());
        level.addFreshEntity(e);
        return e;
    }

    /**
     * Spustí skúšku, až keď svet telá naozaj vidí: vynútený chunk sa načíta na pozadí a kým nie je pripravený, telo v ňom nenájde nikto.
     */
    private static void seen(GameTestHelper h, Settlement s, Runnable then) {
        BlockPos o = h.absolutePos(BlockPos.ZERO), far = h.absolutePos(new BlockPos(23, 0, 23));
        boolean ready = h.getTick() >= 2;
        for (BlockPos p : BlockPos.betweenClosed(o, far)) ready &= h.getLevel().isPositionEntityTicking(p);
        // Chunk už môže tikať, a predsa svet telo ešte nevydá: čaká sa na každé.
        for (Citizen c : WorkGameTests.state(h).citizensOf(s)) ready &= c.body() == null || h.getLevel().getEntity(c.body()) != null;
        if (ready || h.getTick() > 150) then.run();
        else h.runAfterDelay(1, () -> seen(h, s, then));
    }

    private static void at(GameTestHelper h, ServerPlayer p, double x, double z, double toX, double toZ) {
        BlockPos o = h.absolutePos(new BlockPos(0, 2, 0));
        p.setPos(o.getX() + x, o.getY(), o.getZ() + z);
        float yaw = (float) Math.toDegrees(Math.atan2(x - toX, toZ - z));
        p.setYRot(yaw);
        p.setYHeadRot(yaw);
    }

    /** Peniaze všetkých zúčastnených: účet a vrecko hráča, ľudia a pokladnica. Iné testy bežia súbežne, preto nie celá kniha. */
    private static long money(GameTestHelper h, Settlement s, ServerPlayer p) {
        return ledger(h).balance(EconomyService.account(p).id()) + cash(p) + ledger(h).balance(Purses.people(s)) + ledger(h).balance(Purses.treasury(s));
    }

    private static void check(GameTestHelper h, Settlement s, ServerPlayer p, long before) {
        long sum = WorkGameTests.state(h).citizensOf(s).stream().mapToLong(Citizen::purse).sum();
        h.assertTrue(sum == ledger(h).balance(Purses.people(s)), "Podiely " + sum + ", účet " + ledger(h).balance(Purses.people(s)));
        h.assertTrue(ledger(h).checksum() == 0 && money(h, s, p) == before, "Peniaze vznikli alebo zmizli: " + before + " → " + money(h, s, p));
    }

    private static String devInfo(GameTestHelper h, Citizen c, ServerPlayer p) {
        var e = c.body() == null ? null : h.getLevel().getEntity(c.body());
        return " [" + c.job() + " " + (e == null ? "bez tela" : e.position() + " hlava " + e.getYHeadRot() + " značka " + ((CitizenEntity) e).mark() + " k hráčovi " + e.distanceTo(p) + " vidí " + ((CitizenEntity) e).hasLineOfSight(p) + " spí " + ((CitizenEntity) e).isSleeping() + " dieťa " + c.child()) + "]";
    }

    private static long cash(ServerPlayer p) {
        long n = 0;
        for (ItemStack st : p.getInventory().getNonEquipmentItems()) n += EconomyService.cashValue(st);
        return n;
    }

    private static void finish(GameTestHelper h, Settlement s) {
        LawService.cases(server(h)).removeIf(c -> c.settlement.equals(s.id().toString()));
        WorkGameTests.done(h, s);
    }

    /** Krádež: peniaze prejdú do ruky, druhýkrát v ten deň nič, svedkovia vedia len to, čo videli, a zaplatenie všetko uzavrie. */
    private static void pocket(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, UUID.randomUUID(), 4);
        List<Citizen> all = WorkGameTests.state(h).citizensOf(s);
        CitizenEntity victim = body(h, s, all.get(0), 12, 14, 12, 20, true);
        body(h, s, all.get(1), 12, 6, 12, 12, true);           // pozerá na vinníka, ten je k nemu chrbtom
        body(h, s, all.get(2), 17, 16, 12, 12, true);          // vidí mu do tváre
        body(h, s, all.get(3), 5, 12, 0, 12, true);            // stojí chrbtom
        at(h, p, 12, 12, 12, 14);
        fund(h, p, 3_000);
        long supply = money(h, s, p);
        seen(h, s, () -> {
            LawService.pocket(p, victim, true);
            long loot = cash(p);
            h.assertTrue(loot > 0 && loot == 400 - all.get(0).purse(), "V ruke " + loot + ", okradnutému ostalo " + all.get(0).purse());
            check(h, s, p, supply);
            h.assertTrue(LawService.devSight(all.get(0).id()) == Law.Sight.FACE, "Okradnutý vidí tvár");
            h.assertTrue(LawService.devSight(all.get(1).id()) == Law.Sight.COAT, "Zozadu vidno len kabát: " + LawService.devSight(all.get(1).id()));
            h.assertTrue(LawService.devSight(all.get(2).id()) == Law.Sight.FACE, "Spredu vidno tvár: " + LawService.devSight(all.get(2).id()) + devInfo(h, all.get(2), p));
            h.assertTrue(LawService.devSight(all.get(3).id()) == null, "Kto pozerá inam, nevie nič: " + LawService.devSight(all.get(3).id()) + devInfo(h, all.get(3), p));
            h.assertTrue(victim.mark() == Law.Sight.FACE.mark, "Nad okradnutým nie je oko");
            h.assertTrue(Minds.of(server(h), all.get(0).id()).memories.stream().anyMatch(m -> m.key.endsWith("robbed")), "Okradnutý si to nepamätá");
            LawService.pocket(p, victim, false);
            h.assertTrue(cash(p) == loot, "Ten istý človek sa dá okradnúť raz za deň");
            // Ospravedlnenie: zaplatí sa okradnutému a nikto za strážou nebeží.
            long wage = MoneyService.cityWage(server(h)), purse = all.get(0).purse();
            h.assertTrue(PersonMenu.open(p, all.get(2).id()) && PersonMenu.plea(p, all.get(2).id()) != null, "Karta svedka nemá čo vybaviť");
            PersonMenu.choose(p, all.get(2).id(), 0);
            h.assertTrue(all.get(0).purse() == purse + Law.amends(Law.Crime.POCKET, loot, wage), "Odškodné nedošlo: " + all.get(0).purse());
            h.assertTrue(LawService.devSight(all.get(0).id()) == null && LawService.devSight(all.get(1).id()) == null, "Svedkovia sa neupokojili");
            check(h, s, p, supply);
            finish(h, s);
        });
    }

    /** Čestný úplatok odmietne, chamtivý vezme, bojazlivý sa zľakne. */
    private static void silence(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, UUID.randomUUID(), 3);
        List<Citizen> all = WorkGameTests.state(h).citizensOf(s);
        CitizenEntity victim = body(h, s, all.get(0), 12, 14, 12, 12, true);
        body(h, s, all.get(1), 9, 14, 12, 12, true);
        body(h, s, all.get(2), 15, 14, 12, 12, true);
        for (int i = 0; i < 3; i++) {
            Minds.edit(server(h), all.get(i).id()).setTrait(Trait.HONESTY, i == 0 ? 90 : i == 1 ? 20 : 90);
            Minds.edit(server(h), all.get(i).id()).setTrait(Trait.COURAGE, i == 2 ? 15 : 90);
        }
        at(h, p, 12, 12, 12, 14);
        fund(h, p, 5_000);
        long supply = money(h, s, p);
        seen(h, s, () -> {
            LawService.struck(p, victim);
            for (Citizen c : all) h.assertTrue(LawService.devSight(c.id()) == Law.Sight.FACE, "Bitku videli všetci: " + LawService.devSight(c.id()) + ", na hlave " + p.getItemBySlot(EquipmentSlot.HEAD) + ", hráč " + p.position() + " " + p.getYHeadRot() + ", svedok " + all.indexOf(c));
            PersonMenu.open(p, all.get(0).id());
            PersonMenu.choose(p, all.get(0).id(), 1);
            PersonMenu.choose(p, all.get(0).id(), 2);
            h.assertTrue(LawService.devSight(all.get(0).id()) != null, "Poctivý a odvážny nesmie zmĺknuť");
            h.assertTrue(PersonMenu.plea(p, all.get(0).id()).choices().stream().filter(c -> c.id() > 0).noneMatch(c -> c.open()), "Odmietnutá ponuka sa dá skúsiť znova");
            PersonMenu.open(p, all.get(1).id());
            PersonMenu.choose(p, all.get(1).id(), 1);
            h.assertTrue(LawService.devSight(all.get(1).id()) == null && all.get(1).purse() > 400, "Chamtivý si peniaze nevzal");
            PersonMenu.open(p, all.get(2).id());
            PersonMenu.choose(p, all.get(2).id(), 2);
            h.assertTrue(LawService.devSight(all.get(2).id()) == null, "Bojazlivý sa nezľakol");
            h.assertTrue(Minds.of(server(h), all.get(2).id()).level(Emotion.FEAR, p.getUUID().toString(), Minds.day(server(h))) >= Reactions.AFRAID, "Bojazlivý sa ho má báť aj potom");
            check(h, s, p, supply);
            finish(h, s);
        });
    }

    /** Svedok dobehne za strážou, visí plagát, stráž hráča spozná a keď stojí, vezme si pokutu. */
    private static void guard(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, UUID.randomUUID(), 3);
        for (int x = 9; x <= 15; x++) for (int y = 2; y <= 5; y++) h.setBlock(x, y, 20, net.minecraft.world.level.block.Blocks.STONE_BRICKS);
        List<Citizen> all = WorkGameTests.state(h).citizensOf(s);
        Site post = new Site(UUID.randomUUID(), s.id(), Blueprint.of(Focus.TRADE, Blueprint.Kind.GUARDHOUSE).id(), s.center().offset(0, 0, 300), Direction.SOUTH);
        post.setState(Site.State.DONE);
        WorkGameTests.state(h).sites().add(post);
        h.assertTrue(WorkService.choose(WorkGameTests.state(h), s, all.get(2), Job.GUARD) && WorkService.choose(WorkGameTests.state(h), s, all.get(1), Job.GUARD), "Strážnik nemá miesto");
        WorkService.second(h.getLevel(), s, 1000, 0);
        CitizenEntity victim = body(h, s, all.get(0), 6, 8, 6, 6, false);
        for (int i = 1; i < 3; i++) body(h, s, all.get(i), 15 + i, 18, 18, 23, false);
        at(h, p, 6, 6, 6, 8);
        fund(h, p, 5_000);
        long supply = money(h, s, p), treasury = MoneyService.balance(server(h), s);
        seen(h, s, () -> LawService.pocket(p, victim, true));
        long[] fine = {0};
        boolean[] poster = {false};
        h.succeedWhen(() -> {
            for (Law.Case c : LawService.cases(server(h))) if (c.settlement.equals(s.id().toString())) {
                fine[0] = c.base;
                poster[0] |= c.poster != null && h.getLevel().getBlockState(BlockPos.of(c.poster)).is(CivContent.WANTED_POSTER.get());
                h.assertTrue(LawService.wanted(p, s.id()) == c, "Stráž by ho nespoznala");
                p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.LEATHER_CHESTPLATE));
                boolean hidden = LawService.wanted(p, s.id()) == null;
                p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                h.assertTrue(hidden, "Prezlečeného spoznali");
            }
            h.assertTrue(fine[0] > 0, "Svedok nedobehol: " + LawService.devSight(all.get(0).id()) + " na " + victim.position());
            h.assertTrue(poster[0], "Plagát nevisí");
            h.assertTrue(LawService.wanted(p, s.id()) == null, "Pokuta ešte nie je zaplatená" + devInfo(h, all.get(1), p) + devInfo(h, all.get(2), p));
            h.assertTrue(MoneyService.balance(server(h), s) > treasury && all.get(0).purse() >= 400, "Okradnutý má " + all.get(0).purse() + ", pokladnica " + MoneyService.balance(server(h), s));
            check(h, s, p, supply);
            LawService.cases(server(h)).removeIf(c -> c.settlement.equals(s.id().toString()));
            CivilizationService.removeSettlement(h.getLevel(), s);
        });
    }

    /** Ulica: kto verí, zakýva, kto sa bojí, cúvne, kto sa hnevá, pohrozí; cudzí nerobí nič. */
    private static void street(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        MinecraftServer server = server(h);
        long day = Minds.day(server);
        Minds.edit(server, id).setTrait(Trait.COURAGE, 50);
        h.assertTrue(Reactions.kind(Minds.of(server, id), id, "ja", false, day) == Reactions.Kind.NONE, "Cudzí nereaguje");
        h.assertTrue(Reactions.kind(Minds.of(server, id), id, "ja", true, day) == Reactions.Kind.NONE, "Odvážny sa zbrane nezľakne");
        Minds.edit(server, id).setTrait(Trait.COURAGE, 20);
        h.assertTrue(Reactions.kind(Minds.of(server, id), id, "ja", true, day) == Reactions.Kind.FEAR, "Bojazlivý sa zbrane zľakne");
        Minds.edit(server, id).bond("ja", "Ja", 40, 10, day);
        h.assertTrue(Reactions.kind(Minds.of(server, id), id, "ja", true, day) == Reactions.Kind.WAVE, "Kto verí, zakýva");
        Minds.happen(server, id, sk.realms.economy.mind.Happening.THREATENED, "ja", "Ja");
        h.assertTrue(Reactions.kind(Minds.of(server, id), id, "ja", false, day) == Reactions.Kind.FEAR, "Po vyhrážke sa bojí");
        UUID b = UUID.randomUUID();
        Minds.edit(server, b).setTrait(Trait.COURAGE, 90);
        Minds.impose(server, b, Emotion.ANGER, 80, "ja", "Ja", 2);
        h.assertTrue(Reactions.kind(Minds.of(server, b), b, "ja", false, day) == Reactions.Kind.ANGER, "Nahnevaný pohrozí");
        Minds.gone(server, id);
        Minds.gone(server, b);
        h.succeed();
    }
}
