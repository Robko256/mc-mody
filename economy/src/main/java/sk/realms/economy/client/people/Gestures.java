package sk.realms.economy.client.people;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import sk.realms.economy.content.Gesture;

/** Pózy gest: nábeh a dobeh sú plynulé, medzi nimi sa ruky, hlava a trup hýbu podľa času. */
final class Gestures {
    private Gestures() {
    }

    /** Vráti, či gesto potrebuje pravú ruku (vec z odevu sa vtedy schová). */
    static boolean pose(HumanoidModel<?> m, Gesture g, float t) {
        float w = ease(Math.min(1, t / .18F)) * ease(Math.min(1, (1 - t) / .22F)), s = Mth.sin(t * Mth.TWO_PI * 4), slow = Mth.sin(t * Mth.TWO_PI * 2);
        switch (g) {
            case PULL -> {                     // chytí páku hore a stiahne ju
                float down = ease(Mth.clamp((t - .3F) / .3F, 0, 1));
                arm(m.rightArm, w, -2.3F + down * 1.5F, -.2F, .12F);
                turn(m.body, w, .12F * down, 0);
                turn(m.head, w, .1F, .15F);
            }
            case CHEER -> {                    // obe ruky hore, poskakuje
                arm(m.rightArm, w, -2.75F + s * .3F, 0, .28F);
                arm(m.leftArm, w, -2.75F - s * .3F, 0, -.28F);
                turn(m.head, w, -.3F, s * .12F);
                float hop = Math.abs(s) * 1.6F * w;
                for (ModelPart p : new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm}) p.y -= hop;
                if (!Float.isNaN(hop) && m.rightLeg.xRot > -1) {
                    m.rightLeg.y -= hop;
                    m.leftLeg.y -= hop;
                }
            }
            case SAD -> {                      // chytí sa za hlavu a krúti ňou
                arm(m.rightArm, w, -2.35F, -.55F, .1F);
                arm(m.leftArm, w, -2.35F, .55F, -.1F);
                turn(m.head, w, .42F, slow * .35F);
                turn(m.body, w, .1F, 0);
            }
            case DEAL -> {                     // ľavá drží balíček, pravá rozhadzuje karty do vejára
                float k = t * 5 % 1, out = Mth.sin(k * Mth.PI);
                arm(m.leftArm, w, -1.05F, .5F, 0);
                arm(m.rightArm, w, -1.1F - out * .35F, -.6F + out * (.5F + Mth.floor(t * 5) * .16F), 0);
                turn(m.head, w, .32F, (Mth.floor(t * 5) - 2) * .12F);
            }
            case SPIN -> {                     // rozmach nad kolesom
                float k = ease(Mth.clamp((t - .2F) / .4F, 0, 1));
                arm(m.rightArm, w, -1.25F, -1 + k * 1.7F, 0);
                turn(m.body, w, .22F, -.25F + k * .5F);
                turn(m.head, w, .4F, 0);
            }
            case DRINK -> {
                float up = ease(Mth.clamp((t - .15F) / .25F, 0, 1)) * ease(Mth.clamp((.9F - t) / .2F, 0, 1));
                arm(m.rightArm, w, -1 - up * .95F, -.5F, 0);
                turn(m.head, w, -.35F * up, 0);
            }
            case CLAP -> {
                float k = Math.abs(Mth.sin(t * Mth.PI * 9)) * .34F;
                arm(m.rightArm, w, -1.35F, -.36F - .3F + k, 0);
                arm(m.leftArm, w, -1.35F, .36F + .3F - k, 0);
                turn(m.head, w, -.08F, 0);
            }
            case BET -> {                      // posunie žetóny na stôl
                float k = Mth.sin(t * Mth.PI);
                arm(m.rightArm, w, -.7F - k * .75F, -.25F, 0);
                turn(m.body, w, k * .3F, 0);
                turn(m.head, w, .3F, 0);
            }
            case WAVE -> {                     // ruka hore, dlaň sa kýve
                arm(m.rightArm, w, -2.75F, 0, -.38F - s * .26F);
                turn(m.head, w, -.06F, .1F);
            }
            case COWER -> {                    // ruky pred seba, trup dozadu, trasie sa
                float shake = Mth.sin(t * Mth.TWO_PI * 11) * .05F;
                arm(m.rightArm, w, -1.5F + shake, -.18F, 0);
                arm(m.leftArm, w, -1.5F - shake, .18F, 0);
                turn(m.body, w, -.2F, 0);
                turn(m.head, w, .12F, .42F + shake);
            }
            case BOUND -> {                    // ruky v putách hore do strán, hlava visí, občas sebou trhne
                float jerk = Mth.sin(t * Mth.TWO_PI * 13) * .1F * Math.max(0, Mth.sin(t * Mth.TWO_PI * 1.5F) - .55F);
                arm(m.rightArm, 1, -.12F + jerk, 0, 2.3F);
                arm(m.leftArm, 1, -.12F - jerk, 0, -2.3F);
                turn(m.body, 1, .06F, jerk);
                turn(m.head, 1, .5F + slow * .04F, jerk * 2.5F);
            }
            case FIST -> {                     // päsť nad hlavou
                arm(m.rightArm, w, -2.55F + s * .3F, 0, -.34F);
                turn(m.body, w, .1F, 0);
                turn(m.head, w, .1F, 0);
            }
            case POINT -> {                    // ukáže prstom priamo pred seba
                float k = ease(Mth.clamp(t / .2F, 0, 1));
                arm(m.rightArm, w, -1.57F * k, -.08F, 0);
                turn(m.body, w, 0, -.18F);
            }
            case GASP -> {                     // ruky k ústam, myknutie dozadu
                arm(m.rightArm, w, -1.68F, -.66F, 0);
                arm(m.leftArm, w, -1.68F, .66F, 0);
                turn(m.body, w, -.12F, 0);
                turn(m.head, w, -.12F, 0);
            }
            case HOE -> {                      // oboma rukami nad plece a dole do zeme
                float k = strike(t, .45F, .62F);
                arm(m.rightArm, w, -2.35F + k * 1.75F, -.25F, 0);
                arm(m.leftArm, w, -2.1F + k * 1.6F, .45F, 0);
                turn(m.body, w, .1F + k * .42F, 0);
                turn(m.head, w, .15F + k * .3F, 0);
                return false;
            }
            case HAMMER -> {
                float k = strike(t, .5F, .64F);
                arm(m.rightArm, w, -2.5F + k * 1.65F, -.1F, 0);
                arm(m.leftArm, w, -.75F, .35F, 0);
                turn(m.body, w, .06F + k * .2F, -.14F + k * .26F);
                turn(m.head, w, .28F, 0);
                return false;
            }
            case BEND -> {                     // zohne sa a ruky má pri zemi
                turn(m.body, w, .85F, 0);
                arm(m.rightArm, w, -1.15F + s * .16F, -.15F, 0);
                arm(m.leftArm, w, -1.05F - s * .16F, .15F, 0);
                turn(m.head, w, .55F, 0);
                for (ModelPart p : new ModelPart[] {m.head, m.rightArm, m.leftArm}) {
                    p.y += 3.4F * w;
                    p.z -= 5.2F * w;
                }
                m.body.y += 3.2F * w;
                m.body.z -= 8.4F * w;
                return false;
            }
            case STIR -> {                     // krúži lyžicou alebo prehrabuje oheň
                float a = t * Mth.TWO_PI * 3;
                arm(m.rightArm, w, -1.05F + Mth.sin(a) * .16F, -.2F + Mth.cos(a) * .3F, 0);
                arm(m.leftArm, w, -.6F, .3F, 0);
                turn(m.head, w, .34F, Mth.cos(a) * .08F);
                turn(m.body, w, .08F, 0);
                return false;
            }
            case WRITE -> {
                arm(m.rightArm, w, -1.05F + Mth.sin(t * Mth.TWO_PI * 9) * .05F, -.45F + t * .4F, 0);
                arm(m.leftArm, w, -.95F, .4F, 0);
                turn(m.head, w, .42F, -.1F + t * .2F);
                return false;
            }
            case POUR -> {
                float k = ease(Mth.clamp((t - .15F) / .3F, 0, 1));
                arm(m.rightArm, w, -1.25F, -.2F + slow * .25F, k * .9F);
                turn(m.body, w, .16F, slow * .12F);
                turn(m.head, w, .4F, 0);
                return false;
            }
            case WIPE -> {
                arm(m.rightArm, w, -1.1F, -.15F + slow * .55F, 0);
                turn(m.body, w, .16F, slow * .1F);
                turn(m.head, w, .36F, slow * .15F);
                return false;
            }
            case KNEAD -> {                    // obe ruky striedavo tlačia do cesta
                arm(m.rightArm, w, -1 + s * .22F, -.25F, 0);
                arm(m.leftArm, w, -1 - s * .22F, .25F, 0);
                turn(m.body, w, .16F + Math.abs(s) * .06F, 0);
                turn(m.head, w, .4F, 0);
                return false;
            }
            case TALK -> {
                arm(m.rightArm, w, -.9F + s * .18F, -.1F + slow * .3F, .1F);
                turn(m.head, w, slow * .08F, slow * .2F);
                return false;
            }
        }
        return true;
    }

    /** Rozmach a úder: pomaly hore (0), v čase {@code hit} dopadne (1) a ostane dole. */
    private static float strike(float t, float swing, float hit) { return t < swing ? 0 : t < hit ? (t - swing) / (hit - swing) * ((t - swing) / (hit - swing)) : 1; }

    private static float ease(float x) { return x * x * (3 - 2 * x); }

    private static void arm(ModelPart p, float w, float x, float y, float z) {
        p.xRot = Mth.lerp(w, p.xRot, x);
        p.yRot = Mth.lerp(w, p.yRot, y);
        p.zRot = Mth.lerp(w, p.zRot, z);
    }

    private static void turn(ModelPart p, float w, float x, float y) {
        p.xRot += x * w;
        p.yRot += y * w;
    }
}
