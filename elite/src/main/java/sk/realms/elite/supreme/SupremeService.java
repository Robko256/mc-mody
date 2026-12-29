package sk.realms.elite.supreme;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.world.EconomyClock;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.NpcService;
import sk.realms.elite.astral.AstralService;
import sk.realms.elite.astral.Meeting;
import sk.realms.elite.core.Flock;
import sk.realms.elite.core.Order;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Supreme;
import sk.realms.elite.core.Term;
import sk.realms.elite.core.Twist;
import sk.realms.elite.reign.Act;
import sk.realms.elite.reign.PlumeNetwork;
import sk.realms.elite.reign.Possession;
import sk.realms.elite.world.EliteService;
import sk.realms.elite.world.Influence;

/** Supreme vo svete (docs/elite/18): deň, zvolanie na hviezde, hlas cudzích ľudí a spiace moci. Pravidlá drží core/Supreme. */
public final class SupremeService {
    /** Stred sedemcípej hviezdy v dlažbe Dvora (tools/art/elite/astral/residence.py) a jej polomer. */
    public static final Vec3 STAR = new Vec3(0.5, 109, 89.5);
    public static final double CENTRE = 3, STEP_OFF = 11;
    /** Odkiaľ Supreme na hviezdu hľadí: zvolaný a z diaľky. */
    public static final Vec3 HERE = new Vec3(0.5, 125, 62), AWAY = new Vec3(58, 172, -12);
    private static final int FLIGHT = 40, IGNORED = 130, HEAR = 14, PATIENCE = 200, LINE = 110;
    private static final Random RANDOM = new Random();

    private static final class Call {
        final int since;
        boolean said;

        Call(int since) { this.since = since; }
    }

    private static final Map<UUID, Call> CALLS = new HashMap<>();
    private static final Map<UUID, SupremeNetwork.Sight> SENT = new HashMap<>();
    private static int searching, silent;
    private static @Nullable Mob mouth;
    private static int mouthUntil;

    private SupremeService() {
    }

    public static Supreme supreme(MinecraftServer server) { return SupremeSavedData.get(server).supreme; }

    public static void dirty(MinecraftServer server) { SupremeSavedData.get(server).setDirty(); }

    public static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, e -> tick(e.getServer()));
        bus.addListener(ServerStoppedEvent.class, e -> {
            CALLS.clear();
            SENT.clear();
            mouth = null;
            searching = silent = 0;
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            CALLS.remove(e.getEntity().getUUID());
            SENT.remove(e.getEntity().getUUID());
        });
        bus.addListener(LivingDeathEvent.class, e -> {
            if (e.getSource().getEntity() instanceof ServerPlayer sp && e.getEntity() != sp && !(e.getEntity() instanceof Enemy)) act(sp, Term.NO_BLOOD);
        });
        Prologue.register(bus);
    }

    private static @Nullable ServerPlayer founder(MinecraftServer server) {
        UUID f = EliteService.order(server).founder();
        return f == null ? null : server.getPlayerList().getPlayer(f);
    }

    // ------------------------------------------------------------------ čo zakladateľ robí

    /** Čin, ktorý môže porušiť podmienku cieľa. */
    public static void act(ServerPlayer sp, Term t) {
        if (!EliteService.founder(sp)) return;
        Supreme s = supreme(sp.level().getServer());
        if (s.goal == null) return;
        s.act(t);
        dirty(sp.level().getServer());
    }

    /** Premenu na Dvore nikto cudzí nevidí; vo svete stačí jeden človek, ktorý sa pozerá. */
    public static void changed(ServerPlayer sp) {
        if (AstralService.inside(sp)) return;
        var seen = TargetingConditions.forNonCombat().range(16);
        for (LivingEntity e : sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(16), e -> e != sp && (e instanceof Player || Folk.of(e) != null || e instanceof net.minecraft.world.entity.npc.villager.AbstractVillager)))
            if (seen.test(sp.level(), e, sp)) {
                act(sp, Term.UNSEEN);
                return;
            }
    }

    /** Vrátil ho zo smrti. */
    public static void spared(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        if (supreme(server).spared()) SupremeNetwork.send(sp, new SupremeNetwork.Line(List.of("supreme.voice.owe"), LINE, -1));
        dirty(server);
    }

    /** Spí schopnosť, ktorú by toto želanie použilo? Elita, majetok ani cesta na Dvor nespia nikdy. */
    public static boolean blocks(ServerPlayer sp, int action, int number) {
        Supreme s = supreme(sp.level().getServer());
        if (s.asleep == 0) return false;
        boolean blue = Flock.Might.of(sk.realms.elite.reign.Plumes.flock(sp.level().getServer()).selected).peacock();
        int needs = switch (action) {
            // Kým je v cudzom tele, tá istá klávesa ho z neho vráti.
            case PlumeNetwork.USE -> Possession.mode(sp) >= 0 && number != 0 ? 0 : blue ? Supreme.ESSENCE : Supreme.AUTHORITY;
            case PlumeNetwork.SUMMON, PlumeNetwork.BLADES, PlumeNetwork.BURST -> Supreme.ESSENCE;
            case PlumeNetwork.WHISPER, PlumeNetwork.AUTHORITY, PlumeNetwork.DOOM, PlumeNetwork.DIRECT -> Supreme.AUTHORITY;
            case PlumeNetwork.BECOME -> Supreme.ESSENCE;
            case PlumeNetwork.LEAP, PlumeNetwork.SPEED, PlumeNetwork.GLIDING -> number == 0 && action == PlumeNetwork.GLIDING ? 0 : Supreme.CHANGE;
            case PlumeNetwork.SNAP -> s.asleep == Supreme.AUTHORITY || s.asleep == Supreme.ESSENCE ? 0 : Supreme.AUTHORITY;
            default -> 0;
        };
        return blocked(sp, needs);
    }

    /** Spí táto schopnosť? Ak áno, hráč sa to dozvie jednou vetou. */
    public static boolean blocked(ServerPlayer sp, int needs) {
        if (needs == 0 || !supreme(sp.level().getServer()).sleeps(needs)) return false;
        sp.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("realms_elite.reign.refusal.asleep"));
        return true;
    }

    /** Rozkaz služobníkovi: amok patrí Esencii, akuma Autorite. */
    public static boolean blocked(ServerPlayer sp, Reign.Servant v) { return blocked(sp, v.senti > 0 ? Supreme.ESSENCE : Supreme.AUTHORITY); }

    // ------------------------------------------------------------------ zvolanie

    public static boolean onStar(Player p, double within) { return p.level().dimension() == AstralService.ASTRAL && Math.abs(p.getY() - STAR.y) < 3 && Math.hypot(p.getX() - STAR.x, p.getZ() - STAR.z) <= within; }

    /** Je Supreme práve na hviezde s ním? */
    public static boolean near(ServerPlayer sp) { return CALLS.get(sp.getUUID()) instanceof Call c && sp.level().getServer().getTickCount() - c.since >= FLIGHT && supreme(sp.level().getServer()).awake; }

    /** Vypustí na hviezde moru. Keď je palica prázdna, priletí jedna z Dvora, aby sa dal zavolať vždy. */
    public static boolean call(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        if (!SupremeMenu.known(sp) || !onStar(sp, CENTRE) || Prologue.playing(sp)) return false;
        if (CALLS.containsKey(sp.getUUID())) {
            if (near(sp)) SupremeMenu.open(sp);
            return true;
        }
        Order.Member m = EliteService.member(sp);
        if (m != null && !m.cane.isEmpty()) {
            EliteService.order(server).release(sp.getUUID());
            EliteService.dirty(server);
        }
        CALLS.put(sp.getUUID(), new Call(server.getTickCount()));
        moth(sp, sp.getEyePosition(), supreme(server).awake ? HERE : AWAY);
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.BAT_TAKEOFF, SoundSource.PLAYERS, 0.4F, 1.7F);
        return true;
    }

    /** Biela mora, ktorú vidí len on. */
    static void moth(ServerPlayer sp, Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        PlumeNetwork.send(sp, new PlumeNetwork.Glimpse(PlumeNetwork.Glimpse.FLY, from.x, from.y, from.z, (float) d.x, (float) d.y, (float) d.z, Act.MORA_BIELA.ordinal(), 1));
    }

    private static void calls(MinecraftServer server) {
        CALLS.entrySet().removeIf(en -> {
            ServerPlayer sp = server.getPlayerList().getPlayer(en.getKey());
            Call c = en.getValue();
            int age = server.getTickCount() - c.since;
            Supreme s = supreme(server);
            if (sp == null || !onStar(sp, STEP_OFF) || !s.awake && age > IGNORED) return true;
            if (c.said || age < FLIGHT + (s.awake ? 30 : 10)) return false;
            c.said = true;
            if (!s.called) {
                s.called = true;
                dirty(server);
            }
            if (!s.awake) say(sp, List.of("supreme.voice.ignored"), -1);
            else {
                s.voices.clear();
                dirty(server);
                SupremeMenu.open(sp);
            }
            return false;
        });
    }

    static void say(ServerPlayer sp, List<String> words, int entity) {
        SupremeNetwork.send(sp, new SupremeNetwork.Line(words, LINE, entity));
        sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.BELL_RESONATE), SoundSource.AMBIENT, sp.getX(), sp.getY(), sp.getZ(), 0.7F, 0.5F, 0));
    }

    public static void answer(ServerPlayer sp, SupremeMenu.Action action, int number) {
        MinecraftServer server = sp.level().getServer();
        Supreme s = supreme(server);
        // Vzdať sa dá všade; všetko ostatné sa hovorí jemu do očí.
        if (!s.awake || !near(sp) && action != SupremeMenu.Action.LEAVE) return;
        Omens w = new Omens(server, sp.getUUID());
        switch (action) {
            case TAKE -> { if (s.take(number, w)) s.last = new java.util.ArrayList<>(List.of("supreme.voice.taken")); }
            case REFUSE -> { if (s.refuse()) s.last = new java.util.ArrayList<>(List.of("supreme.voice.refused")); }
            case ADVICE -> s.last = new java.util.ArrayList<>(w.advice(s.advised++));
            case ASK -> {
                if (!s.mayAsk()) return;
                s.asked = true;
                s.last = new java.util.ArrayList<>(List.of("supreme.voice.wants", "#supreme.want." + sk.realms.elite.core.Deed.Want.of(s.wants[0]).key(), "#supreme.want." + sk.realms.elite.core.Deed.Want.of(s.wants[1]).key()));
            }
            case REST -> {
                if (!s.mayRest()) return;
                s.quiet = true;
                s.last = new java.util.ArrayList<>(List.of("supreme.voice.rest"));
            }
            case LEAVE -> {
                s.leave(w, SupremeConfig.rules(), RANDOM);
                slept(sp, s);
            }
        }
        dirty(server);
        sight(sp);
    }

    // ------------------------------------------------------------------ čas

    static void tick(MinecraftServer server) {
        ServerPlayer sp = founder(server);
        if (sp == null) return;
        calls(server);
        if (mouth != null) {
            if (server.getTickCount() > mouthUntil || !mouth.isAlive()) mouth = null;
            else {
                mouth.getNavigation().stop();
                mouth.getLookControl().setLookAt(sp, 60, 60);
            }
        }
        if (server.getTickCount() % 10 != 0) return;
        day(server, sp, EconomyService.day(server));
        sight(sp);
        voices(server, sp);
    }

    /** Jeden deň; dni pretočené príkazom sa cieľu nepočítajú, spánok áno. Kým Supreme len čaká na majetok, počítajú sa všetky. */
    public static void day(MinecraftServer server, ServerPlayer sp, long today) {
        Supreme s = supreme(server);
        if (today <= s.day || s.awake && EconomyClock.get(server).queued() > 0) return;
        int twist = s.goal == null ? 0 : s.goal.twist;
        Omens w = new Omens(server, sp.getUUID());
        s.onDay(today, s.met ? Worth.of(server, sp.getUUID()) : 0, w, SupremeConfig.rules(), RANDOM);
        if (s.goal != null && s.goal.twist != twist) happen(server, sp, s, w);
        slept(sp, s);
        dirty(server);
    }

    /** Zvrat, ktorý sa stane vo svete. */
    static void happen(MinecraftServer server, ServerPlayer sp, Supreme s, Omens w) {
        Twist t = s.goal.turned();
        if (t == Twist.HINT) s.say(w.advice(s.advised++).getFirst(), w.advice(s.advised - 1).stream().skip(1).toArray(String[]::new));
        if (t == null || !t.world()) return;
        if (t == Twist.PANIC) {
            var city = NpcService.city(server);
            city.banks().stream().filter(b -> b.active() && !b.isPlayer() && !b.id().equals(s.goal.target)).findAny().ifPresent(b -> city.startPanic(b, 3));
            return;
        }
        Emotion e = t == Twist.SCARE ? Emotion.FEAR : Emotion.ENVY;
        Influence.byPlace(server).values().stream().max(Comparator.comparingInt(List::size)).ifPresent(all -> all.forEach(id -> Minds.impose(server, id, e, 60, "", "", 5)));
    }

    /** Keď spí všetko, zakladateľ je späť v civile. */
    static void slept(ServerPlayer sp, Supreme s) {
        if (!s.sleeps(Supreme.CHANGE) || !EliteService.magic(sp) || EliteService.changing(sp)) return;
        if (Possession.away(sp)) Possession.back(sp.level().getServer());
        EliteService.change(sp);
    }

    static void sight(ServerPlayer sp) {
        Supreme s = supreme(sp.level().getServer());
        int where = !AstralService.inside(sp) || Meeting.zone(sp) ? SupremeNetwork.NOWHERE : Prologue.playing(sp) ? Prologue.where(sp)
                : !s.met ? SupremeNetwork.NOWHERE : !(CALLS.get(sp.getUUID()) instanceof Call c) ? SupremeNetwork.FAR
                : s.awake && sp.level().getServer().getTickCount() - c.since >= FLIGHT - 10 ? SupremeNetwork.NEAR : SupremeNetwork.CALLING;
        var now = new SupremeNetwork.Sight(where, s.asleep, s.awake ? s.mood() : 2);
        if (!now.equals(SENT.put(sp.getUUID(), now))) SupremeNetwork.send(sp, now);
    }

    /** Na Dvore hovorí sám. Vo svete najprv hľadá ústa: najbližšieho človeka, potom hocijakého tvora, nakoniec len hlas. */
    private static void voices(MinecraftServer server, ServerPlayer sp) {
        Supreme s = supreme(server);
        if (s.voices.isEmpty() || Prologue.playing(sp) || Possession.away(sp) || Meeting.zone(sp) || server.getTickCount() < silent) return;
        List<String> words = s.voices.getFirst();
        Mob by = null;
        if (!AstralService.inside(sp)) {
            by = mouth(sp);
            if (by == null && ++searching * 10 < PATIENCE) return;
        }
        searching = 0;
        s.voices.removeFirst();
        silent = server.getTickCount() + LINE + 20;
        if (by != null) {
            mouth = by;
            mouthUntil = server.getTickCount() + LINE;
        }
        say(sp, words, by == null ? -1 : by.getId());
        dirty(server);
    }

    private static @Nullable Mob mouth(ServerPlayer sp) {
        return sp.level().getEntitiesOfClass(Mob.class, sp.getBoundingBox().inflate(HEAR, 5, HEAR), e -> e.isAlive() && !e.isSleeping() && !(e instanceof sk.realms.elite.world.InsectEntity) && !(e instanceof sk.realms.elite.reign.FormEntity) && sp.hasLineOfSight(e))
                .stream().min(Comparator.comparingInt((Mob e) -> Folk.of(e) != null ? 0 : e instanceof net.minecraft.world.entity.npc.villager.AbstractVillager ? 1 : 2).thenComparingDouble(e -> e.distanceToSqr(sp))).orElse(null);
    }

    // ------------------------------------------------------------------ príkaz na skúšanie

    /** {@code /elita supreme …}: rýchle vyskúšanie toho, na čo by inak čakal celé roky. */
    public static boolean command(ServerPlayer sp, String what, int n) {
        MinecraftServer server = sp.level().getServer();
        Supreme s = supreme(server);
        if (!EliteService.founder(sp)) return false;
        Omens w = new Omens(server, sp.getUUID());
        Supreme.Rules rules = SupremeConfig.rules();
        s.met = true;
        switch (what) {
            case "zobud" -> s.wake(w, rules, RANDOM);
            case "ciel" -> {
                if (!s.awake) s.wake(w, rules, RANDOM);
                s.goal = null;
                s.offer(n > 0 ? Supreme.Kind.GREAT : Supreme.Kind.SMALL, w, rules, RANDOM);
                s.say("supreme.voice.half");
            }
            case "splnene", "zlyhaj" -> {
                if (s.goal == null && !s.take(0, w)) return false;
                s.end(what.equals("splnene") ? Supreme.End.DONE : Supreme.End.FAILED, w, rules, RANDOM);
            }
            case "zvrat" -> {
                if (s.goal == null) return false;
                s.turn(Twist.of(n), w, RANDOM);
                happen(server, sp, s, w);
            }
            case "dovera" -> {
                s.trust = Math.clamp(n, 0, 100);
                s.asleep = 0;
            }
            case "dni" -> { for (int i = 0; i < Math.clamp(n, 1, 112); i++) s.onDay(s.day + 1, Worth.of(server, sp.getUUID()), w, rules, RANDOM); s.day = EconomyService.day(server); }
            case "ticho" -> {
                SupremeSavedData.get(server).supreme = new Supreme();
                supreme(server).met = true;
            }
            default -> { return false; }
        }
        slept(sp, supreme(server));
        dirty(server);
        sight(sp);
        return true;
    }
}
