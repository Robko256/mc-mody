package sk.realms.elite.dev;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Util;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.world.HubService;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.astral.AstralContent;
import sk.realms.elite.astral.AstralGenerator;
import sk.realms.elite.astral.AstralService;
import sk.realms.elite.astral.ManorService;
import sk.realms.elite.astral.Meeting;
import sk.realms.elite.astral.MeetingMenu;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.core.Order;
import sk.realms.elite.trial.Trial;
import sk.realms.elite.world.EliteService;
import sk.realms.elite.world.InsectEntity;

/** GameTesty Elity. Zakladateľ je vo svete jeden, preto má každý test vlastné prostredie (beží sám) a pozíciu na konci uvoľní. */
public final class EliteGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsElite.MODID);

    static {
        TESTS.register("elite_founder", () -> EliteGameTests::founder);
        TESTS.register("elite_insect", () -> EliteGameTests::insect);
        TESTS.register("elite_cane", () -> EliteGameTests::cane);
        TESTS.register("elite_change", () -> EliteGameTests::change);
        TESTS.register("elite_secret", () -> EliteGameTests::secret);
        TESTS.register("elite_world", () -> EliteGameTests::world);
        TESTS.register("elite_name", () -> EliteGameTests::name);
        TESTS.register("elite_press", () -> EliteGameTests::press);
        TESTS.register("elite_astral", () -> EliteGameTests::astral);
        TESTS.register("elite_throne", () -> EliteGameTests::throne);
        TESTS.register("elite_vault", () -> EliteGameTests::vault);
        TESTS.register("elite_trial", () -> EliteGameTests::trial);
        TESTS.register("elite_member_look", () -> EliteGameTests::memberLook);
        TESTS.register("elite_trial_yield", () -> EliteGameTests::trialYield);
        TESTS.register("elite_meeting", () -> EliteGameTests::meeting);
        TESTS.register("elite_meeting_person", () -> EliteGameTests::meetingPerson);
        TESTS.register("elite_gear", () -> EliteGameTests::gear);
        TESTS.register("elite_portal", () -> EliteGameTests::portal);
        TESTS.register("elite_manor", () -> EliteGameTests::manor);
    }

    private EliteGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    public static MinecraftServer server(GameTestHelper helper) { return helper.getLevel().getServer(); }

    public static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 1));
        p.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    public static ServerPlayer appointed(GameTestHelper helper) {
        EliteService.dismiss(server(helper));
        ServerPlayer p = player(helper);
        helper.assertTrue(EliteService.appoint(p) == Order.Refusal.NONE, "zakladateľ sa nedal určiť");
        return p;
    }

    static InsectEntity wild(GameTestHelper helper, boolean moth) {
        InsectEntity e = (moth ? EliteContent.MOTH : EliteContent.BUTTERFLY).get().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        e.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        helper.getLevel().addFreshEntity(e);
        return e;
    }

    /** Testovací server nenačítava dimenzie z balíka dát, preto Astrál založí test, s rovnakým generátorom a typom ako v hre. */
    public static void openAstral(GameTestHelper helper) { open(helper, AstralService.ASTRAL, AstralGenerator::new); }

    static void open(GameTestHelper helper, ResourceKey<net.minecraft.world.level.Level> world, java.util.function.Function<FixedBiomeSource, net.minecraft.world.level.chunk.ChunkGenerator> generator) {
        MinecraftServer server = server(helper);
        if (server.getLevel(world) != null) return;
        try {
            var storage = MinecraftServer.class.getDeclaredField("storageSource");
            storage.setAccessible(true);
            var reg = server.registryAccess();
            var id = world.identifier();
            var type = reg.lookupOrThrow(Registries.DIMENSION_TYPE).getOrThrow(ResourceKey.create(Registries.DIMENSION_TYPE, id));
            var biome = reg.lookupOrThrow(Registries.BIOME).getOrThrow(ResourceKey.create(Registries.BIOME, id));
            var stem = new LevelStem(type, generator.apply(new FixedBiomeSource(biome)));
            var data = new DerivedLevelData(server.getWorldData(), server.getWorldData().overworldData());
            server.forgeGetWorldMap().put(world, new ServerLevel(server, Util.backgroundExecutor(), (LevelStorageSource.LevelStorageAccess) storage.get(server), data, world, stem, false, 0, java.util.List.of(), false));
            server.markWorldsDirty();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public static void done(GameTestHelper helper) {
        EliteService.dismiss(server(helper));
        EliteService.reset();
        // Pávie koleso trvá aj po teste: tvory ďalšieho testu by kľačali a nikoho nezranili.
        sk.realms.elite.reign.ReignService.reset();
        helper.succeed();
    }

    /** Do Astrálu smie len člen Elity; brána ho vráti presne tam, odkiaľ prišiel. Ostrov má sieň, stôl a šesť kresiel. */
    private static void astral(GameTestHelper helper) {
        openAstral(helper);
        ServerPlayer f = appointed(helper), other = player(helper);
        var home = f.level();
        var from = f.position();
        helper.assertTrue(!AstralService.cross(other) && other.level() == home, "cudzí hráč vošiel do Astrálu");
        helper.assertTrue(AstralService.cross(f) && AstralService.inside(f), "zakladateľ sa do Astrálu nedostal");
        ServerLevel astral = f.level();
        helper.assertTrue(astral.getBlockState(AstralService.THRONE).is(AstralContent.THRONE), "v sieni nie je trón");
        int chairs = 0, tables = 0;
        for (BlockPos p : BlockPos.betweenClosed(-12, 131, -30, 12, 131, -6)) {
            if (astral.getBlockState(p).is(AstralContent.CHAIR)) chairs++;
            if (astral.getBlockState(p).is(AstralContent.TABLE)) tables++;
        }
        helper.assertTrue(chairs == 6 && tables == 1, "v sieni je " + chairs + " kresiel a " + tables + " stolov");
        helper.assertTrue(astral.getBlockState(new BlockPos(0, 108, 88)).isSolid() && astral.getBlockState(new BlockPos(0, 109, 88)).isAir(), "plošina na konci mosta nie je voľná");
        // Popri moste a v lodi stojí každý akuma a každý amok práve raz.
        java.util.List<sk.realms.elite.core.Kind> kinds = new java.util.ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(-18, 105, -36, 18, 122, 100)) if (astral.getBlockState(p).is(AstralContent.STATUE)) kinds.add(sk.realms.elite.astral.StatueBlock.kind(astral.getBlockState(p)));
        int all = sk.realms.elite.core.Akuma.values().length + sk.realms.elite.core.Senti.values().length;
        helper.assertTrue(kinds.size() == all && new java.util.HashSet<>(kinds).size() == all, "sôch je " + kinds.size() + ", rôznych " + new java.util.HashSet<>(kinds).size());
        helper.assertTrue(EliteService.shown(f) == Order.SPIRIT && EliteService.spirit(f, 2) == Order.Refusal.NONE && EliteService.shown(f) == Order.SPIRIT + 2 && EliteService.spirit(f, 3) != Order.Refusal.NONE, "astrálna podoba sa neukázala alebo nezmenila");
        helper.assertTrue(AstralService.cross(f) && f.level() == home && f.position().distanceTo(from) < 0.1, "návrat neviedol na pôvodné miesto");
        helper.assertTrue(EliteService.shown(f) == -1, "astrálna podoba ostala aj mimo Astrálu");
        done(helper);
    }

    /** Smrť zakladateľa: nič nestratí a preberie sa na tróne. Kto zakladateľ nie je, zomrie ako vždy. */
    private static void throne(GameTestHelper helper) {
        openAstral(helper);
        ServerPlayer f = appointed(helper), other = player(helper);
        f.giveExperienceLevels(7);
        f.getInventory().add(new ItemStack(net.minecraft.world.item.Items.DIAMOND, 5));
        for (ServerPlayer p : new ServerPlayer[] {f, other}) {
            p.setHealth(0);
            p.die(p.damageSources().genericKill());
        }
        helper.assertTrue(f.isAlive() && f.getHealth() == f.getMaxHealth() && !other.isAlive(), "smrť zakladateľa alebo cudzieho hráča dopadla inak");
        AstralService.tick(server(helper));
        helper.assertTrue(AstralService.inside(f) && f.blockPosition().closerThan(AstralService.THRONE, 4), "zakladateľ sa neprebral na tróne");
        helper.assertTrue(f.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) == 5 && f.experienceLevel == 7, "zakladateľ smrťou niečo stratil");
        done(helper);
    }

    /** Rezidencia: socha sa klikom prebudí, výťah vyvezie Argosa cez všetky tri podlažia, cudzí hráč nič nerozbije a obsah starého trezora prejde do knižnice. */
    private static void vault(GameTestHelper helper) {
        openAstral(helper);
        ServerPlayer f = appointed(helper), other = player(helper);
        AstralService.cross(f);
        ServerLevel astral = f.level();
        BlockPos lift = new BlockPos(0, 109, -30), wall = new BlockPos(0, 108, -10);
        other.teleportTo(astral, 0.5, 109, -10, java.util.Set.of(), 0, 0, true);
        helper.assertTrue(!other.gameMode.destroyBlock(wall) && !astral.getBlockState(wall).isAir(), "cudzí hráč rozbil rezidenciu");
        BlockPos statue = java.util.stream.StreamSupport.stream(BlockPos.betweenClosed(-14, 109, 4, 14, 114, 78).spliterator(), false).filter(p -> astral.getBlockState(p).is(AstralContent.STATUE)).findFirst().orElseThrow().immutable();
        helper.assertTrue(astral.getBlockEntity(statue) instanceof sk.realms.elite.astral.StatueEntity, "socha nemá telo");
        click(astral, f, statue);
        var old = AstralContent.VAULT.get().defaultBlockState();
        BlockPos at = new BlockPos(0, 102, -64);
        astral.setBlock(at, old, 2);
        ((net.minecraft.world.Container) astral.getBlockEntity(at)).setItem(3, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));
        var chunk = astral.getChunkAt(at);
        chunk.setData(AstralContent.ISLAND_VERSION, 4);
        sk.realms.elite.astral.IslandUpgrade.review(astral, chunk);
        int found = 0;
        for (BlockPos p : BlockPos.betweenClosed(-15, 123, -34, -7, 128, -34)) if (astral.getBlockEntity(p) instanceof net.minecraft.world.Container c) found += c.countItem(net.minecraft.world.item.Items.DIAMOND);
        helper.assertTrue(found == 7 && !astral.getBlockState(at).is(AstralContent.VAULT), "obsah starého trezora neprešiel do knižnice: " + found + " " + astral.getBlockState(at));
        var m = (sk.realms.elite.home.MotorEntity) astral.getBlockEntity(lift);
        f.teleportTo(astral, 0.5, 109, -28.5, java.util.Set.of(), 0, 0, true);
        helper.startSequence().thenIdle(5).thenExecute(() -> f.teleportTo(astral, 0.5, 109, -29.5, java.util.Set.of(), 0, 0, true)).thenIdle(3).thenExecute(() -> {
            helper.assertTrue(m.floors() == 3, "výťah nemá tri podlažia: " + m.floors());
            m.go(14);
        }).thenWaitUntil(() -> helper.assertTrue(m.at() == 14 && !m.moving() && Math.abs(f.getY() - 123) < 0.6, "výťah nedošiel na súkromné poschodie: " + m.at() + " " + f.getY())).thenExecute(() -> m.go(22)).thenWaitUntil(() -> helper.assertTrue(m.at() == 22 && !m.moving() && Math.abs(f.getY() - 131) < 0.6, "výťah nedošiel do Siene siedmich: " + m.at() + " " + f.getY())).thenExecute(() -> {
            EliteService.dismiss(server(helper));
            EliteService.reset();
        }).thenSucceed();
    }

    /** Zakladateľ je jeden, palicu dostane až s premenou a druhého hráča server odmietne. */
    private static void founder(GameTestHelper helper) {
        ServerPlayer first = appointed(helper), second = player(helper);
        Order o = EliteService.order(server(helper));
        helper.assertTrue(o.isFounder(first.getUUID()) && !first.getInventory().contains(EliteService::gear), "zakladateľ nemá pozíciu alebo má palicu bez premeny");
        helper.assertTrue(EliteService.appoint(second) == Order.Refusal.TAKEN && EliteService.appoint(first) == Order.Refusal.ALREADY, "druhý zakladateľ prešiel");
        helper.assertTrue(o.seats.size() == Order.SEATS && o.seats.subList(1, Order.SEATS).stream().allMatch(String::isEmpty), "ostatné pozície nie sú voľné");
        helper.assertTrue(EliteService.change(second) == Order.Refusal.NOT_FOUNDER && !EliteService.touch(second, wild(helper, true)), "cudzí hráč použil moc zakladateľa");
        done(helper);
    }

    /** Dotyk zakladateľa premení divý hmyz na jeho; cudzí hráč ho nepremení ani nevezme. */
    private static void insect(GameTestHelper helper) {
        ServerPlayer f = appointed(helper), other = player(helper);
        InsectEntity moth = wild(helper, true), butterfly = wild(helper, false);
        helper.assertTrue(!EliteService.touch(other, moth) && !moth.owned(), "cudzí hráč premenil moru");
        helper.assertTrue(EliteService.touch(f, moth) && moth.owned() && f.getUUID().equals(moth.owner()), "mora sa nepremenila");
        EliteService.touch(f, butterfly);
        helper.assertTrue(!butterfly.owned() && butterfly.isAlive(), "motýľ sa dal premeniť, hoci patria už len mory");
        helper.assertTrue(EliteService.member(f).changed == 1 && moth.isPersistenceRequired(), "premena sa nezapísala");
        helper.assertTrue(!EliteService.touch(other, moth) && moth.isAlive(), "cudzí hráč vzal premenenú moru");
        moth.discard();
        butterfly.discard();
        done(helper);
    }

    /** Palica unesie tri kusy, štvrtý ostane vonku; vypustený kus je rovnakého druhu a patrí zakladateľovi. */
    private static void cane(GameTestHelper helper) {
        ServerPlayer f = appointed(helper);
        f.getInventory().setSelectedSlot(0);
        f.getInventory().clearContent();
        f.getInventory().setItem(0, new ItemStack(EliteContent.CANE.get()));
        InsectEntity[] all = {wild(helper, true), wild(helper, true), wild(helper, true), wild(helper, true)};
        for (InsectEntity e : all) EliteService.touch(f, e);
        for (InsectEntity e : all) EliteService.touch(f, e);
        Order.Member m = EliteService.member(f);
        helper.assertTrue(m.cane.equals(java.util.List.of(Order.MOTH, Order.MOTH, Order.MOTH)), "v palici nie sú tri kusy: " + m.cane);
        helper.assertTrue(all[3].isAlive() && !all[2].isAlive(), "štvrtý kus zmizol alebo tretí ostal vonku");
        InsectEntity out = EliteService.release(f);
        helper.assertTrue(out != null && out.kind() == Order.MOTH && out.owned() && m.cane.size() == 2, "vypustenie zlyhalo");
        f.getInventory().clearContent();
        EliteService.touch(f, all[3]);
        helper.assertTrue(all[3].isAlive() && m.cane.size() == 2, "hmyz vošiel do palice bez palice v ruke");
        EliteService.release(f).discard();
        EliteService.release(f).discard();
        helper.assertTrue(EliteService.release(f) == null, "prázdna palica niečo vypustila");
        out.discard();
        all[3].discard();
        done(helper);
    }

    /** Premena trvá, podoba sa vymení uprostred, magická podoba pridá silu a druhá premena vráti civil. */
    private static void change(GameTestHelper helper) {
        ServerPlayer f = appointed(helper);
        double base = f.getAttributeValue(Attributes.MAX_HEALTH);
        helper.assertTrue(EliteService.change(f) == Order.Refusal.NONE && EliteService.change(f) == Order.Refusal.BUSY, "premena sa nespustila alebo beží dvakrát");
        helper.assertTrue(!EliteService.magic(f), "podoba sa vymenila hneď");
        helper.runAfterDelay(EliteService.CHANGE_TICKS + 4, () -> {
            helper.assertTrue(EliteService.magic(f) && f.getAttributeValue(Attributes.MAX_HEALTH) == base + 20, "magická podoba nepridala silu");
            helper.assertTrue(EliteService.look(f, 0) == Order.Refusal.NONE && EliteService.look(f, 1) != Order.Refusal.NONE, "výber podoby");
            helper.assertTrue(EliteService.change(f) == Order.Refusal.NONE, "návrat sa nespustil");
            helper.runAfterDelay(EliteService.CHANGE_TICKS + 4, () -> {
                helper.assertTrue(!EliteService.magic(f) && f.getAttributeValue(Attributes.MAX_HEALTH) == base, "civil nevrátil silu");
                done(helper);
            });
        });
    }

    /** Kto do Elity nepatrí, nevidí jej kapitolu ani položku v hlavnom menu. */
    private static void secret(GameTestHelper helper) {
        ServerPlayer f = appointed(helper), other = player(helper);
        helper.assertTrue(Guide.chapters(f).stream().anyMatch(c -> c.key().equals("realms_elite.guide")), "zakladateľ nevidí kapitolu");
        helper.assertTrue(Guide.chapters(other).stream().noneMatch(c -> c.key().equals("realms_elite.guide")), "cudzí hráč vidí kapitolu Elity");
        helper.assertTrue(HubService.view(f).extras.stream().anyMatch(s -> s.id().equals("realms_elite.hub")), "zakladateľ nevidí okno");
        helper.assertTrue(HubService.view(other).extras.stream().noneMatch(s -> s.id().equals("realms_elite.hub")), "cudzí hráč vidí okno Elity");
        done(helper);
    }

    /** Amok prinesie miestu pokoj, akuma strach; hmyz sa minie, vplyv drží len jeden a cudzí hráč nepohne ničím. */
    private static void world(GameTestHelper helper) {
        ServerPlayer f = appointed(helper), other = player(helper);
        MinecraftServer server = server(helper);
        Order o = EliteService.order(server);
        o.sways.clear();
        java.util.List<sk.realms.elite.world.Influence.Place> places = sk.realms.elite.world.Influence.places(server);
        sk.realms.elite.world.Influence.Place city = places.stream().filter(p -> p.type().equals(sk.realms.elite.world.Influence.CITY)).findFirst().orElse(null);
        helper.assertTrue(city != null && city.people() > 0 && city.kind() < 0, "mesto s mešťanmi nie je medzi miestami: " + places);
        helper.assertTrue(sk.realms.elite.world.Influence.sway(f, city.key(), Order.MOTH) == sk.realms.elite.world.Influence.Refusal.NO_INSECT, "strach bez mory v palici");
        o.store(f.getUUID(), Order.MOTH);
        o.store(f.getUUID(), Order.MOTH);
        helper.assertTrue(sk.realms.elite.world.Influence.sway(other, city.key(), Order.BUTTERFLY) == sk.realms.elite.world.Influence.Refusal.NOT_FOUNDER, "cudzí hráč pohol svetom");
        helper.assertTrue(sk.realms.elite.world.Influence.sway(f, sk.realms.elite.world.Influence.hash(city.key()), Order.BUTTERFLY) == sk.realms.elite.world.Influence.Refusal.NONE, "amok nevyletel");
        Order.Member m = EliteService.member(f);
        helper.assertTrue(m.cane.size() == 2 && m.swayed == 1, "amok minul moru: " + m.cane);
        sk.realms.elite.world.Influence.Place calm = sk.realms.elite.world.Influence.places(server).stream().filter(p -> p.key().equals(city.key())).findFirst().orElseThrow();
        helper.assertTrue(calm.content() >= sk.realms.elite.world.Influence.LEVEL && calm.fear() == 0 && calm.kind() == Order.BUTTERFLY && calm.daysLeft() == sk.realms.elite.world.Influence.DAYS, "mesto nemá pokoj: " + calm);
        helper.assertTrue(sk.realms.elite.world.Influence.sway(f, city.key(), Order.BUTTERFLY) == sk.realms.elite.world.Influence.Refusal.ACTIVE, "ten istý vplyv prešiel dvakrát");
        helper.assertTrue(sk.realms.elite.world.Influence.sway(f, "city:nie je", Order.MOTH) == sk.realms.elite.world.Influence.Refusal.NO_PLACE, "neznáme miesto prešlo");
        // Pokojné mesto akume nebráni: strach pokoj hneď nahradí.
        helper.assertTrue(sk.realms.elite.world.Influence.sway(f, city.key(), Order.MOTH) == sk.realms.elite.world.Influence.Refusal.NONE, "akuma nevyletela");
        sk.realms.elite.world.Influence.Place dread = sk.realms.elite.world.Influence.places(server).stream().filter(p -> p.key().equals(city.key())).findFirst().orElseThrow();
        helper.assertTrue(dread.fear() >= sk.realms.elite.world.Influence.LEVEL && dread.content() == 0 && m.cane.size() == 1, "mesto nemá strach: " + dread);
        // Okno zakladateľa miesta ukáže; upratať po sebe.
        helper.assertTrue(!sk.realms.elite.menu.EliteMenu.view(f, "").places.isEmpty(), "okno neukazuje miesta");
        for (sk.realms.economy.mind.Folk.Person p : sk.realms.economy.mind.Folk.all(server).values()) sk.realms.economy.mind.Minds.release(server, p.id(), null);
        o.sways.clear();
        done(helper);
    }

    /** Výsadné meno vo financiách má len zakladateľ a zaniká s pozíciou. */
    private static void name(GameTestHelper helper) {
        ServerPlayer f = appointed(helper), other = player(helper);
        helper.runAfterDelay(2, () -> {
            String me = f.getUUID().toString(), them = other.getUUID().toString();
            helper.assertTrue(sk.realms.economy.api.Prestige.finance(me) && sk.realms.economy.api.Prestige.trade(me), "zakladateľ nemá výsadné meno");
            helper.assertTrue(!sk.realms.economy.api.Prestige.finance(them) && !sk.realms.economy.api.Prestige.trade(them), "cudzí hráč má výsadné meno");
            helper.assertTrue(sk.realms.economy.api.Prestige.bankReputation(40, me) == sk.realms.economy.api.Prestige.BANK_FLOOR && sk.realms.economy.api.Prestige.bankReputation(40, them) == 40, "povesť banky nedrží hranicu");
            helper.assertTrue(sk.realms.economy.mind.Minds.sees(f) && !sk.realms.economy.mind.Minds.sees(other), "do ľudí nevidí len zakladateľ");
            EliteService.dismiss(server(helper));
            helper.assertTrue(!sk.realms.economy.api.Prestige.finance(me), "výsadné meno ostalo po uvoľnení pozície");
            done(helper);
        });
    }

    /** EliNews: atrament nič nestojí, nové číslo prinesie čitateľom pocit, tajnú stranu dostane len Elita a s pozíciou všetko skončí. */
    private static void press(GameTestHelper helper) {
        ServerPlayer f = appointed(helper), other = player(helper);
        MinecraftServer server = server(helper);
        Order o = EliteService.order(server);
        o.sways.clear();
        helper.assertTrue(!sk.realms.elite.world.Press.ink(f, Order.FEAR) && !sk.realms.elite.world.Press.page(f).open, "atrament bez novín");
        var eco = sk.realms.economy.world.EconomySavedData.get(server).state();
        String me = f.getUUID().toString(), account = sk.realms.economy.world.EconomyService.account(f).id();
        long day = sk.realms.economy.world.EconomyService.day(server);
        eco.ledger().post(sk.realms.economy.core.TxType.NPC_SEED, java.util.List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE, account, 500_000)), "test", null, day, 0);
        var type = sk.realms.economy.core.company.CompanyType.PUBLISHER;
        var form = sk.realms.economy.core.company.LegalForm.LLC;
        var co = eco.companies().found(new sk.realms.economy.core.company.FoundingRequest("EliNews", type, form, sk.realms.economy.core.company.OwnerKind.PLAYER, me, account, 40_000, "city", "city", "test-press"), day, 0).company();
        helper.assertTrue(co != null, "vydavateľstvo nevzniklo");
        var ctx = sk.realms.economy.world.FinanceService.ctx(server);
        var book = sk.realms.economy.world.PowerService.state(server).press;
        helper.assertTrue(book.open(ctx, co.id(), "test|0|0|0").ok(), "redakcia sa neotvorila");
        var paper = book.paper(co.id());
        java.util.Arrays.fill(paper.readers, 0.8);
        helper.assertTrue(!sk.realms.elite.world.Press.ink(other, Order.FEAR) && o.ink == Order.PLAIN, "cudzí hráč zvolil atrament");
        java.util.List<Integer> cane = java.util.List.copyOf(EliteService.member(f).cane);
        double trust = paper.trust;
        helper.assertTrue(sk.realms.elite.world.Press.ink(f, Order.FEAR) && paper.tint == -1 && paper.trust == trust && EliteService.member(f).cane.equals(cane), "atrament niečo stál");
        java.util.List<java.util.UUID> read = new java.util.ArrayList<>();
        sk.realms.elite.api.EliteApi.addPrinted((srv, emotion, days, reach, readers) -> { if (emotion == sk.realms.economy.mind.Emotion.FEAR && reach == 80) read.addAll(readers); });
        helper.assertTrue(!sk.realms.elite.api.EliteApi.ink(server, sk.realms.economy.mind.Emotion.ENVY) && sk.realms.elite.api.EliteApi.ink(server, sk.realms.economy.mind.Emotion.CONTENT) && paper.tint == 1
                && sk.realms.elite.api.EliteApi.ink(server, sk.realms.economy.mind.Emotion.FEAR) && o.ink == Order.FEAR, "atrament cez rozhranie");
        var issue = new sk.realms.economy.power.PressBook.Issue();
        issue.paper = co.id();
        issue.no = 1;
        issue.day = day;
        paper.issues.add(issue);
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(o.inked == Order.FEAR && o.inkedPeople > 0 && EliteService.member(f).inked, "číslo nikoho nevystrašilo: " + o.inked + " " + o.inkedPeople);
            var city = sk.realms.elite.world.Influence.places(server).stream().filter(p -> p.type().equals(sk.realms.elite.world.Influence.CITY)).findFirst().orElseThrow();
            helper.assertTrue(city.fear() > 0 && city.kind() < 0, "mesto necíti strach: " + city);
            helper.assertTrue(read.size() == o.inkedPeople, "rozhranie nedostalo čitateľov: " + read.size());
            var page = sk.realms.elite.world.Press.page(f);
            helper.assertTrue(page.open && page.no == 1 && page.inked == Order.FEAR && page.reach == 80, "tajná strana zakladateľa");
            helper.assertTrue(!sk.realms.elite.world.Press.page(other).open && sk.realms.elite.world.Press.page(other).company.isEmpty(), "cudzí hráč vidí tajnú stranu");
            for (sk.realms.economy.mind.Folk.Person p : sk.realms.economy.mind.Folk.all(server).values()) sk.realms.economy.mind.Minds.release(server, p.id(), null);
            EliteService.dismiss(server);
            helper.assertTrue(o.ink == Order.PLAIN && paper.tint == 0 && !sk.realms.elite.world.Press.page(f).open, "noviny ostali v moci po uvoľnení pozície");
            book.papers.remove(co.id());
            done(helper);
        });
    }

    /** Zakladateľ sa prepne na Nekromanta a späť: naraz má moc len jedného, jeho hmyz aj podoba počkajú. */
    private static void trial(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        sk.realms.elite.necro.NecroService.dismiss(server);
        ServerPlayer f = appointed(helper), other = player(helper);
        Order o = EliteService.order(server);
        double base = f.getAttributeValue(Attributes.MAX_HEALTH);
        o.store(f.getUUID(), Order.MOTH);
        o.flip(f.getUUID());
        EliteService.restore(f);
        helper.assertTrue(f.getAttributeValue(Attributes.MAX_HEALTH) == base + 20, "zakladateľ nemá magickú silu");
        int necro = Trial.NECROMANCER;
        helper.assertTrue(Trial.play(other, necro) == Order.Refusal.NOT_FOUNDER, "cudzí hráč skúša členov");
        for (int seat = 0; seat < Order.SEATS; seat++) helper.assertTrue(Trial.stage(seat) == Trial.Stage.PLAYABLE, "pozícia " + seat + " sa nedá hrať");
        helper.assertTrue(Trial.play(f, -1) == Order.Refusal.EMPTY && Trial.play(f, 99) == Order.Refusal.EMPTY, "dá sa skúšať člen, ktorý v hre nie je");
        helper.assertTrue(Trial.play(f, necro) == Order.Refusal.NONE && Trial.acts(f, necro) && !Trial.acts(f, 0), "prepnutie na Nekromanta");
        helper.assertTrue(sk.realms.elite.necro.NecroService.is(f) && f.getInventory().contains(s -> s.is(sk.realms.elite.necro.NecroContent.SCYTHE.get())), "Nekromant nemá moc alebo Kosu");
        helper.assertTrue(f.getAttributeValue(Attributes.MAX_HEALTH) == base && !EliteService.magic(f), "sila zakladateľa ostala zapnutá");
        InsectEntity moth = wild(helper, true);
        helper.assertTrue(!EliteService.touch(f, moth) && EliteService.release(f) == null && EliteService.member(f).cane.size() == 1, "moc zakladateľa počas skúšania nespí");
        helper.assertTrue(Trial.look(f) >= Order.LOOKS && Trial.color(f, necro, 1) == Order.Refusal.NONE && Trial.look(f) == Trial.LOOKS[necro][1], "farba Nekromanta");
        helper.assertTrue(EliteService.change(f) == Order.Refusal.NONE && Trial.look(f) == -1, "premena skúšaného člena na civil");
        helper.assertTrue(o.isFounder(f.getUUID()) && Trial.play(f, 0) == Order.Refusal.NONE && Trial.acts(f, 0), "návrat k zakladateľovi");
        helper.assertTrue(!sk.realms.elite.necro.NecroService.is(f) && sk.realms.elite.necro.NecroService.necro(server).id() == null, "Nekromant ostal zakladateľovi");
        helper.assertTrue(EliteService.magic(f) && f.getAttributeValue(Attributes.MAX_HEALTH) == base + 20 && EliteService.member(f).cane.size() == 1, "podoba alebo hmyz zakladateľa sa stratili");
        moth.discard();
        done(helper);
    }

    /** Keď pozíciu dostane hráč, skúšanie sa skončí a znova ju skúšať nejde; hráčova moc ostane jeho. */
    private static void trialYield(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        sk.realms.elite.necro.NecroService.dismiss(server);
        ServerPlayer f = appointed(helper), other = player(helper);
        int necro = Trial.NECROMANCER;
        helper.assertTrue(Trial.play(f, necro) == Order.Refusal.NONE, "prepnutie na Nekromanta");
        Trial.yield(server, necro, other);
        helper.assertTrue(sk.realms.elite.necro.NecroService.appoint(other) == sk.realms.elite.necro.Necro.Refusal.NONE, "hráč pozíciu nedostal");
        helper.assertTrue(Trial.acts(f, 0) && Trial.play(f, necro) == Order.Refusal.TAKEN && Trial.color(f, necro, 1) == Order.Refusal.TAKEN, "obsadená pozícia sa dá skúšať");
        // Uvoľnenie zakladateľa hráčovi nič nevezme.
        EliteService.dismiss(server);
        helper.assertTrue(sk.realms.elite.necro.NecroService.is(other), "hráč prišiel o pozíciu");
        sk.realms.elite.necro.NecroService.dismiss(server);
        done(helper);
    }

    /** Skutočný člen (nie zakladateľ) má podobu svojej pozície, kláves premeny ju prepína a uvoľnením ju stratí. */
    private static void memberLook(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        sk.realms.elite.necro.NecroService.dismiss(server);
        ServerPlayer f = appointed(helper), member = player(helper), other = player(helper);
        int necro = Trial.NECROMANCER;
        helper.assertTrue(Trial.look(member) == -1 && EliteService.change(member) == Order.Refusal.NOT_FOUNDER, "obyčajný hráč sa vie premeniť");
        helper.assertTrue(sk.realms.elite.necro.NecroService.appoint(member) == sk.realms.elite.necro.Necro.Refusal.NONE, "pozícia Nekromanta");
        int look = Trial.look(member);
        helper.assertTrue(look >= Order.LOOKS && Trial.seat(server, member.getUUID()) == necro, "člen nemá podobu svojej pozície: " + look);
        helper.assertTrue(Trial.look(f) == -1 && Trial.look(other) == -1, "podobu člena dostal niekto iný");
        EliteService.restore(member);
        helper.assertTrue(Trial.known(member) && !Trial.known(other), "okolie podobu nedostalo");
        helper.assertTrue(EliteService.change(member) == Order.Refusal.NONE && Trial.look(member) == -1, "návrat do civilu");
        helper.assertTrue(sk.realms.elite.necro.NecroService.is(member), "člen v civile prišiel o pozíciu");
        helper.assertTrue(EliteService.change(member) == Order.Refusal.NONE && Trial.look(member) == look, "premena späť");
        sk.realms.elite.necro.NecroService.dismiss(server);
        helper.assertTrue(Trial.look(member) == -1, "podoba ostala po uvoľnení pozície");
        EliteService.dismiss(server);
        done(helper);
    }

    static ServerPlayer transformed(GameTestHelper helper) {
        ServerPlayer f = appointed(helper);
        EliteService.order(server(helper)).flip(f.getUUID());
        EliteService.restore(f);
        return f;
    }

    /** Spojenie s hráčom: obaja sú sami v Astráli, zakladateľ je nezraniteľný a obaja sa vrátia presne na svoje miesto. */
    private static void meeting(GameTestHelper helper) {
        openAstral(helper);
        Meeting.reset();
        ServerPlayer f = transformed(helper), other = player(helper);
        MinecraftServer server = server(helper);
        BlockPos spot = helper.absolutePos(new BlockPos(2, 1, 2));
        other.setPos(spot.getX() + 0.3, spot.getY(), spot.getZ() + 0.7);
        var home = f.level();
        var mine = f.position();
        var theirs = other.position();
        helper.assertTrue(Meeting.begin(other, f) == Meeting.Refusal.NOT_FOUNDER, "cudzí hráč otvoril spojenie");
        helper.assertTrue(Meeting.begin(f, other) == Meeting.Refusal.NONE, "spojenie sa neotvorilo");
        helper.assertTrue(Meeting.zone(f) && Meeting.zone(other) && f.distanceTo(other) > 5 && f.distanceTo(other) < 15, "nie sú spolu na mieste spojenia");
        helper.assertTrue(f.level().getBlockState(f.blockPosition().below()).isSolid() && f.level().getBlockState(other.blockPosition().below()).isSolid(), "na mieste spojenia chýba zem");
        float health = f.getHealth();
        helper.assertTrue(!f.hurtServer(f.level(), f.damageSources().playerAttack(other), 8) && f.getHealth() == health, "zakladateľ sa dá v Astráli zraniť");
        helper.assertTrue(Meeting.begin(f, other) == Meeting.Refusal.BUSY, "dve spojenia naraz");
        Meeting.end(server);
        helper.assertTrue(f.level() == home && f.position().distanceTo(mine) < 0.1 && other.level() == home && other.position().distanceTo(theirs) < 0.1, "návrat neviedol na pôvodné miesta");
        helper.assertTrue(Meeting.begin(f, other) == Meeting.Refusal.RESTING, "ten istý hráč sa dá vtiahnuť hneď znova");
        helper.assertTrue(EliteService.order(server).origins.isEmpty() && EliteService.member(f).met, "po spojení ostal neporiadok");
        Meeting.reset();
        done(helper);
    }

    /** Spojenie s človekom sveta: príde jeho obraz, telo ostane, vnútená emócia platí a dá sa uvoľniť. */
    private static void meetingPerson(GameTestHelper helper) {
        openAstral(helper);
        Meeting.reset();
        ServerPlayer f = transformed(helper);
        MinecraftServer server = server(helper);
        InsectEntity moth = wild(helper, true);
        helper.assertTrue(Meeting.begin(f, moth) == Meeting.Refusal.NO_MIND, "do hmyzu sa dá vojsť");
        moth.discard();
        var body = sk.realms.economy.content.BuildingContent.VISITOR.get().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        body.person = sk.realms.economy.mind.Townsfolk.pick(helper.getLevel().getServer(), helper.getLevel().getRandom());
        body.snapTo(f.getX() + 1, f.getY(), f.getZ(), 0, 0);
        helper.getLevel().addFreshEntity(body);
        var who = body.person;
        helper.assertTrue(Meeting.begin(f, body) == Meeting.Refusal.NONE && who.equals(Meeting.person(f)), "spojenie s mešťanom sa neotvorilo");
        helper.assertTrue(body.isAlive() && body.level() == helper.getLevel(), "telo mešťana zmizlo zo sveta");
        MeetingMenu.impose(server, f.getUUID(), who, sk.realms.economy.mind.Emotion.CONTENT);
        MeetingMenu.View v = MeetingMenu.view(f);
        int content = sk.realms.economy.mind.Emotion.CONTENT.ordinal();
        helper.assertTrue(!v.name.isEmpty() && v.held.get(content) && v.levels.get(content) >= MeetingMenu.LEVEL, "vnútený pokoj neplatí: " + v.levels);
        sk.realms.economy.mind.Minds.release(server, who, null);
        helper.assertTrue(!MeetingMenu.view(f).held.contains(true), "emócia sa neuvoľnila");
        Meeting.end(server);
        helper.assertTrue(f.level() == helper.getLevel() && Meeting.person(f) == null, "zakladateľ sa nevrátil");
        body.discard();
        done(helper);
    }

    /** Palica a vejár prídu s premenou a bez nej zmiznú; prsteň po zrušenej službe zmizne tiež, obyčajná vec ostane. */
    private static void gear(GameTestHelper helper) {
        ServerPlayer f = appointed(helper);
        MinecraftServer server = server(helper);
        java.util.function.BooleanSupplier has = () -> f.getInventory().contains(EliteService::gear);
        helper.assertTrue(!has.getAsBoolean(), "bez premeny má palicu alebo vejár");
        f.getInventory().setItem(0, new ItemStack(net.minecraft.world.item.Items.STONE));
        EliteService.order(server).flip(f.getUUID());
        EliteService.restore(f);
        helper.assertTrue(f.getOffhandItem().is(EliteContent.FAN.get()) && f.getInventory().contains(s -> s.is(EliteContent.CANE.get())), "premena nedala palicu a vejár");
        EliteService.order(server).flip(f.getUUID());
        EliteService.restore(f);
        helper.assertTrue(!has.getAsBoolean() && f.getInventory().contains(s -> s.is(net.minecraft.world.item.Items.STONE)), "po návrate mu palica alebo vejár ostali");
        var link = new sk.realms.elite.reign.AnchorItem.Link(999_999, 1);
        ItemStack ring = new ItemStack(EliteContent.RING.get()), sword = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
        ring.set(sk.realms.elite.reign.ReignContent.LINK.get(), link);
        sword.set(sk.realms.elite.reign.ReignContent.LINK.get(), link);
        helper.assertTrue(sk.realms.elite.reign.ReignService.fade(server, ring) && ring.isEmpty(), "prsteň po službe ostal");
        helper.assertTrue(!sk.realms.elite.reign.ReignService.fade(server, sword) && !sword.has(sk.realms.elite.reign.ReignContent.LINK.get()) && !sword.isEmpty(), "meč neostal obyčajným mečom");
        done(helper);
    }

    /** Portál sa otáča s domom a kto doň vojde, je na Dvore Siedmich. */
    private static void portal(GameTestHelper helper) {
        openAstral(helper);
        ServerPlayer f = appointed(helper);
        var gate = sk.realms.elite.astral.AstralContent.GATE.get().defaultBlockState();
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        for (net.minecraft.world.level.block.Rotation r : net.minecraft.world.level.block.Rotation.values()) {
            boolean side = r == net.minecraft.world.level.block.Rotation.CLOCKWISE_90 || r == net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90;
            helper.assertTrue(gate.rotate(helper.getLevel(), at, r) == (side ? gate.cycle(sk.realms.elite.astral.AstralBlocks.Gate.AXIS) : gate), "portál sa neotočil: " + r);
        }
        gate.entityInside(helper.getLevel(), at, f, net.minecraft.world.entity.InsideBlockEffectApplier.NOOP, true);
        helper.succeedWhen(() -> {
            helper.assertTrue(sk.realms.elite.astral.AstralService.inside(f), "portál nikam nevedie: " + f.level().dimension().identifier() + ", " + f.position() + ", člen " + EliteService.order(server(helper)).seats.contains(f.getUUID().toString()) + ", svet " + (server(helper).getLevel(AstralService.ASTRAL) != null) + ", žije " + f.isAlive() + "/" + f.isRemoved() + ", od " + sk.realms.elite.astral.AstralService.passed(f));
            EliteService.dismiss(server(helper));
            EliteService.reset();
        });
    }

    /** Dom vo svete ľudí: postaví sa, všetko v ňom funguje, chráni sa pred cudzími a po zbúraní je terén ako predtým. */
    private static void manor(GameTestHelper helper) {
        ServerPlayer f = transformed(helper), other = player(helper);
        MinecraftServer server = server(helper);
        ServerLevel level = helper.getLevel();
        // Oddych mocí a amoky z predošlých testov by zvonček nenechali zavolať svojho amoka.
        var reign = sk.realms.elite.reign.ReignService.reign(server);
        for (var old : java.util.List.copyOf(reign.servants)) sk.realms.elite.reign.ReignService.end(server, old, new java.util.HashMap<>());
        java.util.Arrays.fill(reign.flock.rest, 0);
        // Vysoko nad ostatnými testami, na vlastnej kamennej doske.
        BlockPos at = helper.absolutePos(BlockPos.ZERO).atY(level.getMaxY() - 60);
        for (int x = -3; x <= 3; x++) for (int z = -1; z <= 7; z++) {
            // Stavba trvá chvíľu, kraj pozemku sa dovtedy nesmie uvoľniť z pamäte.
            level.setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, true);
            level.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
        }
        var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-46, -1, 0), at.offset(46, -1, 104))) level.setBlock(p, stone, 2);
        f.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        f.setYRot(0);
        helper.assertTrue(ManorService.toggle(other) == ManorService.Refusal.NOT_FOUNDER, "cudzí hráč postavil dom");
        ManorService.Refusal r = ManorService.toggle(f);
        helper.assertTrue(r == ManorService.Refusal.NONE, "dom sa nezačal stavať: " + r);
        Order o = EliteService.order(server);
        helper.assertTrue(ManorService.toggle(f) == ManorService.Refusal.BUSY, "rozostavaný dom sa dal zbúrať");
        java.util.function.Function<int[], BlockPos> spot = p -> ManorService.spot(server, p[0], p[1], p[2]);
        java.util.function.BiConsumer<ServerPlayer, int[]> stand = (p, q) -> {
            BlockPos b = spot.apply(q);
            p.setPos(b.getX() + 0.5, b.getY(), b.getZ() + 0.5);
        };
        BlockPos[] shelf = new BlockPos[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(o.manor != null && o.manor.layer < 0, "dom ešte nestojí")).thenExecute(() -> {
            BlockPos portal = spot.apply(new int[] {-7, 115, 0});
            helper.assertTrue(level.getBlockState(portal).is(sk.realms.elite.astral.AstralContent.GATE), "v streche nie je portál: " + level.getBlockState(portal));
            BlockPos wall = spot.apply(new int[] {18, 102, -10});
            helper.assertTrue(!level.getBlockState(wall).isAir() && !other.gameMode.destroyBlock(wall) && !level.getBlockState(wall).isAir(), "cudzí hráč rozbil dom");
            stand.accept(f, new int[] {0, 101, 33});
        }).thenWaitUntil(() -> {
            // Argos stojí pred bránou, tá sa mu otvorí a cesta je voľná.
            net.minecraft.world.level.block.state.BlockState gate = level.getBlockState(spot.apply(new int[] {0, 101, 30}));
            helper.assertTrue(gate.is(sk.realms.elite.home.HomeContent.GATE) && gate.getValue(sk.realms.elite.home.MotorBlock.OPEN), "brána sa neotvorila: " + gate);
            helper.assertTrue(level.getBlockState(spot.apply(new int[] {2, 102, 30})).getCollisionShape(level, BlockPos.ZERO).isEmpty(), "v bráne niečo stojí");
        }).thenExecute(() -> {
            // Každá zo šestnástich vecí stojí na polici; vezme sa do ruky a pierko do nej vletí.
            java.util.List<BlockPos> all = new java.util.ArrayList<>();
            BlockPos a = spot.apply(new int[] {-18, 112, -12}), b = spot.apply(new int[] {18, 132, 12});
            for (BlockPos p : BlockPos.betweenClosed(a, b)) if (level.getBlockState(p).is(sk.realms.elite.home.HomeContent.RELICS)) all.add(p.immutable());
            helper.assertTrue(all.stream().map(p -> level.getBlockState(p).getValue(sk.realms.elite.home.RelicShelf.N)).distinct().count() == 16, "na policiach nie je šestnásť predmetov: " + all.size());
            shelf[0] = all.stream().filter(p -> level.getBlockState(p).getValue(sk.realms.elite.home.RelicShelf.N) == sk.realms.elite.home.Relic.BELL.ordinal()).findFirst().orElseThrow();
            f.getInventory().setItem(f.getInventory().getSelectedSlot(), ItemStack.EMPTY);
            stand.accept(f, new int[] {0, 115, 0});
            click(level, f, shelf[0]);
            helper.assertTrue(f.getMainHandItem().getItem() instanceof sk.realms.elite.home.RelicItem && level.getBlockState(shelf[0]).getValue(sk.realms.elite.home.RelicShelf.TAKEN), "predmet z police nie je v ruke");
            f.getMainHandItem().use(level, f, net.minecraft.world.InteractionHand.MAIN_HAND);
            helper.assertTrue(sk.realms.elite.reign.ReignService.reign(server).of(sk.realms.elite.core.Senti.BUTLER) != null && f.getInventory().contains(s -> s.has(sk.realms.elite.reign.ReignContent.LINK.get()) && s.getItem() instanceof sk.realms.elite.home.RelicItem), "zvonček neprivolal svojho amoka");
            sk.realms.elite.reign.ReignService.end(server, sk.realms.elite.reign.ReignService.reign(server).of(sk.realms.elite.core.Senti.BUTLER), new java.util.HashMap<>());
            // Záves sa zatiahne celý jedným klikom.
            BlockPos c = java.util.stream.StreamSupport.stream(BlockPos.betweenClosed(spot.apply(new int[] {-18, 102, -12}), spot.apply(new int[] {18, 112, 12})).spliterator(), false).filter(p -> level.getBlockState(p).is(sk.realms.elite.home.HomeContent.CURTAIN)).findFirst().orElseThrow().immutable();
            shelf[0] = c;
            click(level, f, c);
            stand.accept(f, new int[] {0, 101, -5});
        }).thenWaitUntil(() -> {
            helper.assertTrue(level.getBlockState(shelf[0]).is(sk.realms.elite.home.HomeContent.CURTAIN) && level.getBlockState(shelf[0]).getValue(sk.realms.elite.home.CurtainBlock.PULL) == 3, "záves sa nezatiahol");
            net.minecraft.world.level.block.state.BlockState door = level.getBlockState(spot.apply(new int[] {0, 102, -7}));
            helper.assertTrue(door.is(sk.realms.elite.home.HomeContent.LIFT_DOOR) && door.getValue(sk.realms.elite.home.MotorBlock.OPEN), "dvere výťahu sa neotvorili: " + door);
        }).thenExecute(() -> {
            stand.accept(f, new int[] {0, 102, -9});
            var m = (sk.realms.elite.home.MotorEntity) level.getBlockEntity(spot.apply(new int[] {0, 102, -9}));
            helper.assertTrue(m.floors() == 3, "výťah nemá tri podlažia: " + m.floors());
            m.go(13);
        }).thenWaitUntil(() -> {
            var m = (sk.realms.elite.home.MotorEntity) level.getBlockEntity(spot.apply(new int[] {0, 102, -9}));
            helper.assertTrue(m.at() == 13 && !m.moving() && Math.abs(f.getY() - spot.apply(new int[] {0, 115, 0}).getY()) < 0.6 && !f.isPassenger(), "výťah ho neodviezol: " + m.at() + " " + f.getY());
        }).thenExecute(() -> {
            BlockPos wall = spot.apply(new int[] {18, 102, -10}), far = spot.apply(new int[] {0, 88, 0});
            helper.assertTrue(ManorService.toggle(f) == ManorService.Refusal.NONE && o.manor == null, "dom sa nedal zbúrať");
            helper.assertTrue(level.getBlockState(wall).isAir() && level.getBlockState(far).is(stone.getBlock()), "terén sa nevrátil: " + level.getBlockState(wall) + " " + level.getBlockState(far));
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-46, -1, 0), at.offset(46, -1, 104))) level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            for (int x = -3; x <= 3; x++) for (int z = -1; z <= 7; z++) level.setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, false);
            EliteService.dismiss(server);
            EliteService.reset();
        }).thenSucceed();
    }

    private static void click(ServerLevel level, ServerPlayer p, BlockPos at) {
        level.getBlockState(at).useWithoutItem(level, p, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), net.minecraft.core.Direction.SOUTH, at, false));
    }
}
