package sk.realms.elite.reign;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.astral.BroodEntity;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.core.Flock;
import sk.realms.elite.core.Flock.Might;
import sk.realms.elite.core.Order;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Reign.Power;
import sk.realms.elite.core.Reign.Refusal;
import sk.realms.elite.core.Reign.Servant;
import sk.realms.elite.core.Senti;
import sk.realms.elite.world.EliteService;
import sk.realms.elite.world.Influence;

/** Osem mocí kolesa: štyri páva a štyri mory (docs/elite/08). Všetko sa robí pohľadom a rukou, o všetkom rozhoduje server. */
public final class Plumes {
    /** Koľko úderov vydrží kukla s človekom. */
    private static final int SHELL = 5;
    /** Komu na chvíľu zhasla moc (Vytrhnutie), do ktorého tiku. */
    private static final Map<UUID, Integer> MUTED = new HashMap<>();
    /** Tik servera, do ktorého svieti plášť, a kukly, ktoré o chvíľu puknú. */
    private static int eyes;
    private static final Map<Integer, Integer> HATCH = new HashMap<>();

    private Plumes() {
    }

    static void reset() {
        MUTED.clear();
        HATCH.clear();
        eyes = 0;
        Props.reset();
    }

    public static Flock flock(MinecraftServer server) { return ReignService.reign(server).flock; }

    public static boolean muted(ServerPlayer sp) { return MUTED.getOrDefault(sp.getUUID(), 0) > sp.level().getServer().getTickCount(); }

    static void say(ServerPlayer sp, String key, Object... args) { sp.sendOverlayMessage(Component.translatable("realms_elite.might." + key, args)); }

    static void say(ServerPlayer sp, Refusal r) { if (r != Refusal.NONE) sp.sendOverlayMessage(Component.translatable("realms_elite.reign.refusal." + r.name().toLowerCase(java.util.Locale.ROOT))); }

    // ------------------------------------------------------------------ koleso

    public static void select(ServerPlayer sp, int might) {
        if (!EliteService.acting(sp)) return;
        flock(sp.level().getServer()).selected = Might.of(might).ordinal();
        ReignService.dirty(sp.level().getServer());
        hud(sp);
    }

    /** Krátky stisk R: zvolená moc. V zakrádaní a pri pohľade na vlastné sentimonštrum ho lusknutím zruší. */
    public static Refusal use(ServerPlayer sp, boolean sneak) {
        MinecraftServer server = sp.level().getServer();
        Refusal r;
        if (sneak && EliteService.acting(sp) && Possession.target(sp, 64) instanceof FormEntity f && ReignService.of(f) instanceof Servant s && s.senti > 0) {
            ReignService.end(server, s, Map.of());
            r = Refusal.NONE;
        } else r = use(sp, Might.of(flock(server).selected));
        say(sp, r);
        hud(sp);
        return r;
    }

    public static Refusal use(ServerPlayer sp, Might m) {
        if (!EliteService.acting(sp)) return Refusal.NOT_FOUNDER;
        if (!EliteService.magic(sp)) return Refusal.MAGIC;
        if (Possession.away(sp)) return Refusal.BUSY;
        MinecraftServer server = sp.level().getServer();
        Flock f = flock(server);
        long day = Minds.day(server);
        if (!f.ready(m, day)) return Refusal.RESTING;
        Refusal r = switch (m) {
            case AKUMA -> akuma(sp);
            case KRDEL -> swarm(sp);
            case KUKLA -> cocoon(sp);
            case NOC -> night(sp);
            case PIERKO -> {
                // Výber jedného z pätnástich spraví koleso na obrazovke, pierko sa minie až potom.
                if (ReignService.reign(server).feathers() <= 0) yield Refusal.NO_FEATHER;
                PlumeNetwork.send(sp, new PlumeNetwork.Fx(PlumeNetwork.CHOOSE, 0, 0));
                yield Refusal.NONE;
            }
            case VYTRHNUTIE -> rip(sp);
            case OCI -> hundred(sp);
            case DVOJNIK -> Possession.target(sp, m.reach) instanceof LivingEntity l && !(l instanceof ServerPlayer) && Folk.of(l) != null ? summon(sp, Senti.DVOJNIK.ordinal()) : Refusal.NO_TARGET;
        };
        if (r == Refusal.NONE && m != Might.PIERKO && m != Might.DVOJNIK || r == Refusal.REFUSED && m == Might.AKUMA) f.spend(m, day);
        if (r == Refusal.NONE) f.used = true;
        ReignService.dirty(server);
        return r;
    }

    /** Emócia určuje, čo z človeka bude. */
    public static Power born(Emotion e) {
        return switch (e) {
            case ANGER -> Power.KOLOS;
            case FEAR -> Power.NAKAZA;
            case SADNESS -> Power.PRACH;
            case FRUSTRATION -> Power.BURKAR;
            case ENVY -> Power.FATAMORGANA;
            case AMBITION -> Power.HEROLD;
            case CONTENT -> Power.KADIDLAR;
            case TRUST -> Power.PRIECHODNIK;
            case LOYALTY -> Power.STRAZCA;
            case REVENGE -> Power.LOVEC;
            case INJUSTICE -> Power.ZVONAR;
            case AFFECTION -> Power.ROJ;
        };
    }

    private static Power born(MinecraftServer server, UUID who) {
        Mind.Feeling f = Minds.of(server, who).strongest(Minds.day(server));
        return born(f == null ? Emotion.CONTENT : f.emotion);
    }

    private static void trail(ServerPlayer sp, Vec3 to, int color) {
        Arcana.line(sp.level(), sp.position().add(0, 1.3, 0), to, new DustParticleOptions(color, 0.9F));
        Arcana.sound(sp.level(), to, SoundEvents.BAT_TAKEOFF, 1, 1.5F);
    }

    // Akuma ------------------------------------------------------------

    private static Refusal akuma(ServerPlayer sp) {
        LivingEntity seen = Possession.target(sp, Might.AKUMA.reach);
        // Skutočného hráča premení len jeho súhlas, preto naňho mora nepôjde.
        if (seen instanceof ServerPlayer) return Refusal.PLAYER;
        UUID who = seen == null ? null : Folk.of(seen);
        if (who == null) return Refusal.NO_TARGET;
        if (EliteService.order(sp.level().getServer()).best(sp.getUUID(), Order.MOTH) < 0) return Refusal.NO_INSECT;
        trail(sp, seen.position().add(0, 1.5, 0), 0x8A3FF0);
        return moth(sp, who, false);
    }

    /** Mora priletela k človeku. Kto ju odmietol, toho si zapamätá pre kuklu. */
    static Refusal moth(ServerPlayer sp, UUID who, boolean flown) {
        MinecraftServer server = sp.level().getServer();
        Flock f = flock(server);
        Refusal r = ReignService.offer(sp, who, born(server, who), 20, -1, flown);
        String key = who.toString();
        if (r == Refusal.REFUSED && !f.refused.contains(key)) {
            f.refused.add(key);
            if (f.refused.size() > 64) f.refused.removeFirst();
        }
        if (r == Refusal.NONE) f.refused.remove(key);
        return r;
    }

    /** Mora z viraria, ktorá zjedla jeho vec, ho nájde kdekoľvek na svete. */
    public static String seek(ServerPlayer sp, UUID who) {
        Refusal r = moth(sp, who, true);
        return r == Refusal.NONE ? "taken" : r == Refusal.REFUSED ? "refused" : "lost";
    }

    // Kŕdeľ ------------------------------------------------------------

    private static boolean hostile(ServerPlayer sp, LivingEntity e) {
        return e != sp && e.isAlive() && !Arcana.protectedFrom(sp.level().getServer(), e) && Folk.of(e) == null && !(e instanceof ServerPlayer p && (p.isCreative() || p.isSpectator())) && !(e instanceof sk.realms.elite.world.InsectEntity)
                && (e instanceof Mob || e instanceof ServerPlayer);
    }

    private static List<LivingEntity> ahead(ServerPlayer sp, double reach, double cone) {
        Vec3 eye = sp.getEyePosition(), look = sp.getViewVector(1);
        List<LivingEntity> out = new ArrayList<>(sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(reach), e -> hostile(sp, e) && e.distanceToSqr(sp) < reach * reach
                && e.getEyePosition().subtract(eye).normalize().dot(look) > cone && sp.hasLineOfSight(e)));
        out.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(sp)));
        return out;
    }

    /** Oslepí, zdvihne a pustí. */
    private static Refusal swarm(ServerPlayer sp) {
        List<LivingEntity> all = ahead(sp, Might.KRDEL.reach, 0.55);
        if (all.isEmpty()) return Refusal.NO_TARGET;
        for (LivingEntity e : all.subList(0, Math.min(3, all.size()))) {
            trail(sp, e.position().add(0, 1, 0), 0x8A3FF0);
            Arcana.effect(e, MobEffects.BLINDNESS, 6, 0);
            e.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.LEVITATION, 25, 11, false, false));
            if (e instanceof Mob m) m.setTarget(null);
            Arcana.cloud(sp.level(), e.position(), 0x5A2AA0, 1.6, 60);
        }
        return Refusal.NONE;
    }

    // Kukla ------------------------------------------------------------

    private static Refusal cocoon(ServerPlayer sp) {
        LivingEntity seen = Possession.target(sp, Might.KUKLA.reach);
        if (seen == null || Arcana.protectedFrom(sp.level().getServer(), seen)) return Refusal.NO_TARGET;
        MinecraftServer server = sp.level().getServer();
        trail(sp, seen.position().add(0, 1, 0), 0x8A3FF0);
        UUID who = seen instanceof ServerPlayer ? null : Folk.of(seen);
        if (who == null) {
            // Hráč a zviera v nej uviaznu len na osem sekúnd.
            Arcana.still(seen, Might.KUKLA.lasts);
            Arcana.effect(seen, MobEffects.BLINDNESS, Might.KUKLA.lasts, 0);
            BroodEntity b = EliteContent.BROOD.get().create(sp.level(), net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
            if (b != null) {
                b.show(BroodEntity.CELL, 0);
                b.fades = Might.KUKLA.lasts * 20;
                b.snapTo(seen.getX(), seen.getY(), seen.getZ(), seen.getYRot(), 0);
                sp.level().addFreshEntity(b);
            }
            if (seen instanceof ServerPlayer p) p.sendOverlayMessage(Component.translatable("realms_elite.might.wrapped", Might.KUKLA.lasts));
            return Refusal.NONE;
        }
        Flock.Cell c = cell(server, sp, who, 0, seen.position(), sp.level());
        if (c == null) return Refusal.TAKEN;
        // Kto more odolal, z kukly vyjde premenený, ak má zakladateľ po ruke moru; inak v nej ostane, kým ho niekto neotvorí.
        if (flock(server).refused.contains(who.toString()) && EliteService.order(server).best(sp.getUUID(), Order.MOTH) >= 0) HATCH.put(c.id, server.getTickCount() + Might.KUKLA.lasts * 20);
        say(sp, HATCH.containsKey(c.id) ? "hatching" : "jailed", Folk.name(c.name));
        return Refusal.NONE;
    }

    /** Uzavrie človeka do kukly; {@code servant} &gt; 0 = visí v nej pravý, kým ho nahrádza Dvojník. */
    private static Flock.@Nullable Cell cell(MinecraftServer server, ServerPlayer sp, UUID who, int servant, Vec3 at, ServerLevel level) {
        Folk.Person p = Folk.find(server, who);
        if (p == null || Minds.of(server, who).grip != null) return null;
        Folk.Where w = Folk.where(server, who);
        if (!Minds.bind(server, who, sp.getUUID().toString(), servant > 0 ? "realms_elite.senti.dvojnik" : "realms_elite.might.kukla", 0)) return null;
        // Dvojník žije v jeho tele ďalej, väzeň zo sveta zmizne.
        if (servant == 0) {
            Minds.away(server, who, true);
            if (w != null && w.body() != null && !(w.body() instanceof ServerPlayer)) w.body().discard();
        }
        Flock f = flock(server);
        Flock.Cell c = new Flock.Cell();
        c.id = f.nextCell++;
        c.servant = servant;
        c.person = who.toString();
        c.name = p.name();
        c.level = ReignService.id(level);
        c.x = at.x;
        c.y = at.y;
        c.z = at.z;
        f.cells.add(c);
        ReignService.dirty(server);
        Props.cell(level, c.id, c.x, c.y, c.z, c.person, c.name);
        level.sendParticles(new DustParticleOptions(0x8A3FF0, 1.4F), at.x, at.y + 1, at.z, 60, 0.4, 0.9, 0.4, 0.02);
        return c;
    }

    /** Kukla sa otvorila: človek je zase medzi svojimi. */
    static void open(MinecraftServer server, Flock.Cell c) {
        Flock f = flock(server);
        if (!f.cells.remove(c)) return;
        HATCH.remove(c.id);
        Props.uncell(c.id);
        UUID who = UUID.fromString(c.person);
        Minds.away(server, who, false);
        if (Minds.of(server, who).grip != null && ReignService.reign(server).of(who) == null) Minds.edit(server, who).grip = null;
        ServerLevel level = ReignService.level(server, c.level);
        if (level != null && level.isLoaded(BlockPos.containing(c.x, c.y, c.z))) {
            level.sendParticles(ParticleTypes.POOF, c.x, c.y + 1, c.z, 30, 0.4, 0.8, 0.4, 0.02);
            Arcana.sound(level, new Vec3(c.x, c.y, c.z), SoundEvents.TURTLE_EGG_CRACK, 1.6F, 0.6F);
        }
        ReignService.dirty(server);
    }

    private static Flock.@Nullable Cell cell(MinecraftServer server, int id) {
        for (Flock.Cell c : flock(server).cells) if (c.id == id) return c;
        return null;
    }

    static @Nullable UUID copied(MinecraftServer server, int servant) {
        for (Flock.Cell c : flock(server).cells) if (c.servant == servant) return UUID.fromString(c.person);
        return null;
    }

    /** Otvorí všetky kukly (snímky z hry). */
    public static void uncage(MinecraftServer server) { for (Flock.Cell c : List.copyOf(flock(server).cells)) open(server, c); }

    static void uncell(MinecraftServer server, int servant) { for (Flock.Cell c : List.copyOf(flock(server).cells)) if (c.servant == servant) open(server, c); }

    /** Zobudený Dvojník si pravého zavesí späť, ak ten medzitým nepatrí niekomu inému. */
    static void recell(MinecraftServer server, Servant s) {
        ServerPlayer sp = ReignService.founder(server);
        if (sp == null || s.told.isEmpty() || copied(server, s.id) != null) return;
        ServerLevel level = ReignService.level(server, s.level);
        if (level == null || cell(server, sp, UUID.fromString(s.told), s.id, new Vec3(s.x, s.y, s.z), level) == null) s.halted = true;
    }

    /** Úder do kukly s človekom. */
    public static void strike(ServerPlayer sp, BroodEntity b) {
        MinecraftServer server = sp.level().getServer();
        Flock.Cell c = cell(server, b.nest);
        if (c == null) return;
        Arcana.sound(sp.level(), b.position(), SoundEvents.TURTLE_EGG_CRACK, 1, 0.8F);
        if (++c.hits < SHELL && !EliteService.founder(sp)) return;
        Servant s = c.servant == 0 ? null : ReignService.reign(server).servant(c.servant);
        open(server, c);
        if (s != null) Sentis.halt(server, s, "real");
    }

    /** Klik na vec vo svete: kvet sa presadí domov, kukla povie, kto v nej je. */
    public static void touch(ServerPlayer sp, BroodEntity b) {
        if (b.kind() == BroodEntity.FLOWER) Sentis.picked(sp, b.servant, b.person);
        else if (b.kind() == BroodEntity.CELL) {
            Flock.Cell c = cell(sp.level().getServer(), b.nest);
            if (c == null) return;
            if (EliteService.acting(sp) && c.servant == 0) open(sp.level().getServer(), c);
            else sp.sendOverlayMessage(Component.translatable("realms_elite.senti.hint.kukla"));
        }
    }

    // Noc môr ----------------------------------------------------------

    /** Celé mesto naraz: premenia sa všetci, ktorých ovláda to isté ako väčšinu. Každý v meste vie, kto to bol. */
    private static Refusal night(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Flock f = flock(server);
        if (f.cocoons < Flock.CEILING) return Refusal.NO_COCOONS;
        UUID near = null;
        double far = Might.NOC.reach * Might.NOC.reach;
        for (UUID id : Folk.all(server).keySet()) {
            Folk.Where w = Folk.where(server, id);
            double d = w == null || w.level() != sp.level().dimension() ? far : w.pos().distToCenterSqr(sp.position());
            if (d >= far) continue;
            far = d;
            near = id;
        }
        if (near == null) return Refusal.NO_TARGET;
        List<UUID> town = new ArrayList<>(Influence.neighbours(server, near));
        long day = Minds.day(server);
        int[] votes = new int[Emotion.values().length];
        for (UUID id : town) {
            Mind.Feeling x = Minds.of(server, id).strongest(day);
            if (x != null && Minds.of(server, id).grip == null) votes[x.emotion.ordinal()]++;
        }
        int best = 0;
        for (int i = 1; i < votes.length; i++) if (votes[i] > votes[best]) best = i;
        if (votes[best] == 0) return Refusal.EMPTY;
        Emotion e = Emotion.values()[best];
        Power p = born(e);
        int n = 0;
        for (UUID id : town) {
            Mind.Feeling x = Minds.of(server, id).strongest(day);
            Folk.Person who = Folk.find(server, id);
            if (who == null) continue;
            if (x != null && x.emotion == e && who.adult() && ReignService.reign(server).servants.size() < Reign.LIMIT
                    && Minds.bind(server, id, sp.getUUID().toString(), "realms_elite.reign.power." + p.key(), 0)) {
                ReignService.agent(sp, who, p, Order.piece(Order.MOTH, 0), 0, 1);
                n++;
            } else Minds.impose(server, id, Emotion.FEAR, 90, sp.getUUID().toString(), sp.getGameProfile().name(), 7);
        }
        f.cocoons = 0;
        for (ServerPlayer x : sp.level().players()) if (x.distanceToSqr(sp) < 160 * 160) {
            PlumeNetwork.send(x, new PlumeNetwork.Fx(PlumeNetwork.NIGHT, 0, 20 * 180));
            if (x != sp) x.sendSystemMessage(Component.translatable("realms_elite.might.night.seen", sp.getDisplayName()).withStyle(net.minecraft.ChatFormatting.DARK_RED));
        }
        Arcana.sound(sp.level(), sp.position(), SoundEvents.WITHER_SPAWN, 4, 0.6F);
        say(sp, "night", n, Component.translatable(e.key()));
        return Refusal.NONE;
    }

    // Vytrhnutie -------------------------------------------------------

    /** Vytrhne cit rukou: človek ostane prázdny a pierko je hneď vo vejári. Inému členovi Elity na minútu zhasne moc. */
    private static Refusal rip(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        LivingEntity seen = Possession.target(sp, Might.VYTRHNUTIE.reach + 0.5);
        if (seen == null) return Refusal.NO_TARGET;
        if (seen instanceof ServerPlayer p) {
            if (EliteService.order(server).seats.indexOf(p.getUUID().toString()) <= 0) return Refusal.PLAYER;
            MUTED.put(p.getUUID(), server.getTickCount() + 20 * 60);
            p.sendSystemMessage(Component.translatable("realms_elite.might.muted"));
        } else {
            Servant s = ReignService.of(seen);
            UUID who = s != null ? s.uuid() : Folk.of(seen);
            if (who == null || s != null && s.being) return Refusal.NO_TARGET;
            long day = Minds.day(server);
            Mind.Feeling f = Minds.of(server, who).strongest(day);
            if (f == null || f.at(day) < 5) return Refusal.EMPTY;
            // Aj cit vnútený voči konkrétnemu človeku; nula bez cieľa by ho neprekryla.
            Minds.release(server, who, null);
            for (Emotion e : Emotion.values()) Minds.impose(server, who, e, 0, "", "", 7);
            if (s != null) java.util.Arrays.fill(s.rest, 60);
        }
        flock(server).loose++;
        Vec3 at = seen.position().add(0, seen.getBbHeight() * 0.7, 0);
        sp.level().sendParticles(new DustParticleOptions(ReignService.BLUE, 1.3F), at.x, at.y, at.z, 40, 0.2, 0.2, 0.2, 0.03);
        Arcana.sound(sp.level(), at, SoundEvents.ELYTRA_FLYING, 0.4F, 2);
        Arcana.sound(sp.level(), at, SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, 0.6F);
        say(sp, "ripped");
        return Refusal.NONE;
    }

    // Sto očí ----------------------------------------------------------

    private static Refusal hundred(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        eyes = server.getTickCount() + Might.OCI.lasts * 20;
        for (ServerPlayer p : sp.level().players()) if (p.distanceToSqr(sp) < 96 * 96) PlumeNetwork.send(p, new PlumeNetwork.Fx(PlumeNetwork.EYES, sp.getId(), Might.OCI.lasts * 20));
        Arcana.sound(sp.level(), sp.position(), SoundEvents.ENDER_EYE_DEATH, 2, 0.6F);
        // Vidí očami všetkých svojich sentimonštier: kto je pri nich, toho pozná.
        for (Servant s : ReignService.reign(server).servants) {
            FormEntity b = s.senti == 0 ? null : ReignService.body(s);
            if (b == null) continue;
            List<String> names = new ArrayList<>();
            for (LivingEntity e : b.level().getEntitiesOfClass(LivingEntity.class, b.getBoundingBox().inflate(32), x -> x != sp && x.isAlive() && !(x instanceof FormEntity) && (x instanceof ServerPlayer || Folk.of(x) != null))) {
                Arcana.effect(e, MobEffects.GLOWING, Might.OCI.lasts, 0);
                if (names.size() < 6) names.add(e instanceof ServerPlayer p ? p.getGameProfile().name() : Folk.name(Sentis.nameOf(server, Folk.of(e))).getString());
            }
            if (!names.isEmpty()) ReignService.report(server, s, "sees", String.join(", ", names));
        }
        return Refusal.NONE;
    }

    /** Kto sa kým svietia oči pozrie na zakladateľa, zostane stáť. */
    private static void stare(MinecraftServer server) {
        ServerPlayer sp = eyes > server.getTickCount() ? ReignService.founder(server) : null;
        if (sp == null) return;
        int left = Math.max(1, (eyes - server.getTickCount()) / 20);
        for (LivingEntity e : sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(Might.OCI.reach), x -> x != sp && x.isAlive() && !Arcana.held(x) && !Arcana.protectedFrom(server, x))) {
            if (e instanceof ServerPlayer p && (p.isCreative() || p.isSpectator())) continue;
            if (e.getViewVector(1).dot(sp.getEyePosition().subtract(e.getEyePosition()).normalize()) < 0.8 || !e.hasLineOfSight(sp)) continue;
            Arcana.still(e, left);
            e.level().playSound(null, e.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, net.minecraft.sounds.SoundSource.PLAYERS, 0.8F, 0.6F);
        }
    }

    // Pierko -----------------------------------------------------------

    /** Predmet položený na zemi, na ktorý sa zakladateľ díva. */
    private static @Nullable ItemEntity lying(ServerPlayer sp) {
        Vec3 eye = sp.getEyePosition(), end = eye.add(sp.getViewVector(1).scale(6));
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(sp.level(), sp, eye, end, new AABB(eye, end).inflate(1), e -> e instanceof ItemEntity, 0.4F);
        return hit != null && hit.getEntity() instanceof ItemEntity i ? i : null;
    }

    private static boolean fits(ItemStack s) { return !s.isEmpty() && !s.is(EliteContent.CANE.get()) && !s.is(EliteContent.FAN.get()) && !s.has(ReignContent.LINK.get()); }

    /**
     * Vybrané na kolese pätnástich. Pierko vletí do predmetu na zemi, na ktorý sa díva, inak do veci v ruke hráča, na ktorého sa díva,
     * inak do veci v jeho vlastnej ruke; keď tam nič nie je, zhmotní sa prsteň.
     */
    public static Refusal summon(ServerPlayer sp, int kind) {
        MinecraftServer server = sp.level().getServer();
        if (!EliteService.acting(sp)) return Refusal.NOT_FOUNDER;
        if (!EliteService.magic(sp)) return Refusal.MAGIC;
        if (kind < 0 || kind >= Senti.values().length) return Refusal.NO_TARGET;
        Reign r = ReignService.reign(server);
        Flock f = r.flock;
        long day = Minds.day(server);
        Senti k = Senti.of(kind);
        Might m = k == Senti.DVOJNIK ? Might.DVOJNIK : Might.PIERKO;
        if (!f.ready(m, day)) return Refusal.RESTING;
        if (r.feathers() <= 0) return Refusal.NO_FEATHER;
        if (r.servants.size() >= Reign.LIMIT) return Refusal.LIMIT;
        LivingEntity seen = Possession.target(sp, m.reach);
        UUID copy = null;
        if (k == Senti.DVOJNIK) {
            if (seen instanceof ServerPlayer) return Refusal.PLAYER;
            copy = seen == null ? null : Folk.of(seen);
            if (copy == null) return Refusal.NO_TARGET;
            if (Minds.of(server, copy).grip != null) return Refusal.TAKEN;
        }
        // Najprv sa míňajú pierka pávov, vytrhnuté až potom.
        boolean loan = f.peacocks() - r.living() <= 0;
        ItemEntity lying = lying(sp);
        Vec3 look = Vec3.directionFromRotation(0, sp.getYRot()), at = lying != null ? lying.position() : seen instanceof ServerPlayer ? seen.position() : sp.position().add(look.scale(2.5 + k.width));
        if (lying == null && !sp.level().noCollision(new AABB(at.x - k.width / 2, at.y + 0.1, at.z - k.width / 2, at.x + k.width / 2, at.y + Math.min(3, k.height), at.z + k.width / 2))) at = sp.position();
        Servant s = Sentis.create(sp, k, copy != null ? seen.position() : at, loan);
        if (loan) f.loose--;
        if (lying != null && fits(lying.getItem())) {
            ItemStack rest = lying.getItem().copy();
            lying.setItem(Sentis.bind(rest, s));
            lying.setUnlimitedLifetime();
            rest.shrink(1);
            if (!rest.isEmpty()) ReignService.give(sp, rest);
        } else if (seen instanceof ServerPlayer p && fits(p.getMainHandItem())) {
            // Vec ostane tomu, kto ju drží: odteraz velí aj on.
            ItemStack one = p.getMainHandItem().split(1);
            ReignService.give(p, Sentis.bind(one, s));
        } else if (fits(sp.getMainHandItem())) ReignService.give(sp, Sentis.bind(sp.getMainHandItem().split(1), s));
        else ReignService.give(sp, Sentis.bind(new ItemStack(EliteContent.RING.get()), s));
        // Mora a pierko na tom istom človeku: sentimonštrum chráni jeho agenta.
        if (seen instanceof FormEntity a && ReignService.of(a) instanceof Servant agent && !agent.being) {
            s.escort = agent.id;
            s.order = Reign.Order.FOLLOW.ordinal();
        }
        if (copy != null) {
            s.told = copy.toString();
            cell(server, sp, copy, s.id, seen.position().add(look.scale(1.5)), sp.level());
        }
        f.spend(m, day);
        f.used = true;
        ReignService.dirty(server);
        hud(sp);
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ palica a vejár

    private static int slashed, opened, blows;

    /** Skrytá čepeľ: zasiahne každého pred ním, bez čakania. */
    public static void slash(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        // Bez prestávky, ale nie viac zásahov, než stihne ruka.
        if (!EliteService.acting(sp) || !sp.getMainHandItem().is(EliteContent.CANE.get()) || server.getTickCount() - slashed >= 0 && server.getTickCount() - slashed < 4 || Possession.away(sp)) return;
        slashed = server.getTickCount();
        Vec3 look = sp.getViewVector(1), eye = sp.getEyePosition();
        float damage = EliteService.magic(sp) ? 12 : 7;
        boolean hit = false;
        for (LivingEntity e : sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(4.5, 2.5, 4.5), e -> e != sp && e.isAlive() && !e.isSpectator() && !Arcana.protectedFrom(server, e) && !(e instanceof sk.realms.elite.world.InsectEntity))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            if (to.length() > 5 || to.normalize().dot(look) < 0.35 || !sp.hasLineOfSight(e)) continue;
            e.invulnerableTime = 0;
            e.hurtServer(sp.level(), sp.level().damageSources().playerAttack(sp), damage);
            e.knockback(0.35, sp.getX() - e.getX(), sp.getZ() - e.getZ());
            hit = true;
        }
        Vec3 at = eye.add(look.scale(2)).subtract(0, 0.4, 0);
        sp.level().sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        sp.level().sendParticles(new DustParticleOptions(0xB57BFF, 0.8F), at.x, at.y, at.z, 14, 0.9, 0.1, 0.9, 0);
        Arcana.sound(sp.level(), at, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, hit ? 1.1F : 1.5F);
        flock(server).slashed = true;
        ReignService.dirty(server);
    }

    /** Vejár sa práve otvoril; prvých osem tikov ranu vráti. */
    public static void opened(ServerPlayer sp) { opened = sp.level().getServer().getTickCount(); }

    static boolean warding(LivingEntity e) { return e instanceof ServerPlayer sp && sp.isUsingItem() && sp.getUseItem().is(EliteContent.FAN.get()) && EliteService.acting(sp); }

    /** Rana spredu do otvoreného vejára; {@code true} = zastavil ju. */
    static boolean ward(ServerPlayer sp, net.minecraft.world.damagesource.DamageSource source, float damage) {
        if (!warding(sp) || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        Vec3 from = source.getSourcePosition();
        if (from == null || from.subtract(sp.position()).multiply(1, 0, 1).normalize().dot(Vec3.directionFromRotation(0, sp.getYRot())) < 0.1) return false;
        MinecraftServer server = sp.level().getServer();
        boolean turned = server.getTickCount() - opened <= 8;
        Entity by = source.getEntity();
        if (turned && by instanceof LivingEntity l && l != sp && !Arcana.protectedFrom(server, l)) {
            l.hurtServer(sp.level(), sp.level().damageSources().thorns(sp), damage);
            Vec3 away = l.position().subtract(sp.position()).normalize();
            l.push(away.x, 0.35, away.z);
            l.hurtMarked = true;
        }
        Vec3 at = sp.getEyePosition().add(sp.getViewVector(1));
        sp.level().sendParticles(new DustParticleOptions(turned ? 0xF0C65A : ReignService.BLUE, 1.1F), at.x, at.y, at.z, 24, 0.5, 0.5, 0.5, 0.02);
        Arcana.sound(sp.level(), at, turned ? SoundEvents.TRIDENT_RETURN : SoundEvents.SHIELD_BLOCK.value(), 1, turned ? 1.4F : 1.3F);
        flock(server).warded = true;
        ReignService.dirty(server);
        // Po piatich ranách sa zavrie na desať sekúnd; vrátená rana sa nepočíta.
        if (!turned && ++blows >= 5) {
            blows = 0;
            sp.getCooldowns().addCooldown(sp.getUseItem(), 200);
            sp.stopUsingItem();
            Arcana.sound(sp.level(), at, SoundEvents.SHIELD_BREAK.value(), 1, 1.2F);
        }
        return true;
    }

    // ------------------------------------------------------------------ chod

    static void tick(MinecraftServer server) {
        Sentis.tick(server);
        Ruins.tick(server);
        int now = server.getTickCount();
        if (now % 5 == 0) stare(server);
        if (now % 20 != 0) return;
        Reign r = ReignService.reign(server);
        Flock f = r.flock;
        f.second();
        if (f.grow(Minds.day(server))) ReignService.dirty(server);
        MUTED.values().removeIf(t -> t <= now);
        ServerPlayer sp = ReignService.founder(server);
        for (Flock.Cell c : List.copyOf(f.cells)) {
            ServerLevel level = ReignService.level(server, c.level);
            if (level != null) Props.cell(level, c.id, c.x, c.y, c.z, c.person, c.name);
            Integer when = HATCH.get(c.id);
            if (when == null || when > now || sp == null) continue;
            UUID who = UUID.fromString(c.person);
            open(server, c);
            // Vôľu mu kukla zlomila, moru už neodmietne.
            ReignService.sway(sp, who);
            Minds.impose(server, who, Emotion.TRUST, 95, sp.getUUID().toString(), "#realms_elite.meeting.voice", 7);
            Refusal done = moth(sp, who, false);
            if (done == Refusal.NONE) f.refused.remove(c.person);
            say(sp, done);
        }
        if (sp != null) hud(sp);
    }

    private static PlumeNetwork.@Nullable Hud last;

    /** Čo o sebe zakladateľ vidí na obrazovke; pošle sa, len keď sa niečo zmenilo. */
    static void hud(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Reign r = ReignService.reign(server);
        Flock f = r.flock;
        long day = Minds.day(server);
        PlumeNetwork.Hud h;
        if (!EliteService.acting(sp)) h = new PlumeNetwork.Hud(-1, List.of(), 0, 0, 0, 0);
        else {
            List<Integer> waits = new ArrayList<>();
            for (Might m : Might.values()) waits.add(m.days > 0 ? (int) -Math.max(0, f.free[m.ordinal()] - day) : f.rest[m.ordinal()]);
            Order.Member me = EliteService.member(sp);
            h = new PlumeNetwork.Hud(f.selected, waits, r.feathers(), f.peacocks(), me == null ? 0 : me.cane.size(), f.cocoons);
        }
        if (h.equals(last) && server.getTickCount() % 200 != 0) return;
        last = h;
        PlumeNetwork.send(sp, h);
    }
}
