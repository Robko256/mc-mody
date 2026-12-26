package sk.realms.elite.phantom.client;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.context.ContextKey;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.people.Outfits;
import sk.realms.economy.client.people.PersonModel;
import sk.realms.economy.client.people.PersonState;
import sk.realms.economy.content.BuildingContent;
import sk.realms.economy.mind.Folk;
import sk.realms.elite.phantom.Phantom;
import sk.realms.elite.phantom.PhantomNetwork.Mask;

/** Cudzie tváre. Namiesto hráča sa nakreslí človek REALMS s jeho pohybom; skrytý hráč sa nenakreslí vôbec. */
public final class Masks extends AvatarRenderStateModifier {
    private static final Map<UUID, Mask> WORN = new ConcurrentHashMap<>();
    static final ContextKey<LivingEntityRenderState> FACE = new ContextKey<>(PhantomClient.id("phantom_face"));
    static final ContextKey<Boolean> HIDDEN = new ContextKey<>(PhantomClient.id("phantom_hidden"));
    private static final double NAME = 64 * 64;
    private static @Nullable PersonModel<PersonState> body;
    private static @Nullable Villager model;
    private static net.minecraft.world.entity.@Nullable LivingEntity mob;
    private static String kind = "";

    static void accept(Mask m) {
        if (m.flags() == 0) WORN.remove(m.who());
        else WORN.put(m.who(), m);
    }

    static void clear() {
        WORN.clear();
        model = null;
        mob = null;
    }

    /** Po načítaní zdrojov treba nové diely ruky. */
    static void reload() { body = null; }

    /** Človek REALMS v danej podobe, zatiaľ bez pohybu. */
    static PersonState person(int look, int stage, String garb) {
        PersonState p = new PersonState();
        p.entityType = BuildingContent.STAFF.get();
        p.look = look;
        p.age = sk.realms.economy.people.Life.typical(stage);
        p.outfit = Outfits.of(garb);
        p.eyeHeight = 1.62F;
        p.boundingBoxWidth = 0.6F;
        p.boundingBoxHeight = 1.8F;
        return p;
    }

    /** Telo tváre: človek REALMS, alebo obyčajný dedinčan s jeho povolaním a krajom. */
    static LivingEntityRenderState body(int look, int stage, String garb) {
        Minecraft mc = Minecraft.getInstance();
        if (garb.startsWith(Phantom.MOB) && mc.level != null) {
            if (mob == null || mob.level() != mc.level || !garb.equals(kind)) {
                kind = garb;
                mob = EntityType.byString(garb.substring(Phantom.MOB.length())).map(t -> t.create(mc.level, net.minecraft.world.entity.EntitySpawnReason.LOAD)).orElse(null) instanceof net.minecraft.world.entity.LivingEntity l ? l : null;
            }
            if (!sk.realms.elite.reign.client.Morphs.fleshy(mob)) return person(look, stage, "");
            LivingEntityRenderState s = (LivingEntityRenderState) mc.getEntityRenderDispatcher().extractEntity(mob, 1);
            s.nameTag = null;
            s.shadowPieces.clear();
            return s;
        }
        if (!garb.startsWith(Phantom.VILLAGER) || mc.level == null) return person(look, stage, garb);
        String[] of = garb.substring(Phantom.VILLAGER.length()).split("\\|");
        if (model == null || model.level() != mc.level) model = new Villager(EntityType.VILLAGER, mc.level);
        var job = BuiltInRegistries.VILLAGER_PROFESSION.get(Identifier.parse(of[0]));
        var type = BuiltInRegistries.VILLAGER_TYPE.get(Identifier.parse(of.length > 1 ? of[1] : "minecraft:plains"));
        if (job.isPresent() && type.isPresent()) model.setVillagerData(new VillagerData(type.get(), job.get(), 1));
        LivingEntityRenderState s = (LivingEntityRenderState) mc.getEntityRenderDispatcher().extractEntity(model, 1);
        s.nameTag = null;
        s.shadowPieces.clear();
        return s;
    }

    /** Prenesie miesto, pohyb a svetlo z jedného tela na druhé. */
    public static void move(LivingEntityRenderState from, LivingEntityRenderState to) {
        to.x = from.x;
        to.y = from.y;
        to.z = from.z;
        to.ageInTicks = from.ageInTicks;
        to.distanceToCameraSq = from.distanceToCameraSq;
        to.isInvisible = from.isInvisible;
        to.isInvisibleToPlayer = from.isInvisibleToPlayer;
        to.isDiscrete = from.isDiscrete;
        to.lightCoords = from.lightCoords;
        to.outlineColor = from.outlineColor;
        to.passengerOffset = from.passengerOffset;
        to.nameTag = from.nameTag;
        to.nameTagAttachment = from.nameTagAttachment;
        to.partialTick = from.partialTick;
        to.bodyRot = from.bodyRot;
        to.yRot = from.yRot;
        to.xRot = from.xRot;
        to.deathTime = from.deathTime;
        to.walkAnimationPos = from.walkAnimationPos;
        to.walkAnimationSpeed = from.walkAnimationSpeed;
        to.scale = from.scale;
        to.isInWater = from.isInWater;
        to.hasRedOverlay = from.hasRedOverlay;
        to.pose = from.pose;
        to.bedOrientation = from.bedOrientation;
    }

    @Override
    public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
        Mask m = WORN.get(avatar.getUUID());
        if (m == null) return;
        Minecraft mc = Minecraft.getInstance();
        boolean self = mc.player != null && mc.player.getUUID().equals(avatar.getUUID());
        if (m.hidden()) state.setRenderData(HIDDEN, true);
        Component name = Folk.name(m.name());
        if (m.truth()) {
            if (!self && state.distanceToCameraSq < NAME) state.nameTag = Component.translatable("realms_elite.phantom.truth", avatar.getDisplayName(), name);
        }
        if (!m.face()) return;
        state.nameTag = self || state.distanceToCameraSq > NAME ? null : name;
        LivingEntityRenderState s = body(m.look(), m.stage(), m.garb());
        if (s instanceof PersonState p) {
            HumanoidMobRenderer.extractHumanoidRenderState(avatar, p, state.partialTick, mc.getItemModelResolver());
            p.rightArmPose = state.rightArmPose;
            p.leftArmPose = state.leftArmPose;
            p.asleep = avatar.isSleeping();
        }
        move(state, s);
        state.setRenderData(FACE, s);
    }

    static void draw(RenderPlayerEvent.Pre<?> e) {
        AvatarRenderState s = e.getRenderState();
        if (Boolean.TRUE.equals(s.getRenderData(HIDDEN))) {
            s.shadowPieces.clear();
            s.displayFireAnimation = false;
            e.setCanceled(true);
            return;
        }
        LivingEntityRenderState p = s.getRenderData(FACE);
        if (p == null) return;
        e.setCanceled(true);
        p.lightCoords = s.lightCoords;
        p.outlineColor = s.outlineColor;
        Minecraft mc = Minecraft.getInstance();
        mc.getEntityRenderDispatcher().getRenderer(p).submit(p, e.getPoseStack(), e.getSubmitNodeCollector(), mc.gameRenderer.getGameRenderState().levelRenderState.cameraRenderState);
    }

    /** Pod cudzou tvárou má aj vlastná ruka cudzí rukáv. */
    static void arm(RenderArmEvent e) {
        Mask m = WORN.get(e.getPlayer().getUUID());
        if (m == null || !m.face() || m.garb().startsWith(Phantom.MOB)) return;
        if (body == null) body = new PersonModel<>();
        boolean right = e.getArm() == HumanoidArm.RIGHT;
        ModelPart arm = body.arm(person(m.look(), m.stage(), m.garb()), right);
        e.getSubmitNodeCollector().submitModelPart(arm, e.getPoseStack(), RenderTypes.entityTranslucent(PersonModel.TEXTURE), e.getPackedLight(), OverlayTexture.NO_OVERLAY, null);
        e.setCanceled(true);
    }
}
