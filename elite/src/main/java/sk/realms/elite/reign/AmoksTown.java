package sk.realms.elite.reign;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.api.CasinoApi;
import sk.realms.economy.api.CityMoney;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.elite.core.Reign.Note;
import sk.realms.elite.core.Reign.Refusal;

/** Amoky, ktoré žijú z mesta: Midas, Lodger, Butler, Doctor, Doomsday a Dare. */
final class AmoksTown {
    private AmoksTown() {
    }

    private static String memo(Amok.Here c) { return c.s.kind().tag(); }

    /** Koho sa dotkne, ten je zlatá socha, a kým sochy stoja, úspory mesta tečú Argosovi. Vedro vody zlato zmyje. */
    static final class Midas extends Amok {
        static final int DAILY = 300, PURPOSE = 1000;

        @Override int tone() { return Echo.GOLD; }

        @Override
        Refusal use(Here c, Aimed a) {
            c.sound(SoundEvents.BELL_BLOCK, 1.4F, 1.6F);
            if (a.player() != null) {
                Arcana.still(a.player(), PLAYER);
                Arcana.effect(a.player(), MobEffects.GLOWING, PLAYER, 0);
                gild(c, a.player().position());
                return Refusal.NONE;
            }
            if (a.who() != null) {
                Vec3 at = c.where(a.who());
                if (c.hold(a.who()) == null) return Refusal.TAKEN;
                gild(c, at);
                c.report("midas.gold", Folk.name(c.name(a.who())));
                return Refusal.NONE;
            }
            if (!Sentis.beast(a.body())) return Refusal.NO_TARGET;
            // Zviera sa premení na to, čo váži.
            Vec3 at = a.body().position();
            gild(c, at);
            a.body().discard();
            net.minecraft.world.level.block.Block.popResource(c.level, BlockPos.containing(at), new ItemStack(Items.GOLD_INGOT, 1 + c.level.getRandom().nextInt(3)));
            return Refusal.NONE;
        }

        private static void gild(Here c, Vec3 at) { c.level.sendParticles(new DustParticleOptions(0xF2C230, 1.5F), at.x, at.y + 1, at.z, 50, 0.35, 0.8, 0.35, 0.02); }

        @Override
        void day(Here c) {
            if (c.s.holds() > 0 && c.lord() != null) c.report("midas.money", CityMoney.drain(c.server, c.lord(), c.s.purpose ? PURPOSE : DAILY, memo(c)));
        }

        @Override
        void fate(Here c) {
            for (UUID id : c.some(c.near(64), 1)) c.hold(id);
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (!held.is(Items.WATER_BUCKET)) return false;
            if (!sp.hasInfiniteMaterials()) sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
            c.sound(SoundEvents.BUCKET_EMPTY, 1.4F, 1);
            c.halt();
            return true;
        }
    }

    /** Nasťahuje sa k rodine s jedným kufrom a za päť dní je dom jeho. Kto mu kufor vyhodí skôr, vyhodí aj jeho. */
    static final class Lodger extends Amok {
        static final int STAGES = 5, RENT = 40, OWNED = 100;

        @Override
        Refusal use(Here c, Aimed a) {
            if (a.player() != null) return Refusal.PLAYER;
            if (a.who() == null) return Refusal.NO_TARGET;
            if (!c.s.told.isEmpty()) return Refusal.BUSY;
            Folk.Person p = Folk.find(c.server, a.who());
            if (p == null || c.s.note(p.id().toString()) != null) return Refusal.TAKEN;
            Vec3 at = c.where(a.who());
            c.s.told = p.id().toString();
            c.s.toldName = p.name();
            c.s.count = 0;
            Note n = c.s.mark(c.s.told, p.name());
            n.level = ReignService.id(c.level);
            n.x = at.x;
            n.y = at.y;
            n.z = at.z;
            Props.suitcase(c, n);
            c.report("lodger.in", Folk.name(p.name()));
            return Refusal.NONE;
        }

        @Override
        void second(Here c) {
            Note n = c.s.told.isEmpty() ? null : c.s.note(c.s.told);
            if (n != null) Props.suitcase(c, n);
        }

        @Override
        void day(Here c) {
            if (c.lord() != null) {
                long owned = c.s.notes.stream().filter(n -> n.n >= OWNED).count();
                if (owned > 0) CityMoney.bill(c.server, c.lord(), RENT * owned, memo(c));
            }
            Note n = c.s.told.isEmpty() ? null : c.s.note(c.s.told);
            if (n == null) return;
            UUID id = UUID.fromString(n.id);
            if (Folk.find(c.server, id) == null) {
                Props.remove(c.s.id + "/kufor");
                c.s.notes.remove(n);
                c.s.told = c.s.toldName = "";
                return;
            }
            c.s.count++;
            Emotion e = List.of(Emotion.TRUST, Emotion.FRUSTRATION, Emotion.ANGER, Emotion.FEAR, Emotion.SADNESS).get(Math.min(STAGES, c.s.count) - 1);
            c.feel(id, e, 40 + c.s.count * 11, 3);
            c.report("lodger.day." + c.s.count, Folk.name(n.name));
            if (c.s.count < STAGES) return;
            Props.remove(c.s.id + "/kufor");
            c.s.told = c.s.toldName = "";
            c.s.count = 0;
            n.n = OWNED;
            c.hold(id);
        }

        /** Hneď, ako jeden dom získa, ide do ďalšieho. */
        @Override
        void fate(Here c) {
            if (!c.s.told.isEmpty()) return;
            for (UUID id : c.some(c.town(), 6)) if (use(c, new Aimed(null, id, null)) == Refusal.NONE) return;
        }
    }

    /** Tichý sluha, ktorý konkurencii vynáša peniaze a po štvrtej návšteve z nej nič neostane. Zastaví ho len porážka. */
    static final class Butler extends Amok {
        static final int ROB = 1500, DEEP = 2500, VISITS = 4;

        @Override Refusal use(Here c, Aimed a) { return visit(c, ROB); }

        static CityMoney.@Nullable Rival mark(Here c) {
            CityMoney.Rival r = c.s.told.isEmpty() ? null : CityMoney.rival(c.server, c.s.told);
            if (r != null) return r;
            c.s.count = 0;
            return CityMoney.rivals(c.server).stream().findFirst().orElse(null);
        }

        private static Refusal visit(Here c, int bps) {
            CityMoney.Rival r = mark(c);
            if (r == null || c.lord() == null) return Refusal.NO_TARGET;
            c.s.told = r.id();
            c.s.count++;
            if (c.s.count >= VISITS) {
                long all = CityMoney.rob(c.server, r.id(), c.lord(), 10_000, memo(c));
                CityMoney.ruin(c.server, r.id());
                c.report("butler.ruin", r.name(), all);
                c.s.told = "";
                c.s.count = 0;
            } else c.report("butler.rob", r.name(), CityMoney.rob(c.server, r.id(), c.lord(), bps, memo(c)), VISITS - c.s.count);
            c.feel(c.some(c.near(32), 3), Emotion.FRUSTRATION, 55, 3);
            return Refusal.NONE;
        }

        @Override void fate(Here c) { visit(c, DEEP); }

        @Override
        boolean beaten(Here c, @Nullable LivingEntity by) {
            if (by == null || Arcana.protectedFrom(c.server, by)) return false;
            c.halt();
            return false;
        }
    }

    /** Nákazu aj liek predáva ten istý muž. Kto mu jeden deň nezaplatí a vydrží, zistí, že chorý nikdy nebol. */
    static final class Doctor extends Amok {
        static final int CURE = 50, PATIENTS = 24;

        @Override
        Refusal use(Here c, Aimed a) {
            int n = 0;
            for (UUID id : c.near(20)) {
                if (n >= 5 || c.s.notes.size() >= PATIENTS || c.s.note(id.toString()) != null) continue;
                infect(c, id);
                n++;
            }
            for (ServerPlayer p : c.players(14)) {
                if (c.s.note(p.getUUID().toString()) != null) continue;
                Note x = c.s.mark(p.getUUID().toString(), p.getGameProfile().name());
                x.player = true;
                Amok.say(p, "doctor.ill", CURE);
                n++;
            }
            if (n == 0) return Refusal.NO_PERSON;
            c.report("doctor.patients", c.s.notes.size());
            return Refusal.NONE;
        }

        private static void infect(Here c, UUID id) {
            c.s.mark(id.toString(), c.name(id));
            c.feel(id, Emotion.FEAR, 75, 3);
            Vec3 at = c.where(id);
            c.level.sendParticles(new DustParticleOptions(0x7A2FD0, 1.2F), at.x, at.y + 1.6, at.z, 16, 0.3, 0.3, 0.3, 0.01);
        }

        @Override
        void second(Here c) {
            if (c.server.getTickCount() % 200 >= 20) return;
            for (Note n : c.s.notes) {
                ServerPlayer p = n.player ? c.server.getPlayerList().getPlayer(UUID.fromString(n.id)) : null;
                if (p == null) continue;
                Arcana.effect(p, MobEffects.WEAKNESS, 14, 1);
                Arcana.effect(p, MobEffects.HUNGER, 14, 0);
            }
        }

        @Override
        void day(Here c) {
            int folk = 0;
            for (Note n : List.copyOf(c.s.notes)) {
                if (n.player) {
                    if (c.server.getPlayerList().getPlayer(UUID.fromString(n.id)) != null && ++n.n > 1) {
                        c.halt();
                        return;
                    }
                    continue;
                }
                UUID id = UUID.fromString(n.id);
                if (Folk.find(c.server, id) == null) {
                    c.s.notes.remove(n);
                    continue;
                }
                folk++;
                c.feel(id, Emotion.FEAR, 70, 2);
            }
            if (folk > 0 && c.lord() != null) c.report("doctor.money", CityMoney.bill(c.server, c.lord(), (long) CURE * folk, memo(c)));
        }

        /** Každý pacient nakazí ďalšieho. */
        @Override
        void fate(Here c) {
            int more = Math.max(3, c.s.notes.size());
            for (UUID id : c.some(c.town(), more)) if (c.s.notes.size() < PATIENTS && c.s.note(id.toString()) == null) infect(c, id);
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            Note n = c.s.note(sp.getUUID().toString());
            if (n == null) return false;
            if (c.lord() == null || !CityMoney.pay(c.server, sp.getUUID(), c.lord(), CURE, memo(c))) {
                Amok.say(sp, "doctor.poor", CURE);
                return true;
            }
            c.s.notes.remove(n);
            sp.removeEffect(MobEffects.WEAKNESS);
            sp.removeEffect(MobEffects.HUNGER);
            Amok.say(sp, "doctor.cured");
            c.dirty();
            return true;
        }
    }

    /** Hodiny, ktoré mestu odpočítavajú tri dni do konca. Kto verí, rozdáva, spovedá sa a poslúcha. Kto napriek tomu niečo zasadí, zastaví ich. */
    static final class Doomsday extends Amok {
        static final int DAYS = 3, DAILY = 500, LAST = 2000;
        /** O koľko percent narastie nad mestom, keď ostávajú tri, dva dni a jeden deň; ako vysoko visí nad zemou. */
        private static final int[] BIG = {0, 1450, 1050, 750};
        private static final int HIGH = 18;

        /** Hodiny vystúpia nad mesto a s každým dňom sú väčšie. */
        @Override
        void tick(Here c) {
            double to = c.s.py + (c.s.count > 0 ? HIGH : 0), way = to - c.at.y;
            c.body.setDeltaMovement(0, Math.clamp(way * 0.05, -0.5, 0.35), 0);
            c.body.hurtMarked = true;
            int want = BIG[Math.clamp(c.s.count, 0, DAYS)];
            if (c.s.grown != want && c.level.getGameTime() % 2 == 0) c.grow(c.s.grown + Math.clamp(want - c.s.grown, -12, 8));
        }

        @Override
        void release(Here c) {
            c.s.count = 0;
            c.grow(0);
            if (c.body == null) return;
            c.body.setDeltaMovement(Vec3.ZERO);
            c.body.teleportTo(c.body.getX(), c.s.py, c.body.getZ());
        }

        /** Vlna svetla od hodín do ulíc. */
        private static void wave(Here c, int color) {
            for (int i = 0; i < 48; i++) {
                double a = i * Math.PI / 24;
                for (int r = 6; r <= 30; r += 8) c.level.sendParticles(new DustParticleOptions(color, 2.2F), c.at.x + Math.cos(a) * r, c.s.py + 1.2, c.at.z + Math.sin(a) * r, 1, 0.2, 0.3, 0.2, 0);
            }
        }

        @Override
        Refusal use(Here c, Aimed a) {
            if (c.s.count > 0) return Refusal.BUSY;
            c.s.count = DAYS;
            toll(c);
            wave(c, 0x3A4FD8);
            c.swing();
            c.feel(c.some(c.town(), 64), Emotion.FEAR, 70, 4);
            c.report("doomsday.starts", DAYS);
            return Refusal.NONE;
        }

        private static void toll(Here c) {
            for (ServerPlayer p : c.level.players()) if (p.distanceToSqr(c.at) < 160 * 160) {
                Arcana.sound(c.level, p.position(), SoundEvents.BELL_BLOCK, 2, 0.5F);
                Amok.say(p, "doomsday.left", c.s.count);
            }
        }

        @Override
        void second(Here c) {
            if (c.s.count > 0 && c.body != null) c.level.sendParticles(new DustParticleOptions(0x3A4FD8, 1.4F), c.at.x, c.at.y + 3, c.at.z, 30, 9, 1.5, 9, 0);
        }

        @Override
        void day(Here c) {
            if (c.s.count <= 0) return;
            c.s.count--;
            List<UUID> all = c.some(c.town(), 64);
            boolean last = c.s.count == 0;
            long got = c.lord() == null ? 0 : CityMoney.drain(c.server, c.lord(), last ? LAST : DAILY, memo(c));
            if (last) {
                // Koniec neprišiel: kto prežil, ten za to vďačí Argosovi.
                for (UUID id : all) c.devote(id, 85, 14);
                c.report("doomsday.over", got);
                for (ServerPlayer p : c.level.players()) if (p.distanceToSqr(c.at) < 160 * 160) Arcana.sound(c.level, p.position(), SoundEvents.BELL_RESONATE, 2, 0.4F);
                wave(c, 0xFFD873);
                return;
            }
            c.feel(all, Emotion.FEAR, 85, 2);
            for (UUID id : all) {
                Mind.Memory m = c.mind(id).memories.stream().min(java.util.Comparator.comparingInt(x -> x.weight)).orElse(null);
                if (m == null || m.weight > -20) continue;
                c.report("doomsday.confess", Folk.name(c.name(id)), net.minecraft.network.chat.Component.translatable(m.key, Folk.name(m.who.isEmpty() ? "?" : m.who)));
                break;
            }
            c.report("doomsday.day", c.s.count, got);
            toll(c);
            wave(c, 0x3A4FD8);
            c.swing();
        }

        /** S údelom sa po konci sveta začína ďalší. */
        @Override
        void fate(Here c) { if (c.s.count <= 0) use(c, Aimed.NOBODY); }

        @Override int rest() { return 30; }
    }

    /** Vezme ľuďom strach a s ním aj rozum: stavia sa na všetko. Porazí ho len ten, kto s ním trikrát za sebou vyhrá mincou. */
    static final class Dare extends Amok {
        @Override
        Refusal use(Here c, Aimed a) {
            List<UUID> all = c.near(28);
            for (UUID id : all) {
                sk.realms.economy.mind.Minds.edit(c.server, id).feelings.removeIf(f -> f.emotion == Emotion.FEAR);
                c.feel(id, Emotion.AMBITION, 85, 3);
            }
            for (ServerPlayer p : c.players(16)) {
                Arcana.effect(p, MobEffects.SPEED, 30, 1);
                Arcana.effect(p, MobEffects.STRENGTH, 30, 0);
                Amok.say(p, "dare.offer");
            }
            long won = all.isEmpty() || c.lord() == null ? 0 : CityMoney.bill(c.server, c.lord(), 5L * all.size(), memo(c));
            c.sound(SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.4F, 1.2F);
            c.report("dare.bets", all.size(), won);
            return Refusal.NONE;
        }

        /** S údelom chodí večer do kasína, keď ho Argos má; inak vyzýva ulicu. */
        @Override
        void fate(Here c) {
            if (CasinoApi.open(c.server) && !CasinoApi.dareExists(c.server)) CasinoApi.dare(c.server, true);
            use(c, Aimed.NOBODY);
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (!held.isEmpty()) return false;
            Note n = c.s.mark(sp.getUUID().toString(), sp.getGameProfile().name());
            n.player = true;
            c.swing();
            c.sound(SoundEvents.AMETHYST_BLOCK_HIT, 1.2F, 1.8F);
            if (c.level.getRandom().nextBoolean()) {
                if (++n.n >= 3) {
                    c.halt();
                    return true;
                }
                Amok.say(sp, "dare.won", n.n);
            } else {
                n.n = 0;
                sp.hurtServer(sp.level(), sp.level().damageSources().magic(), 4);
                Amok.say(sp, "dare.lost");
            }
            c.dirty();
            return true;
        }
    }
}
