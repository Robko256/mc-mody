package sk.realms.elite.judge;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.judge.Judge.Kind;
import sk.realms.elite.judge.Judge.Oath;
import sk.realms.elite.judge.Judge.Party;
import sk.realms.elite.judge.Judge.Power;
import sk.realms.elite.judge.Judge.Refusal;
import sk.realms.elite.judge.Judge.State;

/** Stav sveta pre snímky (client/review/JudgeScene): to isté, čo robí hra, len bez čakania na súhlas. */
public final class JudgeReview {
    private JudgeReview() {
    }

    private static Oath oath(Kind kind, Party a, Party b, int days) {
        Oath o = new Oath();
        o.kind = kind;
        o.a = a;
        o.b = b;
        o.days = days;
        return o;
    }

    private static void seal(ServerPlayer sp, Oath o) { RealmsElite.LOGGER.info("[review] prísaha {} -> {}", o.kind, JudgeService.seal(sp.level().getServer(), o)); }

    public static Refusal use(ServerPlayer sp, Power p, boolean sneaking) {
        if (p == Power.TRIBUNAL && !sneaking) JudgeService.judge(sp.level().getServer()).rules = 0b100111;
        Edict.select(sp, p.ordinal());
        return Edict.use(sp, sneaking);
    }

    public static void oaths(ServerPlayer sp, LivingEntity a, LivingEntity b) { seal(sp, oath(Kind.PEACE, JudgeService.party(a), JudgeService.party(b), 7)); }

    public static void breach(ServerPlayer sp, LivingEntity by) {
        MinecraftServer server = sp.level().getServer();
        for (Oath o : JudgeService.judge(server).active()) JudgeService.end(server, o, State.BROKEN, JudgeService.who(by));
    }

    public static void ward(ServerPlayer sp, LivingEntity a) { seal(sp, oath(Kind.WARD, JudgeService.party(a), JudgeService.party(sp), 7)); }

    public static void window(ServerPlayer sp, LivingEntity a, LivingEntity b) {
        Party me = JudgeService.party(sp), other = new Party("00000000-0000-0000-0000-000000000009", "Peter", "", true);
        Oath debt = oath(Kind.DEBT, other, me, 10);
        debt.goal = 1200;
        debt.done = 450;
        debt.bail = 200;
        Oath bread = oath(Kind.DELIVERY, me, JudgeService.party(a), 4);
        bread.goal = 32;
        bread.done = 12;
        bread.item = "minecraft:bread";
        Judge j = JudgeService.judge(sp.level().getServer());
        long day = JudgeService.day(sp.level().getServer());
        long[] done = {debt.done, bread.done};
        j.seal(debt, day);
        j.seal(bread, day);
        debt.done = done[0];
        bread.done = done[1];
        j.seal(oath(Kind.PEACE, JudgeService.party(a), JudgeService.party(b), 7), day);
        JudgeMenu.open(sp);
        if (!(sp.containerMenu instanceof JudgeMenu m)) return;
        m.people = new java.util.ArrayList<>(m.people);
        m.people.addFirst(other);
        m.draft.a = other;
        m.draft.kind = Kind.DELIVERY;
        m.draft.goal = 24;
        m.draft.bail = 150;
        m.refresh(sp);
    }

    /** Ponuka, ako ju dostane obyčajný hráč. */
    public static void offer(ServerPlayer sp, LivingEntity a) {
        Oath o = oath(Kind.DELIVERY, JudgeService.party(sp), JudgeService.party(a), 5);
        o.goal = 64;
        o.item = "minecraft:iron_ingot";
        o.penalty = Judge.Penalty.WEAKNESS;
        JudgeService.show(sp, o);
    }
}
