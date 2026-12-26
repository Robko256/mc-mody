package sk.realms.elite.astral;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.ChunkEvent;

/**
 * Staré svety dostanú prerobené sídlo: v kuse sveta zo staršej verzie sa vymenia len kocky, na ktoré zakladateľ nesiahol.
 * Čo si postavil alebo zbúral, ostáva, a rovnako trezor aj s obsahom.
 */
final class IslandUpgrade {
    static final int VERSION = 4;

    private IslandUpgrade() { }

    static void register(IEventBus bus) {
        bus.addListener(ChunkEvent.Load.class, e -> {
            if (!(e.getLevel() instanceof ServerLevel level) || level.dimension() != AstralService.ASTRAL || !(e.getChunk() instanceof LevelChunk chunk)) return;
            if (chunk.getExistingData(AstralContent.ISLAND_VERSION).orElse(1) >= VERSION) return;
            // Počas načítania sa svet meniť nesmie, preto až v ďalšom chode servera.
            MinecraftServer server = level.getServer();
            ChunkPos at = chunk.getPos();
            server.execute(() -> {
                if (level.getChunkSource().getChunkNow(at.x(), at.z()) instanceof LevelChunk now) upgrade(level, now);
            });
        });
    }

    static int upgrade(ServerLevel level, LevelChunk chunk) {
        int old = chunk.getExistingData(AstralContent.ISLAND_VERSION).orElse(1);
        if (old >= VERSION) return 0;
        chunk.setData(AstralContent.ISLAND_VERSION, VERSION);
        if (AstralGenerator.vivarium(chunk, level.registryAccess())) {
            chunk.markUnsaved();
            level.getChunkSource().chunkMap.resendBiomesForChunks(java.util.List.of(chunk));
        }
        ChunkPos at = chunk.getPos();
        AstralGenerator.Island was = AstralGenerator.Island.get("island_" + old), now = AstralGenerator.Island.get("island");
        byte[] a = was.chunk(at.x(), at.z()), b = now.chunk(at.x(), at.z());
        if (a == null && b == null) return 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int changed = 0;
        for (int n = 0; n < now.height() * 256; n++) {
            BlockState from = at(was, a, n), to = at(now, b, n);
            if (from == to) continue;
            pos.set(at.getMinBlockX() + (n & 15), now.minY() + (n >> 8), at.getMinBlockZ() + (n >> 4 & 15));
            // Tvar plotov a schodov sa po postavení prispôsobil susedom, preto sa porovnáva druh kocky.
            if (chunk.getBlockState(pos).getBlock() != from.getBlock()) continue;
            level.setBlock(pos, Block.updateFromNeighbourShapes(to, level, pos), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            changed++;
        }
        return changed;
    }

    private static BlockState at(AstralGenerator.Island island, byte[] data, int n) { return island.palette()[data == null ? 0 : (data[2 * n] & 255) << 8 | data[2 * n + 1] & 255]; }
}
