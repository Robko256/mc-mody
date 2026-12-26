package sk.realms.elite.arts.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.arts.ArtsNetwork.Fx;
import sk.realms.elite.arts.ArtsNetwork.Show;
import sk.realms.elite.arts.client.Solids.Head;
import sk.realms.elite.arts.client.Solids.Piece;
import sk.realms.elite.trial.Seat;

/**
 * Obrazy mocí šiestich členov. Nič z toho nie sú častice: telo cieľa sa naozaj rozreže, rozoberie alebo zloží ({@link Solids})
 * a veci okolo neho sú z kvádrov ({@link Boxes}). O tom, čo moc spravila, rozhodol server; tu je len pohyb.
 */
final class Scenes {
    static final int TEAL = 0x5CE0D8, COPPER = 0xC98A5E, GOLD = 0xE0AA3E, IRON = 0x2A2A31, PALE = 0xE9E6F0, INK = 0x17141D, BONE = 0xD9CDB8, JOINT = 0x9A8C80, BLUE = 0x4F86FF, SNOW = 0xEEF2FC, FIRE = 0xFF8A3A;
    /** Naraz ich môže bežať len toľko; najstaršie ustúpia. */
    private static final int MOST = 90;
    static final ContextKey<Integer> WHO = new ContextKey<>(net.minecraft.resources.Identifier.fromNamespaceAndPath(sk.realms.elite.RealmsElite.MODID, "arts_who"));

    private static final class Scene {
        final Fx f;
        final Show show;
        final float since;
        /** Telo v chvíli, keď sa obraz začal; ďalej sa hýbu len jeho kusy. */
        @Nullable Solids body;
        List<List<Piece>> parts = List.of();
        final List<Vec3> path = new ArrayList<>();
        final List<Block> blocks = new ArrayList<>();
        float tall = 1.8F, wide = 0.6F;

        Scene(Fx f, float since) {
            this.f = f;
            this.show = Show.values()[f.show()];
            this.since = since;
        }

        float age() { return now() - since; }
    }

    private record Block(BlockPos at, BlockState state, float far) {
    }

    private static final List<Scene> ALL = new ArrayList<>();
    private static int ticks;

    private Scenes() {
    }

    static float now() { return ticks + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false); }

    static void clear() { ALL.clear(); }

    private static @Nullable Entity entity(int id) { return id == 0 || Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getEntity(id); }

    static float smooth(float a, float b, float t) {
        t = Mth.clamp((t - a) / (b - a), 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static float out(float t) { return 1 - (1 - t) * (1 - t) * (1 - t); }

    private static float seed(int i) { return i * 0.618034F % 1; }

    private static int alpha(int color, float a) { return (int) (255 * Mth.clamp(a, 0, 1)) << 24 | color & 0xFFFFFF; }

    // ------------------------------------------------------------------ začiatok

    static void accept(Fx f) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || f.show() < 0 || f.show() >= Show.values().length) return;
        Scene s = new Scene(f, now());
        LivingEntity e = entity(f.on()) instanceof LivingEntity l && sk.realms.elite.reign.client.Morphs.fleshy(l) ? l : null;
        if (e != null) {
            s.tall = e.getBbHeight();
            s.wide = e.getBbWidth();
        }
        switch (s.show) {
            case DIE -> {
                if (!die(s, e)) return;
            }
            case SLASH -> {
                if (e != null) {
                    float a = f.arg() * Mth.DEG_TO_RAD;
                    Vec3 r = new Vec3(-f.to().z, 0, f.to().x).normalize();
                    Vector3f n = new Vector3f((float) (-r.x * Mth.sin(a)), Mth.cos(a), (float) (-r.z * Mth.sin(a))).normalize();
                    s.parts = Solids.cut(Solids.of(e, 1).pieces, n, s.tall * 0.55F * n.y, 0xFF3C74FF);
                }
            }
            case FOLD, UNFOLD -> {
                if (e == null) return;
                ALL.removeIf(x -> x.show == Show.FOLD && x.f.on() == f.on());
                s.parts = slabs(Solids.of(e, 1).pieces, s.tall, 6, 0xFF3C74FF);
            }
            case MIND -> {
                if (e == null) return;
                Solids b = Solids.of(e, 1);
                List<Piece> skull = new ArrayList<>(), rest = new ArrayList<>();
                for (Piece p : b.pieces) (inHead(b.head, p, s.tall) ? skull : rest).add(p);
                s.body = b;
                s.parts = List.of(rest, Solids.chips(skull, Math.max(0.12F, s.wide * 0.22F), 260));
            }
            case MIRROR -> {
                if (e == null) return;
                s.body = Solids.of(e, 1);
            }
            case TRAIL -> {
                if (e == null) return;
                s.parts = slabs(Solids.of(e, 1).pieces, s.tall, 7, 0xFF3C74FF);
            }
            case ROAR -> ring(s, level, f.at(), 12, 0.3F);
            case SINK -> {
                ring(s, level, f.at(), 1.6F, 0);
                ring(s, level, f.to(), 1.6F, 100);
            }
            case HAMMER -> ring(s, level, f.at(), 3.2F, 0);
            case COLOSSUS -> ring(s, level, f.at().add(f.to().scale(4.2)), 4, 0);
            case HANDS -> ring(s, level, f.at(), 1.2F, 0);
            case WAVE -> ring(s, level, f.at(), Math.min(9, f.arg()), 0);
            default -> { }
        }
        // Jedno telo nemôže mať naraz dve masky ani dve dvojice vlákien.
        if (s.show == Show.MASKED || s.show == Show.THREADS || s.show == Show.KNEEL || s.show == Show.WARD || s.show == Show.MIND) ALL.removeIf(x -> x.show == s.show && x.f.on() == f.on());
        if (ALL.size() >= MOST) ALL.removeFirst();
        ALL.add(s);
    }

    /** Smrť pod rukou člena. Kto už zmizol v zrkadle alebo v zloženej kocke, nemá čo rozpadať. */
    private static boolean die(Scene s, @Nullable LivingEntity e) {
        if (e == null || e instanceof Player) return false;
        e.deathTime = 0;
        e.hurtTime = 0;
        boolean swallowed = ALL.stream().anyMatch(x -> x.f.on() == s.f.on() && (x.show == Show.MIRROR || x.show == Show.FOLD));
        ALL.removeIf(x -> x.f.on() == s.f.on() && (x.show == Show.MASKED || x.show == Show.THREADS || x.show == Show.KNEEL || x.show == Show.LIFT));
        if (!swallowed) {
            List<Piece> all = Solids.of(e, 1).pieces;
            Seat seat = Seat.of(s.f.arg());
            s.parts = seat == Seat.DIMENSIONIST ? slabs(all, s.tall, 8, 0xFF3C74FF) : List.of(Solids.chips(all, Math.max(0.14F, s.tall * (seat == Seat.PHANTOM ? 0.13F : 0.1F)), 420));
        }
        // Telo odteraz patrí obrazu; server ho o chvíľu odstráni aj sám.
        ((ClientLevel) e.level()).removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
        return !swallowed;
    }

    private static boolean inHead(@Nullable Head h, Piece p, float tall) {
        if (h == null) return p.mid.y > tall * 0.66F;
        Vector3f d = new Vector3f(p.mid).sub(h.at());
        for (Vector3f a : new Vector3f[]{h.right(), h.up(), h.front()}) if (Math.abs(d.dot(a)) > a.lengthSquared() * 1.35F) return false;
        return true;
    }

    private static List<List<Piece>> slabs(List<Piece> all, float tall, int n, int color) {
        List<List<Piece>> out = new ArrayList<>();
        List<Piece> rest = all;
        for (int i = 1; i < n; i++) {
            var two = Solids.cut(rest, new Vector3f(0, 1, 0), tall * i / n, color);
            out.add(two.get(0));
            rest = two.get(1);
        }
        out.add(rest);
        return out;
    }

    /** Zapamätá si vrchné bloky okolo miesta, aby mohli pri údere nadskočiť. */
    private static void ring(Scene s, ClientLevel level, Vec3 at, float r, float add) {
        BlockPos mid = BlockPos.containing(at.x, at.y - 0.1, at.z);
        int n = Mth.ceil(r);
        for (int x = -n; x <= n; x++) for (int z = -n; z <= n; z++) {
            float d = Mth.sqrt(x * x + z * z);
            if (d > r) continue;
            for (int y = 2; y >= -3; y--) {
                BlockPos p = mid.offset(x, y, z);
                BlockState b = level.getBlockState(p);
                if (b.getRenderShape() != RenderShape.MODEL || !b.isCollisionShapeFullBlock(level, p) || level.getBlockState(p.above()).isCollisionShapeFullBlock(level, p.above())) continue;
                s.blocks.add(new Block(p, b, d + add));
                break;
            }
        }
    }

    static void tick() {
        ticks++;
        if (ALL.isEmpty()) return;
        ALL.removeIf(s -> s.age() > s.f.ticks() + 2 || s.f.on() != 0 && s.show != Show.DIE && s.show != Show.MIRROR && s.show != Show.FOLD && s.show != Show.HAMMER && s.show != Show.COLOSSUS && s.show != Show.CLAWS && s.show != Show.SLASH && s.show != Show.TRAIL && s.show != Show.WINDOW && s.show != Show.CHAIN && entity(s.f.on()) == null);
        for (Scene s : ALL) if (s.show == Show.STEPS && s.age() < 13 && ticks % 2 == 0 && entity(s.f.on()) instanceof Entity e) s.path.add(e.position());
    }

    // ------------------------------------------------------------------ telo namiesto kreslenia hry

    static <E extends Entity> void mark(E e, EntityRenderState s) { if (!ALL.isEmpty()) s.setRenderData(WHO, e.getId()); }

    static void before(RenderLivingEvent.Pre<?, ?, ?> e) {
        LivingEntityRenderState s = e.getRenderState();
        Integer who = Solids.busy || ALL.isEmpty() ? null : s.getRenderData(WHO);
        if (who == null) return;
        PoseStack pose = e.getPoseStack();
        for (Scene x : ALL) {
            float age = x.age();
            if (x.show == Show.COLOSSUS && x.f.more().contains(who)) {
                // Vojak odíde do Kolosa a po údere z neho vypadne späť.
                float in = smooth(1, 11, age) * (1 - smooth(50, 60, age));
                if (in > 0.97F) {
                    e.setCanceled(true);
                    return;
                }
                Entity me = entity(who);
                if (me != null) {
                    Vec3 d = x.f.at().subtract(me.position()).scale(in);
                    pose.translate(d.x, d.y + Mth.sin(in * Mth.PI) * 2.5F, d.z);
                }
                pose.scale(1 - in, 1 - in, 1 - in);
                continue;
            }
            if (x.f.on() != who) continue;
            switch (x.show) {
                case LIFT -> {
                    if (age > 8) {
                        // Hodený sa prevracia okolo svojho stredu.
                        pose.translate(0, x.tall / 2, 0);
                        pose.mulPose(new org.joml.Quaternionf().rotationYXZ(age * 0.2F, (age - 8) * 0.55F, 0));
                        pose.translate(0, -x.tall / 2, 0);
                    }
                }
                case SINK -> pose.translate(0, -s.boundingBoxHeight * 1.1F * (age < 9.5F ? smooth(1, 9, age) : 1 - smooth(10.5F, 21, age)), 0);
                case HAMMER -> {
                    float flat = smooth(13.4F, 14.6F, age) * (1 - smooth(19, 27, age));
                    pose.scale(1 + flat * 0.35F, 1 - flat * 0.72F, 1 + flat * 0.35F);
                }
                case KNEEL -> {
                    float k = smooth(3, 9, age) * (1 - smooth(x.f.ticks() - 5, x.f.ticks(), age));
                    boolean[] human = {false};
                    Solids b = Solids.of(s, m -> {
                        Solids.kneel(m, k);
                        human[0] |= m instanceof net.minecraft.client.model.HumanoidModel<?>;
                    }, false);
                    float yaw = s.bodyRot * Mth.DEG_TO_RAD;
                    Matrix4f m = human[0] ? new Matrix4f().translate(0, -0.6F * k * x.tall / 1.95F, 0) : new Matrix4f().rotateY(-yaw).translate(0, -x.tall * 0.12F * k, x.wide * 0.1F * k).rotateX(0.24F * k).scale(1, 1 - 0.18F * k, 1).rotateY(yaw);
                    Solids.draw(b.pieces, pose, e.getSubmitNodeCollector(), -1, (p, i) -> m);
                    e.setCanceled(true);
                    return;
                }
                case SLASH, FOLD, UNFOLD, MIND, MIRROR -> {
                    if (x.show == Show.MIRROR && age < 14 || x.parts.isEmpty() && x.show != Show.MIRROR) continue;
                    body(x, age, pose, e.getSubmitNodeCollector());
                    e.setCanceled(true);
                    return;
                }
                default -> { }
            }
        }
    }

    /** Maska sedí na hlave aj vtedy, keď ňou tvor hýbe. */
    static void after(RenderLivingEvent.Post<?, ?, ?> e) {
        Integer who = Solids.busy || ALL.isEmpty() ? null : e.getRenderState().getRenderData(WHO);
        if (who == null) return;
        for (Scene x : ALL) if (x.show == Show.MASKED && x.f.on() == who) {
            Head h = Solids.of(e.getRenderState(), null, true).head;
            if (h == null) {
                Vector3f f = new Vector3f(0, 0, 1).rotateY(-e.getRenderState().bodyRot * Mth.DEG_TO_RAD);
                h = new Head(new Vector3f(0, x.tall * 0.8F, 0).fma(x.wide * 0.35F, f), new Vector3f(0, 1, 0).cross(f).mul(0.25F), new Vector3f(0, 0.25F, 0), new Vector3f(f).mul(0.25F));
            }
            Boxes b = new Boxes();
            b.light = e.getRenderState().lightCoords;
            mask(b, h, x.age(), x.f.ticks());
            b.draw(e.getPoseStack(), e.getSubmitNodeCollector());
        }
    }

    private static void mask(Boxes b, Head h, float age, float life) {
        float on = out(Mth.clamp(age / 7, 0, 1)), off = smooth(life - 8, life, age);
        float w = h.right().length() * 1.08F, t = h.up().length() * 1.1F, d = h.front().length();
        Vector3f x = new Vector3f(h.right()).normalize(), y = new Vector3f(h.up()).normalize(), z = new Vector3f(h.front()).normalize();
        Matrix4f m = new Matrix4f(x.x, x.y, x.z, 0, y.x, y.y, y.z, 0, z.x, z.y, z.z, 0, h.at().x, h.at().y, h.at().z, 1);
        m.translate(0, (1 - on) * 1.1F - off * t * 1.6F, d + 0.03F + (1 - on) * 0.5F).rotateX((1 - on) * -1.4F + off * 1.2F);
        b.mid(m, 0, 0, 0, w * 2, t * 2, 0.05F, PALE);
        b.mid(m, 0, -t * 0.98F, 0, w * 1.3F, t * 0.16F, 0.05F, PALE);
        b.mid(m, 0, 0, -0.012F, w * 2.12F, t * 1.7F, 0.03F, INK);
        for (int s = -1; s <= 1; s += 2) {
            b.mid(m, s * w * 0.48F, t * 0.12F, 0.02F, w * 0.52F, t * 0.26F, 0.03F, INK);
            b.mid(m, s * w * 0.48F, -t * 0.35F, 0.018F, w * 0.08F, t * 0.5F, 0.03F, 0x8A8398);
        }
    }

    /** Telo cieľa, s ktorým sa práve niečo deje; osi sú svetové, počiatok má pri nohách. */
    private static void body(Scene s, float age, PoseStack pose, SubmitNodeCollector out) {
        switch (s.show) {
            case SLASH -> {
                float a = s.f.arg() * Mth.DEG_TO_RAD, k = smooth(0, 3, age) * (1 - smooth(8, 14, age)) * 0.24F;
                Vec3 r = new Vec3(-s.f.to().z, 0, s.f.to().x).normalize();
                for (int i = 0; i < 2; i++) {
                    float d = (i == 0 ? -k : k) * Math.max(1, s.wide);
                    Matrix4f m = new Matrix4f().translate((float) r.x * d * Mth.cos(a), d * Mth.sin(a) + (i == 0 ? 0 : k * 0.35F), (float) r.z * d * Mth.cos(a));
                    Solids.draw(s.parts.get(i), pose, out, -1, (p, n) -> m);
                }
            }
            case MIND -> {
                float open = smooth(2, 10, age) * (1 - smooth(27, 33, age)), t = age * 0.05F;
                Vector3f mid = s.body.head == null ? new Vector3f(0, s.tall * 0.85F, 0) : s.body.head.at();
                Solids.draw(s.parts.get(0), pose, out, -1, (p, i) -> new Matrix4f());
                Solids.draw(s.parts.get(1), pose, out, -1, (p, i) -> {
                    Vector3f d = new Vector3f(p.mid).sub(mid), at = new Vector3f(p.mid).fma(open * (1.1F + seed(i) * 0.5F), d).add(0, open * 0.28F + Mth.sin(t * 5 + i) * 0.02F * open, 0);
                    return new Matrix4f().translate(at).rotateY(open * (0.5F + t) * (i % 2 == 0 ? 1 : -1)).scale(1 - open * 0.12F).translate(-p.mid.x, -p.mid.y, -p.mid.z);
                });
                Boxes b = new Boxes();
                float size = Math.max(0.16F, s.wide * 0.26F) * open;
                Matrix4f core = new Matrix4f().translate(mid).translate(0, open * 0.28F, 0).rotateXYZ(t * 3, t * 4, 0);
                b.shine(core, 0, 0, 0, size, size, size, alpha(0xD8FFFB, 0.95F)).shine(core, 0, 0, 0, size * 1.5F, size * 1.5F, size * 1.5F, alpha(TEAL, 0.35F));
                b.draw(pose, out);
            }
            case FOLD, UNFOLD -> fold(s, s.show == Show.FOLD ? age : 14 * (1 - age / s.f.ticks()), pose, out);
            case MIRROR -> {
                // Do zrkadla sa telo stráca naplocho; kto to prežije, toho zrkadlo vypľuje.
                float in = smooth(15, 21.5F, age) * (1 - smooth(26, 31, age));
                if (in > 0.98F) return;
                mirrored(s, s.body.pieces, in, -1, pose, out);
            }
            default -> { }
        }
    }

    /** Telo na ceste do plochy zrkadla: posúva sa k nej a zužuje do nej. */
    private static void mirrored(Scene s, List<Piece> body, float in, int tint, PoseStack pose, SubmitNodeCollector out) {
        Vec3 way = s.f.to();
        float far = s.wide / 2 + 0.75F, yaw = (float) Math.atan2(way.x, way.z);
        Matrix4f m = new Matrix4f().rotateY(yaw).translate(0, 0, far * in).scale(1 - in * 0.25F, 1 - in * 0.1F, Math.max(0.02F, 1 - in)).rotateY(-yaw);
        Solids.draw(body, pose, out, tint, (p, i) -> m);
    }

    /** Plásty sa rozídu, stlačia do kocky a tá odletí do dlane toho, kto ich zložil. */
    private static void fold(Scene s, float age, PoseStack pose, SubmitNodeCollector out) {
        int n = s.parts.size();
        float apart = smooth(0, 5, age), press = smooth(5, 13, age), fly = smooth(14, 21, age), side = 0.42F, layer = side / n, tall = s.tall / n;
        Entity by = entity(s.f.from()), me = entity(s.f.on());
        Vec3 base = me == null ? s.f.at() : me.position();
        Vector3f mid = new Vector3f(0, s.tall * 0.55F, 0), hand = by == null ? mid : hand(by, base);
        Vector3f cube = new Vector3f(mid).lerp(hand, fly).add(0, Mth.sin(fly * Mth.PI) * 0.6F, 0);
        for (int i = 0; i < n; i++) {
            float w = Math.max(s.wide, 0.5F), slide = (i % 2 == 0 ? 0.55F : -0.55F) * apart * (1 - press) * w;
            float x = Mth.lerp(press, 1, side / (w * 1.25F)), y = Mth.lerp(press, 1, layer / tall), from = tall * i;
            Vector3f at = new Vector3f(slide, from, slide * 0.4F).lerp(new Vector3f(cube).add(0, (i - n / 2F) * layer, 0), press);
            float turn = press * (i * 0.35F) * (1 - fly) + fly * 6;
            Matrix4f m = new Matrix4f().translate(at).rotateY(turn).scale(x, y, x).translate(0, -from, 0);
            Solids.draw(s.parts.get(i), pose, out, -1, (p, k) -> m);
        }
        if (press <= 0) return;
        Boxes b = new Boxes();
        Matrix4f m = new Matrix4f().translate(cube).rotateY(fly * 6);
        float r = side / 2 * 1.06F, e = 0.025F;
        for (int k = 0; k < 4; k++) {
            float u = (k & 1) == 0 ? -r : r, v = (k & 2) == 0 ? -r : r;
            b.shine(m, u, 0, v, e, r * 2 * press, e, alpha(SNOW, press)).shine(m, 0, u, v, r * 2 * press, e, e, alpha(BLUE, press)).shine(m, u, v, 0, e, e, r * 2 * press, alpha(BLUE, press));
        }
        b.draw(pose, out);
    }

    /** Pravá dlaň toho, kto moc použil, vzhľadom na {@code base}. */
    private static Vector3f hand(Entity by, Vec3 base) {
        float p = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false), yaw = by.getYRot() * Mth.DEG_TO_RAD;
        Vec3 at = by.getPosition(p).subtract(base).add(-Mth.sin(yaw) * 0.55F - Mth.cos(yaw) * 0.32F, by.getBbHeight() * 0.68F, Mth.cos(yaw) * 0.55F - Mth.sin(yaw) * 0.32F);
        return at.toVector3f();
    }

    // ------------------------------------------------------------------ veci vo svete

    static void submit(SubmitCustomGeometryEvent e) {
        ClientLevel level = Minecraft.getInstance().level;
        if (ALL.isEmpty() || level == null) return;
        PoseStack pose = e.getPoseStack();
        SubmitNodeCollector out = e.getSubmitNodeCollector();
        Vec3 cam = e.getLevelRenderState().cameraRenderState.pos;
        float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        for (Scene s : List.copyOf(ALL)) {
            float age = s.age();
            if (age > s.f.ticks()) continue;
            Entity on = entity(s.f.on()), by = entity(s.f.from());
            Vec3 at = switch (s.show) {
                case LIFT, THREADS, KNEEL, HANDS, WARD, CLAWS, SWEEP, SLASH, WINDOW -> on == null ? s.f.at() : on.getPosition(partial);
                case EMBLEM -> on == null ? s.f.at().add(0, 1.2, 0) : on.getPosition(partial).add(0, on.getBbHeight() + 0.55, 0);
                default -> s.f.at();
            };
            // Vlastný znak nad hlavou by z očí len zavadzal.
            if (s.show == Show.EMBLEM && on != null && on == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson()) continue;
            pose.pushPose();
            pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
            Boxes b = new Boxes();
            b.light = light(level, at.add(0, 1, 0));
            switch (s.show) {
                case LIFT -> {
                    for (int i = 0; i < 2; i++) {
                        Matrix4f m = new Matrix4f().translate(0, s.tall / 2, 0).rotateXYZ(0.5F + i, age * (i == 0 ? 0.18F : -0.14F), 0.4F * i);
                        frame(b, m, Math.max(s.tall, s.wide) * (0.62F + i * 0.12F) * out(Math.min(1, age / 5)), 0.035F, alpha(i == 0 ? TEAL : COPPER, 0.9F * (1 - smooth(20, 26, age))));
                    }
                }
                case THREADS -> threads(b, s, age);
                case STEPS -> steps(b, s, at, age);
                case CHAIN -> chain(b, s, by, on, at, age, partial);
                case KNEEL -> bonds(b, s, at, age);
                case HAMMER -> hammer(b, s, age);
                case MIRROR -> {
                    glass(b, s, age);
                    float come = smooth(6, 13, age), back = smooth(15, 21, age);
                    if (come > 0 && back < 1) mirrored(s, s.body.pieces, 1 - come * 0.62F + back * 0.62F, 0xFF7A748C, pose, out);
                    if (on == null && age >= 14) body(s, age, pose, out);
                }
                case SWEEP -> {
                    int c = sk.realms.elite.client.Looks.of(on == null ? new java.util.UUID(0, 0) : on.getUUID()) == 3 ? 0x3FD8D0 : 0xD03040;
                    arc(b, new Matrix4f().translate(0, 1.05F, 0).rotateY(yaw(s.f.to())).rotateZ(-0.16F), 3.9F, 1.35F, -1.35F, 0.95F, c, age / 9);
                }
                case CLAWS -> claws(b, s, age);
                case HANDS -> hands(b, s, age);
                case COLOSSUS -> colossus(b, s, age);
                case ROAR -> {
                    for (int i = 0; i < 3; i++) arc(b, new Matrix4f().translate(0, 1.2F + i * 0.25F, 0).rotateY(yaw(s.f.to())), 1 + age * 0.62F - i * 1.2F, 0.55F, -0.55F, 0.16F, FIRE, 0.45F + age / 50);
                }
                case SLASH -> {
                    float k = age / 6;
                    if (k < 1) {
                        Matrix4f m = new Matrix4f().translate(0, on == null ? 0 : s.tall * 0.55F, 0).rotateY(yaw(s.f.to())).rotateZ(-s.f.arg() * Mth.DEG_TO_RAD);
                        float l = 3.4F * out(Math.min(1, k * 1.6F)), t = 0.09F * (1 - k);
                        b.shine(m, 0, 0, 0, l, t, 0.02F, alpha(SNOW, 1)).shine(m, 0, 0, 0, l * 0.9F, t * 2.6F, 0.05F, alpha(BLUE, 0.55F));
                    }
                }
                case WARD -> ward(b, s, age);
                case WINDOW -> window(b, s, age);
                case FOLD -> {
                    // Keď telo medzitým zomrelo, kocka ešte dolieta do dlane.
                    if (on == null && age < 22) fold(s, age, pose, out);
                }
                case TRAIL -> {
                    boolean mine = on == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
                    Vec3 d = s.f.to().subtract(s.f.at());
                    for (int c = mine ? 1 : 0; c < 3; c++) {
                        float k = Mth.clamp((age - c * 1.5F) / 8, 0, 1), h = s.tall / s.parts.size(), way = c / 3F;
                        if (k >= 1) continue;
                        for (int i = 0; i < s.parts.size(); i++) {
                            Matrix4f m = new Matrix4f().translate((float) d.x * way + (i % 2 == 0 ? 0.5F : -0.5F) * k, (float) d.y * way + h * (i + 0.5F), (float) d.z * way).scale(1 - k * 0.4F, 1 - k, 1 - k * 0.4F).translate(0, -h * (i + 0.5F), 0);
                            Solids.draw(s.parts.get(i), pose, out, c == 0 ? -1 : 0xFF8FB4FF, (p, n) -> m);
                        }
                    }
                }
                case DIE -> death(s, age, pose, out);
                case EMBLEM -> emblem(b, s, age, (float) Math.atan2(cam.x - at.x, cam.z - at.z));
                case WAVE -> crest(b, s, age);
                default -> { }
            }
            b.draw(pose, out);
            pose.popPose();
            blocks(s, age, level, cam, pose, out);
        }
    }

    private static int light(ClientLevel level, Vec3 at) {
        int l = net.minecraft.client.renderer.LevelRenderer.getLightCoords(level, BlockPos.containing(at));
        return LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(l), 7), LightCoordsUtil.sky(l));
    }

    private static float yaw(Vec3 way) { return (float) Math.atan2(way.x, way.z); }

    /** Zem pri údere nadskočí ako dlaždice a dosadne späť. */
    private static void blocks(Scene s, float age, ClientLevel level, Vec3 cam, PoseStack pose, SubmitNodeCollector out) {
        float start = switch (s.show) {
            case HAMMER -> 14;
            case COLOSSUS -> 28;
            default -> 0;
        };
        for (Block x : s.blocks) {
            boolean there = x.far >= 100;
            float far = there ? x.far - 100 : x.far, t = age - start - (there ? 9 : 0) - far * (s.show == Show.ROAR ? 1.35F : 1.2F), last = s.show == Show.ROAR ? 6 : 7;
            if (t <= 0 || t >= last) continue;
            float high = Mth.sin(t / last * Mth.PI) * switch (s.show) {
                case ROAR -> 0.55F - far * 0.025F;
                case HAMMER -> 0.7F - far * 0.13F;
                case COLOSSUS -> 0.95F - far * 0.15F;
                default -> 0.3F;
            };
            MovingBlockRenderState b = new MovingBlockRenderState();
            // Svetlo sa berie z vrchu bloku, inak by dvihnutý kus zeme bol čierny.
            b.randomSeedPos = x.at;
            b.blockPos = x.at.above();
            b.blockState = x.state;
            b.biome = level.getBiome(x.at);
            b.cardinalLighting = level.cardinalLighting();
            b.lightEngine = level.getLightEngine();
            pose.pushPose();
            pose.translate(x.at.getX() - cam.x, x.at.getY() - cam.y + high + 0.002, x.at.getZ() - cam.z);
            out.submitMovingBlock(pose, b);
            pose.popPose();
        }
    }

    /** Štvorcový rám zo štyroch hranolov. */
    private static void frame(Boxes b, Matrix4f m, float r, float t, int color) {
        b.shine(m, 0, 0, -r, r * 2 + t, t, t, color).shine(m, 0, 0, r, r * 2 + t, t, t, color).shine(m, -r, 0, 0, t, t, r * 2 - t, color).shine(m, r, 0, 0, t, t, r * 2 - t, color);
    }

    /** Oblúk čepele: v strede najširší, koniec už mizne, kým začiatok ešte beží. {@code z} je smer dopredu. */
    private static void arc(Boxes b, Matrix4f m, float r, float from, float to, float wide, int color, float k) {
        if (k >= 1.25F) return;
        int n = 22;
        float head = out(Mth.clamp(k * 1.5F, 0, 1)), tail = smooth(0.3F, 1.2F, k);
        for (int i = 0; i < n; i++) {
            float u = (i + 0.5F) / n;
            if (u > head || u < tail) continue;
            float a = Mth.lerp(u, from, to), body = Mth.sin(u * Mth.PI), w = wide * (0.15F + 0.85F * body), l = Math.abs(to - from) * r / n * 1.15F;
            Matrix4f x = new Matrix4f(m).rotateY(a);
            b.shine(x, 0, 0, r - w * 0.1F, l, 0.045F, w * 0.22F, alpha(0xFFFFFF, 0.95F));
            b.shine(x, 0, 0, r - w * 0.5F, l, 0.03F, w * 0.75F, alpha(color, 0.75F * body + 0.1F));
        }
    }

    /** Znaky 9 × 9: {@code #} hlavná farba, {@code o} svetlo, {@code x} tma. */
    private static final String[][] SIGNS = {
            {"  #####  ", " ####### ", "#########", "#xx###xx#", "#xo###ox#", "####x####", " ####### ", "  #x#x#  ", "  #x#x#  "},
            {"    o    ", " ####### ", " #  #  # ", "### # ###", "ooo # ooo", " o  #  o ", "    #    ", "   ###   ", "  #####  "},
            {" ####### ", "#########", "#########", "#xxx#xxx#", "##xx#xx##", "####o####", " ##xxx## ", "  #####  ", "   ###   "},
            {"  ## ##  ", "  ## ##  ", "##     ##", "## ### ##", "  #####  ", " ####### ", " ##ooo## ", " ####### ", "  ## ##  "},
            {"#   #   #", "#o  #o  #", "##  ##  #", " #o  #o #", " ##  ## #", "  #o  #o ", "  ##  ## ", "   #   # ", "   #   # "},
            {"    #    ", "   ##    ", "   ###   ", "  ####   ", " ##o### #", " #ooo####", "##ooooo##", " ##ooo## ", "  #####  "},
            {"         ", "  #####  ", " ##   ## ", "#  oxo  #", "#  xxx  #", "#  oxo  #", " ##   ## ", "  #####  ", "         "}};
    private static final int[][] TINTS = {{BONE, 0x5FE8E0, INK}, {GOLD, 0xFFE9A8, IRON}, {PALE, 0xB9B2C8, INK}, {FIRE, 0xFFD9A0, 0x4A2A16}, {FIRE, 0xFFE2B0, INK}, {0xFF6A1E, 0xFFD25A, INK}, {TEAL, 0xD8FFFB, INK}};

    /** Znak vyskočí s otočkou, chvíľu visí čelom k divákovi a potom sa zatvorí, alebo rozlomí na dve polovice, ktoré odpadnú. */
    private static void emblem(Boxes b, Scene s, float age, float turn) {
        boolean breaks = s.f.arg() >= 100;
        int kind = Math.floorMod(s.f.arg() % 100, SIGNS.length);
        float life = s.f.ticks(), on = out(Mth.clamp(age / 6, 0, 1)), bounce = 1 + 0.25F * Mth.sin(Mth.clamp(age / 8, 0, 1) * Mth.PI), end = smooth(breaks ? life * 0.45F : life - 7, life, age), px = 0.075F;
        for (int half = 0; half < 2; half++) {
            float side = half == 0 ? -1 : 1;
            Matrix4f m = new Matrix4f().translate(0, 0.35F + (1 - on) * -0.4F, 0).rotateY(turn + (1 - on) * Mth.PI * 1.5F + (breaks ? 0 : end * Mth.PI));
            if (breaks) m.translate(side * end * 0.45F, -end * end * 1.6F, 0).rotateZ(-side * end * 1.5F).rotateX(end * 0.8F);
            m.scale(on * bounce * (breaks ? 1 - end * end : 1 - end));
            for (int y = 0; y < 9; y++) for (int x = half == 0 ? 0 : 4; x < (half == 0 ? 4 : 9); x++) {
                char c = SIGNS[kind][y].charAt(x);
                if (c == ' ') continue;
                int tint = TINTS[kind][c == '#' ? 0 : c == 'o' ? 1 : 2];
                float dx = (x - 4) * px, dy = (4 - y) * px;
                if (c == 'o') b.shine(m, dx, dy, 0, px, px, 0.16F, alpha(tint, 1));
                else b.mid(m, dx, dy, 0, px, px, c == 'x' ? 0.08F : 0.13F, tint);
            }
        }
    }

    /** Hrebeň vlny: pevné dosky, ktoré sa dvíhajú a sadajú, kým sa kruh rozširuje. */
    private static void crest(Boxes b, Scene s, float age) {
        float life = s.f.ticks(), k = Mth.clamp(age / life, 0, 1), r = 0.6F + s.f.arg() * out(k), high = Mth.sin(Math.min(1, k * 1.15F) * Mth.PI);
        int color = s.f.more().isEmpty() ? PALE : s.f.more().getFirst(), n = 44;
        if (high <= 0) return;
        for (int i = 0; i < n; i++) {
            float w = r * Mth.TWO_PI / n * 0.92F, h = high * (0.28F + 0.22F * seed(i));
            Matrix4f m = new Matrix4f().rotateY(i * Mth.TWO_PI / n).translate(0, 0, r).rotateX(0.5F);
            b.mid(m, 0, h / 2, 0, w, h, 0.09F, color).shine(m, 0, h, 0, w, 0.045F, 0.1F, alpha(0xFFFFFF, 0.8F * high));
        }
    }

    // ------------------------------------------------------------------ Architekt

    private static void threads(Boxes b, Scene s, float age) {
        float life = s.f.ticks(), k = out(Mth.clamp(age / 8, 0, 1)) * (1 - smooth(life - 10, life, age)), sway = Mth.sin(age * 0.13F) * 0.16F;
        if (k <= 0) return;
        Matrix4f m = new Matrix4f().translate(sway, s.tall + 1.15F + (1 - k) * 2.5F, 0).rotateY(age * 0.02F).rotateZ(sway);
        b.mid(m, 0, 0, 0, 0.9F, 0.08F, 0.1F, COPPER).mid(m, 0, 0, 0, 0.1F, 0.08F, 0.9F, COPPER).mid(m, 0, 0.07F, 0, 0.16F, 0.1F, 0.16F, 0x8D5A35);
        float w = s.wide * 0.42F;
        Vector3f[] ends = {new Vector3f(w, s.tall * 0.55F, 0), new Vector3f(-w, s.tall * 0.55F, 0), new Vector3f(0, s.tall * 0.95F, w * 0.4F), new Vector3f(0, s.tall * 0.35F, -w)};
        float[][] top = {{0.42F, 0}, {-0.42F, 0}, {0, 0.42F}, {0, -0.42F}};
        for (int i = 0; i < 4; i++) b.beam(new Matrix4f(), m.transformPosition(top[i][0], 0, top[i][1], new Vector3f()), ends[i], 0.018F, alpha(TEAL, 0.9F * k), true);
    }

    /** Schody, ktoré sa mu skladajú pod nohami a za ním zase rozoberú. */
    private static void steps(Boxes b, Scene s, Vec3 base, float age) {
        float turn = yaw(s.f.to());
        for (int i = 0; i < s.path.size(); i++) {
            float t = age - 1 - i * 2, on = out(Mth.clamp(t / 4, 0, 1)), off = smooth(20, 30, t);
            if (t <= 0 || off >= 1) continue;
            Vec3 p = s.path.get(i).subtract(base);
            for (int q = 0; q < 4; q++) {
                float x = (q % 2 == 0 ? -1 : 1), z = (q < 2 ? -1 : 1), far = (1 - on) * 0.7F + off * 0.45F;
                Matrix4f m = new Matrix4f().translate((float) p.x, (float) p.y - 0.14F - off * (1.4F + seed(q + i)), (float) p.z).rotateY(turn).translate(x * (0.3F + far), 0, z * (0.2F + far)).rotateX(off * x * 1.4F).scale(on * (1 - off * 0.7F));
                b.mid(m, 0, 0, 0, 0.58F, 0.16F, 0.38F, (q + i) % 2 == 0 ? MazeWallRenderer.STONE : 0x3C4E59);
                if (z > 0) b.shine(m, 0, 0.085F, 0.17F, 0.58F, 0.02F, 0.05F, alpha(TEAL, 1));
            }
        }
    }

    // ------------------------------------------------------------------ Sudca

    /** Reťaz z ohniviek, každé druhé otočené o štvrť kruhu. */
    private static void links(Boxes b, Vector3f from, Vector3f to, float size, float sag) {
        Vector3f d = new Vector3f(to).sub(from);
        float l = d.length(), step = size * 1.5F;
        if (l < 0.05F) return;
        d.div(l);
        var turn = new org.joml.Quaternionf().rotationTo(new Vector3f(0, 0, 1), d);
        for (int i = 0; i * step < l && i < 120; i++) {
            float k = i * step / l;
            Matrix4f m = new Matrix4f().translate(new Vector3f(from).fma(i * step, d)).translate(0, -Mth.sin(k * Mth.PI) * sag, 0).rotate(turn).rotateZ(i % 2 == 0 ? 0 : Mth.HALF_PI);
            int c = i % 2 == 0 ? GOLD : 0xB9822B;
            float w = size * 0.42F, t = size * 0.24F;
            b.mid(m, -w, 0, 0, t, t, size * 2, c).mid(m, w, 0, 0, t, t, size * 2, c).mid(m, 0, 0, size, w * 2 + t, t, t, c).mid(m, 0, 0, -size, w * 2 + t, t, t, c);
        }
    }

    private static void chain(Boxes b, Scene s, @Nullable Entity by, @Nullable Entity on, Vec3 base, float age, float partial) {
        if (by == null) return;
        Vector3f hand = hand(by, base), end = (on == null ? s.f.to() : on.getPosition(partial).add(0, on.getBbHeight() * 0.55, 0)).subtract(base).toVector3f();
        float k = out(Mth.clamp(age / 3, 0, 1)) * (on == null && s.f.arg() == 0 ? 1 - smooth(5, 11, age) : 1);
        Vector3f tip = new Vector3f(hand).lerp(end, k);
        if (s.f.arg() == 1 && age > 4 && hand.distance(end) < 2.2F) return;
        links(b, hand, tip, 0.17F, on == null ? 0.12F * (1 - k) : 0.1F);
        Matrix4f m = new Matrix4f().translate(tip).rotateY(age * 0.3F);
        b.mid(m, 0, 0, 0, 0.2F, 0.2F, 0.2F, IRON).mid(m, 0, 0, 0, 0.34F, 0.09F, 0.09F, GOLD).mid(m, 0, 0, 0, 0.09F, 0.09F, 0.34F, GOLD);
    }

    /** Dva pásy reťaze okolo tela a tretia do stredu kruhu; prvý spútaný nesie aj zlatý kruh na zemi. */
    private static void bonds(Boxes b, Scene s, Vec3 at, float age) {
        float life = s.f.ticks(), k = smooth(1, 7, age), off = smooth(life - 6, life, age), r = s.wide * 0.62F + 0.06F + off * 0.8F;
        for (int c = 0; c < 2; c++) {
            float y = s.tall * (c == 0 ? 0.28F : 0.48F) - off * s.tall * 0.3F;
            int n = Math.max(8, Math.round(r * 2 * Mth.PI / 0.24F));
            for (int i = 0; i < n * k; i++) {
                Matrix4f m = new Matrix4f().translate(0, y, 0).rotateZ(c == 0 ? 0.14F : -0.16F).rotateY(i * Mth.TWO_PI / n + (1 - k) * 4).translate(r, 0, 0).rotateX(i % 2 == 0 ? 0 : Mth.HALF_PI);
                b.mid(m, 0, 0.045F, 0, 0.035F, 0.035F, 0.26F, i % 2 == 0 ? GOLD : 0xB9822B).mid(m, 0, -0.045F, 0, 0.035F, 0.035F, 0.26F, i % 2 == 0 ? GOLD : 0xB9822B);
            }
        }
        Vector3f mid = s.f.to().subtract(at).toVector3f().add(0, 0.12F, 0);
        if (off < 0.5F) links(b, new Vector3f(0, s.tall * 0.3F, 0).lerp(mid, 0.12F), mid, 0.13F, 0.15F);
        if (s.f.arg() != 0) return;
        for (int i = 0; i < 48 * k * (1 - off); i++) {
            Matrix4f m = new Matrix4f().translate(mid.x, 0.03F, mid.z).rotateY(i * Mth.TWO_PI / 48 + age * 0.006F);
            b.shine(m, 5.9F, 0, 0, 0.1F, 0.04F, 0.6F, alpha(0xFFD870, 0.95F));
            if (i % 4 == 0) b.shine(m, 5.6F, 0, 0, 0.36F, 0.04F, 0.09F, alpha(0xFFD870, 0.95F));
        }
    }

    private static void hammer(Boxes b, Scene s, float age) {
        float drop = Mth.clamp((age - 3) / 11, 0, 1), size = (0.85F + s.f.arg() * 0.06F) * Math.max(0.9F, Math.min(1.6F, s.wide / 0.6F)), up = smooth(21, 32, age);
        float y = (1 - drop * drop) * 15 + s.tall * 0.28F + up * 1.2F, thin = 1 - up;
        if (age < 1 || thin <= 0) return;
        Vec3 from = s.f.to().subtract(s.f.at());
        // Pri dopade ešte raz dosadne.
        y += age > 14 && age < 18 ? Mth.sin((age - 14) / 4 * Mth.PI) * 0.12F : 0;
        Matrix4f m = new Matrix4f().translate(0, y, 0).rotateY(yaw(from) + Mth.HALF_PI).rotateZ((1 - drop) * 0.35F).scale(size * thin, size * (1 + up * 0.8F), size * thin);
        b.box(m, -1.05F, 0, -0.62F, 1.05F, 1.15F, 0.62F, IRON).box(m, -1.15F, 0.1F, -0.7F, -0.85F, 1.05F, 0.7F, 0x3A3A44).box(m, 0.85F, 0.1F, -0.7F, 1.15F, 1.05F, 0.7F, 0x3A3A44);
        b.box(m, -0.75F, 0.08F, -0.65F, -0.62F, 1.07F, 0.65F, GOLD).box(m, 0.62F, 0.08F, -0.65F, 0.75F, 1.07F, 0.65F, GOLD);
        b.box(m, -0.14F, 1.15F, -0.14F, 0.14F, 4.4F, 0.14F, 0x4A3527).box(m, -0.2F, 1.15F, -0.2F, 0.2F, 1.4F, 0.2F, GOLD).box(m, -0.2F, 4.3F, -0.2F, 0.2F, 4.55F, 0.2F, GOLD);
        // Znak váh na čele kladiva.
        b.box(m, -0.36F, 0.72F, 0.6F, 0.36F, 0.79F, 0.66F, GOLD).box(m, -0.035F, 0.3F, 0.6F, 0.035F, 0.86F, 0.66F, GOLD).box(m, -0.42F, 0.45F, 0.6F, -0.22F, 0.52F, 0.66F, GOLD).box(m, 0.22F, 0.45F, 0.6F, 0.42F, 0.52F, 0.66F, GOLD);
    }

    // ------------------------------------------------------------------ Prízrak

    private static void glass(Boxes b, Scene s, float age) {
        float w = Math.max(1.1F, s.wide + 0.5F), h = s.tall + 0.55F, rise = out(Mth.clamp(age / 6, 0, 1)), sink = smooth(36, 45, age), burst = smooth(22, 38, age);
        Matrix4f m = new Matrix4f().rotateY(yaw(s.f.to())).translate(0, (rise - 1 - sink) * (h + 0.3F), s.wide / 2 + 0.75F);
        for (int i = -1; i <= 1; i += 2) b.mid(m, i * w / 2, h / 2, 0, 0.14F, h + 0.1F, 0.14F, 0x26222F).mid(m, i * w / 2, h / 2, -0.075F, 0.04F, h, 0.02F, 0xD9D5E2);
        b.mid(m, 0, h + 0.03F, 0, w + 0.3F, 0.16F, 0.18F, 0x26222F).mid(m, 0, 0.04F, 0, w + 0.3F, 0.12F, 0.22F, 0x26222F).mid(m, 0, h + 0.17F, 0, 0.34F, 0.18F, 0.1F, 0xD9D5E2).mid(m, 0, h + 0.17F, -0.05F, 0.16F, 0.06F, 0.04F, INK);
        if (age < 22) {
            b.shine(m, 0, h / 2, 0.02F, w - 0.1F, h - 0.06F, 0.02F, alpha(0x2A2536, 0.95F)).shine(m, -w * 0.16F, h * 0.55F, -0.005F, 0.1F, h * 0.7F, 0.01F, alpha(0xD8D4E8, 0.35F)).shine(m, w * 0.1F, h * 0.5F, -0.005F, 0.04F, h * 0.55F, 0.01F, alpha(0xD8D4E8, 0.3F));
            return;
        }
        for (int i = 0; i < 18; i++) {
            float x = (i % 3 - 1) * w * 0.31F, y = (i / 3 + 0.5F) * h / 6, q = seed(i), t = burst * 16;
            Matrix4f p = new Matrix4f(m).translate(x + (x + q - 0.5F) * burst * 1.4F, Math.max(0.03F, y + (0.5F + q * 0.6F) * burst - t * t * 0.007F), -burst * (0.7F + q * 1.6F)).rotateXYZ(burst * (3 + q * 4), burst * q * 5, q * 3).scale(1 - burst);
            b.shine(p, 0, 0, 0, w * 0.27F, h * 0.13F, 0.02F, alpha(i % 2 == 0 ? 0xD8D4E8 : 0x6E6979, 0.9F));
        }
    }

    // ------------------------------------------------------------------ Nekromant

    private static void hands(Boxes b, Scene s, float age) {
        float life = s.f.ticks(), size = Mth.clamp(s.tall * 0.62F, 0.7F, 1.7F), r = s.wide / 2 + 0.24F * size;
        int n = s.wide > 1.2F ? 7 : 5;
        for (int i = 0; i < n; i++) {
            float up = out(Mth.clamp((age - i * 0.8F) / 7, 0, 1)) * (1 - smooth(life - 9, life, age)), grip = smooth(6, 11, age - i * 0.8F), pull = Mth.sin(age * 0.45F + i * 2) * 0.04F * grip;
            Matrix4f m = new Matrix4f().rotateY(i * Mth.TWO_PI / n + 0.3F).translate(0, (up - 1) * size * 1.5F, r + 0.05F).scale(size).rotateX(-0.12F - grip * 0.2F + pull);
            b.mid(m, -0.05F, 0.3F, 0, 0.07F, 0.6F, 0.08F, BONE).mid(m, 0.05F, 0.3F, 0, 0.06F, 0.6F, 0.07F, 0xC6B9A2).mid(m, 0, 0.62F, 0, 0.2F, 0.07F, 0.13F, JOINT);
            Matrix4f palm = new Matrix4f(m).translate(0, 0.66F, 0).rotateX(-0.55F * grip);
            b.mid(palm, 0, 0.1F, 0, 0.24F, 0.2F, 0.08F, BONE);
            for (int f = 0; f < 4; f++) {
                Matrix4f x = new Matrix4f(palm).translate(-0.095F + f * 0.063F, 0.21F, 0).rotateX(-0.25F - 0.6F * grip);
                b.mid(x, 0, 0.075F, 0, 0.045F, 0.15F, 0.05F, BONE);
                b.mid(x.translate(0, 0.15F, 0).rotateX(-0.2F - 0.8F * grip), 0, 0.07F, 0, 0.04F, 0.14F, 0.045F, 0xE8DFCE);
            }
            Matrix4f thumb = new Matrix4f(palm).translate(0.13F, 0.06F, 0).rotateZ(-0.9F).rotateX(-0.5F * grip);
            b.mid(thumb, 0, 0.08F, 0, 0.05F, 0.16F, 0.05F, 0xE8DFCE);
        }
    }

    /** Obor z kostí. Každý diel priletí od vojaka, z ktorého je, a nakoniec sa rozpadne. */
    private static void colossus(Boxes b, Scene s, float age) {
        float wind = smooth(15, 23, age), hit = smooth(24.5F, 28, age), rest = smooth(36, 44, age), lean = hit * 0.62F * (1 - rest) - wind * (1 - hit) * 0.2F;
        Matrix4f root = new Matrix4f().rotateY(yaw(s.f.to())), top = new Matrix4f(root).translate(0, 2.7F, 0).rotateX(lean);
        int[] n = {0};
        Part p = (m, x, y, z, w, h, d, c) -> {
            int i = n[0]++;
            float order = Mth.clamp((y + (m == root ? 0 : 2.7F)) / 7, 0, 1), k = out(Mth.clamp((age - 1 - order * 9 - seed(i) * 2) / 7, 0, 1)), off = smooth(42 + (1 - order) * 3 + seed(i) * 4, 60, age);
            if (k <= 0 || off >= 1) return;
            Vector3f at = m.transformPosition(x, y, z, new Vector3f());
            Vector3f from = source(s, i).toVector3f();
            Vector3f where = new Vector3f(from).lerp(at, k).add(0, Mth.sin(k * Mth.PI) * 1.4F, 0);
            // Pri rozpade kosti padnú na zem a zapadnú do nej.
            where.lerp(new Vector3f(at.x * (1 + off * 0.5F), Math.max(-0.4F, at.y - off * off * 9), at.z * (1 + off * 0.5F)), off > 0 ? 1 : 0);
            Matrix4f o = new Matrix4f(m).setTranslation(where).rotateXYZ((1 - k) * 4 + off * (seed(i) * 5 - 2), (1 - k) * 3, off * 2);
            b.mid(o, 0, 0, 0, w, h, d, c);
        };
        for (int q = -1; q <= 1; q += 2) {
            p.add(root, q * 0.62F, 0.16F, 0.15F, 0.62F, 0.32F, 0.95F, JOINT);
            p.add(root, q * 0.6F, 0.85F, 0, 0.4F, 1.1F, 0.42F, BONE);
            p.add(root, q * 0.58F, 1.45F, 0.05F, 0.52F, 0.3F, 0.52F, JOINT);
            p.add(root, q * 0.52F, 2.05F, 0, 0.46F, 1, 0.46F, BONE);
        }
        p.add(root, 0, 2.6F, 0, 1.35F, 0.42F, 0.7F, JOINT);
        for (int i = 0; i < 4; i++) p.add(top, 0, 0.3F + i * 0.5F, -0.1F, 0.4F, 0.4F, 0.4F, i % 2 == 0 ? BONE : JOINT);
        for (int i = 0; i < 3; i++) for (int q = -1; q <= 1; q += 2) {
            p.add(top, q * 0.62F, 0.85F + i * 0.5F, 0.1F, 0.95F, 0.2F, 0.95F - i * 0.08F, i % 2 == 0 ? BONE : 0xC6B9A2);
        }
        p.add(top, 0, 2.35F, 0, 2.9F, 0.36F, 0.6F, JOINT);
        Matrix4f skull = new Matrix4f(top).translate(0, 2.75F, 0.15F).rotateX(-lean * 0.6F);
        p.add(skull, 0, 0.55F, 0, 1.15F, 0.85F, 1.15F, BONE);
        p.add(skull, 0, 0.06F, 0.12F, 0.8F, 0.2F, 0.85F, 0xC6B9A2);
        for (int q = -1; q <= 1; q += 2) {
            p.add(skull, q * 0.28F, 0.5F, 0.57F, 0.3F, 0.26F, 0.08F, 0x140C10);
            p.add(skull, q * 0.28F, 0.5F, 0.61F, 0.12F, 0.12F, 0.06F, 0xE02A3C);
            // Pravá ruka udiera, ľavá visí.
            float lift = q < 0 ? -2.7F * wind * (1 - hit) - 1.15F * hit * (1 - rest) : 0.2F * wind;
            Matrix4f arm = new Matrix4f(top).translate(q * 1.45F, 2.3F, 0).rotateX(lift);
            p.add(arm, 0, 0, 0, 0.62F, 0.6F, 0.62F, JOINT);
            p.add(arm, 0, -0.85F, 0, 0.4F, 1.2F, 0.4F, BONE);
            Matrix4f low = new Matrix4f(arm).translate(0, -1.55F, 0).rotateX(q < 0 ? -0.5F * wind * (1 - hit) : -0.35F);
            p.add(low, 0, 0, 0, 0.5F, 0.34F, 0.5F, JOINT);
            p.add(low, 0, -0.85F, 0, 0.44F, 1.4F, 0.44F, BONE);
            p.add(low, 0, -1.8F, 0, 0.95F, 0.8F, 0.95F, 0xE8DFCE);
            p.add(low, 0, -2.1F, 0.1F, 1.02F, 0.24F, 1.02F, JOINT);
        }
    }

    private interface Part { void add(Matrix4f m, float x, float y, float z, float w, float h, float d, int color); }

    private static Vec3 source(Scene s, int i) {
        if (!s.f.more().isEmpty() && entity(s.f.more().get(i % s.f.more().size())) instanceof Entity e) return e.position().subtract(s.f.at()).add(0, 0.8, 0);
        float a = seed(i) * Mth.TWO_PI;
        return new Vec3(Mth.cos(a) * 1.6, -1.2, Mth.sin(a) * 1.6);
    }

    // ------------------------------------------------------------------ Vládca svorky

    private static void claws(Boxes b, Scene s, float age) {
        int step = s.f.arg();
        float turn = yaw(s.f.to());
        if (step == 3) {
            // Spoločný skok: stopy pazúrov z každej strany.
            for (int i = 0; i < 4; i++) rake(b, new Matrix4f().translate(0, s.tall * 0.5F, 0).rotateY(i * Mth.HALF_PI + 0.4F).rotateZ(i % 2 == 0 ? 0.8F : -0.8F), 1.1F + s.wide / 2, (age - i * 1.2F) / 8, 1.2F);
            return;
        }
        Matrix4f m = new Matrix4f().translate(0, 1.15F, 0).rotateY(turn).rotateZ(step == 0 ? 0.6F : step == 1 ? -0.6F : 0);
        rake(b, m, 2.7F, age / 8, step == 1 ? -1 : 1);
        if (step == 2) rake(b, new Matrix4f().translate(0, 1.15F, 0).rotateY(turn).rotateZ(1.5F), 2.9F, (age - 1) / 8, 1);
    }

    private static void rake(Boxes b, Matrix4f m, float r, float k, float way) {
        if (k < 0) return;
        for (int i = -1; i <= 1; i++) arc(b, new Matrix4f(m).translate(0, i * 0.3F, 0), r - Math.abs(i) * 0.15F, 0.95F * way, -0.95F * way, 0.42F, FIRE, k + Math.abs(i) * 0.06F);
    }

    // ------------------------------------------------------------------ Dimenzionista

    /** Okno do iného miesta: biely rám a v ňom tmavé nebo s hviezdami. */
    private static void pane(Boxes b, Matrix4f m, float w, float h, float a, float age) {
        if (w < 0.02F) return;
        float t = 0.045F;
        b.shine(m, 0, 0, 0, w, h, 0.01F, alpha(0x0E1A48, 0.8F * a));
        for (int i = 0; i < 5; i++) b.shine(m, (seed(i * 3 + 1) - 0.5F) * w * 0.8F, (seed(i * 5 + 2) - 0.5F) * h * 0.85F, 0, 0.04F, 0.04F, 0.03F, alpha(SNOW, a * (0.5F + 0.5F * Mth.sin(age * 0.2F + i * 2))));
        for (int q = -1; q <= 1; q += 2) b.shine(m, q * w / 2, 0, 0, t, h + t, t, alpha(BLUE, a)).shine(m, 0, q * h / 2, 0, w, t, t, alpha(SNOW, a));
    }

    private static void ward(Boxes b, Scene s, float age) {
        float life = s.f.ticks(), open = out(Mth.clamp(age / 8, 0, 1)) * (1 - smooth(life - 8, life, age));
        boolean mine = s.f.on() == (Minecraft.getInstance().player == null ? -1 : Minecraft.getInstance().player.getId()) && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        for (int i = 0; i < 5; i++) {
            Matrix4f m = new Matrix4f().rotateY(i * Mth.TWO_PI / 5 + age * 0.03F).translate(0, mine ? 0.35F : 1.05F + Mth.sin(age * 0.1F + i) * 0.08F, 1.55F).rotateY(0.25F);
            pane(b, m, 0.75F * open, mine ? 0.5F : 1.25F, mine ? 0.45F : 0.8F, age + i * 7);
        }
    }

    /** Pred útočníkom sa otvorí okno, za ním druhé a z toho mu vyjde jeho vlastná rana. */
    private static void window(Boxes b, Scene s, float age) {
        float open = out(Mth.clamp(age / 3, 0, 1)) * (1 - smooth(9, 14, age)), far = s.wide / 2 + 0.55F, h = Math.max(1.1F, s.tall * 0.75F);
        Matrix4f m = new Matrix4f().rotateY(yaw(s.f.to())).translate(0, s.tall * 0.5F, 0);
        pane(b, new Matrix4f(m).translate(0, 0, far), 0.9F * open, h, 1, age);
        pane(b, new Matrix4f(m).translate(0, 0, -far), 0.9F * open, h, 1, age);
        float hit = smooth(2, 5, age) * (1 - smooth(6, 9, age));
        if (hit > 0) b.shine(m, 0, 0.1F, -far + hit * far * 0.5F, 0.16F, 0.16F, hit * far, alpha(SNOW, 1)).shine(m, 0, 0.1F, -far + hit * far * 0.5F, 0.3F, 0.3F, hit * far * 0.9F, alpha(BLUE, 0.5F));
    }

    // ------------------------------------------------------------------ smrť

    /** Telo zanikne spôsobom toho, kto ho zabil; žiadny obláčik. */
    private static void death(Scene s, float age, PoseStack pose, SubmitNodeCollector out) {
        Seat seat = Seat.of(s.f.arg());
        float life = s.f.ticks(), k = age / life;
        if (seat == Seat.DIMENSIONIST) {
            int n = s.parts.size();
            float h = s.tall / n;
            for (int i = 0; i < n; i++) {
                float t = smooth(0.04F * i, 0.6F + 0.04F * i, k), y = h * (i + 0.5F);
                if (t >= 1) continue;
                Matrix4f m = new Matrix4f().translate((i % 2 == 0 ? 0.9F : -0.9F) * t, y, (i % 2 == 0 ? 0.35F : -0.35F) * t).scale(1, 1 - t, 1).translate(0, -y, 0);
                Solids.draw(s.parts.get(i), pose, out, 0xFFBFD2FF, (p, q) -> m);
            }
            return;
        }
        Vector3f mid = new Vector3f(0, s.tall / 2, 0);
        int tint = switch (seat) {
            case MIND_ARCHITECT -> fade(0xFF9FEDE8, k);
            case JUDGE -> fade(0xFFE0AA3E, k * 1.6F);
            case PHANTOM -> fade(0xFFBDB6CC, k);
            case NECROMANCER -> fade(0xFF5A3A40, k * 2);
            default -> -1;
        };
        Vec3 way = s.f.at().subtract(s.f.to()).multiply(1, 0, 1).normalize();
        Solids.draw(s.parts.getFirst(), pose, out, tint, (p, i) -> {
            float q = seed(i), high = Mth.clamp(p.mid.y / s.tall, 0, 1), size = 1;
            Vector3f at = new Vector3f(p.mid), d = new Vector3f(p.mid).sub(mid);
            Matrix4f m = new Matrix4f();
            switch (seat) {
                case MIND_ARCHITECT -> {
                    // Telo sa rozostúpi do mriežky a každá kocka zhasne na svojom mieste.
                    float open = out(Mth.clamp(k * 2.2F, 0, 1));
                    at.fma(open * 0.95F, d).add(0, open * 0.25F, 0);
                    size = 1 - smooth(0.4F + q * 0.35F, 0.65F + q * 0.35F, k);
                }
                case JUDGE -> {
                    // Skamenie do zlata a rozsype sa na zem.
                    float t = Math.max(0, age - 3 - high * 4 - q * 2);
                    at.y = Math.max(0.05F, at.y - t * t * 0.022F);
                    at.x *= 1 + Math.min(t, 9) * 0.05F;
                    at.z *= 1 + Math.min(t, 9) * 0.05F;
                    m.translate(at).rotateXYZ(t * 0.1F * (q - 0.5F), 0, t * 0.1F * (q - 0.3F));
                    size = 1 - smooth(0.7F, 1, k);
                    return size <= 0 ? null : m.scale(size).translate(-p.mid.x, -p.mid.y, -p.mid.z);
                }
                case PHANTOM -> {
                    // Praskne ako sklo: ploché črepy sa obracajú, až ich nevidno.
                    float t = smooth(q * 0.25F, 0.75F + q * 0.25F, k);
                    if (t >= 1) return null;
                    at.fma(t * 1.1F, d).add(0, t * (q - 0.35F) * 0.8F, 0);
                    return m.translate(at).rotateY(t * 4 * (q - 0.5F)).rotateX(t * 3 * q).scale(1 - t, 1 - t * 0.3F, 1 - t).translate(-p.mid.x, -p.mid.y, -p.mid.z);
                }
                case NECROMANCER -> {
                    // Kosti sa zosypú a zem ich vtiahne.
                    float t = Math.max(0, age - (1 - high) * 5 - q * 3);
                    at.y = Math.max(-0.35F * smooth(12, 21, age) + 0.06F, at.y - t * t * 0.03F);
                    if (at.y < -0.25F) return null;
                    return m.translate(at).rotateX(Math.min(t, 8) * 0.2F * (q - 0.5F)).translate(-p.mid.x, -p.mid.y, -p.mid.z);
                }
                default -> {
                    // Tri seky pazúrov: štyri pásy tela sa rozídu do strán a dopadnú.
                    int band = Mth.floor((p.mid.y + p.mid.x * 0.7F) / s.tall * 4);
                    float t = Math.max(0, age - 1), to = band % 2 == 0 ? 1 : -1;
                    at.add((float) (way.x * t * 0.07F - way.z * to * t * 0.05F), 0, (float) (way.z * t * 0.07F + way.x * to * t * 0.05F));
                    at.y = Math.max(0.05F, at.y + t * 0.09F - t * t * 0.016F);
                    size = 1 - smooth(0.55F + q * 0.2F, 0.8F + q * 0.2F, k);
                    m.translate(at).rotateY(t * 0.05F * to);
                    return size <= 0 ? null : m.scale(size).translate(-p.mid.x, -p.mid.y, -p.mid.z);
                }
            }
            return size <= 0 ? null : m.translate(at).scale(size).translate(-p.mid.x, -p.mid.y, -p.mid.z);
        });
    }

    private static int fade(int to, float k) {
        k = Mth.clamp(k, 0, 1);
        int c = 0xFF000000;
        for (int s = 0; s < 24; s += 8) c |= (int) Mth.lerp(k, 255, to >>> s & 255) << s;
        return c;
    }
}
