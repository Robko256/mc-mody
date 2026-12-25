package sk.realms.elite.reign;

import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.astral.AstralService;
import sk.realms.elite.core.Order;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Reign.Refusal;
import sk.realms.elite.core.Reign.Servant;
import sk.realms.elite.net.EliteNetwork;
import sk.realms.elite.world.EliteService;

/**
 * Zakladateľ mimo svojho tela: v tele agenta, alebo ako astrálna projekcia, ktorú vidia len vybraní. Jeho telo ostáva stáť tam, kde
 * ho opustil, a dá sa mu ublížiť; vtedy sa doň hneď vráti. Odkiaľ odišiel, je uložené, takže sa vráti aj po páde servera.
 */
public final class Possession {
    private static final String TAG = "realms_elite_husk";
    private static int stepReady;

    private Possession() {
    }

    static void reset() { stepReady = 0; }

    private static Reign.@Nullable Away away(MinecraftServer server) { return ReignService.reign(server).away; }

    /** Zakladateľ je práve mimo svojho tela. */
    public static boolean away(ServerPlayer sp) { return away(sp.level().getServer()) != null && EliteService.founder(sp); }

    public static boolean projecting(ServerPlayer sp) { return away(sp) && away(sp.level().getServer()).servant == 0; }

    private static @Nullable Servant driving(ServerPlayer sp) { return away(sp) ? ReignService.reign(sp.level().getServer()).servant(away(sp.level().getServer()).servant) : null; }

    /** Podoba, ktorú má zakladateľ mimo tela; −1 = je vo svojom tele. */
    public static int look(ServerPlayer sp) {
        if (!away(sp)) return -1;
        Servant s = driving(sp);
        return s != null ? Reign.LOOK + s.identity : Order.model(true, EliteService.member(sp).spirit);
    }

    /** Smie tento hráč projekciu vidieť? */
    public static boolean visible(ServerPlayer watcher, ServerPlayer seen) {
        if (watcher == seen || !projecting(seen)) return true;
        int who = away(seen.level().getServer()).seen;
        return who == 2 || who == 1 && EliteService.order(seen.level().getServer()).seats.contains(watcher.getUUID().toString());
    }

    static boolean husk(Entity e) { return e instanceof Mannequin && e.entityTags().contains(TAG); }

    // ------------------------------------------------------------------ odchod a návrat

    /** Prevezme telo agenta. */
    public static Refusal drive(ServerPlayer sp, Servant s) {
        MinecraftServer server = sp.level().getServer();
        if (!EliteService.acting(sp)) return Refusal.NOT_FOUNDER;
        if (away(server) != null || sk.realms.elite.astral.Meeting.host(sp)) return Refusal.BUSY;
        if (s.being || !s.magic) return Refusal.NO_TARGET;
        if (s.down > 0) return Refusal.RESTING;
        ServerLevel level = ReignService.level(server, s.level);
        if (level == null) return Refusal.NO_PLACE;
        FormEntity b = ReignService.body(s);
        Vec3 at = b != null ? b.position() : new Vec3(s.x, s.y, s.z);
        float yaw = b != null ? b.getYRot() : sp.getYRot();
        s.driven = true;
        if (b != null) b.discard();
        leave(sp, s.id, 0);
        AstralService.go(sp, level, at, yaw);
        ReignService.reign(server).driven = true;
        ReignService.dirty(server);
        EliteService.restore(sp);
        sp.sendOverlayMessage(Component.translatable("realms_elite.reign.driving", ReignService.name(s)));
        return Refusal.NONE;
    }

    /** Vyšle astrálnu projekciu k miestu; {@code seen}: 0 vidí ju len on, 1 Elita, 2 všetci. */
    public static Refusal project(ServerPlayer sp, ServerLevel level, Vec3 to, int seen) {
        MinecraftServer server = sp.level().getServer();
        if (!EliteService.acting(sp)) return Refusal.NOT_FOUNDER;
        if (away(server) != null || sk.realms.elite.astral.Meeting.host(sp)) return Refusal.BUSY;
        leave(sp, 0, seen);
        AstralService.go(sp, level, to, sp.getYRot());
        ReignService.reign(server).projected = true;
        ReignService.dirty(server);
        show(sp);
        sp.sendOverlayMessage(Component.translatable("realms_elite.reign.projecting"));
        return Refusal.NONE;
    }

    public static void seen(ServerPlayer sp, int seen) {
        if (!projecting(sp)) return;
        away(sp.level().getServer()).seen = Math.floorMod(seen, 3);
        ReignService.dirty(sp.level().getServer());
        show(sp);
    }

    /** Každému pošle to, čo má vidieť. */
    private static void show(ServerPlayer sp) {
        EliteService.restore(sp);
        for (ServerPlayer p : sp.level().players()) if (p != sp) EliteNetwork.lookTo(p, sp, visible(p, sp) ? look(sp) : Reign.HIDDEN);
    }

    private static void leave(ServerPlayer sp, int servant, int seen) {
        if (sp.containerMenu != sp.inventoryMenu) sp.closeContainer();
        sp.stopRiding();
        Reign.Away a = new Reign.Away();
        a.servant = servant;
        a.seen = seen;
        a.level = ReignService.id(sp.level());
        a.x = sp.getX();
        a.y = sp.getY();
        a.z = sp.getZ();
        a.yaw = sp.getYRot();
        a.health = sp.getHealth();
        int look = EliteService.shown(sp);
        Mannequin body = EntityType.MANNEQUIN.create(sp.level(), EntitySpawnReason.TRIGGERED);
        if (body != null) {
            body.setComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(sp.getGameProfile()));
            body.addTag(TAG);
            body.snapTo(sp.position(), sp.getYRot(), 0);
            body.setYHeadRot(sp.getYRot());
            body.setYBodyRot(sp.getYRot());
            body.setSilent(true);
            for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) if (slot.isArmor()) body.setItemSlot(slot, ItemCopy.look(sp.getItemBySlot(slot)));
            a.husk = body.getUUID().toString();
        }
        ReignService.reign(sp.level().getServer()).away = a;
        ReignService.dirty(sp.level().getServer());
        if (body == null) return;
        sp.level().addFreshEntity(body);
        // Kto stál v magickej podobe, toho telo v nej aj ostane.
        for (ServerPlayer p : sp.level().players()) EliteNetwork.lookTo(p, body.getUUID(), look);
    }

    /** Brnenie na opustenom tele je len obraz: nedá sa zobrať a nikdy nevypadne. */
    private static final class ItemCopy {
        static net.minecraft.world.item.ItemStack look(net.minecraft.world.item.ItemStack worn) {
            net.minecraft.world.item.ItemStack s = worn.copy();
            if (!s.isEmpty()) net.minecraft.world.item.enchantment.EnchantmentHelper.updateEnchantments(s, m -> m.removeIf(e -> true));
            return s;
        }
    }

    /** Návrat do vlastného tela. */
    public static void back(MinecraftServer server) {
        Reign r = ReignService.reign(server);
        Reign.Away a = r.away;
        ServerPlayer sp = ReignService.founder(server);
        if (a == null || sp == null) return;
        r.away = null;
        Servant s = r.servant(a.servant);
        if (s != null) {
            s.driven = false;
            s.level = ReignService.id(sp.level());
            s.x = s.px = sp.getX();
            s.y = s.py = sp.getY();
            s.z = s.pz = sp.getZ();
        }
        ServerLevel level = ReignService.level(server, a.level);
        if (level == null) level = server.overworld();
        AstralService.go(sp, level, new Vec3(a.x, a.y, a.z), a.yaw);
        sp.setHealth(Math.clamp(a.health, 1, sp.getMaxHealth()));
        if (!a.husk.isEmpty()) {
            Entity body = level.getEntity(UUID.fromString(a.husk));
            if (body != null) body.discard();
        }
        ReignService.dirty(server);
        EliteService.restore(sp);
        for (ServerPlayer p : sp.level().players()) if (p != sp) EliteNetwork.lookTo(p, sp, EliteService.shown(sp));
        if (s != null) ReignService.embody(server, s);
    }

    // ------------------------------------------------------------------ v cudzom tele

    /** Kláves premeny v tele agenta použije jeho moc na to, na čo sa zakladateľ pozerá; v zakrádaní sa vráti do seba. */
    public static boolean key(ServerPlayer sp) {
        if (!away(sp)) return false;
        MinecraftServer server = sp.level().getServer();
        Servant s = driving(sp);
        if (s == null || sp.isShiftKeyDown()) {
            back(server);
            return true;
        }
        Reign.Power p = s.power();
        if (s.rest[p.ordinal()] > 0) {
            sp.sendOverlayMessage(Component.translatable("realms_elite.reign.rest", s.rest[p.ordinal()]));
            return true;
        }
        LivingEntity target = target(sp, 40);
        Vec3 spot = target != null ? target.position() : sp.pick(24, 1, false).getLocation();
        s.x = sp.getX();
        s.y = sp.getY();
        s.z = sp.getZ();
        if (Arcana.use(server, sp.level(), sp.position(), sp, null, s, p, new ReignService.Aim(sp.level(), spot, target))) {
            s.rest[p.ordinal()] = p.rest * 100 / s.boost();
            sp.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        } else sp.sendOverlayMessage(Component.translatable("realms_elite.reign.no_target"));
        return true;
    }

    /** Na koho sa pozerá. */
    public static @Nullable LivingEntity target(ServerPlayer sp, double reach) {
        Vec3 eye = sp.getEyePosition(), end = eye.add(sp.getViewVector(1).scale(reach));
        HitResult wall = sp.pick(reach, 1, false);
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(sp.level(), sp, eye, end, new AABB(eye, end).inflate(1), e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator() && !(e instanceof sk.realms.elite.world.InsectEntity), 0.4F);
        return hit != null && hit.getEntity() instanceof LivingEntity l ? l : null;
    }

    // ------------------------------------------------------------------ presun

    /** Osobný presun: kláves ho prenesie na miesto, na ktoré sa pozerá (najviac 64 blokov). Len v magickej podobe. */
    public static Refusal step(ServerPlayer sp) {
        if (!EliteService.acting(sp)) return Refusal.NOT_FOUNDER;
        if (!EliteService.magic(sp)) return Refusal.MAGIC;
        MinecraftServer server = sp.level().getServer();
        if (sk.realms.elite.astral.Meeting.host(sp)) return Refusal.BUSY;
        if (server.getTickCount() < stepReady) return Refusal.RESTING;
        HitResult hit = sp.pick(64, 1, false);
        Vec3 look = sp.getViewVector(1), end = hit.getLocation();
        // Keď sa na konci pohľadu nedá stáť (stena, nenačítaný kraj sveta), skúša bližšie po tej istej voľnej priamke.
        double far = end.distanceTo(sp.getEyePosition());
        for (double back = hit.getType() == HitResult.Type.MISS ? 0 : 0.4; back < far; back += back < 4 ? 0.4 : 3) for (double up : new double[] {0, 0.6, 1.05, -0.9, -1.6}) {
            Vec3 to = end.subtract(look.scale(back)).add(0, up, 0);
            if (to.distanceToSqr(sp.position()) < 4 || !sp.level().isInWorldBounds(net.minecraft.core.BlockPos.containing(to)) || !sp.level().noCollision(sp, sp.getDimensions(sp.getPose()).makeBoundingBox(to))) continue;
            stepReady = server.getTickCount() + 30;
            travel(sp, sp.level(), to);
            return Refusal.NONE;
        }
        return Refusal.NO_PLACE;
    }

    static void travel(ServerPlayer sp, ServerLevel level, Vec3 to) {
        AstralService.go(sp, level, to, sp.getYRot());
        ReignService.reign(level.getServer()).stepped = true;
        ReignService.dirty(level.getServer());
    }

    // ------------------------------------------------------------------ udalosti

    static void tick(MinecraftServer server) {
        Reign.Away a = away(server);
        if (a == null || server.getTickCount() % 20 != 0) return;
        ServerPlayer sp = ReignService.founder(server);
        if (sp == null) return;
        Servant s = driving(sp);
        if (a.servant != 0 && s == null || !EliteService.acting(sp)) {
            back(server);
            return;
        }
        if (s != null) {
            s.level = ReignService.id(sp.level());
            s.x = sp.getX();
            s.y = sp.getY();
            s.z = sp.getZ();
        }
    }

    static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGH, LivingIncomingDamageEvent.class, e -> {
            LivingEntity hurt = e.getEntity();
            if (!(hurt.level() instanceof ServerLevel level)) return;
            MinecraftServer server = level.getServer();
            // Zranené opustené telo pritiahne zakladateľa späť a úder dostane on.
            if (husk(hurt)) {
                e.setCanceled(true);
                Reign.Away a = away(server);
                ServerPlayer sp = ReignService.founder(server);
                if (a == null || !hurt.getUUID().toString().equals(a.husk)) hurt.discard();
                else if (sp != null) {
                    float damage = e.getAmount();
                    var source = e.getSource();
                    server.execute(() -> {
                        back(server);
                        sp.sendSystemMessage(Component.translatable("realms_elite.reign.pulled").withStyle(ChatFormatting.LIGHT_PURPLE));
                        sp.hurtServer(sp.level(), source, damage);
                    });
                }
                return;
            }
            if (hurt instanceof ServerPlayer sp && away(sp)) {
                Servant s = driving(sp);
                if (s == null) {
                    e.setCanceled(true);
                    return;
                }
                // Smrteľný úder zasiahne agenta, nie zakladateľa.
                if (e.getAmount() >= sp.getHealth()) {
                    e.setCanceled(true);
                    server.execute(() -> {
                        back(server);
                        FormEntity b = ReignService.embody(server, s);
                        if (b != null) ReignService.beaten(b, null);
                    });
                }
            }
            // Znehybnený nikoho nezraní a uväzneného v bubline nezraní nikto.
            if (Arcana.held(e.getSource().getEntity())) e.setCanceled(true);
        });
        bus.addListener(EntityJoinLevelEvent.class, e -> {
            if (!e.getLevel().isClientSide() && husk(e.getEntity()) && e.loadedFromDisk()) {
                Reign.Away a = away(((ServerLevel) e.getLevel()).getServer());
                if (a == null || !e.getEntity().getUUID().toString().equals(a.husk)) e.setCanceled(true);
            }
        });
        bus.addListener(PlayerEvent.StartTracking.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer watcher)) return;
            if (e.getTarget() instanceof ServerPlayer seen && !visible(watcher, seen)) EliteNetwork.lookTo(watcher, seen, Reign.HIDDEN);
            ServerPlayer f = husk(e.getTarget()) ? ReignService.founder(watcher.level().getServer()) : null;
            if (f != null && EliteService.member(f) != null && EliteService.member(f).magic) EliteNetwork.lookTo(watcher, e.getTarget().getUUID(), Order.model(false, EliteService.member(f).look));
        });
        // Projekcia je len obraz: nestavia, neláme, neudrie a nič nezdvihne.
        bus.addListener(PlayerInteractEvent.RightClickBlock.class, e -> { if (e.getEntity() instanceof ServerPlayer sp && projecting(sp)) e.setCanceled(true); });
        bus.addListener(PlayerInteractEvent.LeftClickBlock.class, e -> { if (e.getEntity() instanceof ServerPlayer sp && projecting(sp)) e.setCanceled(true); });
        bus.addListener(BreakBlockEvent.class, e -> { if (e.getPlayer() instanceof ServerPlayer sp && projecting(sp)) e.setCanceled(true); });
        bus.addListener(AttackEntityEvent.class, e -> { if (e.getEntity() instanceof ServerPlayer sp && projecting(sp)) e.setCanceled(true); });
        bus.addListener(net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Pre.class, e -> { if (e.getPlayer() instanceof ServerPlayer sp && projecting(sp)) e.setCanPickup(net.minecraft.util.TriState.FALSE); });
        // Čo projekcia povie, počujú len tí, čo ju vidia a stoja blízko.
        bus.addListener(ServerChatEvent.class, e -> {
            ServerPlayer from = e.getPlayer();
            if (!projecting(from)) return;
            e.setCanceled(true);
            Component line = Component.translatable("realms_elite.meeting.says", Component.translatable("realms_elite.meeting.voice"), e.getRawText()).withStyle(ChatFormatting.LIGHT_PURPLE);
            for (ServerPlayer p : from.level().players()) if (p == from || visible(p, from) && p.distanceToSqr(from) < 32 * 32) p.sendSystemMessage(line);
        });
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> { if (e.getEntity() instanceof ServerPlayer sp && away(sp)) sp.level().getServer().execute(() -> back(sp.level().getServer())); });
        bus.addListener(sk.realms.economy.mind.MindEvent.class, e -> { if (e.kind() == sk.realms.economy.mind.MindEvent.Kind.GONE) ReignService.gone(e.server(), e.person()); });
    }
}
