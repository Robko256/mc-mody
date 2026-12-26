package sk.realms.elite.astral;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.people.Person;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.core.Order;
import sk.realms.elite.world.EliteSavedData;
import sk.realms.elite.world.EliteService;
import sk.realms.elite.world.InsectEntity;

/**
 * Spojenie: zakladateľ vojde za človekom a ten uvidí svet, v ktorom sú len oni dvaja. Miesto leží ďaleko od ostrova v tej istej
 * dimenzii. Hráč sa tam naozaj presunie a po skončení sa vráti presne na svoje miesto; z človeka sveta príde len obraz
 * ({@link EchoEntity}) a jeho telo žije ďalej. Naraz beží jedno spojenie. Odkiaľ kto prišiel, je uložené v Elite, takže sa vráti
 * aj po odpojení alebo páde servera.
 */
public final class Meeting {
    /** O koľko chunkov je miesto spojenia posunuté od ostrova (tools/art/elite/astral/meeting.py ho kreslí okolo nuly). */
    static final int CHUNK = 256;
    private static final double X = CHUNK * 16 + 0.5, Y = 101;
    private static final Vec3 HOST = new Vec3(X, Y, 5.5), GUEST = new Vec3(X, Y, -4.5);
    /** Najdlhšie spojenie, kedy sa mu hráč môže začať brániť, ako dlho sa musí brániť a prestávka pred ďalším (sekundy). */
    public static final int LONGEST = 600, HOLD = 60, STRUGGLE = 3, REST = 300;

    private static final class Live {
        UUID host, guest;
        boolean player;
        String name = "";
        int since, struggle;
        /** Ultrakuma: vôľa je zlomená a ponuka nesie dva city. */
        boolean ultra;
        /** Argosovo telo, ktoré zatiaľ stojí tam, odkiaľ prišiel. */
        @Nullable Entity standin;
        @Nullable EchoEntity echo;
    }

    private static @Nullable Live live;
    /** Hráč → tik servera, od ktorého ho možno znova vtiahnuť. */
    private static final Map<UUID, Integer> RESTING = new HashMap<>();

    public enum Refusal { NONE, NOT_FOUNDER, BUSY, NO_MIND, RESTING, CLOSED }

    private Meeting() { }

    static void register(IEventBus bus) {
        IslandUpgrade.register(bus);
        bus.addListener(PlayerInteractEvent.EntityInteract.class, e -> {
            // To isté gesto ako premena, len mierené na človeka. Klient ho musí zrušiť tiež, inak by použil aj palicu.
            if (e.getHand() != InteractionHand.MAIN_HAND || !e.getEntity().isShiftKeyDown() || !e.getItemStack().is(EliteContent.CANE.get())) return;
            if (!(e.getTarget() instanceof LivingEntity target) || target instanceof InsectEntity || target instanceof EchoEntity) return;
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            if (!(e.getEntity() instanceof ServerPlayer sp)) return;
            Refusal r = begin(sp, target);
            if (r != Refusal.NONE && r != Refusal.NOT_FOUNDER) sp.sendOverlayMessage(Component.translatable("realms_elite.meeting." + r.name().toLowerCase(java.util.Locale.ROOT)));
        });
        // V spojení sa nič nestavia, nehádže ani nevylieva.
        bus.addListener(PlayerInteractEvent.RightClickBlock.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && zone(sp)) e.setCanceled(true);
        });
        bus.addListener(PlayerInteractEvent.RightClickItem.class, e -> {
            if (e.getEntity() instanceof ServerPlayer sp && zone(sp) && !e.getItemStack().is(EliteContent.CANE.get())) e.setCanceled(true);
        });
        // Čo si povedia, počujú len oni dvaja; meno zakladateľa v podobe ostane skryté.
        bus.addListener(ServerChatEvent.class, e -> {
            ServerPlayer from = e.getPlayer();
            Live m = live;
            if (m == null || !zone(from)) return;
            e.setCanceled(true);
            Component who = from.getUUID().equals(m.host) ? Component.translatable("realms_elite.meeting.voice") : from.getDisplayName();
            Component line = Component.translatable("realms_elite.meeting.says", who, e.getRawText()).withStyle(ChatFormatting.LIGHT_PURPLE);
            for (UUID id : new UUID[] {m.host, m.guest}) {
                ServerPlayer to = from.level().getServer().getPlayerList().getPlayer(id);
                if (to != null) to.sendSystemMessage(line);
            }
        });
    }

    public static void reset() {
        live = null;
        RESTING.clear();
    }

    /** Stojí hráč na mieste spojenia? */
    public static boolean zone(ServerPlayer sp) { return AstralService.inside(sp) && sp.getX() > CHUNK * 8; }

    /** Práve vedie spojenie. */
    public static boolean host(ServerPlayer sp) { return live != null && live.host.equals(sp.getUUID()); }

    /** Človek sveta, s ktorým zakladateľ práve hovorí; {@code null} = nikto alebo hráč. */
    public static @Nullable UUID person(ServerPlayer sp) { return host(sp) && !live.player ? live.guest : null; }

    static String name() { return live == null ? "" : live.name; }

    static int left(MinecraftServer server) { return live == null ? 0 : Math.max(0, LONGEST - age(server)); }

    private static int age(MinecraftServer server) { return (server.getTickCount() - live.since) / 20; }

    /** Telo, ktoré Argos nechal stáť počas spojenia. */
    public static boolean standin(Entity e) { return live != null && live.standin == e; }

    /** Vtiahne človeka do Astrálu. */
    public static Refusal begin(ServerPlayer sp, Entity target) { return begin(sp, target, false); }

    public static Refusal begin(ServerPlayer sp, Entity target, boolean ultra) { return begin(sp, target, ultra, target instanceof ServerPlayer p ? p.getUUID() : Folk.of(target)); }

    /** To isté na diaľku: stačí vedieť o koho ide, telo ani načítaný svet netreba. */
    public static Refusal begin(ServerPlayer sp, UUID who) {
        ServerPlayer p = sp.level().getServer().getPlayerList().getPlayer(who);
        Folk.Where w = p != null ? null : Folk.where(sp.level().getServer(), who);
        return begin(sp, p != null ? p : w == null ? null : w.body(), false, who);
    }

    private static Refusal begin(ServerPlayer sp, @Nullable Entity target, boolean ultra, @Nullable UUID id) {
        MinecraftServer server = sp.level().getServer();
        if (!EliteService.acting(sp)) return Refusal.NOT_FOUNDER;
        if (live != null || target == sp || sk.realms.elite.reign.Possession.away(sp)) return Refusal.BUSY;
        ServerLevel astral = server.getLevel(AstralService.ASTRAL);
        if (astral == null) return Refusal.CLOSED;
        Live m = new Live();
        m.host = sp.getUUID();
        m.since = server.getTickCount();
        m.ultra = ultra;
        ServerPlayer other = target instanceof ServerPlayer p ? p : null;
        if (other != null) {
            if (RESTING.getOrDefault(other.getUUID(), 0) > server.getTickCount()) return Refusal.RESTING;
            if (!other.isAlive() || other.isSpectator()) return Refusal.NO_MIND;
            m.guest = other.getUUID();
            m.player = true;
            m.name = other.getGameProfile().name();
        } else {
            Folk.Person who = id == null ? null : Folk.find(server, id);
            if (who == null) return Refusal.NO_MIND;
            m.guest = id;
            m.name = who.name();
        }
        astral.getChunk(CHUNK, 0);
        astral.getChunk(CHUNK, -1);
        if (other != null) travel(other, astral, GUEST, 0);
        else {
            EchoEntity echo = EliteContent.ECHO.get().create(astral, EntitySpawnReason.TRIGGERED);
            if (echo == null) return Refusal.CLOSED;
            if (target instanceof Person p) echo.as(p.look(), p.stage());
            else echo.as(Person.lookOf(m.guest), 1);
            echo.snapTo(GUEST.x, GUEST.y, GUEST.z, 0, 0);
            echo.setYHeadRot(0);
            echo.setYBodyRot(0);
            echo.setCustomName(Folk.name(m.name));
            m.echo = echo;
        }
        m.standin = sk.realms.elite.reign.Possession.husk(sp, EliteService.shown(sp));
        travel(sp, astral, HOST, 180);
        grow(sp, true);
        if (m.echo != null) astral.addFreshEntity(m.echo);
        live = m;
        glow(server);
        EliteService.member(sp).met = true;
        EliteSavedData.get(server).setDirty();
        sp.sendOverlayMessage(Component.translatable(m.player ? "realms_elite.meeting.host.player" : "realms_elite.meeting.host.person", Folk.name(m.name)));
        if (other != null) other.sendOverlayMessage(Component.translatable("realms_elite.meeting.guest"));
        return Refusal.NONE;
    }

    private static void travel(ServerPlayer sp, ServerLevel astral, Vec3 to, float yaw) {
        if (sp.containerMenu != sp.inventoryMenu) sp.closeContainer();
        Order.Origin from = new Order.Origin();
        from.level = sp.level().dimension().identifier().toString();
        from.at = new double[] {sp.getX(), sp.getY(), sp.getZ(), sp.getYRot()};
        EliteService.order(astral.getServer()).origins.put(sp.getUUID().toString(), from);
        AstralService.go(sp, astral, to, yaw);
    }

    /** V cudzej mysli je oveľa väčší než ten, komu patrí. */
    private static void grow(ServerPlayer sp, boolean on) {
        var a = sp.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
        if (a == null) return;
        Identifier id = Identifier.fromNamespaceAndPath(sk.realms.elite.RealmsElite.MODID, "apparition");
        a.removeModifier(id);
        if (on) a.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(id, 0.6, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** Vonku: obeti aj Argosovmu telu svieti na tvári tá istá maska a obeť okolie nevníma. */
    private static void glow(MinecraftServer server) {
        if (live.standin != null) sk.realms.elite.reign.PlumeNetwork.near(live.standin, new sk.realms.elite.reign.PlumeNetwork.Fx(sk.realms.elite.reign.PlumeNetwork.MASK, live.standin.getId(), 30));
        Folk.Where w = live.player ? null : Folk.where(server, live.guest);
        if (w == null || !(w.body() instanceof LivingEntity body) || body.isRemoved()) return;
        sk.realms.elite.reign.ReignService.daze(body);
        sk.realms.elite.reign.PlumeNetwork.near(body, new sk.realms.elite.reign.PlumeNetwork.Fx(sk.realms.elite.reign.PlumeNetwork.MASK, body.getId(), 30));
    }

    /** Ponúkne moc tomu, v koho mysli je. Kto prijme, premení sa a spojenie sa skončí. */
    public static sk.realms.elite.core.Reign.Refusal offer(ServerPlayer sp) {
        Live m = live;
        if (m == null || !host(sp)) return sk.realms.elite.core.Reign.Refusal.NO_TARGET;
        if (m.player) return sk.realms.elite.core.Reign.Refusal.PLAYER;
        sk.realms.elite.core.Reign.Refusal r = sk.realms.elite.reign.ReignService.akumatize(sp, m.guest, m.ultra);
        if (r == sk.realms.elite.core.Reign.Refusal.NONE) end(sp.level().getServer());
        return r;
    }

    /** Ukončí spojenie; obaja sa vrátia, odkiaľ prišli. */
    public static void end(MinecraftServer server) {
        Live m = live;
        if (m == null) return;
        live = null;
        if (m.echo != null) m.echo.discard();
        if (m.standin != null) m.standin.discard();
        if (m.player) RESTING.put(m.guest, server.getTickCount() + REST * 20);
        for (UUID id : new UUID[] {m.host, m.guest}) {
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp != null && zone(sp)) home(sp);
        }
    }

    private static void home(ServerPlayer sp) {
        grow(sp, false);
        MinecraftServer server = sp.level().getServer();
        Order.Origin o = EliteService.order(server).origins.remove(sp.getUUID().toString());
        EliteSavedData.get(server).setDirty();
        if (sp.containerMenu != sp.inventoryMenu) sp.closeContainer();
        ServerLevel to = o == null || o.at == null || o.at.length != 4 ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(o.level)));
        if (to != null) AstralService.go(sp, to, new Vec3(o.at[0], o.at[1], o.at[2]), (float) o.at[3]);
        else {
            TeleportTransition spawn = sp.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING);
            AstralService.go(sp, spawn.newLevel(), spawn.position(), spawn.yRot());
        }
    }

    /** Raz za sekundu. */
    static void tick(MinecraftServer server) {
        ServerLevel astral = server.getLevel(AstralService.ASTRAL);
        if (astral == null) return;
        Live m = live;
        if (m != null) {
            ServerPlayer host = server.getPlayerList().getPlayer(m.host), guest = m.player ? server.getPlayerList().getPlayer(m.guest) : null;
            boolean gone = host == null || !zone(host) || !EliteService.acting(host) || m.player && (guest == null || !zone(guest)) || m.echo != null && m.echo.isRemoved();
            if (guest != null && age(server) >= HOLD) {
                m.struggle = guest.isShiftKeyDown() ? m.struggle + 1 : 0;
                if (m.struggle == 0) guest.sendOverlayMessage(Component.translatable("realms_elite.meeting.struggle", STRUGGLE));
            }
            if (!gone) glow(server);
            if (gone || age(server) >= LONGEST || m.struggle >= STRUGGLE) end(server);
        }
        for (ServerPlayer sp : java.util.List.copyOf(astral.players())) {
            if (!zone(sp) || sp.isSpectator()) continue;
            boolean mine = live != null && (sp.getUUID().equals(live.host) || sp.getUUID().equals(live.guest));
            // Kto tu ostal po prerušenom spojení, vráti sa domov; kto spadol z ostrovčeka, vráti sa naň.
            if (!mine) home(sp);
            else if (sp.getY() < 80) AstralService.go(sp, astral, sp.getUUID().equals(live.host) ? HOST : GUEST, sp.getUUID().equals(live.host) ? 180 : 0);
        }
    }
}
