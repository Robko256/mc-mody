package sk.realms.religion.dev;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.world.FirstTown;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.TxType;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.RivalService;
import sk.realms.elite.world.EliteService;
import sk.realms.religion.church.ChurchMenu;
import sk.realms.religion.church.ChurchService;
import sk.realms.religion.content.Cleric;
import sk.realms.religion.core.Church;
import sk.realms.religion.core.Church.Answer;
import sk.realms.religion.core.ChurchData;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.CultData;

/** Katolícka cirkev v hotovom meste: farnosť, úrady, dar, kázeň, spoveď, konkláve a telá duchovných. */
final class ChurchGameTests {
    private static final BlockPos AT = new BlockPos(3_400_000, 64, 3_400_000);

    private ChurchGameTests() {
    }

    static void church(GameTestHelper h) {
        ServerLevel level = h.getLevel().getServer().overworld();
        MinecraftServer server = level.getServer();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        EliteService.dismiss(server);
        EliteService.appoint(p);
        CultData.get(server).reset();
        ChurchData.get(server).church = new Church();
        Settlement s = FirstTown.devBuild(server, p.getUUID(), "Farnosť", AT);
        force(level, s.hall(), true);
        Ledger ledger = EconomyService.state(server).ledger();
        String account = EconomyService.account(p).id();
        ledger.post(TxType.NPC_SEED, java.util.List.of(new Leg(Ledger.ISSUANCE, account, 200_000)), "test", null, 0, 0);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(ChurchService.parish(server, s.id()) != null, "mesto nemá farnosť")).thenExecute(() -> {
            var parish = ChurchService.parish(server, s.id());
            h.assertTrue(ChurchService.preach(p, s.id(), false) == Answer.NO_FAVOUR, "biskup káže aj bez priazne");
            long before = ledger.balance(account);
            h.assertTrue(ChurchService.donate(p, s.id(), 1) == Answer.NONE && ledger.balance(account) < before, "dar neprešiel");
            h.assertTrue(ChurchService.preach(p, s.id(), false) == Answer.NONE, "kázeň neprešla");
            h.assertTrue(ChurchService.preach(p, s.id(), true) == Answer.WAIT, "dve kázne za týždeň");
            h.assertTrue(ChurchService.sway(p, s.id(), 1, true) == Answer.NO_STATE, "hlas bez štátu");
            Church church = ChurchData.get(server).church;
            church.day = EconomyService.day(server) - 3;
            ChurchService.daily(server);
            h.assertTrue(church.diocese(s.id().toString()).sins.size() >= 2, "farár nikoho nevyspovedal");
            // Omša: prídu ľudia, zapíše sa, a koho farár pozná, toho je ťažšie ovládnuť.
            sk.realms.religion.church.Rites.mass(server, ChurchService.parish(server, s.id()));
            var flock = sk.realms.civilization.api.CivilizationApi.assembled(server, s.id(), "mass");
            h.assertTrue(flock.size() >= 5 && church.faithful(flock.getFirst().toString(), EconomyService.day(server)), "na omšu neprišli ľudia: " + flock.size());
            sk.realms.economy.mind.Minds.impose(server, flock.getFirst(), sk.realms.economy.mind.Emotion.ANGER, 80, "", "", 5);
            h.assertTrue(sk.realms.economy.mind.Minds.of(server, flock.getFirst()).imposed(sk.realms.economy.mind.Emotion.ANGER, "", EconomyService.day(server)) == 40, "viera nechráni");
            // Krst, sobáš a pohreb: krstní rodičia, farár a zápis.
            var chapel = sk.realms.civilization.api.CivilizationApi.chapel();
            h.assertTrue(chapel != null && chapel.altar(server, s.id()) != null, "kostol sa nehlási");
            var folk = sk.realms.civilization.api.CivilizationApi.people(server, s.id());
            var baby = folk.stream().filter(x -> !x.adult()).findFirst().orElse(folk.getFirst());
            java.util.List<java.util.UUID> guests = new java.util.ArrayList<>(java.util.List.of(baby.id()));
            chapel.held(server, s.id(), "birth", java.util.List.of(baby.id()), guests);
            var godparents = sk.realms.civilization.world.CivilizationService.state(server).citizen(baby.id()).godparents;
            h.assertTrue(godparents.size() == 2 && guests.containsAll(godparents), "chýbajú krstní rodičia");
            var couple = folk.stream().filter(x -> x.adult()).limit(2).map(x -> x.id()).toList();
            chapel.held(server, s.id(), "wedding", couple, new java.util.ArrayList<>(couple));
            h.assertTrue(church.rites.stream().map(r -> r.kind).toList().containsAll(java.util.List.of("mass", "birth", "wedding")), "obrady sa nezapísali");
            h.assertTrue(new ChurchMenu(3).at(s.id()).view(p).rites.size() >= 3, "okno neukazuje obrady");
            h.assertTrue(church.pope() != null && !church.popeName.isEmpty(), "cirkev nemá pápeža");
            h.assertTrue(church.of(Church.Rank.CARDINAL).size() == Church.CARDINALS, "kardinálov nie je dvanásť: " + church.of(Church.Rank.CARDINAL).size());
            h.assertTrue(church.find(Church.Rank.BISHOP, s.id().toString()) != null, "mesto nemá biskupa");
            h.assertTrue(church.find(Church.Rank.SEMINARIAN, s.id().toString()) != null, "nikto z mesta nedostal povolanie");
            // Rehole: kláštor chráni, exorcista vyženie akumu a úder ho preruší.
            var town = s.id().toString();
            for (int i = 0; i < 4; i++) {
                church.founded = Long.MIN_VALUE;
                church.establish(java.util.List.of(town), EconomyService.day(server));
            }
            h.assertTrue(church.houses.size() == 4, "rehole neprišli: " + church.houses.size());
            var hurt = folk.stream().filter(x -> x.adult() && church.retreat(x.id().toString()) == null).findFirst().orElseThrow();
            sk.realms.economy.mind.Minds.impose(server, hurt.id(), sk.realms.economy.mind.Emotion.SADNESS, 100, "", "", 5);
            h.assertTrue(church.take(town, hurt.id().toString(), EconomyService.day(server)) && sk.realms.elite.api.EliteApi.sheltered(server, hurt.id()), "kláštor nechráni");
            EliteService.order(server).flip(p.getUUID());
            EliteService.restore(p);
            var sway = sk.realms.elite.reign.ReignService.sway(p, hurt.id());
            h.assertTrue(sway == sk.realms.elite.core.Reign.Refusal.SHELTERED, "do kláštora sa dá siahnuť: " + sway);
            var other = folk.stream().filter(x -> x.adult() && church.retreat(x.id().toString()) == null).findFirst().orElseThrow();
            h.assertTrue(sk.realms.elite.reign.ReignService.sway(p, other.id()) == sk.realms.elite.core.Reign.Refusal.SCHOOLED, "žiakovi jezuitov sa dá zlomiť vôľa");
            var exorcist = church.appoint(town, EconomyService.day(server), ChurchService::name);
            h.assertTrue(exorcist != null, "biskup nevymenoval exorcistu");
            ServerPlayer hitter = p;
            sk.realms.religion.church.Orders.struck(server, s.id(), hitter);
            h.assertTrue(exorcist.doubt == 20 && !sk.realms.religion.church.Orders.claim(server, s.id(), p), "úder nezneistil alebo padol príliš skoro");
            for (int i = 0; i < 2; i++) sk.realms.religion.church.Orders.struck(server, s.id(), hitter);
            h.assertTrue(sk.realms.religion.church.Orders.claim(server, s.id(), p) && exorcist.fallen, "pochybujúceho exorcistu Argos neovládol");
            // Noviny: vymyslený škandál, tlačiar a okno.
            h.assertTrue(ChurchService.invent(p, s.id()) == Answer.LEVEL, "vymyslieť sa dá bez úrovne");
            sk.realms.religion.world.CultService.cult(server).level = ChurchService.PRESSURE;
            h.assertTrue(ChurchService.invent(p, s.id()) == Answer.NONE && ChurchService.printer(p, s.id(), true) == Answer.NONE, "ťahy proti novinám neprešli");
            sk.realms.religion.core.Gazette.issue(church, (EconomyService.day(server) / Church.WEEK + 1) * Church.WEEK);
            var post = new ChurchMenu(5).at(s.id()).view(p);
            h.assertTrue(!post.issue.isEmpty() && !post.scandals.isEmpty() && post.officers.size() == 4, "Posol je prázdny");
            sk.realms.religion.world.CultService.cult(server).level = 0;
            var view4 = new ChurchMenu(4).at(s.id()).view(p);
            h.assertTrue(view4.houses.size() == 4 && view4.fallen && view4.retreat >= 1, "okno neukazuje rehole");
            // Majetok: dedičstvo, týždeň, výkup, sviatok, synoda a vylúčenie.
            h.assertTrue(sk.realms.religion.church.Treasury.balance(server) > 0, "cirkev nemá majetok");
            long money = ledger.moneySupply();
            sk.realms.religion.church.Treasury.week(server, ChurchService.parishes(server));
            h.assertTrue(church.income > 0 && church.spent > 0 && ledger.moneySupply() == money && ledger.checksum() == 0, "týždeň nesedí: " + church.income + "/" + church.spent);
            long today = EconomyService.day(server);
            if (sk.realms.religion.core.Estate.supplyFor(today) >= 0) {
                long had = ledger.balance(account);
                p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 10));
                h.assertTrue(sk.realms.religion.church.Treasury.supply(p) == Answer.NONE && ledger.balance(account) > had, "výkup neprešiel");
            } else h.assertTrue(sk.realms.religion.church.Treasury.supply(p) == Answer.NOT_YET, "vykupujú mimo sviatku");
            sk.realms.religion.church.Treasury.celebrate(server, 14 + 56 * (today / 56 + 1));
            sk.realms.religion.church.Treasury.celebrate(server, 28 + 56 * (today / 56 + 1));
            sk.realms.religion.church.Treasury.celebrate(server, 49 + 56 * (today / 56 + 1));
            h.assertTrue(church.rites.stream().map(r -> r.kind).toList().containsAll(java.util.List.of("feast", "jubilee", "synod")) && ledger.moneySupply() == money && ledger.checksum() == 0, "sviatky sa neslávili");
            sk.realms.religion.church.Treasury.excommunicate(server, p);
            h.assertTrue(ChurchService.donate(p, s.id(), 0) == Answer.CURSED, "vylúčený smie darovať");
            h.assertTrue(sk.realms.religion.church.Treasury.penance(p) == Answer.NONE && ChurchService.donate(p, s.id(), 0) == Answer.NONE, "pokánie nepomohlo");
            var estate = new ChurchMenu(6).at(s.id()).view(p);
            h.assertTrue(estate.treasury > 0 && estate.churches == 1 && !estate.cursed, "okno neukazuje majetok");
            // Zrnká: s konkláve sa otvorí skrinka kardinálov, siedme roztrhne reťaze.
            h.assertTrue(ChurchService.grain(p, s.id(), 5) == Answer.NOT_READY, "múdrosť bez konkláve");
            for (int i = 0; i < 5; i++) church.grains.add(i);
            var keep = church.conclave;
            church.conclave = new Church.Conclave();
            h.assertTrue(ChurchService.grain(p, s.id(), 5) == Answer.NONE, "múdrosť v konkláve neprešla");
            church.conclave = keep;
            church.favoured = church.pope().id;
            sk.realms.elite.supreme.SupremeService.supreme(server).asleep = sk.realms.elite.core.Supreme.EVERYTHING;
            h.assertTrue(ChurchService.grain(p, s.id(), 6) == Answer.NONE && sk.realms.elite.supreme.SupremeService.supreme(server).unchained
                    && !sk.realms.elite.supreme.SupremeService.supreme(server).sleeps(sk.realms.elite.core.Supreme.AUTHORITY), "reťaze sa neroztrhli");
            sk.realms.elite.supreme.SupremeService.supreme(server).unchained = false;
            church.grains.clear();
            church.die(church.pope(), EconomyService.day(server));
            ChurchService.daily(server);
            h.assertTrue(church.conclave != null && church.conclave.round == 0, "konkláve má počkať do rána");
            String candidate = church.of(Church.Rank.CARDINAL).getFirst().id;
            h.assertTrue(ChurchService.push(p, candidate) == Answer.LEVEL, "tlačiť sa dá bez 3. úrovne");
            Cult c = sk.realms.religion.world.CultService.cult(server);
            c.level = ChurchService.PRESSURE;
            h.assertTrue(ChurchService.push(p, candidate) == Answer.NONE, "nátlak neprešiel");
            h.assertTrue(ChurchService.push(p, candidate) == Answer.WAIT, "dva nátlaky pred jedným kolom");
            var view = new ChurchMenu(1).at(s.id()).view(p);
            h.assertTrue(view.conclave && view.candidates.size() == Church.CARDINALS, "okno neukazuje konkláve");
            ServerPlayer stranger = h.makeMockServerPlayerInLevel();
            h.assertTrue(ChurchService.push(stranger, candidate) == Answer.NOT_CULT, "cudzí tlačí na kardinálov");
            level.getServer().getPlayerList().remove(stranger);
            church.conclave.day = EconomyService.day(server) - 1;
            ChurchService.daily(server);
            h.assertTrue(church.conclave == null && church.pope() != null && church.papacy == 2, "konkláve neskončilo");
            p.teleportTo(level, parish.desk().getX() + .5, parish.desk().getY(), parish.desk().getZ() + .5, java.util.Set.of(), 0, 0, false);
        }).thenWaitUntil(() -> {
            sk.realms.religion.church.ChurchLife.second(server);
            var around = AABB.ofSize(Vec3.atCenterOf(s.hall()), 300, 200, 300);
            h.assertTrue(level.getEntitiesOfClass(Cleric.class, around).size() >= 3 || level.isDarkOutside(), "duchovní v kostole nestoja: " + level.getEntitiesOfClass(Cleric.class, around).size());
        }).thenExecute(() -> {
            // Akuma v meste: exorcista k nemu dôjde a vyženie ho.
            Church church = ChurchData.get(server).church;
            church.exorcists.clear();
            var exorcist = church.appoint(s.id().toString(), EconomyService.day(server), ChurchService::name);
            church.learn(exorcist, "hyde");
            EliteService.order(server).store(p.getUUID(), sk.realms.elite.core.Order.piece(sk.realms.elite.core.Order.MOTH, 0));
            var zombie = net.minecraft.world.entity.EntityType.ZOMBIE.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            var at = ChurchService.parish(server, s.id()).desk();
            zombie.snapTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
            level.addFreshEntity(zombie);
            var made = sk.realms.elite.reign.ReignService.offer(p, zombie, sk.realms.elite.core.Akuma.HYDE, false);
            h.assertTrue(made == sk.realms.elite.core.Reign.Refusal.NONE, "akuma nevznikol: " + made);
            sk.realms.elite.reign.ReignService.body(sk.realms.elite.reign.ReignService.reign(server).servants.getFirst()).setNoAi(true);
        }).thenWaitUntil(() -> {
            sk.realms.religion.church.Orders.second(server);
            sk.realms.religion.church.ChurchLife.second(server);
            h.assertTrue(sk.realms.elite.reign.ReignService.reign(server).servants.isEmpty(), "exorcista akumu nevyhnal: " + ChurchData.get(server).church.exorcist(s.id().toString()).seconds);
        }).thenExecute(() -> {
            h.assertTrue(ChurchData.get(server).church.rites.stream().anyMatch(r -> r.kind.equals("exorcism")), "exorcizmus sa nezapísal");
            level.getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Zombie.class, AABB.ofSize(Vec3.atCenterOf(s.hall()), 300, 200, 300)).forEach(net.minecraft.world.entity.Entity::discard);
            sk.realms.religion.church.ChurchLife.reset();
            level.getEntitiesOfClass(Cleric.class, AABB.ofSize(Vec3.atCenterOf(s.hall()), 300, 200, 300)).forEach(Cleric::discard);
            CultData.get(server).reset();
            ChurchData.get(server).church = new Church();
            EliteService.dismiss(server);
            RivalService.devClear(level, s.hall(), 200);
            FirstTown.devForget(server);
            force(level, s.hall(), false);
            level.getServer().getPlayerList().remove(p);
        }).thenSucceed();
    }

    private static void force(ServerLevel level, BlockPos at, boolean on) {
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            level.setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, on);
            if (on) level.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
        }
    }
}
