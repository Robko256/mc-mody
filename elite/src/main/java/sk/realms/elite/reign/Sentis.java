package sk.realms.elite.reign;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Happening;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Reign.Refusal;
import sk.realms.elite.core.Reign.Servant;
import sk.realms.elite.core.Senti;
import sk.realms.elite.world.EliteService;
import sk.realms.elite.world.Influence;

/**
 * Pravidlá pätnástich sentimonštier (docs/elite/08): čo spravia na rozkaz, čo robia samy, keď majú údel, a čo je ich slabina. Slabina ich
 * len zastaví; zmizne sentimonštrum jedine vtedy, keď ho zruší zakladateľ. Koho držia, toho držia ako záznam: človek zatiaľ nemá vo svete
 * telo a po prepustení sa vráti medzi svojich.
 */
public final class Sentis {
    /** Skutočného hráča nikdy nedržia dlhšie než toľko sekúnd; pohltený (Útulňa) minútu. */
    static final int PLAYER = 8, SWALLOW = 60;
    private static final int REST = 20, CROWD = 32, HELD = 24;
    /** Bežiaci Baran: smer, koľko tikov ešte beží a koľko múrov cestou prerazil. */
    private static final Map<Integer, Run> RUNS = new HashMap<>();
    /** Rozstup medzi výpadmi Barana s údelom a chvíľa, keď je Štítonošov štít otvorený (tiky servera). */
    private static final Map<Integer, Integer> READY = new HashMap<>(), OPEN = new HashMap<>();
    /** Hráči, ktorým Nikto zjedol meno, a tik, keď sa im vráti. */
    private static final Map<UUID, Integer> NAMELESS = new HashMap<>();

    private static final class Run {
        Vec3 dir = Vec3.ZERO;
        int left, broken;
    }

    private Sentis() {
    }

    static void reset() {
        RUNS.clear();
        READY.clear();
        OPEN.clear();
        NAMELESS.clear();
    }

    private static String lord(MinecraftServer server) {
        UUID f = EliteService.order(server).founder();
        return f == null ? "" : f.toString();
    }

    private static final String VOICE = "#realms_elite.meeting.voice";

    // ------------------------------------------------------------------ vznik

    /** Pierko vošlo do predmetu a z predmetu vystúpilo sentimonštrum. {@code loan} = z vytrhnutého pierka. */
    static Servant create(ServerPlayer sp, Senti k, Vec3 at, boolean loan) {
        MinecraftServer server = sp.level().getServer();
        Servant s = new Servant();
        s.being = s.magic = true;
        s.senti = k.ordinal() + 1;
        s.loan = loan;
        s.person = UUID.randomUUID().toString();
        s.name = "#realms_elite.senti." + k.key();
        s.form = Reign.Form.GUARD.ordinal();
        s.anchor = Reign.LOOSE;
        s.order = Reign.Order.GUARD.ordinal();
        s.clock = Minds.day(server);
        ReignService.at(s, sp.level(), at);
        ReignService.reign(server).add(s);
        ReignService.reign(server).created = true;
        if (k == Senti.DVOJNIK) s.magic = false;
        else {
            FormEntity b = ReignService.embody(server, s);
            if (b != null) for (int i = 0; i < 4; i++) Arcana.ring(sp.level(), at.add(0, i * k.height / 4, 0), ReignService.BLUE, 1.6 + k.width / 2 - i * 0.3);
        }
        ServerLevel level = sp.level();
        level.sendParticles(new DustParticleOptions(ReignService.BLUE, 1.5F), at.x, at.y + 1, at.z, 80, 0.6, 1, 0.6, 0.04);
        Arcana.sound(level, at, SoundEvents.EVOKER_PREPARE_SUMMON, 1, 1.3F);
        ReignService.dirty(server);
        return s;
    }

    /** Predmet s pierkom: ostane tým, čím bol, len ho spoznať podľa modrého mena a lesku. */
    static ItemStack bind(ItemStack thing, Servant s) {
        ItemStack out = thing.copyWithCount(1);
        out.set(ReignContent.LINK.get(), new AnchorItem.Link(s.id, s.serial));
        out.set(DataComponents.MAX_STACK_SIZE, 1);
        return out;
    }

    // ------------------------------------------------------------------ rozkaz držiteľa predmetu

    /** Kto drží predmet, ten velí; zakladateľ to vždy vie. */
    public static @Nullable Servant linked(MinecraftServer server, ItemStack stack) {
        AnchorItem.Link l = stack.get(ReignContent.LINK.get());
        Servant s = l == null ? null : ReignService.reign(server).servant(l.servant());
        return s != null && s.senti > 0 && s.valid(l.serial()) ? s : null;
    }

    /** Klik s predmetom v ruke: na koho sa díva, na toho pôjde; v zakrádaní ho len nasleduje. */
    static void order(ServerPlayer sp, Servant s) {
        MinecraftServer server = sp.level().getServer();
        boolean lord = EliteService.acting(sp);
        if (!lord && !sp.getUUID().toString().equals(s.deputy)) {
            s.deputy = sp.getUUID().toString();
            s.deputyName = sp.getGameProfile().name();
            ReignService.report(server, s, "holder", s.deputyName);
        } else if (lord && !s.deputy.isEmpty()) s.deputy = s.deputyName = "";
        Refusal r;
        LivingEntity seen = sp.isShiftKeyDown() ? null : Possession.target(sp, 48);
        if (seen instanceof FormEntity f && ReignService.of(f) != null) seen = null;
        if (sp.isShiftKeyDown()) r = ReignService.order(server, s, Reign.Order.FOLLOW, "", "");
        else if (seen != null || !s.monster().aims()) r = command(server, s, seen, null);
        else {
            var hit = sp.pick(64, 1, false);
            r = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? Refusal.NO_TARGET : command(server, s, null, BlockPos.containing(hit.getLocation()));
        }
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_CLUSTER_HIT, net.minecraft.sounds.SoundSource.PLAYERS, 1, 1.6F);
        sp.sendOverlayMessage(r == Refusal.NONE ? Component.translatable("realms_elite.senti.ordered", ReignService.name(s)) : Component.translatable("realms_elite.reign.refusal." + r.name().toLowerCase(java.util.Locale.ROOT)));
    }

    /** Rozkaz použiť jeho pravidlo: na niekoho, na miesto, alebo tam, kde práve je. */
    public static Refusal command(MinecraftServer server, Servant s, @Nullable LivingEntity at, @Nullable BlockPos spot) {
        String id = "", name = "";
        if (at != null) {
            UUID who = at instanceof ServerPlayer ? at.getUUID() : Folk.of(at);
            Folk.Person p = who == null || at instanceof ServerPlayer ? null : Folk.find(server, who);
            id = (who == null ? at.getUUID() : who).toString();
            name = at instanceof ServerPlayer x ? x.getGameProfile().name() : p != null ? p.name() : "#" + at.getType().getDescriptionId();
        }
        if (s.halted) return Refusal.HALTED;
        if (s.rest[0] > 0) return Refusal.RESTING;
        if (spot != null) s.spot = new int[] {spot.getX(), spot.getY(), spot.getZ()};
        if (!id.isEmpty()) return ReignService.order(server, s, Reign.Order.USE, id, name);
        if (s.is(Senti.BARAN) && s.spot != null || !s.monster().aims()) {
            FormEntity b = ReignService.body(s);
            ReignService.reign(server).ordered = true;
            return use(server, s, b, null);
        }
        if (spot == null) return Refusal.NO_TARGET;
        // Bez cieľa len príde na miesto a čaká.
        Refusal r = ReignService.order(server, s, Reign.Order.GUARD, "", "");
        s.px = spot.getX() + 0.5;
        s.py = spot.getY();
        s.pz = spot.getZ() + 0.5;
        return r;
    }

    static void fulfil(MinecraftServer server, Servant s, @Nullable FormEntity b, ReignService.@Nullable Aim aim) {
        Refusal r = use(server, s, b, aim);
        if (r == Refusal.NONE) ReignService.fulfilled(server, s, "used");
        else ReignService.fulfilled(server, s, "lost");
    }

    // ------------------------------------------------------------------ ľudia okolo

    /** Ľudia miesta, na ktoré pôsobí: obec najbližšieho človeka do 128 blokov. */
    static List<UUID> people(MinecraftServer server, Servant s) {
        ServerLevel level = ReignService.level(server, s.level);
        if (level == null) return List.of();
        UUID best = null;
        double far = 128 * 128;
        for (UUID id : Folk.all(server).keySet()) {
            Folk.Where w = Folk.where(server, id);
            double d = w == null || w.level() != level.dimension() ? far : w.pos().distToCenterSqr(s.x, s.y, s.z);
            if (d >= far) continue;
            far = d;
            best = id;
        }
        List<UUID> out = best == null ? new ArrayList<>() : new ArrayList<>(Influence.neighbours(server, best));
        out.removeIf(id -> Minds.of(server, id).grip != null);
        if (best != null) {
            Folk.Person p = Folk.find(server, best);
            s.place = p == null || p.roles().isEmpty() ? "" : p.roles().getFirst().place();
        }
        return out;
    }

    private static List<UUID> crowd(MinecraftServer server, ServerLevel level, Vec3 at, Servant s) {
        String was = s.target;
        s.target = "";
        List<UUID> out = Arcana.crowd(server, level, at, s);
        s.target = was;
        out.removeIf(id -> Minds.of(server, id).grip != null);
        return out;
    }

    /** Pocit z ľudí berú pávy: z nich potom rastú vajcia. */
    private static void drain(MinecraftServer server, int people) {
        var f = ReignService.reign(server).flock;
        f.drawn = Math.min(sk.realms.elite.core.Flock.EGG, f.drawn + people);
        ReignService.dirty(server);
    }

    private static List<UUID> feel(MinecraftServer server, List<UUID> all, Emotion e, int level, int days) {
        for (UUID id : all) Minds.impose(server, id, e, level, "", "", days);
        drain(server, all.size());
        return all;
    }

    /** Skutoční hráči v dosahu, na ktorých smie pôsobiť. */
    private static List<ServerPlayer> players(ServerLevel level, Vec3 at, double r) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (p.isAlive() && !p.isSpectator() && !p.isCreative() && p.distanceToSqr(at) < r * r && !Arcana.protectedFrom(level.getServer(), p)) out.add(p);
        return out;
    }

    static String nameOf(MinecraftServer server, UUID id) {
        Folk.Person p = Folk.find(server, id);
        return p == null ? "" : p.name();
    }

    /** Zoberie človeka zo sveta; {@code false} = patrí už niekomu inému. */
    static boolean hold(MinecraftServer server, Servant s, UUID id, String mark) {
        if (s.held.size() >= HELD || s.held.contains(id.toString()) || Minds.of(server, id).grip != null || Folk.find(server, id) == null) return false;
        Folk.Where w = Folk.where(server, id);
        String name = nameOf(server, id);
        if (!Minds.bind(server, id, lord(server), "realms_elite.senti." + s.monster().key(), 0)) return false;
        Minds.away(server, id, true);
        if (w != null && w.body() != null && !(w.body() instanceof Player)) w.body().discard();
        s.held.add(id.toString());
        s.marks.add(name + mark);
        ReignService.dirty(server);
        return true;
    }

    /** Pustí ho domov. */
    static void free(MinecraftServer server, Servant s, int i) {
        UUID id = UUID.fromString(s.held.remove(i));
        if (i < s.marks.size()) s.marks.remove(i);
        Minds.away(server, id, false);
        if (Minds.obeys(server, id, lord(server))) Minds.edit(server, id).grip = null;
        ReignService.dirty(server);
    }

    /** Drží naozaj ľudí, alebo si len pamätá mená. */
    private static boolean jails(Servant s) { return s.is(Senti.UTULNA) || s.is(Senti.ORLOJ) || s.is(Senti.VABNIK) || s.is(Senti.NIKTO); }

    /** Zaniká alebo sa zastavilo: všetko, čo držalo, je voľné. */
    static void release(MinecraftServer server, Servant s) {
        if (jails(s)) while (!s.held.isEmpty()) free(server, s, s.held.size() - 1);
        if (s.is(Senti.DVOJNIK)) Plumes.uncell(server, s.id);
        s.held.clear();
        s.marks.clear();
        RUNS.remove(s.id);
        Props.clear(s.id);
    }

    /** Niekto našiel jeho slabinu. */
    public static void halt(MinecraftServer server, Servant s, String how) {
        if (s.halted) return;
        release(server, s);
        s.halted = true;
        s.count = 0;
        s.grown = 0;
        FormEntity b = ReignService.body(s);
        if (b != null) {
            ReignService.shape(b, s);
            blame(server, s, b);
            b.setTarget(null);
            if (b.level() instanceof ServerLevel l) {
                l.sendParticles(new DustParticleOptions(ReignService.BLUE, 1.2F), b.getX(), b.getY() + 1, b.getZ(), 50, 0.5, 0.8, 0.5, 0.02);
                Arcana.sound(l, b.position(), SoundEvents.AMETHYST_CLUSTER_BREAK, 1.4F, 0.5F);
            }
        }
        ReignService.report(server, s, "halted", Component.translatable("realms_elite.senti." + s.monster().key() + ".weak"));
        ReignService.dirty(server);
    }

    /** Kto ho zastavil: posledný, kto ho udrel, inak najbližší cudzí hráč. */
    private static void blame(MinecraftServer server, Servant s, FormEntity b) {
        LivingEntity by = b.getLastHurtByMob();
        if (by == null || !by.isAlive() || Arcana.protectedFrom(server, by)) by = ((ServerLevel) b.level()).getNearestPlayer(b.getX(), b.getY(), b.getZ(), 24, p -> p instanceof LivingEntity l && !p.isSpectator() && !Arcana.protectedFrom(server, l));
        UUID who = by == null ? null : by instanceof ServerPlayer || Folk.of(by) == null ? by.getUUID() : Folk.of(by);
        s.foe = who == null ? "" : who.toString();
        s.foeName = by == null ? "" : by.getDisplayName().getString();
    }

    /** Lusknutie: jeho moc sa spustí hneď tam, kde je. */
    static Refusal decree(MinecraftServer server, Servant s, @Nullable LivingEntity at) {
        if (s.halted) return Refusal.HALTED;
        FormEntity b = ReignService.body(s);
        String was = s.target;
        s.target = at == null ? "" : (at instanceof ServerPlayer || Folk.of(at) == null ? at.getUUID() : Folk.of(at)).toString();
        Refusal r = use(server, s, b, at == null ? null : new ReignService.Aim((ServerLevel) at.level(), at.position(), at));
        s.target = was;
        if (b != null) b.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        return r;
    }

    /** Zakladateľ ho zobudí. */
    public static Refusal wake(MinecraftServer server, Servant s) {
        if (s.senti == 0) return Refusal.NO_TARGET;
        s.halted = false;
        s.clock = Minds.day(server);
        if (s.is(Senti.DVOJNIK)) Plumes.recell(server, s);
        ReignService.dirty(server);
        return Refusal.NONE;
    }

    /** Dá mu údel alebo mu ho vezme. */
    public static Refusal purpose(MinecraftServer server, Servant s) {
        if (s.senti == 0) return Refusal.NO_TARGET;
        if (s.halted) return Refusal.HALTED;
        s.purpose = !s.purpose;
        s.progress = 0;
        s.count = 0;
        s.clock = Minds.day(server);
        s.hour = hour(server);
        ReignService.dirty(server);
        return Refusal.NONE;
    }

    private static long hour(MinecraftServer server) { return EconomyService.time(server) / 1000; }

    private static void grow(Servant s, int by) {
        s.grown = Math.clamp(s.grown + by, 0, 80);
        FormEntity b = ReignService.body(s);
        if (b != null) {
            float keep = b.getHealth();
            ReignService.shape(b, s);
            b.setHealth(keep);
        }
    }

    // ------------------------------------------------------------------ pravidlo na rozkaz

    /** Vykoná svoje pravidlo raz. */
    static Refusal use(MinecraftServer server, Servant s, @Nullable FormEntity b, ReignService.@Nullable Aim aim) {
        ServerLevel level = b != null ? (ServerLevel) b.level() : ReignService.level(server, s.level);
        if (level == null) return Refusal.NO_PLACE;
        if (s.rest[0] > 0) return Refusal.RESTING;
        Vec3 at = new Vec3(s.x, s.y, s.z);
        LivingEntity body = aim == null ? null : aim.body();
        if (body != null && Arcana.protectedFrom(server, body)) return Refusal.NO_TARGET;
        ServerPlayer player = body instanceof ServerPlayer p ? p : null;
        UUID who = null;
        if (player == null && !s.target.isEmpty()) try {
            who = UUID.fromString(s.target);
            if (Folk.find(server, who) == null) who = null;
        } catch (IllegalArgumentException e) {
            return Refusal.NO_TARGET;
        }
        Refusal r = switch (s.monster()) {
            case BARAN -> {
                Vec3 to = aim != null ? aim.at() : s.spot != null ? new Vec3(s.spot[0] + 0.5, s.spot[1], s.spot[2] + 0.5) : null;
                yield b == null || to == null ? Refusal.NO_TARGET : charge(b, s, to);
            }
            case REBRAK -> {
                if (player != null) {
                    Arcana.effect(player, MobEffects.DARKNESS, PLAYER, 0);
                    Arcana.effect(player, MobEffects.SLOWNESS, PLAYER, 1);
                    Arcana.sound(level, player.position(), SoundEvents.WARDEN_HEARTBEAT, 2, 0.7F);
                } else if (who != null) feel(server, List.of(who), Emotion.FEAR, 95, 7);
                else if (body instanceof Mob m) {
                    Arcana.effect(m, MobEffects.WEAKNESS, 20, 2);
                    m.setTarget(null);
                } else yield Refusal.NO_TARGET;
                yield Refusal.NONE;
            }
            case UMIERACIK -> ring(server, s, level, at);
            case NAFUKANEC -> burst(server, s, level, at, b);
            case ZLODEJKO -> player != null ? pocket(server, s, player) : who != null ? plant(server, s, who) : Refusal.NO_TARGET;
            case KORUNAC -> player != null ? crownPlayer(level, player) : who != null ? crown(server, s, who) : Refusal.NO_TARGET;
            case UTULNA -> {
                int n = 0;
                for (UUID id : near(server, level, at, s)) if (n < 4 && hold(server, s, id, "")) n++;
                for (ServerPlayer p : players(level, at, 12)) swallow(p, at, SWALLOW);
                grow(s, n * 6);
                drain(server, n);
                Arcana.sound(level, at, SoundEvents.FIRE_AMBIENT, 2, 0.6F);
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 4, at.z, 20, 0.3, 0.6, 0.3, 0.01);
                yield Refusal.NONE;
            }
            case NEVINKO -> {
                if (who == null) yield Refusal.NO_TARGET;
                s.held.clear();
                s.marks.clear();
                s.held.add(who.toString());
                s.marks.add(nameOf(server, who));
                Minds.impose(server, who, Emotion.TRUST, 80, "", "", 14);
                Mind.Feeling f = Minds.of(server, who).strongest(Minds.day(server));
                ReignService.report(server, s, "listens", Folk.name(s.marks.getFirst()), Component.translatable((f == null ? Emotion.CONTENT : f.emotion).key()));
                yield Refusal.NONE;
            }
            case STITONOS -> {
                for (UUID id : near(server, level, at, s)) if (s.held.size() < 8 && !s.held.contains(id.toString())) {
                    s.held.add(id.toString());
                    s.marks.add(nameOf(server, id));
                    Minds.impose(server, id, Emotion.LOYALTY, 70, lord(server), VOICE, 7);
                }
                drain(server, s.held.size());
                yield s.held.isEmpty() ? Refusal.EMPTY : Refusal.NONE;
            }
            case ORLOJ -> {
                List<UUID> all = people(server, s);
                java.util.Collections.shuffle(all, new java.util.Random(level.getRandom().nextLong()));
                s.marks.removeIf(m -> m.startsWith("*"));
                for (UUID id : all) if (s.marks.size() < 12 + s.held.size()) s.marks.add("*" + id);
                feel(server, all, Emotion.REVENGE, 60, 3);
                s.hour = hour(server);
                Arcana.sound(level, at, SoundEvents.BELL_RESONATE, 2, 0.5F);
                yield all.isEmpty() ? Refusal.EMPTY : Refusal.NONE;
            }
            case ZRKADLO -> {
                if (who == null && player == null) yield Refusal.NO_TARGET;
                lie(server, s, who != null ? who.toString() : player.getUUID().toString(), who != null ? nameOf(server, who) : player.getGameProfile().name(), crowd(server, level, at, s));
                yield Refusal.NONE;
            }
            case VABNIK -> {
                int n = 0;
                for (UUID id : near(server, level, at, s)) if (n < 3 && misses(server, id) && plantFlower(server, s, level, id)) n++;
                for (ServerPlayer p : players(level, at, 16)) {
                    Arcana.still(p, PLAYER);
                    p.sendOverlayMessage(Component.translatable("realms_elite.senti.rooted"));
                }
                feel(server, crowd(server, level, at, s), Emotion.AFFECTION, 70, 3);
                yield Refusal.NONE;
            }
            case NIKTO -> {
                if (player != null) {
                    NAMELESS.put(player.getUUID(), server.getTickCount() + SWALLOW * 20);
                    player.sendSystemMessage(Component.translatable("realms_elite.senti.nameless"));
                    yield Refusal.NONE;
                }
                yield who != null ? eat(server, s, who) : Refusal.NO_TARGET;
            }
            case SLNKO -> {
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(48, 40, 48), x -> x.isAlive() && !Arcana.protectedFrom(server, x) && shadow(level, x))) {
                    if (e instanceof ServerPlayer p && (p.isCreative() || p.isSpectator())) continue;
                    Arcana.still(e, e instanceof ServerPlayer ? PLAYER : REST);
                    level.sendParticles(ParticleTypes.SQUID_INK, e.getX(), e.getY() + 0.1, e.getZ(), 12, 0.4, 0.02, 0.4, 0.01);
                    if (e instanceof ServerPlayer p) p.sendOverlayMessage(Component.translatable("realms_elite.senti.shadow"));
                }
                List<UUID> all = crowd(server, level, at, s);
                feel(server, all, Emotion.FEAR, 80, 3);
                feel(server, all, Emotion.ANGER, 60, 3);
                Arcana.sound(level, at, SoundEvents.WITHER_AMBIENT, 2, 0.5F);
                yield Refusal.NONE;
            }
            case DVOJNIK -> Refusal.NO_POWER;
        };
        if (r == Refusal.NONE) {
            s.rest[0] = REST;
            ReignService.dirty(server);
        }
        return r;
    }

    /** Použije pravidlo hneď na daného tvora, bez chôdze k nemu; len pre skúšky a snímky z hry. */
    public static Refusal trial(MinecraftServer server, Servant s, LivingEntity at) {
        UUID who = at instanceof ServerPlayer ? at.getUUID() : Folk.of(at);
        s.target = (who == null ? at.getUUID() : who).toString();
        return use(server, s, ReignService.body(s), new ReignService.Aim((ServerLevel) at.level(), at.position(), at));
    }

    private static List<UUID> near(MinecraftServer server, ServerLevel level, Vec3 at, Servant s) {
        List<UUID> all = crowd(server, level, at, s);
        all.sort(java.util.Comparator.comparingDouble(id -> Folk.where(server, id) == null ? 1e9 : Folk.where(server, id).pos().distToCenterSqr(at)));
        return all;
    }

    /** Pod nohami má tieň: vidí naň obloha a je svetlo. */
    private static boolean shadow(ServerLevel level, LivingEntity e) { return level.canSeeSky(BlockPos.containing(e.getEyePosition())) && level.getMaxLocalRawBrightness(e.blockPosition()) > 0; }

    /** Hráč uviazne v Útulni; povolí sám. */
    private static void swallow(ServerPlayer p, Vec3 at, int seconds) {
        Arcana.move(p, at);
        Arcana.still(p, seconds);
        Arcana.effect(p, MobEffects.DARKNESS, seconds, 0);
        p.sendOverlayMessage(Component.translatable("realms_elite.senti.guest", seconds));
    }

    // Baran ------------------------------------------------------------

    private static Refusal charge(FormEntity b, Servant s, Vec3 to) {
        Vec3 way = to.subtract(b.position()).multiply(1, 0, 1);
        if (way.lengthSqr() < 1) return Refusal.NEAR;
        Run r = new Run();
        r.dir = way.normalize();
        // Beží rovno ešte dvanásť blokov za cieľ, zabočiť nevie.
        r.left = (int) Math.min(160, (way.length() + 12) / 0.75);
        RUNS.put(s.id, r);
        Arcana.sound((ServerLevel) b.level(), b.position(), SoundEvents.RAVAGER_ROAR, 2, 0.7F);
        return Refusal.NONE;
    }

    /** Smie zbúrať: nie podložie ani trezor a len keď svet dovoľuje tvorom ničiť. */
    private static boolean breakable(ServerLevel level, FormEntity b, BlockPos p) {
        BlockState st = level.getBlockState(p);
        return !st.isAir() && st.getDestroySpeed(level, p) >= 0 && st.getDestroySpeed(level, p) < 40 && net.neoforged.neoforge.event.EventHooks.canEntityGrief(level, b)
                && net.neoforged.neoforge.common.CommonHooks.canEntityDestroy(level, p, b) && !sk.realms.economy.world.VaultService.shielded(level, p);
    }

    /** Každý tik behu. */
    static void tick(MinecraftServer server) {
        if (RUNS.isEmpty()) return;
        for (var e : List.copyOf(RUNS.entrySet())) {
            Servant s = ReignService.reign(server).servant(e.getKey());
            FormEntity b = s == null ? null : ReignService.body(s);
            Run r = e.getValue();
            if (b == null || s.halted || s.driven || r.left-- <= 0) {
                RUNS.remove(e.getKey());
                continue;
            }
            ServerLevel level = (ServerLevel) b.level();
            b.getNavigation().stop();
            b.setYRot((float) Math.toDegrees(Math.atan2(-r.dir.x, r.dir.z)));
            b.yBodyRot = b.yHeadRot = b.getYRot();
            boolean wall = false;
            AABB ahead = b.getBoundingBox().move(r.dir.scale(1.1)).deflate(0.05);
            for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(ahead.minX, b.getY() + 0.6, ahead.minZ), BlockPos.containing(ahead.maxX, ahead.maxY, ahead.maxZ))) {
                if (level.getBlockState(p).getCollisionShape(level, p).isEmpty()) continue;
                if (!breakable(level, b, p)) {
                    // Podložie a trezor ho zastavia, slabinou však nie sú.
                    RUNS.remove(s.id);
                    continue;
                }
                Ruins.smash(level, p, s, b);
                wall = true;
                r.broken++;
            }
            if (wall && r.broken % 4 == 0) grow(s, 2);
            for (LivingEntity x : level.getEntitiesOfClass(LivingEntity.class, b.getBoundingBox().inflate(0.4), x -> x != b && x.isAlive() && !Arcana.protectedFrom(server, x) && Folk.of(x) == null)) {
                x.hurtServer(level, level.damageSources().mobAttack(b), s.damage());
                x.push(r.dir.x * 1.6, 0.6, r.dir.z * 1.6);
                x.hurtMarked = true;
            }
            // Zabočiť ani zastať nevie: za zrázom alebo vo vode je po ňom, kým ho zakladateľ nezobudí.
            if (b.isInWater() || !b.onGround() && b.fallDistance > 4) {
                RUNS.remove(s.id);
                halt(server, s, "straight");
                continue;
            }
            b.setDeltaMovement(r.dir.x * 0.75, Math.min(b.getDeltaMovement().y, b.horizontalCollision ? 0.42 : 0), r.dir.z * 0.75);
            if (b.horizontalCollision && b.onGround()) b.setDeltaMovement(r.dir.x * 0.75, 0.42, r.dir.z * 0.75);
            b.hurtMarked = true;
            if (server.getTickCount() % 3 == 0) level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, b.getX(), b.getY() + 0.2, b.getZ(), 3, 0.6, 0.1, 0.6, 0.02);
        }
    }

    /** Práve sa pohybuje po svojom a rozkazy chôdze naň neplatia. */
    static boolean moves(Servant s) { return RUNS.containsKey(s.id) || s.is(Senti.SLNKO); }

    /** Koľko % budovy pred ním ešte stojí. */
    private static int standing(ServerLevel level, int[] spot) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(spot[0] - 6, spot[1], spot[2] - 6, spot[0] + 6, spot[1] + 9, spot[2] + 6)) if (level.getBlockState(p).blocksMotion()) n++;
        return n;
    }

    // Umieráčik --------------------------------------------------------

    private static Refusal ring(MinecraftServer server, Servant s, ServerLevel level, Vec3 at) {
        long day = Minds.day(server);
        if (s.hour == day) return Refusal.RESTING;
        s.hour = day;
        for (LivingEntity e : Arcana.around(level, at, 48, null)) Arcana.still(e, e instanceof ServerPlayer ? PLAYER : REST);
        for (ServerPlayer p : players(level, at, 48)) p.sendOverlayMessage(Component.translatable("realms_elite.senti.toll"));
        List<UUID> all = people(server, s);
        for (UUID id : all) {
            Folk.Where w = Folk.where(server, id);
            if (w != null && w.body() instanceof LivingEntity l && l.level() == level) Arcana.still(l, REST);
        }
        feel(server, all, Emotion.SADNESS, 85, 5);
        for (int i = 0; i < 3; i++) Arcana.ring(level, at.add(0, i, 0), 0x3A4A7A, 10 + i * 8);
        Arcana.sound(level, at, SoundEvents.BELL_BLOCK, 4, 0.5F);
        Arcana.sound(level, at, SoundEvents.BELL_RESONATE, 4, 0.6F);
        return Refusal.NONE;
    }

    // Nafúkanec --------------------------------------------------------

    private static Refusal burst(MinecraftServer server, Servant s, ServerLevel level, Vec3 at, @Nullable FormEntity b) {
        if (s.count < 10) return Refusal.EMPTY;
        double r = 4 + s.count * 0.16;
        for (LivingEntity e : Arcana.around(level, at, r, b)) {
            e.hurtServer(level, level.damageSources().explosion(b, b), 6 + s.count * 0.2F);
            Vec3 away = e.position().subtract(at).normalize();
            e.push(away.x * 1.5, 0.7, away.z * 1.5);
            e.hurtMarked = true;
        }
        feel(server, people(server, s), Emotion.ANGER, Math.min(95, 40 + s.count / 2), 5);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 1, at.z, 1 + s.count / 30, r / 3, 0.5, r / 3, 0);
        Arcana.sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 4, 0.8F);
        s.count = 0;
        s.grown = 0;
        grow(s, 0);
        return Refusal.NONE;
    }

    // Zlodejko ---------------------------------------------------------

    private static int worth(ItemStack i) { return i.isEmpty() || i.has(ReignContent.LINK.get()) ? -1 : i.getRarity().ordinal() * 100 + (i.isEnchanted() ? 80 : 0) + (i.has(DataComponents.CUSTOM_NAME) ? 60 : 0) + (i.isDamageableItem() ? 20 : 0); }

    /** Hráčovi vezme najcennejšiu vec a podstrčí ju najbližšiemu inému hráčovi; keď tam nikto nie je, prinesie ju zakladateľovi. */
    private static Refusal pocket(MinecraftServer server, Servant s, ServerPlayer from) {
        int best = -1;
        var inv = from.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (worth(inv.getItem(i)) > (best < 0 ? -1 : worth(inv.getItem(best)))) best = i;
        if (best < 0) return Refusal.EMPTY;
        ServerPlayer to = null;
        for (ServerPlayer p : from.level().players()) if (p != from && !p.isSpectator() && !Arcana.protectedFrom(server, p) && (to == null || p.distanceToSqr(from) < to.distanceToSqr(from))) to = p;
        if (to == null) to = ReignService.founder(server);
        if (to == null) return Refusal.NO_TARGET;
        ItemStack loot = inv.removeItemNoUpdate(best);
        Component what = loot.getHoverName();
        ReignService.give(to, loot);
        ReignService.report(server, s, "stolen", what, from.getGameProfile().name(), to.getGameProfile().name());
        return Refusal.NONE;
    }

    /** Človeku zmizne to najmilšie a nájde sa u suseda. */
    private static Refusal plant(MinecraftServer server, Servant s, UUID who) {
        List<UUID> all = new ArrayList<>(Influence.neighbours(server, who));
        all.remove(who);
        if (all.isEmpty()) return Refusal.EMPTY;
        UUID other = all.get((int) Math.floorMod(who.hashCode() + Minds.day(server) * 7, all.size()));
        String a = nameOf(server, who), b = nameOf(server, other);
        Minds.impose(server, who, Emotion.INJUSTICE, 80, other.toString(), b, 7);
        Minds.impose(server, who, Emotion.ANGER, 75, other.toString(), b, 7);
        Minds.happen(server, who, Happening.QUARREL, other.toString(), b);
        Minds.edit(server, who).bond(other.toString(), b, -40, -40, Minds.day(server));
        Minds.happen(server, other, Happening.SCANDAL, who.toString(), a);
        drain(server, 2);
        ReignService.report(server, s, "planted", Folk.name(a), Folk.name(b));
        return Refusal.NONE;
    }

    // Korunáč ----------------------------------------------------------

    private static Refusal crownPlayer(ServerLevel level, ServerPlayer p) {
        // Hráčovi koruna len zatieni pohľad a každý ho cez ňu vidí.
        Arcana.effect(p, MobEffects.GLOWING, SWALLOW, 0);
        Arcana.effect(p, MobEffects.SLOWNESS, PLAYER, 1);
        p.sendOverlayMessage(Component.translatable("realms_elite.senti.crowned"));
        Arcana.sound(level, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4F, 0.6F);
        return Refusal.NONE;
    }

    /** Korunovaný túži vládnuť a okolie mu závidí. */
    private static Refusal crown(MinecraftServer server, Servant s, UUID who) {
        s.held.clear();
        s.marks.clear();
        s.held.add(who.toString());
        String name = nameOf(server, who);
        s.marks.add(name);
        Minds.impose(server, who, Emotion.AMBITION, 95, "", "", 7);
        Minds.impose(server, who, Emotion.LOYALTY, 70, lord(server), VOICE, 7);
        List<UUID> others = new ArrayList<>(Influence.neighbours(server, who));
        others.remove(who);
        for (UUID id : others) Minds.impose(server, id, Emotion.ENVY, 60, who.toString(), name, 5);
        drain(server, 1 + others.size());
        ReignService.report(server, s, "crowned", Folk.name(name));
        return Refusal.NONE;
    }

    // Zrkadlo ----------------------------------------------------------

    private static final int LIES = 4;

    private static void lie(MinecraftServer server, Servant s, String about, String name, List<UUID> crowd) {
        int kind = Math.floorMod(about.hashCode() + (int) Minds.day(server), LIES);
        s.told = "realms_elite.senti.lie." + kind;
        s.marks.clear();
        s.marks.add(about + "|" + name);
        for (UUID id : crowd) {
            if (id.toString().equals(about)) continue;
            Minds.impose(server, id, Emotion.INJUSTICE, 70, about, name, 7);
            Minds.edit(server, id).bond(about, name, -35, -30, Minds.day(server));
        }
        drain(server, crowd.size());
        try {
            UUID victim = UUID.fromString(about);
            if (Folk.find(server, victim) != null) Minds.happen(server, victim, Happening.SCANDAL);
        } catch (IllegalArgumentException e) {
            return;
        }
        ReignService.report(server, s, "lied", Component.translatable(s.told, Folk.name(name)), crowd.size());
        ServerLevel level = ReignService.level(server, s.level);
        if (level != null) for (ServerPlayer p : level.players()) if (p.distanceToSqr(s.x, s.y, s.z) < CROWD * CROWD && !EliteService.founder(p)) p.sendSystemMessage(Component.translatable("realms_elite.senti.mirror", Component.translatable(s.told, Folk.name(name))));
    }

    // Vábnik -----------------------------------------------------------

    private static boolean misses(MinecraftServer server, UUID id) {
        for (Mind.Tie t : Minds.of(server, id).ties.values()) if (t.affection >= 10) return true;
        // Kto v pamäti nemá nikoho blízkeho, ten volaniu odolá; platí to asi pre štvrtinu ľudí.
        return Minds.of(server, id).ties.isEmpty() && Math.floorMod(id.hashCode(), 4) != 0;
    }

    private static boolean plantFlower(MinecraftServer server, Servant s, ServerLevel level, UUID id) {
        double a = s.held.size() * 2.4, r = 2.6 + s.held.size() * 0.28;
        BlockPos p = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(s.x + Math.cos(a) * r, s.y, s.z + Math.sin(a) * r));
        if (Math.abs(p.getY() - s.y) > 6) p = BlockPos.containing(s.x + Math.cos(a) * r, s.y, s.z + Math.sin(a) * r);
        return hold(server, s, id, "|" + p.getX() + "|" + p.getY() + "|" + p.getZ());
    }

    // Nikto ------------------------------------------------------------

    /** Zje meno: človek zmizne a nikto si naňho nespomenie. */
    private static Refusal eat(MinecraftServer server, Servant s, UUID who) {
        String key = who.toString();
        List<UUID> near = Influence.neighbours(server, who);
        if (!hold(server, s, who, "")) return Refusal.TAKEN;
        for (UUID id : near) if (!id.equals(who)) {
            Mind m = Minds.edit(server, id);
            m.ties.remove(key);
            m.memories.removeIf(x -> key.equals(x.about));
            m.feelings.removeIf(f -> key.equals(f.about));
        }
        grow(s, 5);
        drain(server, 1);
        ReignService.report(server, s, "eaten", Folk.name(s.marks.getLast()));
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ údel

    /** Raz za sekundu: deň, hodina a slabiny, ktoré vidno. */
    static void second(MinecraftServer server, Servant s, long day) {
        FormEntity b = ReignService.body(s);
        ServerLevel level = b == null ? null : (ServerLevel) b.level();
        if (s.is(Senti.VABNIK)) flowers(server, s);
        if (s.is(Senti.KORUNAC) && !s.held.isEmpty()) Props.crown(server, s, UUID.fromString(s.held.getFirst()));
        if (s.halted) return;
        if (s.clock < 0) s.clock = day;
        if (s.clock != day) {
            // Po dlhej neprítomnosti dobehne najviac týždeň.
            s.clock = Math.max(s.clock, day - 7);
            while (s.clock < day && !s.halted) {
                s.clock++;
                if (s.is(Senti.NAFUKANEC)) swell(server, s);
                if (s.purpose) fate(server, s);
                else if (s.is(Senti.KORUNAC) && !s.held.isEmpty()) pass(server, s, false);
            }
            ReignService.dirty(server);
        }
        if (s.is(Senti.ORLOJ)) clockwork(server, s);
        if (b == null) return;
        switch (s.monster()) {
            case BARAN -> {
                if (!s.purpose || s.spot == null || RUNS.containsKey(s.id) || server.getTickCount() < READY.getOrDefault(s.id, 0)) return;
                READY.put(s.id, server.getTickCount() + 120);
                int now = standing(level, s.spot);
                if (s.count == 0) s.count = Math.max(1, now);
                s.progress = Math.clamp((s.count - now) * 125L / s.count, 0, 100);
                if (s.progress >= 100) done(server, s);
                else {
                    double a = level.getRandom().nextDouble() * 4 - 2;
                    charge(b, s, new Vec3(s.spot[0] + 0.5 + a, s.spot[1], s.spot[2] + 0.5 - a));
                }
            }
            case REBRAK -> {
                // Traja ľudia spolu, ktorí sa ho neboja, ho rozptýlia.
                int brave = 0;
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, b.getBoundingBox().inflate(5, 3, 5), x -> x != b && x.isAlive() && !(x instanceof FormEntity))) {
                    UUID id = Folk.of(e);
                    if (e instanceof ServerPlayer p ? !EliteService.founder(p) && !p.isSpectator() : id != null && Minds.of(server, id).level(Emotion.FEAR, day) < 30) brave++;
                }
                if (brave >= 3) halt(server, s, "three");
            }
            case UTULNA -> {
                if (server.getTickCount() % 80 < 20) level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, b.getX(), b.getY() + b.getBbHeight(), b.getZ(), 2, 0.1, 0.2, 0.1, 0.01);
            }
            case SLNKO -> {
                // Visí nad miestom a nezapadá.
                b.setNoGravity(true);
                b.setDeltaMovement(Vec3.ZERO);
                double y = Math.max(s.py, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) s.px, (int) s.pz)) + 24;
                ServerPlayer m = s.command() == Reign.Order.FOLLOW ? ReignService.founder(server) : null;
                if (m != null && m.level() == level) {
                    s.px = m.getX();
                    s.pz = m.getZ();
                }
                b.teleportTo(s.px, y, s.pz);
                if (s.purpose) for (LivingEntity e : Arcana.around(level, new Vec3(s.px, y - 24, s.pz), 40, null)) if (shadow(level, e)) Arcana.effect(e, MobEffects.SLOWNESS, 3, 1);
            }
            default -> { }
        }
    }

    private static void done(MinecraftServer server, Servant s) {
        s.progress = 100;
        s.purpose = false;
        s.count = 0;
        ReignService.report(server, s, "destiny", Component.translatable("realms_elite.senti." + s.monster().key() + ".fate"));
        ReignService.dirty(server);
    }

    private static void step(MinecraftServer server, Servant s, int by) {
        s.progress = Math.min(100, s.progress + by);
        if (s.progress >= 100) done(server, s);
    }

    /** Nafúkanec rastie z hádok a neúspechov, spokojnosť ho vyfukuje. */
    private static void swell(MinecraftServer server, Servant s) {
        List<UUID> all = people(server, s);
        if (all.isEmpty()) return;
        long day = Minds.day(server), sum = 0;
        for (UUID id : all) {
            Mind m = Minds.of(server, id);
            sum += Math.max(m.level(Emotion.FRUSTRATION, day), m.level(Emotion.ANGER, day)) - m.level(Emotion.CONTENT, day) / 2;
        }
        int was = s.count;
        s.count = Math.clamp(s.count + Math.clamp(sum / all.size(), -10, 30) + (s.purpose ? 12 : 4), 0, 100);
        s.grown = s.count * 8 / 10;
        grow(s, 0);
        if (was > 0 && s.count == 0) halt(server, s, "works");
    }

    /** Jeden deň s údelom. Funguje aj ďaleko od hráčov: pôsobí na záznamy ľudí. */
    public static void fate(MinecraftServer server, Servant s) {
        ServerLevel level = ReignService.level(server, s.level);
        if (level == null) return;
        Vec3 at = new Vec3(s.x, s.y, s.z);
        List<UUID> all = s.is(Senti.NEVINKO) ? List.of() : people(server, s);
        long day = Minds.day(server);
        switch (s.monster()) {
            case REBRAK -> {
                feel(server, all, Emotion.FEAR, 75, 2);
                for (UUID id : all) Minds.impose(server, id, Emotion.CONTENT, 0, "", "", 2);
                grow(s, 3);
                step(server, s, 7);
            }
            case UMIERACIK -> {
                s.hour = -1;
                ring(server, s, level, at);
                step(server, s, 15);
                if (s.progress >= 100) for (UUID id : all) {
                    Minds.impose(server, id, Emotion.SADNESS, 95, "", "", 28);
                    Minds.impose(server, id, Emotion.LOYALTY, 80, lord(server), VOICE, 28);
                }
            }
            case NAFUKANEC -> {
                s.progress = s.count;
                if (s.count >= 100) {
                    burst(server, s, level, at, ReignService.body(s));
                    done(server, s);
                }
            }
            case ZLODEJKO -> {
                if (!all.isEmpty()) plant(server, s, all.get(level.getRandom().nextInt(all.size())));
                step(server, s, 10);
            }
            case KORUNAC -> pass(server, s, true);
            case UTULNA -> {
                if (!all.isEmpty() && hold(server, s, all.get(level.getRandom().nextInt(all.size())), "")) grow(s, 5);
                drain(server, 1);
                s.progress = s.held.size() * 100 / Math.max(1, Math.min(HELD, s.held.size() + all.size()));
                if (s.held.size() >= HELD || all.size() <= 1) done(server, s);
            }
            case NEVINKO -> {
                if (s.held.isEmpty()) return;
                UUID who = UUID.fromString(s.held.getFirst());
                Mind m = Minds.edit(server, who);
                m.bond(lord(server), VOICE, 6, 6, day);
                Minds.impose(server, who, Emotion.TRUST, 85, "", "", 3);
                Mind.Feeling f = m.strongest(day);
                Mind.Memory last = m.memories.isEmpty() ? null : m.memories.getLast();
                ReignService.report(server, s, last == null ? "listens" : "heard", Folk.name(s.marks.getFirst()), Component.translatable((f == null ? Emotion.CONTENT : f.emotion).key()), last == null ? "" : Component.translatable(last.key, Folk.name(last.who)));
                drain(server, 1);
                step(server, s, 4);
                if (s.progress >= 100) Minds.impose(server, who, Emotion.LOYALTY, 100, lord(server), VOICE, 56);
            }
            case STITONOS -> {
                for (UUID id : all) if (s.held.size() < 8 && !s.held.contains(id.toString())) {
                    s.held.add(id.toString());
                    s.marks.add(nameOf(server, id));
                    break;
                }
                s.progress = s.held.size() * 100 / 8;
            }
            case ORLOJ -> {
                if (s.marks.stream().noneMatch(m -> m.startsWith("*"))) {
                    s.rest[0] = 0;
                    use(server, s, null, null);
                }
            }
            case ZRKADLO -> {
                if (all.isEmpty()) return;
                UUID who = all.get(level.getRandom().nextInt(all.size()));
                for (UUID id : all) if (standing(server, id) > standing(server, who)) who = id;
                lie(server, s, who.toString(), nameOf(server, who), all);
                step(server, s, 15);
            }
            case VABNIK -> {
                for (UUID id : all) if (misses(server, id) && plantFlower(server, s, level, id)) break;
                feel(server, all, Emotion.AFFECTION, 60, 2);
                s.progress = s.held.size() * 100 / HELD;
                if (s.held.size() >= HELD) done(server, s);
            }
            case NIKTO -> {
                if (!all.isEmpty()) eat(server, s, all.get(level.getRandom().nextInt(all.size())));
                s.progress = s.held.size() * 100 / HELD;
                if (s.held.size() >= HELD) done(server, s);
            }
            case SLNKO -> {
                feel(server, all, Emotion.FEAR, 70, 2);
                feel(server, all, Emotion.ANGER, 55, 2);
                step(server, s, 10);
            }
            case DVOJNIK -> {
                UUID who = Plumes.copied(server, s.id);
                if (who == null) return;
                Minds.impose(server, who, Emotion.LOYALTY, 100, lord(server), VOICE, 7);
                Minds.edit(server, who).bond(lord(server), VOICE, 20, 20, day);
                Mind.Feeling f = Minds.of(server, who).strongest(day);
                ReignService.report(server, s, "serves", Folk.name(nameOf(server, who)), Component.translatable((f == null ? Emotion.LOYALTY : f.emotion).key()));
                step(server, s, 5);
            }
            case BARAN -> { }
        }
    }

    private static int standing(MinecraftServer server, UUID id) {
        Folk.Person p = Folk.find(server, id);
        return p == null ? 0 : p.standing();
    }

    /** Koruna prejde na ďalšieho; s údelom vždy na mocnejšieho, kým ju nemá ten, kto vládne. */
    private static void pass(MinecraftServer server, Servant s, boolean up) {
        UUID now = s.held.isEmpty() ? null : UUID.fromString(s.held.getFirst());
        List<UUID> all = now == null ? people(server, s) : new ArrayList<>(Influence.neighbours(server, now));
        all.sort(java.util.Comparator.comparingInt(id -> standing(server, id)));
        if (all.isEmpty()) return;
        if (!up) {
            all.remove(now);
            if (!all.isEmpty()) crown(server, s, all.get((int) Math.floorMod(Minds.day(server) * 31 + s.id, all.size())));
            return;
        }
        int i = now == null ? -1 : all.indexOf(now), next = Math.min(all.size() - 1, Math.max(i + 1, i + (all.size() - i) / 2));
        crown(server, s, all.get(next));
        s.progress = (next + 1) * 100 / all.size();
        if (next < all.size() - 1) return;
        Minds.impose(server, all.get(next), Emotion.LOYALTY, 100, lord(server), VOICE, 56);
        done(server, s);
    }

    /** Orloj: každú hernú hodinu zmizne jedno meno. Keď v tej hodine nikto nikoho neudal, všetci sa vrátia. */
    private static void clockwork(MinecraftServer server, Servant s) {
        long now = hour(server);
        if (s.hour < 0) s.hour = now;
        List<String> waiting = new ArrayList<>(s.marks.stream().filter(m -> m.startsWith("*")).toList());
        if (now == s.hour || waiting.isEmpty()) return;
        s.hour = now;
        long day = Minds.day(server);
        // Kto sa hnevá alebo chce pomstu, udá niekoho sám od seba; pokojné mesto orloj zastaví.
        UUID named = null;
        for (String w : waiting) {
            UUID id = UUID.fromString(w.substring(1));
            Mind m = Minds.of(server, id);
            if (Math.max(m.level(Emotion.REVENGE, day), Math.max(m.level(Emotion.ANGER, day), m.level(Emotion.ENVY, day))) >= 35) named = id;
        }
        if (s.count == 0 && named == null) {
            halt(server, s, "silence");
            return;
        }
        s.count = 0;
        for (String w : waiting) {
            UUID id = UUID.fromString(w.substring(1));
            if (id.equals(named) && waiting.size() > 1) continue;
            s.marks.remove(w);
            // Mená v kruhu a zmiznutí majú spoločný zoznam, čakajúci sú vždy na konci.
            List<String> rest = new ArrayList<>(s.marks.stream().filter(m -> m.startsWith("*")).toList());
            s.marks.removeAll(rest);
            boolean gone = hold(server, s, id, "");
            s.marks.addAll(rest);
            if (gone) {
                ReignService.report(server, s, "vanished", Folk.name(nameOf(server, id)), rest.size());
                ServerLevel level = ReignService.level(server, s.level);
                if (level != null) Arcana.sound(level, new Vec3(s.x, s.y, s.z), SoundEvents.BELL_BLOCK, 3, 0.4F);
            }
            s.progress = 100 - rest.size() * 100 / 12;
            if (rest.isEmpty()) done(server, s);
            break;
        }
        ReignService.dirty(server);
    }

    // ------------------------------------------------------------------ slabiny

    private static void flowers(MinecraftServer server, Servant s) {
        ServerLevel level = ReignService.level(server, s.level);
        if (level == null) return;
        for (int i = 0; i < s.held.size() && i < s.marks.size(); i++) {
            String[] m = s.marks.get(i).split("\\|");
            if (m.length == 4) Props.flower(level, s.id, s.held.get(i), m[0], new BlockPos(Integer.parseInt(m[1]), Integer.parseInt(m[2]), Integer.parseInt(m[3])));
        }
    }

    /** Kvet niekto presadil domov. */
    static void picked(ServerPlayer sp, int servant, String person) {
        MinecraftServer server = sp.level().getServer();
        Servant s = ReignService.reign(server).servant(servant);
        int i = s == null ? -1 : s.held.indexOf(person);
        if (i < 0) return;
        sp.sendOverlayMessage(Component.translatable("realms_elite.senti.replanted", Folk.name(s.marks.get(i).split("\\|")[0])));
        free(server, s, i);
        if (s.held.isEmpty()) halt(server, s, "flowers");
    }

    /** Klik hráča na telo; {@code true} = vybavené. */
    static boolean touch(ServerPlayer sp, Servant s, FormEntity body) {
        MinecraftServer server = sp.level().getServer();
        if (EliteService.acting(sp) || s.halted) return false;
        ItemStack held = sp.getMainHandItem();
        String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(held.getItem()).getPath();
        boolean found = switch (s.monster()) {
            // Srdce zvona vytrhne len ten, kto ešte o nič neprišiel: v tomto svete ani raz nezomrel.
            case UMIERACIK -> held.isEmpty() && sp.getStats().getValue(Stats.CUSTOM.get(Stats.DEATHS)) == 0;
            case ZLODEJKO -> poor(sp);
            case UTULNA -> held.getItem() instanceof BlockItem;
            case NEVINKO -> path.contains("lantern") || path.contains("torch") || held.is(Items.WRITABLE_BOOK) || held.is(Items.WRITTEN_BOOK);
            case ZRKADLO -> path.contains("glass") && held.getItem() instanceof BlockItem || path.contains("mirror");
            default -> false;
        };
        if (!found) {
            sp.sendOverlayMessage(Component.translatable("realms_elite.senti.hint." + s.monster().key()));
            return true;
        }
        if (s.is(Senti.UTULNA)) held.consume(1, sp);
        halt(server, s, "touch");
        return true;
    }

    /** Kto nemá takmer nič, tomu Zlodejko nemá čo vziať a vidí ho. */
    public static boolean poor(Player p) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (!p.getInventory().getItem(i).isEmpty()) n++;
        return n <= 3;
    }

    /** Hráč udrel korunovaného: koruna sa rozbila. */
    static void struck(ServerPlayer sp, LivingEntity e) {
        MinecraftServer server = sp.level().getServer();
        Reign r = ReignService.reign(server);
        if (r.servants.isEmpty() || EliteService.founder(sp)) return;
        UUID id = Folk.of(e);
        for (Servant s : r.servants) if (s.is(Senti.KORUNAC) && !s.halted && id != null && s.held.contains(id.toString())) {
            Minds.release(server, id, Emotion.AMBITION);
            halt(server, s, "crown");
            return;
        }
    }

    /** Čo hráč povie nahlas: Nevinko to donesie, meno otvorí štít, pustí hosťa, vráti zjedené meno a na orloji niekoho udá. */
    static boolean said(ServerPlayer sp, String text) {
        MinecraftServer server = sp.level().getServer();
        Reign r = ReignService.reign(server);
        if (!EliteService.founder(sp)) for (Servant s : List.copyOf(r.servants)) {
            if (s.senti == 0 || s.halted || !s.level.equals(ReignService.id(sp.level())) || sp.distanceToSqr(s.x, s.y, s.z) > 32 * 32) continue;
            if (s.is(Senti.NEVINKO)) ReignService.report(server, s, "said", sp.getGameProfile().name(), text);
            if (s.is(Senti.STITONOS) || s.is(Senti.UTULNA) || s.is(Senti.NIKTO) || s.is(Senti.ORLOJ)) for (int i = 0; i < s.marks.size(); i++) {
                String m = s.marks.get(i), name = m.startsWith("*") ? nameOf(server, UUID.fromString(m.substring(1))) : m;
                if (name.length() < 3 || !called(text, name)) continue;
                if (s.is(Senti.ORLOJ)) {
                    if (!m.startsWith("*")) continue;
                    // Udaný ide na rad prvý a ručička sa pohne.
                    s.marks.remove(i);
                    s.marks.add(s.held.size(), m);
                    s.count = 1;
                    sp.sendOverlayMessage(Component.translatable("realms_elite.senti.denounced", Folk.name(name)));
                } else if (s.is(Senti.STITONOS)) {
                    OPEN.put(s.id, server.getTickCount() + 200);
                    s.held.remove(i);
                    s.marks.remove(i);
                    sp.sendOverlayMessage(Component.translatable("realms_elite.senti.opened", Folk.name(name)));
                    if (s.held.isEmpty()) halt(server, s, "faces");
                } else {
                    if (s.is(Senti.NIKTO) && !sp.getMainHandItem().is(Items.PAPER)) {
                        sp.sendOverlayMessage(Component.translatable("realms_elite.senti.hint.nikto"));
                        break;
                    }
                    free(server, s, i);
                    sp.sendOverlayMessage(Component.translatable("realms_elite.senti.returned", Folk.name(name)));
                    if (s.held.isEmpty()) halt(server, s, "name");
                }
                ReignService.dirty(server);
                break;
            }
        }
        Integer until = NAMELESS.get(sp.getUUID());
        if (until == null) return false;
        if (until <= server.getTickCount()) {
            NAMELESS.remove(sp.getUUID());
            return false;
        }
        sp.sendOverlayMessage(Component.translatable("realms_elite.senti.unheard"));
        return true;
    }

    /** Volanie menom; stačí krstné. */
    private static boolean called(String text, String name) {
        String t = text.toLowerCase(java.util.Locale.ROOT), first = name.split(" ")[0].toLowerCase(java.util.Locale.ROOT);
        return first.length() >= 3 && t.contains(first);
    }

    /** Rana zakladateľa prejde na iného; vráti {@code true}, ak ju Štítonoš prevzal. */
    static boolean shielded(ServerPlayer founder, float damage) {
        MinecraftServer server = founder.level().getServer();
        for (Servant s : ReignService.reign(server).servants) {
            if (!s.is(Senti.STITONOS) || s.halted || s.held.isEmpty() || server.getTickCount() < OPEN.getOrDefault(s.id, 0) || !s.level.equals(ReignService.id(founder.level()))) continue;
            UUID id = UUID.fromString(s.held.get(founder.getRandom().nextInt(s.held.size())));
            if (damage >= 1) Minds.happen(server, id, Happening.ILLNESS);
            Folk.Where w = Folk.where(server, id);
            if (w != null && w.body() instanceof LivingEntity l && l.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, l.getX(), l.getY() + 1, l.getZ(), 6, 0.3, 0.4, 0.3, 0.1);
                l.hurtServer(level, level.damageSources().magic(), Math.min(damage, Math.max(0, l.getHealth() - 1)));
            }
            Arcana.sound(founder.level(), founder.position(), SoundEvents.SHIELD_BLOCK.value(), 1, 0.7F);
            return true;
        }
        return false;
    }

    /** Dokončené dielo (položený blok) vyfukuje Nafúkanca vedľa stavby. */
    static void built(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        if (EliteService.founder(sp)) return;
        for (Servant s : ReignService.reign(server).servants) if (s.is(Senti.NAFUKANEC) && !s.halted && s.count > 0 && s.level.equals(ReignService.id(sp.level())) && sp.distanceToSqr(s.x, s.y, s.z) < 24 * 24) {
            if (--s.count == 0) {
                halt(server, s, "works");
                return;
            }
            s.grown = s.count * 8 / 10;
        }
    }

    /** V meste Rebráka s údelom sa nedá zaspať. */
    static boolean sleepless(ServerPlayer sp) {
        for (Servant s : ReignService.reign(sp.level().getServer()).servants) if (s.is(Senti.REBRAK) && s.purpose && !s.halted && s.level.equals(ReignService.id(sp.level())) && sp.distanceToSqr(s.x, s.y, s.z) < 96 * 96 && !EliteService.founder(sp)) return true;
        return false;
    }
}
