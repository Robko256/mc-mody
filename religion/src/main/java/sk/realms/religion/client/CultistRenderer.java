package sk.realms.religion.client;

import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import sk.realms.elite.client.InsectRenderer;
import sk.realms.elite.client.mesh.MeshModel;
import sk.realms.elite.client.voxel.VoxelModel;
import sk.realms.elite.core.Order;
import sk.realms.religion.content.Cultist;
import sk.realms.religion.core.God;
import java.util.HashMap;
import java.util.Map;

/**
 * Ľudia kultu cez GeckoLib: hladké modely s kĺbmi a ohybnou látkou ({@link MeshModel}, tools/art/religion/mesh.cjs), pohyby tools/art/motion/kult.py.
 * Tu sa pridá len pohľad hlavy na kameru, rast pri zrode a kŕdeľ okolo pápeža.
 */
public class CultistRenderer extends GeoEntityRenderer<Cultist, CultistRenderer.State> {
    static final String[] RANK = {"pope", "archcardinal", "cardinal", "bishop", "priest", "fanatic", "believer"};
    private static final Identifier SOUL = CultClient.id("necro_soul"), DEED = Identifier.fromNamespaceAndPath("realms_elite", "sudca_zvitok"), STAR = CultClient.id("dimen_soul");
    /** Päť tvárí Prízrakovho pápeža: pokoj, hnev, smútok, strach a závisť. */
    private static final Identifier[] FACES = java.util.stream.IntStream.range(0, 5).mapToObj(i -> CultClient.id("phantom_face_" + i)).toArray(Identifier[]::new);
    private static final int SWARM = 9;
    private static final float BIRTH = 100;

    public static final class State extends LivingEntityRenderState implements GeoRenderState {
        private final Map<DataTicket<?>, Object> data = new HashMap<>();
        int role;
        God god = God.FOUNDER;
        /** Kľačanie 0 až 1 (zdvihne kŕdeľ), pohľad hlavy v stupňoch a zrod pápeža 0 až 1. */
        float kneel, look, nod, birth = 1;

        String art() { return god.art(RANK[role]); }

        @Override
        public Map<DataTicket<?>, Object> getDataMap() { return data; }

        @Override
        public <D> void addGeckolibData(DataTicket<D> ticket, D value) { data.put(ticket, value); }

        @Override
        public boolean hasGeckolibData(DataTicket<?> ticket) { return data.containsKey(ticket); }
    }

    private static final class Body extends GeoModel<Cultist> {
        @Override
        public Identifier getModelResource(GeoRenderState state) { return CultClient.id(state instanceof State s ? s.art() : RANK[6]); }

        @Override
        public Identifier getTextureResource(GeoRenderState state) { return CultClient.id("textures/entity/cult/" + (state instanceof State s ? s.art() : RANK[6]) + ".png"); }

        @Override
        public Identifier getAnimationResource(Cultist e) { return CultClient.id("entity/cult/" + e.kind().art(RANK[Math.clamp(e.role(), 0, RANK.length - 1)])); }

        @Override
        public BakedGeoModel getBakedModel(Identifier id) { return MeshModel.get(id); }
    }

    public CultistRenderer(EntityRendererProvider.Context context) {
        super(context, new Body());
        withRenderLayer(AutoGlowingGeoLayer::new);
        shadowRadius = .45F;
    }

    /** Plášť, berla a brána za pápežom siahajú ďalej než telo. */
    @Override
    protected AABB getBoundingBoxForCulling(Cultist e) { return super.getBoundingBoxForCulling(e).inflate(1); }

    @Override
    public State createRenderState(Cultist e, Void nothing) { return new State(); }

    @Override
    public void extractRenderState(Cultist e, State s, float partial) {
        s.role = Math.clamp(e.role(), 0, RANK.length - 1);
        s.god = e.kind();
        s.birth = e.birth() ? Math.clamp((e.tickCount + partial) / BIRTH, 0, 1) : 1;
        s.kneel = e.settle += ((e.kneels() ? 1 : 0) - e.settle) * .06F;
        var eye = entityRenderDispatcher.camera == null ? null : entityRenderDispatcher.camera.position();
        float want = 0, nod = 0;
        if (eye != null && !e.kneels() && !e.bows() && !e.birth() && eye.distanceToSqr(e.position()) < 100) {
            want = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(e.getX() - eye.x, eye.z - e.getZ())) - Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot));
            nod = (float) -Math.toDegrees(Math.atan2(eye.y - e.getEyeY(), eye.subtract(e.position()).horizontalDistance()));
            // Kto stojí za chrbtom, toho nesleduje.
            if (Math.abs(want) > 100) want = nod = 0;
        }
        s.look = e.look += (Math.clamp(want, -55, 55) - e.look) * .08F;
        s.nod = e.nod += (Math.clamp(nod, -25, 30) - e.nod) * .08F;
        super.extractRenderState(e, s, partial);
        // Biely porcelán by v tme lampášov zhnedol, preto má vlastný jas.
        s.lightCoords = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(s.lightCoords), s.god == God.PHANTOM ? 15 : 7), LightCoordsUtil.sky(s.lightCoords));
        s.addGeckolibData(DataTickets.PACKED_LIGHT, s.lightCoords);
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<State> pass, BoneSnapshots bones) {
        super.adjustModelBonesForRender(pass, bones);
        State s = pass.renderState();
        bones.ifPresent("head", b -> b.setRotY(b.getRotY() - s.look * Mth.DEG_TO_RAD).setRotX(b.getRotX() - s.nod * Mth.DEG_TO_RAD));
    }

    /** Pri zrode rastie, až keď sa kŕdeľ zletí. */
    @Override
    public void scaleModelForRender(RenderPassInfo<State> pass, float width, float height) {
        float body = Math.max((float) Mth.smoothstep(Math.clamp(pass.renderState().birth * 1.6F - .6F, 0, 1)), .001F);
        super.scaleModelForRender(pass, width * body, height * body);
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        super.submit(s, pose, out, camera);
        if (s.role == 0) swarm(s, pose, out, s.lightCoords);
    }

    /** Duša letí tvárou dopredu a plameň ťahá za sebou. */
    private static void soul(PoseStack pose, SubmitNodeCollector out, int i, float t) {
        VoxelModel m = VoxelModel.get(SOUL);
        pose.mulPose(Axis.XP.rotation(.3F + Mth.sin(t * .09F + i) * .15F));
        for (VoxelModel.Part part : m.parts) m.submit(part, pose, out, 1 / 56F, LightCoordsUtil.pack(13, 13), OverlayTexture.NO_OVERLAY);
    }

    /** Prísaha okolo Zapečateného pápeža: zvitok sa pomaly otáča a vlní. */
    private static void deed(PoseStack pose, SubmitNodeCollector out, int i, float t) {
        VoxelModel m = VoxelModel.get(DEED);
        pose.mulPose(Axis.YP.rotation(Mth.sin(t * .04F + i) * .5F));
        pose.mulPose(Axis.ZP.rotation(Mth.sin(t * .06F + i * 2) * .22F));
        for (VoxelModel.Part part : m.parts) m.submit(part, pose, out, 1 / 100F, LightCoordsUtil.pack(12, 12), OverlayTexture.NO_OVERLAY);
    }

    /** Úlomok brány okolo Pápeža Brán: kryštál s kúskami kameňa sa pomaly prevracia. */
    private static void star(PoseStack pose, SubmitNodeCollector out, int i, float t) {
        VoxelModel m = VoxelModel.get(STAR);
        pose.mulPose(Axis.YP.rotation(t * .05F + i));
        pose.mulPose(Axis.ZP.rotation(.4F + Mth.sin(t * .05F + i * 2) * .4F));
        for (VoxelModel.Part part : m.parts) m.submit(part, pose, out, 1 / 64F, LightCoordsUtil.pack(14, 14), OverlayTexture.NO_OVERLAY);
    }

    /** Maska okolo pápeža Bez tváre: hľadí od neho a pomaly sa nakláňa, akoby počúvala. */
    private static void face(PoseStack pose, SubmitNodeCollector out, int i, float t) {
        VoxelModel m = VoxelModel.get(FACES[i % FACES.length]);
        pose.mulPose(Axis.YP.rotation(-Mth.HALF_PI + Mth.sin(t * .05F + i) * .35F));
        pose.mulPose(Axis.ZP.rotation(Mth.sin(t * .07F + i * 2) * .25F));
        for (VoxelModel.Part part : m.parts) m.submit(part, pose, out, 1 / 52F, LightCoordsUtil.pack(12, 12), OverlayTexture.NO_OVERLAY);
    }

    /** Živé mory a motýle (u Nekromanta duše, u Sudcu prísahy, u Dimenzionistu úlomky brán, u Prízraka masky): krúžia okolo pápeža, pred bohom sa zdvihnú do koruny nad jeho hlavou. */
    private static void swarm(State s, PoseStack pose, SubmitNodeCollector out, int light) {
        int many = s.birth < 1 ? SWARM * 4 : SWARM;
        for (int i = 0; i < many; i++) {
            float t = s.ageInTicks, a = t * (.02F + i % 3 * .006F) + i * Mth.TWO_PI / SWARM, k = s.kneel, far = 1 - (float) Mth.smoothstep(s.birth);
            float r = Mth.lerp(k, .75F + .22F * Mth.sin(t * .03F + i * 2), .85F), y = Mth.lerp(k, .5F + (i * .37F) % 1.6F + .16F * Mth.sin(t * .06F + i), 2.45F + .07F * Mth.sin(t * .08F + i));
            r += far * (3 + i % 7 * .6F);
            y += far * (i % 5 * .5F - .4F);
            float phase = t * (i % 3 == 0 ? .85F : 1.35F) + i;
            pose.pushPose();
            pose.translate(Mth.cos(a) * r, y, Mth.sin(a) * r);
            pose.mulPose(Axis.YP.rotation(-a));
            pose.scale(-1, -1, 1);
            pose.mulPose(Axis.XP.rotation(-.3F));
            if (s.god == God.NECROMANCER) {
                soul(pose, out, i, t);
                pose.popPose();
                continue;
            }
            if (s.god == God.JUDGE) {
                deed(pose, out, i, t);
                pose.popPose();
                continue;
            }
            if (s.god == God.DIMENSIONIST) {
                star(pose, out, i, t);
                pose.popPose();
                continue;
            }
            if (s.god == God.PHANTOM) {
                face(pose, out, i, t);
                pose.popPose();
                continue;
            }
            InsectRenderer.wings(InsectRenderer.model(Order.piece(i % 3 == 0 ? Order.BUTTERFLY : Order.MOTH, i % Order.SPECIES), true), pose, out, 1 / 72F, .25F + Mth.cos(phase) * .95F, .2F + Mth.cos(phase - .55F) * .8F, light);
            pose.popPose();
        }
    }
}
