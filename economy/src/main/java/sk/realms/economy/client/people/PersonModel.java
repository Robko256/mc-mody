package sk.realms.economy.client.people;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.people.Life;
import sk.realms.economy.people.Look;

/**
 * Postava človeka REALMS (obyvatelia, úradníci, návštevníci, cudzie tváre): kosti a pohyb ako vanilla človek, tvary z {@link PersonMesh}
 * podľa {@link Wardrobe}. Model drží oblečenie práve kresleného človeka, preto {@link #setupAnim} vždy predchádza kresleniu.
 */
public class PersonModel<S extends PersonState> extends HumanoidModel<S> {
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "textures/entity/people.png");
    /** Kde je v ruke dlaň (body modelu od ramena). */
    private static final float PALM_X = 0.9F, PALM_Y = 10.3F;

    private final ModelPart skirt, prop;
    private Wardrobe.Dress dress;
    private PersonMesh.Bend bend;
    private boolean bareHead;
    private int detail;

    public PersonModel() {
        super(skeleton(), RenderTypes::entityCutout);
        skirt = body.getChild("skirt");
        prop = body.getChild("prop");
        for (Map.Entry<String, ModelPart> e : Map.of("head", head, "body", body, "skirt", skirt, "prop", prop, "arm_r", rightArm, "arm_l", leftArm, "leg_r", rightLeg, "leg_l", leftLeg).entrySet()) ((Shape) e.getValue().getRandomCube(ONE)).bind(this, e.getKey());
    }

    private static final net.minecraft.util.RandomSource ONE = net.minecraft.util.RandomSource.create(0);

    private static ModelPart bone(float x, float y, Map<String, ModelPart> children, boolean drawn) {
        ModelPart p = new ModelPart(drawn ? List.of(new Shape()) : List.of(), children);
        p.setInitialPose(PartPose.offset(x, y, 0));
        p.resetPose();
        return p;
    }

    private static ModelPart skeleton() {
        Map<String, ModelPart> m = new HashMap<>();
        m.put("head", bone(0, 0, Map.of("hat", bone(0, 0, Map.of(), false)), true));
        m.put("body", bone(0, 0, Map.of("skirt", bone(0, 11.4F, Map.of(), true), "prop", bone(0, 0, Map.of(), true)), true));
        m.put("right_arm", bone(-5, 2, Map.of(), true));
        m.put("left_arm", bone(5, 2, Map.of(), true));
        m.put("right_leg", bone(-1.9F, 12, Map.of(), true));
        m.put("left_leg", bone(1.9F, 12, Map.of(), true));
        return bone(0, 0, m, false);
    }

    /** Kocka bez vlastných stien: namiesto nich nakreslí plochy svojej kosti. */
    private static final class Shape extends ModelPart.Cube {
        private PersonModel<?> model;
        private String bone = "";

        private Shape() { super(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, false, 64, 64, Set.of()); }

        private void bind(PersonModel<?> model, String bone) {
            this.model = model;
            this.bone = bone;
        }

        @Override
        public void compile(PoseStack.Pose pose, VertexConsumer out, int light, int overlay, int color) {
            Wardrobe.Dress d = model.dress;
            if (d == null) return;
            switch (bone) {
                case "prop" -> draw(d.prop(), "prop", pose, out, light, overlay, color);
                case "head" -> {
                    for (PersonMesh.Part p : d.face()) draw(p, "head", pose, out, light, overlay, color);
                    draw(d.hair(), "head", pose, out, light, overlay, color);
                    if (model.bareHead || !d.outfit().covers()) draw(d.hair(), "top", pose, out, light, overlay, color);
                    if (!model.bareHead) draw(d.outfit(), "head", pose, out, light, overlay, color);
                }
                default -> draw(d.outfit(), bone, pose, out, light, overlay, color);
            }
        }

        private void draw(PersonMesh.Part p, String of, PoseStack.Pose pose, VertexConsumer out, int light, int overlay, int color) {
            PersonMesh.Quads q = p == null ? null : p.bones().get(of);
            if (q != null) q.draw(pose, out, light, overlay, color, model.dress.tints(), model.detail, of.equals("skirt") ? model.bend : null);
        }
    }

    @Override
    public void setupAnim(S state) {
        super.setupAnim(state);
        dress = Wardrobe.of(state.look, state.age, state.outfit);
        detail = state.distanceToCameraSq > 48 * 48 ? 2 : state.distanceToCameraSq > 24 * 24 ? 1 : 0;
        // V posteli bez klobúka.
        bareHead = state.asleep;
        boolean female = Look.female(state.look), up = !state.asleep && !state.isPassenger;
        // Postava: štíhla, bežná, plecnatá, tučná.
        int build = Look.build(state.look);
        float grown = Life.grown(state.age);
        float wide = (female ? 0.94F : 1) * adult(grown, build == Look.SLIM ? 0.9F : build == Look.BROAD ? 1.1F : build == Look.STOUT ? 1.2F : 1);
        float deep = adult(grown, build == Look.SLIM ? 0.9F : build == Look.BROAD ? 1.08F : build == Look.STOUT ? 1.4F : 1);
        float arm = (female ? 0.92F : adult(1 - grown, 0.92F)) * adult(grown, build == Look.SLIM ? 0.9F : build == Look.BROAD ? 1.12F : build == Look.STOUT ? 1.08F : 1);
        body.xScale = wide;
        body.zScale = deep;
        rightArm.xScale = leftArm.xScale = rightArm.zScale = leftArm.zScale = arm;
        rightArm.x -= (wide - 1) * 5;
        leftArm.x += (wide - 1) * 5;
        // V rýchlej chôdzi neroznoží viac, ako dovolí látka.
        if (!state.isPassenger) {
            rightLeg.xRot = Math.clamp(rightLeg.xRot * 0.8F, -0.8F, 0.8F);
            leftLeg.xRot = Math.clamp(leftLeg.xRot * 0.8F, -0.8F, 0.8F);
        }
        rightLeg.xScale = leftLeg.xScale = adult(grown, build == Look.SLIM ? 0.92F : build == Look.NORMAL ? 1 : 1.08F);
        rightLeg.zScale = leftLeg.zScale = adult(grown, build == Look.STOUT ? 1.15F : 1);
        // Chrbát sa zohýna postupne od šesťdesiatky.
        float old = up ? Life.stoop(state.age) : 0;
        if (old > 0) {
            body.xRot += 0.2F * old;
            body.y += 0.23F * old;
            body.z -= 2.26F * old;
            skirt.xRot = -0.2F * old;
            head.y += 0.8F * old;
            head.z -= 2.2F * old;
            rightArm.z -= 1.5F * old;
            leftArm.z -= 1.5F * old;
            rightArm.y += 0.5F * old;
            leftArm.y += 0.5F * old;
        }
        if (state.kneel > 0) {
            float k = state.kneel;
            rightLeg.xRot = rightLeg.xRot * (1 - k) + 1.42F * k;
            leftLeg.xRot = leftLeg.xRot * (1 - k) + 1.42F * k;
            head.xRot += 0.45F * k;
            rightArm.xRot += (-0.35F - rightArm.xRot) * k;
            leftArm.xRot += (-0.35F - leftArm.xRot) * k;
        }
        bend = new PersonMesh.Bend(rightLeg.xRot, leftLeg.xRot, state.isPassenger);
        prop.visible = dress.prop() != null && up && !state.isUsingItem && !state.isCrouching && state.attackTime <= 0 && state.rightHandItemState.isEmpty() && (!dress.prop().both() || state.leftHandItemState.isEmpty());
        if (prop.visible) hold(dress.prop());
        if (state.gesture != null) {
            prop.visible &= !Gestures.pose(this, state.gesture, state.gestureTime);
        }
        // Batoľa má hlavu voči telu najväčšiu, s rastom sa pomer zmenší; nízky dospelý ju nemá maličkú. Tvár je u každého inak široká.
        float big = (1 + 0.36F * (1 - Math.min(1, state.age / 17F))) * (float) Math.sqrt(1 / Life.tall(state.look, state.age));
        head.yScale = head.zScale = big;
        head.xScale = big * (0.95F + Look.roll(state.look, 57, 5) * 0.025F);
    }

    /** Znak dospelej postavy: u detí sa neprejaví, od dvanástich do osemnástich postupne pribudne. */
    private static float adult(float grown, float scale) { return 1 + (scale - 1) * grown; }

    /** Ruka drží vec: visiaca sa hýbe s ňou, zdvihnutá ostáva zvislá. */
    private void hold(PersonMesh.Part p) {
        if (p.hangs()) rightArm.xRot *= 0.35F;
        else {
            rightArm.xRot = -p.pitch() * ((float) Math.PI / 180) + rightArm.xRot * 0.06F;
            rightArm.yRot = p.both() ? -0.3F : -0.12F;
            rightArm.zRot = 0;
            if (p.both()) {
                leftArm.xRot = rightArm.xRot;
                leftArm.yRot = 0.3F;
                leftArm.zRot = 0;
            }
        }
        // Vec je dieťa trupu, aby zhrbený chrbát ani mierka ruky nepokrivili jej tvar.
        float a = rightArm.xRot, reach = PALM_Y * (float) Math.cos(a), out = PALM_Y * (float) Math.sin(a);
        float x = p.both() ? 0 : rightArm.x - PALM_X - out * (float) Math.sin(rightArm.yRot), y = rightArm.y + reach, z = rightArm.z + out;
        float s = (float) Math.sin(-body.xRot), c = (float) Math.cos(-body.xRot);
        y -= body.y;
        z -= body.z;
        prop.setPos(x / body.xScale, y * c - z * s, (y * s + z * c) / body.zScale);
        prop.xRot = (p.hangs() ? a : 0) - body.xRot;
        prop.xScale = 1 / body.xScale;
        prop.zScale = 1 / body.zScale;
    }

    /** Len ruka, pre pohľad z vlastných očí pod cudzou tvárou. */
    public ModelPart arm(S state, boolean right) {
        setupAnim(state);
        ModelPart arm = right ? rightArm : leftArm;
        arm.resetPose();
        arm.zRot = right ? 0.1F : -0.1F;
        return arm;
    }
}
