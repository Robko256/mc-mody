package sk.realms.elite.reign;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.api.CityMoney;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Happening;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.core.Reign.Refusal;
import sk.realms.elite.world.Influence;

/** Desať akumov mesta: každý mení, ako mesto žije, a Argos z niektorých má úžitok. */
final class AkumasTown {
    private AkumasTown() {
    }

    /** Celé mesto sedí v lavici. Po správnej odpovedi sa pýtaš ty a na tvoju otázku odpoveď nevie. */
    static final class Governess extends Amok {
        static final int THINK = 20, SMALL = 30;

        @Override int tone() { return Echo.PUPIL; }

        @Override
        Refusal use(Here c, Aimed a) {
            c.sound(SoundEvents.BELL_BLOCK, 1.4F, 1.4F);
            if (a.who() != null) return AkumasHero.take(c, a.who(), "governess.pupil");
            if (a.player() == null) return Refusal.NO_PERSON;
            int x = 3 + c.level.getRandom().nextInt(7), y = 3 + c.level.getRandom().nextInt(7);
            Curses.ASKED.put(a.player().getUUID(), new Curses.Question(x * y, c.server.getTickCount() + THINK * 20));
            Arcana.still(a.player(), 3);
            a.player().sendSystemMessage(Component.translatable("realms_elite.akuma.governess.ask", x, y, THINK).withStyle(net.minecraft.ChatFormatting.GOLD));
            return Refusal.NONE;
        }

        @Override
        void second(Here c) {
            for (ServerPlayer p : c.level.players()) {
                Curses.Question q = Curses.ASKED.get(p.getUUID());
                if (q != null && q.until() < c.server.getTickCount()) wrong(c, p);
            }
        }

        private static void wrong(Here c, ServerPlayer p) {
            Curses.ASKED.remove(p.getUUID());
            Curses.small(p, SMALL);
            c.tell(p, "mistake");
            Arcana.sound(c.level, p.position(), SoundEvents.VILLAGER_NO, 1.2F, 0.7F);
        }

        @Override
        void heard(Here c, ServerPlayer sp, String text) {
            Curses.Question q = Curses.ASKED.get(sp.getUUID());
            if (q != null) {
                String digits = text.replaceAll("\\D", "");
                if (digits.isEmpty()) return;
                if (!digits.equals(String.valueOf(q.answer()))) {
                    wrong(c, sp);
                    return;
                }
                Curses.ASKED.remove(sp.getUUID());
                c.s.told = sp.getUUID().toString();
                c.tell(sp, "right");
            } else if (c.s.told.equals(sp.getUUID().toString()) && text.trim().endsWith("?")) {
                c.tell(sp, "unknown");
                c.halt();
            }
        }

        /** Jedna veta na tabuli, ktorej mesto uverí. */
        @Override
        void fate(Here c) {
            List<UUID> all = c.some(c.town(), 12);
            for (UUID id : all) c.devote(id, 70, 4);
            c.report("governess.board", all.size());
        }
    }

    /** Nikto nesmie ostať sám: páruje ľudí a hrdinov priviaže k sebe. Prsteň zo zlata patrí jej. */
    static final class Bride extends Amok {
        @Override
        Refusal use(Here c, Aimed a) {
            c.sound(SoundEvents.NOTE_BLOCK_BELL.value(), 1.6F, 0.8F);
            if (a.who() != null) return pair(c, a.who());
            if (a.body() == null) return Refusal.NO_TARGET;
            LivingEntity e = a.body(), other = c.level.getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(24), x -> x != e && x.isAlive() && !x.isSpectator() && !Arcana.protectedFrom(c.server, x) && !(x instanceof sk.realms.elite.world.InsectEntity))
                    .stream().min(java.util.Comparator.comparingInt((LivingEntity x) -> x instanceof ServerPlayer ? 0 : 1).thenComparingDouble(e::distanceToSqr)).orElse(c.body);
            if (other == null) return Refusal.NO_TARGET;
            Curses.tie(e, other, 30);
            if (a.player() != null) c.tell(a.player(), "tied", other.getDisplayName());
            return Refusal.NONE;
        }

        private static Refusal pair(Here c, UUID a) {
            UUID b = c.some(c.near(64), 8).stream().filter(x -> !x.equals(a)).findFirst().orElse(null);
            if (b == null) return Refusal.NO_PERSON;
            long day = c.day();
            Minds.edit(c.server, a).bond(b.toString(), c.name(b), 40, 70, day);
            Minds.edit(c.server, b).bond(a.toString(), c.name(a), 40, 70, day);
            c.feel(a, Emotion.AFFECTION, 90, 7);
            c.feel(b, Emotion.AFFECTION, 90, 7);
            Arcana.line(c.level, c.where(a).add(0, 1.2, 0), c.where(b).add(0, 1.2, 0), ParticleTypes.HEART);
            c.report("bride.pair", Folk.name(c.name(a)), Folk.name(c.name(b)));
            return Refusal.NONE;
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (!held.is(Items.GOLD_NUGGET) && !held.is(Items.GOLD_INGOT)) return false;
            if (!sp.hasInfiniteMaterials()) held.shrink(1);
            c.halt();
            return true;
        }

        @Override void fate(Here c) { for (UUID id : c.some(c.near(64), 3)) pair(c, id); }
    }

    /** Každý úder ho zväčší a bolí aj toho, kto udrel. Kto desať sekúnd neudrie, strhne z neho rozsudok. */
    static final class Martyr extends Amok {
        static final int PEACE = 10;

        @Override
        Refusal use(Here c, Aimed a) {
            c.sound(SoundEvents.CHAIN_PLACE, 1.6F, 0.5F);
            if (a.who() != null) {
                c.feel(a.who(), Emotion.INJUSTICE, 80, 5);
                c.feel(a.who(), Emotion.FEAR, 70, 5);
                c.report("martyr.sentence", Folk.name(c.name(a.who())));
                return Refusal.NONE;
            }
            if (a.body() == null) return Refusal.NO_TARGET;
            Arcana.still(a.body(), 4);
            Arcana.effect(a.body(), MobEffects.SLOWNESS, 20, 2);
            Arcana.effect(a.body(), MobEffects.WEAKNESS, 20, 0);
            if (a.player() != null) c.tell(a.player(), "pillory");
            return Refusal.NONE;
        }

        @Override
        void hurt(Here c, @Nullable LivingEntity by) {
            c.s.rest[2] = PEACE;
            if (c.s.grown < 120) c.grow(Math.min(120, c.s.grown + 12));
            c.grand();
            if (by == null || Arcana.protectedFrom(c.server, by)) return;
            by.hurtServer(c.level, c.level.damageSources().magic(), 3 + c.s.grown / 30F);
            if (by instanceof ServerPlayer p) c.tell(p, "stronger");
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (!held.isEmpty()) return false;
            if (c.s.rest[2] > 0) c.tell(sp, "wait", c.s.rest[2]);
            else c.halt();
            return true;
        }

        /** Mesto sa odvracia od svojho vládcu k tomu, koho vybral Argos. */
        @Override
        void fate(Here c) {
            List<UUID> all = c.some(c.town(), 10);
            for (UUID id : all) c.devote(id, 75, 5);
            c.feel(c.some(c.town(), 10), Emotion.ANGER, 70, 3);
            c.report("martyr.fall", all.size());
        }
    }

    /** Hlasuje sa o všetkom a kto je v menšine, do rána onemie. Porazí ju jej vlastný zahodený lístok. */
    static final class Majority extends Amok {
        @Override
        Refusal use(Here c, Aimed a) {
            c.sound(SoundEvents.BOOK_PAGE_TURN, 1.6F, 0.7F);
            if (a.player() != null) {
                Curses.gag(a.player());
                c.tell(a.player(), "muted");
                return Refusal.NONE;
            }
            if (a.who() == null) return Refusal.NO_PERSON;
            c.feel(a.who(), Emotion.FEAR, 75, 4);
            c.devote(a.who(), 70, 4);
            c.report("majority.quiet", Folk.name(c.name(a.who())));
            return Refusal.NONE;
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (!held.is(Items.PAPER)) return false;
            if (!sp.hasInfiniteMaterials()) held.shrink(1);
            c.halt();
            return true;
        }

        /** Prvý otvorený návrh v štáte dostane väčšinu; bez štátu si aspoň podmaní dav. */
        @Override
        void fate(Here c) {
            List<UUID> all = c.some(c.town(), 10);
            for (UUID id : all) c.devote(id, 65, 3);
            if (Influence.chamber != null) for (Influence.Place p : Influence.places(c.server)) for (Influence.Motion m : p.motions()) if (Influence.chamber.sway(c.server, p.name(), m.id(), true)) {
                c.report("majority.law", p.name());
                return;
            }
            c.report("majority.crowd", all.size());
        }
    }

    /** Dotyk pridá roky. Konkurencii zostarnú firmy. Porazia ho hodiny, ktoré mu niekto natiahne. */
    static final class Overtime extends Amok {
        static final int AGE = 800;

        @Override
        Refusal use(Here c, Aimed a) {
            c.sound(SoundEvents.NOTE_BLOCK_HAT.value(), 1.6F, 0.5F);
            if (a.who() != null) {
                c.feel(a.who(), Emotion.SADNESS, 75, 5);
                c.feel(a.who(), Emotion.FEAR, 60, 5);
                c.report("overtime.old", Folk.name(c.name(a.who())));
                return Refusal.NONE;
            }
            if (a.body() == null) return Refusal.NO_TARGET;
            Arcana.effect(a.body(), MobEffects.SLOWNESS, 40, 1);
            Arcana.effect(a.body(), MobEffects.WEAKNESS, 40, 1);
            Arcana.effect(a.body(), MobEffects.MINING_FATIGUE, 40, 1);
            c.level.sendParticles(ParticleTypes.ASH, a.body().getX(), a.body().getY() + 1.4, a.body().getZ(), 60, 0.4, 0.7, 0.4, 0);
            if (a.player() != null) c.tell(a.player(), "aged");
            return Refusal.NONE;
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (!held.is(Items.CLOCK)) return false;
            c.halt();
            return true;
        }

        @Override
        void fate(Here c) {
            CityMoney.Rival r = CityMoney.rivals(c.server).stream().findFirst().orElse(null);
            if (r != null && c.lord() != null) c.report("overtime.rival", r.name(), CityMoney.rob(c.server, r.id(), c.lord(), AGE, c.s.kind().tag()));
        }
    }

    /** Čo prehrá, to zopakuje. Uzná až tretiu porážku od toho, kto s ním bojoval sám. */
    static final class Rematch extends Amok {
        static final int BACK = 5, WINS = 3, RING = 16;

        @Override
        Refusal use(Here c, Aimed a) {
            if (a.who() != null) {
                c.feel(a.who(), Emotion.REVENGE, 80, 5);
                c.report("rematch.again", Folk.name(c.name(a.who())));
                return Refusal.NONE;
            }
            if (a.body() == null) return Refusal.NO_TARGET;
            if (c.body != null) c.body.setTarget(a.body());
            a.body().hurtServer(c.level, c.level.damageSources().mobAttack(c.body == null ? a.body() : c.body), 7);
            if (a.player() != null) rewind(c, a.player());
            return Refusal.NONE;
        }

        private static void rewind(Here c, ServerPlayer p) {
            Vec3 was = Curses.past(p, BACK);
            if (was != null) Arcana.move(p, was);
            Arcana.sound(c.level, p.position(), SoundEvents.PORTAL_TRIGGER, 0.6F, 2);
            c.tell(p, "back");
        }

        @Override
        void hurt(Here c, @Nullable LivingEntity by) {
            if (!(by instanceof ServerPlayer p) || c.s.rest[2] > 0) return;
            c.s.rest[2] = 10;
            c.grand();
            rewind(c, p);
        }

        @Override
        boolean beaten(Here c, @Nullable LivingEntity by) {
            if (c.body == null || !(by instanceof ServerPlayer p)) return false;
            boolean fair = c.players(RING).stream().noneMatch(x -> x != p);
            if (!p.getUUID().toString().equals(c.s.told)) c.s.count = 0;
            c.s.told = p.getUUID().toString();
            c.s.count = fair ? c.s.count + 1 : 0;
            if (c.s.count >= WINS) {
                c.tell(p, "yields");
                c.halt();
                return true;
            }
            c.body.setHealth(c.body.getMaxHealth());
            c.grand();
            if (fair) c.tell(p, "again", WINS - c.s.count);
            else c.tell(p, "unfair");
            return true;
        }

        @Override void fate(Here c) { c.feel(c.some(c.town(), 6), Emotion.REVENGE, 75, 3); }
    }

    /** Počasie sa riadi náladou. Blesk padne tam, kam ukázal pred chvíľou, a trafí aj jeho, keď tam stojí. */
    static final class Forecast extends Amok {
        @Override
        Refusal use(Here c, Aimed a) {
            if (a.who() != null) {
                c.feel(a.who(), Emotion.FEAR, 85, 4);
                c.report("forecast.fear", Folk.name(c.name(a.who())));
                return Refusal.NONE;
            }
            if (a.body() == null) return Refusal.NO_TARGET;
            Vec3 at = a.body().position();
            // Čím viac sa hrdina bojí, teda čím horšie je na tom, tým silnejší blesk.
            float fear = 8 + 10 * (1 - a.body().getHealth() / a.body().getMaxHealth());
            Arcana.ring(c.level, at, 0x8CC8F0, 2.4);
            Arcana.sound(c.level, at, SoundEvents.TRIDENT_THUNDER.value(), 0.7F, 1.8F);
            if (a.player() != null) c.tell(a.player(), "mark");
            Curses.later(c.server, 34, () -> strike(c, at, fear));
            if (c.level.canHaveWeather() && !c.level.isThundering()) c.server.setWeatherParameters(0, 20 * 240, true, true);
            return Refusal.NONE;
        }

        private static void strike(Here c, Vec3 at, float damage) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(c.level, EntitySpawnReason.TRIGGERED);
            if (bolt == null || !ReignService.reign(c.server).servants.contains(c.s)) return;
            bolt.setVisualOnly(true);
            bolt.snapTo(at);
            c.level.addFreshEntity(bolt);
            for (LivingEntity e : Arcana.around(c.level, at, 2.4, null)) e.hurtServer(c.level, c.level.damageSources().lightningBolt(), damage);
            FormEntity b = ReignService.body(c.s);
            if (b != null && b.level() == c.level && b.position().distanceTo(at) < 2.6) Sentis.halt(c.server, c.s);
        }

        @Override
        void fate(Here c) {
            List<UUID> all = c.town();
            int rain = 0;
            for (UUID id : all) if (c.mind(id).level(Emotion.FEAR, c.day()) > 30) rain++;
            boolean storm = rain * 3 > all.size();
            if (c.level.canHaveWeather()) c.server.setWeatherParameters(storm ? 0 : 20 * 600, storm ? 20 * 600 : 0, storm, storm);
            c.feel(c.some(all, 10), storm ? Emotion.FEAR : Emotion.CONTENT, 65, 2);
        }

        @Override int rest() { return 7; }
    }

    /** Doručí všetko, čo si ľudia nechali pre seba. Odíde, keď niekto doručí list jemu. */
    static final class Postscript extends Amok {
        @Override
        Refusal use(Here c, Aimed a) {
            c.sound(SoundEvents.BOOK_PAGE_TURN, 2, 0.8F);
            if (a.body() != null) c.level.sendParticles(ParticleTypes.CLOUD, a.body().getX(), a.body().getY() + 1.4, a.body().getZ(), 24, 0.6, 0.6, 0.6, 0.02);
            if (a.player() != null) {
                Arcana.still(a.player(), 6);
                Arcana.effect(a.player(), MobEffects.DARKNESS, 7, 0);
                c.tell(a.player(), "read." + c.level.getRandom().nextInt(3));
                return Refusal.NONE;
            }
            return a.who() == null ? Refusal.NO_PERSON : deliver(c, a.who());
        }

        /** List, ktorý nikdy neodoslal: tomu, na koho sa hnevá, a Argosovi do rúk. */
        static Refusal deliver(Here c, UUID from) {
            Mind.Memory m = c.mind(from).memories.stream().min(java.util.Comparator.comparingInt(x -> x.weight)).orElse(null);
            UUID to = c.some(c.near(64), 8).stream().filter(x -> !x.equals(from)).findFirst().orElse(null);
            if (to == null) return Refusal.NO_PERSON;
            Minds.happen(c.server, to, Happening.QUARREL, from.toString(), c.name(from));
            Minds.happen(c.server, from, Happening.QUARREL, to.toString(), c.name(to));
            Component secret = m == null ? Component.translatable("realms_elite.akuma.postscript.blank") : Component.translatable(m.key, Folk.name(m.who.isEmpty() ? "?" : m.who));
            c.report("postscript.letter", Folk.name(c.name(from)), Folk.name(c.name(to)), secret);
            return Refusal.NONE;
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (!held.is(Items.WRITTEN_BOOK) && !held.is(Items.WRITABLE_BOOK)) return false;
            if (!sp.hasInfiniteMaterials()) held.shrink(1);
            c.halt();
            return true;
        }

        @Override void fate(Here c) { for (UUID id : c.some(c.near(64), 3)) deliver(c, id); }
    }

    /** Zhasína svetlá a na koho padne tma, na toho ostatní zabudnú. Lampáš v ruke ho rozplynie. */
    static final class Blackout extends Amok {
        static final int LIGHTS = 60;

        @Override
        Refusal use(Here c, Aimed a) {
            Vec3 at = a.body() != null ? a.body().position() : a.who() != null ? c.where(a.who()) : c.at;
            c.sound(SoundEvents.CANDLE_EXTINGUISH, 2, 0.6F);
            snuff(c, at, 12, 90);
            if (a.player() != null) {
                Arcana.effect(a.player(), MobEffects.BLINDNESS, 8, 0);
                Arcana.effect(a.player(), MobEffects.DARKNESS, 16, 0);
                c.tell(a.player(), "dark");
                return Refusal.NONE;
            }
            if (a.who() == null) return Refusal.NONE;
            Arcana.forget(c.server, a.who(), 7);
            c.feel(a.who(), Emotion.SADNESS, 80, 5);
            c.report("blackout.forgot", Folk.name(c.name(a.who())));
            return Refusal.NONE;
        }

        /** Lampy sa zhasnú, fakle zmiznú; keď čas uplynie, svietia ako predtým. */
        private static void snuff(Here c, Vec3 at, int r, int seconds) {
            List<BlockPos> lit = new ArrayList<>();
            BlockPos mid = BlockPos.containing(at);
            for (BlockPos p : BlockPos.betweenClosed(mid.offset(-r, -4, -r), mid.offset(r, 6, r))) if (c.level.isLoaded(p) && c.level.getBlockState(p).getLightEmission(c.level, p) > 3) lit.add(p.immutable());
            int n = 0;
            for (BlockPos p : Patches.shuffled(lit, c.level)) {
                BlockState st = c.level.getBlockState(p);
                if (!st.getFluidState().isEmpty()) continue;
                BlockState off = st.hasProperty(BlockStateProperties.LIT) ? st.setValue(BlockStateProperties.LIT, false) : st.getCollisionShape(c.level, p).isEmpty() || st.is(Blocks.LANTERN) || st.is(Blocks.SOUL_LANTERN) ? Blocks.AIR.defaultBlockState() : null;
                if (off != null && Patches.put(c.level, c.s, p, off, seconds) && ++n >= LIGHTS) return;
            }
        }

        /** V tme je všade naraz. */
        @Override
        void second(Here c) {
            if (c.body == null || c.body.down() || c.s.rest[2] > 0) return;
            for (ServerPlayer p : c.players(28)) if (c.level.getBrightness(LightLayer.BLOCK, p.blockPosition()) < 4 && !c.level.isBrightOutside()) {
                c.s.rest[2] = 6;
                Vec3 behind = p.position().subtract(p.getLookAngle().multiply(2, 0, 2));
                if (c.level.noCollision(c.body, c.body.getDimensions(c.body.getPose()).makeBoundingBox(behind))) Arcana.move(c.body, behind);
                Arcana.effect(p, MobEffects.DARKNESS, 6, 0);
                return;
            }
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (!held.is(ItemTags.LANTERNS)) return false;
            c.halt();
            return true;
        }

        @Override
        void fate(Here c) {
            if (c.body != null) snuff(c, c.at, 20, 0);
            for (UUID id : c.some(c.town(), 3)) {
                Arcana.forget(c.server, id, 7);
                c.feel(id, Emotion.SADNESS, 70, 3);
            }
        }
    }

    /** Vygumuje zem pod nohami a domy prekreslí na modrý plán. Porazí ju mapa, na ktorej je pôvodné mesto. */
    static final class Blueprint extends Amok {
        @Override
        Refusal use(Here c, Aimed a) {
            c.sound(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 2, 0.7F);
            if (a.who() != null) {
                c.feel(a.who(), Emotion.ENVY, 75, 5);
                redraw(c, c.where(a.who()), 40, 240);
                c.report("blueprint.house", Folk.name(c.name(a.who())));
                return Refusal.NONE;
            }
            if (a.body() == null) return Refusal.NO_TARGET;
            BlockPos under = a.body().blockPosition().below();
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = 0; y < 5; y++) Patches.put(c.level, c.s, under.offset(x, -y, z), Blocks.AIR.defaultBlockState(), 12);
            if (a.player() != null) c.tell(a.player(), "erased");
            return Refusal.NONE;
        }

        /** Steny domu sa zmenia na čiary výkresu. */
        private static void redraw(Here c, Vec3 at, int limit, int seconds) {
            List<BlockPos> walls = new ArrayList<>();
            BlockPos mid = BlockPos.containing(at);
            for (BlockPos p : BlockPos.betweenClosed(mid.offset(-8, 0, -8), mid.offset(8, 7, 8))) {
                if (!c.level.isLoaded(p)) continue;
                BlockState st = c.level.getBlockState(p);
                if (st.isCollisionShapeFullBlock(c.level, p) && !st.is(net.minecraft.tags.BlockTags.DIRT) && !st.is(net.minecraft.tags.BlockTags.LEAVES)) walls.add(p.immutable());
            }
            int n = 0;
            for (BlockPos p : Patches.shuffled(walls, c.level)) if (Patches.put(c.level, c.s, p, Blocks.BLUE_CONCRETE.defaultBlockState(), seconds) && ++n >= limit) return;
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (!held.is(Items.MAP) && !held.is(Items.FILLED_MAP)) return false;
            if (!sp.hasInfiniteMaterials()) held.shrink(1);
            c.halt();
            return true;
        }

        @Override
        void fate(Here c) {
            if (c.body != null) redraw(c, c.at, 160, 0);
            c.feel(c.some(c.town(), 5), Emotion.FRUSTRATION, 70, 3);
        }
    }
}
