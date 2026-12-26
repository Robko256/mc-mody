package sk.realms.elite.astral;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Reign.Servant;
import sk.realms.elite.reign.Eyes;
import sk.realms.elite.reign.ReignService;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.core.Akuma;
import sk.realms.elite.core.Order;
import sk.realms.elite.world.EliteSavedData;
import sk.realms.elite.world.EliteService;
import sk.realms.elite.world.InsectEntity;

/**
 * Intrusion: Argos vojde do cudzej mysle, svet okolo zmizne a ostanú len oni dvaja; tak sa rozpráva s človekom aj so svojím služobníkom. Miesto leží ďaleko od ostrova v tej istej
 * dimenzii. Hráč sa tam naozaj presunie a po skončení sa vráti presne na svoje miesto; z človeka sveta príde len obraz
 * ({@link EchoEntity}) a jeho telo žije ďalej. Naraz beží jedno spojenie. Odkiaľ kto prišiel, je uložené v Elite, takže sa vráti
 * aj po odpojení alebo páde servera.
 */
public final class Meeting {
    /** O koľko chunkov je miesto spojenia posunuté od ostrova a ako ďaleko od starého miesta leží (bloky). */
    static final int CHUNK = 256, FAR = 512;
    /** Čierna podlaha pod nimi. */
    private static final int FLOOR = 32;
    private static final double X = CHUNK * 16 + 0.5, Y = 101;
    private static final Vec3 HOST = new Vec3(X, Y, FAR + 3.5), GUEST = new Vec3(X, Y, FAR - 2.5);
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
        @Nullable LivingEntity echo;
        /** Služobník, s ktorým hovorí (0 = človek alebo hráč), a či sa po rozhovore vráti k jeho očiam alebo do jeho tela. */
        int servant, mode;
        /** Podoba, ktorú mu Argos práve ponúka, a sekunda, v ktorej začal hovoriť. */
        @Nullable Akuma offered;
        int from, said;
        /** Koľko sekúnd od prijatia ešte ostávajú spolu. */
        int leave = -1;
    }

    private static @Nullable Live live;
    /** Po štarte servera mohla na mieste ostať scéna z prerušeného rozhovoru. */
    private static boolean staged = true;
    /** Hráč → tik servera, od ktorého ho možno znova vtiahnuť. */
    private static final Map<UUID, Integer> RESTING = new HashMap<>();

    public enum Refusal { NONE, NOT_FOUNDER, BUSY, NO_MIND, RESTING, CLOSED }

    private Meeting() { }

    static void register(IEventBus bus) {
        IslandUpgrade.register(bus);
        bus.addListener(PlayerInteractEvent.EntityInteract.class, e -> {
            // To isté gesto ako premena, len mierené na človeka. Klient ho musí zrušiť tiež, inak by použil aj palicu.
            if (e.getHand() != InteractionHand.MAIN_HAND || !e.getEntity().isShiftKeyDown() || !e.getItemStack().is(EliteContent.CANE.get())) return;
            // Zakrádanie s otvoreným vejárom patrí odvete štítu.
            if (e.getEntity().getCooldowns().isOnCooldown(new net.minecraft.world.item.ItemStack(EliteContent.FAN.get()))) return;
            if (!(e.getTarget() instanceof LivingEntity target) || target instanceof InsectEntity || target instanceof EchoEntity || zone(e.getEntity())) return;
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
            Servant s = m.servant == 0 ? null : ReignService.reign(from.level().getServer()).servant(m.servant);
            if (s != null) Eyes.command(from, s, e.getRawText());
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
        staged = true;
        RESTING.clear();
    }

    /** Stojí hráč na mieste spojenia? */
    public static boolean zone(net.minecraft.world.entity.player.Player p) { return p.level().dimension() == AstralService.ASTRAL && p.getX() > CHUNK * 8; }

    /** Práve vedie spojenie. */
    public static boolean host(ServerPlayer sp) { return live != null && live.host.equals(sp.getUUID()); }

    /** Človek sveta, s ktorým zakladateľ práve hovorí; {@code null} = nikto alebo hráč. */
    public static @Nullable UUID person(ServerPlayer sp) { return host(sp) && !live.player && live.servant == 0 ? live.guest : null; }

    static String name() { return live == null ? "" : live.name; }

    static int left(MinecraftServer server) { return live == null ? 0 : Math.max(0, LONGEST - age(server)); }

    private static int age(MinecraftServer server) { return (server.getTickCount() - live.since) / 20; }

    /** Telo, ktoré Argos nechal stáť počas spojenia. */
    public static boolean standin(Entity e) { return live != null && live.standin == e; }

    /** Vtiahne človeka do Astrálu. */
    public static Refusal begin(ServerPlayer sp, Entity target) { return begin(sp, target, false); }

    public static Refusal begin(ServerPlayer sp, Entity target, boolean ultra) { return begin(sp, target, ultra, target instanceof ServerPlayer p ? p.getUUID() : Folk.of(target), null, -1); }

    /** Rozhovor so služobníkom; {@code mode} = kam sa po ňom Argos vráti ({@link Reign#WATCH}, STEER, −1 = do seba). */
    public static Refusal begin(ServerPlayer sp, Servant s, int mode) { return begin(sp, ReignService.body(s), false, UUID.randomUUID(), s, mode); }

    /** To isté na diaľku: stačí vedieť o koho ide, telo ani načítaný svet netreba. */
    public static Refusal begin(ServerPlayer sp, UUID who) {
        ServerPlayer p = sp.level().getServer().getPlayerList().getPlayer(who);
        Folk.Where w = p != null ? null : Folk.where(sp.level().getServer(), who);
        return begin(sp, p != null ? p : w == null ? null : w.body(), false, who, null, -1);
    }

    private static Refusal begin(ServerPlayer sp, @Nullable Entity target, boolean ultra, @Nullable UUID id, @Nullable Servant servant, int mode) {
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
        } else if (servant != null) {
            m.guest = id;
            m.name = servant.name;
            m.servant = servant.id;
            m.mode = mode;
        } else {
            Folk.Person who = id == null ? null : Folk.find(server, id);
            if (who == null) return Refusal.NO_MIND;
            m.guest = id;
            m.name = who.name();
        }
        floor(astral);
        if (other != null) travel(other, astral, GUEST, 0);
        else if (servant != null) {
            m.echo = ReignService.image(astral, servant);
            if (m.echo == null) return Refusal.CLOSED;
            m.echo.snapTo(GUEST.x, GUEST.y, GUEST.z, 0, 0);
            m.echo.setYHeadRot(0);
            m.echo.setYBodyRot(0);
        } else {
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
        if (servant != null) sp.sendOverlayMessage(Component.translatable("realms_elite.meeting.host.servant", Folk.name(m.name)));
        else sp.sendOverlayMessage(Component.translatable(m.player ? "realms_elite.meeting.host.player" : "realms_elite.meeting.host.person", Folk.name(m.name)));
        if (other != null) other.sendOverlayMessage(Component.translatable("realms_elite.meeting.guest"));
        return Refusal.NONE;
    }

    /** Čierna podlaha bez okrajov, ktoré by bolo vidieť; položí sa raz. */
    private static void floor(ServerLevel astral) {
        BlockPos mid = BlockPos.containing(X, Y - 1, FAR);
        for (int x = -FLOOR >> 4; x <= FLOOR >> 4; x++) for (int z = -FLOOR >> 4; z <= FLOOR >> 4; z++) astral.getChunk((mid.getX() >> 4) + x, (mid.getZ() >> 4) + z);
        var black = net.minecraft.world.level.block.Blocks.BLACK_CONCRETE.defaultBlockState();
        if (staged) {
            staged = false;
            Stages.clear(astral, mid);
        }
        if (astral.getBlockState(mid.offset(FLOOR, 0, 0)) == black) return;
        for (int x = -FLOOR; x <= FLOOR; x++) for (int z = -FLOOR; z <= FLOOR; z++) if (x * x + z * z <= FLOOR * FLOOR) astral.setBlock(mid.offset(x, 0, z), black, 2);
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
        if (live.servant != 0) {
            Servant s = ReignService.reign(server).servant(live.servant);
            Entity body = s == null ? null : ReignService.body(s);
            if (body != null) sk.realms.elite.reign.PlumeNetwork.near(body, new sk.realms.elite.reign.PlumeNetwork.Fx(s.being ? sk.realms.elite.reign.PlumeNetwork.MASK_BLUE : sk.realms.elite.reign.PlumeNetwork.MASK, body.getId(), 30));
            return;
        }
        Folk.Where w = live.player ? null : Folk.where(server, live.guest);
        if (w == null || !(w.body() instanceof LivingEntity body) || body.isRemoved()) return;
        sk.realms.elite.reign.ReignService.daze(body);
        sk.realms.elite.reign.PlumeNetwork.near(body, new sk.realms.elite.reign.PlumeNetwork.Fx(sk.realms.elite.reign.PlumeNetwork.MASK, body.getId(), 30));
    }

    /** Otvorí okno, v ktorom Argos vyberie podobu pre toho, v koho mysli je. */
    public static Reign.Refusal offer(ServerPlayer sp) {
        Live m = live;
        if (m == null || !host(sp) || m.servant != 0) return Reign.Refusal.NO_TARGET;
        if (m.player) return Reign.Refusal.PLAYER;
        if (m.offered != null) return Reign.Refusal.BUSY;
        sk.realms.elite.reign.ReignMenu.offer(sp, m.guest);
        return Reign.Refusal.NONE;
    }

    /** Ultrakuma, ktorou sem Argos priletel, sa nepýta. */
    public static boolean ultra(ServerPlayer sp) { return host(sp) && live.ultra; }

    /** Človek by súhlasil: okolo neho vyrastie svet jeho krivdy a Argos mu povie svoje. Premení sa na konci. */
    public static Reign.Refusal offer(ServerPlayer sp, Akuma k, boolean ultra) {
        Live m = live;
        if (m == null || !host(sp) || m.servant != 0 || m.player) return Reign.Refusal.NO_TARGET;
        if (m.offered != null) return Reign.Refusal.BUSY;
        m.ultra |= ultra;
        Reign.Refusal r = ReignService.check(sp, m.guest, k, m.ultra, false);
        // Odmietnutie si človek zapamätá, preto sa ponuka naozaj vysloví.
        if (r == Reign.Refusal.REFUSED) return ReignService.offer(sp, m.guest, k, false, false);
        if (r != Reign.Refusal.NONE) return r;
        m.offered = k;
        m.from = sp.level().getServer().getTickCount();
        staged = true;
        Stages.build(sp.level(), BlockPos.containing(X, Y - 1, FAR), k);
        sp.closeContainer();
        speak(sp.level().getServer(), m, sp);
        return Reign.Refusal.NONE;
    }

    /** Tri Argosove vety po troch sekundách, potom odpoveď a premena. */
    private static void speak(MinecraftServer server, Live m, ServerPlayer sp) {
        if (m.leave > 0) m.leave--;
        int step = (server.getTickCount() - m.from) / 60;
        if (m.leave >= 0 || step < m.said) return;
        m.said = step + 1;
        String key = m.offered.tag() + ".mind.";
        if (step < 3) {
            sp.sendOverlayMessage(Component.translatable("realms_elite.meeting.line", "Argos", Component.translatable(key + step)));
            return;
        }
        Reign.Refusal r = ReignService.offer(sp, m.guest, m.offered, m.ultra, false);
        if (r != Reign.Refusal.NONE) {
            sp.sendOverlayMessage(Component.translatable("realms_elite.reign.refusal." + r.name().toLowerCase(java.util.Locale.ROOT)));
            m.offered = null;
            m.said = 0;
            return;
        }
        m.leave = 4;
        sp.sendOverlayMessage(Component.translatable("realms_elite.meeting.line", Component.translatable(m.offered.tag()), Component.translatable(key + 3)));
        Servant s = ReignService.reign(server).of(m.guest);
        LivingEntity fresh = s == null ? null : ReignService.image(sp.level(), s), old = m.echo;
        if (fresh == null || old == null) return;
        fresh.snapTo(old.getX(), old.getY(), old.getZ(), 0, 0);
        fresh.setYHeadRot(0);
        fresh.setYBodyRot(0);
        sp.level().addFreshEntity(fresh);
        sk.realms.elite.reign.PlumeNetwork.near(fresh, new sk.realms.elite.reign.PlumeNetwork.Fx(sk.realms.elite.reign.PlumeNetwork.HOST, fresh.getId(), old.getId()));
        old.discard();
        m.echo = fresh;
    }

    /** Kláves premeny skončí Intrusion a vráti Argosa tam, odkiaľ sa rozprával. */
    public static boolean key(ServerPlayer sp) {
        if (!host(sp)) return false;
        int servant = live.servant, mode = live.mode;
        end(sp.level().getServer());
        if (servant != 0 && mode >= 0) Eyes.resume(sp, servant, mode);
        return true;
    }

    /** Ukončí spojenie; obaja sa vrátia, odkiaľ prišli. */
    public static void end(MinecraftServer server) {
        Live m = live;
        if (m == null) return;
        live = null;
        if (m.echo != null) m.echo.discard();
        ServerLevel astral = staged ? server.getLevel(AstralService.ASTRAL) : null;
        if (astral != null) {
            staged = false;
            Stages.clear(astral, BlockPos.containing(X, Y - 1, FAR));
        }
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
            if (m.servant != 0 && ReignService.reign(server).servant(m.servant) == null) gone = true;
            if (!gone) glow(server);
            if (!gone && m.offered != null) speak(server, m, host);
            if (gone || m.leave == 0 || age(server) >= LONGEST || m.struggle >= STRUGGLE) end(server);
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
