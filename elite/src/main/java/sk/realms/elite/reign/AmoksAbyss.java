package sk.realms.elite.reign;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.MindEvent;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Reign.Note;
import sk.realms.elite.core.Reign.Refusal;
import sk.realms.elite.core.Reign.Servant;

/** Amoky, ktoré majú vlastný svet: Red Moon s mesiacom a Devourer s bruchom ({@link Abyss}). */
final class AmoksAbyss {
    private AmoksAbyss() {
    }

    /** Vznáša sa pri Argosovi ako lampáš. Na lusknutie narastie nad mestom a kto nemá nad hlavou strechu, ocitne sa na ňom. Slabinu nemá. */
    static final class RedMoon extends Amok {
        /** Kým sprevádza, je malý. */
        static final int SMALL = -65, BIG = 1100, RANGE = 32;
        /** O koľko percent denne tam ľudia strácajú rozum. */
        static final int MADNESS = 25;

        @Override
        Refusal use(Here c, Aimed a) {
            // Ukázaného vezme hneď a sám ostane pri Argosovi; bez cieľa narastie nad krajinu a vezme všetkých pod holým nebom.
            if (a.player() != null && a.body() != null) return Abyss.enter(c, a.player(), false) ? Refusal.NONE : Refusal.BUSY;
            if (a.who() != null) return c.hold(a.who()) == null ? Refusal.TAKEN : Refusal.NONE;
            if (a.body() instanceof net.minecraft.world.entity.Mob m && Beasts.is(m)) {
                if (c.hold(m) == null) Beasts.wipe(m, c.body);
                return Refusal.NONE;
            }
            // Kým ešte berie, ďalšie lusknutie ho nespomalí.
            if (c.s.count > 2) return Refusal.NONE;
            c.s.count = 4;
            Vec3 over = a.body() != null ? a.body().position() : a.who() != null ? c.where(a.who()) : c.at;
            c.s.spot = new int[] {(int) Math.floor(over.x), (int) Math.floor(over.y), (int) Math.floor(over.z)};
            c.grow(BIG);
            c.scene(Prop.SNAP, over.add(0, 1, 0), 0);
            for (ServerPlayer p : c.level.players()) if (p.position().distanceToSqr(over) < 96 * 96) Arcana.sound(c.level, p.position(), SoundEvents.BELL_RESONATE, 1.4F, 0.5F);
            return Refusal.NONE;
        }

        private void take(Here c) {
            Here there = new Here(c.server, c.s, null, c.level) ;
            Vec3 over = c.s.spot == null ? c.at : new Vec3(c.s.spot[0] + 0.5, c.s.spot[1], c.s.spot[2] + 0.5);
            int n = 0;
            for (UUID id : there.near(RANGE + over.distanceTo(there.at))) {
                Vec3 at = there.where(id);
                if (at.distanceToSqr(over) > RANGE * RANGE || !open(c.level, at) || there.hold(id) == null) continue;
                n++;
            }
            for (net.minecraft.world.entity.Mob m : Beasts.near(c.level, over, RANGE)) {
                if (!open(c.level, m.position())) continue;
                n++;
                if (c.hold(m) == null) Beasts.wipe(m, c.body);
            }
            for (ServerPlayer p : List.copyOf(c.level.players())) {
                if (p.position().distanceToSqr(over) > RANGE * RANGE || !p.isAlive() || p.isSpectator() || p.isCreative() || Arcana.protectedFrom(c.server, p) || !open(c.level, p.position())) continue;
                if (Abyss.enter(c, p, false)) n++;
            }
            c.report("red_moon.took", n);
        }

        private static boolean open(ServerLevel level, Vec3 at) {
            BlockPos p = BlockPos.containing(at.x, at.y + 1.8, at.z);
            return !level.isLoaded(p) || level.canSeeSky(p);
        }

        @Override
        void second(Here c) {
            if (c.s.count <= 0) return;
            c.s.count--;
            if (c.s.count == 2) take(c);
            if (c.s.count == 0) c.grow(SMALL);
            c.dirty();
        }

        /** Pláva pri tom, koho sprevádza, alebo visí tam, kde ho nechal; veľký stojí nad mestom. */
        @Override
        void tick(Here c) {
            Vec3 to;
            ServerPlayer lord = ReignService.master(c.server, c.s);
            if (c.s.count > 0 && c.s.spot != null) to = new Vec3(c.s.spot[0] + 0.5, c.s.spot[1] + 22, c.s.spot[2] + 0.5);
            else if (c.s.command() == Reign.Order.FOLLOW && lord != null) {
                if (lord.level() != c.level) {
                    ReignService.remove(c.s, false);
                    ReignService.at(c.s, lord.level(), lord.position().add(1, 1, 1));
                    return;
                }
                Vec3 side = Vec3.directionFromRotation(0, lord.getYRot() + 115);
                to = lord.position().add(side.scale(1.3)).add(0, 1.35 + Math.sin(lord.tickCount / 18.0) * 0.12, 0);
            } else to = new Vec3(c.s.px, c.s.py + 1.6, c.s.pz);
            Vec3 way = to.subtract(c.at);
            if (way.lengthSqr() > 64 * 64) c.body.teleportTo(to.x, to.y, to.z);
            else {
                Vec3 v = way.scale(c.s.count > 0 ? 0.09 : 0.22);
                c.body.setDeltaMovement(v.length() > 1.6 ? v.normalize().scale(1.6) : v);
            }
            c.body.hurtMarked = true;
        }

        @Override
        void day(Here c) {
            for (Note n : c.s.notes) if (n.held && !n.player && !n.wild()) {
                n.n = Math.min(100, n.n + MADNESS);
                c.feel(UUID.fromString(n.id), Emotion.FEAR, 40 + n.n / 2, 3);
            }
        }

        /** S údelom si každú noc vezme štyroch ľudí, nech je kdekoľvek. */
        @Override
        void fate(Here c) {
            int n = 0;
            for (UUID id : c.some(c.town(), 12)) if (n < 4 && c.hold(id) != null) n++;
            for (net.minecraft.world.entity.Mob m : c.beasts(64)) if (n < 4 && c.hold(m) != null) n++;
            c.report("red_moon.took", n);
        }

        /** Oblivion: koho práve drží, ten nikdy nebol. */
        @Override
        Refusal reckon(Here c) {
            if (c.s.holds() == 0) return Refusal.EMPTY;
            erase(c, null);
            return Refusal.NONE;
        }

        static void erase(Here c, @Nullable Note only) {
            int n = 0;
            for (Note x : only == null ? List.copyOf(c.s.notes) : List.of(only)) {
                if (!x.held) continue;
                n++;
                if (x.wild()) {
                    c.s.notes.remove(x);
                    Props.dissolve(c.s.id + "/" + x.id);
                } else if (x.player) {
                    c.s.notes.remove(x);
                    Abyss.erase(c.server, UUID.fromString(x.id));
                } else {
                    Props.dissolve(c.s.id + "/" + x.id);
                    c.end(UUID.fromString(x.id), MindEvent.Kind.ERASED);
                }
            }
            c.scene(Prop.ERASE, c.at.add(0, 1, 0), 0);
            Abyss.quake(c.server, c.s);
            c.report("red_moon.erased", n);
            c.dirty();
        }

        /** Kto sa vrátil z mesiaca, ostane poznačený podľa toho, ako dlho tam bol. */
        static void scar(Here c, Note n) {
            if (n.n <= 0 || n.player || n.wild()) return;
            UUID id = UUID.fromString(n.id);
            c.feel(id, Emotion.FEAR, Math.min(100, 30 + n.n * 7 / 10), n.n / 12 + 1);
            if (n.n >= 75) c.feel(id, Emotion.SADNESS, 70, 5);
        }

        @Override boolean alone() { return true; }
        /** Argos s ním smie luskať, ako rýchlo chce. */
        @Override int rest() { return 0; }
    }

    /** Papuľa na nohách: jazykom si pritiahne človeka a nesie ho v bruchu, na ukázanom mieste ohlodá dom. Kto mu z brucha vezme pierko, zastaví ho. */
    static final class Devourer extends Amok {
        /** Po toľkých dňoch v bruchu z človeka nič neostane. */
        static final int DISSOLVE = 7;
        private static final String BITE = "bite";

        @Override
        Refusal use(Here c, Aimed a) {
            if (a.nobody()) {
                if (c.s.spot == null || c.body == null) return Refusal.NO_TARGET;
                c.s.told = BITE;
                c.s.count = 0;
                return Refusal.NONE;
            }
            c.sound(SoundEvents.FROG_TONGUE, 2, 0.5F);
            c.sound(SoundEvents.FROG_EAT, 2, 0.5F);
            if (a.player() != null) return Abyss.enter(c, a.player(), false) ? Refusal.NONE : Refusal.BUSY;
            if (a.who() != null) {
                if (c.hold(a.who()) == null) return Refusal.TAKEN;
                c.report("devourer.ate", sk.realms.economy.mind.Folk.name(c.name(a.who())));
                return Refusal.NONE;
            }
            if (!(a.body() instanceof net.minecraft.world.entity.Mob m) || !Beasts.is(m)) return Refusal.NO_TARGET;
            if (c.hold(m) == null) Beasts.wipe(m, c.body);
            // Z každého sústa trochu narastie.
            if (c.s.grown < 60) c.grow(c.s.grown + 5);
            return Refusal.NONE;
        }

        /** Je stále hladný: keď práve nič nerobí, sám si vezme najbližšie nebezpečné zviera alebo príšeru. */
        @Override
        void second(Here c) {
            if (c.body == null || c.s.driven || c.s.down > 0 || c.s.rest[0] > 0 || c.s.command().aims() || c.s.told.equals(BITE) || c.server.getTickCount() % 80 >= 20) return;
            for (net.minecraft.world.entity.Mob m : c.beasts(16)) if (m instanceof net.minecraft.world.entity.monster.Enemy && c.body.hasLineOfSight(m)) {
                Sentis.trial(c.server, c.s, m);
                return;
            }
        }

        @Override boolean spots() { return true; }
        @Override boolean moves(Servant s) { return s.told.equals(BITE); }

        /** Dom ohlodáva po kúskoch od miesta, na ktoré ukázal Argos. */
        @Override
        void tick(Here c) {
            if (!c.s.told.equals(BITE) || c.s.spot == null) return;
            BlockPos spot = new BlockPos(c.s.spot[0], c.s.spot[1], c.s.spot[2]);
            Vec3 to = Vec3.atBottomCenterOf(spot);
            if (c.at.multiply(1, 0, 1).distanceToSqr(to.multiply(1, 0, 1)) > 7 * 7) {
                if (c.body.tickCount % 10 == 0) ReignService.walk(c.body, to, 1.3);
                return;
            }
            if (c.body.tickCount % 16 != 0) return;
            c.body.getNavigation().stop();
            c.body.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, to);
            c.swing();
            int r = 2 + c.s.grown / 40, bites = 0;
            List<BlockPos> all = new ArrayList<>();
            // Keď tam nestojí nič, zahryzne sa do zeme.
            int low = AmoksWild.empty(c.level, c.body, spot, r) ? -r : 0;
            for (BlockPos p : BlockPos.betweenClosed(spot.offset(-r - 1, low, -r - 1), spot.offset(r + 1, r * 2, r + 1))) if (AmoksWild.breakable(c.level, c.body, p) && !c.level.getBlockState(p).getCollisionShape(c.level, p).isEmpty()) all.add(p.immutable());
            all.sort(java.util.Comparator.comparingDouble(p -> p.distToCenterSqr(c.at.add(0, 1, 0))));
            for (BlockPos p : all) {
                if (bites++ >= 9) break;
                Ruins.smash(c.level, p, c.s, c.body);
            }
            c.sound(SoundEvents.RAVAGER_ATTACK, 1.6F, 0.6F);
            if (bites == 0 || ++c.s.count >= 12) {
                c.s.told = "";
                c.s.spot = null;
                c.s.count = 0;
            }
            c.dirty();
        }

        /** Koho strávi, ten je mŕtvy; za každú noc s plným bruchom narastie. */
        @Override
        void day(Here c) {
            for (Note n : List.copyOf(c.s.notes)) if (n.held && !n.player && ++n.n >= DISSOLVE) {
                if (n.wild()) {
                    c.s.notes.remove(n);
                    Props.dissolve(c.s.id + "/" + n.id);
                    continue;
                }
                String name = n.name;
                if (c.end(UUID.fromString(n.id), MindEvent.Kind.KILLED)) c.report("devourer.gone", sk.realms.economy.mind.Folk.name(name));
            }
            if (c.s.holds() > 0 && c.s.grown < 120) c.grow(c.s.grown + 15);
        }

        @Override
        void fate(Here c) {
            for (net.minecraft.world.entity.Mob m : c.beasts(48)) if (c.hold(m) != null) break;
            for (UUID id : c.some(c.near(64), 1)) if (c.hold(id) != null) c.report("devourer.ate", sk.realms.economy.mind.Folk.name(c.name(id)));
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, net.minecraft.world.item.ItemStack held) {
            // Do papule sa dá vojsť aj z vlastnej vôle: inak sa k pierku nedostane nikto.
            if (!sp.isShiftKeyDown()) return false;
            return Abyss.enter(c, sp, false);
        }

        @Override
        void release(Here c) {
            c.s.grown = 0;
            if (c.body != null) c.level.sendParticles(ParticleTypes.ITEM_SLIME, c.at.x, c.at.y + 1, c.at.z, 40, 1, 0.8, 1, 0.1);
        }
    }

    static boolean living(@Nullable LivingEntity e) { return e != null && e.isAlive(); }
}
