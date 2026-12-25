package sk.realms.economy.client.people;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import sk.realms.economy.people.Look;

/** Postava človeka REALMS (obyvatelia osady, úradníci a návštevníci budov): ľudské telo so sukňou, účesmi, bradou a pokrývkou hlavy. Rozmery dielov sú aj v tools/art/civ/postavy.py. */
public class PersonModel<S extends PersonState> extends HumanoidModel<S> {
    private final ModelPart bun, braid, longHair, beard, brim, crown, cap, skirt, flare, hem, tunic, puffRight, puffLeft, jacket, cloak, pack, pouch, stick;

    public PersonModel(ModelPart root) {
        super(root, RenderTypes::entityCutout);
        bun = head.getChild("bun");
        braid = head.getChild("braid");
        longHair = head.getChild("long_hair");
        beard = head.getChild("beard");
        brim = head.getChild("brim");
        crown = head.getChild("crown");
        cap = head.getChild("cap");
        skirt = body.getChild("skirt");
        flare = skirt.getChild("flare");
        hem = skirt.getChild("hem");
        tunic = body.getChild("tunic");
        puffRight = rightArm.getChild("puff");
        puffLeft = leftArm.getChild("puff");
        jacket = body.getChild("jacket");
        cloak = body.getChild("cloak");
        pack = body.getChild("pack");
        pouch = body.getChild("pouch");
        stick = rightArm.getChild("stick");
    }

    public static LayerDefinition layer() {
        MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
        PartDefinition head = mesh.getRoot().getChild("head"), body = mesh.getRoot().getChild("body");
        CubeDeformation loose = new CubeDeformation(0.6F);
        head.addOrReplaceChild("bun", CubeListBuilder.create().texOffs(72, 0).addBox(-2.0F, -7.5F, 3.6F, 4.0F, 4.0F, 3.0F), PartPose.ZERO);
        head.addOrReplaceChild("braid", CubeListBuilder.create().texOffs(88, 0).addBox(-1.0F, -2.0F, 3.0F, 2.0F, 10.0F, 2.0F), PartPose.ZERO);
        head.addOrReplaceChild("long_hair", CubeListBuilder.create().texOffs(96, 0).addBox(-4.0F, -0.5F, 2.6F, 8.0F, 7.0F, 2.0F, new CubeDeformation(0.3F)), PartPose.ZERO);
        head.addOrReplaceChild("beard", CubeListBuilder.create().texOffs(64, 8).addBox(-3.0F, -1.5F, -4.6F, 6.0F, 4.0F, 1.0F), PartPose.ZERO);
        head.addOrReplaceChild("brim", CubeListBuilder.create().texOffs(64, 16).addBox(-7.0F, -7.0F, -7.0F, 14.0F, 1.0F, 14.0F), PartPose.ZERO);
        head.addOrReplaceChild("crown", CubeListBuilder.create().texOffs(64, 32).addBox(-4.0F, -10.6F, -4.0F, 8.0F, 4.0F, 8.0F, loose), PartPose.ZERO);
        head.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(96, 32).addBox(-4.0F, -8.6F, -4.0F, 8.0F, 2.0F, 8.0F, new CubeDeformation(0.75F)), PartPose.ZERO);
        body.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(64, 46).addBox(-4.5F, 0.0F, -2.5F, 9.0F, 11.0F, 5.0F), PartPose.offset(0.0F, 9.3F, 0.0F));
        // Zvonová sukňa, tunika a nadýchané rukávy berú farbu z tých istých miest textúry ako sukňa, trup a ruky (sukňa spodné, tunika prostredné bez opaska, rukávy horné riadky).
        PartDefinition skirt = body.getChild("skirt");
        skirt.addOrReplaceChild("flare", CubeListBuilder.create().texOffs(64, 49).addBox(-4.5F, 3.0F, -2.5F, 9.0F, 4.0F, 5.0F, new CubeDeformation(0.45F)), PartPose.ZERO);
        skirt.addOrReplaceChild("hem", CubeListBuilder.create().texOffs(64, 53).addBox(-4.5F, 7.0F, -2.5F, 9.0F, 4.0F, 5.0F, new CubeDeformation(0.95F)), PartPose.ZERO);
        body.addOrReplaceChild("tunic", CubeListBuilder.create().texOffs(16, 20).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 4.0F, 4.0F, new CubeDeformation(0.42F)), PartPose.offset(0.0F, 11.4F, 0.0F));
        mesh.getRoot().getChild("right_arm").addOrReplaceChild("puff", CubeListBuilder.create().texOffs(40, 16).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.6F)), PartPose.ZERO);
        mesh.getRoot().getChild("left_arm").addOrReplaceChild("puff", CubeListBuilder.create().texOffs(32, 48).addBox(-1.0F, -2.0F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.6F)), PartPose.ZERO);
        body.addOrReplaceChild("cloak", CubeListBuilder.create().texOffs(92, 46).addBox(-4.0F, 0.0F, 0.0F, 8.0F, 13.0F, 1.0F, new CubeDeformation(0.35F)), PartPose.offset(0.0F, 0.4F, 2.5F));
        body.addOrReplaceChild("pack", CubeListBuilder.create().texOffs(110, 46).addBox(-3.0F, 0.0F, 0.0F, 6.0F, 6.0F, 3.0F), PartPose.offset(0.0F, 1.5F, 2.3F));
        body.addOrReplaceChild("pouch", CubeListBuilder.create().texOffs(110, 56).addBox(0.0F, 0.0F, 0.0F, 3.0F, 3.0F, 1.0F), PartPose.offset(1.2F, 9.6F, -3.3F));
        mesh.getRoot().getChild("right_arm").addOrReplaceChild("stick", CubeListBuilder.create().texOffs(120, 56).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 7.0F, 1.0F), PartPose.offset(-1.0F, 8.5F, -1.0F));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(S state) {
        super.setupAnim(state);
        boolean female = Look.female(state.look), grown = state.stage > 0;
        int style = Look.style(state.look);
        Outfit o = state.outfit;
        bun.visible = style == (female ? 4 : 6);
        braid.visible = female && style == 5;
        longHair.visible = female ? style == 2 || style == 3 : style == 3;
        beard.visible = PersonLooks.beard(state.look, state.stage) == 3;
        int wear = PersonLooks.head(state.look, o, state.stage);
        brim.visible = wear == Outfit.BRIMMED;
        crown.visible = wear == Outfit.BRIMMED || wear == Outfit.TALL;
        cap.visible = wear == Outfit.CAP;
        // V posteli bez klobúka.
        if (state.asleep) brim.visible = crown.visible = cap.visible = false;
        // Husté kučery majú objem; časť žien nosí nohavice a tuniku namiesto sukne.
        hat.xScale = hat.yScale = hat.zScale = style == Look.COILS ? 1.17F : 1;
        boolean trousers = female && Look.trousers(state.look);
        skirt.visible = (female && !trousers || o.robe()) && !state.isPassenger;
        skirt.zScale = 1 + Math.abs(rightLeg.xRot) * 1.3F;
        // Strih šiat: rovné, do A, alebo zvon; muži nosia tuniku cez nohavice, časť ľudí má nadýchané rukávy.
        int bell = female && !trousers && grown && !o.robe() ? Look.roll(state.look, 8, 3) : 0;
        flare.visible = bell == 2;
        hem.visible = bell >= 1;
        tunic.visible = (!female || trousers) && grown && !o.robe() && !state.isPassenger && Look.roll(state.look, 9, 5) < 3;
        tunic.zScale = 1 + Math.abs(rightLeg.xRot) * 0.9F;
        puffRight.visible = puffLeft.visible = grown && (female ? Look.roll(state.look, 10, 3) == 0 : Look.build(state.look) == Look.BROAD);
        jacket.visible = grown;
        boolean up = !state.asleep && !state.isPassenger;
        cloak.visible = grown && PersonLooks.cloak(state.look, o);
        pack.visible = grown && up && o.pack();
        pouch.visible = grown && PersonLooks.pouch(state.look, o);
        stick.visible = state.stage == 3 && up && state.rightHandItemState.isEmpty();
        // Plášť veje pri chôdzi.
        cloak.xRot = 0.06F + Math.min(0.6F, state.walkAnimationSpeed * 0.5F);
        // Postava: štíhla, bežná, plecnatá, tučná. Ženy majú útlejšie ramená, deti väčšiu hlavu.
        int build = grown ? Look.build(state.look) : Look.NORMAL;
        float wide = build == Look.SLIM ? 0.84F : build == Look.BROAD ? 1.2F : build == Look.STOUT ? 1.26F : 1;
        float deep = build == Look.SLIM ? 0.85F : build == Look.BROAD ? 1.1F : build == Look.STOUT ? 1.7F : 1;
        float arm = (female || !grown ? 0.82F : 1) * (build == Look.SLIM ? 0.8F : build == Look.BROAD ? 1.2F : build == Look.STOUT ? 1.08F : 1);
        body.xScale = wide;
        body.zScale = deep;
        rightArm.xScale = leftArm.xScale = arm;
        rightArm.zScale = leftArm.zScale = build == Look.BROAD ? 1.1F : build == Look.SLIM ? 0.9F : 1;
        rightArm.x -= (wide - 1) * 4;
        leftArm.x += (wide - 1) * 4;
        rightLeg.xScale = leftLeg.xScale = build == Look.SLIM ? 0.84F : build == Look.NORMAL ? 1 : 1.12F;
        rightLeg.zScale = leftLeg.zScale = build == Look.STOUT ? 1.25F : build == Look.SLIM ? 0.88F : 1;
        // Starý človek je zhrbený a opiera sa o palicu.
        if (state.stage == 3 && up) {
            body.xRot += 0.24F;
            head.y += 1.0F;
            head.z -= 2.6F;
            rightArm.z -= 1.8F;
            leftArm.z -= 1.8F;
            rightArm.y += 0.6F;
            leftArm.y += 0.6F;
            if (stick.visible) {
                rightArm.xRot = -0.42F + rightArm.xRot * 0.25F;
                stick.xRot = -rightArm.xRot;
                stick.yScale = 2.05F;
            }
        }
        // Nízky človek nemá maličkú hlavu.
        float big = (1 + Math.max(0, 0.93F - state.scale) * 0.75F) * (grown ? (float) Math.sqrt(100.0 / Look.height(state.look)) : 1);
        head.xScale = head.yScale = head.zScale = big;
    }
}
