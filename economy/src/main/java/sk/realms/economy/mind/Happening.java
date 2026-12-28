package sk.realms.economy.mind;

import java.util.Locale;
import java.util.Map;

/**
 * Čo sa človeku môže stať: ako silno si to zapamätá ({@code weight}, záporné = zlé), čo pri tom cíti a ako to zmení jeho
 * dôveru k tomu, kto za tým stojí. Skutočnú silu upraví povaha človeka.
 */
public enum Happening {
    LOST_JOB(-45, -10, Map.of(Emotion.FRUSTRATION, 35, Emotion.SADNESS, 20, Emotion.INJUSTICE, 15)),
    GOT_JOB(30, 5, Map.of(Emotion.CONTENT, 30, Emotion.AMBITION, 15)),
    UNPAID(-40, -10, Map.of(Emotion.ANGER, 25, Emotion.INJUSTICE, 25)),
    HUNGER(-40, -10, Map.of(Emotion.FEAR, 25, Emotion.ANGER, 15)),
    HOMELESS(-35, -5, Map.of(Emotion.FRUSTRATION, 25, Emotion.FEAR, 10)),
    NEW_HOME(30, 5, Map.of(Emotion.CONTENT, 25)),
    WEDDING(80, 40, Map.of(Emotion.AFFECTION, 60, Emotion.CONTENT, 40)),
    CHILD(85, 30, Map.of(Emotion.AFFECTION, 50, Emotion.CONTENT, 35, Emotion.AMBITION, 10)),
    LOSS(-95, 0, Map.of(Emotion.SADNESS, 80, Emotion.FEAR, 15)),
    MOVED(25, 0, Map.of(Emotion.CONTENT, 10, Emotion.AMBITION, 10)),
    ILLNESS(-30, 0, Map.of(Emotion.FEAR, 25, Emotion.SADNESS, 15)),
    RECOVERED(25, 0, Map.of(Emotion.CONTENT, 25)),
    /** Dostal úrad, prišiel oň, úrad dostal niekto iný, prevalila sa jeho korupcia. */
    OFFICE(75, 15, Map.of(Emotion.AMBITION, 35, Emotion.CONTENT, 35, Emotion.LOYALTY, 20)),
    OUSTED(-70, -30, Map.of(Emotion.ANGER, 35, Emotion.REVENGE, 40, Emotion.INJUSTICE, 30)),
    PASSED_OVER(-30, -5, Map.of(Emotion.ENVY, 35, Emotion.AMBITION, 10)),
    SCANDAL(-60, 0, Map.of(Emotion.FEAR, 40, Emotion.SADNESS, 15)),
    FRIEND(20, 6, Map.of(Emotion.AFFECTION, 10)),
    QUARREL(-25, -15, Map.of(Emotion.ANGER, 25)),
    TALK(5, 3, Map.of(Emotion.CONTENT, 4)),
    /** Magická prísaha (Elite): druhá strana ju dodržala, porušila, alebo ju porušil on sám. */
    OATH_KEPT(35, 15, Map.of(Emotion.TRUST, 25, Emotion.CONTENT, 20)),
    OATH_BROKEN(-45, -30, Map.of(Emotion.ANGER, 25, Emotion.INJUSTICE, 35)),
    OATH_FAILED(-30, 0, Map.of(Emotion.FEAR, 20, Emotion.SADNESS, 15)),
    /** Ponuka moci: prijal ju, odmietol ju, moc mu bola odobratá. */
    OFFER_TAKEN(60, 10, Map.of(Emotion.AMBITION, 25)),
    OFFER_REFUSED(-30, -4, Map.of(Emotion.FEAR, 12)),
    /** Kasíno (docs/economy/59): veľká výhra, veľká prehra, prehral dom. */
    CASINO_WON(30, 4, Map.of(Emotion.CONTENT, 30, Emotion.AMBITION, 15)),
    CASINO_LOST(-22, -4, Map.of(Emotion.FRUSTRATION, 25, Emotion.SADNESS, 10)),
    CASINO_HOME(-70, -25, Map.of(Emotion.SADNESS, 40, Emotion.ANGER, 30, Emotion.ENVY, 15)),
    /** Ulica (docs/civilization/38): okradli ho, zbili ho, videl zločin, vyhrážali sa mu, vzal úplatok, vinník sa ospravedlnil a zaplatil. */
    ROBBED(-40, -35, Map.of(Emotion.ANGER, 45, Emotion.INJUSTICE, 30)),
    BEATEN(-60, -45, Map.of(Emotion.FEAR, 50, Emotion.ANGER, 25, Emotion.REVENGE, 20)),
    SAW_CRIME(-20, -20, Map.of(Emotion.FEAR, 15, Emotion.ANGER, 20)),
    THREATENED(-45, -30, Map.of(Emotion.FEAR, 65)),
    BRIBED(12, -2, Map.of(Emotion.CONTENT, 10)),
    AMENDS(18, 18, Map.of(Emotion.CONTENT, 15)),
    /**
     * Vlastný život (docs/civilization/40): vyhodil ho hráč, pomohol mu, zosmiešnil ho, zmieril sa s ním, udal ho, vydieral ho, mlčal
     * o jeho tajomstve; splnil si sen, stroskotala mu láska alebo manželstvo, neplatí mu dlžník, odišiel a vrátil sa.
     */
    SACKED(-70, -40, Map.of(Emotion.REVENGE, 48, Emotion.INJUSTICE, 40, Emotion.SADNESS, 25)),
    HELPED(65, 35, Map.of(Emotion.LOYALTY, 45, Emotion.AFFECTION, 20, Emotion.CONTENT, 30)),
    HUMILIATED(-65, -35, Map.of(Emotion.REVENGE, 50, Emotion.ANGER, 45)),
    RECONCILED(50, 55, Map.of(Emotion.CONTENT, 30, Emotion.TRUST, 25)),
    REPORTED(-60, -45, Map.of(Emotion.REVENGE, 42, Emotion.ANGER, 35)),
    BLACKMAILED(-55, -40, Map.of(Emotion.FEAR, 40, Emotion.REVENGE, 38)),
    KEPT_SECRET(45, 35, Map.of(Emotion.LOYALTY, 35, Emotion.TRUST, 25)),
    DREAM(60, 0, Map.of(Emotion.CONTENT, 45, Emotion.AMBITION, 10)),
    HEARTBREAK(-45, -20, Map.of(Emotion.SADNESS, 45, Emotion.ANGER, 10)),
    UNPAID_DEBT(-40, -40, Map.of(Emotion.ANGER, 40, Emotion.INJUSTICE, 20)),
    JOURNEY(35, 0, Map.of(Emotion.AMBITION, 25, Emotion.CONTENT, 15)),
    POWER_LOST(-50, 0, Map.of(Emotion.SADNESS, 25, Emotion.FEAR, 15));

    public final int weight, trust;
    public final Map<Emotion, Integer> feels;

    Happening(int weight, int trust, Map<Emotion, Integer> feels) {
        this.weight = weight;
        this.trust = trust;
        this.feels = feels;
    }

    public String key() { return "realms_economy.mind.memory." + name().toLowerCase(Locale.ROOT); }
}
