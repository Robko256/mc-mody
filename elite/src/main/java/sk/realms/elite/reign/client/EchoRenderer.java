package sk.realms.elite.reign.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import sk.realms.economy.client.people.PersonState;
import sk.realms.elite.reign.Echo;
import sk.realms.elite.reign.FormEntity;

/** Človek v moci amoka: zlatá, kamenná či ľadová socha, priesvitný prízrak alebo väzeň v červenom svetle; inak obyčajný človek. */
public class EchoRenderer extends CreatedRenderer {
    private static final class Shade extends PersonState { int tone; }

    public EchoRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override
    public PersonState createRenderState() { return new Shade(); }

    @Override
    public void extractRenderState(FormEntity entity, PersonState state, float partial) {
        super.extractRenderState(entity, state, partial);
        int tone = entity instanceof Echo e ? e.tone() : Echo.PLAIN;
        ((Shade) state).tone = tone;
        if (tone == Echo.GOLD || tone == Echo.STONE || tone == Echo.ICE) {
            // Socha nedýcha ani nehýbe hlavou.
            state.ageInTicks = 0;
            state.yRot = state.xRot = 0;
        }
        if (tone == Echo.GHOST) state.shadowPieces.clear();
    }

    @Override
    protected int getModelTint(PersonState state) {
        return switch (((Shade) state).tone) {
            case Echo.GOLD -> 0xFFFFC94A;
            case Echo.GHOST -> 0x8CB9C8FF;
            case Echo.STONE -> 0xFF8A8680;
            case Echo.ICE -> 0xFF9CD4FF;
            case Echo.MAD -> 0xFFFFB0A8;
            default -> -1;
        };
    }

    @Override
    protected RenderType getRenderType(PersonState state, boolean visible, boolean transparent, boolean glowing) {
        return visible && ((Shade) state).tone == Echo.GHOST ? RenderTypes.entityTranslucentCullItemTarget(getTextureLocation(state)) : super.getRenderType(state, visible, transparent, glowing);
    }
}
