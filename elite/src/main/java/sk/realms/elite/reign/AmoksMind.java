package sk.realms.elite.reign;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.api.CityMoney;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Happening;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.MindEvent;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Trait;
import sk.realms.elite.core.Flock;
import sk.realms.elite.core.Reign.Note;
import sk.realms.elite.core.Reign.Refusal;
import sk.realms.elite.core.Reign.Servant;
import sk.realms.elite.necro.NecroArmy;

/** Amoky, ktoré pracujú s tým, čo ľudia cítia a kým sú: Sentidouble, Muse, Idol, Saint, Widow a Theatre. */
final class AmoksMind {
    private AmoksMind() {
    }

    /** Vezme si podobu, dom aj život človeka a pravý zatiaľ spí v kukle. Prezradí ho len to, keď kuklu niekto rozbije. */
    static final class Sentidouble extends Amok {
        @Override
        Refusal use(Here c, Aimed a) {
            if (a.player() != null) return Refusal.PLAYER;
            if (a.who() == null) return Refusal.NO_TARGET;
            if (a.who().toString().equals(c.s.told)) return Refusal.BUSY;
            ServerPlayer lord = ReignService.founder(c.server);
            Folk.Face face = Folk.face(c.server, a.who());
            Folk.Person p = Folk.find(c.server, a.who());
            if (lord == null || p == null) return Refusal.NO_PERSON;
            if (face == null) return Refusal.NO_PERSON;
            Vec3 at = c.where(a.who());
            leave(c);
            Flock.Cell cell = Plumes.cell(c.server, lord, a.who(), c.s.id, at.add(1.2, 0, 1.2), c.level);
            if (cell == null) return Refusal.TAKEN;
            c.s.told = a.who().toString();
            c.s.toldName = p.name();
            c.s.look = face.look();
            c.s.stage = Math.max(1, sk.realms.economy.people.Life.stage(face.age()));
            dress(c);
            c.report("sentidouble.is", Folk.name(p.name()));
            return Refusal.NONE;
        }

        /** V cudzej koži má iné telo: staré zmizne a nové vznikne na tom istom mieste. */
        private static void dress(Here c) {
            if (c.body == null) return;
            ReignService.remove(c.s, false);
            ReignService.embody(c.server, c.s);
        }

        /** Oči mu občas zažiaria na modro; kto sa díva, ten vie. */
        @Override
        void second(Here c) {
            if (c.body != null && !c.s.told.isEmpty() && c.body.tickCount % 60 < 20) c.level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(ReignService.BLUE, 0.5F), c.at.x, c.body.getEyeY(), c.at.z, 3, 0.12, 0.02, 0.12, 0);
        }

        private static void leave(Here c) {
            Plumes.uncell(c.server, c.s.id);
            boolean was = !c.s.told.isEmpty();
            c.s.told = c.s.toldName = "";
            c.s.look = 0;
            if (was) dress(c);
        }

        /** V cudzej koži upevňuje oddanosť k Argosovi a donesie jedno tajomstvo denne. */
        @Override
        void fate(Here c) {
            if (c.s.told.isEmpty()) return;
            List<UUID> all = c.some(c.near(64), 5);
            for (UUID id : all) c.devote(id, 70, 7);
            for (UUID id : all) {
                Mind.Feeling f = c.mind(id).felt(c.day()).stream().filter(x -> x.emotion != Emotion.LOYALTY).max(java.util.Comparator.comparingDouble(x -> x.at(c.day()))).orElse(null);
                if (f == null) continue;
                c.report("sentidouble.secret", Folk.name(c.name(id)), net.minecraft.network.chat.Component.translatable(f.emotion.key()));
                return;
            }
        }

        @Override void release(Here c) { leave(c); }
    }

    /** Maľuje portréty. Kto je na plátne, zo sveta za sedem dní vybledne; Argos cez plátno za ním prejde. Kto portrét vráti maľovanému, amoka zastaví. */
    static final class Muse extends Amok {
        static final int FADE = 7;

        @Override
        Refusal use(Here c, Aimed a) {
            String id = a.player() != null ? a.player().getUUID().toString() : a.who() == null ? "" : a.who().toString();
            if (id.isEmpty()) return Refusal.NO_TARGET;
            if (c.s.note(id) != null) return Refusal.TAKEN;
            String name = a.player() != null ? a.player().getGameProfile().name() : c.name(a.who());
            Note n = c.s.mark(id, name);
            n.player = a.player() != null;
            if (a.player() != null) Arcana.effect(a.player(), MobEffects.WEAKNESS, 120, 1);
            else {
                Vec3 at = c.where(a.who());
                n.x = at.x;
                n.y = at.y;
                n.z = at.z;
                n.level = ReignService.id(c.level);
                c.feel(a.who(), Emotion.SADNESS, 45, FADE);
            }
            ServerPlayer to = ReignService.master(c.server, c.s);
            if (to == null) to = ReignService.founder(c.server);
            if (to != null) ReignService.give(to, PortraitItem.create(c.s.id, id, name));
            c.sound(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 1, 0.8F);
            c.report("muse.painted", Folk.name(name));
            return Refusal.NONE;
        }

        @Override
        void day(Here c) {
            for (Note n : List.copyOf(c.s.notes)) {
                if (n.held) continue;
                if (n.player) {
                    ServerPlayer p = c.server.getPlayerList().getPlayer(UUID.fromString(n.id));
                    if (p != null) Arcana.effect(p, MobEffects.WEAKNESS, 600, Math.min(2, n.n++));
                    if (n.n >= FADE) c.s.notes.remove(n);
                    continue;
                }
                UUID id = UUID.fromString(n.id);
                if (Folk.find(c.server, id) == null) c.s.notes.remove(n);
                else if (++n.n >= FADE && c.hold(id) != null) c.report("muse.faded", Folk.name(n.name));
                else c.feel(id, Emotion.SADNESS, 40 + n.n * 7, 2);
            }
        }

        @Override
        void fate(Here c) {
            for (UUID id : c.some(c.near(96), 1)) use(c, new Aimed(null, id, null));
        }

        /** Klik s portrétom v ruke. */
        static void portrait(ServerPlayer sp, ItemStack stack, net.minecraft.world.entity.@Nullable Entity on) {
            Servant s = ReignService.reign(sp.level().getServer()).servant(PortraitItem.servant(stack));
            Note n = s == null ? null : s.note(PortraitItem.person(stack));
            Here c = n == null || s.halted ? null : Here.of(sp.level().getServer(), s);
            if (c == null) {
                Amok.say(sp, "muse.plain");
                return;
            }
            if (sk.realms.elite.world.EliteService.founder(sp)) {
                UUID id = UUID.fromString(n.id);
                ServerPlayer p = c.server.getPlayerList().getPlayer(id);
                Folk.Where w = p != null || n.held ? null : Folk.where(c.server, id);
                ServerLevel level = p != null ? p.level() : w != null ? c.server.getLevel(w.level()) : ReignService.level(c.server, n.level);
                Vec3 at = p != null ? p.position() : w == null ? new Vec3(n.x, n.y, n.z) : w.body() != null ? w.body().position() : Vec3.atBottomCenterOf(w.pos());
                if (level != null) sk.realms.elite.astral.AstralService.go(sp, level, at.add(1, 0.1, 0), sp.getYRot());
                return;
            }
            boolean his = on != null && n.id.equals((on instanceof ServerPlayer x ? x.getUUID() : String.valueOf(Folk.of(on))).toString()) || n.id.equals(sp.getUUID().toString());
            // Vyblednutého už nikto nestretne, jeho portrét stačí roztrhať.
            if (!his && !n.held) {
                Amok.say(sp, "muse.return", Folk.name(n.name));
                return;
            }
            stack.setCount(0);
            c.halt();
        }
    }

    /** Celé mesto chce vyzerať ako Idol. Každá kópia jej pridá moc a peniaze. Keď sa na ňu jeden deň nikto nepozrie, zhasne. */
    static final class Idol extends Amok {
        @Override
        Refusal use(Here c, Aimed a) {
            if (c.s.look == 0) c.s.look = sk.realms.economy.people.Person.lookOf(c.s.uuid(), true);
            int n = 0;
            for (UUID id : c.near(16 + 2 * c.s.notes.size())) {
                if (n >= 6 || c.s.notes.size() >= 64 || c.s.note(id.toString()) != null) continue;
                c.s.mark(id.toString(), c.name(id));
                c.devote(id, 60, 14);
                c.feel(id, Emotion.AMBITION, 70, 7);
                redress(c, id);
                n++;
            }
            for (ServerPlayer p : c.players(24)) Arcana.effect(p, MobEffects.GLOWING, 20, 0);
            if (n == 0) return Refusal.NO_PERSON;
            c.report("idol.copies", c.s.notes.size());
            return Refusal.NONE;
        }

        /** Telo si novú tvár vezme samo, keď sa znova objaví. */
        private static void redress(Here c, UUID id) {
            Folk.Where w = Folk.where(c.server, id);
            if (w != null && w.body() != null && !(w.body() instanceof net.minecraft.world.entity.player.Player)) c.level.sendParticles(ParticleTypes.END_ROD, w.body().getX(), w.body().getY() + 1.4, w.body().getZ(), 14, 0.3, 0.4, 0.3, 0.03);
        }

        /** Tvár, ktorú človek nosí namiesto svojej; −1 = svoju. */
        static int face(net.minecraft.server.MinecraftServer server, UUID id) {
            Servant s = ReignService.reign(server).of(sk.realms.elite.core.Senti.IDOL);
            return s == null || s.halted || s.look == 0 || s.note(id.toString()) == null ? -1 : s.look;
        }

        @Override
        void second(Here c) {
            boolean seen = c.level.players().stream().anyMatch(p -> !p.isSpectator() && p.distanceToSqr(c.at) < 24 * 24) || !c.near(24).isEmpty();
            c.s.count = seen ? 1 : c.s.count;
        }

        @Override
        void day(Here c) {
            c.s.notes.removeIf(n -> Folk.find(c.server, UUID.fromString(n.id)) == null);
            if (!c.s.notes.isEmpty() && c.lord() != null) CityMoney.bill(c.server, c.lord(), 10L * c.s.notes.size(), "realms_elite.senti.idol");
            if (c.s.count == 0) c.halt();
            c.s.count = 0;
        }

        @Override void fate(Here c) { use(c, Aimed.NOBODY); }
    }

    /** Odpustí ľuďom všetko zlé a za odpustenie mu ostanú dlžní jeden cit, ktorý si Argos vyberie v okne. Dar bez protihodnoty ho zničí. */
    static final class Saint extends Amok {
        static final int DEBTS = 64;

        @Override
        Refusal use(Here c, Aimed a) {
            int n = 0;
            for (UUID id : c.near(24)) {
                if (n >= 12 || c.s.notes.size() >= DEBTS && c.s.note(id.toString()) == null) break;
                absolve(c, id);
                n++;
            }
            for (ServerPlayer p : c.players(12)) {
                p.heal(p.getMaxHealth());
                p.removeAllEffects();
                Amok.say(p, "saint.blessed");
                c.s.mark(p.getUUID().toString(), p.getGameProfile().name()).player = true;
                n++;
            }
            if (n == 0) return Refusal.NO_PERSON;
            Arcana.ring(c.level, c.at, 0xF4E3A0, 4);
            c.report("saint.owed", c.s.notes.size());
            return Refusal.NONE;
        }

        private static void absolve(Here c, UUID id) {
            Mind m = Minds.edit(c.server, id);
            m.feelings.removeIf(f -> !f.emotion.good && !f.held(c.day()));
            c.feel(id, Emotion.CONTENT, 60, 3);
            c.s.mark(id.toString(), c.name(id)).n++;
        }

        /** Vyberie dlh: všetci dlžníci naraz pocítia, čo chce Argos. */
        static Refusal collect(Here c, Emotion e) {
            if (c.s.notes.isEmpty()) return Refusal.EMPTY;
            for (Note n : c.s.notes) {
                if (!n.player) {
                    UUID id = UUID.fromString(n.id);
                    if (e == Emotion.LOYALTY) c.devote(id, 100, 7);
                    else c.feel(id, e, 100, 7);
                    continue;
                }
                ServerPlayer p = c.server.getPlayerList().getPlayer(UUID.fromString(n.id));
                if (p == null) continue;
                if (e.good) Arcana.effect(p, MobEffects.HERO_OF_THE_VILLAGE, 60, 0);
                else Arcana.effect(p, e == Emotion.FEAR ? MobEffects.DARKNESS : MobEffects.WEAKNESS, 60, 1);
            }
            c.report("saint.collected", c.s.notes.size(), net.minecraft.network.chat.Component.translatable(e.key()));
            c.s.notes.clear();
            c.dirty();
            return Refusal.NONE;
        }

        @Override
        void fate(Here c) {
            for (UUID id : c.some(c.town(), 8)) if (c.s.notes.size() < DEBTS) absolve(c, id);
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (held.isEmpty()) return false;
            held.consume(1, sp);
            Amok.say(sp, "saint.gift");
            c.halt();
            return true;
        }
    }

    /** Privedie mŕtvych tým, čo za nimi smútia, a tí jej za to dajú svoju vernosť. Kto nahlas povie zbohom, pustí ich všetkých. */
    static final class Widow extends Amok {
        private static final Set<String> BYE = Set.of("zbohom", "dovidenia", "goodbye", "farewell");

        @Override int tone() { return Echo.GHOST; }

        @Override
        Refusal use(Here c, Aimed a) {
            int n = haunt(c, c.near(48), 6);
            if (NecroArmy.loaded().stream().anyMatch(m -> m.level() == c.level && m.distanceToSqr(c.at) < 24 * 24)) {
                NecroArmy.recallAll(c.server);
                c.report("widow.soldiers");
            }
            for (ServerPlayer p : c.players(20)) Arcana.effect(p, MobEffects.SLOWNESS, 10, 1);
            c.report("widow.ghosts", n);
            c.sound(SoundEvents.SOUL_ESCAPE.value(), 3, 0.6F);
            return Refusal.NONE;
        }

        private static int haunt(Here c, List<UUID> all, int most) {
            int n = 0;
            for (UUID id : all) {
                Mind.Memory loss = c.mind(id).memories.stream().filter(m -> m.key.equals(Happening.LOSS.key()) && !m.about.isEmpty() && c.s.note(m.about) == null).findFirst().orElse(null);
                if (loss == null || n >= most) {
                    c.feel(id, Emotion.SADNESS, 55, 3);
                    continue;
                }
                Vec3 at = c.where(id);
                Note g = c.s.mark(loss.about, loss.who);
                g.level = ReignService.id(c.level);
                g.x = at.x + 1.2;
                g.y = at.y;
                g.z = at.z;
                c.feel(id, Emotion.AFFECTION, 85, 6);
                c.devote(id, 90, 10);
                n++;
            }
            c.dirty();
            return n;
        }

        @Override void fate(Here c) { haunt(c, c.some(c.town(), 8), 3); }

        @Override
        void heard(Here c, ServerPlayer sp, String text) {
            for (String w : Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "").split("[^a-z]+")) if (BYE.contains(w)) {
                c.halt();
                return;
            }
        }
    }

    /** Živé javisko. Čo na ňom dvaja zahrajú, to sa im potom stane. Predstavenie zničí ten, kto udrie herca. */
    static final class Theatre extends Amok {
        /** Hry v poradí, v akom sú v okne. */
        static final int LOVE = 0, BETRAYAL = 1, DUEL = 2, FAREWELL = 3, PLAYS = 4, LONG = 32;
        /** O koľko narastie, kým sa hrá: javisko je potom pre skutočných ľudí. */
        static final int STAGE = 320, SEATS = 24;
        /** Koľko sekúnd od začiatku sa hovorí ktorá veta; opona ide hore v druhej a dole štyri sekundy pred koncom. */
        private static final int[] LINES = {4, 8, 12, 16, 20, 24};
        private static final int OPEN = 2, BOW = 5, SHUT = 2;

        @Override Refusal use(Here c, Aimed a) { return play(c, c.level.getRandom().nextInt(PLAYS)); }

        static Refusal play(Here c, int kind) {
            if (c.s.halted) return Refusal.HALTED;
            if (c.s.count > 0) return Refusal.BUSY;
            List<UUID> cast = c.near(64);
            cast.removeIf(id -> {
                Folk.Person p = Folk.find(c.server, id);
                return p == null || !p.adult();
            });
            if (cast.size() < 2) return Refusal.NO_PERSON;
            cast = new ArrayList<>(cast.subList(0, Math.min(8, cast.size())));
            java.util.Collections.shuffle(cast);
            c.s.notes.clear();
            for (int i = 0; i < 2; i++) {
                Note n = c.s.mark(cast.get(i).toString(), c.name(cast.get(i)));
                n.n = i;
                n.level = ReignService.id(c.level);
                Vec3 at = mark(c, i, i == 0 ? -1.6 : 1.6, 0);
                n.x = at.x;
                n.y = at.y;
                n.z = at.z;
            }
            c.grow(STAGE);
            if (c.body != null) c.body.show(CLOSED, 0);
            c.scene(Prop.SNAP, c.at.add(0, 1, 0), 0);
            c.sound(SoundEvents.BELL_BLOCK, 1.6F, 1.4F);
            c.s.count = LONG;
            c.s.told = Integer.toString(kind);
            c.report("theatre.play." + kind, Folk.name(c.s.notes.get(0).name), Folk.name(c.s.notes.get(1).name));
            c.swing();
            c.dirty();
            return Refusal.NONE;
        }

        /** Podoba tela: malé divadlo, veľké so zdvihnutou oponou, veľké so zatiahnutou. */
        static final int IDLE = 0, SHOWN = 1, CLOSED = 2;

        /** Miesto na javisku: {@code x} od stredu doľava alebo doprava, {@code front} k divákom. */
        private static Vec3 mark(Here c, int who, double x, double front) {
            float yaw = c.body == null ? 0 : c.body.getYRot();
            return c.at.add(Vec3.directionFromRotation(0, yaw + 90).scale(x)).add(Vec3.directionFromRotation(0, yaw).scale(front - 0.7)).add(0, 1.02, 0);
        }

        /** Kde má kto v ktorej sekunde stáť. */
        private static Vec3 place(Here c, int kind, int who, int t) {
            double side = who == 0 ? -1 : 1, far = 1.6, front = 0;
            if (t >= LONG - BOW) {
                far = 0.9;
                front = 0.9;
            } else switch (kind) {
                case LOVE -> far = Math.max(0.42, 2 - t * 0.075);
                case BETRAYAL -> {
                    far = t < 18 ? 0.6 : who == 0 ? 2 : 0.5;
                    front = who == 1 && t >= 13 && t < 18 ? -0.8 : 0;
                }
                case DUEL -> {
                    double turn = t * 0.8;
                    far = Math.abs(1.1 + 0.6 * Math.cos(turn));
                    front = side * 0.5 * Math.sin(turn);
                }
                default -> far = t < 9 ? 0.45 : Math.min(2.3, 0.45 + (t - 9) * (who == 0 ? 0.06 : 0.14));
            }
            return mark(c, who, side * far, front);
        }

        /** Herci chodia po javisku celý čas, nie skokom raz za sekundu. */
        @Override
        void tick(Here c) {
            if (c.s.count <= 0 || c.s.notes.size() < 2) return;
            int kind = kind(c), t = LONG - c.s.count;
            for (int i = 0; i < 2; i++) {
                Echo e = Props.echo(c, c.s.notes.get(i));
                if (e == null) continue;
                Vec3 to = place(c, kind, i, t), way = to.subtract(e.position());
                double step = kind == DUEL ? 0.12 : 0.06;
                Vec3 next = way.length() < step ? to : e.position().add(way.normalize().scale(step));
                e.setPos(next.x, to.y, next.z);
                float yaw;
                if (t < OPEN || t >= LONG - BOW) yaw = c.body.getYRot();
                else {
                    Echo other = Props.echo(c, c.s.notes.get(1 - i));
                    Vec3 look = other == null ? way : other.position().subtract(e.position());
                    if (kind == FAREWELL && t > 12 && i == 1) look = look.scale(-1);
                    yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
                }
                e.setYRot(yaw);
                e.setYBodyRot(yaw);
                e.setYHeadRot(yaw);
                e.setPose(t >= LONG - BOW + 1 && t < LONG - 2 && c.level.getGameTime() % 40 < 22 ? net.minecraft.world.entity.Pose.CROUCHING : net.minecraft.world.entity.Pose.STANDING);
            }
        }

        private static int kind(Here c) { return c.s.told.isEmpty() ? 0 : Integer.parseInt(c.s.told); }

        /** Predstavenie: opona, šesť viet, gestá, poklona a potlesk. Ľudia z okolia si prídu sadnúť pred javisko. */
        @Override
        void second(Here c) {
            if (c.s.count <= 0) return;
            int kind = kind(c), t = LONG - c.s.count;
            Echo a = Props.echo(c, c.s.notes.isEmpty() ? null : c.s.notes.get(0)), b = Props.echo(c, c.s.notes.size() < 2 ? null : c.s.notes.get(1));
            if (c.body != null) {
                if (t == OPEN) {
                    c.body.show(SHOWN, 0);
                    c.sound(SoundEvents.WOOL_PLACE, 1.6F, 0.5F);
                    c.swing();
                }
                if (t == LONG - SHUT) {
                    c.body.show(CLOSED, 0);
                    c.sound(SoundEvents.WOOL_PLACE, 1.6F, 0.5F);
                }
                audience(c, t);
            }
            for (int i = 0; i < LINES.length; i++) if (LINES[i] == t && c.s.notes.size() == 2) {
                Echo who = i % 2 == 0 ? a : b;
                if (who != null) who.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
                for (ServerPlayer p : c.players(36)) p.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("realms_elite.senti.theatre.line", Folk.name(c.s.notes.get(i % 2).name), net.minecraft.network.chat.Component.translatable("realms_elite.senti.theatre.line." + kind + "." + i)));
            }
            if (a != null && b != null && t > OPEN && t < LONG - BOW) {
                Vec3 mid = a.position().add(b.position()).scale(0.5);
                if (kind == DUEL || kind == BETRAYAL && t >= 16 && t < 20) {
                    (t % 2 == 0 ? a : b).swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
                    c.level.sendParticles(ParticleTypes.CRIT, mid.x, mid.y + 1.2, mid.z, 8, 0.3, 0.3, 0.3, 0.1);
                    Arcana.sound(c.level, mid, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8F, 1.1F);
                }
                if (kind == LOVE && t > 12) c.level.sendParticles(ParticleTypes.HEART, mid.x, mid.y + 2.1, mid.z, 2, 0.5, 0.2, 0.5, 0);
                if (kind == FAREWELL && t > 12) c.level.sendParticles(ParticleTypes.SOUL, mid.x, mid.y + 1, mid.z, 2, 0.9, 0.3, 0.3, 0.01);
            }
            for (UUID id : c.near(20)) if (c.s.count % 8 == 0) c.devote(id, 50, 3);
            if (--c.s.count == 0) finish(c, kind);
        }

        /** Diváci stoja v radoch pred javiskom, na konci tlieskajú. */
        private static void audience(Here c, int t) {
            int i = 0;
            Vec3 ahead = Vec3.directionFromRotation(0, c.body.getYRot()), side = Vec3.directionFromRotation(0, c.body.getYRot() + 90);
            Vec3 stage = c.at.add(0, 2.4, 0);
            // Každý má celý čas to isté miesto a herci medzi divákov nepatria.
            for (UUID id : c.near(40).stream().sorted().toList()) {
                Folk.Where w = Folk.where(c.server, id);
                if (c.s.notes.stream().anyMatch(n -> n.id.equals(id.toString()))) continue;
                if (i >= SEATS || w == null || !(w.body() instanceof net.minecraft.world.entity.Mob m) || m instanceof FormEntity) continue;
                Vec3 seat = c.at.add(ahead.scale(6.5 + i / 6 * 1.6)).add(side.scale((i % 6 - 2.5) * 1.25 + (i / 6 % 2) * 0.6));
                i++;
                var brain = m.getBrain();
                brain.setMemoryWithExpiry(net.minecraft.world.entity.ai.memory.MemoryModuleType.LOOK_TARGET, new net.minecraft.world.entity.ai.behavior.BlockPosTracker(stage), 30);
                if (m.position().distanceToSqr(seat.x, m.getY(), seat.z) > 0.8) {
                    brain.setMemoryWithExpiry(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET, new net.minecraft.world.entity.ai.memory.WalkTarget(seat, 0.7F, 0), 40);
                    m.getNavigation().moveTo(seat.x, seat.y, seat.z, 0.7);
                } else {
                    brain.eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
                    m.getNavigation().stop();
                    // Kým sa hrá, nikto neodchádza za svojím.
                    m.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, 25, 9, true, false));
                    m.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, stage);
                    if (t >= LONG - BOW) m.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
                }
            }
            if (t < LONG - BOW) return;
            Vec3 at = c.at.add(ahead.scale(1.4)).add(0, 4.5, 0);
            c.level.sendParticles(ParticleTypes.CHERRY_LEAVES, at.x, at.y, at.z, 24, 2.2, 0.6, 1.4, 0);
            c.sound(SoundEvents.FIREWORK_ROCKET_TWINKLE, 1, 1.2F);
            c.sound(SoundEvents.VILLAGER_CELEBRATE, 1.2F, 0.9F + c.level.getRandom().nextFloat() * 0.3F);
        }

        private static void home(Here c) {
            c.grow(0);
            if (c.body != null) c.body.show(IDLE, 0);
        }

        private static void finish(Here c, int kind) {
            home(c);
            if (c.s.notes.size() < 2) return;
            UUID a = UUID.fromString(c.s.notes.get(0).id), b = UUID.fromString(c.s.notes.get(1).id);
            String an = c.name(a), bn = c.name(b);
            for (Note n : List.copyOf(c.s.notes)) c.free(n);
            c.s.told = "";
            int warm = kind == LOVE ? 100 : kind == FAREWELL ? -30 : -100;
            Minds.edit(c.server, a).bond(b.toString(), bn, warm, warm, c.day());
            Minds.edit(c.server, b).bond(a.toString(), an, warm, warm, c.day());
            switch (kind) {
                case LOVE -> {
                    Minds.impose(c.server, a, Emotion.AFFECTION, 95, b.toString(), bn, 28);
                    Minds.impose(c.server, b, Emotion.AFFECTION, 95, a.toString(), an, 28);
                }
                case BETRAYAL -> {
                    Minds.impose(c.server, a, Emotion.INJUSTICE, 90, b.toString(), bn, 14);
                    Minds.impose(c.server, b, Emotion.REVENGE, 90, a.toString(), an, 14);
                }
                case DUEL -> c.end(c.mind(a).trait(a, Trait.COURAGE) < c.mind(b).trait(b, Trait.COURAGE) ? a : b, MindEvent.Kind.KILLED);
                default -> {
                    Minds.impose(c.server, a, Emotion.SADNESS, 90, b.toString(), bn, 14);
                    Minds.impose(c.server, b, Emotion.SADNESS, 90, a.toString(), an, 14);
                }
            }
            c.report("theatre.true." + kind, Folk.name(an), Folk.name(bn));
        }

        @Override void fate(Here c) { play(c, c.level.getRandom().nextInt(PLAYS)); }
        @Override
        void release(Here c) {
            c.s.count = 0;
            home(c);
        }

        @Override int rest() { return LONG + 4; }
    }
}
