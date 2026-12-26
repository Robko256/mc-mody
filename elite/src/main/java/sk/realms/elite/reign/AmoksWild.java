package sk.realms.elite.reign;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.api.CityMoney;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.MindEvent;
import sk.realms.economy.mind.Trait;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Reign.Refusal;
import sk.realms.elite.core.Reign.Servant;

/** Amoky, ktoré zabíjajú a ničia: Slayer, Behemoth a Ripper. */
final class AmoksWild {
    /** Kto porazil Slayera, ten má na sebe jeho zbroj; tik, v ktorom z neho spadne. */
    private static final Map<UUID, Integer> ARMOUR = new HashMap<>();

    private AmoksWild() {
    }

    static void reset() { ARMOUR.clear(); }

    /** Smie zbúrať: nie podložie ani trezor a len keď svet dovoľuje tvorom ničiť. */
    static boolean breakable(ServerLevel level, FormEntity b, BlockPos p) {
        BlockState st = level.getBlockState(p);
        return !st.isAir() && st.getDestroySpeed(level, p) >= 0 && st.getDestroySpeed(level, p) < 40 && net.neoforged.neoforge.event.EventHooks.canEntityGrief(level, b)
                && net.neoforged.neoforge.common.CommonHooks.canEntityDestroy(level, p, b) && !sk.realms.economy.world.VaultService.shielded(level, p);
    }

    /** Nad miestom nestojí nič, čo by sa dalo ohlodať. */
    static boolean empty(ServerLevel level, FormEntity b, BlockPos spot, int r) {
        for (BlockPos p : BlockPos.betweenClosed(spot.offset(-r - 1, 0, -r - 1), spot.offset(r + 1, r * 2, r + 1))) if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty() && breakable(level, b, p)) return false;
        return true;
    }

    /** Zbroj prinúti víťaza raz za päť sekúnd udrieť toho, kto je najbližšie. */
    static void armour(MinecraftServer server) {
        int now = server.getTickCount();
        for (var e : List.copyOf(ARMOUR.entrySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null || !p.isAlive() || now > e.getValue()) {
                ARMOUR.remove(e.getKey());
                if (p != null) Amok.say(p, "slayer.fell");
                continue;
            }
            if (now % 100 != 0) continue;
            LivingEntity near = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4), x -> x != p && x.isAlive() && !x.isSpectator() && !(x instanceof FormEntity)).stream().min(java.util.Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
            if (near == null) continue;
            p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
            near.hurtServer(p.level(), p.level().damageSources().playerAttack(p), 7);
            Amok.say(p, "slayer.hand");
        }
    }

    /** Pustí sa do ukázaného a neprestane, kým žije. */
    static Refusal attack(Amok.Here c, LivingEntity e) { return ReignService.order(c.server, c.s, Reign.Order.ATTACK, e.getUUID().toString(), e instanceof ServerPlayer p ? p.getGameProfile().name() : Beasts.name(e)); }

    /** Prázdna zbroj vyzve na súboj. Kto prehrá, je mŕtvy; kto vyhrá, zbroj oblečie. Prázdnou rukou sa z nej dá strhnúť prilba. */
    static final class Slayer extends Amok {
        static final int BRAVE = 75;

        @Override
        Refusal use(Here c, Aimed a) {
            if (c.body == null) return Refusal.NO_PLACE;
            c.sound(SoundEvents.TRIDENT_THUNDER.value(), 1.2F, 1.4F);
            if (a.player() != null) {
                c.body.setTarget(a.player());
                Amok.say(a.player(), "slayer.duel");
                return Refusal.NONE;
            }
            if (a.who() != null) return duel(c, a.who());
            if (!Beasts.is(a.body())) return Refusal.NO_TARGET;
            // S tvorom sa bije naozaj, až kým jeden nepadne.
            a.body().hurtServer(c.level, c.level.damageSources().mobAttack(c.body), 14);
            return a.body().isAlive() ? attack(c, a.body()) : Refusal.NONE;
        }

        private Refusal duel(Here c, UUID who) {
            String name = c.name(who);
            Vec3 at = c.where(who);
            Arcana.ring(c.level, at, Act.MEC, 2.5);
            if (c.mind(who).trait(who, Trait.COURAGE) > BRAVE && !who.toString().equals(c.s.told)) {
                // Zbroj má nového pána: odvtedy je v nej on.
                sk.realms.elite.core.Reign.Note old = c.s.note(c.s.told);
                if (old != null) c.free(old);
                if (c.hold(who) == null) return Refusal.TAKEN;
                c.s.told = who.toString();
                c.s.toldName = name;
                c.report("slayer.new", Folk.name(name));
                return Refusal.NONE;
            }
            if (!c.end(who, MindEvent.Kind.KILLED)) return Refusal.REFUSED;
            c.feel(c.near(24), Emotion.FEAR, 80, 4);
            c.report("slayer.won", Folk.name(name));
            return Refusal.NONE;
        }

        /** Každý deň vyzve jedného, najradšej toho najprchkejšieho. */
        @Override
        void fate(Here c) { c.near(64).stream().max(java.util.Comparator.comparingInt(id -> c.mind(id).trait(id, Trait.TEMPER))).ifPresent(id -> duel(c, id)); }

        @Override
        boolean beaten(Here c, @Nullable LivingEntity by) {
            if (!(by instanceof ServerPlayer p)) return false;
            ARMOUR.put(p.getUUID(), c.server.getTickCount() + 1200);
            Arcana.effect(p, MobEffects.STRENGTH, 60, 1);
            Arcana.effect(p, MobEffects.RESISTANCE, 60, 1);
            Amok.say(p, "slayer.worn");
            c.report("slayer.worn", p.getGameProfile().name());
            return false;
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (!held.isEmpty()) return false;
            c.sound(SoundEvents.ARMOR_EQUIP_IRON.value(), 2, 0.5F);
            c.halt();
            return true;
        }
    }

    /** Čierny teriér ohlodáva dom po dome a opravu platí mesto. Kto ho udrie, má na ulici na minútu obra. Kto ho nakŕmi, uspí ho. */
    static final class Behemoth extends Amok {
        static final int FURY = 60, GIANT = 700, REPAIR = 10, FULL = 14;
        private static final String BITE = "bite";
        private static final Map<Integer, Integer> BITES = new HashMap<>();
        private static final Map<Integer, Vec3> WAY = new HashMap<>();

        @Override
        Refusal use(Here c, Aimed a) {
            if (c.body == null) return Refusal.NO_PLACE;
            if (c.s.count > 0) {
                // Obrovi sa rozkazuje len smer.
                if (a.body() == null) return Refusal.BUSY;
                WAY.put(c.s.id, a.body().position());
                return Refusal.NONE;
            }
            if (a.body() != null) {
                c.sound(SoundEvents.FOX_BITE, 1.4F, 0.7F);
                return attack(c, a.body());
            }
            // Ukázaný dom môže byť aj na druhom konci ulice: najprv k nemu dobehne.
            if (c.s.spot == null || !spots(c)) {
                BlockPos near = meal(c, BlockPos.containing(c.at), 8);
                if (near == null) return Refusal.NO_PLACE;
                c.s.spot = new int[] {near.getX(), near.getY(), near.getZ()};
            }
            c.s.told = BITE;
            BITES.remove(c.s.id);
            c.dirty();
            return Refusal.NONE;
        }

        private static boolean spots(Here c) { return meal(c, spot(c), 4) != null; }

        private static BlockPos spot(Here c) { return new BlockPos(c.s.spot[0], c.s.spot[1], c.s.spot[2]); }

        /** Najbližší kus stavby okolo miesta. */
        private static @Nullable BlockPos meal(Here c, BlockPos at, int r) {
            BlockPos best = meal(c, at, r, true);
            // Kde nestojí dom, ohlodá strom, kríky alebo skalu.
            return best != null ? best : meal(c, at, r, false);
        }

        private static @Nullable BlockPos meal(Here c, BlockPos at, int r, boolean built) {
            BlockPos best = null;
            double far = 1e9;
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-r, built ? -1 : 0, -r), at.offset(r, built ? 3 : 5, r))) {
                double d = p.distSqr(at);
                if (d >= far || !(built ? built(c.level.getBlockState(p)) : !c.level.getBlockState(p).getCollisionShape(c.level, p).isEmpty()) || !breakable(c.level, c.body, p)) continue;
                far = d;
                best = p.immutable();
            }
            return best;
        }

        /** Dobehne k domu a hryzie, kým sa nenaje. */
        private static void gnaw(Here c) {
            FormEntity b = c.body;
            Vec3 to = Vec3.atBottomCenterOf(spot(c));
            if (c.at.distanceToSqr(to) > 3.5 * 3.5 && BITES.getOrDefault(c.s.id, 0) == 0) {
                if (b.tickCount % 10 == 0) ReignService.walk(b, to, 1.4);
                // Keď sa k nemu nedostane bližšie, hryzie to, čo má pred sebou.
                if (!b.getNavigation().isDone() || b.tickCount % 10 != 9 || c.at.distanceToSqr(to) > 12 * 12) return;
            }
            if (b.tickCount % 10 != 0) return;
            b.getNavigation().stop();
            BlockPos p = meal(c, spot(c), 4);
            int n = BITES.merge(c.s.id, 1, Integer::sum);
            if (p == null || n > FULL) {
                c.s.told = "";
                c.s.spot = null;
                BITES.remove(c.s.id);
                pay(c, REPAIR * 6);
                c.dirty();
                return;
            }
            b.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(p));
            c.swing();
            Ruins.smash(c.level, p, c.s, b);
            c.sound(SoundEvents.FOX_BITE, 1.4F, 0.7F);
        }

        /** Ohlodáva len to, čo postavil človek: steny, dvere, ploty, nábytok. */
        private static boolean built(BlockState st) {
            return st.is(net.minecraft.tags.BlockTags.PLANKS) || st.is(net.minecraft.tags.BlockTags.DOORS) || st.is(net.minecraft.tags.BlockTags.FENCES) || st.is(net.minecraft.tags.BlockTags.STAIRS) || st.is(net.minecraft.tags.BlockTags.SLABS)
                    || st.is(net.minecraft.tags.BlockTags.TRAPDOORS) || st.is(net.minecraft.tags.BlockTags.STONE_BRICKS) || st.is(net.minecraft.tags.BlockTags.WALLS) || !net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getNamespace().equals("minecraft") && !st.hasBlockEntity();
        }

        private static void pay(Here c, int amount) { if (c.lord() != null) CityMoney.bill(c.server, c.lord(), amount, "realms_elite.senti.behemoth"); }

        @Override
        void fate(Here c) {
            if (c.body == null) pay(c, REPAIR * 6);
            else if (!c.s.told.equals(BITE)) use(c, Aimed.NOBODY);
            c.feel(c.some(c.near(64), 6), Emotion.FRUSTRATION, 50, 2);
        }

        @Override
        void hurt(Here c, @Nullable LivingEntity by) {
            if (c.body == null || by == null) return;
            if (c.s.count == 0) {
                c.report("behemoth.fury");
                rage(c);
            }
            WAY.put(c.s.id, by.position());
        }

        private static void rage(Here c) {
            c.sound(SoundEvents.RAVAGER_ROAR, 3, 0.5F);
            c.feel(c.near(48), Emotion.FEAR, 85, 3);
            c.s.count = FURY;
            c.grow(GIANT);
            c.body.show(1, 0);
            c.body.setHealth(c.body.getMaxHealth());
        }

        private static void calm(Here c) {
            c.s.count = 0;
            WAY.remove(c.s.id);
            c.grow(0);
            if (c.body != null) c.body.show(0, 0);
            c.report("behemoth.calm");
        }

        /** Podržané lusknutie z neho spraví obra bez jedinej rany a druhé ho zase upokojí. */
        @Override
        Refusal reckon(Here c) {
            if (c.body == null) return Refusal.NO_PLACE;
            if (c.s.count > 0) calm(c);
            else rage(c);
            return Refusal.NONE;
        }

        @Override boolean moves(Servant s) { return s.count > 0 || s.told.equals(BITE); }

        @Override
        void second(Here c) {
            if (c.s.count <= 0 || --c.s.count > 0) return;
            calm(c);
        }

        /** Obor beží rovno cez steny za tým, kto ho udrel, potom za kýmkoľvek ďalším. */
        @Override
        void tick(Here c) {
            if (c.s.count <= 0) {
                if (c.s.told.equals(BITE) && c.s.spot != null) gnaw(c);
                return;
            }
            FormEntity b = c.body;
            Vec3 to = WAY.get(c.s.id);
            if (to == null || to.subtract(c.at).horizontalDistanceSqr() < 9) {
                var all = c.level.getEntitiesOfClass(LivingEntity.class, b.getBoundingBox().inflate(28, 8, 28), x -> x.isAlive() && !x.isSpectator() && !Arcana.protectedFrom(c.server, x));
                to = all.isEmpty() ? c.at.add(c.level.getRandom().nextInt(41) - 20, 0, c.level.getRandom().nextInt(41) - 20) : all.get(c.level.getRandom().nextInt(all.size())).position();
                WAY.put(c.s.id, to);
            }
            Vec3 dir = to.subtract(c.at).multiply(1, 0, 1).normalize();
            b.getNavigation().stop();
            b.setYRot((float) Math.toDegrees(Math.atan2(-dir.x, dir.z)));
            b.yBodyRot = b.yHeadRot = b.getYRot();
            if (b.tickCount % 2 == 0) {
                AABB ahead = b.getBoundingBox().move(dir.scale(1.2)).deflate(0.1);
                int n = 0;
                for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(ahead.minX, b.getY() + 0.6, ahead.minZ), BlockPos.containing(ahead.maxX, ahead.maxY, ahead.maxZ))) {
                    if (c.level.getBlockState(p).getCollisionShape(c.level, p).isEmpty() || !breakable(c.level, b, p)) continue;
                    Ruins.smash(c.level, p, c.s, b);
                    if (++n >= 40) break;
                }
            }
            for (LivingEntity x : c.level.getEntitiesOfClass(LivingEntity.class, b.getBoundingBox().inflate(0.5), x -> x != b && x.isAlive() && !Arcana.protectedFrom(c.server, x))) {
                if (Folk.of(x) == null) x.hurtServer(c.level, c.level.damageSources().mobAttack(b), 9);
                x.push(dir.x * 1.4, 0.55, dir.z * 1.4);
                x.hurtMarked = true;
            }
            b.setDeltaMovement(dir.x * 0.5, b.isInWater() ? 0.2 : b.horizontalCollision && b.onGround() ? 0.5 : b.getDeltaMovement().y, dir.z * 0.5);
            b.hurtMarked = true;
            if (b.tickCount % 12 == 0) c.sound(SoundEvents.RAVAGER_STEP, 2, 0.5F);
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (!held.has(DataComponents.FOOD) || c.s.count > 0) return false;
            held.consume(1, sp);
            c.sound(SoundEvents.RAVAGER_ROAR, 1, 0.8F);
            c.halt();
            return true;
        }

        @Override
        void release(Here c) {
            WAY.remove(c.s.id);
            BITES.remove(c.s.id);
            c.s.count = 0;
        }

        @Override boolean spots() { return true; }
        @Override boolean alone() { return true; }
        @Override int rest() { return 1; }
    }

    /** Lovec v plášti: prvé lusknutie vyberie obeť a začne lov, druhé ho ukončí. Milosť ho odvolá, svetlo ho spomalí a lampáš zastaví. */
    static final class Ripper extends Amok {
        /** Koľko sekúnd ide po tvorovi, kým udrie. */
        private static final int STALK = 2;

        @Override
        Refusal use(Here c, Aimed a) {
            if (a.player() == null && a.who() == null) {
                if (!Beasts.is(a.body())) return Refusal.NO_TARGET;
                // Zákazka: vyberie si ju, objaví sa jej za chrbtom a skončí to sám.
                c.s.told = a.body().getUUID().toString();
                c.s.toldName = Beasts.name(a.body());
                c.s.count = 0;
                c.report("ripper.hunt", Folk.name(c.s.toldName));
                c.sound(SoundEvents.WARDEN_NEARBY_CLOSEST, 1.4F, 0.6F);
                return Refusal.NONE;
            }
            String id = (a.player() != null ? a.player().getUUID() : a.who()).toString();
            if (id.equals(c.s.told)) return cut(c);
            c.s.told = id;
            c.s.toldName = a.player() != null ? a.player().getGameProfile().name() : c.name(a.who());
            c.s.count = 0;
            c.report("ripper.hunt", Folk.name(c.s.toldName));
            c.sound(SoundEvents.WARDEN_NEARBY_CLOSEST, 1.4F, 0.6F);
            if (a.player() != null) Amok.say(a.player(), "ripper.chosen");
            return Refusal.NONE;
        }

        /** Final Cut. */
        static Refusal cut(Here c) {
            if (c.s.told.isEmpty()) return Refusal.NO_TARGET;
            UUID id = UUID.fromString(c.s.told);
            String name = c.s.toldName;
            c.s.told = c.s.toldName = "";
            c.s.count = 0;
            c.dirty();
            net.minecraft.world.entity.Mob m = Beasts.find(c.server, id);
            if (m != null) return slay(c, m);
            ServerPlayer p = c.server.getPlayerList().getPlayer(id);
            if (p != null) {
                if (c.body != null) ReignService.hop(c.body, p.level(), p.position());
                blood(p.level(), p.position());
                p.hurtServer(p.level(), p.level().damageSources().magic(), 40);
                c.report("ripper.cut", name);
                return Refusal.NONE;
            }
            Vec3 at = c.where(id);
            if (c.body != null && c.level.isLoaded(BlockPos.containing(at))) ReignService.hop(c.body, c.level, at);
            if (!c.end(id, MindEvent.Kind.KILLED)) return Refusal.REFUSED;
            blood(c.level, at);
            c.swing();
            c.feel(c.near(32), Emotion.FEAR, 95, 6);
            c.report("ripper.cut", Folk.name(name));
            return Refusal.NONE;
        }

        /** Vystúpi zo tmy za chrbtom, sekne a obeť sa rozpadne. Príšery potom berie ďalej, kým je nejaká nablízku. */
        private static Refusal slay(Here c, net.minecraft.world.entity.Mob m) {
            ServerLevel level = (ServerLevel) m.level();
            if (c.body != null && c.body.level() == level) {
                Vec3 back = m.position().subtract(Vec3.directionFromRotation(0, m.getYRot()).scale(1.6));
                if (level.noCollision(c.body, c.body.getDimensions(c.body.getPose()).makeBoundingBox(back))) {
                    Arcana.burst(level, Act.CEPEL, c.body.getX(), c.body.getY() + 1, c.body.getZ(), 6, 0.4);
                    c.body.getNavigation().stop();
                    c.body.teleportTo(back.x, back.y, back.z);
                } else ReignService.hop(c.body, level, m.position());
                c.body.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, m.getEyePosition());
            }
            c.swing();
            blood(level, m.position());
            String name = Beasts.name(m);
            boolean monster = m instanceof net.minecraft.world.entity.monster.Enemy;
            Vec3 at = m.position();
            Beasts.wipe(m, null);
            c.report("ripper.cut", Folk.name(name));
            if (m.isAlive() && !m.isRemoved()) next(c, m);
            else if (monster) for (net.minecraft.world.entity.Mob x : Beasts.near(level, at, 24)) if (x != m && x instanceof net.minecraft.world.entity.monster.Enemy) {
                next(c, x);
                break;
            }
            return Refusal.NONE;
        }

        private static void next(Here c, net.minecraft.world.entity.Mob m) {
            c.s.told = m.getUUID().toString();
            c.s.toldName = Beasts.name(m);
            c.s.count = 0;
        }

        private static void blood(ServerLevel level, Vec3 at) {
            for (int tilt = -35; tilt <= 35; tilt += 70) Arcana.play(level, at.add(0, 1.1, 0), Act.SEK_OCEL, level.getRandom().nextInt(360), 1, tilt);
            Arcana.sound(level, at, SoundEvents.PLAYER_ATTACK_CRIT, 1.6F, 0.5F);
        }

        /** Milosť: loví ďalej len ten, koho Argos neodvolal. */
        static void recall(Servant s) {
            if (!s.is(sk.realms.elite.core.Senti.RIPPER)) return;
            s.told = s.toldName = "";
            s.count = 0;
        }

        @Override
        void second(Here c) {
            if (c.body != null && c.level.getMaxLocalRawBrightness(c.body.blockPosition()) >= 12) Arcana.effect(c.body, MobEffects.SLOWNESS, 2, 1);
            if (c.s.told.isEmpty()) return;
            UUID id = UUID.fromString(c.s.told);
            if (Beasts.find(c.server, id) != null) {
                if (++c.s.count >= STALK) cut(c);
                return;
            }
            if (++c.s.count % 10 != 0) return;
            ServerPlayer p = c.server.getPlayerList().getPlayer(id);
            int turn = c.s.count / 10;
            if (p != null) {
                if (turn % 3 == 0) Arcana.effect(p, MobEffects.DARKNESS, 6, 0);
                Arcana.sound(p.level(), p.position(), turn % 3 == 1 ? SoundEvents.WARDEN_HEARTBEAT : SoundEvents.STONE_STEP, 1.6F, 0.6F);
                return;
            }
            if (Folk.find(c.server, id) == null) {
                c.s.told = c.s.toldName = "";
                return;
            }
            c.feel(id, List.of(Emotion.FEAR, Emotion.FRUSTRATION, Emotion.SADNESS).get(turn % 3), Math.min(95, 40 + turn * 6), 3);
        }

        /** Kým má údel, každý deň jedna obeť. */
        @Override
        void fate(Here c) {
            if (c.s.told.isEmpty()) {
                List<UUID> one = c.some(c.near(96), 1);
                List<net.minecraft.world.entity.Mob> wild = one.isEmpty() ? c.beasts(64) : List.of();
                if (!wild.isEmpty()) next(c, wild.getFirst());
                if (!wild.isEmpty()) cut(c);
                if (one.isEmpty()) return;
                c.s.told = one.getFirst().toString();
                c.s.toldName = c.name(one.getFirst());
            }
            cut(c);
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (!(held.getItem() instanceof net.minecraft.world.item.BlockItem b) || b.getBlock().defaultBlockState().getLightEmission() < 10 && !held.is(Items.TORCH)) return false;
            c.halt();
            return true;
        }

        @Override int rest() { return 3; }
    }

    static boolean near(Entity a, Entity b, double r) { return a.level() == b.level() && a.distanceToSqr(b) < r * r; }
}
