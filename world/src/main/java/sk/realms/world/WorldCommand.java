package sk.realms.world;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import sk.realms.world.gen.Lands.Land;

/** /narod &lt;meno&gt; [dungeon]: prenesie hráča k najbližšiemu mestu alebo dungeonu národa, aby sa dal svet hneď obzrieť. */
final class WorldCommand {
    private WorldCommand() {
    }

    static void register(RegisterCommandsEvent e) {
        var names = java.util.Arrays.stream(Land.values()).map(Land::key).toList();
        e.getDispatcher().register(Commands.literal("narod").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.argument("meno", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(names, b))
                        .executes(c -> go(c.getSource(), StringArgumentType.getString(c, "meno") + "_city"))
                        .then(Commands.literal("dungeon").executes(c -> go(c.getSource(), StringArgumentType.getString(c, "meno") + "_dungeon")))));
    }

    private static int go(net.minecraft.commands.CommandSourceStack src, String name) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var p = src.getPlayerOrException();
        var level = src.getLevel();
        var holder = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(ResourceKey.create(Registries.STRUCTURE, RealmsWorld.id(name)));
        var found = holder.isEmpty() ? null : level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder.get()), p.blockPosition(), 100, false);
        if (found == null) {
            src.sendFailure(Component.translatable("realms_world.go.none"));
            return 0;
        }
        BlockPos at = found.getFirst();
        level.getChunk(at);
        p.teleportTo(at.getX() + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()) + 1, at.getZ() + 0.5);
        src.sendSuccess(() -> Component.translatable("realms_world.go.done", at.getX(), at.getZ()), false);
        return 1;
    }
}
