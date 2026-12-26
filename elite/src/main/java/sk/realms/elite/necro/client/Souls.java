package sk.realms.elite.necro.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.arts.client.SoulModel;
import sk.realms.elite.necro.Necro;
import sk.realms.elite.necro.NecroNetwork;

/** Duše, ktoré vidí len Nekromant: lebka s vlniacim sa chvostom visí nad miestom smrti, a keď ju Kosa vezme, vletí špirálou do čepele. */
public final class Souls {
    static final int[] MAIN = {0xFFFF2E4E, 0xFF1EE0CE}, HI = {0xFFFFA8B2, 0xFFC4FFF8};
    private static final int RARE = 0xFFFFC23A, TAKEN = 13, LOST = 22;
    private static final Map<Integer, Body> LIVE = new HashMap<>();

    private Souls() {
    }

    static void clear() { LIVE.clear(); }

    static void appear(NecroNetwork.Soul s) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        LIVE.put(s.id(), new Body(s));
        level.playLocalSound(s.x(), s.y(), s.z(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.6F, s.rare() ? 0.6F : 1.3F, false);
    }

    static void gone(int id, boolean taken) {
        Body b = LIVE.get(id);
        if (b != null) b.leave(taken);
    }

    static void tick() { LIVE.values().removeIf(b -> ++b.age > b.life || b.leaving >= 0 && ++b.leaving > (b.taken ? TAKEN : LOST)); }

    /** Duša pri zameriavači; rovnaké pravidlo ako server, slúži len na nápovedu. */
    static @Nullable Body aimed(Player p) {
        Vec3 eye = p.getEyePosition(), look = p.getViewVector(1);
        Body best = null;
        double bestOff = 0.9;
        for (Body b : LIVE.values()) {
            Vec3 d = b.home.subtract(eye);
            double along = d.dot(look);
            if (b.leaving >= 0 || along < -0.5 || d.length() > sk.realms.elite.necro.NecroService.SOUL_REACH) continue;
            double off = d.subtract(look.scale(Math.max(0, along))).length();
            if (off < bestOff) {
                bestOff = off;
                best = b;
            }
        }
        return best;
    }

    static void submit(SubmitCustomGeometryEvent e) {
        Player p = Minecraft.getInstance().player;
        if (p == null || LIVE.isEmpty()) return;
        Vec3 cam = e.getLevelRenderState().cameraRenderState.pos;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        PoseStack pose = e.getPoseStack();
        for (Body b : List.copyOf(LIVE.values())) b.draw(pose, e, cam, p, partial);
    }

    static final class Body {
        final Vec3 home;
        final boolean rare;
        final Necro.@Nullable Kind kind;
        final int tone, hi;
        private final float phase;
        private final int life;
        private int age, leaving = -1;
        private boolean taken;

        Body(NecroNetwork.Soul s) {
            home = new Vec3(s.x(), s.y(), s.z());
            rare = s.rare();
            kind = s.kind() < 0 ? null : Necro.Kind.of(s.kind());
            tone = rare ? RARE : MAIN[s.color()];
            hi = rare ? 0xFFFFDE85 : HI[s.color()];
            phase = s.id() * 1.7F;
            life = s.ticks() + 40;
        }

        void leave(boolean taken) {
            if (leaving >= 0) return;
            this.taken = taken;
            leaving = 0;
        }

        /** Čepeľ Kosy: nad pravým plecom Nekromanta. */
        private static Vec3 blade(Player p, float partial) {
            float yaw = p.getViewYRot(partial) * Mth.DEG_TO_RAD;
            return p.getPosition(partial).add(-Mth.cos(yaw) * 0.5 - Mth.sin(yaw) * 0.7, 1.5, -Mth.sin(yaw) * 0.5 + Mth.cos(yaw) * 0.7);
        }

        private void draw(PoseStack pose, SubmitCustomGeometryEvent e, Vec3 cam, Player p, float partial) {
            float a = age + partial, in = Math.min(1, a / 12), size = (rare ? 1.2F : 0.9F) * in, jaw = 0.25F + 0.2F * Mth.sin(a * 0.12F + phase), alpha = 1;
            Vec3 at = home.add(Mth.sin(a * 0.07F + phase) * 0.08, (1 - in) * -0.5 + Mth.sin(a * 0.11F + phase) * 0.09, Mth.cos(a * 0.06F + phase) * 0.08);
            float yaw = (float) Math.atan2(cam.x - at.x, cam.z - at.z);
            if (leaving >= 0) {
                float t = Math.min(1, (leaving + partial) / (taken ? TAKEN : LOST));
                if (taken) {
                    // Špirála do čepele, cestou sa duša stláča a kričí.
                    Vec3 way = blade(p, partial).subtract(home);
                    float k = t * t * (3 - 2 * t), turn = t * 9 + phase, r = 0.55F * Mth.sin(t * Mth.PI);
                    at = home.add(way.scale(k)).add(Mth.cos(turn) * r, Mth.sin(turn) * r * 0.7, Mth.sin(turn) * r);
                    size *= 1 - 0.8F * k;
                    yaw = (float) Math.atan2(way.x, way.z);
                    jaw = 1;
                } else {
                    at = at.add(0, -1.1 * t * t, 0);
                    size *= 1 - t;
                    alpha = 1 - t;
                }
            }
            pose.pushPose();
            pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
            SoulModel.draw(pose, e.getSubmitNodeCollector(), a + phase * 10, yaw, size, jaw, alpha, tone, hi);
            pose.popPose();
        }
    }
}
