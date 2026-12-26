package sk.realms.economy.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.casino.CasinoState;
import sk.realms.economy.casino.Odds;
import sk.realms.economy.content.CasinoBlock;
import sk.realms.economy.content.CasinoEntity;
import sk.realms.economy.content.Gesture;
import sk.realms.economy.content.StaffPerson;
import sk.realms.economy.motion.Motion;

/** Hra, ktorú v kasíne vidno: hostia ťahajú páky, krupiéri rozdávajú a točia, kto vyhrá, skáče. Len obraz, peniaze hostí počíta večer {@code CasinoBook}. */
final class CasinoShow {
    private record Later(ServerLevel level, long at, Runnable run) { }

    private static final List<Later> LATER = new ArrayList<>();
    /** Kedy sa na stole naposledy hralo. */
    private static final Map<BlockPos, Long> TABLES = new HashMap<>();

    /** Vlastné zvuky z {@code tools/art/sound/kasino.py}. */
    private static final SoundEvent LEVER = own("paka"), BALL = own("gulka"), WIN = own("vyhra"), JACKPOT = own("jackpot"), CHIPS = own("zetony");

    private static SoundEvent own(String name) { return SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "casino." + name)); }

    private CasinoShow() {
    }

    static void reset() {
        LATER.clear();
        TABLES.clear();
    }

    static void later(ServerLevel level, int ticks, Runnable run) { LATER.add(new Later(level, level.getGameTime() + ticks, run)); }

    static void tick() {
        List<Runnable> now = new ArrayList<>();
        for (Iterator<Later> it = LATER.iterator(); it.hasNext(); ) {
            Later l = it.next();
            if (l.level.getGameTime() < l.at) continue;
            it.remove();
            now.add(l.run);
        }
        now.forEach(Runnable::run);
    }

    /** Hosť stojí alebo sedí pri hre; vráti, o koľko tikov má spraviť niečo ďalšie. */
    static int guest(ServerLevel level, VenueLife.Guest g, List<VenueLife.Guest> all) {
        RandomSource r = level.getRandom();
        BlockPos at = g.spot.game();
        if (at == null || !(level.getBlockState(at).getBlock() instanceof CasinoBlock b)) {
            (r.nextBoolean() ? Gesture.DRINK : Gesture.TALK).play(g.body);
            return 90 + r.nextInt(120);
        }
        if (b.piece.slots()) {
            Odds.Pull pull = Odds.pull(b.piece.machine(), 9_000, new java.util.Random(r.nextLong()));
            Gesture.PULL.play(g.body);
            later(level, 6, () -> {
                CasinoBlock.play(level, at, CasinoEntity.reels(pull));
                sound(level, at, LEVER, .35F, .95F + r.nextFloat() * .15F);
            });
            later(level, 6 + CasinoEntity.STOPS[2], () -> after(level, g, pull.pays() > 0, pull.pays(), at));
            return 100 + r.nextInt(90);
        }
        long now = level.getGameTime();
        boolean wheel = b.piece.moves();
        if (now - TABLES.getOrDefault(at, -1_000L) > (wheel ? 210 : 170)) {
            TABLES.put(at, now);
            table(level, at, b, wheel, all);
        } else if (r.nextInt(3) == 0) (r.nextInt(3) == 0 ? Gesture.DRINK : Gesture.BET).play(g.body);
        return 60 + r.nextInt(100);
    }

    private static void table(ServerLevel level, BlockPos at, CasinoBlock b, boolean wheel, List<VenueLife.Guest> all) {
        RandomSource r = level.getRandom();
        StaffPerson dealer = level.getEntitiesOfClass(StaffPerson.class, new AABB(at).inflate(b.piece.w / 2 + 2, 1.5, b.piece.w / 2 + 2)).stream().min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(Vec3.atCenterOf(at)))).orElse(null);
        if (dealer != null) (wheel ? Gesture.SPIN : Gesture.DEAL).play(dealer);
        int n = r.nextInt(37), done = wheel ? CasinoEntity.BALL + 12 : 70;
        if (wheel) later(level, 12, () -> {
            CasinoBlock.play(level, at, n);
            sound(level, at, BALL, .5F, 1);
        });
        else sound(level, at, SoundEvents.BOOK_PAGE_TURN, .3F, 1.4F);
        for (VenueLife.Guest g : all) if (!g.leaving && g.wait > done && at.equals(g.spot.game())) {
            if (r.nextInt(2) == 0) later(level, r.nextInt(20), () -> {
                Gesture.BET.play(g.body);
                sound(level, at, CHIPS, .3F, .9F + r.nextFloat() * .2F);
            });
            later(level, done + r.nextInt(10), () -> after(level, g, r.nextInt(100) < 44, 2, at));
        }
    }

    /** Výsledok: výherca skáče a tlieskajú mu susedia, prehra bolí len niekedy. */
    private static void after(ServerLevel level, VenueLife.Guest g, boolean won, int pays, BlockPos at) {
        RandomSource r = level.getRandom();
        if (g.body.isRemoved() || g.leaving) return;
        if (!won) {
            if (r.nextInt(3) == 0) Gesture.SAD.play(g.body);
            return;
        }
        Gesture.CHEER.play(g.body);
        win(level, at.above(), pays);
        if (pays < 10) return;
        for (LivingEntity e : level.getEntitiesOfClass(sk.realms.economy.content.VenueVisitor.class, new AABB(g.body.blockPosition()).inflate(6), e -> e != g.body)) Gesture.CLAP.play(e);
        DareService.cheer(level);
    }

    /** Zlaté iskry a cinkot; čím väčšia výhra, tým viac. */
    static void win(ServerLevel level, BlockPos at, int pays) {
        Vec3 c = Vec3.atCenterOf(at);
        level.sendParticles(ParticleTypes.WAX_ON, c.x, c.y + .6, c.z, Math.min(60, 8 + pays), .5, .5, .5, 1);
        if (pays >= 20) level.sendParticles(ParticleTypes.FIREWORK, c.x, c.y + 1, c.z, 40, .3, .3, .3, .12);
        sound(level, at, pays >= 30 ? JACKPOT : WIN, pays >= 10 ? .8F : .45F, 1);
    }

    /** Hráč zatočil: potiahne páku alebo posunie žetóny a rovnaké koleso či valce vidia všetci okolo. */
    static void player(ServerPlayer p, @Nullable BlockPos at, int result, boolean slots) {
        ServerLevel level = p.level();
        Motion.play(p, slots ? sk.realms.economy.motion.Gesture.PAKA : sk.realms.economy.motion.Gesture.STAVKA);
        BlockPos from = at == null ? p.blockPosition() : at;
        sound(level, from, slots ? LEVER : CHIPS, .8F, 1);
        if (!slots) sound(level, from, BALL, .9F, 1);
        if (at == null || !(level.getBlockState(at).getBlock() instanceof CasinoBlock)) return;
        TABLES.put(at, level.getGameTime());
        CasinoBlock.play(level, at, result);
        if (!slots) dealer(level, at, Gesture.SPIN);
    }

    /** Hráč si sadol ku kartám: posunie žetóny a krupiér rozdá. */
    static void dealt(ServerPlayer p, @Nullable BlockPos at) {
        Motion.play(p, sk.realms.economy.motion.Gesture.STAVKA);
        sound(p.level(), p.blockPosition(), CHIPS, .8F, 1);
        if (at == null) return;
        TABLES.put(at, p.level().getGameTime());
        dealer(p.level(), at, Gesture.DEAL);
    }

    /** Hra hráča sa skončila; radosť, smútok aj Dareho reakcia prídu až vtedy, keď výsledok naozaj vidno. */
    static void result(ServerPlayer p, @Nullable BlockPos at, CasinoState.Played r) {
        ServerLevel level = p.level();
        int wait = r.game() == CasinoState.Game.SLOTS.ordinal() ? CasinoEntity.STOPS[2] : r.game() == CasinoState.Game.ROULETTE.ordinal() ? CasinoEntity.BALL : 12;
        later(level, wait, () -> {
            if (p.isRemoved() || p.level() != level || r.won() == r.stake()) return;
            boolean won = r.won() > r.stake();
            int times = (int) Math.min(100, r.won() / Math.max(1, r.stake()));
            if (won) win(level, at == null ? p.blockPosition().above() : at.above(), times);
            // Pri automate sa prehráva stále, za hlavu sa preto chytí len občas.
            if (won || r.game() != CasinoState.Game.SLOTS.ordinal() || level.getRandom().nextInt(4) == 0) Motion.play(p, won ? sk.realms.economy.motion.Gesture.VYHRA : sk.realms.economy.motion.Gesture.PREHRA);
            if (won && times >= 5) for (LivingEntity e : level.getEntitiesOfClass(sk.realms.economy.content.VenueVisitor.class, new AABB(p.blockPosition()).inflate(6))) Gesture.CLAP.play(e);
            DareService.saw(p, won, times);
        });
    }

    private static void dealer(ServerLevel level, BlockPos at, Gesture g) {
        level.getEntitiesOfClass(StaffPerson.class, new AABB(at).inflate(5, 1.5, 5)).stream().min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(Vec3.atCenterOf(at)))).ifPresent(g::play);
    }

    private static void sound(ServerLevel level, BlockPos at, SoundEvent s, float volume, float pitch) { level.playSound(null, at, s, SoundSource.BLOCKS, volume, pitch); }
}
