package sk.realms.religion.dev;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.world.CitizenEntity;
import sk.realms.civilization.world.FirstTown;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.world.RivalService;
import sk.realms.elite.arts.Act;
import sk.realms.elite.arts.Arts;
import sk.realms.elite.core.Flock.Might;
import sk.realms.elite.reign.Mights;
import sk.realms.elite.reign.SentiTrials;
import sk.realms.elite.trial.Trial;
import sk.realms.elite.world.EliteService;

/** Moci Elity na skutočných obyvateľoch hotového mesta: každá musí s človekom niečo urobiť a zabiť ho sa dá aj rukou. */
final class TownPowerGameTests {
    private static final Logger LOG = LogUtils.getLogger();
    private static final BlockPos FAR = new BlockPos(3_200_000, 64, 3_200_000);
    private static final int GAP = 90;

    /** Jeden pokus: čo hráč urobí a čo sa má s človekom stať. */
    private record Case(String name, int seat, Function<ServerPlayer, @Nullable Object> act, boolean hurts) { }

    private TownPowerGameTests() {
    }

    private static List<Case> cases() {
        List<Case> all = new ArrayList<>();
        // Členovia idú prví: človek, ktorého Mothfall premení, chodí pri Argosovi a stál by im v ceste.
        for (int seat = 1; seat <= 6; seat++) for (Act a : List.of(Act.STRIKE, Act.CROWD, Act.FINISH)) {
            // Moc na dav Dimenzionistu je štít, človeku sama neublíži; ostatné davové moci držia, blúdia alebo poštvú ľudí proti sebe.
            boolean shield = seat == sk.realms.elite.trial.Seat.DIMENSIONIST.ordinal() && a == Act.CROWD;
            if (!shield) all.add(new Case(sk.realms.elite.trial.Seat.values()[seat].name() + "" + "." + a.key(), seat, p -> Arts.use(p, a), a != Act.CROWD));
        }
        all.add(new Case("ruka", 0, p -> {
            LivingEntity e = near(p);
            p.resetAttackStrengthTicker();
            if (e != null) p.attack(e);
            return null;
        }, true));
        all.add(new Case("zanik", 0, p -> {
            SentiTrials.doom(p);
            return null;
        }, true));
        for (Might m : List.of(Might.HOLLOW, Might.ECLIPSE, Might.NOCTURNE, Might.MOTHFALL)) all.add(new Case(m.key(), 0, p -> Mights.use(p, m, false), false));
        return all;
    }

    private static @Nullable LivingEntity near(ServerPlayer p) { return p.level().getEntitiesOfClass(CitizenEntity.class, p.getBoundingBox().inflate(8), LivingEntity::isAlive).stream().findFirst().orElse(null); }

    static void town(GameTestHelper h) {
        ServerLevel level = h.getLevel().getServer().overworld();
        MinecraftServer server = level.getServer();
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        server.setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        EliteService.dismiss(server);
        EliteService.appoint(p);
        Settlement s = FirstTown.devBuild(server, p.getUUID(), "Skúšobné", FAR);
        BlockPos stage = s.hall().above(40);
        for (BlockPos b : BlockPos.betweenClosed(stage.offset(-9, -1, -9), stage.offset(9, -1, 9))) level.setBlock(b, Blocks.SMOOTH_STONE.defaultBlockState(), 2);
        p.setGameMode(GameType.SURVIVAL);
        p.teleportTo(level, s.hall().getX() + 0.5, stage.getY(), s.hall().getZ() - 3.5, java.util.Set.of(), 0, 0, false);
        force(level, s.hall(), true);
        List<String> dead = new ArrayList<>();
        GameTestSequence seq = h.startSequence().thenWaitUntil(() -> h.assertTrue(people(level, s, null).size() >= 6, "v meste nie sú ľudia: " + people(level, s, null).size()));
        CitizenEntity[] on = new CitizenEntity[2];
        int[] seat = {0};
        for (Case c : cases()) {
            Object[] said = new Object[1];
            float[] before = new float[1];
            boolean[] caught = new boolean[1];
            String[] mind = new String[1];
            seq.thenExecute(() -> {
                if (seat[0] != c.seat) {
                    var r = Trial.play(p, c.seat);
                    seat[0] = c.seat;
                    if (!r.name().equals("NONE")) dead.add("miesto " + c.seat + ": " + r);
                }
            }).thenExecuteAfter(30, () -> {
                p.removeAllEffects();
                p.setHealth(p.getMaxHealth());
                if (c.seat == 0 && !EliteService.magic(p)) {
                    EliteService.order(server).flip(p.getUUID());
                    EliteService.restore(p);
                }
                p.teleportTo(level, stage.getX() + 0.5, stage.getY(), stage.getZ() - 2.5, java.util.Set.of(), 0, 10, false);
                p.setYHeadRot(0);
                p.setOnGround(true);
                level.getEntitiesOfClass(CitizenEntity.class, p.getBoundingBox().inflate(10)).forEach(e -> e.teleportTo(s.hall().getX() + 0.5, s.hall().getY() + 1, s.hall().getZ() + 3.5));
                List<CitizenEntity> free = people(level, s, on[0]);
                on[0] = free.size() < 2 ? null : free.getFirst();
                if (on[0] == null) return;
                on[1] = free.get(1);
                for (int i = 0; i < 2; i++) {
                    on[i].stopSleeping();
                    on[i].setHealth(on[i].getMaxHealth());
                    place(on[i], stage, i);
                }
            }).thenExecuteAfter(3, () -> {
                if (on[0] == null) return;
                for (int i = 0; i < 2; i++) place(on[i], stage, i);
                before[0] = on[0].getHealth();
                mind[0] = mind(server, on[0]);
                Arts.rested(p);
                said[0] = c.act.apply(p);
            }).thenExecuteAfter(12, () -> caught[0] = on[0] != null && (Arts.held(on[0]) || sk.realms.elite.arts.Brawl.fights(on[0]))).thenExecuteAfter(GAP, () -> {
                if (on[0] == null) {
                    dead.add(c.name + ": nikto neostal");
                    return;
                }
                boolean hurt = !on[0].isAlive() || on[0].getHealth() < before[0];
                boolean touched = hurt || caught[0] || !mind(server, on[0]).equals(mind[0]);
                LOG.info("[mesto] {}: zdravie {} -> {}, živý {}, odpoveď {}, druhý {}, chytený {}, zasiahnutý {}", c.name, before[0], on[0].getHealth(), on[0].isAlive(), said[0], on[1].isAlive() ? on[1].getHealth() : 0, caught[0], touched);
                if (c.hurts ? !hurt : !touched && !String.valueOf(said[0]).equals("NONE")) dead.add(c.name + " (" + said[0] + ")");
            });
        }
        seq.thenExecute(() -> {
            Trial.play(p, 0);
            // Príbeh Etely mení moc Hollow (docs/civilization/41).
            var tale = sk.realms.civilization.world.TaleService.of(server);
            if (tale == null) dead.add("Etela v meste nie je");
            else {
                p.removeAllEffects();
                int plain = sk.realms.elite.reign.Mights.hollowed.applyAsInt(p);
                sk.realms.civilization.world.TaleService.devStage(server, p, sk.realms.civilization.core.Tale.Stage.RETURNED);
                int kind = sk.realms.elite.reign.Mights.hollowed.applyAsInt(p);
                boolean pain = p.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS);
                sk.realms.civilization.world.TaleService.devStage(server, p, sk.realms.civilization.core.Tale.Stage.TAKEN);
                int cruel = sk.realms.elite.reign.Mights.hollowed.applyAsInt(p);
                for (String moment : List.of("truth", "returned", "taken", "noticed")) sk.realms.civilization.api.CivilizationApi.circle().tale(p, "etela", moment, p.position());
                if (plain != 7 || kind != 7 || !pain || cruel != 28) dead.add("Hollow po príbehu: " + plain + " " + kind + " " + pain + " " + cruel);
                sk.realms.civilization.world.TaleService.devForget(server);
            }
            EliteService.dismiss(server);
            RivalService.devClear(level, s.hall(), 200);
            FirstTown.devForget(server);
            force(level, s.hall(), false);
            level.getServer().getPlayerList().remove(p);
            h.assertTrue(dead.isEmpty(), "na obyvateľov nepôsobí: " + dead);
        }).thenSucceed();
    }

    private static void force(ServerLevel level, BlockPos at, boolean on) {
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            level.setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, on);
            if (on) level.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
        }
    }

    private static void place(CitizenEntity e, BlockPos stage, int i) { e.snapTo(stage.getX() + 0.5 + i * 2, stage.getY(), stage.getZ() + 0.5 + i, 180, 0); }

    private static String mind(MinecraftServer server, CitizenEntity e) {
        UUID id = Folk.of(e);
        if (id == null) return "";
        Mind m = Minds.of(server, id);
        return m.feelings.toString() + m.memories.size();
    }

    private static List<CitizenEntity> people(ServerLevel level, Settlement s, @Nullable CitizenEntity not) {
        return new ArrayList<>(level.getEntitiesOfClass(CitizenEntity.class, net.minecraft.world.phys.AABB.ofSize(Vec3.atCenterOf(s.hall()), 300, 200, 300), e -> e.isAlive() && e != not && e.age() >= sk.realms.economy.people.Life.ADULT));
    }
}
