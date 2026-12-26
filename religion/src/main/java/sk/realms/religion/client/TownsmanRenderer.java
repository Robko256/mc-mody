package sk.realms.religion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import sk.realms.economy.client.people.PersonModel;
import sk.realms.economy.client.people.PersonRenderer;
import sk.realms.economy.client.people.PersonState;
import sk.realms.elite.client.InsectRenderer;
import sk.realms.elite.core.Order;
import sk.realms.religion.content.Townsman;

/** Obyčajný človek mesta s drobným odznakom mory na hrudi. */
public final class TownsmanRenderer extends PersonRenderer<Townsman> {
    public TownsmanRenderer(EntityRendererProvider.Context context) {
        super(context);
        addLayer(new Badge(this));
    }

    private static final class Badge extends RenderLayer<PersonState, PersonModel<PersonState>> {
        private Badge(RenderLayerParent<PersonState, PersonModel<PersonState>> parent) { super(parent); }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector out, int light, PersonState s, float yRot, float xRot) {
            if (s.isInvisible) return;
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            // Na ľavej strane hrude, tesne pred odevom.
            pose.translate(.11F, .2F, -.205F);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            InsectRenderer.wings(InsectRenderer.model(Order.piece(Order.MOTH, 0), true), pose, out, 1 / 190F, .1F, .08F, light);
            pose.popPose();
        }
    }
}
