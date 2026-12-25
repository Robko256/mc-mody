package sk.realms.elite.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Mora a motýľ: telo a dve ploché krídla. Rozloženie textúry je aj v tools/art/elite/gen.py. */
public class InsectModel extends EntityModel<InsectRenderer.State> {
    private final ModelPart left, right;

    public InsectModel(ModelPart root) {
        super(root);
        left = root.getChild("left");
        right = root.getChild("right");
    }

    public static LayerDefinition layer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-1, -1, -3, 2, 2, 6), PartPose.offset(0, 21, 0));
        root.addOrReplaceChild("left", CubeListBuilder.create().texOffs(0, 16).addBox(0, 0, -4, 7, 0, 8), PartPose.offset(1, 20.5F, 0));
        root.addOrReplaceChild("right", CubeListBuilder.create().texOffs(0, 16).mirror().addBox(-7, 0, -4, 7, 0, 8), PartPose.offset(-1, 20.5F, 0));
        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override
    public void setupAnim(InsectRenderer.State state) {
        super.setupAnim(state);
        // Sediaci hmyz krídla len pomaly otvára, letiaci nimi rýchlo máva; motýľ pomalšie než mora.
        float beat = state.resting ? 0.55F + 0.35F * Mth.sin(state.ageInTicks * 0.12F) : Mth.cos(state.ageInTicks * (state.moth ? 1.5F : 0.9F)) * 0.95F;
        left.zRot = -beat;
        right.zRot = beat;
    }
}
