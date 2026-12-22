package sk.realms.economy.world;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.content.CompanyRegistryBlock;
import sk.realms.economy.menu.PowerMenu;
import sk.realms.economy.power.MagnateBook;
import sk.realms.economy.power.PowerState;

/**
 * Magnát príde s ponukou kočom k registru firiem, keď je majiteľ firmy nablízku. Postavy sú dočasné: nehýbu sa, nedajú sa zabiť,
 * neukladajú sa do sveta a zmiznú po odpovedi alebo keď hráč odíde. Nenačítajú žiadny kúsok sveta.
 */
public final class MagnateVisits {
    private static final String TAG = "realms_visit", MAIN = "realms_visit_magnate";
    private static final int SEARCH = 12, HEIGHT = 4, LEAVE_AFTER = 6_000, FAR = 64, GAP = 1_200;

    private static final class Visit {
        ServerLevel level;
        String owner;
        long since;
        List<Entity> cast = new ArrayList<>();
        BlockPos at;
    }

    private static final Map<String, Visit> VISITS = new HashMap<>();
    private static final Map<String, Long> NEXT = new HashMap<>();

    private MagnateVisits() {
    }

    static void register(IEventBus bus) {
        bus.addListener(EntityJoinLevelEvent.class, e -> {
            // Zvyšok po páde servera sa do sveta nevráti.
            if (e.loadedFromDisk() && e.getEntity().entityTags().contains(TAG)) e.setCanceled(true);
        });
        bus.addListener(PlayerInteractEvent.EntityInteract.class, e -> {
            if (!e.getTarget().entityTags().contains(TAG)) return;
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (e.getHand() == InteractionHand.MAIN_HAND && e.getEntity() instanceof ServerPlayer p) talk(p, e.getTarget());
        });
    }

    static void clear() {
        VISITS.clear();
        NEXT.clear();
    }

    public static void talk(ServerPlayer p, Entity target) {
        for (var v : VISITS.entrySet()) {
            if (!v.getValue().cast.contains(target)) continue;
            if (v.getValue().owner.equals(p.getUUID().toString())) PowerMenu.open(p, PowerMenu.Kind.OFFER, null, null, v.getKey());
            else p.sendSystemMessage(Component.translatable("realms_economy.visit.not_you"), true);
            return;
        }
    }

    static void tick(MinecraftServer server, PowerState s) {
        if (s.magnates.offers.isEmpty() && VISITS.isEmpty()) return;
        long now = server.overworld().getGameTime();
        for (var it = VISITS.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            Visit v = e.getValue();
            ServerPlayer p = server.getPlayerList().getPlayer(UUID.fromString(v.owner));
            boolean open = s.magnates.offers.stream().anyMatch(o -> o.company.equals(e.getKey()));
            boolean near = p != null && p.level() == v.level && p.blockPosition().closerThan(v.at, FAR);
            if (open && near && now - v.since < LEAVE_AFTER) continue;
            v.cast.forEach(Entity::discard);
            NEXT.put(e.getKey(), now + GAP);
            it.remove();
        }
        for (MagnateBook.Offer o : List.copyOf(s.magnates.offers)) {
            if (VISITS.containsKey(o.company) || NEXT.getOrDefault(o.company, 0L) > now) continue;
            ServerPlayer p = server.getPlayerList().getPlayer(UUID.fromString(o.owner));
            BlockPos registry = p == null ? null : registry(p);
            if (registry != null && arrive(p, registry, o)) {
                o.visited = true;
                PowerSavedData.get(server).setDirty();
            }
        }
    }

    /** Po odpovedi koč odíde. */
    static void leave(MinecraftServer server, String company) {
        Visit v = VISITS.remove(company);
        if (v != null) v.cast.forEach(Entity::discard);
    }

    private static @Nullable BlockPos registry(ServerPlayer p) {
        BlockPos at = p.blockPosition();
        for (BlockPos b : BlockPos.withinManhattan(at, SEARCH, HEIGHT, SEARCH)) {
            if (p.level().isLoaded(b) && p.level().getBlockState(b).getBlock() instanceof CompanyRegistryBlock) return b.immutable();
        }
        return null;
    }

    public static boolean arrive(ServerPlayer p, BlockPos registry, MagnateBook.Offer o) {
        ServerLevel level = p.level();
        for (int away = 3; away <= 10; away++) {
            for (BlockPos b : BlockPos.betweenClosed(registry.offset(-away, 0, -away), registry.offset(away, 0, away))) {
                if (Math.max(Math.abs(b.getX() - registry.getX()), Math.abs(b.getZ() - registry.getZ())) != away) continue;
                for (int dy : new int[]{0, -1, 1}) for (int r = 0; r < 4; r++) {
                    BlockPos at = b.offset(0, dy, 0);
                    if (!fits(level, at, r)) continue;
                    spawn(level, at.immutable(), r, o);
                    p.sendSystemMessage(Component.translatable("realms_economy.visit.arrived", Component.translatable("realms_economy.magnate." + o.magnate)));
                    return true;
                }
            }
        }
        return false;
    }

    /** Rovné voľné miesto 10 × 6 blokov: vzadu koč s koňmi, vpredu koberec s magnátom a strážou. */
    private static boolean fits(ServerLevel level, BlockPos at, int r) {
        for (int x = -5; x <= 5; x++) for (int z = -2; z <= 4; z++) {
            BlockPos b = at.offset((int) turnX(x, z, r), 0, (int) turnZ(x, z, r));
            if (!level.isLoaded(b) || !level.getBlockState(b.below()).isFaceSturdy(level, b.below(), net.minecraft.core.Direction.UP)) return false;
            for (int y = 0; y < 4; y++) if (!level.getBlockState(b.above(y)).getCollisionShape(level, b.above(y)).isEmpty()) return false;
        }
        return true;
    }

    private static double turnX(double x, double z, int r) { return switch (r) { case 0 -> x; case 1 -> -z; case 2 -> -x; default -> z; }; }
    private static double turnZ(double x, double z, int r) { return switch (r) { case 0 -> z; case 1 -> x; case 2 -> -z; default -> -x; }; }

    /** Zostava zo schváleného návrhu; {@code at} je miesto pod kočom, {@code r} počet štvrťotočení. */
    public static void spawn(ServerLevel level, BlockPos at, int r, MagnateBook.Offer o) {
        Visit v = new Visit();
        v.level = level;
        v.owner = o.owner;
        v.since = level.getServer().overworld().getGameTime();
        v.at = at;
        add(v, at, r, 0, 2.1, 0, 0, "item_display", "view_range:2f,item:{id:\"minecraft:stick\",count:1,components:{\"minecraft:item_model\":\"realms_economy:magnate_coach\"}},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[1.4f,1.4f,1.4f]}");
        for (double z : new double[]{-0.7, 0.8}) add(v, at, r, -3.9, 0, z, 90, "horse", "Variant:0,Tame:1b,equipment:{saddle:{id:\"minecraft:saddle\",count:1}}");
        for (int x = -1; x <= 4; x++) for (int z = 2; z <= 3; z++) add(v, at, r, x - 0.5 * side(r, true), 0, z - 0.5 * side(r, false), 0, "block_display", "block_state:{Name:\"minecraft:red_carpet\"}");
        Entity m = add(v, at, r, 1.6, 0.07, 2.8, 15, "villager", "VillagerData:{profession:\"minecraft:cartographer\",level:5,type:\"minecraft:swamp\"}");
        if (m != null) {
            m.addTag(MAIN);
            m.setCustomName(Component.translatable("realms_economy.magnate." + o.magnate));
            m.setCustomNameVisible(true);
        }
        add(v, at, r, 4.2, 0.07, 2, 30, "villager", "VillagerData:{profession:\"minecraft:weaponsmith\",level:2,type:\"minecraft:plains\"}");
        add(v, at, r, -1.9, 0, 2.6, -15, "villager", "VillagerData:{profession:\"minecraft:weaponsmith\",level:2,type:\"minecraft:plains\"}");
        VISITS.put(o.company, v);
    }

    /** Kus koberca má počiatok v rohu bloku, preto sa pri otočení posunie tak, aby vždy vyplnil celý blok. */
    private static double side(int r, boolean x) { return switch (r) { case 0 -> 1; case 1 -> x ? 1 : -1; case 2 -> -1; default -> x ? -1 : 1; }; }

    private static @Nullable Entity add(Visit v, BlockPos at, int r, double x, double y, double z, float yaw, String type, String data) {
        double wx = at.getX() + 0.5 + turnX(x, z, r), wz = at.getZ() + 0.5 + turnZ(x, z, r);
        // Jednotlivé kusy koberca sú zarovnané na bloky a netočia sa.
        float turn = type.equals("block_display") ? 0 : yaw + 90F * r;
        try {
            Entity e = EntityType.loadEntityRecursive(TagParser.parseCompoundFully("{id:\"minecraft:" + type + "\",NoAI:1b,Silent:1b,Invulnerable:1b,NoGravity:1b,Rotation:[" + turn + "f,0f]," + data + "}"),
                    v.level, EntitySpawnReason.EVENT, x0 -> {
                        x0.snapTo(wx, at.getY() + y, wz, turn, 0);
                        x0.setYHeadRot(turn);
                        x0.setYBodyRot(turn);
                        return x0;
                    });
            if (e == null) return null;
            e.addTag(TAG);
            if (!v.level.addFreshEntity(e)) return null;
            v.cast.add(e);
            return e;
        } catch (CommandSyntaxException ex) {
            RealmsEconomy.LOGGER.error("Návšteva magnáta: {}", ex.getMessage());
            return null;
        }
    }

    /** Pre testy: koľko postáv návštevy stojí vo svete. */
    public static int cast(String company) { return VISITS.containsKey(company) ? VISITS.get(company).cast.size() : 0; }

    public static @Nullable Entity magnate(String company) {
        if (!VISITS.containsKey(company)) return null;
        for (Entity e : VISITS.get(company).cast) if (e.entityTags().contains(MAIN)) return e;
        return null;
    }
}
