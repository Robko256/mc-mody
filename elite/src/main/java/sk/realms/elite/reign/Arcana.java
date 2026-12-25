package sk.realms.elite.reign;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Reign.Power;
import sk.realms.elite.core.Reign.Servant;
import sk.realms.elite.world.EliteService;

/** Moci agentov a bytostí. Každá mení svet naozaj: na ľudí cez ich myseľ, na hráčov a tvory telesne, nikdy nie len číslom v okne. */
public final class Arcana {
    /** Dosah mocí mysle a telesných mocí; ako dlho drží bublina, zóna a prelud (sekundy). */
    static final int CROWD = 32, REACH = 18, BUBBLE = 15, ZONE = 120, MIRAGE = 30;
    private static final Identifier HELD = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "held");
    /** Znehybnené tvory a tik, keď povolí; premenlivé, do sveta sa neukladá. */
    private static final Map<LivingEntity, Integer> STILL = new HashMap<>();
    private static final Map<LivingEntity, Vec3> CAGED = new HashMap<>();
    private static final List<Zone> ZONES = new ArrayList<>();

    private record Zone(ServerLevel level, Vec3 at, int radius, int until, FormEntity owner) {
    }

    private Arcana() {
    }

    static void reset() {
        STILL.clear();
        CAGED.clear();
        ZONES.clear();
    }

    /** Použije moc. {@code body} je {@code null}, keď služobník práve nemá telo; vtedy pôsobia len moci mysle. */
    static boolean use(MinecraftServer server, Servant s, Power p, @Nullable FormEntity body, ReignService.@Nullable Aim aim) {
        if (!s.has(p) || s.rest[p.ordinal()] > 0) return false;
        ServerLevel level = body != null ? (ServerLevel) body.level() : ReignService.level(server, s.level);
        if (level == null) return false;
        Vec3 at = new Vec3(s.x, s.y, s.z);
        if (!use(server, level, at, body, body, s, p, aim)) return false;
        s.rest[p.ordinal()] = p.rest * 100 / s.boost();
        ReignService.dirty(server);
        return true;
    }

    /** Pre testy a snímky: moc použitá hneď na daný cieľ. */
    public static boolean trial(MinecraftServer server, Servant s, @Nullable LivingEntity at) { return use(server, s, Power.of(s.identity), ReignService.body(s), at == null ? null : new ReignService.Aim((ServerLevel) at.level(), at.position(), at)); }

    /** {@code self} je ten, kto moc naozaj používa: telo agenta, alebo zakladateľ v ňom. */
    static boolean use(MinecraftServer server, ServerLevel level, Vec3 at, @Nullable LivingEntity self, @Nullable FormEntity body, Servant s, Power p, ReignService.@Nullable Aim aim) {
        LivingEntity victim = aim == null ? null : aim.body();
        // Moc nikdy neobráti proti zakladateľovi ani proti vlastným.
        if (victim != null && protectedFrom(server, victim)) victim = null;
        Vec3 spot = aim == null ? at : aim.at();
        UUID founder = EliteService.order(server).founder();
        String lord = founder == null ? "" : founder.toString();
        switch (p) {
            case HEROLD -> {
                for (UUID id : crowd(server, level, spot, s)) Minds.impose(server, id, Emotion.LOYALTY, 85, lord, "#realms_elite.meeting.voice", 3);
                for (LivingEntity e : foes(level, spot, CROWD / 2)) {
                    if (e instanceof Mob m) {
                        m.setTarget(null);
                        m.getNavigation().stop();
                    }
                    still(e, 6);
                }
                ring(level, spot, 0xF0C65A, 8);
                sound(level, spot, SoundEvents.RAID_HORN.value(), 1.4F, 0.9F);
            }
            case KADIDLAR -> {
                for (UUID id : crowd(server, level, spot, s)) {
                    Minds.impose(server, id, Emotion.AFFECTION, 85, lord, "#realms_elite.meeting.voice", 5);
                    Minds.edit(server, id).bond(lord, "#realms_elite.meeting.voice", 25, 35, Minds.day(server));
                }
                List<LivingEntity> mobs = foes(level, spot, REACH);
                // Omámené príšery sa pobijú medzi sebou.
                for (int i = 0; i < mobs.size(); i++) if (mobs.get(i) instanceof Mob m && mobs.size() > 1) m.setTarget(mobs.get((i + 1) % mobs.size()));
                cloud(level, spot, 0xF09AC0, 7, 160);
                sound(level, spot, SoundEvents.BREWING_STAND_BREW, 1.2F, 0.7F);
            }
            case PRACH -> {
                UUID one = aim == null || victim instanceof ServerPlayer ? null : victim != null ? Folk.of(victim) : person(s);
                if (one != null) forget(server, one, 7);
                else if (!(victim instanceof ServerPlayer)) for (UUID id : crowd(server, level, spot, s)) forget(server, id, 3);
                for (LivingEntity e : foes(level, spot, 8)) {
                    if (e instanceof Mob m) m.setTarget(null);
                    effect(e, MobEffects.BLINDNESS, 8, 0);
                }
                if (victim instanceof ServerPlayer v) {
                    effect(v, MobEffects.BLINDNESS, 10, 0);
                    effect(v, MobEffects.NAUSEA, 10, 0);
                }
                cloud(level, spot, 0xD8D2C4, 4, 120);
                sound(level, spot, SoundEvents.SAND_BREAK, 1.4F, 0.5F);
            }
            case NAKAZA -> {
                // Šíri to, čo cíti cieľ (alebo sám nakazený); bez emócie strach.
                UUID source = victim == null || victim instanceof ServerPlayer ? person(s) : Folk.of(victim);
                long day = Minds.day(server);
                Mind.Feeling f = source == null ? null : Minds.of(server, source).strongest(day);
                Emotion e = f == null ? Emotion.FEAR : f.emotion;
                Reign.Plague g = new Reign.Plague();
                g.emotion = e.ordinal();
                g.days = 4;
                for (UUID id : crowd(server, level, spot, s)) if (g.carriers.size() < 8) infect(server, g, id);
                if (!g.carriers.isEmpty()) ReignService.reign(server).plagues.add(g);
                for (LivingEntity m : foes(level, spot, 8)) effect(m, MobEffects.WEAKNESS, 12, 1);
                cloud(level, spot, 0x9AD05A, 5, 120);
                sound(level, spot, SoundEvents.ZOMBIE_INFECT, 1, 0.8F);
            }
            case FATAMORGANA -> {
                if (self == null) return false;
                effect(self, MobEffects.INVISIBILITY, MIRAGE, 0);
                for (int i = 0; i < 4; i++) {
                    FormEntity d = ReignContent.AGENT.get().create(level, EntitySpawnReason.TRIGGERED);
                    if (d == null) continue;
                    double a = Math.PI * i / 2 + 0.6;
                    d.show(s.being ? Power.FATAMORGANA.ordinal() : s.identity, 1);
                    d.fades = MIRAGE * 20;
                    d.snapTo(at.x + Math.cos(a) * 3, at.y, at.z + Math.sin(a) * 3, (float) Math.toDegrees(a) - 90, 0);
                    level.addFreshEntity(d);
                    for (LivingEntity e : foes(level, at, REACH)) if (e instanceof Mob m && level.getRandom().nextBoolean()) m.setTarget(d);
                }
                if (self instanceof FormEntity fe) fe.setTarget(null);
                cloud(level, at, 0xFFC86A, 3, 100);
                sound(level, at, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.2F, 1);
            }
            case KOLOS -> {
                if (self == null) return false;
                for (LivingEntity e : around(level, self.position(), 6, self)) {
                    hurt(level, self, e, 8 + s.grown / 10F);
                    Vec3 away = e.position().subtract(self.position()).normalize();
                    e.push(away.x * 1.1, 0.55, away.z * 1.1);
                    e.hurtMarked = true;
                }
                level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.2, at.z, 6, 2, 0.1, 2, 0);
                ring(level, at, 0x8A8A94, 6);
                sound(level, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4F, 0.6F);
            }
            case LOVEC -> {
                if (self == null || victim == null) return false;
                effect(victim, MobEffects.GLOWING, 120, 0);
                // Skočí rovno na obeť, nech je akokoľvek ďaleko v dohľade.
                Vec3 to = victim.position().subtract(victim.getLookAngle().multiply(1.6, 0, 1.6));
                if (level.noCollision(self, self.getDimensions(self.getPose()).makeBoundingBox(to))) move(self, to);
                hurt(level, self, victim, 9 * s.boost() / 100F);
                sound(level, at, SoundEvents.CROSSBOW_SHOOT, 1.2F, 0.7F);
            }
            case STRAZCA -> {
                if (self == null) return false;
                ZONES.removeIf(z -> z.owner == body);
                ZONES.add(new Zone(level, self.position(), 10, server.getTickCount() + ZONE * 20, body));
                ring(level, at, 0xCFE3FF, 10);
                sound(level, at, SoundEvents.BEACON_ACTIVATE, 1.4F, 1.2F);
            }
            case ROJ -> {
                int n = 0;
                for (LivingEntity e : victims(level, spot, REACH, self, victim)) {
                    if (n++ >= 6) break;
                    still(e, 8);
                    effect(e, MobEffects.WEAKNESS, 12, 1);
                    hurt(level, self, e, 4 * s.boost() / 100F);
                    line(level, at.add(0, 1.4, 0), e.position().add(0, 1, 0), new DustParticleOptions(0xF2C230, 0.8F));
                }
                if (n == 0) return false;
                sound(level, at, SoundEvents.BEEHIVE_WORK, 1.6F, 1.2F);
            }
            case BURKAR -> {
                List<LivingEntity> v = victims(level, spot, REACH, self, victim);
                for (int i = 0; i < Math.min(4, v.size()); i++) {
                    LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
                    if (bolt == null) break;
                    // Blesk je len obraz: nič nezapáli, zraní len zasiahnutého.
                    bolt.setVisualOnly(true);
                    bolt.snapTo(v.get(i).position());
                    level.addFreshEntity(bolt);
                    hurt(level, self, v.get(i), 12 * s.boost() / 100F);
                }
                if (level.canHaveWeather() && !level.isThundering()) server.setWeatherParameters(0, 20 * 240, true, true);
                sound(level, at, SoundEvents.TRIDENT_THUNDER.value(), 1.4F, 0.9F);
            }
            case ZVONAR -> {
                if (victim == null) return false;
                still(victim, BUBBLE);
                CAGED.put(victim, victim.position());
                FormEntity b = ReignContent.BUBBLE.get().create(level, EntitySpawnReason.TRIGGERED);
                if (b != null) {
                    b.setNoAi(true);
                    b.setNoGravity(true);
                    b.setInvulnerable(true);
                    b.fades = BUBBLE * 20;
                    b.getAttribute(Attributes.SCALE).setBaseValue(Math.max(1, victim.getBbHeight() / 1.9));
                    b.snapTo(victim.position());
                    level.addFreshEntity(b);
                }
                if (victim instanceof ServerPlayer v) v.sendOverlayMessage(Component.translatable("realms_elite.reign.bubble", BUBBLE));
                sound(level, spot, SoundEvents.BELL_RESONATE, 2, 1.3F);
            }
            case PRIECHODNIK -> {
                // Privedie cieľ k zakladateľovi; bez cieľa privedie zakladateľa k sebe.
                ServerPlayer lordly = ReignService.founder(server);
                if (lordly == null) return false;
                if (victim == null) {
                    if (self == lordly || body == null) return false;
                    sk.realms.elite.astral.AstralService.go(lordly, level, at.add(1, 0, 1), lordly.getYRot());
                } else {
                    Vec3 to = lordly.position().add(Vec3.directionFromRotation(0, lordly.getYRot()).scale(2.5));
                    if (victim.level() != lordly.level() && !(victim instanceof ServerPlayer)) return false;
                    if (!lordly.level().noCollision(victim, victim.getDimensions(victim.getPose()).makeBoundingBox(to))) to = lordly.position();
                    level.sendParticles(ParticleTypes.REVERSE_PORTAL, spot.x, spot.y + 1, spot.z, 60, 0.4, 0.8, 0.4, 0.05);
                    if (victim instanceof ServerPlayer v) sk.realms.elite.astral.AstralService.go(v, lordly.level(), to, v.getYRot());
                    else victim.teleportTo(to.x, to.y, to.z);
                }
                sound(level, at, SoundEvents.PLAYER_TELEPORT, 1.2F, 0.6F);
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ ľudia

    private static @Nullable UUID person(Servant s) {
        try {
            return s.target.isEmpty() ? s.being ? null : s.uuid() : UUID.fromString(s.target);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Ľudia v okolí podľa adresára: aj tí, ktorých telo práve nie je vo svete. Samotný agent medzi nimi nie je. */
    static List<UUID> crowd(MinecraftServer server, ServerLevel level, Vec3 at, Servant s) {
        List<UUID> out = new ArrayList<>();
        for (Folk.Person p : Folk.all(server).values()) {
            if (p.id().toString().equals(s.person)) continue;
            Folk.Where w = Folk.where(server, p.id());
            if (w != null && w.level() == level.dimension() && w.pos().distToCenterSqr(at) <= CROWD * CROWD) out.add(p.id());
        }
        UUID aimed = person(s);
        if (aimed != null && !aimed.toString().equals(s.person) && !out.contains(aimed) && Folk.find(server, aimed) != null) out.add(aimed);
        return out;
    }

    /** Vymaže z pamäti posledné dni a s nimi aj city, ktoré v nich vznikli. */
    static void forget(MinecraftServer server, UUID id, int days) {
        long from = Minds.day(server) - days;
        Mind m = Minds.edit(server, id);
        m.memories.removeIf(x -> x.day >= from);
        m.feelings.removeIf(f -> f.day >= from && !f.imposed);
        m.talked.values().removeIf(d -> d >= from);
    }

    private static void infect(MinecraftServer server, Reign.Plague g, UUID id) {
        if (g.carriers.contains(id.toString())) return;
        g.carriers.add(id.toString());
        Minds.impose(server, id, Emotion.values()[Math.floorMod(g.emotion, Emotion.values().length)], 80, "", "", 4);
    }

    /** Raz za deň: každý nakazený nakazí jedného suseda z toho istého miesta, najviac štyridsať ľudí. */
    static void spread(MinecraftServer server, Reign r) {
        if (r.plagues.isEmpty()) return;
        Map<UUID, Folk.Person> all = Folk.all(server);
        for (Iterator<Reign.Plague> it = r.plagues.iterator(); it.hasNext(); ) {
            Reign.Plague g = it.next();
            if (--g.days <= 0) {
                it.remove();
                continue;
            }
            Random random = new Random(r.day * 31 + g.emotion);
            for (String c : List.copyOf(g.carriers)) {
                Folk.Person who = all.get(UUID.fromString(c));
                if (who == null || who.roles().isEmpty() || g.carriers.size() >= 40) continue;
                String place = who.roles().getFirst().place();
                List<Folk.Person> near = all.values().stream().filter(p -> !g.carriers.contains(p.id().toString()) && p.roles().stream().anyMatch(x -> x.place().equals(place))).toList();
                if (!near.isEmpty()) infect(server, g, near.get(random.nextInt(near.size())).id());
            }
        }
    }

    // ------------------------------------------------------------------ telá

    private static boolean protectedFrom(MinecraftServer server, LivingEntity e) { return e instanceof FormEntity || EliteService.order(server).seats.contains(e.getUUID().toString()) || Possession.husk(e); }

    private static List<LivingEntity> around(ServerLevel level, Vec3 at, double r, @Nullable Entity not) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r, 6, r), e -> e != not && e.isAlive() && !e.isSpectator() && !(e instanceof ServerPlayer p && p.isCreative())
                && !protectedFrom(level.getServer(), e) && Folk.of(e) == null && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand) && !(e instanceof sk.realms.elite.world.InsectEntity));
    }

    /** Nepriateľské tvory. */
    private static List<LivingEntity> foes(ServerLevel level, Vec3 at, double r) { return around(level, at, r, null).stream().filter(e -> e instanceof Enemy).toList(); }

    /** Najprv určený cieľ, potom nepriateľské tvory v okolí. */
    private static List<LivingEntity> victims(ServerLevel level, Vec3 at, double r, @Nullable Entity self, @Nullable LivingEntity first) {
        List<LivingEntity> out = new ArrayList<>();
        if (first != null && first != self && first.isAlive()) out.add(first);
        for (LivingEntity e : foes(level, at, r)) if (e != first && e != self) out.add(e);
        return out;
    }

    private static void hurt(ServerLevel level, @Nullable LivingEntity self, LivingEntity e, float damage) { e.hurtServer(level, self == null ? level.damageSources().magic() : self instanceof ServerPlayer p ? level.damageSources().playerAttack(p) : level.damageSources().mobAttack(self), damage); }

    private static void effect(LivingEntity e, Holder<MobEffect> effect, int seconds, int level) { e.addEffect(new MobEffectInstance(effect, seconds * 20, level, false, true)); }

    /** Znehybní tvora alebo hráča; povolí samo, aj keď ten, kto ho drží, zmizne. */
    static void still(LivingEntity e, int seconds) {
        MinecraftServer server = e.level().getServer();
        if (server == null) return;
        hold(e, true);
        STILL.merge(e, server.getTickCount() + seconds * 20, Math::max);
    }

    public static boolean held(Entity e) { return e instanceof LivingEntity l && STILL.containsKey(l); }

    private static void hold(LivingEntity e, boolean on) {
        for (Holder<Attribute> a : List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH, Attributes.FLYING_SPEED)) {
            var i = e.getAttribute(a);
            if (i == null) continue;
            i.removeModifier(HELD);
            if (on) i.addTransientModifier(new AttributeModifier(HELD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    static void move(LivingEntity e, Vec3 to) {
        e.teleportTo(to.x, to.y, to.z);
        e.resetFallDistance();
    }

    static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        STILL.entrySet().removeIf(x -> {
            if (!x.getKey().isRemoved() && x.getValue() > now) return false;
            hold(x.getKey(), false);
            CAGED.remove(x.getKey());
            return true;
        });
        for (var c : CAGED.entrySet()) if (now % 5 == 0 && c.getKey().position().distanceToSqr(c.getValue()) > 0.6) move(c.getKey(), c.getValue());
        if (ZONES.isEmpty() || now % 5 != 0) return;
        ZONES.removeIf(z -> now > z.until || z.owner != null && z.owner.isRemoved());
        for (Zone z : ZONES) {
            for (LivingEntity e : around(z.level, z.at, z.radius, null)) {
                if (!(e instanceof Enemy) && !(e instanceof ServerPlayer)) continue;
                Vec3 out = e.position().subtract(z.at).multiply(1, 0, 1);
                if (out.lengthSqr() > z.radius * z.radius) continue;
                out = out.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : out.normalize();
                e.push(out.x * 0.9, 0.25, out.z * 0.9);
                e.hurtMarked = true;
                if (e instanceof ServerPlayer p) p.sendOverlayMessage(Component.translatable("realms_elite.reign.zone"));
            }
            if (now % 10 == 0) for (int h = 0; h < 3; h++) ring(z.level, z.at.add(0, h * 0.9, 0), h == 0 ? 0x7A3CF0 : 0xCFE3FF, z.radius);
        }
    }

    // ------------------------------------------------------------------ obraz a zvuk

    static void ring(ServerLevel level, Vec3 at, int color, double r) {
        ParticleOptions dust = new DustParticleOptions(color, 1.4F);
        for (int i = 0; i < 48; i++) {
            double a = Math.PI * 2 * i / 48;
            level.sendParticles(dust, at.x + Math.cos(a) * r, at.y + 0.3, at.z + Math.sin(a) * r, 2, 0.05, 0.3, 0.05, 0);
        }
    }

    private static void cloud(ServerLevel level, Vec3 at, int color, double r, int n) { level.sendParticles(new DustParticleOptions(color, 2.2F), at.x, at.y + 1.2, at.z, n, r / 2, 0.8, r / 2, 0.02); }

    private static void line(ServerLevel level, Vec3 a, Vec3 b, ParticleOptions p) {
        int n = (int) (a.distanceTo(b) * 3) + 1;
        for (int i = 0; i <= n; i++) level.sendParticles(p, a.x + (b.x - a.x) * i / n, a.y + (b.y - a.y) * i / n + Math.sin(Math.PI * i / n), a.z + (b.z - a.z) * i / n, 1, 0.04, 0.04, 0.04, 0);
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent s, float volume, float pitch) { level.playSound(null, BlockPos.containing(at), s, SoundSource.PLAYERS, volume, pitch); }
}
