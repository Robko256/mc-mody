package sk.realms.elite.reign.client;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoObjectRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import com.geckolib.util.GeckoLibUtil;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.reign.Act;
import sk.realms.elite.reign.PlumeNetwork.Glimpse;

/** Výjavy mocí zo skutočných 3D modelov ({@link Act}): kŕdeľ, vlna po zemi, let, páví vejár, reťaz a výjav na mieste. Dejú sa len na obrazovke. */
final class Acts {
    /** Naraz môže byť vidieť len toľko výjavov; najstarší ustúpi. */
    private static final int MOST = 40;
    private static final float FAN = 22;

    private record Show(Glimpse g, Act what, float since) {
        float life() { return g.kind() == Glimpse.FAN ? FAN : g.kind() == Glimpse.FLY ? 10 + Math.min(10, reach() * 0.4F) : what.life; }

        float reach() { return Mth.sqrt(g.dx() * g.dx() + g.dy() * g.dy() + g.dz() * g.dz()); }
    }

    private static final List<Show> ALL = new ArrayList<>();
    private static final Map<Act, Body> BODIES = new EnumMap<>(Act.class);
    private static @Nullable Stage stage;

    private Acts() {
    }

    static boolean none() { return ALL.isEmpty() && BLOCKS.isEmpty(); }

    static void clear() {
        ALL.clear();
        BLOCKS.clear();
    }

    /** Vytrhnutý blok sveta na ceste do papule alebo na zem. */
    private record Torn(Glimpse g, MovingBlockRenderState look, float since, float ground) { }

    private static final List<Torn> BLOCKS = new ArrayList<>();
    private static final int TORN = 160, TORN_LIFE = 26;

    private static void tear(Glimpse g) {
        var level = Minecraft.getInstance().level;
        var state = Block.stateById(g.act());
        if (level == null || state.getRenderShape() != RenderShape.MODEL) return;
        if (BLOCKS.size() >= TORN) BLOCKS.removeFirst();
        BlockPos at = BlockPos.containing(g.x(), g.y(), g.z());
        MovingBlockRenderState b = new MovingBlockRenderState();
        b.randomSeedPos = b.blockPos = at;
        b.blockState = state;
        b.biome = level.getBiome(at);
        b.cardinalLighting = level.cardinalLighting();
        b.lightEngine = level.getLightEngine();
        int down = 0;
        BlockPos land = at.offset(Math.round(g.dx() * 4), 0, Math.round(g.dz() * 4));
        while (down < 24 && level.getBlockState(land.below(down + 1)).getCollisionShape(level, land.below(down + 1)).isEmpty()) down++;
        BLOCKS.add(new Torn(g, b, Visions.now(), down));
    }

    private static void torn(PoseStack pose, SubmitNodeCollector out, CameraRenderState cam, float now) {
        BLOCKS.removeIf(b -> now - b.since > TORN_LIFE);
        for (Torn b : BLOCKS) {
            Glimpse g = b.g;
            boolean eaten = g.count() == 0;
            float own = Mth.frac((float) (g.x() * 0.37 + g.y() * 0.61 + g.z() * 0.83)), t = (now - b.since) / TORN_LIFE, k = Mth.clamp(eaten ? t * 1.5F - own * 0.5F : t * 1.25F, 0, 1), size;
            pose.pushPose();
            pose.translate(g.x() + 0.5 - cam.pos.x, g.y() + 0.5 - cam.pos.y, g.z() + 0.5 - cam.pos.z);
            if (eaten) {
                // Zakýve sa, vytrhne sa a po oblúku vletí do papule.
                float e = k * k;
                pose.translate(g.dx() * e, g.dy() * e + Mth.sin(k * Mth.PI) * 0.9F, g.dz() * e);
                size = 0.98F * (1 - 0.8F * e) * (1 - Morphs.smooth(0.92F, 1, k));
            } else {
                float up = 1.6F + own * 2.4F, y = Math.max(-b.ground, up * k * 1.6F - (up * 1.6F + b.ground) * k * k), far = 2.5F + own * 4;
                pose.translate((g.dx() + (own - 0.5F) * 0.7F) * far * k, y, (g.dz() + (0.5F - own) * 0.7F) * far * k);
                size = 0.9F * (1 - Morphs.smooth(0.85F, 1, t));
            }
            pose.mulPose(Axis.YP.rotation(k * (own - 0.5F) * 7));
            pose.mulPose(Axis.XP.rotation(k * (2 + own * 4)));
            pose.scale(Math.max(0.001F, size), Math.max(0.001F, size), Math.max(0.001F, size));
            pose.translate(-0.5F, -0.5F, -0.5F);
            out.submitMovingBlock(pose, b.look);
            pose.popPose();
        }
    }

    static void accept(Glimpse g) {
        if (g.kind() == Glimpse.BLOCK) {
            tear(g);
            return;
        }
        if (ALL.size() >= MOST) ALL.removeFirst();
        ALL.add(new Show(g, Act.of(g.act()), Visions.now()));
    }

    static void submit(PoseStack pose, SubmitNodeCollector out, CameraRenderState cam) {
        float now = Visions.now();
        torn(pose, out, cam, now);
        if (ALL.isEmpty()) return;
        ALL.removeIf(s -> now - s.since > s.life());
        Brush b = new Brush(pose, out, cam);
        for (Show s : ALL) {
            Glimpse g = s.g;
            float t = (now - s.since) / s.life(), age = now - s.since;
            b.light = light(g);
            pose.pushPose();
            pose.translate(g.x() - cam.pos.x, g.y() - cam.pos.y, g.z() - cam.pos.z);
            switch (g.kind()) {
                case Glimpse.BURST -> burst(b, s, t, age);
                case Glimpse.RING -> ring(b, s, t, age);
                case Glimpse.FLY -> fly(b, s, t, age);
                case Glimpse.FAN -> fan(b, s, t);
                case Glimpse.CHAIN -> chain(b, s, t);
                default -> play(b, s, t, age);
            }
            pose.popPose();
        }
    }

    /** Svetlo miesta, no vždy aspoň také, aby bol výjav v noci čitateľný. */
    private static int light(Glimpse g) {
        var level = Minecraft.getInstance().level;
        int at = level == null ? LightCoordsUtil.FULL_BRIGHT : LevelRenderer.getLightCoords(level, BlockPos.containing(g.x(), g.y() + 0.5, g.z()));
        return LightCoordsUtil.pack(Math.max(11, LightCoordsUtil.block(at)), LightCoordsUtil.sky(at));
    }

    /** Vyskočí a na konci sa zmenší do nuly; priesvitné modely nie sú. */
    private static float pop(float t, float in, float out) {
        float a = Math.min(1, t / in), back = 1 + 2.7F * (a - 1) * (a - 1) * (a - 1) + 1.7F * (a - 1) * (a - 1);
        return Math.max(0.001F, back * (1 - Morphs.smooth(out, 1, t)));
    }

    private static float own(int i, float seed) { return Mth.frac(i * 0.618F + seed * 0.37F); }

    // ------------------------------------------------------------------ pohyb v priestore

    private static void burst(Brush b, Show s, float t, float age) {
        Glimpse g = s.g;
        int n = g.count();
        for (int i = 0; i < n; i++) {
            float own = own(i, s.since), angle = Mth.TWO_PI * i / n + own * 0.9F + s.since;
            b.pose.pushPose();
            if (s.what.way == Act.Way.FALLS) {
                // Vyletí, spadne na zem a zostane ležať.
                float land = 0.45F + 0.25F * own, k = Math.min(1, t / land), far = g.dx() * 0.5F + k * (1 + own * 1.5F), y = Math.max(-g.dy(), (2.4F + own) * k - (2.4F + own + g.dy()) * k * k);
                b.pose.translate(Mth.cos(angle) * far, y, Mth.sin(angle) * far);
                b.pose.mulPose(Axis.YP.rotation(own * 6 - angle));
                b.pose.mulPose(Axis.XP.rotation(k * (6 + own * 5)));
                b.pose.mulPose(Axis.ZP.rotation(own * 2));
                b.scale(s.what.size * (0.7F + 0.5F * own) * pop(t, 0.1F, 0.82F));
            } else {
                boolean flies = s.what.way == Act.Way.FLIES;
                float e = 1 - (1 - t) * (1 - t), turn = angle + e * (flies ? 3.2F : 1.2F), far = g.dx() * 0.5F + 0.25F + e * (1.1F + own);
                b.pose.translate(Mth.cos(turn) * far, (own - 0.4F) * 0.7F + e * (flies ? 1.7F + own : 1) + (flies ? Mth.sin(age * 0.5F + i) * 0.1F : -t * t * 1.2F), Mth.sin(turn) * far);
                b.pose.mulPose(Axis.YP.rotation(Mth.PI - turn));
                if (flies) {
                    b.pose.mulPose(Axis.XP.rotation(0.35F));
                    b.pose.mulPose(Axis.ZP.rotation(-0.35F));
                } else {
                    b.pose.mulPose(Axis.ZP.rotation(Mth.sin(age * 0.22F + i * 2) * 0.7F));
                    b.pose.mulPose(Axis.XP.rotation(Mth.cos(age * 0.17F + i) * 0.5F));
                }
                b.scale(s.what.size * (0.7F + 0.5F * own) * pop(t, 0.18F, 0.75F));
            }
            b.draw(s.what, s, t, age + i * 3);
            b.pose.popPose();
        }
    }

    /** Vlna: mory a perá letia do kruhu nad zemou, kamene a ľad po nej vyrastú jeden za druhým. */
    private static void ring(Brush b, Show s, float t, float age) {
        float r = s.g.dx(), e = 1 - (1 - t) * (1 - t);
        boolean stands = s.what.way == Act.Way.STANDS, falls = s.what.way == Act.Way.FALLS;
        int n = Math.clamp(Math.round(r * (stands ? 3 : 2.4F)), 8, 28);
        float size = s.what.size * Math.clamp(0.8F + r * 0.04F, 0.8F, 2);
        for (int i = 0; i < n; i++) {
            float a = Mth.TWO_PI * i / n + (stands ? 0 : e * 0.5F), own = own(i, s.since);
            b.pose.pushPose();
            if (stands) {
                float mine = Mth.clamp((t - 0.22F * i / n) / 0.78F, 0, 1);
                b.pose.translate(Mth.cos(a) * r, 0, Mth.sin(a) * r);
                b.pose.mulPose(Axis.YP.rotation(-a - Mth.HALF_PI));
                b.pose.mulPose(Axis.XP.rotation(s.what == Act.LAD ? 0.35F : 0));
                float up = pop(mine, 0.22F, 0.8F);
                b.pose.scale(size, size * up, size);
            } else {
                float far = 0.5F + (r - 0.5F) * e, y = falls ? Math.max(0.1F, 4 * (1.4F + own) * t * (1 - t)) : 0.35F + Mth.sin(t * Mth.PI) * (0.9F + own * 0.5F);
                b.pose.translate(Mth.cos(a) * far, y, Mth.sin(a) * far);
                b.pose.mulPose(Axis.YP.rotation(-a - Mth.HALF_PI));
                if (falls) b.pose.mulPose(Axis.XP.rotation(t * (7 + own * 4)));
                else if (s.what.way == Act.Way.DRIFTS) b.pose.mulPose(Axis.XP.rotation(-1.1F));
                b.scale(size * pop(t, 0.15F, 0.72F));
            }
            b.draw(s.what, s, t, age + i * 2);
            b.pose.popPose();
        }
    }

    /** Preletí z miesta na miesto; prvá letí najväčšia, dve ju nasledujú. */
    private static void fly(Brush b, Show s, float t, float age) {
        Glimpse g = s.g;
        float flat = Mth.sqrt(g.dx() * g.dx() + g.dz() * g.dz()), yaw = (float) Mth.atan2(-g.dx(), -g.dz()), pitch = (float) Mth.atan2(g.dy(), flat);
        int n = s.what == Act.IHLA ? 1 : 3;
        for (int i = 0; i < n; i++) {
            float k = Mth.clamp(t * 1.3F - i * 0.13F, 0, 1);
            if (k <= 0) continue;
            float side = s.what.way == Act.Way.FALLS ? 0 : Mth.sin(k * 7 + i * 2) * 0.25F * (i + 1) * (1 - k), arc = Mth.sin(k * Mth.PI) * Math.min(1.4F, s.reach() * 0.09F);
            b.pose.pushPose();
            b.pose.translate(g.dx() * k + Mth.cos(yaw) * side, g.dy() * k + arc, g.dz() * k - Mth.sin(yaw) * side);
            b.pose.mulPose(Axis.YP.rotation(yaw));
            b.pose.mulPose(Axis.XP.rotation(pitch));
            if (s.what.way == Act.Way.FALLS) b.pose.mulPose(Axis.XP.rotation(age * 0.7F));
            // Brko letí hrotom dopredu a krúti sa.
            else if (s.what.way == Act.Way.DRIFTS) {
                b.pose.mulPose(Axis.XP.rotation(-Mth.HALF_PI));
                b.pose.mulPose(Axis.YP.rotation(age * 0.6F + i));
            } else b.pose.mulPose(Axis.ZP.rotation(Mth.sin(k * 7 + i) * 0.5F));
            b.scale(s.what.size * (1.25F - i * 0.3F) * Math.min(1, k * 6) * (1 - Morphs.smooth(0.9F, 1, k)) + 0.001F);
            b.draw(s.what, s, t, age + i * 4);
            b.pose.popPose();
        }
    }

    /** Rozvinutý páví chvost: bez smeru vystrelia perá do kruhu, inak letí celý vejár pred ním a rastie. */
    private static void fan(Brush b, Show s, float t) {
        Glimpse g = s.g;
        int n = g.count();
        boolean round = s.reach() < 0.01F;
        float k = round ? 1 - (1 - t) * (1 - t) : t;
        if (!round) {
            float flat = Mth.sqrt(g.dx() * g.dx() + g.dz() * g.dz());
            b.pose.translate(g.dx() * (1.2F + k * 14), g.dy() * (1.2F + k * 14), g.dz() * (1.2F + k * 14));
            b.pose.mulPose(Axis.YP.rotation((float) Mth.atan2(-g.dx(), -g.dz())));
            b.pose.mulPose(Axis.XP.rotation((float) Mth.atan2(g.dy(), flat) - 0.12F));
        }
        for (int i = 0; i < n; i++) {
            b.pose.pushPose();
            if (round) {
                float a = Mth.TWO_PI * i / n;
                b.pose.translate(Mth.cos(a) * (0.6F + k * 9), i % 2 * 0.25F, Mth.sin(a) * (0.6F + k * 9));
                b.pose.mulPose(Axis.YP.rotation(-a - Mth.HALF_PI));
                b.pose.mulPose(Axis.XP.rotation(-Mth.HALF_PI));
                b.pose.mulPose(Axis.YP.rotation(t * 8 + i));
                b.scale(1.1F * pop(t, 0.12F, 0.7F));
            } else {
                float open = Morphs.smooth(0, 0.16F, t);
                b.pose.mulPose(Axis.ZP.rotation(-(i / (n - 1F) - 0.5F) * 2.9F * open));
                b.pose.translate(0, 0.2F, Math.abs(i - n / 2) * 0.03F);
                b.scale((0.8F + k * 1.7F) * pop(t, 0.1F, 0.82F));
            }
            b.draw(s.what, s, t, i);
            b.pose.popPose();
        }
    }

    /** Reťaz sa vyvinie článok po článku, napne sa a spadne; niť je jeden prehnutý pás. */
    private static void chain(Brush b, Show s, float t) {
        Glimpse g = s.g;
        boolean links = s.what == Act.RETAZ;
        float reach = Math.max(0.1F, s.reach()), step = links ? 0.5F : Math.max(0.4F, reach / 14);
        int n = Math.min(60, Mth.ceil(reach / step));
        float shown = Morphs.smooth(0, 0.3F, t) * n, slack = Math.min(1.2F, reach * 0.1F) * (1 - Morphs.smooth(0.3F, 0.45F, t)), fall = Morphs.smooth(0.75F, 1, t);
        for (int i = 0; i < n && i < shown; i++) {
            float k = i / (float) n, next = (i + 1F) / n;
            float ya = g.dy() * k - Mth.sin(k * Mth.PI) * slack, yc = g.dy() * next - Mth.sin(next * Mth.PI) * slack, x = g.dx() / n, z = g.dz() / n, flat = Mth.sqrt(x * x + z * z);
            b.pose.pushPose();
            b.pose.translate(g.dx() * k, ya - fall * fall * 1.6F, g.dz() * k);
            b.pose.mulPose(Axis.YP.rotation((float) Mth.atan2(x, z)));
            b.pose.mulPose(Axis.XP.rotation((float) -Mth.atan2(yc - ya, flat)));
            if (links) b.pose.mulPose(Axis.ZP.rotation(i % 2 * Mth.HALF_PI));
            else if (s.what == Act.SLUZ) b.pose.mulPose(Axis.ZP.rotation(i * 1.9F + g.dy()));
            float thick = s.what.size * (1 - fall) + 0.001F, along = links ? thick : Mth.sqrt(flat * flat + (yc - ya) * (yc - ya)) * 1.02F;
            b.pose.scale(thick, thick, along);
            b.draw(s.what, s, t, i);
            b.pose.popPose();
        }
    }

    /** Výjav na mieste; každý má vlastný dej. dx = natočenie (stupne), dy = mierka navyše, dz = náklon (stupne). */
    private static void play(Brush b, Show s, float t, float age) {
        Glimpse g = s.g;
        float size = s.what.size * Math.max(0.1F, g.dy());
        b.pose.mulPose(Axis.YP.rotationDegrees(180 - g.dx()));
        switch (s.what) {
            case SEK, SEK_OCEL -> {
                b.pose.mulPose(Axis.ZP.rotationDegrees(g.dz()));
                b.pose.mulPose(Axis.YP.rotation(1.3F - 2.6F * Morphs.smooth(0, 0.7F, t)));
                b.pose.translate(0, 0, -0.5F * size - t * 0.4F);
                size *= pop(t, 0.2F, 0.6F);
            }
            case MEC -> {
                b.pose.translate(0, 7 * (1 - Math.min(1, t / 0.18F)) - 0.2F, 0);
                if (t > 0.18F) b.pose.mulPose(Axis.ZP.rotation(Mth.sin(age * 1.8F) * 0.14F * Math.max(0, 1 - (t - 0.18F) * 4)));
                size *= pop(t, 0.06F, 0.86F);
            }
            case KOTVA -> {
                float down = Math.min(1, t / 0.25F);
                b.pose.translate(0, 8 * (1 - down * down), 0);
                b.pose.mulPose(Axis.ZP.rotation(t < 0.25F ? 0 : 0.35F * Morphs.smooth(0.25F, 0.4F, t)));
                size *= pop(t, 0.06F, 0.86F);
            }
            case KRIZ -> {
                b.pose.translate(0, 3.6F + 3 * (1 - Morphs.smooth(0, 0.25F, t)) + 3 * Morphs.smooth(0.8F, 1, t), 0);
                b.pose.mulPose(Axis.ZP.rotation(Mth.sin(age * 0.35F) * 0.3F));
                b.pose.mulPose(Axis.XP.rotation(Mth.cos(age * 0.28F) * 0.25F));
                size *= pop(t, 0.12F, 0.88F);
            }
            case SVATOZIARA -> {
                b.pose.translate(0, 1.6F * (1 - Morphs.smooth(0, 0.4F, t)) + Mth.sin(age * 0.2F) * 0.05F, 0);
                size *= pop(t, 0.2F, 0.8F);
            }
            case LAD, STIT -> {
                b.pose.scale(1, pop(t, 0.18F, 0.8F), 1);
            }
            case HODINY -> {
                b.pose.translate(0, 1.5F * Morphs.smooth(0, 0.3F, t), 0);
                size *= pop(t, 0.2F, 0.85F);
            }
            case FLASA -> {
                b.pose.translate(0, 0.6F * Morphs.smooth(0, 0.3F, t), 0);
                b.pose.mulPose(Axis.ZP.rotation(2.3F * Morphs.smooth(0.25F, 0.5F, t) + Mth.sin(age) * 0.05F));
                size *= pop(t, 0.15F, 0.85F);
            }
            case PASCA, MRAK -> size *= pop(t, 0.15F, 0.85F);
            default -> {
                b.pose.translate(0, Mth.sin(age * 0.2F) * 0.08F + t * 0.4F, 0);
                b.pose.mulPose(Axis.YP.rotation(Mth.sin(age * 0.16F) * 0.6F));
                size *= pop(t, 0.18F, 0.8F) * (s.what == Act.SRDCE ? 1 + 0.12F * Math.max(0, Mth.sin(age * 0.9F)) : 1);
            }
        }
        b.scale(size);
        b.draw(s.what, s, t, age);
    }

    // ------------------------------------------------------------------ pohyb častí modelu

    private static void bones(Act what, float t, float age, BoneSnapshots bones) {
        switch (what) {
            case MORA, MORA_BIELA -> {
                float beat = 0.35F + 0.85F * Mth.sin(age * 1.1F);
                bones.ifPresent("kr_r", x -> x.setRotZ(beat));
                bones.ifPresent("kr_l", x -> x.setRotZ(-beat));
            }
            case LIST -> bones.ifPresent("chlopna", x -> x.setRotX(-1.2F + 0.5F * Mth.sin(age * 0.5F)));
            case PRSTEN -> bones.ifPresent("druhy", x -> x.setTranslateX(-14 * (1 - Morphs.smooth(0.1F, 0.4F, t))));
            case PASCA -> {
                float shut = 1.35F * Morphs.smooth(0.3F, 0.36F, t);
                bones.ifPresent("cel_r", x -> x.setRotZ(shut));
                bones.ifPresent("cel_l", x -> x.setRotZ(-shut));
            }
            case MRAK -> {
                // Blesk udrie trikrát.
                float hit = Mth.frac(t * 3.4F);
                float down = t < 0.15F || hit > 0.5F ? 0.001F : Math.min(1, hit * 8);
                bones.ifPresent("blesk", x -> x.setScaleY(down).setScaleX(down < 0.01F ? 0.001F : 1));
            }
            case SVATOZIARA -> bones.ifPresent("luce", x -> x.setRotY(age * 0.05F));
            case HODINY -> {
                // Ručičky idú dozadu, čoraz rýchlejšie.
                bones.ifPresent("velka", x -> x.setRotZ(t * t * 26));
                bones.ifPresent("mala", x -> x.setRotZ(t * t * 2.2F));
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------------ kreslenie cez GeckoLib

    private static final class Body implements GeoAnimatable {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

        @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) { }
        @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    }

    private static final class State implements GeoRenderState {
        private final Map<DataTicket<?>, Object> data = new HashMap<>();
        private final String model;

        State(String model) { this.model = model; }

        @Override public Map<DataTicket<?>, Object> getDataMap() { return data; }
        @Override public <D> void addGeckolibData(DataTicket<D> ticket, D value) { data.put(ticket, value); }
        @Override public boolean hasGeckolibData(DataTicket<?> ticket) { return data.containsKey(ticket); }
    }

    private static final class Shape extends GeoModel<Body> {
        private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

        @Override public Identifier getModelResource(GeoRenderState s) { return id("entity/vyjav/" + ((State) s).model); }
        @Override public Identifier getAnimationResource(Body b) { return id("entity/amok/pierko"); }
        @Override public Identifier getTextureResource(GeoRenderState s) { return id("textures/entity/vyjav/" + ((State) s).model + ".png"); }
    }

    private static final class Stage extends GeoObjectRenderer<Body, Void, State> {
        String model = "";

        Stage() {
            super(new Shape());
            withRenderLayer(AutoGlowingGeoLayer::new);
        }

        @Override public State createRenderState(Body b, @Nullable Void nothing) { return new State(model); }

        /** Predmety tu nestoja v strede bloku, ale presne tam, kam ich posunul dej. */
        @Override public void adjustRenderPose(RenderPassInfo<State> pass) { }
    }

    private static final class Brush {
        final PoseStack pose;
        private final SubmitNodeCollector out;
        private final CameraRenderState cam;
        int light;

        Brush(PoseStack pose, SubmitNodeCollector out, CameraRenderState cam) {
            this.pose = pose;
            this.out = out;
            this.cam = cam;
        }

        void scale(float k) { pose.scale(k, k, k); }

        void draw(Act what, Show s, float t, float age) {
            if (stage == null) stage = new Stage();
            stage.model = what.model();
            stage.performRenderPass(BODIES.computeIfAbsent(what, w -> new Body()), null, pose, out, cam, light, 0, (pass, bones) -> bones(what, t, age, bones));
        }
    }
}
