package sk.realms.elite.reign;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Trait;
import sk.realms.elite.core.Reign.Refusal;

/** Jedenásť všeobecných akumov, stavaných na boj: každý má jedno pravidlo a prehráva s ním aj sám. */
final class AkumasHero {
    private AkumasHero() {
    }

    /** Malé písmená bez diakritiky, aby na nej v rozhovore nezáležalo. */
    static String plain(String text) { return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT); }

    static boolean any(String text, String... parts) {
        for (String p : parts) if (text.contains(p)) return true;
        return false;
    }

    /** Vezme človeka a nechá po ňom stáť jeho podobu; vráti, či sa podarilo. */
    static Refusal take(Amok.Here c, UUID who, String report) {
        String name = c.name(who);
        if (c.hold(who) == null) return Refusal.TAKEN;
        c.report(report, Folk.name(name));
        return Refusal.NONE;
    }

    /** Uhádne ďalší krok a na tom políčku zavrie klietku. Keď v nej stojí sám, dostal mat. */
    static final class MonteCristo extends Amok {
        static final int HOLDS = 12;

        @Override int tone() { return Echo.STONE; }

        @Override
        Refusal use(Here c, Aimed a) {
            if (a.who() != null) return take(c, a.who(), "montecristo.pawn");
            if (a.body() == null) return Refusal.NO_TARGET;
            LivingEntity e = a.body();
            Vec3 was = a.player() == null ? null : Curses.past(a.player(), 1), next = was == null ? e.position() : e.position().add(e.position().subtract(was).multiply(1, 0, 1).scale(1.2));
            BlockPos cell = BlockPos.containing(next);
            if (!c.level.getBlockState(cell).getCollisionShape(c.level, cell).isEmpty()) cell = e.blockPosition();
            BlockPos at = cell;
            Arcana.ring(c.level, Vec3.atBottomCenterOf(at), 0xD8A648, 1.2);
            Arcana.sound(c.level, next, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 1.4F, 0.6F);
            if (a.player() != null) c.tell(a.player(), "step");
            Curses.later(c.server, 24, () -> shut(c, at));
            return Refusal.NONE;
        }

        private static void shut(Here c, BlockPos at) {
            if (!ReignService.reign(c.server).servants.contains(c.s)) return;
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = 0; y < 4; y++) if (x != 0 || z != 0 || y == 3) {
                BlockPos p = at.offset(x, y, z);
                if (c.level.getBlockState(p).canBeReplaced()) Patches.put(c.level, c.s, p, Blocks.IRON_BARS.defaultBlockState(), HOLDS);
            }
            Vec3 mid = Vec3.atBottomCenterOf(at);
            Arcana.sound(c.level, mid, SoundEvents.IRON_DOOR_CLOSE, 1.6F, 0.6F);
            FormEntity b = ReignService.body(c.s);
            if (b != null && b.level() == c.level && b.position().multiply(1, 0, 1).distanceTo(mid.multiply(1, 0, 1)) < 1.3 && Math.abs(b.getY() - mid.y) < 3) Sentis.halt(c.server, c.s);
        }

        @Override void fate(Here c) { for (UUID id : c.some(c.near(64), 2)) c.hold(id); }

        @Override int rest() { return 8; }
    }

    /** Kto zaklame, visí na nitkách. Keď sa ho niekto opýta na jeho vlastné klamstvo, chytia aj jeho. */
    static final class Strings extends Amok {
        private static final String[] EXCUSE = {"neviem", "nie som", "nebol som", "nebola som", "to nie ja", "mam sa dobre", "nic mi nie je", "nic sa nestalo", "i don't know", "i am not", "i'm fine"};

        @Override int tone() { return Echo.PUPPET; }

        @Override
        Refusal use(Here c, Aimed a) {
            if (a.who() != null) return take(c, a.who(), "strings.hang");
            if (a.player() == null) return Refusal.NO_PERSON;
            hang(c, a.player(), 6);
            return Refusal.NONE;
        }

        private static void hang(Here c, ServerPlayer p, int seconds) {
            Curses.hang(p, seconds);
            c.tell(p, "caught");
            Arcana.line(c.level, p.position().add(0, 1, 0), p.position().add(0, 9, 0), new DustParticleOptions(0xFFF0CC, 0.7F));
            Arcana.sound(c.level, p.position(), SoundEvents.CROSSBOW_LOADING_START.value(), 1.4F, 1.6F);
        }

        @Override
        void heard(Here c, ServerPlayer sp, String text) {
            String t = plain(text);
            if (t.contains("?") && any(t, "klam", "luz", "lies", "lying", "lie to")) {
                c.tell(sp, "lied");
                c.halt();
            } else if (!t.contains("?") && any(t, EXCUSE)) hang(c, sp, 8);
        }

        /** Každý deň chytí dvoch najmenej čestných. */
        @Override
        void fate(Here c) {
            List<UUID> all = c.near(64);
            all.sort(java.util.Comparator.comparingInt(id -> c.mind(id).trait(id, Trait.HONESTY)));
            for (UUID id : all.subList(0, Math.min(2, all.size()))) c.hold(id);
        }
    }

    /** Zmrazí city: nikto nie je smutný, nikto nikoho nemá rád. Kto mráz odrazí štítom, trafí ho do snežidla. */
    static final class Frostbite extends Amok {
        @Override int tone() { return Echo.ICE; }

        @Override
        Refusal use(Here c, Aimed a) {
            if (a.body() != null) Arcana.line(c.level, c.at.add(0, 1.5, 0), a.body().position().add(0, 1, 0), ParticleTypes.SNOWFLAKE);
            c.sound(SoundEvents.PLAYER_HURT_FREEZE, 1.4F, 0.6F);
            if (a.player() != null) {
                if (a.player().isBlocking()) {
                    c.tell(a.player(), "mirrored");
                    c.halt();
                    return Refusal.NONE;
                }
                freeze(a.player());
                c.tell(a.player(), "numb");
                return Refusal.NONE;
            }
            if (a.who() != null) {
                numb(c, a.who());
                return take(c, a.who(), "frostbite.ice");
            }
            if (a.body() == null) return Refusal.NO_TARGET;
            freeze(a.body());
            return Refusal.NONE;
        }

        static void freeze(LivingEntity e) {
            e.setTicksFrozen(e.getTicksRequiredToFreeze() + 260);
            Arcana.still(e, 4);
            Arcana.effect(e, MobEffects.SLOWNESS, 14, 2);
        }

        private static void numb(Here c, UUID id) {
            Mind m = Minds.edit(c.server, id);
            m.feelings.removeIf(f -> !f.imposed);
            for (Mind.Tie t : m.ties.values()) t.affection /= 2;
        }

        @Override
        void fate(Here c) {
            List<UUID> all = c.some(c.town(), 32);
            for (UUID id : all) numb(c, id);
            c.report("frostbite.town", all.size());
        }
    }

    /** Kto sa jej pozrie do očí, skamenie. Sklo v ruke jej pohľad vráti. */
    static final class Gorgon extends Amok {
        @Override int tone() { return Echo.STONE; }

        private static boolean mirror(LivingEntity e) { return e.getMainHandItem().is(Tags.Items.GLASS_PANES) || e.getOffhandItem().is(Tags.Items.GLASS_PANES); }

        @Override
        Refusal use(Here c, Aimed a) {
            if (a.who() != null) return take(c, a.who(), "gorgon.stone");
            if (a.body() == null) return Refusal.NO_TARGET;
            gaze(c, a.body());
            return Refusal.NONE;
        }

        private static void gaze(Here c, LivingEntity e) {
            if (e instanceof ServerPlayer p && mirror(p)) {
                c.tell(p, "mirrored");
                c.halt();
                return;
            }
            Arcana.still(e, PLAYER);
            Arcana.effect(e, MobEffects.MINING_FATIGUE, PLAYER, 3);
            Arcana.effect(e, MobEffects.WEAKNESS, PLAYER, 3);
            c.level.sendParticles(new DustParticleOptions(0x9A948A, 1.6F), e.getX(), e.getY() + 1, e.getZ(), 40, 0.35, 0.8, 0.35, 0.01);
            Arcana.sound(c.level, e.position(), SoundEvents.STONE_PLACE, 1.6F, 0.5F);
            if (e instanceof ServerPlayer p) c.tell(p, "looked");
        }

        /** Stačí sa na ňu pozrieť zblízka; ona sa díva stále. */
        @Override
        void tick(Here c) {
            if (c.body == null || c.body.down() || c.server.getTickCount() % 10 != 0 || c.s.rest[2] > 0) return;
            for (ServerPlayer p : c.players(14)) {
                Vec3 way = c.body.getEyePosition().subtract(p.getEyePosition());
                if (p.getViewVector(1).dot(way.normalize()) < 0.965 || !p.hasLineOfSight(c.body)) continue;
                c.s.rest[2] = PLAYER + 6;
                gaze(c, p);
                return;
            }
        }

        @Override void fate(Here c) { for (UUID id : c.some(c.near(64), 3)) c.hold(id); }
    }

    /** Prišije si silu každého, koho porazí, najviac dve naraz. Kto je slabý, od toho si zoberie aj slabosť. */
    static final class Stitched extends Amok {
        static final int PARTS = 2;

        @Override
        Refusal use(Here c, Aimed a) {
            if (a.who() != null) {
                c.feel(a.who(), Emotion.FRUSTRATION, 80, 5);
                c.feel(a.who(), Emotion.SADNESS, 70, 5);
                c.report("stitched.took", Folk.name(c.name(a.who())));
                sew(c);
                return Refusal.NONE;
            }
            if (a.body() == null) return Refusal.NO_TARGET;
            LivingEntity e = a.body();
            Arcana.line(c.level, e.position().add(0, 1, 0), c.at.add(0, 1.3, 0), new DustParticleOptions(0xFFA63A, 0.8F));
            c.sound(SoundEvents.SHEEP_SHEAR, 1.6F, 0.6F);
            if (e.hasEffect(MobEffects.WEAKNESS)) {
                // Zobral si aj to, čo je na človeku slabé.
                if (e instanceof ServerPlayer p) c.tell(p, "infected");
                c.halt();
                return Refusal.NONE;
            }
            for (MobEffectInstance i : List.copyOf(e.getActiveEffects())) if (i.getEffect().value().isBeneficial()) {
                e.removeEffect(i.getEffect());
                if (c.body != null) c.body.addEffect(new MobEffectInstance(i));
            }
            Arcana.effect(e, MobEffects.SLOWNESS, 20, 1);
            Arcana.effect(e, MobEffects.MINING_FATIGUE, 20, 1);
            if (e instanceof ServerPlayer p) c.tell(p, "taken");
            sew(c);
            return Refusal.NONE;
        }

        private static void sew(Here c) {
            c.s.count = Math.min(PARTS, c.s.count + 1);
            c.grow(c.s.count * 18);
            if (c.body != null) c.body.heal(30);
        }

        @Override void fate(Here c) { for (UUID id : c.some(c.town(), 3)) use(c, new Aimed(null, id, null)); }

        @Override
        void release(Here c) {
            c.s.count = 0;
            c.s.grown = 0;
        }
    }

    /** Pokojná podoba prosí o pomoc a rany ju liečia, beštia udiera do zeme. Kto uhne, toho úder trafí beštiu. */
    static final class Hyde extends Amok {
        static final int TURN = 12, BLOWS = 3;

        /** 0 = pokojná podoba, 1 = beštia. */
        private static void turn(Here c, boolean beast) {
            if (c.body == null || c.body.look() == (beast ? 1 : 0)) return;
            c.body.show(beast ? 1 : 0, c.body.stage());
            c.s.look = beast ? 1 : 0;
            c.s.rest[2] = TURN;
            if (beast) c.swing();
            c.sound(beast ? SoundEvents.RAVAGER_ROAR : SoundEvents.VILLAGER_NO, 1.4F, beast ? 0.7F : 0.6F);
            if (!beast) for (ServerPlayer p : c.players(12)) c.tell(p, "help");
        }

        @Override
        Refusal use(Here c, Aimed a) {
            turn(c, true);
            if (a.who() != null) {
                c.feel(a.who(), Emotion.FEAR, 90, 5);
                c.report("hyde.met", Folk.name(c.name(a.who())));
                return Refusal.NONE;
            }
            if (a.body() == null) return Refusal.NO_TARGET;
            if (c.body != null) {
                c.body.setTarget(a.body());
                slam(c, a.body().position());
            }
            return Refusal.NONE;
        }

        /** Kruh na zemi ukáže, kam dopadne; o pol sekundy neskôr tam už nemá byť nikto okrem neho. */
        private static void slam(Here c, Vec3 at) {
            FormEntity b = c.body;
            if (b == null) return;
            b.swing(net.minecraft.world.InteractionHand.OFF_HAND, true);
            Arcana.ring(c.level, at, 0xFF8A34, 2.6);
            Curses.later(c.server, 16, () -> {
                if (b.isRemoved() || b.down() || c.s.halted) return;
                boolean hit = false;
                for (LivingEntity e : Arcana.around(c.level, at, 2.6, b)) {
                    e.hurtServer(c.level, c.level.damageSources().mobAttack(b), 12);
                    e.push(0, 0.5, 0);
                    e.hurtMarked = true;
                    hit = true;
                }
                c.level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.2, at.z, 3, 0.8, 0.1, 0.8, 0);
                Arcana.sound(c.level, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4F, 0.7F);
                if (hit || b.position().distanceTo(at) > 3.4) return;
                c.s.count++;
                for (ServerPlayer p : c.players(16)) c.tell(p, "self", BLOWS - c.s.count);
                if (c.s.count >= BLOWS) Sentis.halt(c.server, c.s);
            });
        }

        @Override
        void second(Here c) {
            if (c.body == null || c.body.down()) return;
            LivingEntity foe = c.body.getTarget();
            boolean beast = c.body.look() == 1;
            if (beast && foe != null && c.body.distanceToSqr(foe) < 16 && c.s.rest[3] <= 0) {
                c.s.rest[3] = 4;
                slam(c, foe.position());
            }
            if (c.s.rest[2] <= 0 && (beast || foe != null)) turn(c, !beast);
        }

        @Override
        void hurt(Here c, @Nullable LivingEntity by) {
            if (c.body == null || c.body.look() == 1) return;
            // Rana jednej podoby lieči druhú.
            c.body.heal(12);
            if (by instanceof ServerPlayer p) c.tell(p, "heals");
        }

        @Override void fate(Here c) { c.feel(c.some(c.town(), 8), Emotion.FEAR, 75, 3); }

        @Override void release(Here c) { c.s.look = 0; }
    }

    /** Čo pri ňom zaznie, to sa stane, presne ako to bolo povedané. Platí to aj naňho. */
    static final class Verbatim extends Amok {
        @Override int tone() { return Echo.PUPIL; }

        @Override
        Refusal use(Here c, Aimed a) {
            List<UUID> all = c.some(c.near(24), 2);
            for (UUID id : all) c.hold(id);
            List<ServerPlayer> hear = c.players(24);
            for (ServerPlayer p : hear) c.tell(p, "listen");
            if (all.isEmpty() && hear.isEmpty()) return Refusal.NO_PERSON;
            c.sound(SoundEvents.ENCHANTMENT_TABLE_USE, 1.4F, 0.5F);
            return Refusal.NONE;
        }

        @Override
        void heard(Here c, ServerPlayer sp, String text) {
            String t = plain(text);
            if (any(t, "kto ", "who ") && any(t, "zastav", "stop")) {
                c.tell(sp, "onlyme");
                c.halt();
                return;
            }
            // Kto hovorí o druhom, toho sa slovo týka; keď pri ňom nikto nie je, platí naňho samého.
            boolean mine = any(t, "som ", "ma ", "mi ", "nas", "i am", "i'm", "me ");
            ServerPlayer other = c.players(24).stream().filter(p -> p != sp).findFirst().orElse(sp), who = mine ? sp : other;
            if (any(t, "zmizn", "vypadn", "go away", "get lost")) {
                double turn = c.level.getRandom().nextDouble() * Math.PI * 2;
                BlockPos to = c.ground(who.getX() + Math.cos(turn) * 40, who.getZ() + Math.sin(turn) * 40);
                if (!c.level.isLoaded(to)) return;
                Arcana.move(who, Vec3.atBottomCenterOf(to));
            } else if (any(t, "hori", "ohen", "fire", "burn")) who.igniteForSeconds(5);
            else if (any(t, "zmrz", "zima", "mraz", "freez")) Frostbite.freeze(who);
            else if (any(t, "mrtv", "zabi", "umri", "umrie", "kill", "die")) who.hurtServer(c.level, c.level.damageSources().magic(), 10);
            else if (any(t, "malick", "maly", "mala ", "small")) Curses.small(who, 20);
            else if (any(t, "stoj", "nehyb", "freeze", "stand still")) Arcana.still(who, 5);
            else if (any(t, "let ", "letim", "lietaj", "fly")) Arcana.effect(who, MobEffects.LEVITATION, 4, 1);
            else if (any(t, "tma", "nevid", "dark")) Arcana.effect(who, MobEffects.BLINDNESS, 8, 0);
            else if (any(t, "udrz", "ochran", "protect")) Arcana.effect(who, MobEffects.RESISTANCE, 12, 1);
            else if (any(t, "siln", "strong")) Arcana.effect(who, MobEffects.STRENGTH, 12, 1);
            else if (any(t, "zdrav", "heal")) who.heal(10);
            else if (any(t, "zlat", "peniaz", "gold")) Arcana.effect(who, MobEffects.GLOWING, 10, 0);
            else return;
            c.grand();
            c.tell(who, "said");
            Arcana.sound(c.level, who.position(), SoundEvents.BOOK_PAGE_TURN, 1.6F, 0.6F);
        }

        @Override void fate(Here c) { for (UUID id : c.some(c.near(64), 2)) c.hold(id); }
    }

    /** Okolo neho je dno mora a hladina nikde. Dýcha sa len pri lampách. Reťaz omotaná okolo neho ho stiahne samého. */
    static final class Undertow extends Amok {
        static final int SEA = 26;

        @Override int tone() { return Echo.PUPPET; }

        @Override
        Refusal use(Here c, Aimed a) {
            if (a.who() != null) return take(c, a.who(), "undertow.down");
            if (a.body() == null) return Refusal.NO_TARGET;
            Arcana.line(c.level, c.at.add(0, 1.4, 0), a.body().position().add(0, 0.6, 0), ParticleTypes.BUBBLE_POP);
            Arcana.sound(c.level, a.body().position(), SoundEvents.CHAIN_PLACE, 1.6F, 0.5F);
            Arcana.still(a.body(), 5);
            a.body().hurtServer(c.level, c.level.damageSources().drown(), 5);
            if (a.player() != null) c.tell(a.player(), "anchor");
            return Refusal.NONE;
        }

        @Override
        void second(Here c) {
            if (c.body == null || c.body.down()) return;
            for (ServerPlayer p : c.players(SEA)) {
                if (!Curses.on(p, Curses.Kind.DROWN)) c.tell(p, "sea");
                Curses.drown(p);
                Arcana.effect(p, MobEffects.SLOWNESS, 3, 1);
                Arcana.effect(p, MobEffects.SLOW_FALLING, 3, 0);
            }
            c.level.sendParticles(ParticleTypes.BUBBLE_POP, c.at.x, c.at.y + 2, c.at.z, 60, SEA / 2.0, 3, SEA / 2.0, 0.02);
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (!held.is(ItemTags.CHAINS)) return false;
            c.sound(SoundEvents.CHAIN_BREAK, 2, 0.5F);
            c.halt();
            return true;
        }

        @Override void fate(Here c) { for (UUID id : c.some(c.near(64), 2)) c.hold(id); }
    }

    /** V každej skupine je o jedného viac. Kým hrdinovia bojujú spolu, nezrania ho; pri tom, kto ostane sám, je to určite on. */
    static final class PlusOne extends Amok {
        static final int STAYS = 25, ALONE = 14, HITS = 4;

        @Override
        Refusal use(Here c, Aimed a) {
            if (a.who() != null) {
                Arcana.forget(c.server, a.who(), 7);
                c.feel(a.who(), Emotion.SADNESS, 80, 5);
                c.report("plusone.seat", Folk.name(c.name(a.who())));
                return Refusal.NONE;
            }
            if (a.body() == null || c.body == null) return Refusal.NO_TARGET;
            Vec3 at = a.body().position();
            for (int i = 0; i < 4; i++) {
                FormEntity d = ReignContent.type(c.s).create(c.level, EntitySpawnReason.TRIGGERED);
                if (d == null) break;
                double w = Math.PI * i / 2 + 0.5;
                Vec3 to = at.add(Math.cos(w) * 3.4, 0, Math.sin(w) * 3.4);
                d.show(c.body.look(), c.body.stage());
                d.fades = STAYS * 20;
                d.setCustomName(c.body.getCustomName());
                d.snapTo(to.x, to.y, to.z, (float) Math.toDegrees(w) + 90, 0);
                c.level.addFreshEntity(d);
            }
            Vec3 me = at.add(-2.4, 0, 2.4);
            if (c.level.noCollision(c.body, c.body.getDimensions(c.body.getPose()).makeBoundingBox(me))) Arcana.move(c.body, me);
            c.sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.4F, 0.8F);
            if (a.player() != null) c.tell(a.player(), "more");
            return Refusal.NONE;
        }

        private static boolean alone(Here c, ServerPlayer p) { return c.level.players().stream().noneMatch(x -> x != p && x.isAlive() && !x.isSpectator() && x.distanceToSqr(p) < ALONE * ALONE && !Arcana.protectedFrom(c.server, x)); }

        @Override
        boolean immune(Here c, @Nullable LivingEntity by) {
            if (!(by instanceof ServerPlayer p) || alone(c, p)) return false;
            c.tell(p, "which");
            return true;
        }

        @Override
        void hurt(Here c, @Nullable LivingEntity by) {
            if (!(by instanceof ServerPlayer p) || ++c.s.count < HITS) return;
            c.tell(p, "found");
            c.halt();
        }

        @Override void fate(Here c) { for (UUID id : c.some(c.town(), 3)) use(c, new Aimed(null, id, null)); }
    }

    /** Smer pádu otočí uprostred kroku. Kto udrie zhora, otočí olovnicu proti nemu. */
    static final class Freefall extends Amok {
        @Override int tone() { return Echo.PUPPET; }

        @Override
        Refusal use(Here c, Aimed a) {
            c.sound(SoundEvents.BREEZE_JUMP, 1.4F, 0.6F);
            if (a.who() != null) return take(c, a.who(), "freefall.sky");
            if (a.player() != null) {
                Curses.fall(a.player(), 5);
                c.tell(a.player(), "up");
                return Refusal.NONE;
            }
            if (a.body() == null) return Refusal.NO_TARGET;
            Arcana.effect(a.body(), MobEffects.LEVITATION, 5, 6);
            return Refusal.NONE;
        }

        @Override
        void hurt(Here c, @Nullable LivingEntity by) {
            if (!(by instanceof ServerPlayer p) || c.body == null || p.getY() < c.body.getY() + 1.4) return;
            c.tell(p, "turned");
            c.halt();
        }

        @Override void fate(Here c) { for (UUID id : c.some(c.near(64), 2)) c.hold(id); }
    }

    /** Pri ňom sa nič nedokončí: postavené spadne a boj sa vráti na začiatok. Prehrá, keď ho nechajú takmer vyhrať. */
    static final class Sisyphus extends Amok {
        static final int BACK = 8, MERCY = 6;

        @Override
        Refusal use(Here c, Aimed a) {
            if (a.who() != null) {
                c.feel(a.who(), Emotion.FRUSTRATION, 90, 6);
                c.report("sisyphus.again", Folk.name(c.name(a.who())));
                return Refusal.NONE;
            }
            if (a.body() == null) return Refusal.NO_TARGET;
            LivingEntity e = a.body();
            Vec3 was = a.player() == null ? null : Curses.past(a.player(), BACK);
            c.sound(SoundEvents.STONE_BREAK, 2, 0.5F);
            e.hurtServer(c.level, c.level.damageSources().mobAttack(c.body == null ? e : c.body), 6);
            if (was != null) {
                Arcana.move(e, was);
                c.tell(a.player(), "again");
            } else {
                Vec3 away = e.position().subtract(c.at).normalize();
                e.push(away.x * 1.6, 0.5, away.z * 1.6);
                e.hurtMarked = true;
            }
            Arcana.effect(e, MobEffects.HUNGER, 20, 1);
            return Refusal.NONE;
        }

        @Override
        void placed(Here c, ServerPlayer sp, BlockPos at) {
            var put = c.level.getBlockState(at);
            Curses.later(c.server, 60, () -> {
                if (ReignService.reign(c.server).servants.contains(c.s) && c.level.isLoaded(at) && c.level.getBlockState(at) == put && c.level.getBlockEntity(at) == null) c.level.destroyBlock(at, true);
            });
            c.tell(sp, "falls");
        }

        /** Porazený začína odznova. */
        @Override
        boolean beaten(Here c, @Nullable LivingEntity by) {
            if (c.body == null) return false;
            c.body.setHealth(c.body.getMaxHealth());
            c.grand();
            if (by instanceof ServerPlayer p) {
                Vec3 was = Curses.past(p, BACK);
                if (was != null) Arcana.move(p, was);
                c.tell(p, "restart");
            }
            c.sound(SoundEvents.STONE_BREAK, 2, 0.4F);
            return true;
        }

        @Override void hurt(Here c, @Nullable LivingEntity by) { c.s.rest[2] = MERCY; }

        @Override
        void second(Here c) {
            if (c.body == null || c.s.rest[2] > 0 || c.body.getHealth() > c.body.getMaxHealth() * 0.15F) return;
            for (ServerPlayer p : c.players(24)) c.tell(p, "won");
            c.halt();
        }

        @Override void fate(Here c) { c.feel(c.some(c.town(), 10), Emotion.FRUSTRATION, 80, 3); }
    }
}
