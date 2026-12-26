package sk.realms.elite.reign.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.motion.Motions;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.client.Looks;
import sk.realms.elite.phantom.client.Masks;
import sk.realms.elite.reign.PlumeNetwork;
import sk.realms.elite.reign.Shape;
import sk.realms.elite.reign.client.Flesh.Box;

/**
 * Morfing Argosa. Po tele sa od nôh rozleje tmavá koža s fialovou hranou, kvádre starého tela sa pretiahnu na miesta kvádrov nového
 * a koža sa z neho stiahne. Tvary sa berú každú snímku zo živých, animovaných tiel ({@link Flesh}), takže sa bytosť počas premeny
 * ďalej hýbe. Tak isto sa mení do kostýmu a späť a tak vzniká aj telo premeneného človeka.
 */
public final class Morphs extends AvatarRenderStateModifier {
    /** Koža stúpa, telo sa mení, koža sa sťahuje (tiky). Server mení podobu v 17. tiku, keď pôvodné telo nevidno (EliteService). */
    private static final float COVER = 9, TURN = 9, BARE = 25, LENGTH = 34;
    private static final int MOTHS = 18;
    private static final Identifier SKIN = id("textures/svetlo/tma.png"), RIM = id("textures/svetlo/obrys.png"), RED_SKIN = id("textures/svetlo/tma_cervena.png"), RED_RIM = id("textures/svetlo/obrys_cervena.png"), RED_MOTH = id("textures/svetlo/mora_cervena.png"), MOTH = id("textures/svetlo/mora.png"), PLAIN = id("textures/svetlo/koza.png"), LINE = id("textures/gate/white.png");
    private static final ContextKey<Turn> TURNING = new ContextKey<>(id("turning"));
    private static final ContextKey<LivingEntityRenderState> SHAPE = new ContextKey<>(id("shape"));
    private static final Map<UUID, Form> WORN = new HashMap<>();
    private static final Map<Integer, Turn> TURNS = new HashMap<>();
    /** Zánik: kým koža telo zakryje, a kým sa celé rozpadne (tiky). */
    private static final float WRAP = 6, CRUMBLE = 24;
    private static final List<Gone> GONE = new ArrayList<>();
    /** Kto sa má z hmoty zložiť späť, len čo ho server pošle: číslo tela, kto ho púšťa a odkedy sa čaká. */
    private static final Map<Integer, float[]> COMING = new HashMap<>();
    private static final ContextKey<Boolean> HIDDEN = new ContextKey<>(id("hidden"));
    /** Hmota Red Moona je červená. */
    private static boolean red;
    private static boolean drawing;
    /** Farba kože člena, ktorého premena sa práve kreslí; 0 = Argosova. */
    private static int dye;
    private static @Nullable CameraType camera;
    private static float back;

    private record Form(LivingEntity body, String name) {
    }

    /** Telo, ktoré práve zaniká; vo svete už nie je. {@code to} = kto si jeho hmotu berie. */
    private record Gone(LivingEntity body, Vec3 at, int to, float since, Flesh.Memory memory, boolean red, boolean back) {
    }

    /** Jedna premena: podoby sú buď bytosti, alebo číslo podoby hráča (client/Looks), −1 = obyčajný hráč. */
    static final class Turn {
        private final float start;
        private final @Nullable LivingEntity from, to;
        private final int looks, lookTo;
        private int dye;
        private int @Nullable [][] pairs;
        private int a, b;
        private final Flesh.Memory old = new Flesh.Memory(), fresh = new Flesh.Memory();

        private Turn(float start, @Nullable LivingEntity from, @Nullable LivingEntity to, int looks, int lookTo) {
            this.start = start;
            this.from = from;
            this.to = to;
            this.looks = looks;
            this.lookTo = lookTo;
        }

        private float age() { return Visions.now() - start; }
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    static void clear() {
        GONE.clear();
        COMING.clear();
        WORN.clear();
        TURNS.clear();
        camera = null;
    }

    /** Telo, ktoré sa dá zachytiť do kvádrov. Mora, motýľ a drak sa kreslia inak než ostatné živé bytosti a morfing nimi hru zhodí. */
    public static boolean fleshy(@Nullable LivingEntity e) {
        return e != null && Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(e).createRenderState(e, 1) instanceof LivingEntityRenderState;
    }

    static boolean shaped(UUID who) { return WORN.containsKey(who); }

    static @Nullable LivingEntity shape(UUID who) { return WORN.get(who) instanceof Form f ? f.body : null; }

    /** Argos sa zmenil na iného tvora alebo zase na seba. */
    static void accept(PlumeNetwork.Morph m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        LivingEntity body = m.kind().isEmpty() ? null : Shape.model(mc.level, m.kind(), m.data()), old = shape(m.who());
        if (!fleshy(body)) body = null;
        if (body == null) WORN.remove(m.who());
        else WORN.put(m.who(), new Form(body, m.name()));
        Player p = mc.level.getPlayerByUUID(m.who());
        if (p == null) return;
        p.refreshDimensions();
        if (!m.moves() || body == null && old == null) return;
        int look = Looks.of(m.who());
        TURNS.put(p.getId(), new Turn(Visions.now(), old, body, look, look));
        Motions.play(p, id("argos_premena"));
    }

    /** Premena do magickej podoby a späť; pri premenenom človekovi sa odkryje jeho nové telo. */
    public static void change(int entity) {
        Minecraft mc = Minecraft.getInstance();
        Entity e = mc.level == null ? null : mc.level.getEntity(entity);
        if (e instanceof Player p) {
            int look = Looks.of(p.getUUID());
            TURNS.put(entity, new Turn(Visions.now(), null, null, look, look >= 0 ? -1 : 0));
            Motions.play(p, id("argos_premena"));
            watch(p);
        } else if (e != null) TURNS.putIfAbsent(entity, new Turn(Visions.now() - TURN, null, null, -1, -1));
    }

    /** Premena iného člena Elity medzi podobami {@code from} a {@code to} (−1 = civil): koža má jeho farbu a pohyb je jeho. */
    public static void member(Player p, int from, int to, int color, Identifier move) {
        Turn t = new Turn(Visions.now(), null, null, from, to);
        t.dye = 0xFF000000 | color;
        TURNS.put(p.getId(), t);
        Motions.play(p, move);
        watch(p);
    }

    /** Svoju premenu má vidieť aj ten, kto sa mení: kamera sa naňho na chvíľu otočí. */
    private static void watch(Player p) {
        Minecraft mc = Minecraft.getInstance();
        if (p != mc.player || !mc.options.getCameraType().isFirstPerson() || mc.screen != null) return;
        camera = mc.options.getCameraType();
        back = Visions.now() + LENGTH + 4;
        mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
    }

    /** Z človeka alebo tvora {@code was} vyrastie akuma {@code entity}; staré telo si klient podrží, aj keď ho server už odstránil. */
    static void host(int entity, int was) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(was) instanceof LivingEntity body && fleshy(body)) TURNS.put(entity, new Turn(Visions.now(), body, null, -1, -1));
    }

    /** Telo zostane rovnaké, len pod kožou narastie alebo sa zmenší. */
    static void grow(int entity) {
        if (Minecraft.getInstance().level == null || !(Minecraft.getInstance().level.getEntity(entity) instanceof Player p)) return;
        int look = Looks.of(p.getUUID());
        TURNS.put(entity, new Turn(Visions.now(), null, null, look, look));
    }

    /** Bytosť zanikne: hmota jej telo zakryje a po kúskoch odletí k tomu, kto si ju vzal, alebo sa rozletí. */
    static void vanish(int entity, int to) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(entity) instanceof LivingEntity body) || body == mc.player || !fleshy(body)) return;
        if (GONE.size() >= 24) GONE.removeFirst();
        GONE.add(new Gone(body, body.position(), to, Visions.now(), new Flesh.Memory(), moon(to), false));
    }

    private static boolean moon(int entity) {
        var level = Minecraft.getInstance().level;
        return level != null && (level.dimension() == sk.realms.elite.reign.Abyss.MOON || level.getEntity(entity) instanceof sk.realms.elite.reign.AmokEntity a && a.model().endsWith("/red_moon"));
    }

    /** Koho Red Moon alebo Devourer pustí, ten sa z tej istej hmoty zloží naspäť. */
    static void back(int entity, int from) { COMING.put(entity, new float[] {from, Visions.now()}); }

    private static void arrive() {
        var level = Minecraft.getInstance().level;
        COMING.entrySet().removeIf(c -> {
            if (Visions.now() - c.getValue()[1] > 20 || level == null) return true;
            if (!(level.getEntity(c.getKey()) instanceof LivingEntity body)) return false;
            if (GONE.size() < 24 && fleshy(body)) GONE.add(new Gone(body, body.position(), (int) c.getValue()[0], Visions.now(), new Flesh.Memory(), moon((int) c.getValue()[0]), true));
            return true;
        });
    }

    /** Skutočné telo nevidno, kým ho skladá hmota. */
    public static <E extends Entity> void hide(E e, net.minecraft.client.renderer.entity.state.EntityRenderState s) {
        if (drawing || GONE.isEmpty() && COMING.isEmpty()) return;
        if (COMING.containsKey(e.getId()) || GONE.stream().anyMatch(g -> g.back && g.body == e)) s.setRenderData(HIDDEN, true);
    }

    static void hidden(net.neoforged.neoforge.client.event.RenderLivingEvent.Pre<?, ?, ?> e) { if (!drawing && e.getRenderState().getRenderData(HIDDEN) != null) e.setCanceled(true); }

    static boolean dying() { return !GONE.isEmpty() || !COMING.isEmpty(); }

    static void vanish(PoseStack pose, SubmitNodeCollector out, CameraRenderState cam) {
        float now = Visions.now();
        arrive();
        GONE.removeIf(g -> !g.back && now - g.since > WRAP + CRUMBLE);
        for (Gone g : GONE) {
            // Návrat je ten istý obraz odzadu.
            float age = g.back ? Math.max(0, WRAP + CRUMBLE - (now - g.since)) : now - g.since;
            red = g.red;
            if (!g.back) {
                g.body.setPos(g.at);
                g.body.setOldPosAndRot();
            }
            boolean was = drawing;
            drawing = true;
            LivingEntityRenderState s = (LivingEntityRenderState) Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(g.body, 1);
            drawing = was;
            Vec3 at = g.back ? g.body.position() : g.at;
            s.nameTag = null;
            s.shadowPieces.clear();
            pose.pushPose();
            pose.translate(at.x - cam.pos.x, at.y - cam.pos.y, at.z - cam.pos.z);
            List<Box> boxes = take(s, g.memory);
            float tall = top(boxes);
            if (age < WRAP) {
                submit(s, pose, out);
                skin(boxes, pose, out, 0.02F, smooth(0, WRAP, age) * (tall + 0.15F), Float.MAX_VALUE, age);
            } else crumble(g, boxes, tall, age - WRAP, pose, out, cam);
            pose.popPose();
        }
        red = false;
        // Kto sa vrátil, dokreslí sa ešte v snímke, v ktorej je jeho skutočné telo skryté, inak by bliklo.
        GONE.removeIf(g -> g.back && now - g.since > WRAP + CRUMBLE);
    }

    /** Telo z pár veľkých kvádrov sa rozpadne na drobné kúsky, inak by odletela celá ruka naraz. */
    private static List<Box> chips(List<Box> boxes) {
        float room = 0;
        for (Box b : boxes) room += 8 * b.half().x * b.half().y * b.half().z;
        // Obrovská bytosť má väčšie kúsky, nie viac kúskov.
        float side = Math.max(0.17F, (float) Math.cbrt(room / 130));
        List<Box> out = new ArrayList<>();
        for (Box b : boxes) {
            int nx = Math.clamp(Math.round(b.half().x * 2 / side), 1, 6), ny = Math.clamp(Math.round(b.half().y * 2 / side), 1, 6), nz = Math.clamp(Math.round(b.half().z * 2 / side), 1, 6);
            Vector3f half = new Vector3f(b.half().x / nx, b.half().y / ny, b.half().z / nz);
            for (int x = 0; x < nx; x++) for (int y = 0; y < ny; y++) for (int z = 0; z < nz; z++) {
                // Vnútro nie je vidieť.
                if (x > 0 && x < nx - 1 && y > 0 && y < ny - 1 && z > 0 && z < nz - 1 || out.size() >= 260) continue;
                Vector3f at = new Vector3f((2 * x + 1 - nx) * half.x, (2 * y + 1 - ny) * half.y, (2 * z + 1 - nz) * half.z);
                out.add(new Box(b.turn().transform(at).add(b.at()), new Vector3f(half), b.turn()));
            }
        }
        return out;
    }

    private static void crumble(Gone g, List<Box> whole, float tall, float age, PoseStack pose, SubmitNodeCollector out, CameraRenderState cam) {
        Entity to = g.to < 0 || Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getEntity(g.to);
        Vec3 goal = to == null ? null : to.getBoundingBox().getCenter().subtract(g.back ? g.body.position() : g.at);
        List<Box> boxes = chips(whole), left = new ArrayList<>();
        List<float[]> wings = new ArrayList<>();
        for (int i = 0; i < boxes.size(); i++) {
            Box b = boxes.get(i);
            // Rozpad ide zhora nadol, každý kúsok má vlastnú chvíľu.
            float seed = i * 0.618F % 1, late = (1 - Mth.clamp(b.at().y / tall, 0, 1)) * 8 + seed * 4, k = Mth.clamp((age - late) / 12, 0, 1);
            if (k >= 1) continue;
            Vector3f at = new Vector3f(b.at());
            float in = k * k, angle = seed * Mth.TWO_PI + k * 3;
            if (goal != null) at.lerp(new Vector3f((float) goal.x, (float) goal.y, (float) goal.z), in).add(Mth.cos(angle) * Mth.sin(k * Mth.PI) * 0.5F, Mth.sin(k * Mth.PI) * 0.4F, Mth.sin(angle) * Mth.sin(k * Mth.PI) * 0.5F);
            else at.add(Mth.cos(angle) * in * 1.3F, in * (0.8F + seed), Mth.sin(angle) * in * 1.3F);
            left.add(new Box(at, new Vector3f(b.half()).mul(1 - smooth(0, 1, k)).max(new Vector3f(0.01F)), new Quaternionf(b.turn()).rotateLocalY(k * 2)));
            // Z niektorých kúskov ostane mora.
            if (i % 11 == 0 && k > 0.3F && wings.size() < 12) wings.add(new float[] {at.x, at.y + 0.1F, at.z, k, i});
        }
        if (!left.isEmpty()) skin(left, pose, out, 0.01F, Float.MAX_VALUE, Float.MAX_VALUE, age);
        if (!wings.isEmpty()) out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(red ? RED_MOTH : MOTH), (p, v) -> {
            for (float[] w : wings) Visions.moth(p, v, cam.orientation, w[0], w[1], w[2], 0.11F, age * 1.3F + w[4], (int) (255 * Math.min(1, (1 - w[3]) * 3)) << 24 | (g.red ? 0xFF7060 : 0xB57BFF));
        });
    }

    /** Premena, ktorou táto bytosť práve prechádza. */
    static @Nullable Turn turn(int entity) { return TURNS.get(entity); }

    static void tick(Minecraft mc) {
        TURNS.values().removeIf(t -> t.age() > LENGTH);
        if (camera == null || Visions.now() < back) return;
        // Keď si hráč medzitým pohľad prepol sám, ostáva jeho.
        if (mc.options.getCameraType() == CameraType.THIRD_PERSON_FRONT) mc.options.setCameraType(camera);
        camera = null;
    }

    // ------------------------------------------------------------------ podoba namiesto hráča

    @Override
    public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
        if (drawing) return;
        Turn t = TURNS.get(avatar.getId());
        if (t != null) state.setRenderData(TURNING, t);
        Form f = WORN.get(avatar.getUUID());
        if (f == null) return;
        LivingEntityRenderState s = extract(f.body, avatar, state);
        boolean self = Minecraft.getInstance().player == avatar;
        s.nameTag = self || f.name.isEmpty() || state.distanceToCameraSq > 64 * 64 ? null : sk.realms.economy.mind.Folk.name(f.name);
        s.nameTagAttachment = state.nameTagAttachment;
        state.setRenderData(SHAPE, s);
    }

    private static LivingEntityRenderState extract(LivingEntity body, @Nullable LivingEntity as, LivingEntityRenderState state) {
        if (as != null) {
            // Telo žije pohybom toho, kto ho nosí.
            body.tickCount = as.tickCount;
            body.setPos(as.position());
            body.xo = body.xOld = as.xo;
            body.yo = body.yOld = as.yo;
            body.zo = body.zOld = as.zo;
            body.setDeltaMovement(as.getDeltaMovement());
            body.setOnGround(as.onGround());
            body.yBodyRot = as.yBodyRot;
            body.yBodyRotO = as.yBodyRotO;
            body.swinging = as.swinging;
            body.attackAnim = as.attackAnim;
            body.oAttackAnim = as.oAttackAnim;
        }
        LivingEntityRenderState s = (LivingEntityRenderState) Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(body, state.partialTick);
        float scale = s.scale;
        Masks.move(state, s);
        s.scale = scale;
        s.nameTag = null;
        s.shadowPieces.clear();
        return s;
    }

    private static void submit(LivingEntityRenderState s, PoseStack pose, SubmitNodeCollector out) {
        boolean was = drawing;
        drawing = true;
        try {
            Minecraft mc = Minecraft.getInstance();
            mc.getEntityRenderDispatcher().getRenderer(s).submit(s, pose, out, mc.gameRenderer.getGameRenderState().levelRenderState.cameraRenderState);
        } finally {
            drawing = was;
        }
    }

    static void draw(RenderPlayerEvent.Pre<?> e) {
        if (drawing) return;
        AvatarRenderState s = e.getRenderState();
        Turn t = s.getRenderData(TURNING);
        LivingEntityRenderState shape = s.getRenderData(SHAPE);
        if (t == null && shape == null) return;
        e.setCanceled(true);
        if (t == null) {
            shape.lightCoords = s.lightCoords;
            submit(shape, e.getPoseStack(), e.getSubmitNodeCollector());
            return;
        }
        play(t, s, e.getPoseStack(), e.getSubmitNodeCollector());
    }

    /** Nakreslí okamih premeny namiesto tela; {@code false} = nič sa nemení, telo sa má nakresliť samo. */
    static boolean play(@Nullable Turn t, LivingEntityRenderState s, PoseStack pose, SubmitNodeCollector out) {
        if (t == null || drawing) return false;
        float age = t.age();
        dye = t.dye;
        LivingEntityRenderState from = state(t, true, s), to = state(t, false, s);
        List<Box> old = age < BARE ? take(from, t.old) : List.of(), fresh = age >= COVER ? take(to, t.fresh) : List.of();
        if (age < COVER) {
            submit(from, pose, out);
            float top = top(old), edge = smooth(0, COVER, age) * (top + 0.15F);
            skin(old, pose, out, 0.02F, edge, Float.MAX_VALUE, age);
        } else if (age < BARE) skin(between(t, old, fresh, (age - COVER) / (BARE - COVER)), pose, out, 0.02F, Float.MAX_VALUE, Float.MAX_VALUE, age);
        else {
            submit(to, pose, out);
            skin(fresh, pose, out, 0.02F, Float.MAX_VALUE, smooth(BARE, LENGTH, age) * (top(fresh) + 0.15F), age);
        }
        if (dye == 0) moths(t, Math.max(s.boundingBoxHeight, 1), age, pose, out);
        dye = 0;
        return true;
    }

    /** Stará alebo nová podoba s pohybom, ktorý má hráč práve teraz. */
    private static LivingEntityRenderState state(Turn t, boolean from, LivingEntityRenderState s) {
        LivingEntity body = from ? t.from : t.to;
        if (body != null) return extract(body, null, s);
        int look = from ? t.looks : t.lookTo;
        if (t.looks == t.lookTo) return s;
        Entity e = Minecraft.getInstance().level == null ? null : !(s instanceof AvatarRenderState a) ? null : Minecraft.getInstance().level.getEntity(a.id);
        if (!(e instanceof Player p) || look == Looks.of(p.getUUID())) return s;
        drawing = true;
        Looks.pretend = look;
        try {
            LivingEntityRenderState x = (LivingEntityRenderState) Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(p, s.partialTick);
            x.nameTag = null;
            x.shadowPieces.clear();
            return x;
        } finally {
            drawing = false;
            Looks.pretend = Looks.HONEST;
        }
    }

    // ------------------------------------------------------------------ koža

    private static List<Box> take(LivingEntityRenderState s, Flesh.Memory memory) {
        Flesh f = new Flesh(memory);
        submit(s, new PoseStack(), f);
        return f.boxes();
    }

    private static float top(List<Box> boxes) {
        float y = 0.5F;
        for (Box b : boxes) y = Math.max(y, b.at().y + Math.max(b.half().y, Math.min(b.half().x, b.half().z)));
        return y;
    }

    static float smooth(float a, float b, float t) {
        t = Mth.clamp((t - a) / (b - a), 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static float overshoot(float t) {
        t = Mth.clamp(t, 0, 1) - 1;
        return 1 + 2.1F * t * t * t + 1.1F * t * t;
    }

    /** Kvádre na ceste: každý ide k tomu, ktorý je v novom tele na podobnom mieste; spodok sa pohne prvý. */
    private static List<Box> between(Turn t, List<Box> from, List<Box> to, float k) {
        if (from.isEmpty()) return to;
        if (to.isEmpty()) return from;
        if (t.pairs == null || t.a != from.size() || t.b != to.size()) {
            t.a = from.size();
            t.b = to.size();
            t.pairs = pair(from, to);
        }
        float tall = Math.max(top(from), top(to));
        List<Box> out = new ArrayList<>();
        for (int[] p : t.pairs) {
            Box a = from.get(p[0]), b = to.get(p[1]);
            float late = Mth.clamp(b.at().y / tall, 0, 1) * 0.28F, u = Mth.clamp((k - late) / 0.72F, 0, 1), e = overshoot(u), mid = Mth.sin(u * Mth.PI);
            Vector3f at = new Vector3f(a.at()).lerp(b.at(), e), half = new Vector3f(a.half()).lerp(b.half(), Mth.clamp(e, 0, 1));
            // V polovici cesty sa hmota zoškrtí a pretiahne do smeru pohybu, preto to nie sú kocky, ktoré sa len posunú.
            Vector3f way = new Vector3f(b.at()).sub(a.at());
            float run = Math.min(0.5F, way.length() * 0.35F) * mid;
            half.mul(1 - mid * 0.24F).max(new Vector3f(0.02F));
            at.y += mid * 0.12F;
            Quaternionf turn = new Quaternionf(a.turn()).slerp(near(a.turn(), b), Mth.clamp(e, 0, 1));
            if (run > 0.02F) {
                Vector3f own = turn.transformInverse(new Vector3f(way).normalize(), new Vector3f());
                half.add(Math.abs(own.x) * run * 0.5F, Math.abs(own.y) * run * 0.5F, Math.abs(own.z) * run * 0.5F);
            }
            out.add(new Box(at, half, turn));
        }
        return out;
    }

    /** Kváder vyzerá po pol otáčke rovnako; vyberie sa to z rovnakých natočení, ku ktorému je najbližšie. */
    private static Quaternionf near(Quaternionf from, Box to) {
        Quaternionf best = to.turn(), q = new Quaternionf();
        float most = Math.abs(from.dot(best));
        for (int i = 0; i < 3; i++) {
            q.set(to.turn()).mul(new Quaternionf(i == 0 ? 1 : 0, i == 1 ? 1 : 0, i == 2 ? 1 : 0, 0));
            float d = Math.abs(from.dot(q));
            if (d > most + 1e-3F) {
                most = d;
                best = new Quaternionf(q);
            }
        }
        return best;
    }

    private static int[][] pair(List<Box> from, List<Box> to) {
        float[][] a = place(from), b = place(to);
        record Cost(float c, int i, int j) {
        }
        List<Cost> all = new ArrayList<>();
        for (int i = 0; i < a.length; i++) for (int j = 0; j < b.length; j++) {
            float x = a[i][0] - b[j][0], y = a[i][1] - b[j][1], z = a[i][2] - b[j][2];
            all.add(new Cost(x * x + y * y + z * z, i, j));
        }
        all.sort((p, q) -> Float.compare(p.c, q.c));
        boolean[] ua = new boolean[a.length], ub = new boolean[b.length];
        List<int[]> out = new ArrayList<>();
        for (Cost c : all) if (!ua[c.i] && !ub[c.j]) {
            ua[c.i] = ub[c.j] = true;
            out.add(new int[] {c.i, c.j});
        }
        // Čo je navyše, vyrastie z najbližšieho kvádra alebo do neho vojde.
        for (Cost c : all) if (!ua[c.i] || !ub[c.j]) {
            ua[c.i] = ub[c.j] = true;
            out.add(new int[] {c.i, c.j});
        }
        return out.toArray(int[][]::new);
    }

    /** Poloha kvádrov v tele od 0 po 1, aby hlava išla k hlave aj pri inak veľkom tvorovi. */
    private static float[][] place(List<Box> boxes) {
        Vector3f min = new Vector3f(Float.MAX_VALUE), max = new Vector3f(-Float.MAX_VALUE);
        for (Box b : boxes) {
            min.min(b.at());
            max.max(b.at());
        }
        float[][] out = new float[boxes.size()][];
        for (int i = 0; i < out.length; i++) {
            Vector3f p = boxes.get(i).at();
            out[i] = new float[] {(p.x - min.x) / Math.max(0.1F, max.x - min.x), (p.y - min.y) / Math.max(0.1F, max.y - min.y), (p.z - min.z) / Math.max(0.1F, max.z - min.z)};
        }
        return out;
    }

    /** Koža na kvádroch medzi výškami {@code above} (dolná hranica) a {@code below}; na hranici svieti. {@code above} MAX = bez dolnej hranice. */
    private static void skin(List<Box> boxes, PoseStack pose, SubmitNodeCollector out, float thick, float below, float above, float age) {
        float low = above == Float.MAX_VALUE ? -Float.MAX_VALUE : above;
        int body = dye == 0 ? -1 : dye, edge = dye == 0 ? -1 : dye;
        out.submitCustomGeometry(pose, RenderTypes.entityCutout(dye == 0 ? red ? RED_SKIN : SKIN : PLAIN), (at, b) -> {
            for (Box x : boxes) emit(x, at, b, LightCoordsUtil.FULL_BRIGHT, thick, low, below, false, body);
        });
        // Obrys: väčšie kvádre, z ktorých vidno len odvrátené steny. Drobné diely ho majú tenší, inak by postava napuchla.
        out.submitCustomGeometry(pose, RenderTypes.entityCutoutCull(dye == 0 ? red ? RED_RIM : RIM : LINE), (at, b) -> {
            for (Box x : boxes) emit(x, at, b, LightCoordsUtil.FULL_BRIGHT, thick + Math.min(0.02F, 0.008F + 0.08F * Math.min(x.half().x, Math.min(x.half().y, x.half().z))), low, below, true, edge);
        });
        if (below == Float.MAX_VALUE && low == -Float.MAX_VALUE) return;
        float line = below != Float.MAX_VALUE ? below : low;
        out.submitCustomGeometry(pose, RenderTypes.entityCutout(dye == 0 ? red ? RED_RIM : RIM : LINE), (at, b) -> {
            for (Box x : boxes) emit(x, at, b, LightCoordsUtil.FULL_BRIGHT, thick + 0.012F, line - 0.035F, line + 0.035F, false, edge);
        });
    }

    private static final int[][] SIDES = {{0, 4, 6, 2}, {1, 3, 7, 5}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 2, 3, 1}, {4, 5, 7, 6}};

    /** Hranica nie je rovná čiara: dýcha a po obvode sa vlní. */
    private static float wave(Vector3f p) { return Mth.sin(p.x * 11 + Visions.now() * 0.5F) * 0.03F + Mth.cos(p.z * 13 - Visions.now() * 0.4F) * 0.03F; }

    private static void emit(Box box, PoseStack.Pose at, VertexConsumer out, int light, float thick, float low, float high, boolean inside, int color) {
        Vector3f h = new Vector3f(box.half()).add(thick, thick, thick), n = new Vector3f();
        Vector3f[] c = new Vector3f[8];
        // Žily pomaly stúpajú.
        float flow = Visions.now() * 0.03F % 1;
        for (int i = 0; i < 8; i++) c[i] = box.turn().transform(new Vector3f((i & 1) == 0 ? -h.x : h.x, (i & 2) == 0 ? -h.y : h.y, (i & 4) == 0 ? -h.z : h.z)).add(box.at());
        for (int f = 0; f < 6; f++) {
            float[][] face = new float[4][];
            float side = f % 2 == 0 ? -1 : 1;
            box.turn().transform(n.set(f < 2 ? side : 0, f == 2 || f == 3 ? side : 0, f > 3 ? side : 0));
            // Vzor drží na mieste tela, nie na kvádri, preto medzi dielmi nevidno švy.
            float ax = Math.abs(n.x), ay = Math.abs(n.y), az = Math.abs(n.z);
            for (int k = 0; k < 4; k++) {
                Vector3f p = c[SIDES[f][k]];
                face[k] = new float[] {p.x, p.y, p.z, ax > ay && ax > az ? p.z : p.x, (ay >= ax && ay >= az ? p.z : -p.y) + flow, p.y - wave(p)};
            }
            if (low > -1e6F) face = cut(face, low, true);
            if (high < 1e6F) face = cut(face, high, false);
            if (face.length < 3) continue;
            for (int k = 1; k + 1 < face.length; k += 2) {
                float[] last = face[Math.min(k + 2, face.length - 1)];
                float[][] quad = {face[0], face[k], face[k + 1], last};
                for (int q = 0; q < 4; q++) {
                    float[] p = quad[inside ? 3 - q : q];
                    out.addVertex(at, p[0], p[1], p[2]).setColor(color).setUv(p[3], p[4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(at, n.x, n.y, n.z);
                }
            }
        }
    }

    /** Odreže z mnohouholníka, čo je pod ({@code up}) alebo nad danou výškou. */
    private static float[][] cut(float[][] face, float y, boolean up) {
        List<float[]> out = new ArrayList<>(6);
        for (int i = 0; i < face.length; i++) {
            float[] p = face[i], q = face[(i + 1) % face.length];
            boolean in = up ? p[5] >= y : p[5] <= y, next = up ? q[5] >= y : q[5] <= y;
            if (in) out.add(p);
            if (in == next) continue;
            float k = (y - p[5]) / (q[5] - p[5]);
            float[] m = new float[6];
            for (int j = 0; j < 6; j++) m[j] = p[j] + (q[j] - p[j]) * k;
            out.add(m);
        }
        return out.toArray(float[][]::new);
    }

    /** Z hrany kože sa odtrhne niekoľko môr a rozletí sa. */
    private static void moths(Turn t, float tall, float age, PoseStack pose, SubmitNodeCollector out) {
        CameraRenderState cam = Minecraft.getInstance().gameRenderer.getGameRenderState().levelRenderState.cameraRenderState;
        RenderType type = RenderTypes.entityTranslucentEmissive(MOTH);
        out.submitCustomGeometry(pose, type, (at, b) -> {
            for (int i = 0; i < MOTHS; i++) {
                float seed = i * 0.6180F % 1, k = (age - 3 - seed * 13) / 17;
                if (k <= 0 || k >= 1) continue;
                float angle = i * 2.4F + k * 3.2F, r = 0.35F + k * (0.9F + seed * 0.7F), y = tall * (0.1F + 0.9F * (i * 0.37F % 1)) + k * 0.8F;
                Visions.moth(at, b, cam.orientation, Mth.cos(angle) * r, y, Mth.sin(angle) * r, 0.09F + 0.05F * seed, age * 1.3F + i, (int) (255 * Math.min(1, (1 - k) * 3)) << 24 | (i % 3 == 0 ? 0xD9B0FF : 0x9A52FF));
            }
        });
    }
}
