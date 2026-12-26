package sk.realms.elite.judge;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.motion.Gesture;
import sk.realms.economy.motion.Motion;
import sk.realms.elite.arts.Arts;
import sk.realms.elite.judge.Judge.Kind;
import sk.realms.elite.judge.Judge.Oath;
import sk.realms.elite.judge.Judge.Party;
import sk.realms.elite.judge.Judge.Power;
import sk.realms.elite.judge.Judge.Refusal;
import sk.realms.elite.judge.Judge.Rule;
import sk.realms.elite.judge.JudgeNetwork.Effect;
import sk.realms.elite.judge.JudgeNetwork.Fx;
import sk.realms.elite.judge.JudgeNetwork.Ring;

/**
 * Moci Sudcu v teréne: znak, zverenec, súboj, vlastný záväzok a tribunál. Kruh je len záznam na serveri, nikoho nezamyká
 * a nemení bloky. Dočasné veci žijú len tu; pri odpojení, smrti alebo vypnutí skončia.
 */
public final class Edict {
    /** Koľko zranenia vráti zverencov ochranca, o koľko tlmí vlastný záväzok a koľko sa strelcovi vráti v tribunáli. */
    static final float ECHO = 0.25F, VOW = 0.6F, BACK = 0.5F;
    /** Mier, ktorý porazený v súboji dlhuje víťazovi (dni). */
    static final int TRUCE = 3;

    /** Vyznačený kruh; {@code foe} len pri súboji. */
    private static final class Circle {
        final ServerLevel level;
        final Vec3 at;
        final int radius, until;
        final UUID owner;
        @Nullable UUID foe;

        Circle(ServerPlayer owner, Vec3 at, Power p) {
            level = owner.level();
            this.at = at;
            radius = p.reach;
            until = level.getServer().getTickCount() + p.lasts * 20;
            this.owner = owner.getUUID();
        }

        boolean holds(Entity e) {
            double dx = e.getX() - at.x, dz = e.getZ() - at.z;
            return e.level() == level && dx * dx + dz * dz <= radius * radius && Math.abs(e.getY() - at.y) < 16;
        }

        boolean fights(UUID id) { return id.equals(owner) || id.equals(foe); }
    }

    private static final Map<Power, Integer> READY = new EnumMap<>(Power.class);
    private static @Nullable Circle duel, vow, tribunal;
    /** Tribunál: kto koho už udrel ako prvý a kedy kto naposledy zranil (pre pravidlo Pokoj). */
    private static final Set<String> FIRST = new HashSet<>();
    private static final Map<UUID, Integer> ANGRY = new HashMap<>();
    /** Obvinené tvory a zvieratá pod ochranou: dokedy. */
    private static final Map<UUID, Integer> ACCUSED = new HashMap<>(), SWORN = new HashMap<>();
    private static final float GUILTY = 1.5F, SHELTER = 0.5F;
    /** Porazený a tik, v ktorom súboj skončil: tá istá rana už nesmie porušiť mier, ktorý z nej vznikol. */
    private static @Nullable UUID fallen;
    private static int fell;
    /** Zranenie, ktoré spôsobil sám zákon, sa už znova nesúdi. */
    private static boolean quiet;

    private Edict() {
    }

    static void reset() {
        READY.clear();
        duel = vow = tribunal = null;
        FIRST.clear();
        ANGRY.clear();
        ACCUSED.clear();
        SWORN.clear();
    }

    /** Ukončí kruhy; prísahy ostávajú. */
    static void stop(MinecraftServer server) {
        duel = vow = tribunal = null;
        FIRST.clear();
        ANGRY.clear();
        rings(server);
    }

    static void quiet(Runnable harm) {
        boolean was = quiet;
        quiet = true;
        try {
            harm.run();
        } finally {
            quiet = was;
        }
    }

    static List<Integer> waits(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        List<Integer> out = new ArrayList<>();
        for (Power p : Power.values()) {
            out.add(Math.max(0, READY.getOrDefault(p, 0) - server.getTickCount()));
        }
        return out;
    }

    static List<Integer> lasts(MinecraftServer server) {
        List<Integer> out = new ArrayList<>();
        for (Power p : Power.values()) {
            Circle c = p == Power.DUEL ? duel : p == Power.VOW ? vow : p == Power.TRIBUNAL ? tribunal : null;
            out.add(c == null ? 0 : Math.max(0, c.until - server.getTickCount()));
        }
        return out;
    }

    static boolean dueling(String who) { return duel != null && duel.fights(UUID.fromString(who)); }

    // ------------------------------------------------------------------ použitie

    public static Refusal select(ServerPlayer sp, int power) {
        if (!JudgeService.is(sp)) return Refusal.NOT_YOURS;
        MinecraftServer server = sp.level().getServer();
        JudgeService.judge(server).selected = Power.of(power);
        JudgeService.dirty(server);
        JudgeService.hud(sp);
        return Refusal.NONE;
    }

    /** Použije vybranú moc. So zakrádaním: znak odpustí, záväzok, súboj a tribunál ukončí. */
    public static Refusal use(ServerPlayer sp, boolean sneaking) {
        if (!JudgeService.is(sp)) return Refusal.NOT_YOURS;
        if (!sp.isAlive() || sp.isSpectator()) return Refusal.BUSY;
        MinecraftServer server = sp.level().getServer();
        Judge j = JudgeService.judge(server);
        Power p = j.selected;
        if (sneaking && (p == Power.VOW && vow != null || p == Power.TRIBUNAL && tribunal != null)) {
            if (p == Power.VOW) vow = null;
            else tribunal = null;
            rings(server);
            JudgeService.hud(sp);
            return Refusal.NONE;
        }
        if (p == Power.OATH) {
            // Prísaha sa píše v okne; na koho sa Sudca pozerá, ten bude sľubovať.
            JudgeMenu.write(sp, aim(sp, p.reach));
            return Refusal.NONE;
        }
        if (READY.getOrDefault(p, 0) > server.getTickCount()) return JudgeService.refuse(sp, Refusal.COOLDOWN);
        Refusal r = switch (p) {
            case MARK -> mark(sp, aim(sp, p.reach), sneaking);
            case WARD -> ward(sp, aim(sp, p.reach));
            case DUEL -> challenge(sp, aim(sp, Power.OATH.reach));
            case VOW -> vow(sp);
            default -> tribunal(sp);
        };
        if (r != Refusal.NONE && r != Refusal.WAITING) return JudgeService.refuse(sp, r);
        Motion.play(sp, switch (p) {
            case OATH, VOW -> Gesture.PRISAHA;
            case MARK, DUEL -> Gesture.UKAZ;
            case WARD -> Gesture.ZASTAV;
            case TRIBUNAL -> Gesture.UDER;
        });
        if (r == Refusal.WAITING) JudgeService.say(sp, "waiting");
        else if (p != Power.DUEL) spend(sp, p);
        JudgeService.dirty(server);
        JudgeService.hud(sp);
        return r;
    }

    private static void spend(ServerPlayer sp, Power p) {
        MinecraftServer server = sp.level().getServer();
        Judge j = JudgeService.judge(server);
        j.used |= 1 << p.ordinal();
        if (!sp.getAbilities().instabuild) READY.put(p, server.getTickCount() + p.wait * 20);
        JudgeService.dirty(server);
    }

    public static @Nullable LivingEntity aim(ServerPlayer sp, int reach) {
        Vec3 eye = sp.getEyePosition(), end = eye.add(sp.getViewVector(1).scale(reach));
        end = sp.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp)).getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(sp.level(), sp, eye, end, new AABB(eye, end).inflate(1), e -> e instanceof LivingEntity && e.isAlive() && e != sp && !e.isSpectator(), 0.35F);
        return hit != null && hit.getEntity() instanceof LivingEntity l ? l : null;
    }

    // ------------------------------------------------------------------ znak a zverenec

    static Refusal mark(ServerPlayer sp, @Nullable LivingEntity at, boolean pardon) {
        if (at == null) return Refusal.NO_TARGET;
        Party p = JudgeService.party(at);
        MinecraftServer server = sp.level().getServer();
        // Tvor nikdy nič neprisahal, Sudca ho preto len obviní: svieti a každá rana mu ublíži viac.
        if (p == null) {
            if (pardon) return ACCUSED.remove(at.getUUID()) == null ? Refusal.NO_BREACH : Refusal.NONE;
            ACCUSED.put(at.getUUID(), server.getTickCount() + Power.MARK.lasts * 20);
            at.addEffect(new MobEffectInstance(MobEffects.GLOWING, Power.MARK.lasts * 20, 0, false, false));
            JudgeService.fx(at, Fx.on(Effect.BREAK, at, 70));
            sound(sp, SoundEvents.ANVIL_LAND, 0.5F, 0.6F);
            return Refusal.NONE;
        }
        if (pardon) return JudgeService.pardon(server, p.id);
        Judge j = JudgeService.judge(server);
        Oath o = j.breach(p.id, JudgeService.day(server));
        // Znak dostane len ten, komu hra naozaj videla porušiť prísahu.
        if (o == null) return Refusal.NO_BREACH;
        o.judged = true;
        JudgeService.mark(server, p, JudgeService.day(server));
        JudgeService.fx(at, Fx.on(Effect.BREAK, at, 70));
        sound(sp, SoundEvents.ANVIL_LAND, 0.5F, 0.6F);
        return Refusal.NONE;
    }

    static Refusal ward(ServerPlayer sp, @Nullable LivingEntity at) {
        if (at == null) return Refusal.NO_TARGET;
        Party p = JudgeService.party(at);
        // Príšera musí Sudcovi na chvíľu slúžiť; pokojný tvor je pod ochranou a rany sa vracajú útočníkovi.
        if (p == null) {
            if (!(at instanceof Mob m)) return Refusal.NO_TARGET;
            int ticks = Power.WARD.lasts * 20;
            if (m instanceof net.minecraft.world.entity.monster.Enemy) sk.realms.elite.arts.Brawl.puppet(sp, m, ticks);
            else SWORN.put(m.getUUID(), sp.level().getServer().getTickCount() + ticks * 10);
            JudgeService.fx(m, Fx.on(Effect.WARD, m, 40));
            sound(sp, SoundEvents.CHAIN_PLACE, 1, 0.6F);
            return Refusal.NONE;
        }
        Oath o = new Oath();
        o.kind = Kind.WARD;
        o.a = p;
        o.b = JudgeService.party(sp);
        o.days = 7;
        return JudgeService.propose(sp, o);
    }

    // ------------------------------------------------------------------ súboj

    /** Hráč musí súhlasiť; tvor súhlasí vždy. Človek z osady sa so Sudcom nebije. */
    static Refusal challenge(ServerPlayer sp, @Nullable LivingEntity at) {
        if (duel != null) return Refusal.BUSY;
        if (at == null) return Refusal.NO_TARGET;
        if (at instanceof ServerPlayer other) {
            Oath o = new Oath();
            o.kind = Kind.DUEL;
            o.a = JudgeService.party(other);
            o.b = JudgeService.party(sp);
            return JudgeService.propose(sp, o);
        }
        if (!(at instanceof Mob m) || JudgeService.party(m) != null) return Refusal.NO_TARGET;
        Refusal r = duel(sp, m);
        if (r == Refusal.NONE) m.setTarget(sp);
        return r;
    }

    static Refusal duel(ServerPlayer sp, LivingEntity foe) {
        if (duel != null) return Refusal.BUSY;
        if (!foe.isAlive() || foe.level() != sp.level() || foe.distanceToSqr(sp) > 16 * 16) return Refusal.FAR;
        Circle c = new Circle(sp, new Vec3((sp.getX() + foe.getX()) / 2, Math.min(sp.getY(), foe.getY()), (sp.getZ() + foe.getZ()) / 2), Power.DUEL);
        if (!c.holds(sp) || !c.holds(foe)) return Refusal.FAR;
        c.foe = foe.getUUID();
        duel = c;
        spend(sp, Power.DUEL);
        sound(sp, SoundEvents.BELL_BLOCK, 1.5F, 0.6F);
        for (LivingEntity e : List.of(sp, foe)) if (e instanceof ServerPlayer p) JudgeService.say(p, "duel.start");
        rings(sp.level().getServer());
        JudgeService.hud(sp);
        return Refusal.NONE;
    }

    /** {@code loser} {@code null} = čas vypršal, nikto neprehral. */
    private static void over(MinecraftServer server, @Nullable LivingEntity loser, String how) {
        Circle c = duel;
        if (c == null) return;
        duel = null;
        rings(server);
        Entity owner = c.level.getEntity(c.owner), foe = c.level.getEntity(c.foe);
        for (Entity e : new Entity[]{owner, foe}) if (e instanceof ServerPlayer p) JudgeService.say(p, "duel." + (loser == null ? "draw" : e == loser ? "lost" : "won") + how);
        if (owner instanceof ServerPlayer sp) JudgeService.hud(sp);
        if (loser == null) return;
        loser.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1200, 1, false, true, true));
        // Porazený hráč dlhuje víťazovi mier; dohodli sa na tom pred súbojom.
        if (owner instanceof ServerPlayer a && foe instanceof ServerPlayer b) {
            Oath o = new Oath();
            o.kind = Kind.PEACE;
            o.a = JudgeService.party(loser == a ? a : b);
            o.b = JudgeService.party(loser == a ? b : a);
            o.days = TRUCE;
            JudgeService.seal(server, o);
        }
    }

    /** Súboj dvoch hráčov sa nekončí smrťou. Vráti {@code true}, ak má padlý prežiť. */
    static boolean spare(LivingEntity fallen) {
        Circle c = duel;
        if (c == null || !c.fights(fallen.getUUID())) return false;
        Entity other = c.level.getEntity(fallen.getUUID().equals(c.owner) ? c.foe : c.owner);
        MinecraftServer server = c.level.getServer();
        if (fallen instanceof ServerPlayer && other instanceof ServerPlayer) {
            fallen.setHealth(2);
            Edict.fallen = fallen.getUUID();
            fell = server.getTickCount();
            over(server, fallen, "");
            return true;
        }
        over(server, fallen, "");
        return false;
    }

    // ------------------------------------------------------------------ vlastný záväzok a tribunál

    private static Refusal vow(ServerPlayer sp) {
        vow = new Circle(sp, sp.position(), Power.VOW);
        sound(sp, SoundEvents.BEACON_ACTIVATE, 1, 0.7F);
        sound(sp, SoundEvents.CHAIN_PLACE, 1, 0.6F);
        rings(sp.level().getServer());
        return Refusal.NONE;
    }

    private static Refusal tribunal(ServerPlayer sp) {
        FIRST.clear();
        ANGRY.clear();
        tribunal = new Circle(sp, sp.position(), Power.TRIBUNAL);
        sound(sp, SoundEvents.BELL_RESONATE, 3, 0.5F);
        sound(sp, SoundEvents.BELL_BLOCK, 3, 0.5F);
        MinecraftServer server = sp.level().getServer();
        rings(server);
        for (ServerPlayer p : sp.level().players()) if (p != sp && tribunal.holds(p)) JudgeService.say(p, "tribunal.enter");
        return Refusal.NONE;
    }

    private static boolean judged(Rule r, LivingEntity e) { return tribunal != null && JudgeService.judge(tribunal.level.getServer()).rule(r) && tribunal.holds(e) && !e.isSpectator(); }

    /** Zákon vykoná následok a pod vinníkom sa na chvíľu rozsvieti reťaz. */
    private static void caught(LivingEntity e, Rule r) {
        JudgeService.fx(e, Fx.on(Effect.STRIKE, e, 24));
        if (e instanceof ServerPlayer p) JudgeService.say(p, "rule." + r.key() + ".caught");
    }

    // ------------------------------------------------------------------ zásahy

    /** Pred zásahom: do súboja nikto nezasiahne a Sudca vo svojom kruhu znesie viac. */
    static void incoming(LivingIncomingDamageEvent e) {
        if (quiet) return;
        LivingEntity victim = e.getEntity();
        Entity by = e.getSource().getEntity();
        Circle d = duel;
        if (d != null && by instanceof LivingEntity && by != victim && d.fights(by.getUUID()) != d.fights(victim.getUUID())) {
            e.setCanceled(true);
            if (by instanceof ServerPlayer p) JudgeService.say(p, "duel.closed");
            return;
        }
        int now = victim.level().getServer().getTickCount();
        if (by != null && ACCUSED.getOrDefault(victim.getUUID(), 0) > now) e.setAmount(e.getAmount() * GUILTY);
        if (by instanceof LivingEntity who && who != victim && SWORN.getOrDefault(victim.getUUID(), 0) > now && victim.level() instanceof ServerLevel l) {
            float back = e.getAmount();
            e.setAmount(back * SHELTER);
            Arts.back(who, () -> quiet(() -> who.hurtServer(l, l.damageSources().thorns(victim), back)));
        }
        if (vow != null && victim.getUUID().equals(vow.owner) && vow.holds(victim)) e.setAmount(e.getAmount() * VOW);
    }

    /** Po skutočnom zranení: prísahy, odraz zverenca a pravidlá tribunálu. */
    static void struck(LivingEntity victim, DamageSource source, float damage) {
        if (quiet || damage <= 0 || !(source.getEntity() instanceof LivingEntity by) || by == victim || !(victim.level() instanceof ServerLevel level)) return;
        MinecraftServer server = level.getServer();
        if (victim.getUUID().equals(fallen) && fell == server.getTickCount()) return;
        Judge j = JudgeService.judge(server);
        String a = JudgeService.who(by), v = JudgeService.who(victim);
        if (v != null && !dueling(v)) {
            Oath w = j.ward(v);
            if (w != null) {
                JudgeService.dirty(server);
                JudgeNetwork.around(level, victim.position(), Fx.between(Effect.WARD, victim, by, 24));
                level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2F, 0.6F);
                Arts.back(by, () -> quiet(() -> by.hurtServer(level, level.damageSources().thorns(victim), damage * ECHO)));
            }
        }
        if (a != null && v != null) JudgeService.struck(server, a, v);
        if (tribunal == null || !tribunal.holds(by)) return;
        ANGRY.put(by.getUUID(), server.getTickCount());
        String pair = by.getUUID() + ">" + victim.getUUID(), back = victim.getUUID() + ">" + by.getUUID();
        if (judged(Rule.FIRST, by) && !FIRST.contains(back) && FIRST.add(pair)) {
            by.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, Math.max(20, tribunal.until - server.getTickCount()), 1, false, true, true));
            caught(by, Rule.FIRST);
        }
        if (judged(Rule.SHOOT, by) && source.getDirectEntity() instanceof Projectile) {
            Arts.back(by, () -> quiet(() -> by.hurtServer(level, level.damageSources().magic(), damage * BACK)));
            caught(by, Rule.SHOOT);
        }
        if (judged(Rule.WEAKER, by) && victim.getHealth() < victim.getMaxHealth() / 2 && by.getHealth() / by.getMaxHealth() > (victim.getHealth() + damage) / victim.getMaxHealth()) {
            Arts.back(by, () -> quiet(() -> by.hurtServer(level, level.damageSources().magic(), damage * BACK)));
            caught(by, Rule.WEAKER);
        }
    }

    // ------------------------------------------------------------------ priebeh

    static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        if (now % 100 == 0) for (Map<UUID, Integer> m : List.of(ACCUSED, SWORN)) m.values().removeIf(t -> t <= now);
        if (duel != null) {
            Entity a = duel.level.getEntity(duel.owner), b = duel.level.getEntity(duel.foe);
            // Kto z kruhu utečie, prehral; kto zmizol zo sveta, tiež.
            if (!(a instanceof LivingEntity x) || !x.isAlive()) over(server, null, "");
            else if (!(b instanceof LivingEntity y) || !y.isAlive()) over(server, null, "");
            else if (!duel.holds(x)) over(server, x, ".fled");
            else if (!duel.holds(y)) over(server, y, ".fled");
            else if (now >= duel.until) over(server, null, "");
        }
        if (vow != null) {
            Entity me = vow.level.getEntity(vow.owner);
            if (now >= vow.until || !(me instanceof ServerPlayer sp) || !sp.isAlive() || !vow.holds(sp)) {
                if (me instanceof ServerPlayer sp) {
                    boolean held = now >= vow.until;
                    JudgeService.say(sp, held ? "vow.held" : "vow.left");
                    sound(sp, held ? SoundEvents.BEACON_POWER_SELECT : SoundEvents.CHAIN_BREAK, 1, held ? 1.2F : 0.7F);
                }
                vow = null;
                rings(server);
                ServerPlayer him = JudgeService.player(server);
                if (him != null) JudgeService.hud(him);
            }
        }
        if (tribunal != null) {
            if (now >= tribunal.until) {
                tribunal = null;
                rings(server);
                ServerPlayer him = JudgeService.player(server);
                if (him != null) JudgeService.hud(him);
            } else if (now % 10 == 0) laws(server, now);
        }
        if (now % 20 == 0 && (duel != null || vow != null || tribunal != null)) rings(server);
    }

    /** Pravidlá, ktoré sa netýkajú rany: beh, skrývanie a pokoj. */
    private static void laws(MinecraftServer server, int now) {
        Circle c = tribunal;
        for (LivingEntity e : c.level.getEntitiesOfClass(LivingEntity.class, new AABB(c.at, c.at).inflate(c.radius, 16, c.radius), LivingEntity::isAlive)) {
            if (judged(Rule.RUN, e) && e.isSprinting() && !e.hasEffect(MobEffects.SLOWNESS)) {
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1, false, true, true));
                caught(e, Rule.RUN);
            }
            if (judged(Rule.HIDE, e) && (e.isInvisible() || e instanceof ServerPlayer p && p.isShiftKeyDown()) && !e.hasEffect(MobEffects.GLOWING)) {
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, false, false, true));
                caught(e, Rule.HIDE);
            }
            if (now % 40 == 0 && judged(Rule.CALM, e) && now - ANGRY.getOrDefault(e.getUUID(), c.until - Power.TRIBUNAL.lasts * 20) >= 200) e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0, true, false, true));
        }
    }

    /** Pošle všetkým blízkym, ktoré kruhy práve platia; prázdny zoznam ich zhasne. */
    static void rings(MinecraftServer server) {
        int now = server.getTickCount();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            List<Ring> out = new ArrayList<>();
            for (Power k : List.of(Power.DUEL, Power.VOW, Power.TRIBUNAL)) {
                Circle c = k == Power.DUEL ? duel : k == Power.VOW ? vow : tribunal;
                if (c == null || c.level != p.level() || p.distanceToSqr(c.at) > 96 * 96) continue;
                out.add(new Ring(k.ordinal(), c.at, c.radius, c.until - now, k == Power.TRIBUNAL ? JudgeService.judge(server).rules : 0));
            }
            JudgeNetwork.send(p, new JudgeNetwork.Rings(out));
        }
    }

    /** Hráč odišiel zo servera alebo do iného sveta. */
    static void gone(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        UUID id = sp.getUUID();
        if (duel != null && duel.fights(id)) over(server, sp, ".fled");
        if (vow != null && vow.owner.equals(id)) vow = null;
        if (tribunal != null && tribunal.owner.equals(id)) tribunal = null;
        rings(server);
    }

    private static void sound(ServerPlayer at, SoundEvent s, float volume, float pitch) { at.level().playSound(null, at.getX(), at.getY(), at.getZ(), s, SoundSource.PLAYERS, volume, pitch); }

    private static void sound(ServerPlayer at, net.minecraft.core.Holder<SoundEvent> s, float volume, float pitch) { sound(at, s.value(), volume, pitch); }
}
