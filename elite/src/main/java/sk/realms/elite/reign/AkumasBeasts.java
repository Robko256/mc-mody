package sk.realms.elite.reign;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.api.CityMoney;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.world.VaultService;
import sk.realms.elite.core.Reign.Refusal;

/** Sedem akumov z tvorov. Slabinu nesú na tele: zvon, kvet, obojok, lampáš, krúžok, kľúče a uzdu. */
final class AkumasBeasts {
    private AkumasBeasts() {
    }

    /** Hľadí naňho hráč zozadu? */
    private static boolean behind(FormEntity b, ServerPlayer p) { return Vec3.directionFromRotation(0, b.yBodyRot).dot(p.position().subtract(b.position()).multiply(1, 0, 1).normalize()) < -0.2; }

    /** Dedina patrí Argosovi, a keď zazvoní, zmení sa na dav. Zvon z palice sa dá zložiť zozadu prázdnou rukou. */
    static final class Elder extends Amok {
        static final int TITHE = 120;

        @Override
        Refusal use(Here c, Aimed a) {
            c.sound(SoundEvents.BELL_BLOCK, 2, 0.8F);
            if (a.who() != null) {
                c.devote(a.who(), 90, 10);
                c.report("elder.mine", Folk.name(c.name(a.who())));
                return Refusal.NONE;
            }
            if (a.body() == null) return Refusal.NO_TARGET;
            LivingEntity foe = a.body();
            int n = 0;
            for (Mob m : c.level.getEntitiesOfClass(Mob.class, foe.getBoundingBox().inflate(40), m -> m != foe && m.isAlive() && !(m instanceof FormEntity) && m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) != null && Folk.of(m) == null)) {
                m.setTarget(foe);
                if (++n >= 12) break;
            }
            // Dav, ktorý biť nevie, aspoň nepustí.
            Arcana.effect(foe, MobEffects.SLOWNESS, 12, Math.min(3, c.near(20).size() / 3));
            Arcana.effect(foe, MobEffects.GLOWING, 20, 0);
            if (a.player() != null) c.tell(a.player(), "mob");
            return Refusal.NONE;
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (!held.isEmpty() || c.body == null || !behind(c.body, sp)) return false;
            c.sound(SoundEvents.BELL_BLOCK, 2, 1.6F);
            c.halt();
            return true;
        }

        @Override
        void fate(Here c) {
            List<UUID> all = c.some(c.town(), 16);
            for (UUID id : all) c.devote(id, 80, 3);
            if (c.lord() != null) c.report("elder.tithe", all.size(), CityMoney.drain(c.server, c.lord(), TITHE, c.s.kind().tag()));
        }
    }

    /** Vytiahne zo zeme hradby. Vlastný dom ochráni, cudzie mesto zavrie, kým nezaplatí. Kvet v hrudi sa dá vziať spredu. */
    static final class Bastion extends Amok {
        static final int RADIUS = 8, HIGH = 4, STAND = 180, SIEGE = 300;

        @Override
        Refusal use(Here c, Aimed a) {
            if (c.body == null) return Refusal.NO_PLACE;
            Patches.clear(c.server, c.s.id);
            BlockPos mid = c.body.blockPosition();
            java.util.Set<Long> done = new java.util.HashSet<>();
            for (int i = 0; i < 128; i++) {
                double w = Math.PI * 2 * i / 128;
                int x = mid.getX() + (int) Math.round(Math.cos(w) * RADIUS), z = mid.getZ() + (int) Math.round(Math.sin(w) * RADIUS);
                if (!done.add(BlockPos.asLong(x, 0, z))) continue;
                BlockPos base = c.level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, mid.getY(), z));
                if (Math.abs(base.getY() - mid.getY()) > 6) continue;
                int high = HIGH + (done.size() % 2);
                // Múr rastie zo zeme postupne, nie naraz.
                for (int y = 0; y < high; y++) {
                    BlockPos p = base.above(y);
                    boolean top = y == HIGH - 1;
                    Curses.later(c.server, y * 5 + i % 5, () -> {
                        if (!ReignService.reign(c.server).servants.contains(c.s) || !c.level.getBlockState(p).canBeReplaced() || !Arcana.around(c.level, Vec3.atCenterOf(p), 0.4, null).isEmpty()) return;
                        Patches.put(c.level, c.s, p, (top ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState(), STAND);
                    });
                }
            }
            Arcana.ring(c.level, c.at, 0x8A8A94, RADIUS);
            c.sound(SoundEvents.WARDEN_EMERGE, 1.4F, 0.7F);
            return Refusal.NONE;
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (!held.isEmpty() || c.body == null || behind(c.body, sp)) return false;
            net.minecraft.world.level.block.Block.popResource(c.level, sp.blockPosition(), new ItemStack(Items.CORNFLOWER));
            c.halt();
            return true;
        }

        @Override
        void fate(Here c) {
            c.feel(c.some(c.town(), 10), Emotion.FEAR, 70, 2);
            if (c.lord() != null) c.report("bastion.toll", CityMoney.drain(c.server, c.lord(), SIEGE, c.s.kind().tag()));
        }

        @Override int rest() { return 40; }
    }

    /** Nájde kohokoľvek. Tri hlavy: jedna ide po stope, druhá počúva, tretia stráži. Kosť odláka prostrednú a obojok sa dá odopnúť. */
    static final class Cerberus extends Amok {
        @Override
        Refusal use(Here c, Aimed a) {
            c.sound(SoundEvents.WARDEN_ROAR, 1, 1.6F);
            if (a.who() != null) {
                c.feel(a.who(), Emotion.FEAR, 95, 6);
                Folk.Where w = Folk.where(c.server, a.who());
                if (w != null) c.report("cerberus.found", Folk.name(c.name(a.who())), w.pos().getX(), w.pos().getZ());
                return Refusal.NONE;
            }
            if (a.body() == null) return Refusal.NO_TARGET;
            Arcana.effect(a.body(), MobEffects.GLOWING, 60, 0);
            a.body().hurtServer(c.level, c.level.damageSources().mobAttack(c.body == null ? a.body() : c.body), 10);
            if (c.body != null) c.body.setTarget(a.body());
            return Refusal.NONE;
        }

        /** Cudzincov pri dome hlási. */
        @Override
        void second(Here c) {
            if (c.s.rest[3] > 0 || c.body == null) return;
            for (ServerPlayer p : c.players(32)) {
                c.s.rest[3] = 60;
                c.grand();
                c.report("cerberus.stranger", p.getGameProfile().name());
                return;
            }
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (held.is(Items.BONE)) {
                if (!sp.hasInfiniteMaterials()) held.shrink(1);
                c.s.rest[2] = 12;
                Arcana.still(c.body == null ? sp : c.body, 6);
                c.tell(sp, "bone");
                return true;
            }
            if (!held.isEmpty() || c.s.rest[2] <= 0) return false;
            c.halt();
            return true;
        }

        @Override void fate(Here c) { c.feel(c.some(c.near(48), 5), Emotion.FEAR, 70, 2); }
    }

    /** Zoberie mestu spánok a za každú prebdenú noc má o phantoma viac. Strela do lampáša na chvoste ju uspí. */
    static final class Insomnia extends Amok {
        static final int FLOCK = 6;

        @Override
        Refusal use(Here c, Aimed a) {
            int n = 0;
            for (ServerPlayer p : c.players(48)) {
                for (int i = 0; i <= Math.min(FLOCK, c.s.count); i++) {
                    Phantom m = EntityType.PHANTOM.create(c.level, EntitySpawnReason.TRIGGERED);
                    if (m == null) break;
                    m.snapTo(p.getX() + i * 2 - 4, p.getY() + 14 + i, p.getZ() + 6, 0, 0);
                    m.setTarget(p);
                    c.level.addFreshEntity(m);
                }
                c.tell(p, "awake");
                n++;
            }
            List<UUID> all = c.some(c.near(48), 8);
            c.feel(all, Emotion.FRUSTRATION, 75, 4);
            if (n == 0 && all.isEmpty()) return Refusal.NO_PERSON;
            c.sound(SoundEvents.PHANTOM_AMBIENT, 2, 0.6F);
            return Refusal.NONE;
        }

        /** Vyčerpaný človek ťažšie odmieta. */
        @Override
        void fate(Here c) {
            c.s.count = Math.min(FLOCK, c.s.count + 1);
            List<UUID> all = c.some(c.town(), 24);
            c.feel(all, Emotion.FRUSTRATION, 70, 2);
            c.feel(c.some(all, 8), Emotion.SADNESS, 65, 2);
            c.report("insomnia.night", all.size(), c.s.count);
        }

        @Override
        void shot(Here c, @Nullable LivingEntity by) {
            if (by instanceof ServerPlayer p) c.tell(p, "lamp");
            c.halt();
        }

        @Override int rest() { return 40; }
    }

    /** Zapamätá si, čo pri ňom kto povie, a zopakuje to Argosovi. Na zrnká zosadne a krúžok sa dá stiahnuť. */
    static final class Parrot extends Amok {
        @Override
        Refusal use(Here c, Aimed a) {
            c.sound(SoundEvents.PARROT_AMBIENT, 1.6F, 0.6F);
            if (a.player() != null) {
                Vec3 at = a.player().position();
                c.report("echo.player", a.player().getGameProfile().name(), (int) at.x, (int) at.z, a.player().getMainHandItem().getHoverName());
                return Refusal.NONE;
            }
            if (a.who() == null) return Refusal.NO_PERSON;
            Mind.Memory m = c.mind(a.who()).memories.stream().min(java.util.Comparator.comparingInt(x -> x.weight)).orElse(null);
            Component said = m == null ? Component.translatable("realms_elite.akuma.echo.nothing") : Component.translatable(m.key, Folk.name(m.who.isEmpty() ? "?" : m.who));
            c.report("echo.secret", Folk.name(c.name(a.who())), said);
            c.feel(a.who(), Emotion.FEAR, 50, 3);
            return Refusal.NONE;
        }

        @Override void heard(Here c, ServerPlayer sp, String text) { c.report("echo.heard", sp.getGameProfile().name(), Component.literal(text)); }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (!held.is(Tags.Items.SEEDS)) return false;
            if (!sp.hasInfiniteMaterials()) held.shrink(1);
            c.halt();
            return true;
        }

        @Override void fate(Here c) { for (UUID id : c.some(c.near(64), 1)) use(c, new Aimed(null, id, null)); }
    }

    /** Prinesie Argosovi vec z cudzej ruky alebo z truhlice. Do trezoru nevlezie. Za sladké bobule nechá kľúče. */
    static final class Heist extends Amok {
        @Override
        Refusal use(Here c, Aimed a) {
            ServerPlayer lord = ReignService.founder(c.server);
            if (lord == null) return Refusal.NO_TARGET;
            if (a.player() != null) {
                ItemStack best = ItemStack.EMPTY;
                for (int i = 0; i < 36; i++) best = better(best, a.player().getInventory().getItem(i));
                if (best.isEmpty()) return Refusal.EMPTY;
                bring(c, lord, best.split(best.getCount()));
                c.tell(a.player(), "stolen");
                return Refusal.NONE;
            }
            if (a.who() != null) {
                c.report("heist.purse", Folk.name(c.name(a.who())), CityMoney.bill(c.server, c.lord(), 40, c.s.kind().tag()));
                c.feel(a.who(), Emotion.ANGER, 60, 4);
                return Refusal.NONE;
            }
            if (c.s.spot == null) return Refusal.NO_TARGET;
            BlockPos at = new BlockPos(c.s.spot[0], c.s.spot[1], c.s.spot[2]);
            c.s.spot = null;
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (!c.level.isLoaded(p) || VaultService.shielded(c.level, p) || !(c.level.getBlockEntity(p) instanceof Container box)) continue;
                int slot = -1;
                for (int i = 0; i < box.getContainerSize(); i++) if (!box.getItem(i).isEmpty() && (slot < 0 || worth(box.getItem(i)) > worth(box.getItem(slot)))) slot = i;
                if (slot < 0) continue;
                bring(c, lord, box.removeItem(slot, box.getItem(slot).getCount()));
                box.setChanged();
                return Refusal.NONE;
            }
            return Refusal.EMPTY;
        }

        private static int worth(ItemStack s) { return s.getRarity().ordinal() * 1000 + (s.isEnchanted() ? 500 : 0) + (s.isDamageableItem() ? 200 : 0) + s.getCount(); }

        private static ItemStack better(ItemStack a, ItemStack b) { return b.isEmpty() || !a.isEmpty() && worth(a) >= worth(b) ? a : b; }

        private static void bring(Here c, ServerPlayer lord, ItemStack what) {
            c.report("heist.brought", what.getCount(), what.getHoverName());
            c.sound(SoundEvents.FOX_SNIFF, 1.6F, 0.8F);
            ReignService.give(lord, what);
        }

        @Override boolean spots() { return true; }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (!held.is(Items.SWEET_BERRIES) && !held.is(Items.GLOW_BERRIES)) return false;
            if (!sp.hasInfiniteMaterials()) held.shrink(1);
            c.halt();
            return true;
        }

        @Override
        void fate(Here c) {
            List<UUID> all = c.some(c.town(), 5);
            c.feel(all, Emotion.ANGER, 55, 3);
            if (c.lord() != null) c.report("heist.day", CityMoney.bill(c.server, c.lord(), 40L * all.size(), c.s.kind().tag()));
        }

        @Override int rest() { return 20; }
    }

    /** Argosov nočný páv: lieta na ňom a jeho roztvorený chvost zastaví každého, kto ho uvidí. */
    static final class Peacock extends Amok {
        static final int SHOW = 5;

        @Override
        Refusal use(Here c, Aimed a) {
            if (c.body == null) return Refusal.NO_PLACE;
            for (LivingEntity e : c.level.getEntitiesOfClass(LivingEntity.class, c.body.getBoundingBox().inflate(20), x -> x != c.body && x.isAlive() && !x.isSpectator() && !Arcana.protectedFrom(c.server, x) && (x instanceof ServerPlayer || x instanceof Enemy || Folk.of(x) != null))) {
                if (!e.hasLineOfSight(c.body)) continue;
                Arcana.still(e, SHOW);
                if (e instanceof Mob m) m.setTarget(null);
                if (e instanceof ServerPlayer p) c.tell(p, "stare");
                else if (Folk.of(e) != null) c.feel(Folk.of(e), Emotion.AFFECTION, 60, 2);
            }
            c.level.sendParticles(new DustParticleOptions(ReignService.BLUE, 1.6F), c.at.x, c.at.y + 2, c.at.z, 80, 2, 1.4, 2, 0.02);
            c.level.sendParticles(ParticleTypes.END_ROD, c.at.x, c.at.y + 2, c.at.z, 24, 2, 1.2, 2, 0.02);
            c.sound(SoundEvents.ENDER_DRAGON_FLAP, 1.6F, 0.8F);
            return Refusal.NONE;
        }

        @Override
        boolean touch(Here c, ServerPlayer sp, ItemStack held) {
            if (!held.is(Items.GOLDEN_CARROT) || c.body != null && c.body.isVehicle()) return false;
            if (!sp.hasInfiniteMaterials()) held.shrink(1);
            c.halt();
            return true;
        }
    }
}
