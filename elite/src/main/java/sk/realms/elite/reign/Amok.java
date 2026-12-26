package sk.realms.elite.reign;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.MindEvent;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.core.Reign.Note;
import sk.realms.elite.core.Reign.Refusal;
import sk.realms.elite.core.Reign.Servant;
import sk.realms.elite.core.Akuma;
import sk.realms.elite.core.Senti;
import sk.realms.elite.world.EliteService;
import sk.realms.elite.world.Influence;

/**
 * Jeden druh amoka alebo akumu: čo spraví na rozkaz, čo robí každý deň s údelom a čo ho zastaví (docs/elite/12-amoky.md a
 * 13-akumovia.md). Amoka slabina len zastaví, akumu ukončí a hostiteľ je voľný. Pravidlo samo nič neukladá, všetko je v zázname {@link Servant}. Spoločné veci (vznik, rozkazy, zastavenie) robí {@link Sentis}.
 */
abstract class Amok {
    /** Skutočného hráča nikdy neznehybnia dlhšie než toľko sekúnd. */
    static final int PLAYER = 8;
    /** Koľko ľudí naraz môže jeden amok držať mimo sveta. */
    static final int HELD = 48;
    private static final Map<Senti, Amok> ALL = new EnumMap<>(Senti.class);
    private static final Map<Akuma, Amok> DEMONS = new EnumMap<>(Akuma.class);

    static {
        ALL.put(Senti.RED_MOON, new AmoksAbyss.RedMoon());
        ALL.put(Senti.DEVOURER, new AmoksAbyss.Devourer());
        ALL.put(Senti.SENTIDOUBLE, new AmoksMind.Sentidouble());
        ALL.put(Senti.MUSE, new AmoksMind.Muse());
        ALL.put(Senti.IDOL, new AmoksMind.Idol());
        ALL.put(Senti.SAINT, new AmoksMind.Saint());
        ALL.put(Senti.WIDOW, new AmoksMind.Widow());
        ALL.put(Senti.THEATRE, new AmoksMind.Theatre());
        ALL.put(Senti.MIDAS, new AmoksTown.Midas());
        ALL.put(Senti.LODGER, new AmoksTown.Lodger());
        ALL.put(Senti.BUTLER, new AmoksTown.Butler());
        ALL.put(Senti.DOCTOR, new AmoksTown.Doctor());
        ALL.put(Senti.DOOMSDAY, new AmoksTown.Doomsday());
        ALL.put(Senti.DARE, new AmoksTown.Dare());
        ALL.put(Senti.SLAYER, new AmoksWild.Slayer());
        ALL.put(Senti.BEHEMOTH, new AmoksWild.Behemoth());
        ALL.put(Senti.RIPPER, new AmoksWild.Ripper());
        DEMONS.put(Akuma.MONTECRISTO, new AkumasHero.MonteCristo());
        DEMONS.put(Akuma.STRINGS, new AkumasHero.Strings());
        DEMONS.put(Akuma.FROSTBITE, new AkumasHero.Frostbite());
        DEMONS.put(Akuma.GORGON, new AkumasHero.Gorgon());
        DEMONS.put(Akuma.STITCHED, new AkumasHero.Stitched());
        DEMONS.put(Akuma.HYDE, new AkumasHero.Hyde());
        DEMONS.put(Akuma.VERBATIM, new AkumasHero.Verbatim());
        DEMONS.put(Akuma.UNDERTOW, new AkumasHero.Undertow());
        DEMONS.put(Akuma.PLUSONE, new AkumasHero.PlusOne());
        DEMONS.put(Akuma.FREEFALL, new AkumasHero.Freefall());
        DEMONS.put(Akuma.SISYPHUS, new AkumasHero.Sisyphus());
        DEMONS.put(Akuma.GOVERNESS, new AkumasTown.Governess());
        DEMONS.put(Akuma.BRIDE, new AkumasTown.Bride());
        DEMONS.put(Akuma.MARTYR, new AkumasTown.Martyr());
        DEMONS.put(Akuma.MAJORITY, new AkumasTown.Majority());
        DEMONS.put(Akuma.OVERTIME, new AkumasTown.Overtime());
        DEMONS.put(Akuma.REMATCH, new AkumasTown.Rematch());
        DEMONS.put(Akuma.FORECAST, new AkumasTown.Forecast());
        DEMONS.put(Akuma.POSTSCRIPT, new AkumasTown.Postscript());
        DEMONS.put(Akuma.BLACKOUT, new AkumasTown.Blackout());
        DEMONS.put(Akuma.BLUEPRINT, new AkumasTown.Blueprint());
        DEMONS.put(Akuma.ELDER, new AkumasBeasts.Elder());
        DEMONS.put(Akuma.BASTION, new AkumasBeasts.Bastion());
        DEMONS.put(Akuma.CERBERUS, new AkumasBeasts.Cerberus());
        DEMONS.put(Akuma.INSOMNIA, new AkumasBeasts.Insomnia());
        DEMONS.put(Akuma.ECHO, new AkumasBeasts.Parrot());
        DEMONS.put(Akuma.HEIST, new AkumasBeasts.Heist());
        DEMONS.put(Akuma.PAV, new AkumasBeasts.Peacock());
    }

    static Amok of(Servant s) { return s.senti > 0 ? ALL.get(s.monster()) : DEMONS.get(s.demon()); }

    /** Na koho ide: skutočný hráč, človek z adresára (telo mať nemusí) alebo tvor. */
    record Aimed(@Nullable ServerPlayer player, @Nullable UUID who, @Nullable LivingEntity body) {
        static final Aimed NOBODY = new Aimed(null, null, null);

        boolean nobody() { return player == null && who == null && body == null; }
    }

    // ------------------------------------------------------------------ pravidlo

    /** Jeho moc na rozkaz alebo lusknutie. */
    abstract Refusal use(Here c, Aimed a);

    /** Jeden deň s údelom; funguje aj ďaleko od hráčov, na záznamy ľudí. */
    void fate(Here c) {
    }

    /** Podržané lusknutie: naraz to, čo by s údelom robil celý deň. */
    Refusal reckon(Here c) {
        fate(c);
        return Refusal.NONE;
    }

    /** Prešiel deň, či má údel, alebo nie. */
    void day(Here c) {
    }

    /** Raz za sekundu, telo mať nemusí. */
    void second(Here c) {
    }

    /** Každý tik, kým má telo. */
    void tick(Here c) {
    }

    /** Klik cudzieho hráča na telo; {@code true} = amok sa tým zaoberal. */
    boolean touch(Here c, ServerPlayer sp, ItemStack held) { return false; }

    /** Cudzí hráč vedľa neho niečo povedal nahlas. */
    void heard(Here c, ServerPlayer sp, String text) {
    }

    /** Cudzí hráč pri ňom niečo postavil. */
    void placed(Here c, ServerPlayer sp, BlockPos at) {
    }

    /** Trafila ho strela. */
    void shot(Here c, @Nullable LivingEntity by) {
    }

    /** Táto rana mu neublíži. */
    boolean immune(Here c, @Nullable LivingEntity by) { return false; }

    /** Podoba, v ktorej pri ňom stoja ľudia, ktorých drží ({@link Echo}); −1 = nevidno ich. */
    int tone() { return -1; }

    /** Dostal ranu. */
    void hurt(Here c, @Nullable LivingEntity by) {
    }

    /** Padol v boji; {@code true} = vybavil si to sám. */
    boolean beaten(Here c, @Nullable LivingEntity by) { return false; }

    /** Zaniká alebo ho niečo zastavilo; ľudí, ktorých drží, prepustí {@link Sentis#release}. */
    void release(Here c) {
    }

    /** Chodí a hýbe sa po svojom, rozkazy chôdze naň práve neplatia. */
    boolean moves(Servant s) { return s.kind().rooted(); }

    /** Rozkaz ukázaný na miesto bez cieľa vie použiť. */
    boolean spots() { return false; }
    /** Smie dostať rozkaz bez cieľa, hoci inak naň niekoho treba: potom si vyberie sám. */
    boolean alone() { return false; }

    /** Koľko sekúnd oddychuje po použití moci. */
    int rest() { return 12; }

    // ------------------------------------------------------------------ kde práve je

    /** Amok, jeho telo a miesto, na ktorom práve koná. */
    static final class Here {
        final MinecraftServer server;
        final Servant s;
        final @Nullable FormEntity body;
        final ServerLevel level;
        final Vec3 at;

        Here(MinecraftServer server, Servant s, @Nullable FormEntity body, ServerLevel level) {
            this.server = server;
            this.s = s;
            this.body = body;
            this.level = level;
            at = body != null ? body.position() : new Vec3(s.x, s.y, s.z);
        }

        static @Nullable Here of(MinecraftServer server, Servant s) {
            FormEntity b = ReignService.body(s);
            ServerLevel level = b != null ? (ServerLevel) b.level() : ReignService.level(server, s.level);
            return level == null ? null : new Here(server, s, b, level);
        }

        long day() { return Minds.day(server); }

        /** Komu ide zisk a oddanosť. */
        @Nullable UUID lord() { return EliteService.order(server).founder(); }

        String master() { return lord() == null ? "" : lord().toString(); }

        void report(String key, Object... args) { ReignService.report(server, s, (s.senti > 0 ? "amok." : "akuma.") + key, args); }

        /** Odkaz hráčovi od tohto druhu. */
        void tell(ServerPlayer p, String key, Object... args) { p.sendOverlayMessage(Component.translatable(s.kind().tag() + "." + key, args)); }

        void dirty() { ReignService.dirty(server); }

        void sound(SoundEvent e, float volume, float pitch) { Arcana.sound(level, at, e, volume, pitch); }

        

        /** Ľudia celej obce, pri ktorej je (najbližší človek do 128 blokov a všetci z jeho miesta). */
        List<UUID> town() {
            UUID best = null;
            double far = 128 * 128;
            for (UUID id : Folk.all(server).keySet()) {
                Folk.Where w = Folk.where(server, id);
                double d = w == null || w.level() != level.dimension() ? far : w.pos().distToCenterSqr(at);
                if (d >= far) continue;
                far = d;
                best = id;
            }
            if (best == null) return new ArrayList<>();
            Folk.Person p = Folk.find(server, best);
            s.place = p == null || p.roles().isEmpty() ? "" : p.roles().getFirst().place();
            return free(Influence.neighbours(server, best));
        }

        /** Voľní ľudia do {@code r} blokov, najbližší prví. */
        List<UUID> near(double r) {
            List<UUID> out = new ArrayList<>();
            Map<UUID, Double> far = new java.util.HashMap<>();
            for (UUID id : Folk.all(server).keySet()) {
                Folk.Where w = Folk.where(server, id);
                if (w == null || w.level() != level.dimension()) continue;
                double d = w.body() != null ? w.body().distanceToSqr(at) : w.pos().distToCenterSqr(at);
                if (d > r * r) continue;
                far.put(id, d);
                out.add(id);
            }
            out = free(out);
            out.removeIf(id -> s.note(id.toString()) != null && s.note(id.toString()).held);
            out.sort(Comparator.comparingDouble(far::get));
            return out;
        }

        private List<UUID> free(List<UUID> all) {
            List<UUID> out = new ArrayList<>(all);
            out.removeIf(id -> Minds.of(server, id).grip != null || id.toString().equals(s.person));
            return out;
        }

        List<net.minecraft.world.entity.Mob> beasts(double r) { return Beasts.near(level, at, r); }

        /** Niekoľko náhodných. */
        List<UUID> some(List<UUID> all, int n) {
            List<UUID> out = new ArrayList<>(all);
            java.util.Collections.shuffle(out, new java.util.Random(level.getRandom().nextLong()));
            return out.size() > n ? new ArrayList<>(out.subList(0, n)) : out;
        }

        /** Skutoční hráči v dosahu, na ktorých smie pôsobiť. */
        List<ServerPlayer> players(double r) {
            List<ServerPlayer> out = new ArrayList<>();
            for (ServerPlayer p : level.players()) if (p.isAlive() && !p.isSpectator() && !p.isCreative() && p.distanceToSqr(at) < r * r && !Arcana.protectedFrom(server, p)) out.add(p);
            return out;
        }

        void feel(List<UUID> all, Emotion e, int force, int days) { for (UUID id : all) feel(id, e, force, days); }

        void feel(UUID id, Emotion e, int force, int days) { Minds.impose(server, id, e, force, "", "", days); }

        /** Oddanosť k Argosovi. */
        void devote(UUID id, int force, int days) { Minds.impose(server, id, Emotion.LOYALTY, force, master(), "#realms_elite.meeting.voice", days); }

        String name(UUID id) {
            Folk.Person p = Folk.find(server, id);
            return p == null ? "" : p.name();
        }

        Mind mind(UUID id) { return Minds.of(server, id); }

        Vec3 where(UUID id) {
            Folk.Where w = Folk.where(server, id);
            return w == null || w.level() != level.dimension() ? at : w.body() != null ? w.body().position() : Vec3.atBottomCenterOf(w.pos());
        }

        /** Vezme človeka zo sveta; {@code null} = patrí už niekomu inému alebo je plno. */
        @Nullable Note hold(UUID id) {
            Note old = s.note(id.toString());
            if (old != null && old.held || s.holds() >= HELD || Minds.of(server, id).grip != null) return null;
            Folk.Person p = Folk.find(server, id);
            if (p == null) return null;
            Vec3 from = where(id);
            Folk.Where w = Folk.where(server, id);
            if (!Minds.bind(server, id, master(), s.kind().tag(), 0)) return null;
            Minds.away(server, id, true);
            if (w != null && w.body() != null && !(w.body() instanceof Player)) {
                Beasts.vanish(w.body(), body);
                w.body().discard();
            }
            Note n = s.mark(id.toString(), p.name());
            n.held = true;
            n.level = ReignService.id(level);
            n.x = from.x;
            n.y = from.y;
            n.z = from.z;
            dirty();
            return n;
        }

        /** Vezme zo sveta tvora aj so všetkým, čo má; keď je plno, najdlhšie držaný zanikne. */
        @Nullable Note hold(net.minecraft.world.entity.Mob m) {
            if (m.is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)) return null;
            if (s.holds() >= HELD) for (Note old : List.copyOf(s.notes)) if (old.wild()) {
                s.notes.remove(old);
                Props.remove(s.id + "/" + old.id);
                break;
            }
            if (s.holds() >= HELD) return null;
            String saved = Beasts.save(m);
            if (saved.isEmpty()) return null;
            Note n = s.mark(m.getUUID().toString(), Beasts.name(m));
            n.held = true;
            n.beast = saved;
            n.level = ReignService.id(level);
            n.x = m.getX();
            n.y = m.getY();
            n.z = m.getZ();
            Beasts.wipe(m, body);
            dirty();
            return n;
        }

        /** Pustí ho domov a zabudne naň. */
        void free(Note n) {
            s.notes.remove(n);
            Props.remove(s.id + "/" + n.id);
            if (n.wild()) {
                ServerLevel home = ReignService.level(server, n.level);
                net.minecraft.world.entity.Entity back = Beasts.release(home == null ? level : home, n.beast, new Vec3(n.x, n.y, n.z));
                if (back != null) PlumeNetwork.near(back, new PlumeNetwork.Fx(PlumeNetwork.RETURN, back.getId(), body == null || body.level() != back.level() ? 0 : body.getId() + 1));
                dirty();
                return;
            }
            if (n.player) Abyss.free(server, UUID.fromString(n.id));
            else if (n.held) {
                UUID id = UUID.fromString(n.id);
                Minds.away(server, id, false);
                if (Minds.of(server, id).grip != null && Minds.of(server, id).grip.power.startsWith(s.kind().tag())) Minds.unbind(server, id);
                if (s.is(Senti.RED_MOON)) AmoksAbyss.RedMoon.scar(this, n);
            }
            dirty();
        }

        /** Zabije alebo vymaže; {@code false} = patrí medzi tých, ktorých svet stratiť nesmie. */
        boolean end(UUID id, MindEvent.Kind how) {
            Note n = s.note(id.toString());
            Folk.Where w = Folk.where(server, id);
            if (w != null && w.body() != null && !(w.body() instanceof Player)) Beasts.vanish(w.body(), body);
            if (n != null) free(n);
            dirty();
            return Minds.end(server, id, how);
        }

        /** Pohyb jeho veľkej moci; má ju len akuma. */
        void grand() { if (body != null) body.swing(net.minecraft.world.InteractionHand.OFF_HAND, true); }

        void swing() { if (body != null) body.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true); }

        /** Pomenovaný ukazovateľ údelu; pri 100 je údel splnený. */
        void progress(int percent) {
            s.progress = Math.clamp(percent, 0, 100);
            dirty();
            if (s.progress < 100 || !s.purpose) return;
            s.purpose = false;
            ReignService.report(server, s, "destiny", Component.translatable(s.kind().tag() + ".fate"));
        }

        void halt() { Sentis.halt(server, s); }

        void grow(int percent) {
            s.grown = percent;
            if (body == null) return;
            float part = body.getHealth() / body.getMaxHealth();
            ReignService.shape(body, s);
            body.setHealth(Math.max(1, body.getMaxHealth() * part));
        }

        BlockPos ground(double x, double z) { return level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(x, at.y, z)); }
    }

    static void say(ServerPlayer sp, String key, Object... args) { sp.sendOverlayMessage(Component.translatable("realms_elite.senti." + key, args)); }

    static void chime(ServerPlayer sp) { Arcana.sound(sp.level(), sp.position(), SoundEvents.AMETHYST_CLUSTER_HIT, 1, 1.5F); }
}
