package sk.realms.religion.client.review;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import sk.realms.civilization.world.FirstTown;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.world.EliteService;
import sk.realms.governance.core.Constitution;
import sk.realms.governance.core.Flag;
import sk.realms.governance.core.Form;
import sk.realms.governance.core.Law;
import sk.realms.governance.world.GovService;
import sk.realms.religion.church.ChurchMenu;
import sk.realms.religion.church.ChurchService;
import sk.realms.religion.client.ChurchScreen;
import sk.realms.religion.content.Cleric;
import sk.realms.religion.core.ChurchData;
import sk.realms.religion.world.CultService;

/** Katolícka cirkev v hotovom meste so štátom (REVIEW_SCENE=cirkev): duchovní v kostole a okno cirkvi. */
final class ChurchScene {
    private final ReviewCapture c;
    private volatile BlockPos desk;
    private volatile Vec3 clergy;

    ChurchScene(ReviewCapture c) { this.c = c; }

    private ChurchScreen screen(net.minecraft.client.Minecraft mc) { return (ChurchScreen) mc.screen; }

    private void open(String name, String title, int tab, int row) {
        c.server(srv -> ChurchMenu.open(ReviewCapture.player(srv), null));
        c.until("okno cirkvi", mc -> mc.screen instanceof ChurchScreen s && s.getMenu().view() != null);
        c.client("záložka", mc -> screen(mc).selectTab(tab));
        c.waitTicks(3);
        c.client("riadok", mc -> { if (row >= 0) screen(mc).pick(row); });
        c.waitTicks(10);
        c.shot("cirkev/" + name, title, "gui", null, null);
        c.client("zavrieť", mc -> mc.player.closeContainer());
        c.waitTicks(5);
    }

    private void act(String what, java.util.function.Consumer<ServerPlayer> run) { c.server(srv -> run.accept(ReviewCapture.player(srv))); }

    void script() {
        c.command("gamemode creative @a", "tp @a 300.5 -55 300.5 0 20", "time set 4000");
        c.waitTicks(40);
        c.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            var eco = EconomyService.state(srv);
            String account = EconomyService.account(p).id();
            long day = EconomyService.day(srv);
            eco.ledger().transfer(TxType.NPC_SEED, Ledger.ISSUANCE, account, 500_000, "review", null, day, 0);
            EliteService.appoint(p);
            ReviewCapture.check(CultService.found(p));
            var s = FirstTown.devBuild(srv, p.getUUID(), "Trstín", new BlockPos(300, -60, 300));
            var realm = GovService.realm(srv);
            var state = realm.found(p.getUUID(), p.getGameProfile().name(), "Horné Kráľovstvo", Constitution.of(Form.CONSTITUTIONAL_MONARCHY), Flag.of(Flag.Layout.CHEVRON, 2, 0, 1, Flag.Emblem.CROWN, 4), s.hall().getX(), s.hall().getY(), s.hall().getZ(), 120, 60, day);
            eco.ledger().openAccount(state.account(), sk.realms.economy.core.AccountKind.CITY, p.getUUID().toString(), state.name, day);
            realm.law(state, p.getUUID(), Law.values()[0], 1, day);
        });
        c.waitTicks(100);
        c.server(srv -> {
            var parish = ChurchService.parishes(srv).getFirst();
            desk = parish.desk();
            ReviewCapture.player(srv).teleportTo(desk.getX() + .5, desk.getY(), desk.getZ() + .5);
        });
        c.waitTicks(120);
        c.server(srv -> {
            var level = srv.overworld();
            List<Cleric> list = level.getEntitiesOfClass(Cleric.class, AABB.ofSize(Vec3.atCenterOf(desk), 24, 12, 24));
            if (list.size() < 3) throw new IllegalStateException("duchovných v kostole: " + list.size());
            Vec3 sum = Vec3.ZERO;
            for (Cleric x : list) sum = sum.add(x.position());
            clergy = sum.scale(1.0 / list.size());
            // Zoradia sa vedľa seba chrbtom k stene oproti miestu pozorovateľa.
            var facing = sk.realms.civilization.api.CivilizationApi.buildings(srv, ChurchService.parishes(srv).getFirst().town(), "church").getFirst().facing();
            var front = net.minecraft.world.phys.Vec3.atLowerCornerOf(facing.getUnitVec3i());
            var side = net.minecraft.world.phys.Vec3.atLowerCornerOf(facing.getClockWise().getUnitVec3i());
            // Zľava doprava od seminaristu po pápeža.
            int[] order = {Cleric.SEMINARIAN, Cleric.PRIEST, Cleric.BISHOP, Cleric.ARCHBISHOP, Cleric.CARDINAL, Cleric.POPE};
            list.sort(java.util.Comparator.comparingInt(x -> { for (int k = 0; k < order.length; k++) if (order[k] == x.rank()) return k; return order.length; }));
            for (int i = 0; i < list.size(); i++) {
                Vec3 to = Vec3.atBottomCenterOf(desk).add(front.scale(1.6)).add(side.scale((i - (list.size() - 1) / 2.0) * 0.95));
                list.get(i).snapTo(to.x, to.y, to.z, facing.toYRot(), 0);
                list.get(i).setYBodyRot(facing.toYRot());
                list.get(i).setYHeadRot(facing.toYRot());
            }
            clergy = Vec3.atBottomCenterOf(desk).add(front.scale(1.6));
            Vec3 eye = clergy.add(front.scale(4.6)).add(0, 1.7, 0);
            ReviewCapture.player(srv).teleportTo(eye.x, eye.y - 1.62, eye.z);
            ReviewCapture.player(srv).setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
        });
        c.waitTicks(20);
        c.client("pohľad", mc -> {
            Vec3 v = clergy.add(0, 1.1, 0).subtract(mc.player.getEyePosition());
            float yaw = (float) Math.toDegrees(Math.atan2(-v.x, v.z)), pitch = (float) -Math.toDegrees(Math.atan2(v.y, v.horizontalDistance()));
            mc.player.setYRot(yaw);
            mc.player.setXRot(pitch);
            mc.options.hideGui = true;
        });
        c.waitTicks(30);
        c.shot("cirkev/duchovni", "Od seminaristu po pápeža", "world", null, null);
        c.client("obraz", mc -> mc.options.hideGui = false);
        act("režim", p -> p.setGameMode(net.minecraft.world.level.GameType.CREATIVE));
        c.waitTicks(10);
        open("okno_cirkev", "Kto stojí v cirkvi", ChurchScreen.TAB_CHURCH, 0);
        act("dar", p -> ChurchService.donate(p, ChurchService.parishes(p.level().getServer()).getFirst().town(), 2));
        open("okno_farnost", "Farnosť: dary a kázne", ChurchScreen.TAB_PARISH, -1);
        open("okno_hlasy", "Biskup zháňa hlasy v štáte", ChurchScreen.TAB_VOTES, -1);
        act("konkláve", p -> {
            var srv = p.level().getServer();
            CultService.cult(srv).level = ChurchService.PRESSURE;
            var church = ChurchData.get(srv).church;
            church.die(church.pope(), EconomyService.day(srv));
        });
        c.waitTicks(30);
        open("okno_konklave", "Konkláve: kandidáti a nátlak", ChurchScreen.TAB_CONCLAVE, 2);
        act("kolo", p -> {
            var srv = p.level().getServer();
            var church = ChurchData.get(srv).church;
            ReviewCapture.checkChurch(ChurchService.push(p, church.electors(EconomyService.day(srv)).get(2).id));
            church.round(EconomyService.day(srv));
        });
        c.waitTicks(30);
        open("okno_kolo", "Po prvom kole", ChurchScreen.TAB_CONCLAVE, 2);
        c.command("time set 1500");
        // Po konkláve sa kardináli rozídu, aby nezavadzali na omši.
        c.server(srv -> {
            var church = ChurchData.get(srv).church;
            while (church.conclave != null) church.round(EconomyService.day(srv));
        });
        c.waitTicks(60);
        c.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            var parish = ChurchService.parishes(srv).getFirst();
            var chapel = sk.realms.civilization.api.CivilizationApi.chapel();
            var folk = sk.realms.civilization.api.CivilizationApi.people(srv, parish.town());
            var baby = folk.stream().filter(x -> !x.adult()).findFirst().orElse(folk.getFirst());
            chapel.held(srv, parish.town(), "birth", List.of(baby.id()), new java.util.ArrayList<>(List.of(baby.id())));
            var couple = folk.stream().filter(x -> x.adult()).limit(2).map(x -> x.id()).toList();
            chapel.held(srv, parish.town(), "wedding", couple, new java.util.ArrayList<>(couple));
            sk.realms.religion.church.Rites.mass(srv, parish);
            var facing = sk.realms.civilization.api.CivilizationApi.buildings(srv, parish.town(), "church").getFirst().facing();
            var front = net.minecraft.world.phys.Vec3.atLowerCornerOf(facing.getUnitVec3i());
            clergy = Vec3.atBottomCenterOf(desk);
            var side = net.minecraft.world.phys.Vec3.atLowerCornerOf(facing.getClockWise().getUnitVec3i());
            Vec3 eye = clergy.add(front.scale(10)).add(side.scale(2.4)).add(0, 4.4, 0);
            p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            p.teleportTo(eye.x, eye.y - 1.62, eye.z);
        });
        c.waitTicks(1600);
        c.client("pohľad", mc -> {
            Vec3 v = clergy.add(0, 0.5, 0).subtract(mc.player.getEyePosition());
            mc.player.setYRot((float) Math.toDegrees(Math.atan2(-v.x, v.z)));
            mc.player.setXRot((float) -Math.toDegrees(Math.atan2(v.y, v.horizontalDistance())));
            mc.options.hideGui = true;
        });
        c.waitTicks(30);
        c.shot("cirkev/omsa", "Nedeľná omša", "world", null, null);
        c.client("obraz", mc -> mc.options.hideGui = false);
        act("režim", p -> p.setGameMode(net.minecraft.world.level.GameType.CREATIVE));
        c.waitTicks(10);
        open("okno_obrady", "Obrady", ChurchScreen.TAB_RITES, -1);
        c.command("time set 2000");
        c.server(srv -> {
            var church = ChurchData.get(srv).church;
            var town = ChurchService.parishes(srv).getFirst().town().toString();
            for (int i = 0; i < 4; i++) {
                church.founded = Long.MIN_VALUE;
                church.establish(List.of(town), EconomyService.day(srv));
            }
            church.appoint(town, EconomyService.day(srv), ChurchService::name);
            ReviewCapture.player(srv).teleportTo(desk.getX() + .5, desk.getY(), desk.getZ() + .5);
        });
        c.waitTicks(80);
        open("okno_rehole", "Rehole a exorcista", ChurchScreen.TAB_ORDERS, -1);
        // Posol Úsvitu: skutočný škandál, vymyslený a nedeľné číslo.
        c.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            var church = ChurchData.get(srv).church;
            var parish = ChurchService.parishes(srv).getFirst();
            long day = EconomyService.day(srv);
            CultService.cult(srv).level = ChurchService.PRESSURE;
            ReviewCapture.checkChurch(ChurchService.invent(p, parish.town()));
            church.record("exorcism", parish.name(), "", day);
            church.suspicion = 70;
            sk.realms.religion.core.Gazette.issue(church, (day / 7 + 1) * 7);
        });
        open("okno_posol", "Posol Úsvitu a škandály", ChurchScreen.TAB_POST, -1);
        open("okno_majetok", "Majetok cirkvi a pomocníci pápeža", ChurchScreen.TAB_CONCLAVE, -1);
        // Sviatok: deň pred ním cirkev vykupuje.
        c.server(srv -> {
            sk.realms.religion.church.Treasury.week(srv, ChurchService.parishes(srv));
            sk.realms.religion.church.Treasury.celebrate(srv, 49);
            var p = ReviewCapture.player(srv);
            p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD, 20));
        });
        open("okno_sviatky", "Sviatky, výkup a synoda", ChurchScreen.TAB_RITES, -1);
        c.server(srv -> sk.realms.religion.church.Treasury.excommunicate(srv, ReviewCapture.player(srv)));
        open("okno_vylucenie", "Vylúčenie z cirkvi", ChurchScreen.TAB_PARISH, -1);
        c.server(srv -> ChurchData.get(srv).church.excommunicated.clear());
        c.server(srv -> {
            var church = ChurchData.get(srv).church;
            church.grains.add(0);
            church.grains.add(3);
        });
        c.server(srv -> ChurchMenu.open(ReviewCapture.player(srv), null));
        c.until("okno cirkvi", mc -> mc.screen instanceof ChurchScreen x && x.getMenu().view() != null);
        c.client("zrnká", mc -> {
            screen(mc).selectTab(ChurchScreen.TAB_CHURCH);
            screen(mc).grains(1);
        });
        c.waitTicks(20);
        c.shot("cirkev/okno_zrnka", "Sedem zrniek", "gui", null, null);
        c.client("zavrieť", mc -> mc.player.closeContainer());
        c.server(srv -> ChurchData.get(srv).church.grains.clear());
        // Akuma pred kostolom: exorcista vyjde a modlí sa.
        c.server(srv -> {
            ServerPlayer p = ReviewCapture.player(srv);
            var level = srv.overworld();
            var facing = sk.realms.civilization.api.CivilizationApi.buildings(srv, ChurchService.parishes(srv).getFirst().town(), "church").getFirst().facing();
            var front = Vec3.atLowerCornerOf(facing.getUnitVec3i());
            var side = Vec3.atLowerCornerOf(facing.getClockWise().getUnitVec3i());
            var seated = sk.realms.civilization.world.CivilizationService.state(srv).settlement(ChurchService.parishes(srv).getFirst().town());
            seated.gatherings.clear();
            EliteService.order(srv).flip(p.getUUID());
            EliteService.restore(p);
            EliteService.order(srv).store(p.getUUID(), sk.realms.elite.core.Order.piece(sk.realms.elite.core.Order.MOTH, 0));
            var zombie = net.minecraft.world.entity.EntityType.ZOMBIE.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            // Na námestí, nech je exorcistu aj akumu dobre vidieť.
            Vec3 out = Vec3.atBottomCenterOf(sk.realms.civilization.api.CivilizationApi.settlement(srv, ChurchService.parishes(srv).getFirst().town()).orElseThrow().center()).add(front.scale(5));
            Vec3 at = new Vec3(out.x, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(out.x), (int) Math.floor(out.z)), out.z);
            zombie.snapTo(at.x, at.y, at.z, 0, 0);
            level.addFreshEntity(zombie);
            var r = sk.realms.elite.reign.ReignService.offer(p, zombie, sk.realms.elite.core.Akuma.HYDE, false);
            if (r != sk.realms.elite.core.Reign.Refusal.NONE) throw new IllegalStateException("akuma nevznikol: " + r);
            var demon = sk.realms.elite.reign.ReignService.body(sk.realms.elite.reign.ReignService.reign(srv).servants.getFirst());
            demon.setNoAi(true);
            demon.snapTo(at.x, at.y, at.z, facing.toYRot(), 0);
            demon.setYBodyRot(facing.toYRot());
            demon.setYHeadRot(facing.toYRot());
            clergy = at;
            Vec3 eye = at.add(front.scale(5.5)).add(side.scale(2)).add(0, 2.8, 0);
            p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            p.teleportTo(eye.x, eye.y - 1.62, eye.z);
        });
        c.waitTicks(150);
        // Do záberu: exorcista si stane vedľa akumu.
        c.server(srv -> {
            var body = sk.realms.elite.reign.ReignService.body(sk.realms.elite.reign.ReignService.reign(srv).servants.getFirst());
            var facing = sk.realms.civilization.api.CivilizationApi.buildings(srv, ChurchService.parishes(srv).getFirst().town(), "church").getFirst().facing();
            var side = Vec3.atLowerCornerOf(facing.getClockWise().getUnitVec3i());
            var front = Vec3.atLowerCornerOf(facing.getUnitVec3i());
            clergy = body.position();
            for (Cleric x : srv.overworld().getEntitiesOfClass(Cleric.class, AABB.ofSize(clergy, 40, 16, 40))) {
                if (x.rank() != Cleric.EXORCIST) continue;
                Vec3 to = clergy.add(side.scale(-2.2)).add(front.scale(0.6));
                float yaw = (float) Math.toDegrees(Math.atan2(to.x - clergy.x, clergy.z - to.z));
                x.getNavigation().stop();
                x.snapTo(to.x, to.y, to.z, yaw, 0);
                x.setYBodyRot(yaw);
                x.setYHeadRot(yaw);
            }
        });
        c.waitTicks(20);
        c.server(srv -> sk.realms.elite.reign.Arcana.ring(srv.overworld(), clergy.add(0, 0.1, 0), sk.realms.elite.reign.Act.SVATOZIARA, 2.2));
        c.waitTicks(4);
        c.client("pohľad", mc -> {
            Vec3 v = clergy.add(0, 1.2, 0).subtract(mc.player.getEyePosition());
            mc.player.setYRot((float) Math.toDegrees(Math.atan2(-v.x, v.z)));
            mc.player.setXRot((float) -Math.toDegrees(Math.atan2(v.y, v.horizontalDistance())));
            mc.options.hideGui = true;
        });
        c.waitTicks(4);
        c.shot("cirkev/exorcizmus", "Exorcista sa modlí nad akumom", "world", null, null);
        // Rehoľníci a exorcista vedľa seba.
        c.server(srv -> {
            var level = srv.overworld();
            sk.realms.elite.reign.ReignService.reign(srv).servants.stream().toList().forEach(x -> sk.realms.elite.reign.ReignService.end(srv, x, java.util.Map.of()));
            level.getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Zombie.class, AABB.ofSize(Vec3.atCenterOf(desk), 40, 20, 40)).forEach(net.minecraft.world.entity.Entity::discard);
            ReviewCapture.player(srv).setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            ReviewCapture.player(srv).teleportTo(desk.getX() + .5, desk.getY(), desk.getZ() + .5);
        });
        c.waitTicks(80);
        c.server(srv -> {
            var level = srv.overworld();
            var church = ChurchData.get(srv).church;
            var parish = ChurchService.parishes(srv).getFirst();
            var facing = sk.realms.civilization.api.CivilizationApi.buildings(srv, parish.town(), "church").getFirst().facing();
            var front = Vec3.atLowerCornerOf(facing.getUnitVec3i());
            var side = Vec3.atLowerCornerOf(facing.getClockWise().getUnitVec3i());
            List<Cleric> list = new java.util.ArrayList<>(level.getEntitiesOfClass(Cleric.class, AABB.ofSize(Vec3.atCenterOf(desk), 40, 16, 40)));
            list.removeIf(x -> x.rank() < Cleric.BENEDICTINE);
            var e = church.exorcist(parish.town().toString());
            var exorcist = sk.realms.religion.content.CultContent.CLERIC.get().create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
            exorcist.setUUID(java.util.UUID.fromString(e.id));
            exorcist.rank(Cleric.EXORCIST);
            exorcist.snapTo(desk.getX() + .5, desk.getY(), desk.getZ() + .5, 0, 0);
            level.addFreshEntity(exorcist);
            list.sort(java.util.Comparator.comparingInt(Cleric::rank));
            list.addFirst(exorcist);
            if (list.size() < 5) throw new IllegalStateException("rehoľníkov v kostole: " + (list.size() - 1));
            for (Cleric x : level.getEntitiesOfClass(Cleric.class, AABB.ofSize(Vec3.atCenterOf(desk), 40, 16, 40))) if (!list.contains(x)) x.snapTo(x.getX(), x.getY() - 20, x.getZ(), 0, 0);
            for (int i = 0; i < list.size(); i++) {
                Vec3 to = Vec3.atBottomCenterOf(desk).add(front.scale(1.6)).add(side.scale((i - (list.size() - 1) / 2.0) * 0.95));
                list.get(i).snapTo(to.x, to.y, to.z, facing.toYRot(), 0);
                list.get(i).setYBodyRot(facing.toYRot());
                list.get(i).setYHeadRot(facing.toYRot());
            }
            clergy = Vec3.atBottomCenterOf(desk).add(front.scale(1.6));
            Vec3 eye = clergy.add(front.scale(4.2)).add(0, 1.7, 0);
            ReviewCapture.player(srv).teleportTo(eye.x, eye.y - 1.62, eye.z);
            ReviewCapture.player(srv).setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
        });
        c.waitTicks(10);
        c.client("pohľad", mc -> {
            Vec3 v = clergy.add(0, 1.1, 0).subtract(mc.player.getEyePosition());
            mc.player.setYRot((float) Math.toDegrees(Math.atan2(-v.x, v.z)));
            mc.player.setXRot((float) -Math.toDegrees(Math.atan2(v.y, v.horizontalDistance())));
            mc.options.hideGui = true;
        });
        c.waitTicks(10);
        c.shot("cirkev/rehole", "Exorcista, benediktín, františkán, dominikán, jezuita", "world", null, null);
    }
}
