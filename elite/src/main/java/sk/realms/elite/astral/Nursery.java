package sk.realms.elite.astral;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.core.Brood;
import sk.realms.elite.core.Order;
import sk.realms.elite.world.EliteSavedData;
import sk.realms.elite.world.EliteService;

/** Šesť hniezd v skleníku. Všetko sa robí klikom na hniezdo: nakladenie z palice, kŕmenie kvetom a zber dospelého kusu. */
public final class Nursery {
    /** Stred záhona hniezda; poradie a miesta podľa NESTS v tools/art/elite/astral/rooms.py. */
    static final List<BlockPos> NESTS = List.of(new BlockPos(72, 102, 4), new BlockPos(86, 102, 4), new BlockPos(72, 102, 21), new BlockPos(86, 102, 21), new BlockPos(72, 102, 27), new BlockPos(86, 102, 27));
    private static final Map<Integer, BroodEntity> BODIES = new HashMap<>();

    private Nursery() { }

    public static void reset() { BODIES.clear(); }

    private static void say(ServerPlayer sp, String key, Object... args) { sp.sendOverlayMessage(Component.translatable("realms_elite.brood." + key, args)); }

    private static Component species(int piece) { return Component.translatable("entity.realms_elite." + (Order.kind(piece) == Order.MOTH ? "moth." : "butterfly.") + Order.species(piece)); }

    public static Component flower(Brood b) { return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(b.flower()))).getHoverName(); }

    static void tick(MinecraftServer server, ServerLevel astral) {
        Order o = EliteService.order(server);
        long day = EconomyService.day(server);
        for (int n = 0; n < NESTS.size(); n++) {
            Brood b = o.nests.get(n);
            if (b.grow(day)) EliteSavedData.get(server).setDirty();
            BlockPos at = NESTS.get(n);
            if (!astral.isPositionEntityTicking(at)) continue;
            BroodEntity body = BODIES.get(n);
            if (body == null || body.isRemoved() || body.level() != astral) {
                body = EliteContent.BROOD.get().create(astral, EntitySpawnReason.TRIGGERED);
                if (body == null) return;
                body.nest = n;
                body.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, n * 47 % 360, 0);
                astral.addFreshEntity(body);
                BODIES.put(n, body);
            }
            refresh(body, b, day);
        }
    }

    private static void refresh(BroodEntity body, Brood b, long day) {
        body.show(b.stage, b.piece);
        Component name = switch (b.stage) {
            case Brood.EGG -> Component.translatable("realms_elite.brood.name.egg", b.left(day));
            case Brood.LARVA -> b.fed ? Component.translatable("realms_elite.brood.name.fed", b.left(day)) : Component.translatable("realms_elite.brood.name.larva", flower(b));
            case Brood.PUPA -> Component.translatable("realms_elite.brood.name.pupa", b.left(day));
            case Brood.ADULT -> Component.translatable("realms_elite.brood.name.adult", species(b.piece));
            default -> Component.translatable("realms_elite.brood.name.empty");
        };
        if (!name.equals(body.getCustomName())) body.setCustomName(name);
    }

    static void use(ServerPlayer sp, BroodEntity body) { if (body.nest >= 0) use(sp, body.nest, body); }

    /** Klik zakladateľa na hniezdo; čo sa stane, určuje štádium. */
    public static Brood.Refusal use(ServerPlayer sp, int nest, @org.jspecify.annotations.Nullable BroodEntity body) {
        if (!EliteService.acting(sp)) return Brood.Refusal.BUSY;
        MinecraftServer server = sp.level().getServer();
        Order o = EliteService.order(server);
        Order.Member m = EliteService.member(sp);
        Brood b = o.nests.get(nest);
        long day = EconomyService.day(server);
        Brood.Refusal r = Brood.Refusal.NONE;
        switch (b.stage) {
            case Brood.EMPTY -> {
                int[] pair = pair(m.cane);
                if (pair == null) {
                    say(sp, "need_pair");
                    return Brood.Refusal.NO_PAIR;
                }
                r = b.lay(pair[0], pair[1], day, new java.util.SplittableRandom(sp.getRandom().nextLong()));
                say(sp, "laid", species(pair[0]), species(pair[1]));
            }
            case Brood.LARVA -> {
                ItemStack held = sp.getMainHandItem();
                r = b.feed(BuiltInRegistries.ITEM.getKey(held.getItem()).getPath());
                if (r == Brood.Refusal.NONE) {
                    held.consume(1, sp);
                    say(sp, "fed", Order.power(b.piece), Order.days(b.piece));
                } else if (r == Brood.Refusal.WRONG_FLOWER) say(sp, "wants", flower(b));
                else say(sp, "full", b.left(day));
            }
            case Brood.ADULT -> {
                if (o.store(sp.getUUID(), b.piece) == Order.Refusal.FULL) {
                    say(sp, "cane_full", Order.CANE);
                    return Brood.Refusal.FULL;
                }
                m.raised = true;
                m.seen |= 1 << Order.piece(Order.kind(b.piece), Order.species(b.piece));
                say(sp, "taken", species(b.piece), Order.power(b.piece), Order.days(b.piece));
                b.clear();
            }
            default -> {
                say(sp, b.stage == Brood.EGG ? "egg" : "pupa", b.left(day));
                return Brood.Refusal.NOT_READY;
            }
        }
        if (r != Brood.Refusal.NONE) return r;
        EliteSavedData.get(server).setDirty();
        BlockPos at = NESTS.get(nest);
        sp.level().sendParticles(new DustParticleOptions(Order.kind(b.piece) == Order.MOTH ? 0x8A3FF0 : 0xFF3FB0, 0.9F), at.getX() + 0.5, at.getY() + 1.1, at.getZ() + 0.5, 24, 0.3, 0.3, 0.3, 0.02);
        sp.level().playSound(null, at, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1, 1.3F);
        if (body != null) refresh(body, b, day);
        return r;
    }

    /** Dva kusy rovnakého rodu z palice; radšej naposledy vložené. */
    private static int @org.jspecify.annotations.Nullable [] pair(List<Integer> cane) {
        for (int i = cane.size() - 1; i > 0; i--) for (int j = i - 1; j >= 0; j--) if (Order.kind(cane.get(i)) == Order.kind(cane.get(j))) return new int[] {cane.get(i), cane.get(j)};
        return null;
    }
}
