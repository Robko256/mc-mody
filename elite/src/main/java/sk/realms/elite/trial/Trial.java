package sk.realms.elite.trial;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.world.HubService;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.core.Order;
import sk.realms.elite.necro.Necro;
import sk.realms.elite.necro.NecroMenu;
import sk.realms.elite.necro.NecroService;
import sk.realms.elite.net.EliteNetwork;
import sk.realms.elite.world.EliteService;

/**
 * Zakladateľ si skúša ostatných členov Elity, kým ich pozície nemajú hráčov (docs/elite/05). Naraz je vždy len jedným:
 * jeho vlastná moc medzitým spí a po návrate je presne tam, kde bola. Keď pozíciu dostane hráč, skúška sa sama skončí.
 */
public final class Trial {
    public static final int JUDGE = Seat.JUDGE.ordinal(), DIMENSIONIST = Seat.DIMENSIONIST.ordinal(), PHANTOM = Seat.PHANTOM.ordinal(),
            NECROMANCER = Seat.NECROMANCER.ordinal(), MIND_ARCHITECT = Seat.MIND_ARCHITECT.ordinal(), PACK_LORD = Seat.PACK_LORD.ordinal();

    /** Čísla vzhľadov (client/Looks.NAMES) podľa pozície; viac čísel = farby na výber, prázdne = postava ešte nie je v hre. */
    public static final int[][] LOOKS = {{0}, {10}, {4}, {5}, {2, 3}, {9}, {23, 24}};

    /** Ako je člen hotový: hrateľný, len podoba, alebo ešte nič. */
    public enum Stage { PLAYABLE, LOOK, PLANNED }

    private static final Map<Integer, Member> MEMBERS = new HashMap<>();
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsElite.MODID);
    public static final Supplier<MenuType<TrialMenu>> MENU = MENUS.register("members", () -> new MenuType<>((id, inv) -> new TrialMenu(id), FeatureFlags.VANILLA_SET));

    private Trial() {
    }

    public static void register(IEventBus modBus) {
        MENUS.register(modBus);
        modBus.addListener(TrialNetwork::register);
        add(NECROMANCER, new Member() {
            @Override
            public boolean enter(ServerPlayer sp) {
                Necro.Refusal r = NecroService.appoint(sp);
                return r == Necro.Refusal.NONE || r == Necro.Refusal.ALREADY;
            }

            @Override
            public void leave(MinecraftServer server) { NecroService.dismiss(server); }

            @Override
            public void open(ServerPlayer sp) { NecroMenu.open(sp); }

            @Override
            public @Nullable UUID holder(MinecraftServer server) { return NecroService.necro(server).id(); }

            @Override
            public int color(MinecraftServer server) { return NecroService.necro(server).color; }

            @Override
            public void color(ServerPlayer sp, int color) { NecroService.color(sp, color); }
        });
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> {
            if (e.getServer().getTickCount() % 20 != 0) return;
            settle(e.getServer());
            sync(e.getServer());
        });
        HubService.secret("realms_elite.trial.hub");
        HubService.add(new HubService.Entry("realms_elite.trial.hub", EliteService::founder, TrialMenu::open));
        Guide.add(new Guide.Chapter("realms_elite.trial.guide", java.util.List.of(
                Guide.step("try", p -> EliteService.founder(p) && EliteService.member(p).tried).opens(TrialMenu::open),
                Guide.tip("back"))).after(EliteService::founder));
        Guide.secret("realms_elite.trial.guide");
    }

    /** Naprogramovaný člen sa prihlási na svoju pozíciu a tým sa dá skúšať naplno. */
    public static void add(int seat, Member member) { MEMBERS.put(seat, member); }

    public static Stage stage(int seat) {
        return seat == 0 || MEMBERS.containsKey(seat) ? Stage.PLAYABLE : LOOKS[seat].length > 0 ? Stage.LOOK : Stage.PLANNED;
    }

    /** Či hráč práve koná za danú pozíciu: sedí na nej, alebo ju zakladateľ skúša. */
    public static boolean acts(ServerPlayer sp, int seat) { return EliteService.order(sp.level().getServer()).acts(sp.getUUID(), seat); }

    /** Skutočný držiteľ pozície okrem skúšajúceho zakladateľa. */
    public static @Nullable UUID holder(MinecraftServer server, int seat) {
        Order o = EliteService.order(server);
        if (!o.seats.get(seat).isEmpty()) return UUID.fromString(o.seats.get(seat));
        Member m = MEMBERS.get(seat);
        UUID id = m == null ? null : m.holder(server);
        return id == null || id.equals(o.founder()) ? null : id;
    }

    /** Prepne zakladateľa na inú pozíciu; 0 = späť k sebe. */
    public static Order.Refusal play(ServerPlayer sp, int seat) {
        MinecraftServer server = sp.level().getServer();
        Order o = EliteService.order(server);
        if (!o.isFounder(sp.getUUID())) return Order.Refusal.NOT_FOUNDER;
        if (seat < 0 || seat >= Order.SEATS || stage(seat) == Stage.PLANNED) return Order.Refusal.EMPTY;
        if (EliteService.changing(sp)) return Order.Refusal.BUSY;
        if (seat > 0 && holder(server, seat) != null) return Order.Refusal.TAKEN;
        if (seat == o.trial) return Order.Refusal.ALREADY;
        // Magická sila zakladateľa sa sníme skôr, než vstúpi iný člen; záznam o jeho podobe ostáva.
        if (o.trial == 0) EliteService.apply(sp, false, 0);
        else leave(server, o.trial);
        Order.Refusal r = o.tryOn(sp.getUUID(), seat);
        Member m = MEMBERS.get(seat);
        // Do svojej podoby sa zakladateľ vracia po starom, do podoby člena premenou.
        if (seat > 0) EliteNetwork.shift(sp);
        if (seat > 0 && m != null && !m.enter(sp)) {
            o.tryOn(sp.getUUID(), 0);
            r = Order.Refusal.BUSY;
        }
        if (seat > 0 && r == Order.Refusal.NONE) o.member(sp.getUUID()).tried = true;
        EliteService.dirty(server);
        EliteService.restore(sp);
        if (o.trial == 0) burst(sp, Seat.of(0));
        return r;
    }

    private static void leave(MinecraftServer server, int seat) {
        Member m = MEMBERS.get(seat);
        // Pozíciu, ktorú už drží niekto iný, nesmieme uvoľniť.
        if (m != null && EliteService.order(server).founder() != null && EliteService.order(server).founder().equals(m.holder(server))) m.leave(server);
    }

    /** Skončí skúšanie aj bez prítomného zakladateľa. */
    public static void stop(MinecraftServer server) {
        Order o = EliteService.order(server);
        UUID f = o.founder();
        if (f == null || o.trial == 0) return;
        leave(server, o.trial);
        o.tryOn(f, 0);
        EliteService.dirty(server);
        ServerPlayer sp = server.getPlayerList().getPlayer(f);
        if (sp != null) EliteService.restore(sp);
    }

    /** Volať pred pridelením pozície hráčovi: ak ju zakladateľ práve skúša, ustúpi. */
    public static void yield(MinecraftServer server, int seat, ServerPlayer to) {
        Order o = EliteService.order(server);
        if (o.trial != seat || o.isFounder(to.getUUID())) return;
        ServerPlayer f = server.getPlayerList().getPlayer(o.founder());
        stop(server);
        if (f != null) f.sendSystemMessage(Component.translatable("realms_elite.trial.ended", Component.translatable("realms_elite.seat." + Seat.of(seat).key()), to.getDisplayName()));
    }

    /** Poistka: pozíciu medzitým dostal hráč inou cestou alebo člen zakladateľa uvoľnil. */
    private static void settle(MinecraftServer server) {
        Order o = EliteService.order(server);
        if (o.trial == 0 || o.founder() == null) return;
        Member m = MEMBERS.get(o.trial);
        if (holder(server, o.trial) != null || m != null && !o.founder().equals(m.holder(server))) stop(server);
    }

    // ------------------------------------------------------------------ podoba

    /** Pozícia, ktorú hráč naozaj drží (nie zakladateľ); 0 = žiadna. */
    public static int seat(MinecraftServer server, UUID who) {
        for (int seat = 1; seat < Order.SEATS; seat++) if (who.equals(holder(server, seat))) return seat;
        return 0;
    }

    /** Vzhľad člena alebo skúšajúceho zakladateľa, alebo −1. */
    public static int look(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Order o = EliteService.order(server);
        if (o.isFounder(sp.getUUID())) return o.trial > 0 && o.trialForm ? look(server, o.trial) : -1;
        int seat = seat(server, sp.getUUID());
        return seat > 0 && !o.civil.contains(sp.getUUID().toString()) ? look(server, seat) : -1;
    }

    /** Podoba, ktorú okolie o členovi naposledy dostalo. */
    private static final Map<UUID, Integer> SHOWN = new HashMap<>();

    /**
     * Podobu skutočných členov drží jedno miesto: pridelenie, uvoľnenie, farba aj aspekt sa prejavia do sekundy,
     * bez toho, aby ju musela posielať každá pozícia zvlášť.
     */
    private static void sync(MinecraftServer server) {
        SHOWN.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) if (!EliteService.founder(sp)) sync(sp);
    }

    private static void sync(ServerPlayer sp) {
        int look = look(sp), was = SHOWN.getOrDefault(sp.getUUID(), -1);
        if (look == was) return;
        SHOWN.put(sp.getUUID(), look);
        EliteNetwork.shift(sp);
        EliteNetwork.look(sp, look);
    }

    /** Dostal už o ňom niekto podobu? Potom treba poslať aj návrat do civilu tomu, kto pri ňom nebol. */
    public static boolean known(ServerPlayer sp) { return SHOWN.containsKey(sp.getUUID()); }

    public static void forget() { SHOWN.clear(); }

    /** Po prihlásení, oživení a zmene sveta: pošle podobu znova, bez premeny. */
    public static void restore(ServerPlayer sp) {
        int look = look(sp);
        if (look < 0 && !known(sp)) return;
        SHOWN.put(sp.getUUID(), look);
        EliteNetwork.look(sp, look);
    }

    public static int color(MinecraftServer server, int seat) {
        Member m = MEMBERS.get(seat);
        int n = LOOKS[seat].length;
        return m == null || n == 0 ? 0 : Math.floorMod(m.color(server), n);
    }

    private static int look(MinecraftServer server, int seat) {
        Member m = MEMBERS.get(seat);
        int own = m == null ? -1 : m.look(server);
        return own >= 0 ? own : LOOKS[seat].length == 0 ? -1 : LOOKS[seat][color(server, seat)];
    }

    /** Pošle okoliu podobu podľa záznamu. */
    public static void show(ServerPlayer sp) { EliteService.apply(sp, false, 0, look(sp)); }

    /** Kláves premeny počas skúšania: podoba člena a späť na civil. */
    public static Order.Refusal change(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Order o = EliteService.order(server);
        if (!o.isFounder(sp.getUUID())) {
            if (seat(server, sp.getUUID()) == 0) return Order.Refusal.NOT_FOUNDER;
            String id = sp.getUUID().toString();
            if (!o.civil.remove(id)) o.civil.add(id);
            EliteService.dirty(server);
            sync(sp);
            return Order.Refusal.NONE;
        }
        if (o.trial == 0) return Order.Refusal.NOT_FOUNDER;
        if (LOOKS[o.trial].length == 0) return Order.Refusal.EMPTY;
        o.trialForm = !o.trialForm;
        EliteService.dirty(server);
        EliteNetwork.shift(sp);
        show(sp);
        return Order.Refusal.NONE;
    }

    /** Zmení podobu alebo farbu člena; dá sa aj pred vyskúšaním, kým pozíciu nemá hráč. */
    public static Order.Refusal color(ServerPlayer sp, int seat, int color) {
        MinecraftServer server = sp.level().getServer();
        Order o = EliteService.order(server);
        if (!o.isFounder(sp.getUUID())) return Order.Refusal.NOT_FOUNDER;
        if (seat < 0 || seat >= Order.SEATS || color < 0 || color >= LOOKS[seat].length) return Order.Refusal.EMPTY;
        if (seat == 0) return EliteService.look(sp, color);
        if (holder(server, seat) != null) return Order.Refusal.TAKEN;
        Member m = MEMBERS.get(seat);
        if (m == null) return Order.Refusal.EMPTY;
        m.color(sp, color);
        if (o.trial == seat) show(sp);
        return Order.Refusal.NONE;
    }

    /** Otvorí okno člena, ktorým zakladateľ práve je. */
    public static void window(ServerPlayer sp) {
        int seat = EliteService.order(sp.level().getServer()).role(sp.getUUID());
        if (seat == 0) sk.realms.elite.menu.EliteMenu.open(sp);
        else if (MEMBERS.containsKey(seat)) MEMBERS.get(seat).open(sp);
    }

    public static void open(ServerPlayer sp) { TrialMenu.open(sp); }

    /** Stĺp svetla a prachu vo farbe člena, v ktorom sa podoba vymení. */
    private static void burst(ServerPlayer sp, Seat seat) {
        var level = sp.level();
        int[] colors = {seat.color & 0xFFFFFF, seat.light & 0xFFFFFF};
        for (int i = 0; i < 72; i++) {
            double a = i * 0.42, r = 0.85 - i * 0.006;
            level.sendParticles(new DustParticleOptions(colors[i & 1], 1.3F), sp.getX() + Math.cos(a) * r, sp.getY() + i * 0.031, sp.getZ() + Math.sin(a) * r, 2, 0.05, 0.05, 0.05, 0);
        }
        level.sendParticles(ParticleTypes.END_ROD, sp.getX(), sp.getY() + 1, sp.getZ(), 14, 0.35, 0.7, 0.35, 0.03);
        level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 0.7F, 1);
    }
}
