package sk.realms.economy.client.people;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.FormattedCharSequence;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.mind.Say;

/** Veta nad hlavou človeka: najviac tri riadky písmom okien, vždy otočené ku kamere. Zblízka ju počuť, zďaleka nie. */
public final class Speech {
    private static final int WIDTH = 150, FULL = 0xF000F0, PAPER = 0xC0121317, LINES = 3;
    private static final float SCALE = .0155F, RANGE = 14;

    private Speech() {
    }

    public static void extract(String said, PersonState s) {
        s.speech = said.isEmpty() || s.distanceToCameraSq > RANGE * RANGE ? List.of() : Minecraft.getInstance().font.split(Ui.in(Ui.BODY, Say.text(said)), WIDTH).stream().limit(LINES).toList();
        // Meno by sa s vetou prekrývalo.
        if (!s.speech.isEmpty()) s.nameTag = null;
    }

    public static void submit(PersonState s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        if (s.speech.isEmpty() || s.isInvisible) return;
        Font font = Minecraft.getInstance().font;
        pose.pushPose();
        pose.translate(0, s.boundingBoxHeight + .3F + (s.mark > 0 ? .55F : 0), 0);
        pose.mulPose(camera.orientation);
        pose.scale(SCALE, -SCALE, SCALE);
        float y = -11 * s.speech.size();
        for (FormattedCharSequence line : s.speech) {
            out.submitText(pose, -font.width(line) / 2F, y, line, false, Font.DisplayMode.NORMAL, FULL, 0xFFF1F1EE, PAPER, 0);
            y += 11;
        }
        pose.popPose();
    }
}
