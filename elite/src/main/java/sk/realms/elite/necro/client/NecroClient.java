package sk.realms.elite.necro.client;

import java.util.Map;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.necro.NecroContent;
import sk.realms.elite.necro.NecroNetwork;

/** Klientska registrácia Nekromanta. */
public final class NecroClient {
    private static final Map<EntityType<? extends LivingEntity>, String> KINDS = Map.of(EntityType.ZOMBIE, "zombie", EntityType.SKELETON, "skeleton", EntityType.DROWNED, "drowned",
            EntityType.SKELETON_HORSE, "skeleton_horse", EntityType.PHANTOM, "phantom", EntityType.WITHER_SKELETON, "wither_skeleton");

    private NecroClient() {
    }

    public static void init(IEventBus modBus) {
        NecroNetwork.onSoul = Souls::appear;
        NecroNetwork.onTaken = id -> Souls.gone(id, true);
        NecroNetwork.onLost = id -> Souls.gone(id, false);
        NecroNetwork.onHud = ScytheHud::accept;
        ScytheHud.side();
        modBus.addListener(RegisterMenuScreensEvent.class, e -> e.register(NecroContent.MENU.get(), NecroScreen::new));
        modBus.addListener(RegisterParticleProvidersEvent.class, e -> e.registerSpriteSet(NecroContent.SOUL.get(), sprites -> {
            Souls.sprites = sprites;
            return (options, level, x, y, z, xa, ya, za, random) -> null;
        }));
        modBus.addListener(EntityRenderersEvent.AddLayers.class, e -> KINDS.forEach((type, name) -> {
            if (e.getRenderer(type) instanceof LivingEntityRenderer<?, ?, ?> r) UnitLook.attach(r, name);
        }));
        modBus.addListener(RegisterRenderStateModifiersEvent.class, NecroClient::states);
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAboveAll(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "scythe"), ScytheHud::render));
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(RenderLivingEvent.Pre.class, UnitLook::before);
        bus.addListener(RenderLivingEvent.Post.class, UnitLook::after);
        bus.addListener(InputEvent.InteractionKeyMappingTriggered.class, ScytheHud::press);
        bus.addListener(ClientTickEvent.Post.class, e -> ScytheHud.tick());
        bus.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            Souls.clear();
            ScytheHud.clear();
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void states(RegisterRenderStateModifiersEvent e) {
        e.registerEntityModifier((Class) LivingEntityRenderer.class, (entity, state) -> UnitLook.extract((LivingEntity) entity, (net.minecraft.client.renderer.entity.state.LivingEntityRenderState) state));
    }
}
