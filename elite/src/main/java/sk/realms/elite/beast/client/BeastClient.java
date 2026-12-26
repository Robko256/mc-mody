package sk.realms.elite.beast.client;

import java.util.List;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.Skin;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.arts.client.ArtsClient;
import sk.realms.elite.beast.BeastContent;
import sk.realms.elite.beast.BeastNetwork;
import sk.realms.elite.beast.Beastlord.Power;
import sk.realms.elite.beast.Kin;
import sk.realms.elite.dimen.client.DimenClient;
import sk.realms.elite.trial.Seat;

/** Klientska časť Vládcu svorky: kláves spoločný s ostatnými členmi, pohľad očami zvieraťa a obrysy toho, čo zviera cíti. */
public final class BeastClient {
    public static final KeyMapping KEY = DimenClient.KEY;
    private static final int SENSE = 40, PEOPLE = 0xFFFF8A3C, WILD = 0xFFEFE2C6;
    /** Čo o sebe vie Vládca; {@code null} = hráč ním nie je. */
    static BeastNetwork.@Nullable Hud now;
    private static long since;
    private static int sight, steer;
    /** Kam sa hráč pozeral, než si požičal cudzie oči. */
    private static float yaw, pitch;
    private static boolean armed;

    private BeastClient() {
    }

    static Component tr(String key, Object... args) { return Component.translatable("realms_elite.beast." + key, args); }

    static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    static Identifier icon(String name) { return id("textures/gui/beast/" + name + ".png"); }

    static void draw(GuiGraphicsExtractor g, Identifier icon, int x, int y, int size, int tint) { g.blit(RenderPipelines.GUI_TEXTURED, icon, x, y, 0, 0, size, size, 96, 96, 96, 96, tint); }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void init(IEventBus modBus) {
        ArtsClient.side(Seat.PACK_LORD, new ArtsClient.Side() {
            @Override public Skin skin() { return Skin.PACK; }
            @Override public int powers() { return Power.values().length; }
            @Override public IntUnaryOperator rest() { return BeastClient::wait; }
            @Override public IntUnaryOperator lasts() { return BeastClient::lasts; }
            @Override public Component name(int i) { return tr("power." + Power.of(i).key()); }

            @Override
            public void icon(GuiGraphicsExtractor g, int i, int x, int y, int size, int tint) { g.blit(RenderPipelines.GUI_TEXTURED, BeastClient.icon(Power.of(i) == Power.ASPECT && now != null ? sk.realms.elite.beast.Beastlord.Aspect.of(now.aspect()).key() : Power.of(i).key()), x, y, 0, 0, size, size, 96, 96, 96, 96, tint); }

            @Override
            public void use(int i, boolean sneaking) {
                send(BeastNetwork.Action.SELECT, i);
                send(BeastNetwork.Action.USE, sneaking ? 1 : 0);
            }

            @Override
            public void wheel(Minecraft mc) {
                if (now != null) mc.setScreen(new PackWheel(now));
            }

            @Override
            public boolean away() { return sight != 0; }
        });
        BeastNetwork.onFx = Traces::accept;
        BeastNetwork.onPrints = p -> Traces.prints = p.all();
        BeastNetwork.onEdge = e -> Traces.edge = e.world().isEmpty() ? null : e;
        BeastNetwork.onSight = s -> see(s.entity());
        BeastNetwork.onHud = h -> {
            now = h.selected() < 0 ? null : h;
            since = System.currentTimeMillis();
        };
        modBus.addListener(RegisterMenuScreensEvent.class, e -> e.register(BeastContent.MENU.get(), BeastScreen::new));
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAboveAll(id("beast"), PackHud::render));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> BeastContent.BEASTS.forEach((b, t) -> e.registerEntityRenderer(t.get(), c -> new WildRenderer(c, b))));
        modBus.addListener(RegisterRenderStateModifiersEvent.class, e -> e.registerEntityModifier((Class) LivingEntityRenderer.class, (entity, state) -> outline((LivingEntity) entity, (LivingEntityRenderState) state)));
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(SubmitCustomGeometryEvent.class, Traces::submit);
        bus.addListener(ClientTickEvent.Post.class, e -> tick());
        bus.addListener(ViewportEvent.ComputeCameraAngles.class, e -> {
            Minecraft mc = Minecraft.getInstance();
            if (sight == 0 || mc.player == null || mc.getCameraEntity() == mc.player) return;
            e.setYaw(mc.player.getYRot());
            e.setPitch(mc.player.getXRot());
        });
        bus.addListener(RenderHandEvent.class, e -> {
            if (sight != 0) e.setCanceled(true);
        });
        // Zviera nemá ruky: kým sa pozerá jeho očami, Vládca nič nechytí ani neudrie.
        bus.addListener(InputEvent.InteractionKeyMappingTriggered.class, e -> {
            if (sight == 0) return;
            e.setCanceled(true);
            e.setSwingHand(false);
        });
        bus.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            now = null;
            sight = 0;
            Traces.clear();
        });
    }

    private static int left(List<Integer> of, int power) { return power < 0 || power >= of.size() ? 0 : Math.max(0, of.get(power) - (int) ((System.currentTimeMillis() - since) / 50)); }

    /** Koľko tikov ešte moc odpočíva. */
    static int wait(int power) { return now == null ? 0 : left(now.waits(), power); }

    /** Koľko tikov ešte moc trvá. */
    static int lasts(int power) { return now == null ? 0 : left(now.lasts(), power); }

    static void send(BeastNetwork.Action action, int number) { ClientPacketDistributor.sendToServer(BeastNetwork.Request.of(action, number)); }

    // ------------------------------------------------------------------ oči zvieraťa

    /** Čími očami sa práve pozerá, alebo {@code null}. */
    static @Nullable Entity eyes() {
        Minecraft mc = Minecraft.getInstance();
        return sight == 0 || mc.level == null ? null : mc.level.getEntity(sight);
    }

    private static void see(int entity) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || entity == sight) return;
        if (sight == 0) {
            yaw = mc.player.getYRot();
            pitch = mc.player.getXRot();
        }
        Entity e = entity == 0 ? null : mc.level.getEntity(entity);
        sight = e == null ? 0 : entity;
        armed = false;
        mc.setCameraEntity(e == null ? mc.player : e);
        turn(e == null ? yaw : e.getYRot(), e == null ? pitch : 0);
        // Telo, ktoré sa medzitým ďaleko pohlo, klient nepozná; server nech pohľad skončí.
        if (e == null && entity != 0) send(BeastNetwork.Action.USE, 0);
    }

    private static void turn(float y, float x) {
        var p = Minecraft.getInstance().player;
        p.setYRot(y);
        p.setXRot(x);
        p.yRotO = y;
        p.xRotO = x;
    }

    /** Zviera cíti všetko živé okolo seba aj cez steny: ľudí oranžovo, zver v farbe kosti. */
    private static void outline(LivingEntity e, LivingEntityRenderState state) {
        Entity from = eyes();
        if (from == null || e == from || state.isInvisible || e.distanceToSqr(from) > SENSE * SENSE) return;
        state.outlineColor = e instanceof Player || sk.realms.economy.mind.Folk.of(e) != null ? PEOPLE : Kin.of(e) != null ? 0xFFFFD08A : WILD;
    }

    // ------------------------------------------------------------------ kláves

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) Traces.clear();
        else if (!mc.isPaused()) Traces.tick(mc.level);
        if (sight != 0 && mc.player != null && mc.level != null) {
            Entity e = eyes();
            boolean ends = armed && (mc.options.keyShift.isDown() || KEY.isDown()) && mc.screen == null;
            armed |= !mc.options.keyShift.isDown() && !KEY.isDown();
            if (e == null || e.isRemoved()) see(0);
            else if (ends) {
                while (KEY.consumeClick()) { }
                armed = false;
                send(BeastNetwork.Action.USE, 0);
            } else if (++steer % 2 == 0) {
                int y = Math.floorMod(Math.round(mc.player.getYRot() * 1024 / 360), 1024), x = Math.clamp(Math.round(mc.player.getXRot()) + 90, 0, 180);
                send(BeastNetwork.Action.STEER, y | x << 10 | (mc.options.keyUp.isDown() && mc.screen == null ? 1 << 18 : 0));
            }
            return;
        }
    }
}
