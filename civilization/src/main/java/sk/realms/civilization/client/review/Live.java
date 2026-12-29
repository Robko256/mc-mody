package sk.realms.civilization.client.review;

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
 * Živé fotenie sveta, len pre vývoj (REVIEW_SCENE=ziva, tools/review/ziva.sh): riadky pribúdajú do cmd.txt a klient ich hneď vykoná, výpis ide do out.txt.
 * V bežnej hre sa nespustí, lebo chýba vlastnosť realms.review.civilization.
 */
public final class Live {
    private final Path dir;
    private final List<net.minecraft.world.entity.Entity> folk = new java.util.ArrayList<>();
    private int line, wait, ticks, phase;

    private Live(Path dir) { this.dir = dir; }

    public static void initIfEnabled() {
        String out = System.getProperty("realms.review.civilization"), dir = System.getenv("SVET_DIR");
        if (out == null || dir == null) return;
        sk.realms.civilization.world.FirstTown.auto = false;
        Live live = new Live(Path.of(dir));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> live.tick(Minecraft.getInstance()));
    }

    private void tick(Minecraft mc) {
        ticks++;
        if (phase == 0) {
            if (mc.getOverlay() != null || mc.screen == null || mc.level != null || ticks < 40) return;
            phase = 1;
            mc.options.onboardAccessibility = false;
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
                    // plan <súbor> <x> <y> <z>: riadky P/B ako v plánoch stavieb; stavy ostanú presne podľa súboru.
                    case "plan" -> server.execute(() -> {
                        try {
                            plan(player(server).level(), Files.readAllLines(Path.of(b[0])), new BlockPos(Integer.parseInt(b[1]), Integer.parseInt(b[2]), Integer.parseInt(b[3])));
                        } catch (IOException | com.mojang.brigadier.exceptions.CommandSyntaxException e) { log("chyba " + e); }
                    });
                    // clovek <x> <y> <z> <otočenie> <číslo podoby> <vek> <práca> <f|m>: nehybná postava na strane klienta.
                    case "clovek" -> {
                        var c = new sk.realms.civilization.world.CitizenEntity(sk.realms.civilization.content.CivContent.CITIZEN.get(), mc.level);
                        c.setId(900_000 + line);
                        c.pose(sk.realms.economy.people.Look.random(new java.util.Random(Integer.parseInt(b[4])), b[7].equals("f")), Integer.parseInt(b[5]), sk.realms.civilization.core.Job.of(b[6]));
                        float yaw = Float.parseFloat(b[3]);
                        c.setNoAi(true);
                        c.snapTo(Double.parseDouble(b[0]), Double.parseDouble(b[1]), Double.parseDouble(b[2]), yaw, 0);
                        c.setYBodyRot(yaw);
                        c.setYHeadRot(yaw);
                        c.yBodyRotO = c.yHeadRotO = yaw;
                        mc.level.addEntity(c);
                        folk.add(c);
                    }
                    case "bezludi" -> { folk.forEach(net.minecraft.world.entity.Entity::discard); folk.clear(); }
                    case "wait" -> { wait = Integer.parseInt(b[0]); return; }
                    case "fov" -> mc.options.fov().set(Integer.parseInt(b[0]));
                    case "dohlad" -> mc.options.renderDistance().set(Integer.parseInt(b[0]));
                    case "kam" -> camera(mc, b);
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

    private void plan(net.minecraft.server.level.ServerLevel l, List<String> lines, BlockPos at) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var pal = new java.util.ArrayList<net.minecraft.world.level.block.state.BlockState>();
        int n = 0;
        for (String s : lines) {
            if (s.startsWith("P ")) pal.add(net.minecraft.commands.arguments.blocks.BlockStateParser.parseForBlock(l.holderLookup(net.minecraft.core.registries.Registries.BLOCK), s.substring(2), false).blockState());
            else if (s.startsWith("B ")) {
                String[] a = s.split(" ");
                for (int i = 0; i < Integer.parseInt(a[4]); i++, n++)
                    l.setBlock(at.offset(Integer.parseInt(a[1]) + i, Integer.parseInt(a[2]), Integer.parseInt(a[3])), pal.get(Integer.parseInt(a[5])), net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
            }
        }
        log("plan " + n);
    }

    private synchronized void log(String s) {
        try { Files.writeString(dir.resolve("out.txt"), s + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND); } catch (IOException ignored) { }
    }
}
