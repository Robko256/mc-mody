package sk.realms.elite.astral;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.content.KeepsakeItem;
import sk.realms.elite.core.Flock;
import sk.realms.elite.core.Order;
import sk.realms.elite.reign.FormEntity;
import sk.realms.elite.reign.Plumes;
import sk.realms.elite.reign.ReignContent;
import sk.realms.elite.reign.ReignService;
import sk.realms.elite.world.EliteService;

/**
 * Virárium: denná polovica patrí pávom, nočná morám (docs/elite/08). Všetko rastie samo, zakladateľ len vloží cit do prvého vajca, vypustí
 * mory z palice, dá húsenici osobnú vec a zoberie si moru zo stropu. Pravdu má {@link Flock}, tu sú len telá.
 */
public final class Nursery {
    /** Prvé vajce v strede dennej polovice, hniezda pri ňom a vetvy húseníc v nočnej (miesta podľa NESTS v tools/art/elite/astral/rooms.py). */
    static final BlockPos FIRST = new BlockPos(79, 101, 3);
    static final List<BlockPos> NESTS = List.of(new BlockPos(72, 102, 4), new BlockPos(86, 102, 4));
    static final List<BlockPos> BRANCHES = List.of(new BlockPos(72, 102, 21), new BlockPos(86, 102, 21), new BlockPos(72, 102, 27), new BlockPos(86, 102, 27));
    /** Kadiaľ vedie hranica dňa a noci a najviac koľko pávov je naraz vidno. */
    private static final int NIGHT = 15, SHOWN = 8;
    private static final Map<String, BroodEntity> BODIES = new HashMap<>();
    private static final Map<Integer, FormEntity> BIRDS = new HashMap<>();

    private Nursery() { }

    public static void reset() {
        BODIES.clear();
        BIRDS.clear();
    }

    private static void say(ServerPlayer sp, String key, Object... args) { sp.sendOverlayMessage(Component.translatable("realms_elite.brood." + key, args)); }

    /** Miesto i-tej kukly pod stropom: tri rady po štyroch, po nich kukly, ktoré poznajú svoju obeť. */
    static double[] hang(int i) { return new double[] {74.5 + i % 4 * 3, 104.2 + (i * 7 % 3) * 0.45, 18.5 + i / 4 * 4}; }

    static void tick(MinecraftServer server, ServerLevel astral) {
        Flock f = Plumes.flock(server);
        put(astral, "first", f.white ? -1 : BroodEntity.FIRST, 0, FIRST.getX() + 0.5, FIRST.getY(), FIRST.getZ() + 0.5, 0, Component.translatable("realms_elite.brood.name.first"));
        for (int i = 0; i < NESTS.size(); i++) {
            BlockPos at = NESTS.get(i);
            boolean egg = i < f.eggs.size();
            put(astral, "nest" + i, egg ? BroodEntity.EGG : BroodEntity.NEST, 0, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, i, Component.translatable("realms_elite.brood.name." + (egg ? "egg" : "nest")));
        }
        for (int i = 0; i < BRANCHES.size(); i++) {
            BlockPos at = BRANCHES.get(i);
            Flock.Larva l = f.larvae.get(i);
            int kind = l.since < 0 ? BroodEntity.BRANCH : l.person.isEmpty() ? BroodEntity.LARVA : BroodEntity.FED;
            put(astral, "branch" + i, kind, 0, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, i, kind == BroodEntity.FED ? Component.translatable("realms_elite.brood.name.fed", Folk.name(l.name)) : Component.translatable("realms_elite.brood.name." + (kind == BroodEntity.LARVA ? "larva" : "branch")));
        }
        for (int i = 0; i < Flock.CEILING; i++) {
            double[] at = hang(i);
            put(astral, "cocoon" + i, i < f.cocoons ? BroodEntity.COCOON : -1, 0, at[0], at[1], at[2], i, Component.translatable("realms_elite.brood.name.cocoon"));
        }
        for (int i = 0; i < 4; i++) {
            boolean here = i < f.seekers.size();
            put(astral, "seeker" + i, here ? BroodEntity.SEEKER : -1, 0, 75.5 + i * 2.4, 103.6, 16.5, i, here ? Component.translatable("realms_elite.brood.name.seeker", Folk.name(f.seekers.get(i).name)) : null);
        }
        birds(astral, f);
    }

    private static void put(ServerLevel level, String key, int kind, int count, double x, double y, double z, int nest, @Nullable Component name) {
        BroodEntity b = BODIES.get(key);
        if (b != null && (b.isRemoved() || b.level() != level)) b = null;
        if (kind < 0) {
            if (b != null) b.discard();
            BODIES.remove(key);
            return;
        }
        if (b == null) {
            if (!level.isPositionEntityTicking(BlockPos.containing(x, y, z))) return;
            b = EliteContent.BROOD.get().create(level, EntitySpawnReason.TRIGGERED);
            if (b == null) return;
            b.snapTo(x, y, z, Math.floorMod(key.hashCode() * 47, 360), 0);
            level.addFreshEntity(b);
            BODIES.put(key, b);
        }
        b.nest = nest;
        b.show(kind, count);
        if (name != null && !name.equals(b.getCustomName())) b.setCustomName(name);
    }

    /** Pávy sa voľne prechádzajú; biely je vždy prvý. */
    private static void birds(ServerLevel level, Flock f) {
        int n = Math.min(SHOWN, f.peacocks());
        for (int i = 0; i < SHOWN; i++) {
            FormEntity b = BIRDS.get(i);
            if (b != null && (b.isRemoved() || b.level() != level)) b = null;
            if (i >= n) {
                if (b != null) b.discard();
                BIRDS.remove(i);
                continue;
            }
            double x = 75.5 + i * 37 % 8, z = 0.5 + i * 23 % 9;
            if (b == null) {
                if (!level.isPositionEntityTicking(BlockPos.containing(x, 102, z))) continue;
                b = ReignContent.PEAFOWL.get().create(level, EntitySpawnReason.TRIGGERED);
                if (b == null) continue;
                b.show(i == 0 ? 1 : 0, 1);
                b.setCustomName(Component.translatable("realms_elite.brood." + (i == 0 ? "white" : "blue")));
                b.snapTo(x, 101, z, i * 77, 0);
                level.addFreshEntity(b);
                BIRDS.put(i, b);
            } else if (b.getY() < 98 || b.getZ() > NIGHT || b.getZ() < -6 || Math.abs(b.getX() - 79.5) > 11) b.snapTo(79.5, 101, 5.5, b.getYRot(), 0);
            // Občas roztiahne chvost.
            if (level.getRandom().nextInt(12) == 0) b.fan(!b.fanned());
        }
    }

    /** Klik na páva: roztiahne chvost a povie, koľko pierok práve má. */
    public static void greet(ServerPlayer sp, FormEntity bird) {
        bird.fan(!bird.fanned());
        if (!EliteService.acting(sp)) return;
        Flock f = Plumes.flock(sp.level().getServer());
        say(sp, "flock", f.peacocks(), ReignService.reign(sp.level().getServer()).feathers());
    }

    static void use(ServerPlayer sp, BroodEntity b) { use(sp, b.kind(), b.nest); }

    /** Klik zakladateľa na vec viraria. */
    public static boolean use(ServerPlayer sp, int kind, int nest) {
        if (!EliteService.acting(sp)) return false;
        MinecraftServer server = sp.level().getServer();
        Flock f = Plumes.flock(server);
        long day = Minds.day(server);
        BlockPos at = sp.blockPosition();
        switch (kind) {
            case BroodEntity.FIRST -> {
                // Vloží doň vlastný cit; z neho sa vyliahne jediný biely páv.
                if (!f.hatch(day)) return false;
                at = FIRST;
                sp.level().sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, FIRST.getX() + 0.5, FIRST.getY() + 1, FIRST.getZ() + 0.5, 60, 0.5, 0.8, 0.5, 0.05);
                say(sp, "hatched");
            }
            case BroodEntity.EGG -> {
                say(sp, "egg");
                return false;
            }
            case BroodEntity.NEST -> {
                say(sp, f.white ? "nest" : "nest_first");
                return false;
            }
            case BroodEntity.LARVA -> {
                ItemStack held = sp.getMainHandItem();
                String who = KeepsakeItem.person(held), name = KeepsakeItem.name(held);
                if (who.isEmpty() || !f.feed(nest, who, name)) {
                    say(sp, "wants");
                    return false;
                }
                held.consume(1, sp);
                say(sp, "fed", Folk.name(name));
            }
            case BroodEntity.FED -> {
                say(sp, "growing", Folk.name(f.larvae.get(nest).name));
                return false;
            }
            case BroodEntity.BRANCH -> {
                if (settle(sp)) return true;
                say(sp, "branch");
                return false;
            }
            case BroodEntity.COCOON -> {
                if (f.cocoons <= 0) return false;
                if (EliteService.order(server).store(sp.getUUID(), Order.piece(Order.MOTH, sp.getRandom().nextInt(Order.SPECIES))) != Order.Refusal.NONE) {
                    say(sp, "cane_full", Order.CANE);
                    return false;
                }
                f.cocoons--;
                EliteService.dirty(server);
                say(sp, "taken", EliteService.member(sp).cane.size(), Order.CANE);
            }
            case BroodEntity.SEEKER -> {
                if (nest >= f.seekers.size()) return false;
                Flock.Seeker s = f.seekers.get(nest);
                if (!EliteService.magic(sp)) {
                    say(sp, "magic");
                    return false;
                }
                f.seekers.remove(nest);
                String result = Plumes.seek(sp, UUID.fromString(s.person));
                sp.sendSystemMessage(Component.translatable("realms_elite.brood.seek." + result, Folk.name(s.name)).withStyle(net.minecraft.ChatFormatting.DARK_PURPLE));
            }
            default -> { return false; }
        }
        ReignService.dirty(server);
        sp.level().sendParticles(new DustParticleOptions(kind <= BroodEntity.EGG ? 0x2A5BFF : 0x8A3FF0, 0.9F), at.getX() + 0.5, at.getY() + 1.1, at.getZ() + 0.5, 24, 0.3, 0.3, 0.3, 0.02);
        sp.level().playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1, 1.3F);
        if (sp.level().dimension() == AstralService.ASTRAL) tick(server, sp.level());
        return true;
    }

    /** V nočnej polovici vypustí z palice moru; odteraz sa tam množia samy. */
    public static boolean settle(ServerPlayer sp) {
        if (!EliteService.acting(sp) || !AstralService.inside(sp) || !AstralService.greenhouse(sp.position()) || sp.getZ() < NIGHT) return false;
        MinecraftServer server = sp.level().getServer();
        Flock f = Plumes.flock(server);
        if (EliteService.member(sp).cane.isEmpty()) {
            say(sp, "cane_empty");
            return true;
        }
        if (!f.settle()) {
            say(sp, "enough");
            return true;
        }
        EliteService.order(server).release(sp.getUUID());
        EliteService.dirty(server);
        ReignService.dirty(server);
        say(sp, "settled", f.moths);
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.BAT_TAKEOFF, SoundSource.NEUTRAL, 0.4F, 1.8F);
        return true;
    }
}
