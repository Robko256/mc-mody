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
 * Čo si postavil alebo zbúral, ostáva; obsah starého trezora sa presunie do knižnice novej rezidencie.
 */
public final class IslandUpgrade {
    static final int VERSION = 5;
    private static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome> COURT = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, AstralService.ASTRAL.identifier());
    /** Spodný rad políc v knižnici rezidencie; sem ide obsah starého trezora. */
    private static final BlockPos SHELVES = new BlockPos(-15, 123, -34);
    private static final int WIDTH = 9;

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

    /** Pre testy: prerobí kus sveta, ako keby ho hráč práve načítal. */
    public static int review(ServerLevel level, LevelChunk chunk) { return upgrade(level, chunk); }

    static int upgrade(ServerLevel level, LevelChunk chunk) {
        int old = chunk.getExistingData(AstralContent.ISLAND_VERSION).orElse(1);
        if (old >= VERSION) return 0;
        chunk.setData(AstralContent.ISLAND_VERSION, VERSION);
        ChunkPos at = chunk.getPos();
        // Vo viráriu starého sídla bolo iné svetlo; teraz je tam len nebo Dvora.
        if (at.x() == 4 || at.x() == 5) {
            var sky = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME).getOrThrow(COURT);
            chunk.fillBiomesFromNoise((x, y, z, sampler) -> sky, net.minecraft.world.level.biome.Climate.empty());
            chunk.markUnsaved();
            level.getChunkSource().chunkMap.resendBiomesForChunks(java.util.List.of(chunk));
        }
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
            if (level.getBlockEntity(pos) instanceof AstralBlocks.VaultEntity vault && !move(level, vault)) continue;
            level.setBlock(pos, Block.updateFromNeighbourShapes(to, level, pos), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            changed++;
        }
        return changed;
    }

    /** {@code false} = nie všetko sa zmestilo, trezor preto ostane stáť. */
    private static boolean move(ServerLevel level, AstralBlocks.VaultEntity vault) {
        if (vault.isEmpty()) return true;
        for (int i = 0; i < vault.getContainerSize(); i++) {
            var left = vault.removeItemNoUpdate(i);
            // Regál môže byť v kuse, ktorý sa ešte neprerobil; getBlockEntity ho načíta a prerobí sa až po ňom.
            for (int x = 0; x < WIDTH && !left.isEmpty(); x++) for (int y = 0; y < 3 && !left.isEmpty(); y++) {
                BlockPos at = SHELVES.offset(x, y, 0);
                if (level.getChunkAt(at).getExistingData(AstralContent.ISLAND_VERSION).orElse(1) < VERSION) upgrade(level, level.getChunkAt(at));
                if (!(level.getBlockEntity(at) instanceof sk.realms.elite.home.StoreEntity shelf)) continue;
                for (int n = 0; n < shelf.getContainerSize() && !left.isEmpty(); n++) if (shelf.getItem(n).isEmpty()) {
                    shelf.setItem(n, left);
                    left = net.minecraft.world.item.ItemStack.EMPTY;
                }
            }
            if (!left.isEmpty()) {
                vault.setItem(i, left);
                return false;
            }
        }
        for (var p : level.players()) if (sk.realms.elite.world.EliteService.founder(p)) p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("realms_elite.astral.moved"));
        return true;
    }

    private static BlockState at(AstralGenerator.Island island, byte[] data, int n) { return island.palette()[data == null ? 0 : (data[2 * n] & 255) << 8 | data[2 * n + 1] & 255]; }
}
