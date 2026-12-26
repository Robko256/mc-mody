package sk.realms.elite.beast;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import sk.realms.elite.beast.Beastlord.Aspect;
import sk.realms.elite.beast.Beastlord.Power;
import sk.realms.elite.beast.Beastlord.Refusal;

/** Pomôcky pre snímky z hry (REVIEW_SCENE=svorka); hra ich sama nevolá. */
public final class BeastReview {
    private BeastReview() {
    }

    public static Refusal use(ServerPlayer sp, Power p, boolean sneaking) {
        Wild.select(sp, p.ordinal());
        return Wild.use(sp, sneaking);
    }

    public static void aspect(ServerPlayer sp, Aspect a) {
        if (Wild.worn() != null) use(sp, Power.ASPECT, false);
        BeastService.record(sp.level().getServer()).aspect = a;
        use(sp, Power.ASPECT, false);
    }

    /** Všetka zver okolo sa pridá. */
    public static int take(ServerPlayer sp) {
        int n = 0;
        for (Mob m : sp.level().getEntitiesOfClass(Mob.class, sp.getBoundingBox().inflate(30))) if (Pack.take(sp, m) == Refusal.NONE) n++;
        return n;
    }

    public static void still(ServerPlayer sp, boolean on) { for (Mob m : Pack.loaded()) m.setNoAi(on); }

    public static boolean mine(LivingEntity e) { return e instanceof Mob m && Pack.loaded().contains(m); }

    /** Trocha histórie do okna. */
    public static void lives(ServerPlayer sp) {
        Beastlord b = BeastService.record(sp.level().getServer());
        b.lost = 0;
        int i = 0;
        for (var f : b.pack) {
            f.since -= i * 3;
            f.wins = i * 2 % 7;
            if (++i % 4 == 0 && Pack.body(f.id) instanceof Mob m) m.setHealth(m.getMaxHealth() * 0.6F);
        }
        if (b.pack.size() > 2) Pack.send(sp.level().getServer(), b.pack.getLast());
    }

    /** Stopy niekoho, kto pred chvíľou prešiel po oblúku. */
    public static void walk(ServerLevel level, LivingEntity who, List<net.minecraft.world.phys.Vec3> path) { Wild.walked(level, who, path); }
}
