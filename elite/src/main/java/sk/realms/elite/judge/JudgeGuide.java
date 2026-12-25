package sk.realms.elite.judge;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.world.HubService;
import sk.realms.elite.judge.Judge.Power;

/** Kapitola sprievodcu pre Sudcu a okno prísah v hlavnom menu; kto prisahal, vidí len svoje prísahy. */
public final class JudgeGuide {
    private JudgeGuide() {
    }

    private static Predicate<ServerPlayer> mine(Predicate<Judge> test) { return p -> JudgeService.is(p) && test.test(JudgeService.judge(p.level().getServer())); }

    private static Predicate<ServerPlayer> used(Power p) { return mine(d -> (d.used & 1 << p.ordinal()) != 0); }

    public static void register() {
        Guide.add(new Guide.Chapter("realms_elite.judge.guide", List.of(
                Guide.step("oath", mine(d -> d.sealedOne)),
                Guide.step("vow", used(Power.VOW)),
                Guide.step("duel", used(Power.DUEL)),
                Guide.step("ward", used(Power.WARD)),
                Guide.step("tribunal", used(Power.TRIBUNAL)),
                Guide.tip("mark"),
                Guide.tip("will"))).after(JudgeService::is));
        Guide.secret("realms_elite.judge.guide");
        HubService.secret("realms_elite.judge.hub");
        HubService.add(new HubService.Entry("realms_elite.judge.hub", JudgeService::is, JudgeMenu::open));
        HubService.secret("realms_elite.judge.oaths");
        HubService.add(new HubService.Entry("realms_elite.judge.oaths", p -> !JudgeService.is(p) && JudgeMenu.allowed(p), JudgeMenu::open));
    }
}
