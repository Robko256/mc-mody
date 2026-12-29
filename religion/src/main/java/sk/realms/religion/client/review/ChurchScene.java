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
import sk.realms.religion.core.Cult;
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
            list.sort(java.util.Comparator.comparingInt(Cleric::rank));
            double[] across = {-1.3, 1.3, 0};
            for (int i = 0; i < 3; i++) {
                Vec3 to = Vec3.atBottomCenterOf(desk).add(front.scale(1.6)).add(side.scale(across[i]));
                list.get(i).snapTo(to.x, to.y, to.z, facing.toYRot(), 0);
                list.get(i).setYBodyRot(facing.toYRot());
                list.get(i).setYHeadRot(facing.toYRot());
            }
            clergy = Vec3.atBottomCenterOf(desk).add(front.scale(1.6));
            Vec3 eye = clergy.add(front.scale(3.4)).add(0, 1.7, 0);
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
        c.shot("cirkev/duchovni", "Pápež, kardinál a biskup v kostole", "world", null, null);
        c.client("obraz", mc -> mc.options.hideGui = false);
        act("režim", p -> p.setGameMode(net.minecraft.world.level.GameType.CREATIVE));
        c.waitTicks(10);
        open("okno_cirkev", "Kto stojí v cirkvi", ChurchScreen.TAB_CHURCH, 0);
        act("dar", p -> ChurchService.donate(p, ChurchService.parishes(p.level().getServer()).getFirst().town(), 2));
        open("okno_farnost", "Farnosť: dary a kázne", ChurchScreen.TAB_PARISH, -1);
        open("okno_hlasy", "Biskup zháňa hlasy v štáte", ChurchScreen.TAB_VOTES, -1);
        open("okno_tajomstvo", "Bez kultu ostáva spoveď tajná", ChurchScreen.TAB_SINS, -1);
        act("kult", p -> {
            var srv = p.level().getServer();
            CultService.cult(srv).level = Cult.LEVELS;
            var church = ChurchData.get(srv).church;
            church.day = EconomyService.day(srv) - 8;
            church.popeSince = church.day - 30;
            ChurchService.daily(srv);
            ReviewCapture.checkChurch(ChurchService.take(p, ChurchService.parishes(srv).getFirst().town()));
        });
        c.waitTicks(10);
        open("okno_spoved", "Biskup patrí kultu: spovede", ChurchScreen.TAB_SINS, 1);
        open("okno_konklave", "Kult volí pápeža", ChurchScreen.TAB_CHURCH, 2);
    }
}
