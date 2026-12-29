package sk.realms.world;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.world.gen.Lands.Land;

/** /narod &lt;meno&gt; [dungeon]: prenesie hráča k najbližšiemu mestu alebo dungeonu národa, aby sa dal svet hneď obzrieť. */
public final class WorldCommand {
    private WorldCommand() {
    }

    static void register(RegisterCommandsEvent e) {
        var names = java.util.Arrays.stream(Land.values()).map(Land::key).toList();
        e.getDispatcher().register(Commands.literal("narod").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.argument("meno", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(names, b))
                        .executes(c -> go(c.getSource(), StringArgumentType.getString(c, "meno") + "_city"))
                        .then(Commands.literal("dungeon").executes(c -> go(c.getSource(), StringArgumentType.getString(c, "meno") + "_dungeon")))));
    }

    /** Kde stojí najbližšia stavba a ktorým smerom má vchod (v pláne je predok na juhu a otáča sa so stavbou). */
    public record Spot(BoundingBox box, Direction front) { }

    public static @Nullable Spot find(ServerLevel level, BlockPos from, String name) {
        var holder = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(ResourceKey.create(Registries.STRUCTURE, RealmsWorld.id(name)));
        var found = holder.isEmpty() ? null : level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder.get()), from, 100, false);
        var start = found == null ? null : level.getChunk(found.getFirst()).getStartForStructure(holder.get().value());
        if (start == null || !start.isValid()) return null;
        return new Spot(start.getBoundingBox(), start.getPieces().getFirst() instanceof PoolElementStructurePiece piece ? piece.getRotation().rotate(Direction.SOUTH) : Direction.SOUTH);
    }

    private static int go(net.minecraft.commands.CommandSourceStack src, String name) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var p = src.getPlayerOrException();
        var level = src.getLevel();
        Spot spot = find(level, p.blockPosition(), name);
        if (spot == null) {
            src.sendFailure(Component.translatable("realms_world.go.none"));
            return 0;
        }
        BlockPos mid = spot.box().getCenter();
        BlockPos at = mid.relative(spot.front(), (spot.front().getAxis() == Direction.Axis.X ? spot.box().getXSpan() : spot.box().getZSpan()) / 2 + 8);
        level.getChunk(at);
        p.teleportTo(level, at.getX() + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) + 1, at.getZ() + 0.5, java.util.Set.of(), spot.front().getOpposite().toYRot(), 0, true);
        src.sendSuccess(() -> Component.translatable("realms_world.go.done", mid.getX(), mid.getZ()), false);
        return 1;
    }
}
