package sk.realms.elite.reign;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.elite.core.Kind;
import sk.realms.elite.core.Akuma;
import sk.realms.elite.core.Reign.Refusal;
import sk.realms.elite.core.Reign.Servant;
import sk.realms.elite.core.Senti;

/**
 * Obyčajné tvory v moci Argosa. Každá moc, amok aj akuma musí niečo robiť aj vo svete bez ľudí: čo pravidlo druhu robí s mysľou
 * človeka, to tu má tvor ako náladu. Nálady sú na chvíľu a do sveta sa neukladajú (docs/elite/14).
 */
public final class Beasts {
    /** Bije všetko okolo, uteká, poslúcha Argosa, stojí, na nikoho neútočí. */
    enum Mood { RAGE, FEAR, LOYAL, STILL, CALM }

    private record Held(Mood mood, int until, @Nullable LivingEntity prey) {
    }

    /** Značka podoby tvora vo svete amoka; po načítaní sveta sa taká podoba zahodí. */
    static final String IMAGE = "realms_elite_image";
    private static final Map<Mob, Held> MOODS = new HashMap<>();

    private Beasts() {
    }

    static void reset() { MOODS.clear(); }

    static boolean is(@Nullable Entity e) { return e instanceof Mob m && !(e instanceof sk.realms.economy.people.Person) && !(e instanceof sk.realms.elite.world.InsectEntity) && m.isAlive() && !m.entityTags().contains(IMAGE) && !Possession.husk(m) && Folk.of(e) == null; }

    static @Nullable Mob find(MinecraftServer server, @Nullable UUID id) {
        if (id != null) for (ServerLevel l : server.getAllLevels()) if (l.getEntity(id) instanceof Mob m && is(m)) return m;
        return null;
    }

    /** Tvory okolo miesta, najbližšie prvé. */
    static List<Mob> near(ServerLevel level, Vec3 at, double r) {
        List<Mob> out = level.getEntitiesOfClass(Mob.class, new AABB(at, at).inflate(r), e -> is(e) && e.distanceToSqr(at) < r * r);
        out.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(at)));
        return out;
    }

    static String name(LivingEntity e) { return e.hasCustomName() ? e.getCustomName().getString() : "#" + e.getType().getDescriptionId(); }

    // ------------------------------------------------------------------ zánik a uloženie

    /** Telo sa pred očami rozpadne na hmotu, ktorú si vtiahne {@code to}; bez neho sa rozletí na mory. Zo sveta ho odstráni volajúci. */
    static void vanish(Entity e, @Nullable Entity to) { PlumeNetwork.near(e, new PlumeNetwork.Fx(PlumeNetwork.VANISH, e.getId(), to == null ? 0 : to.getId() + 1)); }

    /** Tvor zanikne morfingom, bez rany a bez obláčika. Veľkého bossa to len ťažko zraní, inak by po ňom ostal rozbitý súboj. */
    static void wipe(LivingEntity e, @Nullable Entity to) {
        if (!(e.level() instanceof ServerLevel level)) return;
        if (e.is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)) {
            e.hurtServer(level, level.damageSources().magic(), 120);
            return;
        }
        vanish(e, to);
        e.ejectPassengers();
        e.stopRiding();
        e.discard();
    }

    /** Celý tvor ako text; prázdny = uložiť sa nedá. */
    static String save(Entity e) {
        var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, e.registryAccess());
        e.ejectPassengers();
        e.stopRiding();
        return e.save(out) ? out.buildResult().toString() : "";
    }

    static @Nullable Entity load(ServerLevel level, String beast) {
        try {
            var in = net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), net.minecraft.nbt.TagParser.parseCompoundFully(beast));
            return net.minecraft.world.entity.EntityType.create(in, level, EntitySpawnReason.LOAD).orElse(null);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            com.mojang.logging.LogUtils.getLogger().warn("Tvora sa nepodarilo vrátiť: {}", beast, e);
            return null;
        }
    }

    /** Vráti tvora do sveta presne takého, aký bol. */
    static @Nullable Entity release(ServerLevel level, String beast, Vec3 at) {
        Entity e = load(level, beast);
        if (e == null) return null;
        // Kým bol preč, jeho kus sveta mohol zmiznúť z pamäti; bez neho by sa stratil.
        level.getChunk(BlockPos.containing(at));
        e.snapTo(at.x, at.y, at.z, e.getYRot(), 0);
        e.setDeltaMovement(Vec3.ZERO);
        e.resetFallDistance();
        level.addFreshEntity(e);
        return e;
    }

    // ------------------------------------------------------------------ nálady

    /** Čo s tvorom urobí ľudský cit. */
    static Mood mood(Emotion e) {
        return switch (e) {
            case ANGER, REVENGE, INJUSTICE, ENVY, AMBITION -> Mood.RAGE;
            case FEAR -> Mood.FEAR;
            case SADNESS, FRUSTRATION -> Mood.STILL;
            case CONTENT -> Mood.CALM;
            default -> Mood.LOYAL;
        };
    }

    /** Koná pod mocou zakladateľa, nie sám od seba. */
    public static boolean swayed(Mob m) { return MOODS.containsKey(m); }

    static @Nullable Mood of(Mob m) { return MOODS.get(m) instanceof Held h ? h.mood : null; }

    static void feel(Mob m, Mood mood, int seconds) { feel(m, mood, seconds, null); }

    static void feel(Mob m, Mood mood, int seconds, @Nullable LivingEntity prey) {
        MinecraftServer server = m.level().getServer();
        if (server == null) return;
        m.setTarget(null);
        m.getNavigation().stop();
        MOODS.put(m, new Held(mood, server.getTickCount() + seconds * 20, prey));
        if (mood == Mood.STILL) Arcana.still(m, seconds);
        if (mood == Mood.FEAR) Arcana.effect(m, MobEffects.SPEED, seconds, 0);
    }

    static int feel(List<Mob> all, Mood mood, int seconds) {
        for (Mob m : all) feel(m, mood, seconds);
        return all.size();
    }

    /** Koľko tvorov je okolo a koľko z nich má pokoj a strach. */
    public static int[] census(ServerPlayer sp, double r) {
        int[] out = new int[3];
        for (Mob m : near(sp.level(), sp.position(), r)) {
            out[0]++;
            if (of(m) == Mood.CALM || of(m) == Mood.LOYAL) out[1]++;
            if (of(m) == Mood.FEAR) out[2]++;
        }
        return out;
    }

    public static int sway(ServerPlayer sp, double r, boolean calm, int seconds) { return feel(near(sp.level(), sp.position(), r), calm ? Mood.CALM : Mood.FEAR, seconds); }

    /** Vplyv vyjde z Argosa: kŕdeľ a kruh po zemi. */
    public static void wave(ServerPlayer sp, Act what) {
        Arcana.burst(sp.level(), what, sp.getX(), sp.getEyeY(), sp.getZ(), 9, 0.4);
        Arcana.ring(sp.level(), sp.position(), what, 24);
    }

    static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        if (MOODS.isEmpty() || now % 5 != 0) return;
        MOODS.entrySet().removeIf(x -> x.getKey().isRemoved() || !x.getKey().isAlive() || x.getValue().until < now);
        ServerPlayer lord = ReignService.founder(server);
        for (var x : List.copyOf(MOODS.entrySet())) live(x.getKey(), x.getValue(), lord, now);
    }

    private static void live(Mob m, Held h, @Nullable ServerPlayer lord, int now) {
        ServerLevel level = (ServerLevel) m.level();
        LivingEntity foe = null;
        switch (h.mood) {
            case STILL, CALM -> {
                m.setTarget(null);
                return;
            }
            case FEAR -> {
                m.setTarget(null);
                if (m.getNavigation().isDone() || now % 40 == 0) {
                    Vec3 from = lord != null && lord.level() == level ? lord.position() : m.position().add(1, 0, 0), way = m.position().subtract(from).multiply(1, 0, 1);
                    double turn = (level.getRandom().nextDouble() - 0.5) * 1.2;
                    way = (way.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : way.normalize()).yRot((float) turn).scale(14).add(m.position());
                    m.getNavigation().moveTo(way.x, m.getY(), way.z, 1.5);
                }
                return;
            }
            case RAGE -> {
                foe = h.prey != null && h.prey.isAlive() && h.prey.level() == level ? h.prey : null;
                if (foe == null) for (Mob e : near(level, m.position(), 18)) if (e != m && of(e) != Mood.LOYAL) {
                    foe = e;
                    break;
                }
            }
            case LOYAL -> {
                if (lord == null || lord.level() != level) return;
                if (m.getTarget() == lord) m.setTarget(null);
                for (LivingEntity e : new LivingEntity[] {lord.getLastHurtByMob(), lord.getLastHurtMob()}) if (e != null && e != m && e.isAlive() && e.level() == level && e.distanceToSqr(m) < 32 * 32 && !Arcana.protectedFrom(level.getServer(), e) && !(e instanceof Mob o && of(o) == Mood.LOYAL)) foe = e;
                if (foe == null) for (Mob e : near(level, m.position(), 14)) if (e != m && e instanceof Enemy && of(e) != Mood.LOYAL) {
                    foe = e;
                    break;
                }
                if (foe == null && m.distanceToSqr(lord) > 25 && now % 20 == 0) m.getNavigation().moveTo(lord, 1.2);
            }
        }
        if (foe == null) return;
        // Aj ovca sa bije: kto útočiť nevie, udrie sám od seba.
        if (m.getTarget() != foe) m.setTarget(foe);
        if (now % 10 == 0) m.getNavigation().moveTo(foe, 1.25);
        double reach = m.getBbWidth() / 2 + foe.getBbWidth() / 2 + 1.1;
        if (now % 20 != 0 || m.distanceToSqr(foe) > reach * reach) return;
        m.swing(InteractionHand.MAIN_HAND, true);
        foe.hurtServer(level, level.damageSources().mobAttack(m), m.getAttribute(Attributes.ATTACK_DAMAGE) == null ? 3 : (float) Math.max(3, m.getAttributeValue(Attributes.ATTACK_DAMAGE)));
    }

    // ------------------------------------------------------------------ amoky a akumovia

    /** Moc, ktorá inak siaha na myseľ človeka, na ukázaného tvora; {@code false} = tento druh s tvorom nič nezmôže. */
    static boolean use(Amok.Here c, Mob m) {
        Kind k = c.s.kind();
        if (k == Senti.MUSE) return paint(c, m);
        if (k == Senti.SENTIDOUBLE || k == Akuma.STRINGS || k == Akuma.BRIDE) feel(m, Mood.LOYAL, 180);
        else if (k == Senti.LODGER) feel(m, Mood.FEAR, 60);
        else if (k == Akuma.GOVERNESS || k == Akuma.POSTSCRIPT) feel(m, Mood.STILL, 12);
        else if (k == Akuma.MAJORITY) {
            // Väčšina sa postaví proti jednému.
            for (Mob x : near(c.level, m.position(), 20)) if (x != m) feel(x, Mood.RAGE, 20, m);
            feel(m, Mood.FEAR, 20);
        } else if (k == Akuma.BLACKOUT) feel(m, Mood.CALM, 30);
        else if (k == Akuma.ECHO) {
            Arcana.effect(m, MobEffects.GLOWING, 60, 0);
            feel(m, Mood.FEAR, 15);
        } else if (k == Akuma.HEIST) return rob(c, m);
        else return false;
        Arcana.burst(c.level, c.s.senti > 0 ? Act.PERO : Act.MORA, m.getX(), m.getY() + m.getBbHeight() * 0.7, m.getZ(), 4, 0.3);
        return true;
    }

    /** Moc na všetkých okolo; koľkých tvorov sa dotkla. */
    static int area(Amok.Here c) {
        Kind k = c.s.kind();
        if (k == Senti.IDOL) return feel(near(c.level, c.at, 20), Mood.LOYAL, 120);
        if (k == Senti.SAINT) {
            List<Mob> all = near(c.level, c.at, 24);
            for (Mob m : all) m.heal(m.getMaxHealth());
            return feel(all, Mood.CALM, 180);
        }
        if (k == Senti.DARE) return feel(near(c.level, c.at, 28), Mood.RAGE, 40);
        if (k == Senti.DOOMSDAY) return feel(near(c.level, c.at, 48), Mood.FEAR, 60);
        if (k == Akuma.VERBATIM) return feel(near(c.level, c.at, 20), Mood.STILL, 10);
        if (k == Akuma.INSOMNIA) return feel(near(c.level, c.at, 40), Mood.FEAR, 30);
        if (k == Senti.WIDOW) {
            // Mŕtvi idú za ňou, živí od nej.
            List<Mob> all = near(c.level, c.at, 32);
            for (Mob m : all) feel(m, m.isInvertedHealAndHarm() ? Mood.LOYAL : Mood.FEAR, m.isInvertedHealAndHarm() ? 240 : 20);
            return all.size();
        }
        if (k == Senti.DOCTOR) {
            List<Mob> all = near(c.level, c.at, 20);
            for (Mob m : all) {
                Arcana.effect(m, MobEffects.WITHER, 14, 1);
                Arcana.effect(m, MobEffects.SLOWNESS, 14, 1);
            }
            return all.size();
        }
        if (k == Senti.THEATRE) {
            List<Mob> all = near(c.level, c.at, 32);
            if (all.size() < 2) return 0;
            // Dvaja hrajú súboj na život a na smrť, ostatní sa dívajú.
            feel(all, Mood.STILL, 15);
            feel(all.get(0), Mood.RAGE, 60, all.get(1));
            feel(all.get(1), Mood.RAGE, 60, all.get(0));
            free(all.get(0));
            free(all.get(1));
            return 2;
        }
        if (k == Senti.BUTLER) {
            int n = 0;
            for (Mob m : near(c.level, c.at, 32)) if (rob(c, m)) n++;
            return n;
        }
        return 0;
    }

    private static void free(Mob m) { Arcana.unstill(m); }

    /** Namaľovaný tvor zmizne do portrétu a Argos ho pustí, kde chce. */
    private static boolean paint(Amok.Here c, Mob m) {
        ServerPlayer to = ReignService.master(c.server, c.s);
        if (to == null) to = ReignService.founder(c.server);
        String id = m.getUUID().toString(), name = name(m);
        if (to == null || c.hold(m) == null) return false;
        ReignService.give(to, PortraitItem.create(c.s.id, id, name));
        c.sound(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 1, 0.8F);
        c.report("muse.painted", Folk.name(name));
        return true;
    }

    /** Vezme tvorovi, čo má na sebe; kto nemá nič, dá aspoň hrudku zlata. */
    private static boolean rob(Amok.Here c, Mob m) {
        ServerPlayer lord = ReignService.founder(c.server);
        if (lord == null || !m.addTag("realms_elite_robbed")) return false;
        boolean any = false;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack has = m.getItemBySlot(slot);
            if (has.isEmpty()) continue;
            m.setItemSlot(slot, ItemStack.EMPTY);
            ReignService.give(lord, has);
            any = true;
        }
        if (!any) ReignService.give(lord, new ItemStack(Items.GOLD_NUGGET, 1 + c.level.getRandom().nextInt(4)));
        Arcana.fly(c.level, m.position().add(0, 1, 0), lord.position().add(0, 1, 0), Act.MINCA);
        return true;
    }

    /** Prečo sa nič nestalo, keď tu nie je človek. */
    static boolean lonely(Refusal r) { return r == Refusal.NO_PERSON || r == Refusal.NO_TARGET || r == Refusal.EMPTY; }

    /** Deň s údelom vo svete bez ľudí: robí svoje na najbližšom tvorovi. */
    static void fate(Amok.Here c, Servant s) {
        if (!c.near(96).isEmpty()) return;
        if (area(c) > 0) return;
        List<Mob> all = near(c.level, c.at, 48);
        if (!all.isEmpty() && s.kind().aims() && Amok.of(s).use(c, new Amok.Aimed(null, null, all.getFirst())) != Refusal.NONE) use(c, all.getFirst());
    }
}
