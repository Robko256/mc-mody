package sk.realms.elite.reign.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import sk.realms.economy.client.motion.Motions;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.client.Looks;
import sk.realms.elite.client.voxel.Dome;
import sk.realms.elite.client.voxel.Fan;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.core.Flock.Might;
import sk.realms.elite.dimen.client.DimenClient;
import sk.realms.elite.reign.PlumeNetwork;
import sk.realms.elite.reign.ReignContent;
import sk.realms.elite.reign.Sentis;
import sk.realms.elite.reign.Shape;

/** Páv a mora na klientovi: kláves spoločný s ostatnými členmi, čepeľ palice, znak pierka na predmetoch a obrazy mocí. */
public final class PlumeClient {
    public static final KeyMapping KEY = DimenClient.KEY, SNAP = new KeyMapping("key.realms_elite.snap", GLFW.GLFW_KEY_C, KeyMapping.Category.GAMEPLAY);
    /** Zánik: služobník, tvor alebo človek, na ktorého sa díva; so zakrádaním vojde do mesiaca alebo do Devourera. */
    public static final KeyMapping DOOM = new KeyMapping("key.realms_elite.doom", GLFW.GLFW_KEY_Z, KeyMapping.Category.GAMEPLAY);
    /** Rýchlosť sa zapne a vypne. */
    static final KeyMapping SPEED = new KeyMapping("key.realms_elite.speed", GLFW.GLFW_KEY_GRAVE_ACCENT, KeyMapping.Category.GAMEPLAY);
    /** Osem mocí rovno na klávesoch, bez kolesa; hráč si ich môže prekliknúť, ako chce. */
    static final KeyMapping[] MIGHTS = new KeyMapping[Might.values().length];
    private static final Press[] DIRECT = new Press[MIGHTS.length];

    static {
        for (int i = 0; i < MIGHTS.length; i++) {
            MIGHTS[i] = new KeyMapping("key.realms_elite.might." + Might.values()[i].key(), net.neoforged.neoforge.client.settings.KeyConflictContext.IN_GAME, net.neoforged.neoforge.client.settings.KeyModifier.ALT, com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_1 + i, KeyMapping.Category.GAMEPLAY);
            DIRECT[i] = new Press(MIGHTS[i], 7);
        }
    }

    /** Čo práve teraz robí lusknutie a zánik. */
    static PlumeNetwork.Hints hints = new PlumeNetwork.Hints("", "", "", "", "", 0, false, 0, "");
    static final int BLUE = 0xFF3E6BFF, MOTH = 0xFFB57BFF, GOLD = 0xFFF0C65A;
    /** Od koľkých tikov sa podržané R mení na koleso. */
    private static final int HOLD = 4;
    /** Čo o sebe vie zakladateľ; {@code null} = hráč ním nie je. */
    static PlumeNetwork.@Nullable Hud now;
    private static long since;
    private static final Press MIGHT = new Press(KEY, HOLD), FINGERS = new Press(SNAP, 7);
    /** Čo Argos videl, na výber na kolese. */
    static List<String> kinds = List.of(), names = List.of();

    /** Krátke stlačenie a podržanie toho istého klávesu. */
    private static final class Press {
        private final KeyMapping key;
        private int held = -1;

        private final int hold;

        private Press(KeyMapping key, int hold) {
            this.key = key;
            this.hold = hold;
        }

        /** 0 = nič, 1 = pustil krátko, 2 = podržal, 3 = stlačil so zakrádaním. */
        private int tick(Minecraft mc) {
            boolean clicked = false;
            while (key.consumeClick()) clicked = true;
            if (mc.screen != null || mc.player == null) {
                held = -1;
                return 0;
            }
            if (clicked && held < 0) {
                if (mc.options.keyShift.isDown()) return 3;
                held = 0;
            }
            if (held < 0) return 0;
            if (!key.isDown()) {
                held = -1;
                return 1;
            }
            if (++held < hold) return 0;
            held = -1;
            return 2;
        }
    }

    private PlumeClient() {
    }

    static Component tr(String key, Object... args) { return Component.translatable("realms_elite." + key, args); }

    static Identifier icon(String name) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/gui/moc/" + name + ".png"); }

    public static void draw(GuiGraphicsExtractor g, String icon, int x, int y, int size, int tint) { g.blit(RenderPipelines.GUI_TEXTURED, icon(icon), x, y, 0, 0, size, size, 96, 96, 96, 96, tint); }

    /** Hladký znak moci (biely, farbí sa). */
    static void sign(GuiGraphicsExtractor g, String sign, int x, int y, int size, int tint) { g.blit(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/gui/koleso/znak/" + sign + ".png"), x, y, 0, 0, size, size, size, size, tint); }

    /** Naposledy použil hlbšiu podobu; krátke stlačenie zopakuje presne to. */
    static boolean deep;

    /** Použije moc a zapamätá si ju pre krátke stlačenie. */
    static void might(int i, boolean deeper) {
        deep = deeper;
        send(PlumeNetwork.DIRECT, deeper ? i + MIGHTS.length : i);
    }

    static void send(int action, int number) { ClientPacketDistributor.sendToServer(new PlumeNetwork.Request(action, number)); }

    /** Zostávajúce čakanie moci v sekundách; hlbšie podoby sú za ôsmimi základnými. */
    static int wait(int might, boolean deep) {
        int i = might + (deep ? Might.values().length : 0);
        if (now == null || might < 0 || i >= now.waits().size()) return 0;
        return Math.max(0, now.waits().get(i) - (int) ((System.currentTimeMillis() - since) / 1000));
    }

    private static boolean feather(ItemStack s) { return s.has(ReignContent.LINK.get()) && !s.is(ReignContent.ULTRAKUMA.get()) && !s.is(ReignContent.AMOK.get()); }

    static void init(IEventBus modBus) {
        PlumeNetwork.onHud = h -> {
            now = h.selected() < 0 ? null : h;
            since = System.currentTimeMillis();
        };
        PlumeNetwork.onFx = f -> {
            Minecraft mc = Minecraft.getInstance();
            Visions.accept(f);
            switch (f.kind()) {
                case PlumeNetwork.CHOOSE -> open(PlumeWheel.Kind.SENTI);
                case PlumeNetwork.WHISPER_WHEEL -> open(PlumeWheel.Kind.WHISPER);
                case PlumeNetwork.KNEEL -> sk.realms.economy.client.people.PersonRenderer.kneel(f.entity(), f.ticks());
                case PlumeNetwork.SNAP_FX -> {
                    if (mc.level != null && mc.level.getEntity(f.entity()) instanceof Player p) Motions.play(p, Identifier.fromNamespaceAndPath(RealmsElite.MODID, "argos_luska"));
                }
                default -> { }
            }
        };
        PlumeNetwork.onGlimpse = Acts::accept;
        PlumeNetwork.onHints = h -> hints = h;
        PlumeNetwork.onMorph = Morphs::accept;
        PlumeNetwork.onHead = Visions::accept;
        PlumeNetwork.onSeen = x -> {
            kinds = x.kinds();
            names = x.names();
            open(PlumeWheel.Kind.SEEN);
        };
        modBus.addListener(net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent.class, e -> hide(e));
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> {
            e.register(SNAP);
            e.register(DOOM);
            e.register(SPEED);
            for (KeyMapping k : MIGHTS) e.register(k);
        });
        modBus.addListener(net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent.class, e -> e.registerAvatarEntityModifier(new Morphs()));
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAboveAll(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "plume"), PlumeHud::render));
        // Že je v predmete pierko, prezradí len malý modrý znak.
        modBus.addListener(RegisterItemDecorationsEvent.class, e -> net.minecraft.core.registries.BuiltInRegistries.ITEM.forEach(item -> {
            if (item != net.minecraft.world.item.Items.AIR) e.register(item, (g, font, stack, x, y) -> {
                if (!feather(stack)) return false;
                draw(g, "pierko", x + 8, y - 1, 9, 0xFFFFFFFF);
                return true;
            });
        }));
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(ItemTooltipEvent.class, e -> {
            if (!feather(e.getItemStack()) || e.getToolTip().isEmpty()) return;
            e.getToolTip().set(0, e.getToolTip().getFirst().copy().withStyle(s -> s.withColor(0x5C8BFF)));
            e.getToolTip().add(1, tr("senti.thing").copy().withStyle(net.minecraft.ChatFormatting.GRAY));
            e.getToolTip().add(2, tr("senti.thing.sneak").copy().withStyle(net.minecraft.ChatFormatting.GRAY));
        });
        // Ľavý klik s palicou: čepeľ zasiahne všetko pred ním, aj keď mieri do vzduchu.
        bus.addListener(InputEvent.InteractionKeyMappingTriggered.class, e -> {
            Player p = Minecraft.getInstance().player;
            if (!e.isAttack() || now == null || p == null || !p.getMainHandItem().is(EliteContent.CANE.get())) return;
            e.setCanceled(true);
            e.setSwingHand(true);
            send(PlumeNetwork.SLASH, 0);
        });
        bus.addListener(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre.class, PlumeHud::clean);
        bus.addListener(ViewportEvent.ComputeCameraAngles.class, Wings::angles);
        // Intrusion je tma: ani vzdialená podlaha sa nesmie stratiť vo fialovej hmle Dvora.
        bus.addListener(ViewportEvent.ComputeFogColor.class, e -> {
            if (!sk.realms.elite.client.AstralSky.mind()) return;
            e.setRed(0.01F);
            e.setGreen(0.01F);
            e.setBlue(0.025F);
        });
        bus.addListener(net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent.class, Wings::distance);
        bus.addListener(EventPriority.LOWEST, RenderPlayerEvent.Pre.class, Wings::lean);
        bus.addListener(RenderPlayerEvent.Post.class, Wings::level);
        bus.addListener(SubmitCustomGeometryEvent.class, Visions::submit);
        bus.addListener(EventPriority.HIGH, RenderPlayerEvent.Pre.class, Morphs::draw);
        bus.addListener(EventPriority.HIGH, net.neoforged.neoforge.client.event.RenderLivingEvent.Pre.class, Morphs::hidden);
        bus.addListener(ClientTickEvent.Pre.class, e -> Wings.before(Minecraft.getInstance()));
        // V cudzej podobe nie sú vidieť ani vlastné ruky; vo vlastných očiach je kupola tesne pred nimi a jej stred je priehľadný.
        bus.addListener(RenderHandEvent.class, e -> {
            if (sk.realms.elite.client.AstralSky.mind()) {
                e.setCanceled(true);
                return;
            }
            Player p = Minecraft.getInstance().player;
            if (p == null) return;
            if (Morphs.shaped(p.getUUID())) {
                e.setCanceled(true);
                return;
            }
            if (!e.getItemStack().is(EliteContent.FAN.get()) || !Looks.magic(p.getUUID())) return;
            float open = Fan.dome(Fan.mine()), hit = Visions.hit(p.getId(), 0), size = 0.6F + hit * 0.04F;
            PoseStack pose = e.getPoseStack();
            pose.pushPose();
            pose.translate(0, -0.02F, -0.35F);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.scale(size, size, size);
            Dome.submit(pose, e.getSubmitNodeCollector(), open, hit, true);
            pose.popPose();
        });
        bus.addListener(EntityEvent.Size.class, e -> {
            if (e.getEntity() instanceof Player p && p.level().isClientSide() && p.getGameProfile() != null && Morphs.shape(p.getUUID()) instanceof net.minecraft.world.entity.LivingEntity body) e.setNewSize(Shape.size(body));
        });
        bus.addListener(ClientTickEvent.Post.class, e -> tick());
        bus.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            now = null;
            hints = new PlumeNetwork.Hints("", "", "", "", "", 0, false, 0, "");
            Morphs.clear();
            Visions.clear();
            Wings.clear();
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void hide(net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent e) {
        e.registerEntityModifier((Class) net.minecraft.client.renderer.entity.LivingEntityRenderer.class, (entity, state) -> Morphs.hide((net.minecraft.world.entity.Entity) entity, (net.minecraft.client.renderer.entity.state.EntityRenderState) state));
    }

    private static void open(PlumeWheel.Kind kind) { if (Minecraft.getInstance().screen == null) Minecraft.getInstance().setScreen(new PlumeWheel(kind)); }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isPaused()) Visions.tick();
        Morphs.tick(mc);
        // Lusknúť vie aj ten, kto má pri sebe predmet s amokom; čo smie, rozhodne server.
        int snap = FINGERS.tick(mc);
        if (snap > 0 && (now != null || linked(mc.player))) send(PlumeNetwork.SNAP, snap - 1);
        if (now == null) return;
        while (DOOM.consumeClick()) if (mc.screen == null) send(PlumeNetwork.DOOM, mc.options.keyShift.isDown() ? 1 : 0);
        while (SPEED.consumeClick()) if (mc.screen == null) send(PlumeNetwork.SPEED, 0);
        for (int i = 0; i < DIRECT.length; i++) {
            int how = DIRECT[i].tick(mc);
            if (how > 0) might(i, how == 2);
        }
        switch (MIGHT.tick(mc)) {
            // V cudzom tele a v mysli patrí kláves tomu miestu, inde krátko zopakuje moc a podržaný otvorí koleso.
            case 1 -> {
                if (away()) send(PlumeNetwork.USE, 0);
                else might(now.selected(), deep);
            }
            case 2 -> {
                if (away()) send(PlumeNetwork.USE, 1);
                else open(PlumeWheel.Kind.MIGHT);
            }
            case 3 -> open(PlumeWheel.Kind.MIGHT);
            default -> { }
        }
    }

    private static boolean away() { return now.mode() >= 0 || sk.realms.elite.client.AstralSky.mind(); }

    private static boolean linked(net.minecraft.client.player.LocalPlayer p) {
        if (p == null) return false;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).has(ReignContent.LINK.get())) return true;
        return false;
    }
}
