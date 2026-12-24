package sk.realms.civilization.client;

import com.geckolib.animation.state.BoneSnapshot;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.core.Act;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Look;
import sk.realms.civilization.world.CitizenEntity;

/**
 * Postava v sále paláca: tanec, hudba, obsluha a publikum. Model a pohyby pripravuje tools/art/civ/tanec.py, textúra je
 * tá istá ako cez deň ({@link CitizenLooks}). Kreslí sa len to, čo má hráč v dohľade, inak sa pohyb nepočíta.
 */
final class DancerRenderer extends GeoEntityRenderer<CitizenEntity, DancerRenderer.State> {
    private static final Identifier BODY = Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "entity/dancer");
    private static final String[] PROPS = {"cup", "bottle", "quill", "stick_r", "stick_l", "lute", "drum", "ribbon_r1", "ribbon_l1"};

    static final class State extends LivingEntityRenderState implements GeoRenderState {
        private final Map<DataTicket<?>, Object> data = new HashMap<>();
        int look, stage;
        Job job = Job.NONE;
        Act act = Act.NONE;
        boolean seated;

        // GeckoLib pridáva každému stavu vlastnú mapu; zápis aj čítanie musia ísť do tej istej.
        @Override
        public Map<DataTicket<?>, Object> getDataMap() { return data; }

        @Override
        public <D> void addGeckolibData(DataTicket<D> ticket, D value) { data.put(ticket, value); }

        @Override
        public boolean hasGeckolibData(DataTicket<?> ticket) { return data.containsKey(ticket); }
    }

    private static final class Body extends GeoModel<CitizenEntity> {
        @Override
        public Identifier getModelResource(GeoRenderState state) { return BODY; }

        @Override
        public Identifier getAnimationResource(CitizenEntity entity) { return BODY; }

        @Override
        public Identifier getTextureResource(GeoRenderState state) {
            State s = (State) state;
            return CitizenLooks.texture(s.look, s.job, s.stage, s.act.dance() || s.act == Act.BOW || s.act == Act.TIRED ? 2 : 1);
        }
    }

    DancerRenderer(EntityRendererProvider.Context context) {
        super(context, new Body());
        withScale(0.9375F);
    }

    @Override
    public State createRenderState(CitizenEntity entity, Void nothing) { return new State(); }

    @Override
    public void extractRenderState(CitizenEntity entity, State state, float partialTicks) {
        state.look = entity.skin();
        state.stage = entity.stage();
        state.job = Job.values()[Math.min(entity.job(), Job.values().length - 1)];
        state.act = entity.act();
        state.seated = entity.sitting();
        super.extractRenderState(entity, state, partialTicks);
    }

    /** Ktorá rekvizita patrí k pohybu. */
    private static boolean holds(Act act, String prop) {
        return switch (act) {
            case LUTE -> prop.equals("lute");
            case DRUM -> prop.equals("drum") || prop.startsWith("stick");
            case POUR -> prop.equals("cup") || prop.equals("bottle");
            case DRINK -> prop.equals("cup");
            case WRITE -> prop.equals("quill");
            case DANCE_VEIL -> prop.startsWith("ribbon");
            default -> false;
        };
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<State> pass, BoneSnapshots bones) {
        super.adjustModelBonesForRender(pass, bones);
        State s = pass.renderState();
        for (String prop : PROPS) if (!holds(s.act, prop)) bones.ifPresent(prop, b -> b.skipRender(true).skipChildrenRender(true));
        if (Look.female(s.look)) for (String arm : new String[]{"arm_r", "arm_l"}) bones.ifPresent(arm, b -> b.setScaleX(0.82F));
        if (!s.seated) return;
        // Sediaci: trup sa hýbe ako predtým, nohy sú pokrčené na sedadle a sukňa leží na kolenách.
        bones.ifPresent("hips", b -> b.setTranslation(0, 0.9F, 0));
        for (String side : new String[]{"r", "l"}) {
            float out = (float) Math.toRadians(side.equals("r") ? 6 : -6);
            bones.ifPresent("leg_" + side, b -> bend(b, 84, out));
            bones.ifPresent("shin_" + side, b -> bend(b, -80, 0));
        }
        bones.ifPresent("skirt", b -> bend(b, 80, 0));
        bones.ifPresent("skirt_low", b -> b.skipRender(true));
    }

    private static void bend(BoneSnapshot b, float degrees, float out) { b.setRotation((float) Math.toRadians(degrees), 0, out).setScale(1, 1, 1); }
}
