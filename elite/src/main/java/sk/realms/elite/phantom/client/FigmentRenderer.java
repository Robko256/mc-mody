package sk.realms.elite.phantom.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.people.PersonState;
import sk.realms.elite.phantom.Figment;

/** Dvojník si požičia celý obraz svojho pána (podobu, tvár, veci v ruke) a pridá vlastný pohyb. */
final class FigmentRenderer extends EntityRenderer<Figment, FigmentRenderer.State> {
    static final class State extends LivingEntityRenderState {
        @Nullable AvatarRenderState owner;
    }

    FigmentRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.5F;
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(Figment f, State s, float partial) {
        super.extractRenderState(f, s, partial);
        s.owner = null;
        if (!(f.level().getEntity(f.owner()) instanceof AbstractClientPlayer p) || !(entityRenderDispatcher.extractEntity(p, partial) instanceof AvatarRenderState o)) return;
        boolean dead = f.kind() == Figment.BODY;
        s.bodyRot = Mth.rotLerp(partial, f.yBodyRotO, f.yBodyRot);
        s.yRot = dead ? 0 : Mth.wrapDegrees(Mth.rotLerp(partial, f.yHeadRotO, f.yHeadRot) - s.bodyRot);
        s.xRot = dead ? 0 : f.getXRot(partial);
        s.deathTime = dead ? Math.min(20, f.tickCount + partial) : 0;
        s.hasRedOverlay = dead && f.tickCount < 10;
        s.walkAnimationPos = f.walkAnimation.position(partial);
        s.walkAnimationSpeed = Math.min(1, f.walkAnimation.speed(partial));
        s.pose = Pose.STANDING;
        s.nameTag = dead ? null : o.nameTag;
        s.nameTagAttachment = o.nameTagAttachment;
        s.scale = o.scale;
        Masks.move(s, o);
        o.attackTime = f.getAttackAnim(partial);
        o.isCrouching = o.isPassenger = o.isFallFlying = o.isVisuallySwimming = o.isUsingItem = o.displayFireAnimation = false;
        o.swimAmount = 0;
        o.shadowPieces.clear();
        o.setRenderData(Masks.HIDDEN, null);
        LivingEntityRenderState face = o.getRenderData(Masks.FACE);
        if (face != null) {
            Masks.move(s, face);
            if (face instanceof PersonState h) {
                h.attackTime = o.attackTime;
                h.isCrouching = h.isPassenger = h.isFallFlying = h.isVisuallySwimming = h.isUsingItem = h.asleep = false;
                h.swimAmount = 0;
            }
        }
        s.owner = o;
        s.nameTag = null;
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        if (s.owner != null) entityRenderDispatcher.getRenderer(s.owner).submit(s.owner, pose, out, camera);
    }
}
