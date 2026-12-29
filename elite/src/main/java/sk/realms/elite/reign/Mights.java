package sk.realms.elite.reign;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.astral.Meeting;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.core.Flock;
import sk.realms.elite.core.Flock.Might;
import sk.realms.elite.core.Order;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Akuma;
import sk.realms.elite.core.Reign.Refusal;
import sk.realms.elite.core.Reign.Servant;
import sk.realms.elite.core.Senti;
import sk.realms.elite.world.EliteService;

/** Osem mocí Argosa, každá v základnej a hlbšej podobe, lusknutia, pávie koleso a hlava nad mestom (docs/elite/11). Rozhoduje server. */
public final class Mights {
    /** Pávie koleso: ako dlho svieti, ako ďaleko ho vidno a prestávka (sekundy, bloky). */
    private static final int WHEEL = 8, SIGHT = 24, WHEEL_REST = 60;
    /** Hlava nad mestom. */
    private static final int HEAD = 20, HEAD_REST = 10, HEAR = 128;
    private static final int VIOLET = 0x8A3FF0;
    private static int wheel, wheelReady, head, headReady;
    private static final Set<Integer> KNELT = new HashSet<>();
    /** Komu sa práve vyberá našepkaný cit. */
    private static @Nullable UUID whisper;

    private Mights() {
    }

    static void reset() {
        wheel = wheelReady = head = headReady = 0;
        KNELT.clear();
        whisper = null;
        told = null;
        Prowess.reset();
    }

    // ------------------------------------------------------------------ kláves moci

    /** Stlačenie klávesu moci podľa toho, kde Argos práve je. */
    static void press(ServerPlayer sp, boolean deep) {
        Refusal r;
        if (Meeting.host(sp)) r = deep ? Refusal.BUSY : Meeting.offer(sp);
        else r = switch (Possession.mode(sp)) {
            case Reign.STEER -> deep ? leave(sp) : Eyes.power(sp);
            case Reign.WATCH -> Eyes.possess(sp);
            case -1 -> use(sp, Might.of(Plumes.flock(sp.level().getServer()).selected), deep);
            default -> Refusal.BUSY;
        };
        Plumes.say(sp, r);
        Plumes.hud(sp);
    }

    private static Refusal leave(ServerPlayer sp) {
        Possession.back(sp.level().getServer());
        return Refusal.NONE;
    }

    public static Refusal use(ServerPlayer sp, Might m, boolean deep) {
        if (!EliteService.acting(sp)) return Refusal.NOT_FOUNDER;
        if (!EliteService.magic(sp)) return Refusal.MAGIC;
        if (Possession.away(sp) || Meeting.host(sp)) return Refusal.BUSY;
        MinecraftServer server = sp.level().getServer();
        Flock f = Plumes.flock(server);
        if (!f.ready(m, deep)) return Refusal.RESTING;
        Refusal r = switch (m) {
            case GENESIS -> deep ? vendetta(sp) : choose(sp, PlumeNetwork.CHOOSE);
            case HOLLOW -> deep ? relic(sp) : hollow(sp);
            case ARGUS -> deep ? Eyes.possess(sp) : Eyes.argus(sp, 1);
            case METAMORPHOSIS -> metamorphosis(sp, deep);
            case NOCTURNE -> deep ? whisper(sp) : nocturne(sp);
            case ECLIPSE -> deep ? requiem(sp) : eclipse(sp);
            case MOTHFALL -> deep ? curtain(sp) : mothfall(sp);
            case AKUMA -> Flight.launch(sp, deep);
        };
        if (r != Refusal.NONE) return r;
        // Čo ešte len vyberá na kolese, tomu čakanie začne až výberom.
        if (!(m == Might.GENESIS && !deep) && !(m == Might.NOCTURNE && deep)) f.spend(m, deep);
        f.used = true;
        sk.realms.elite.supreme.SupremeService.act(sp, sk.realms.elite.core.Term.NO_MIGHT);
        if (deep) f.deeper = true;
        ReignService.dirty(server);
        return r;
    }

    private static Refusal choose(ServerPlayer sp, int wheel) {
        PlumeNetwork.send(sp, new PlumeNetwork.Fx(wheel, 0, 0));
        return Refusal.NONE;
    }

    private static @Nullable LivingEntity aim(ServerPlayer sp, Might m) { return Possession.target(sp, m.reach); }

    private static void trail(ServerPlayer sp, LivingEntity to, Act what) {
        Arcana.fly(sp.level(), sp.position().add(0, 1.3, 0), to.position().add(0, to.getBbHeight() * 0.7, 0), what);
        Arcana.sound(sp.level(), to.position(), SoundEvents.BAT_TAKEOFF, 1, 1.5F);
    }

    // ------------------------------------------------------------------ páv

    /** Každé zastavené sentimonštrum vznikne znova pri ňom a ide najprv po tom, kto ho zastavil. */
    private static Refusal vendetta(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        int n = 0;
        for (Servant s : List.copyOf(ReignService.reign(server).servants)) {
            if (s.senti == 0 || !s.halted) continue;
            ReignService.remove(s, false);
            Vec3 at = sp.position().add(Vec3.directionFromRotation(0, sp.getYRot() + n * 40 - 40).scale(3));
            ReignService.at(s, sp.level(), at);
            s.down = 0;
            s.health = 100;
            Sentis.wake(server, s);
            FormEntity b = ReignService.embody(server, s);
            if (b != null && !sp.level().noCollision(b)) b.snapTo(sp.position());
            Arcana.burst(sp.level(), Act.PERO, at.x, at.y + 1, at.z, 9, 0.5);
            if (!s.foe.isEmpty()) ReignService.order(server, s, Reign.Order.ATTACK, s.foe, s.foeName);
            n++;
        }
        if (n == 0) return Refusal.EMPTY;
        Arcana.sound(sp.level(), sp.position(), SoundEvents.EVOKER_PREPARE_SUMMON, 1.4F, 0.8F);
        Plumes.say(sp, "vendetta.done", n);
        return Refusal.NONE;
    }

    /** Na koľko dní človek ostane prázdny a čo to urobí so zakladateľom; mení to príbeh Etely (docs/civilization/41). */
    public static java.util.function.ToIntFunction<ServerPlayer> hollowed = p -> 7;

    /** Vejárom vytiahne z človeka jeho najsilnejší cit. Človek ostane na týždeň prázdny a cit čaká na vec. */
    private static Refusal hollow(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        LivingEntity seen = aim(sp, Might.HOLLOW);
        if (seen == null) return Refusal.NO_TARGET;
        if (seen instanceof ServerPlayer) return Refusal.PLAYER;
        Servant s = ReignService.of(seen);
        if (Beasts.is(seen)) {
            // Aj tvor má svoj cit: príšera hnev, ochočený oddanosť, ostatné pokoj. Bez neho len stojí.
            Mob m = (Mob) seen;
            Emotion e = m instanceof net.minecraft.world.entity.monster.Enemy ? Emotion.ANGER : m instanceof net.minecraft.world.entity.TamableAnimal t && t.isTame() ? Emotion.LOYALTY : Beasts.of(m) == Beasts.Mood.FEAR ? Emotion.FEAR : Emotion.CONTENT;
            Beasts.feel(m, Beasts.Mood.STILL, 60);
            return pulled(sp, seen, e);
        }
        UUID who = s != null ? s.uuid() : Folk.of(seen);
        if (who == null || s != null && s.being) return Refusal.NO_TARGET;
        long day = Minds.day(server);
        Mind.Feeling f = Minds.of(server, who).strongest(day);
        // Kto nič silné necíti, príde aspoň o svoj pokoj; naprázdno moc nevyjde.
        Emotion e = f == null || f.at(day) < 5 ? Emotion.CONTENT : f.emotion;
        // Aj cit vnútený voči konkrétnemu človeku; nula bez cieľa by ho neprekryla.
        Minds.release(server, who, null);
        int days = hollowed.applyAsInt(sp);
        for (Emotion x : Emotion.values()) Minds.impose(server, who, x, 0, "", "", days);
        return pulled(sp, seen, e);
    }

    private static Refusal pulled(ServerPlayer sp, LivingEntity seen, Emotion e) {
        Plumes.flock(sp.level().getServer()).pulled = 1 + e.ordinal();
        Vec3 at = seen.position().add(0, seen.getBbHeight() * 0.7, 0);
        Arcana.fly(sp.level(), at, sp.getEyePosition().subtract(0, 0.4, 0), Act.PERO);
        Arcana.burst(sp.level(), Act.CREPINA_MODRA, at.x, at.y, at.z, 6, 0.2);
        Arcana.sound(sp.level(), at, SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, 0.6F);
        Plumes.say(sp, "pulled", Component.translatable(e.key()));
        return Refusal.NONE;
    }

    /** Vytiahnutý cit vloží do veci v ruke. */
    private static Refusal relic(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Flock f = Plumes.flock(server);
        if (f.pulled <= 0) return Refusal.EMPTY;
        ItemStack held = sp.getMainHandItem();
        // Palicu a vejár má v rukách vždy, vtedy si zoberie prvú vec z batoha.
        if (!Plumes.fits(held) || held.has(ReignContent.RELIC.get())) {
            held = ItemStack.EMPTY;
            for (int i = 0; i < 36 && held.isEmpty(); i++) if (Plumes.fits(sp.getInventory().getItem(i)) && !sp.getInventory().getItem(i).has(ReignContent.RELIC.get())) held = sp.getInventory().getItem(i);
        }
        if (held.isEmpty()) return Refusal.NO_ITEM;
        ItemStack one = held.split(1);
        one.set(ReignContent.RELIC.get(), f.pulled - 1);
        one.set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, 1);
        Plumes.say(sp, "relic.done", Component.translatable(Emotion.values()[f.pulled - 1].key()), one.getHoverName());
        ReignService.give(sp, one);
        f.pulled = 0;
        Arcana.sound(sp.level(), sp.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4F, 1.3F);
        return Refusal.NONE;
    }

    /** Podá relikviu človeku; {@code true} = vzal si ju a cíti jej cit namiesto svojich. */
    static boolean hand(ServerPlayer sp, Entity to, ItemStack relic) {
        Integer e = relic.get(ReignContent.RELIC.get());
        if (e != null && Beasts.is(to)) {
            Beasts.feel((Mob) to, Beasts.mood(Emotion.values()[Math.floorMod(e, Emotion.values().length)]), 180);
            relic.shrink(1);
            return true;
        }
        UUID who = e == null || to instanceof ServerPlayer || to instanceof FormEntity ? null : Folk.of(to);
        if (who == null) return false;
        take(sp.level().getServer(), who, e, to);
        relic.shrink(1);
        return true;
    }

    private static void take(MinecraftServer server, UUID who, int emotion, Entity body) {
        Minds.release(server, who, null);
        for (Emotion x : Emotion.values()) Minds.impose(server, who, x, x.ordinal() == emotion ? 95 : 0, "", "", 7);
        if (body.level() instanceof ServerLevel l) {
            Arcana.burst(l, Act.PERO, body.getX(), body.getY() + 1.4, body.getZ(), 5, 0.2);
            Arcana.sound(l, body.position(), SoundEvents.AMETHYST_CLUSTER_HIT, 1, 0.7F);
        }
    }

    /** Položenú relikviu si vezme človek, ktorý ide okolo; hráč ju cíti, kým ju nosí. */
    private static void relics(MinecraftServer server, ServerPlayer sp) {
        for (ItemEntity i : sp.level().getEntitiesOfClass(ItemEntity.class, sp.getBoundingBox().inflate(48), x -> x.getItem().has(ReignContent.RELIC.get()))) {
            for (LivingEntity e : sp.level().getEntitiesOfClass(LivingEntity.class, i.getBoundingBox().inflate(2), x -> !(x instanceof ServerPlayer) && !(x instanceof FormEntity) && (Folk.of(x) != null || Beasts.is(x)))) {
                if (Beasts.is(e)) Beasts.feel((Mob) e, Beasts.mood(Emotion.values()[Math.floorMod(i.getItem().get(ReignContent.RELIC.get()), Emotion.values().length)]), 180);
                else take(server, Folk.of(e), i.getItem().get(ReignContent.RELIC.get()), e);
                i.discard();
                break;
            }
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (EliteService.order(server).seats.contains(p.getUUID().toString())) continue;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                Integer e = p.getInventory().getItem(i).get(ReignContent.RELIC.get());
                if (e == null) continue;
                Emotion x = Emotion.values()[Math.floorMod(e, Emotion.values().length)];
                switch (x) {
                    case ANGER, REVENGE, INJUSTICE -> {
                        Arcana.effect(p, MobEffects.STRENGTH, 3, 0);
                        Arcana.effect(p, MobEffects.HUNGER, 3, 1);
                    }
                    case FEAR -> Arcana.effect(p, MobEffects.DARKNESS, 4, 0);
                    case SADNESS, FRUSTRATION -> Arcana.effect(p, MobEffects.SLOWNESS, 3, 0);
                    case ENVY, AMBITION -> Arcana.effect(p, MobEffects.HASTE, 3, 0);
                    default -> Arcana.effect(p, MobEffects.WEAKNESS, 3, 0);
                }
                p.sendOverlayMessage(Component.translatable("realms_elite.might.feels", Component.translatable(x.key())));
                break;
            }
        }
    }

    /** Čo vidí, tým je; keď nevidí nič, je zase sebou, alebo si vyberie z toho, čo už videl. Nameless pridá aj meno. */
    private static Refusal metamorphosis(ServerPlayer sp, boolean named) {
        MinecraftServer server = sp.level().getServer();
        LivingEntity seen = aim(sp, Might.METAMORPHOSIS);
        if (seen == null) {
            if (Shape.on(sp)) {
                Shape.shed(sp);
                return Refusal.NONE;
            }
            List<Flock.Sight> all = Plumes.flock(server).seen;
            if (named) for (Flock.Sight s : all) if (!s.person.isEmpty()) return Shape.become(sp, s, true);
            if (all.isEmpty() || named) return Refusal.NO_TARGET;
            PlumeNetwork.send(sp, new PlumeNetwork.Seen(all.stream().map(s -> s.type).toList(), all.stream().map(s -> s.name).toList()));
            return Refusal.NONE;
        }
        if (seen instanceof FormEntity f && f.servant() == 0) return Refusal.NO_TARGET;
        Flock.Sight s = Shape.look(sp, seen);
        if (s == null || named && s.person.isEmpty()) return Refusal.NO_TARGET;
        // Druhýkrát na to isté: vráti sa do svojej podoby.
        if (Shape.is(sp, s) && !named) {
            Shape.shed(sp);
            return Refusal.NONE;
        }
        return Shape.become(sp, s, named);
    }

    /** Vybrané na kolese videných. */
    static Refusal become(ServerPlayer sp, int i) {
        List<Flock.Sight> all = Plumes.flock(sp.level().getServer()).seen;
        if (!EliteService.magic(sp) || Possession.away(sp)) return Refusal.BUSY;
        return i < 0 || i >= all.size() ? Refusal.NO_TARGET : Shape.become(sp, all.get(i), false);
    }

    // ------------------------------------------------------------------ mora

    /** Mora zaspí v človeku. Nevie o nej on ani nikto iný. */
    private static Refusal nocturne(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        LivingEntity seen = aim(sp, Might.NOCTURNE);
        if (seen instanceof ServerPlayer) return Refusal.PLAYER;
        boolean beast = Beasts.is(seen);
        UUID who = seen == null || seen instanceof FormEntity ? null : beast ? seen.getUUID() : Folk.of(seen);
        Folk.Person p = who == null || beast ? null : Folk.find(server, who);
        if (p == null && !beast) return Refusal.NO_TARGET;
        if (p != null && !p.adult()) return Refusal.CHILD;
        String name = p == null ? Beasts.name(seen) : p.name();
        Flock f = Plumes.flock(server);
        if (f.sleeper(who.toString()) != null) return Refusal.TAKEN;
        if (!f.plant(who.toString(), name)) return Refusal.LIMIT;
        // Moru vidí letieť len on sám.
        Vec3 a = sp.getEyePosition().subtract(0, 0.4, 0), b = seen.getEyePosition().subtract(a);
        PlumeNetwork.send(sp, new PlumeNetwork.Glimpse(PlumeNetwork.Glimpse.FLY, a.x, a.y, a.z, (float) b.x, (float) b.y, (float) b.z, Act.MORA.ordinal(), 1));
        Plumes.say(sp, "asleep", Folk.name(name), f.sleepers.size());
        return Refusal.NONE;
    }

    /** Myšlienka, ktorú človek považuje za vlastnú. */
    private static Refusal whisper(ServerPlayer sp) {
        LivingEntity seen = aim(sp, Might.NOCTURNE);
        if (seen instanceof ServerPlayer) return Refusal.PLAYER;
        Servant s = seen == null ? null : ReignService.of(seen);
        UUID who = seen == null ? null : s != null ? s.being ? null : s.uuid() : Beasts.is(seen) ? seen.getUUID() : Folk.of(seen);
        if (who == null) return Refusal.NO_TARGET;
        whisper = who;
        return choose(sp, PlumeNetwork.WHISPER_WHEEL);
    }

    public static Refusal whisper(ServerPlayer sp, int emotion) {
        MinecraftServer server = sp.level().getServer();
        UUID who = whisper;
        whisper = null;
        Folk.Person p = who == null ? null : Folk.find(server, who);
        Mob m = p == null ? Beasts.find(server, who) : null;
        if (p == null && m == null || emotion < 0 || emotion >= Emotion.values().length || !EliteService.magic(sp)) return Refusal.NO_PERSON;
        Emotion e = Emotion.values()[emotion];
        // Bez pôvodcu: človek ani okolie nevie, odkiaľ sa ten cit vzal.
        if (m != null) Beasts.feel(m, Beasts.mood(e), 180);
        else Minds.impose(server, who, e, 90, "", "", 7);
        Flock f = Plumes.flock(server);
        f.spend(Might.NOCTURNE, true);
        ReignService.dirty(server);
        Plumes.say(sp, "whispered", Folk.name(m != null ? Beasts.name(m) : p.name()), Component.translatable(e.key()));
        return Refusal.NONE;
    }

    private static Refusal eclipse(ServerPlayer sp) {
        LivingEntity seen = aim(sp, Might.ECLIPSE);
        if (seen == null || !dim(sp, seen)) return Refusal.NO_TARGET;
        trail(sp, seen, Act.MORA_BIELA);
        return Refusal.NONE;
    }

    /** Biely kŕdeľ zhasne moc všetkých okolo. */
    private static Refusal requiem(ServerPlayer sp) {
        int n = 0;
        for (LivingEntity e : sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(Might.ECLIPSE.reach), x -> x != sp && x.isAlive() && !x.isSpectator())) if (dim(sp, e)) n++;
        if (n == 0) return Refusal.NO_TARGET;
        for (int r = 5; r <= 14; r += 9) Arcana.ring(sp.level(), sp.position().add(0, r * 0.1, 0), Act.MORA_BIELA, r);
        Arcana.sound(sp.level(), sp.position(), SoundEvents.BAT_TAKEOFF, 2, 0.6F);
        Arcana.sound(sp.level(), sp.position(), SoundEvents.BEACON_DEACTIVATE, 1.4F, 1.4F);
        Plumes.say(sp, "requiem.done", n);
        return Refusal.NONE;
    }

    /** Zhasne moc: členovi Elity do ďalšej premeny, cudzie puto človeka pustí, hráč, tvor aj obyčajný človek na chvíľu zoslabnú. */
    private static boolean dim(ServerPlayer sp, LivingEntity e) {
        MinecraftServer server = sp.level().getServer();
        if (e instanceof FormEntity || Possession.husk(e) || e instanceof sk.realms.elite.world.InsectEntity) return false;
        if (e instanceof ServerPlayer p) {
            if (p.isCreative() && EliteService.order(server).seats.indexOf(p.getUUID().toString()) < 0) return false;
            if (EliteService.order(server).seats.indexOf(p.getUUID().toString()) > 0) {
                Plumes.mute(p);
                p.sendSystemMessage(Component.translatable("realms_elite.might.muted").withStyle(ChatFormatting.LIGHT_PURPLE));
            } else {
                p.removeAllEffects();
                Arcana.effect(p, MobEffects.WEAKNESS, 30, 2);
            }
        } else {
            UUID who = Folk.of(e);
            Mind.Grip g = who == null ? null : Minds.of(server, who).grip;
            if (g != null) {
                if (g.master.equals(sp.getUUID().toString()) || !Minds.unbind(server, who)) return false;
            } else {
                if (!(e instanceof Mob m)) return false;
                m.setTarget(null);
                m.removeAllEffects();
                Arcana.still(m, 20);
                Arcana.effect(m, MobEffects.WEAKNESS, 20, 4);
            }
        }
        Arcana.burst(sp.level(), Act.MORA_BIELA, e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(), 4, 0.4);
        return true;
    }

    /** Všetky spiace mory sa prebudia naraz. */
    static Refusal mothfall(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Flock f = Plumes.flock(server);
        if (f.sleepers.isEmpty()) {
            // Keď v nikom nespí, vletí kŕdeľ do všetkých tvorov okolo a tie sa pobijú.
            int wild = Beasts.feel(Beasts.near(sp.level(), sp.position(), 28), Beasts.Mood.RAGE, 40);
            if (wild == 0) return Refusal.NO_SLEEPERS;
            Arcana.ring(sp.level(), sp.position(), Act.MORA, 28);
            snapSound(sp);
            Plumes.say(sp, "mothfall.wild", wild);
            return Refusal.NONE;
        }
        Reign r = ReignService.reign(server);
        int n = 0;
        for (Flock.Sleeper z : List.copyOf(f.sleepers)) {
            UUID who = UUID.fromString(z.person);
            Folk.Person p = Folk.find(server, who);
            if (p == null) {
                Mob m = Beasts.find(server, who);
                if (m != null && r.akumas() < Akuma.LIMIT && ReignService.infest(sp, m, false, true) == Refusal.NONE) n++;
                else if (m != null) {
                    Beasts.feel(m, Beasts.Mood.RAGE, 60);
                    n++;
                }
                f.sleepers.remove(z);
                continue;
            }
            // Kto sa už nezmestí medzi troch, v tom mora spí ďalej.
            Akuma w = r.akumas() >= Akuma.LIMIT ? null : Plumes.born(server, who);
            if (w == null) break;
            if (!Minds.bind(server, who, sp.getUUID().toString(), w.tag(), 0)) continue;
            ReignService.akuma(sp, p, w, Order.piece(Order.MOTH, 0), 0, false);
            f.sleepers.remove(z);
            n++;
        }
        if (n == 0) return r.akumas() >= Akuma.LIMIT ? Refusal.THREE : Refusal.TAKEN;
        snapSound(sp);
        Plumes.say(sp, "mothfall.done", n);
        return Refusal.NONE;
    }

    /** Všetci premenení naraz zaspia, nič si nepamätajú a mora v nich čaká ďalej. */
    static Refusal curtain(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Flock f = Plumes.flock(server);
        int n = 0;
        for (Servant s : List.copyOf(ReignService.reign(server).servants)) {
            if (s.being) continue;
            ReignService.end(server, s, Map.of(0, ReignService.ERASE));
            f.plant(s.person, s.name);
            n++;
        }
        if (n == 0) {
            n = Beasts.feel(Beasts.near(sp.level(), sp.position(), 32), Beasts.Mood.STILL, 15);
            if (n == 0) return Refusal.EMPTY;
            Arcana.ring(sp.level(), sp.position(), Act.MORA_BIELA, 32);
            snapSound(sp);
            Plumes.say(sp, "curtain.wild", n);
            return Refusal.NONE;
        }
        snapSound(sp);
        Plumes.say(sp, "curtain.done", n);
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ lusknutia

    public static final int SNAP = 0, SNAP_HOLD = 1, MERCY = 2;

    private static void snapSound(ServerPlayer sp) {
        Arcana.sound(sp.level(), sp.position(), SoundEvents.DISPENSER_LAUNCH, 1, 1.9F);
        Arcana.sound(sp.level(), sp.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, 0.5F);
    }

    /** Čo spraví lusknutie; podľa toho istého rozhodnutia sa aj píše na obrazovku, takže nápis nikdy neklame. */
    enum Snap { LEAVE, HEAD, FINISH, TAKE, TAKE_ALL, ORDER, KILL, WAKE, RAGE, POWERLESS, NOTHING }

    record Plan(Snap act, @Nullable Servant by, @Nullable LivingEntity on) {
    }

    private static @Nullable Servant looked(ServerPlayer sp) { return Possession.mode(sp) >= Reign.WATCH ? Eyes.servant(sp) : Possession.target(sp, 64) instanceof FormEntity f ? ReignService.of(f) : null; }

    static Plan plan(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        if (Abyss.inside(sp.level()) && EliteService.founder(sp)) return new Plan(Snap.LEAVE, null, null);
        boolean away = Possession.away(sp);
        LivingEntity seen = away ? null : Possession.target(sp, 64);
        Servant s = looked(sp);
        if (seen instanceof FormEntity) seen = null;
        if (s != null) return s.ruled() ? order(s, null) : new Plan(Snap.POWERLESS, s, null);
        // Pohľad do neba je vždy tvár, nech má pri sebe čokoľvek.
        if (seen == null && !away && sp.getXRot() < -50 && sp.level().canSeeSky(sp.blockPosition().above())) return new Plan(Snap.HEAD, null, null);
        Servant held = Sentis.linked(server, sp.getMainHandItem());
        if (held != null) return order(held, seen);
        Servant hunter = Sentis.hunting(server), moon = Sentis.moon(server, sp);
        if (hunter != null) return new Plan(Snap.FINISH, hunter, null);
        if (moon != null) return order(moon, seen);
        if (seen != null) {
            Servant ripper = ReignService.reign(server).of(Senti.RIPPER);
            if (ripper != null && !ripper.halted && (seen instanceof ServerPlayer || Folk.of(seen) != null || Beasts.is(seen))) return order(ripper, seen);
        }
        if (away) return new Plan(Snap.NOTHING, null, null);
        // Kto má pri sebe amoka, ktorý ide po obeti, tomu lusknutie patrí jemu; bez ukázaného cieľa si vyberie najbližšieho.
        for (Servant x : ReignService.reign(server).servants) if (x.senti > 0 && x.ruled() && !x.halted && x.kind().aims() && (seen != null || !x.is(Senti.RIPPER)) && ReignService.body(x) instanceof FormEntity b && b.level() == sp.level() && b.distanceToSqr(sp) < 64 * 64) return order(x, seen);
        if (!Plumes.flock(server).sleepers.isEmpty()) return new Plan(Snap.WAKE, null, null);
        return new Plan(Beasts.near(sp.level(), sp.position(), 28).isEmpty() ? Snap.NOTHING : Snap.RAGE, null, null);
    }

    private static Plan order(Servant s, @Nullable LivingEntity on) { return new Plan(s.is(Senti.RED_MOON) ? on == null ? Snap.TAKE_ALL : Snap.TAKE : s.is(Senti.RIPPER) && on != null ? Snap.KILL : Snap.ORDER, s, on); }

    // ------------------------------------------------------------------ zánik

    /** Koho by zánik zrušil: vlastného služobníka, tvora, dospelého človeka (s mesiacom aj spomienku naň) alebo všetkých, ktorých mesiac drží. */
    private static Plan end(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        if (Possession.away(sp) || Abyss.inside(sp.level())) return new Plan(Snap.NOTHING, null, null);
        LivingEntity seen = Possession.target(sp, 64);
        Servant s = looked(sp), moon = ReignService.reign(server).of(Senti.RED_MOON);
        if (moon != null && moon.halted) moon = null;
        if (s != null) return new Plan(Snap.LEAVE, s, seen);
        if (Beasts.is(seen) || seen != null && !(seen instanceof ServerPlayer) && Folk.of(seen) != null && (moon != null || !(seen instanceof sk.realms.economy.people.Person x) || x.age() >= sk.realms.economy.people.Life.ADULT)) return new Plan(Snap.KILL, moon, seen);
        if (seen == null && moon != null && moon.holds() > 0) return new Plan(Snap.TAKE_ALL, moon, null);
        return new Plan(Snap.NOTHING, null, seen);
    }

    /** Kláves zániku: hneď, bez čakania a bez výberu. */
    static void doom(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Plan p = end(sp);
        Refusal r = !EliteService.acting(sp) ? Refusal.NOT_FOUNDER : !EliteService.magic(sp) ? Refusal.MAGIC : Refusal.NONE;
        if (r == Refusal.NONE) switch (p.act) {
            case LEAVE -> {
                FormEntity b = ReignService.body(p.by);
                if (b != null) Beasts.vanish(b, sp);
                ReignService.end(server, p.by, Map.of());
            }
            case KILL -> {
                UUID who = Folk.of(p.on);
                if (who == null) Beasts.wipe(p.on, p.by == null ? null : ReignService.body(p.by));
                else if (p.by == null) {
                    Beasts.vanish(p.on, sp);
                    r = sk.realms.economy.mind.Minds.end(server, who, sk.realms.economy.mind.MindEvent.Kind.KILLED) ? Refusal.NONE : Refusal.REFUSED;
                } else {
                    Amok.Here c = Amok.Here.of(server, p.by);
                    r = c != null && c.end(who, sk.realms.economy.mind.MindEvent.Kind.ERASED) ? Refusal.NONE : Refusal.REFUSED;
                }
            }
            case TAKE_ALL -> r = Sentis.reckoning(server, p.by);
            default -> r = p.on == null ? Refusal.EMPTY : Refusal.NO_POWER;
        }
        if (r == Refusal.NONE) {
            PlumeNetwork.around(sp, new PlumeNetwork.Fx(PlumeNetwork.SNAP_FX, sp.getId(), 0));
            snapSound(sp);
            Plumes.flock(server).doomed = true;
            ReignService.dirty(server);
        }
        Plumes.say(sp, r);
        hints(sp);
    }

    /** Vojde do toho, na koho sa díva, alebo do mesiaca, ktorý visí pri ňom. */
    static void enter(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Servant s = looked(sp);
        if (s == null || !s.is(Senti.RED_MOON) && !s.is(Senti.DEVOURER)) s = Sentis.moon(server, sp);
        Amok.Here c = s == null || !EliteService.acting(sp) || Possession.away(sp) ? null : Amok.Here.of(server, s);
        if (c == null || s.halted || !Abyss.enter(c, sp, true)) Plumes.say(sp, Refusal.EMPTY);
    }

    private static PlumeNetwork.@Nullable Hints told;

    /** Čo práve robia klávesy, sa počíta na serveri, lebo len on vie, čo sa naozaj stane. */
    private static void hints(ServerPlayer sp) {
        PlumeNetwork.Hints h = new PlumeNetwork.Hints("", "", "", "", "", Prowess.blows(), Prowess.fast(), 0, "");
        if (EliteService.magic(sp) && !Meeting.host(sp) && Possession.mode(sp) != Reign.FLY) {
            Plan a = plan(sp), z = end(sp);
            h = new PlumeNetwork.Hints(a.act == Snap.NOTHING || a.act == Snap.POWERLESS ? "" : a.act.name().toLowerCase(java.util.Locale.ROOT), kind(a.by), a.on == null ? "" : label(a.on), z.act == Snap.NOTHING ? "" : z.act.name().toLowerCase(java.util.Locale.ROOT), z.act == Snap.LEAVE ? kind(z.by) : z.on == null ? "" : label(z.on), Prowess.blows(), Prowess.fast(), Abyss.inside(sp.level()) || holding(sp) == null ? 0 : holding(sp).holds(), a.act == Snap.ORDER && a.by.is(Senti.BEHEMOTH) ? a.by.count > 0 ? "calm" : "grow" : "");
        }
        if (h.equals(told) && sp.level().getServer().getTickCount() % 200 != 0) return;
        told = h;
        PlumeNetwork.send(sp, h);
    }

    private static String kind(@Nullable Servant s) { return s == null ? "" : s.ruled() ? "#" + s.kind().tag() : s.name; }

    private static String label(LivingEntity e) { return Beasts.is(e) ? Beasts.name(e) : e.getDisplayName().getString(); }

    // ------------------------------------------------------------------ priame klávesy

    /** Moc rovno klávesom, bez kolesa: číslo 0 až 7, od osmičky vyššie jej hlbšia podoba. */
    static void direct(ServerPlayer sp, int number) {
        if (number < 0 || number >= 2 * Might.values().length) return;
        Might m = Might.of(number % Might.values().length);
        Plumes.select(sp, m.ordinal());
        Refusal r = use(sp, m, number >= Might.values().length);
        if (r == Refusal.NONE) Plumes.flock(sp.level().getServer()).direct = true;
        Plumes.say(sp, r);
        Plumes.hud(sp);
    }

    /** Vojde do tela tvora: stojí tam, kde stál on, vyzerá ako on, a keď podobu zloží, tvor je zase vo svete. */
    static Refusal wear(ServerPlayer sp, Mob m) {
        if (m.is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)) return Refusal.NO_TARGET;
        Flock.Sight s = Shape.look(sp, m);
        if (s == null) return Refusal.NO_TARGET;
        if (Shape.on(sp)) Shape.shed(sp);
        Vec3 at = m.position();
        String saved = Beasts.save(m);
        Refusal r = Shape.become(sp, s, false);
        if (r != Refusal.NONE) return r;
        Plumes.flock(sp.level().getServer()).worn = saved;
        sp.teleportTo(sp.level(), at.x, at.y, at.z, java.util.Set.of(), m.getYRot(), m.getXRot(), false);
        m.discard();
        return Refusal.NONE;
    }

    static void snap(ServerPlayer sp, int kind) {
        MinecraftServer server = sp.level().getServer();
        if (!EliteService.magic(sp)) {
            Plumes.say(sp, Refusal.MAGIC);
            return;
        }
        if (Meeting.host(sp) || Possession.mode(sp) == Reign.FLY) return;
        PlumeNetwork.around(sp, new PlumeNetwork.Fx(PlumeNetwork.SNAP_FX, sp.getId(), 0));
        Servant looked = looked(sp);
        Plan p = plan(sp);
        Refusal r;
        if (kind == MERCY) r = Abyss.leave(sp) ? Refusal.NONE : mercy(sp, looked);
        else if (p.act == Snap.LEAVE) r = Abyss.leave(sp) ? Refusal.NONE : Refusal.EMPTY;
        else if (kind == SNAP_HOLD) r = p.by != null && p.by.ruled() ? Sentis.reckoning(server, p.by) : p.act == Snap.POWERLESS ? Refusal.NO_TARGET : curtain(sp);
        else r = switch (p.act) {
            case HEAD -> head(sp);
            case FINISH -> Sentis.finish(server, p.by);
            case TAKE, TAKE_ALL, ORDER, KILL -> decree(sp, p.by, p.on);
            case POWERLESS -> Refusal.NO_TARGET;
            default -> mothfall(sp);
        };
        if (r == Refusal.NONE) {
            snapSound(sp);
            Plumes.flock(server).snapped = true;
            ReignService.dirty(server);
        }
        Plumes.say(sp, r);
    }

    private static Refusal decree(ServerPlayer sp, Servant s, @Nullable LivingEntity seen) {
        FormEntity b = ReignService.body(s);
        // Bez ukázaného cieľa ide moc po tom, kto je k nemu najbližšie, ak to nie je nikto z Elity.
        LivingEntity at = seen != null || b == null || !s.kind().aims() || Amok.of(s).alone() ? seen : b.level().getEntitiesOfClass(LivingEntity.class, b.getBoundingBox().inflate(24), x -> x != sp && x.isAlive() && !x.isSpectator() && !Arcana.protectedFrom(sp.level().getServer(), x)
                && !(x instanceof sk.realms.elite.world.InsectEntity) && (x instanceof ServerPlayer || Folk.of(x) != null || x instanceof Mob)).stream().min(java.util.Comparator.comparingInt((LivingEntity x) -> x instanceof ServerPlayer || Folk.of(x) != null ? 0 : 1).thenComparingDouble(b::distanceToSqr)).orElse(null);
        Refusal r = Sentis.decree(sp.level().getServer(), s, at);
        if (r == Refusal.NONE) Plumes.say(sp, "decree", ReignService.name(s));
        return r;
    }

    /** Kto má niekoho vo svojom svete a lusknutie v zakrádaní ich pustí: na koho sa díva, koho predmet drží, alebo mesiac nad ním. */
    private static @Nullable Servant holding(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Servant s = looked(sp);
        if (s == null) s = Sentis.linked(server, sp.getMainHandItem());
        if (s == null) s = Sentis.moon(server, sp);
        return s != null && !s.halted && (s.is(Senti.RED_MOON) || s.is(Senti.DEVOURER)) && s.holds() > 0 ? s : null;
    }

    /** Všetko odvolá: služobníka, na ktorého sa díva, prepustí; inak každému zruší rozkaz a údel. */
    private static Refusal mercy(ServerPlayer sp, @Nullable Servant s) {
        MinecraftServer server = sp.level().getServer();
        Servant full = holding(sp);
        Amok.Here c = full == null ? null : Amok.Here.of(server, full);
        if (c != null) {
            // Najprv pustí, koho drží; amok sám zmizne až pri ďalšej milosti.
            int out = full.holds();
            for (Reign.Note x : List.copyOf(full.notes)) if (x.held) c.free(x);
            c.swing();
            Plumes.say(sp, "freed", out);
            return Refusal.NONE;
        }
        if (s != null) {
            Component name = ReignService.name(s);
            ReignService.end(server, s, Map.of());
            Plumes.say(sp, "mercy", name);
            return Refusal.NONE;
        }
        int n = 0;
        for (Servant x : ReignService.reign(server).servants) {
            if (x.driven) continue;
            x.purpose = false;
            AmoksWild.Ripper.recall(x);
            x.order = Reign.Order.FOLLOW.ordinal();
            x.target = x.targetName = "";
            FormEntity b = ReignService.body(x);
            if (b != null) {
                b.setTarget(null);
                b.getNavigation().stop();
            }
            n++;
        }
        if (n == 0) return Refusal.EMPTY;
        Plumes.say(sp, "mercy.all", n);
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ autorita

    public static boolean wheel(MinecraftServer server) { return wheel > server.getTickCount(); }

    /** Roztvorí pávie koleso. Kto ho uvidí, pokľakne; netýka sa hráčov ani Elity. */
    public static Refusal authority(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        if (!EliteService.acting(sp)) return Refusal.NOT_FOUNDER;
        if (!EliteService.magic(sp)) return Refusal.MAGIC;
        if (Possession.away(sp) || Shape.on(sp)) return Refusal.BUSY;
        int now = server.getTickCount();
        if (now < wheelReady) return Refusal.RESTING;
        wheel = now + WHEEL * 20;
        wheelReady = now + (WHEEL + WHEEL_REST) * 20;
        KNELT.clear();
        PlumeNetwork.around(sp, new PlumeNetwork.Fx(PlumeNetwork.WHEEL, sp.getId(), WHEEL * 20));
        Arcana.sound(sp.level(), sp.position(), SoundEvents.ENDER_DRAGON_FLAP, 1.6F, 0.6F);
        Arcana.sound(sp.level(), sp.position(), SoundEvents.BELL_RESONATE, 1.4F, 0.7F);
        Plumes.flock(server).wheeled = true;
        ReignService.dirty(server);
        return Refusal.NONE;
    }

    private static void kneel(MinecraftServer server, ServerPlayer sp) {
        int left = wheel - server.getTickCount();
        for (LivingEntity e : sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(SIGHT, 10, SIGHT), x -> x != sp && x.isAlive() && !(x instanceof ServerPlayer) && !(x instanceof FormEntity) && !Possession.husk(x))) {
            if (e.distanceToSqr(sp) > SIGHT * SIGHT || !e.hasLineOfSight(sp)) continue;
            if (e instanceof Mob m && m.getTarget() == sp) m.setTarget(null);
            UUID who = Folk.of(e);
            boolean beast = Beasts.is(e);
            if (who == null && !beast) continue;
            if (e instanceof Mob m) m.getNavigation().stop();
            Vec3 to = sp.position().subtract(e.position());
            float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
            e.setYRot(yaw);
            e.setYBodyRot(yaw);
            e.setYHeadRot(yaw);
            Arcana.still(e, 1);
            if (!KNELT.add(e.getId())) continue;
            if (beast) {
                // Zviera, ktoré ho uvidelo, mu minútu slúži.
                Beasts.feel((Mob) e, Beasts.Mood.LOYAL, 60 + WHEEL);
                continue;
            }
            Minds.impose(server, who, Emotion.LOYALTY, 90, sp.getUUID().toString(), "#realms_elite.meeting.voice", 2);
            PlumeNetwork.near(e, new PlumeNetwork.Fx(PlumeNetwork.KNEEL, e.getId(), left));
        }
    }

    // ------------------------------------------------------------------ hlava nad mestom

    /** Mestu sa ukáže obrovská hlava z môr. Vidia ju všetci a jeho slová počuje celé mesto. */
    private static Refusal head(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        int now = server.getTickCount();
        if (now < headReady) return Refusal.RESTING;
        head = now + HEAD * 20;
        headReady = now + HEAD_REST * 20;
        Vec3 look = Vec3.directionFromRotation(0, sp.getYRot()), at = sp.position().add(look.scale(62)).add(0, 36, 0);
        // Dívať sa musí na mesto, teda späť k nemu.
        PlumeNetwork.Head h = new PlumeNetwork.Head(at.x, at.y, at.z, sp.getYRot() + 180, HEAD * 20);
        for (ServerPlayer p : sp.level().players()) if (p.distanceToSqr(sp) < 256 * 256) PlumeNetwork.send(p, h);
        for (Folk.Person p : Folk.all(server).values()) {
            Folk.Where w = Folk.where(server, p.id());
            if (w != null && w.level() == sp.level().dimension() && w.pos().distToCenterSqr(sp.position()) < HEAR * HEAR) Minds.impose(server, p.id(), Emotion.FEAR, 60, "", "#realms_elite.meeting.voice", 2);
        }
        Beasts.feel(Beasts.near(sp.level(), sp.position(), 64), Beasts.Mood.FEAR, HEAD);
        Arcana.sound(sp.level(), sp.position(), SoundEvents.WITHER_SPAWN, 3, 0.5F);
        Plumes.say(sp, "head");
        return Refusal.NONE;
    }

    /** Ako keby to napísal do rozhovoru (snímky). */
    public static boolean speak(ServerPlayer sp, String text) { return said(sp, text); }

    /** Čo povie, kým je hlava nad mestom, počuje celé mesto. */
    static boolean said(ServerPlayer sp, String text) {
        MinecraftServer server = sp.level().getServer();
        if (head < server.getTickCount() || !EliteService.acting(sp) || Possession.away(sp)) return false;
        Component line = Component.literal(text).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
        for (ServerPlayer p : sp.level().players()) if (p.distanceToSqr(sp) < 256 * 256) {
            p.sendSystemMessage(line);
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(line));
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(Component.empty()));
            PlumeNetwork.send(p, new PlumeNetwork.Fx(PlumeNetwork.TALK, 0, Math.clamp(text.length() * 2L, 20, 160)));
        }
        return true;
    }

    // ------------------------------------------------------------------ chod

    static void tick(MinecraftServer server) {
        ServerPlayer sp = ReignService.founder(server);
        if (sp == null) return;
        Flight.tick(sp);
        Prowess.tick(sp);
        int now = server.getTickCount();
        if (now % 10 == 0 && wheel > now) {
            if (EliteService.magic(sp) && !Possession.away(sp)) kneel(server, sp);
            else wheel = 0;
        }
        if (now % 4 == 0) hints(sp);
        if (now % 20 != 0) return;
        Shape.second(sp);
        relics(server, sp);
        // Mory v palici sa rodia samy, jedna za pol minúty.
        if (now % 600 == 0 && EliteService.magic(sp) && EliteService.member(sp).cane.size() < Order.CANE && EliteService.order(server).store(sp.getUUID(), Order.piece(Order.MOTH, 0)) == Order.Refusal.NONE) EliteService.dirty(server);
    }
}
