package sk.realms.elite.reign.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.dimen.client.DimenClient;
import sk.realms.elite.reign.PlumeNetwork;
import sk.realms.elite.reign.ReignContent;
import sk.realms.elite.reign.Sentis;

/** Páv a mora na klientovi: kláves spoločný s ostatnými členmi, čepeľ palice, znak pierka na predmetoch a obrazy mocí. */
public final class PlumeClient {
    public static final KeyMapping KEY = DimenClient.KEY;
    static final int BLUE = 0xFF3E6BFF, MOTH = 0xFFB57BFF, GOLD = 0xFFF0C65A;
    private static final int HOLD = 6;
    /** Čo o sebe vie zakladateľ; {@code null} = hráč ním nie je. */
    static PlumeNetwork.@Nullable Hud now;
    private static long since;
    private static int held = -1;
    /** Komu svietia oči na plášti a dokedy (čas hodín), a dokedy je červené nebo. */
    private static final Map<Integer, Long> EYES = new HashMap<>();
    private static long night;

    private PlumeClient() {
    }

    static Component tr(String key, Object... args) { return Component.translatable("realms_elite." + key, args); }

    static Identifier icon(String name) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/gui/moc/" + name + ".png"); }

    public static void draw(GuiGraphicsExtractor g, String icon, int x, int y, int size, int tint) { g.blit(RenderPipelines.GUI_TEXTURED, icon(icon), x, y, 0, 0, size, size, 96, 96, 96, 96, tint); }

    static void send(int action, int number) { ClientPacketDistributor.sendToServer(new PlumeNetwork.Request(action, number)); }

    /** Zostávajúce čakanie moci: kladné sekundy, záporné herné dni. */
    static int wait(int might) {
        if (now == null || might < 0 || might >= now.waits().size()) return 0;
        int w = now.waits().get(might);
        return w <= 0 ? w : Math.max(0, w - (int) ((System.currentTimeMillis() - since) / 1000));
    }

    /** Ako dlho ešte svietia oči na plášti (0–1). */
    public static float eyes(int entity) {
        Long until = EYES.get(entity);
        return until == null ? 0 : Math.clamp((until - System.currentTimeMillis()) / 600F, 0, 1);
    }

    /** Sentimonštrum, ktoré nevidí každý: Rebráka len ten, kto sa bojí, Zlodejka len ten, kto nemá takmer nič. */
    static boolean unseen(String kind) {
        Player p = Minecraft.getInstance().player;
        if (now != null || p == null || p.isSpectator()) return false;
        return switch (kind) {
            case "senti_rebrak" -> p.getHealth() > p.getMaxHealth() * 0.6F && p.level().getMaxLocalRawBrightness(p.blockPosition()) > 6 && !p.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS);
            case "senti_zlodejko" -> !Sentis.poor(p);
            default -> false;
        };
    }

    static float redness() { return Math.clamp((night - System.currentTimeMillis()) / 5000F, 0, 1); }

    private static boolean feather(ItemStack s) { return s.has(ReignContent.LINK.get()) && !s.is(ReignContent.ULTRAKUMA.get()) && !s.is(ReignContent.AMOK.get()); }

    static void init(IEventBus modBus) {
        PlumeNetwork.onHud = h -> {
            now = h.selected() < 0 ? null : h;
            since = System.currentTimeMillis();
        };
        PlumeNetwork.onFx = f -> {
            switch (f.kind()) {
                case PlumeNetwork.CHOOSE -> {
                    if (Minecraft.getInstance().screen == null) Minecraft.getInstance().setScreen(new PlumeWheel(true));
                }
                case PlumeNetwork.EYES -> EYES.put(f.entity(), System.currentTimeMillis() + f.ticks() * 50L);
                case PlumeNetwork.NIGHT -> night = System.currentTimeMillis() + f.ticks() * 50L;
                default -> { }
            }
        };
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
        bus.addListener(ViewportEvent.ComputeFogColor.class, e -> {
            float k = redness() * 0.8F;
            if (k <= 0) return;
            e.setRed(e.getRed() + (0.42F - e.getRed()) * k);
            e.setGreen(e.getGreen() * (1 - k * 0.92F));
            e.setBlue(e.getBlue() * (1 - k * 0.86F));
        });
        bus.addListener(ClientTickEvent.Post.class, e -> tick());
        bus.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            now = null;
            held = -1;
            night = 0;
            EYES.clear();
        });
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (now == null) {
            held = -1;
            return;
        }
        while (KEY.consumeClick()) if (held < 0 && mc.screen == null) held = 0;
        if (held < 0) return;
        if (mc.screen != null || mc.player == null) held = -1;
        else if (!KEY.isDown()) {
            held = -1;
            send(PlumeNetwork.USE, mc.player.isShiftKeyDown() ? 1 : 0);
        } else if (++held >= HOLD) {
            held = -1;
            mc.setScreen(new PlumeWheel(false));
        }
    }
}
