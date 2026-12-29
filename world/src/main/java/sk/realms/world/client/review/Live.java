package sk.realms.world.client.review;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.FileUtil;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Živé fotenie sveta, len pre vývoj (tools/review/world/start.sh): riadky pribúdajú do cmd.txt a klient ich hneď vykoná, výpis ide do out.txt.
 * V bežnej hre sa nespustí, lebo chýba vlastnosť realms.review.world.
 */
public final class Live {
    private final Path dir;
    private int line, wait, ticks, phase, patience;
    private String @org.jspecify.annotations.Nullable [] view;
    private boolean up;
    private int @org.jspecify.annotations.Nullable [] near;

    private Live(Path dir) { this.dir = dir; }

    public static void initIfEnabled() {
        String out = System.getProperty("realms.review.world"), dir = System.getenv("SVET_DIR");
        if (out == null || dir == null) return;
        Live live = new Live(Path.of(dir));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> live.tick(Minecraft.getInstance()));
    }

    private void up(Minecraft mc) { up = false; camera(mc, view); }

    private int steady;

    private void tick(Minecraft mc) {
        ticks++;
        if (phase == 0) {
            if (mc.getOverlay() != null || mc.screen == null || mc.level != null || ticks < 40) return;
            phase = 1;
            mc.options.onboardAccessibility = false;
            // SVET_STARY=1 otvorí svet z minulého behu, aby sa krajina nevyrábala znova
            if ("1".equals(System.getenv("SVET_STARY")) && mc.getLevelSource().levelExists("svet")) {
                mc.createWorldOpenFlows().openWorld("svet", () -> { });
                return;
            }
            try {
                String folder = FileUtil.findAvailableName(mc.getLevelSource().getBaseDir(), "svet", "");
                boolean flat = "1".equals(System.getenv("SVET_FLAT"));
                LevelSettings settings = new LevelSettings("svet", GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(folder, settings, new WorldOptions(Long.parseLong(System.getenv().getOrDefault("SVET_SEED", "20261229")), !flat, false),
                        flat ? WorldPresets::createFlatWorldDimensions : WorldPresets::createNormalWorldDimensions, mc.screen);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        } else if (phase == 1) {
            if (mc.player == null || mc.level == null || mc.screen != null) return;
            phase = 2;
            mc.options.hideGui = true;
            mc.options.chunkSectionFadeInTime().set(0.0);
            log("svet hotový");
        } else commands(mc);
    }

    private static ServerPlayer player(net.minecraft.server.MinecraftServer s) { return s.getPlayerList().getPlayers().getFirst(); }

    private static void camera(Minecraft mc, String[] b) {
        mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        var e = new net.minecraft.world.entity.decoration.ArmorStand(mc.level, 0, 0, 0);
        Vec3 at = new Vec3(Double.parseDouble(b[0]), Double.parseDouble(b[1]), Double.parseDouble(b[2])), v = new Vec3(Double.parseDouble(b[3]), Double.parseDouble(b[4]), Double.parseDouble(b[5])).subtract(at);
        float yaw = (float) Math.toDegrees(Math.atan2(-v.x, v.z)), pitch = (float) -Math.toDegrees(Math.atan2(v.y, v.horizontalDistance()));
        e.snapTo(at.x, at.y - e.getEyeHeight(), at.z, yaw, pitch);
        e.setYHeadRot(yaw);
        e.yHeadRotO = yaw;
        e.setYBodyRot(yaw);
        mc.options.gamma().set(1.0);
        mc.setCameraEntity(e);
    }


    private void commands(Minecraft mc) {
        if (wait > 0) { wait--; return; }
        if (near != null) {
            // čaká, kým sú kúsky sveta v okolí nahraté aj nakreslené
            boolean ready = true;
            // pomalý klient bez grafiky by si inak pýtal svet po jednom kúsku za sekundy
            var srv = mc.getSingleplayerServer();
            srv.execute(() -> player(srv).connection.chunkSender.onChunkBatchReceivedByClient(64));
            for (int x = -near[2]; ready && x <= near[2]; x++) for (int z = -near[2]; ready && z <= near[2]; z++) ready = mc.level.getChunkSource().hasChunk(near[0] + x, near[1] + z);
            if (ticks % 60 == 0) log("caka " + mc.level.getChunkSource().getLoadedChunksCount() + " fps " + mc.getFps() + " " + ready + " server " + srv.getAverageTickTimeNanos() / 1000000 + " " + java.time.LocalTime.now().withNano(0));
            // kým sa svet nahráva, pozerá sa do neba, nech kreslenie neberie výkon výrobe sveta
            if (view != null && ready == up) { up = !ready; camera(mc, up ? new String[] {view[0], view[1], view[2], view[0], "" + (Double.parseDouble(view[1]) + 9), view[2]} : view); }
            if (ready) patience = Math.min(patience, 900);
            // hneď po otočení hra ešte nevie, čo má kresliť, a hlási hotovo; platí až tri sekundy po sebe
            steady = ready && mc.levelRenderer.hasRenderedAllSections() ? steady + 1 : 0;
            if (steady < 60 && patience-- > 0) return;
            steady = 0;
            near = null;
            wait = 8;
            return;
        }
        List<String> all;
        try { all = Files.readAllLines(dir.resolve("cmd.txt")); } catch (IOException e) { return; }
        while (line < all.size()) {
            String text = all.get(line++).trim();
            if (text.equals("koniec")) { mc.stop(); return; }
            String[] a = text.split(" ", 2);
            if (a.length < 2) continue;
            String[] b = a[1].split(" ");
            var server = mc.getSingleplayerServer();
            try {
                switch (a[0]) {
                    case "cmd" -> server.execute(() -> {
                        var src = new net.minecraft.commands.CommandSource() {
                            public void sendSystemMessage(net.minecraft.network.chat.Component c) { log(a[1] + " => " + c.getString()); }
                            public boolean acceptsSuccess() { return true; }
                            public boolean acceptsFailure() { return true; }
                            public boolean shouldInformAdmins() { return false; }
                        };
                        server.getCommands().performPrefixedCommand(player(server).createCommandSourceStack().withSource(src).withPermission(net.minecraft.server.permissions.PermissionSet.ALL_PERMISSIONS), a[1]);
                    });
                    case "vyska" -> server.execute(() -> {
                        var l = player(server).level();
                        int x = Integer.parseInt(b[0]), z = Integer.parseInt(b[1]);
                        l.getChunk(new BlockPos(x, 0, z));
                        log("vyska " + x + " " + z + " = " + l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + " " + l.getBiome(new BlockPos(x, l.getSeaLevel() + 20, z)).getRegisteredName());
                    });
                    case "kde" -> server.execute(() -> { var q = player(server); log("kde " + b[0] + " " + q.getBlockX() + " " + q.getBlockY() + " " + q.getBlockZ() + " " + q.getDirection().getName()); });
                    case "cakaj" -> { near = new int[] {Integer.parseInt(b[0]) >> 4, Integer.parseInt(b[1]) >> 4, Integer.parseInt(b[2])}; patience = 2400; return; }
                    case "stavba" -> server.execute(() -> {
                        var s = sk.realms.world.WorldCommand.find(player(server).level(), player(server).blockPosition(), b[0]);
                        log("stavba " + b[0] + " " + (s == null ? "nie je" : s.box().minX() + " " + s.box().minY() + " " + s.box().minZ() + " " + s.box().maxX() + " " + s.box().maxY() + " " + s.box().maxZ() + " " + s.front().getName()));
                    });
                    // vladca <druh> <vzdialenosť> <výška>: kamera na najvoľnejšiu stranu od najbližšej postavy druhu
                    case "vladca" -> {
                        var me = mc.player.position();
                        net.minecraft.world.entity.Entity king = null;
                        for (var q : mc.level.entitiesForRendering())
                            if (net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(q.getType()).getPath().equals(b[0]) && (king == null || q.distanceToSqr(me) < king.distanceToSqr(me))) king = q;
                        if (king == null) { log("vladca " + b[0] + " nie je"); continue; }
                        Vec3 eye = king.getEyePosition();
                        double far = Double.parseDouble(b[1]), up = Double.parseDouble(b[2]), best = -1;
                        Vec3 from = eye;
                        for (int i = 0; i < 24; i++) {
                            double r = Math.toRadians(king.getYRot() + 90 + i * 15);
                            Vec3 to = eye.add(Math.cos(r) * far, up, Math.sin(r) * far);
                            var hit = mc.level.clip(new net.minecraft.world.level.ClipContext(eye, to, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player));
                            double free = hit.getLocation().distanceTo(eye) - (i <= 3 || i >= 21 ? 0 : 3);
                            if (free > best + 0.5) { best = free; from = eye.add(hit.getLocation().subtract(eye).scale(0.94)); }
                        }
                        view = new String[] {"" + from.x, "" + from.y, "" + from.z, "" + eye.x, "" + (eye.y + 0.5), "" + eye.z};
                        up(mc);
                        var id = king.getUUID();
                        float yaw = (float) Math.toDegrees(Math.atan2(-(from.x - eye.x), from.z - eye.z));
                        server.execute(() -> {
                            if (player(server).level().getEntity(id) instanceof net.minecraft.world.entity.Mob m) {
                                m.setNoAi(true);
                                m.snapTo(m.getX(), m.getY(), m.getZ(), yaw, 0);
                                m.setYHeadRot(yaw);
                                m.setYBodyRot(yaw);
                            }
                        });
                        log("vladca " + b[0] + " volno " + best + " " + king.blockPosition().toShortString());
                    }
                    case "wait" -> { wait = Integer.parseInt(b[0]); return; }
                    case "fov" -> mc.options.fov().set(Integer.parseInt(b[0]));
                    case "dohlad" -> { mc.options.renderDistance().set(Integer.parseInt(b[0])); mc.options.broadcastOptions(); }
                    case "kam" -> { view = b; up = false; camera(mc, b); }
                    case "reload" -> { mc.reloadResourcePacks(); wait = 200; return; }
                    case "shot" -> {
                        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> {
                            try (NativeImage img = image) {
                                Files.createDirectories(dir.resolve("foto"));
                                img.writeToFile(dir.resolve("foto/" + b[0] + ".png"));
                                log("shot " + b[0]);
                            } catch (IOException e) { log("chyba " + e); }
                        });
                        wait = 2;
                        return;
                    }
                    default -> { }
                }
            } catch (RuntimeException e) { log("chyba " + text + " " + e); }
        }
    }

    private synchronized void log(String s) {
        try { Files.writeString(dir.resolve("out.txt"), s + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND); } catch (IOException ignored) { }
    }
}
