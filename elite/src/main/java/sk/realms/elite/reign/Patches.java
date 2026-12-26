package sk.realms.elite.reign;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import sk.realms.economy.world.VaultService;
import sk.realms.elite.core.Reign.Patch;
import sk.realms.elite.core.Reign.Servant;

/**
 * Bloky, ktoré akuma zmení len na čas: hradby, klietka, zhasnuté svetlá, prekreslený dom. Pôvodný blok sa pamätá v zázname a vráti
 * sa sám, keď čas uplynie alebo akuma skončí. Bloky s obsahom (truhlice, obchody) sa nikdy nemenia.
 */
final class Patches {
    /** Najviac toľko zmenených blokov naraz. */
    static final int LIMIT = 2400;
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_ON_PLACE;

    private Patches() {
    }

    /** Zmení blok na {@code seconds} sekúnd, 0 = kým akuma neskončí. */
    static boolean put(ServerLevel level, Servant s, BlockPos at, BlockState to, int seconds) {
        List<Patch> all = ReignService.reign(level.getServer()).patches;
        BlockState was = level.getBlockState(at);
        if (all.size() >= LIMIT || was == to || !level.isLoaded(at) || level.isOutsideBuildHeight(at) || level.getBlockEntity(at) != null || !was.isAir() && was.getDestroySpeed(level, at) < 0 || VaultService.shielded(level, at)) return false;
        String key = ReignService.id(level);
        for (Patch p : all) if (p.at == at.asLong() && p.level.equals(key)) return false;
        Patch p = new Patch();
        p.level = key;
        p.at = at.asLong();
        p.was = BlockStateParser.serialize(was);
        p.now = BuiltInRegistries.BLOCK.getKey(to.getBlock()).toString();
        p.by = s.id;
        p.until = seconds <= 0 ? -1 : level.getGameTime() + seconds * 20L;
        all.add(p);
        level.setBlock(at, to, QUIET);
        ReignService.dirty(level.getServer());
        return true;
    }

    /** Všetko, čo zmenil tento akuma, sa má vrátiť hneď, ako sa dá. */
    static void clear(MinecraftServer server, int servant) { for (Patch p : ReignService.reign(server).patches) if (p.by == servant) p.until = 0; }

    static boolean any(MinecraftServer server, int servant) { return ReignService.reign(server).patches.stream().anyMatch(p -> p.by == servant && p.until != 0); }

    /** Desaťkrát za sekundu sa nič nedeje, vracia sa dvakrát za sekundu; nenačítané miesta počkajú. */
    static void tick(MinecraftServer server) {
        List<Patch> all = ReignService.reign(server).patches;
        if (all.isEmpty() || server.getTickCount() % 10 != 0) return;
        List<Patch> back = new ArrayList<>();
        for (Patch p : all) {
            ServerLevel level = p.until < 0 && ReignService.reign(server).servant(p.by) != null ? null : ReignService.level(server, p.level);
            if (level == null || p.until > level.getGameTime() || !level.isLoaded(BlockPos.of(p.at))) continue;
            if (back.size() < 400 && restore(level, p)) back.add(p);
        }
        if (back.isEmpty()) return;
        all.removeAll(new java.util.HashSet<>(back));
        ReignService.dirty(server);
    }

    private static boolean restore(ServerLevel level, Patch p) {
        BlockPos at = BlockPos.of(p.at);
        BlockState now = level.getBlockState(at);
        // Kto medzitým na tom mieste niečo postavil, tomu to ostane.
        if (!BuiltInRegistries.BLOCK.getKey(now.getBlock()).toString().equals(p.now) && !now.isAir()) return true;
        BlockState was;
        try {
            was = BlockStateParser.parseForBlock(level.registryAccess().lookupOrThrow(Registries.BLOCK), p.was, false).blockState();
        } catch (CommandSyntaxException e) {
            return true;
        }
        if (now.isAir() && !p.now.equals("minecraft:air") && was.isAir()) return true;
        var shape = was.getCollisionShape(level, at);
        if (!shape.isEmpty() && !level.getEntitiesOfClass(LivingEntity.class, shape.bounds().move(at), x -> x.isAlive() && !x.isSpectator()).isEmpty()) return false;
        level.setBlock(at, was, Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        return true;
    }

    /** Náhodné poradie, aby sa mesto menilo na preskáčku. */
    static List<BlockPos> shuffled(List<BlockPos> all, ServerLevel level) {
        Collections.shuffle(all, new java.util.Random(level.getRandom().nextLong()));
        return all;
    }
}
