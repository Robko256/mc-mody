package sk.realms.economy.dev;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.content.PanelBlock;

/**
 * Každý blok REALMS zložený z viacerých kociek (pult, lis, tabuľa, stánok…) sa položí skutočným predmetom a rozbije za každú časť
 * všetkými spôsobmi. Vždy smie padnúť najviac jeden kus a nesmie ostať žiadna časť. Test nemá zoznam blokov, takže sám pokryje aj
 * nové bloky všetkých modov, ktoré sú pri behu načítané.
 */
final class OneDrop {
    private enum Way { SURVIVAL, CREATIVE, BROKEN, BLAST, FLOOR }

    private OneDrop() {
    }

    /** Ďaleko od ostatných testov: medzi blokmi sú radnice a iné bloky, ktoré si zaberajú územie. */
    static void run(GameTestHelper helper) {
        BlockPos o = helper.absolutePos(new BlockPos(6, 40, 6)).offset(20_000, 0, 0);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) helper.getLevel().setChunkForced((o.getX() >> 4) + x, (o.getZ() >> 4) + z, true);
        helper.runAfterDelay(40, () -> check(helper, o));
    }

    private static void check(GameTestHelper helper, BlockPos o) {
        ServerLevel level = helper.getLevel();
        // Skúšobný hráč z GameTestu sa stále tvári ako tvorivý, preto falošný hráč.
        ServerPlayer p = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes("one-drop".getBytes()), "OneDrop"));
        List<String> bad = new ArrayList<>(), checked = new ArrayList<>(), refused = new ArrayList<>();
        for (Block b : BuiltInRegistries.BLOCK) {
            var id = BuiltInRegistries.BLOCK.getKey(b);
            if (!id.getNamespace().startsWith("realms_") || !(b.asItem() instanceof BlockItem item)) continue;
            List<BlockPos> parts = place(level, p, b, item, o);
            if (parts.isEmpty()) {
                refused.add(id.toString());
                continue;
            }
            if (parts.size() == 1) continue;
            checked.add(id.getPath() + "×" + parts.size());
            for (int i = 0; i < parts.size(); i++) for (Way way : Way.values()) {
                if (place(level, p, b, item, o).size() != parts.size()) {
                    bad.add(id + " sa znova nepoložil celý");
                    break;
                }
                BlockPos at = parts.get(i);
                if (way == Way.FLOOR && level.getBlockState(at.below()).isAir()) continue;
                destroy(level, p, at, way);
                int left = 0, n = 0;
                for (BlockPos q : around(o)) if (level.getBlockState(q).is(b)) left++;
                for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, area(o))) if (e.getItem().is(b.asItem())) n += e.getItem().getCount();
                boolean stays = (way == Way.FLOOR || way == Way.BLAST) && left == parts.size() && n == 0;
                boolean fine = stays || left == 0 && (way == Way.SURVIVAL ? n == 1 : way == Way.CREATIVE ? n == 0 : n <= 1);
                if (!fine) bad.add(id + " časť " + i + " " + way + ": kusov " + n + ", ostalo častí " + left);
            }
        }
        clear(level, o);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setChunkForced((o.getX() >> 4) + x, (o.getZ() >> 4) + z, false);
        RealmsEconomy.LOGGER.info("[one-drop] skontrolované {}: {}", checked.size(), checked);
        RealmsEconomy.LOGGER.info("[one-drop] nepoložené: {}", refused);
        bad.forEach(x -> RealmsEconomy.LOGGER.error("[one-drop] {}", x));
        helper.assertTrue(checked.size() >= 10, "Skontrolovalo sa málo blokov: " + checked);
        helper.assertTrue(bad.isEmpty(), bad.size() + " chýb, napr. " + (bad.isEmpty() ? "" : bad.getFirst()));
        helper.succeed();
    }

    private static void destroy(ServerLevel level, ServerPlayer p, BlockPos at, Way way) {
        p.setGameMode(way == Way.CREATIVE ? GameType.CREATIVE : GameType.SURVIVAL);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(level.getBlockState(at).is(net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE) ? Items.NETHERITE_AXE : Items.NETHERITE_PICKAXE));
        switch (way) {
            case SURVIVAL, CREATIVE -> p.gameMode.destroyBlock(at);
            case BROKEN -> level.destroyBlock(at, true);
            case BLAST -> level.explode(null, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 12, Level.ExplosionInteraction.TNT);
            case FLOOR -> level.destroyBlock(at.below(), false);
        }
    }

    /** Vyčistí miesto a položí blok ako hráč; vráti pozície všetkých jeho častí. */
    private static List<BlockPos> place(ServerLevel level, ServerPlayer p, Block b, BlockItem item, BlockPos o) {
        clear(level, o);
        p.setGameMode(GameType.CREATIVE);
        p.setPos(o.getX() + 0.5, o.getY(), o.getZ() + 3.5);
        p.setYRot(180);
        p.setXRot(20);
        ItemStack stack = new ItemStack(b);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        if (b instanceof PanelBlock panel) PanelBlock.placeAt(level, panel, o, Direction.SOUTH);
        else item.place(new BlockPlaceContext(p, InteractionHand.MAIN_HAND, stack, new BlockHitResult(Vec3.atBottomCenterOf(o), Direction.UP, o.below(), false)));
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos q : around(o)) if (level.getBlockState(q).is(b)) out.add(q.immutable());
        return out;
    }

    private static Iterable<BlockPos> around(BlockPos o) { return BlockPos.betweenClosed(o.offset(-5, 0, -5), o.offset(5, 6, 5)); }

    private static AABB area(BlockPos o) { return new AABB(o).inflate(30); }

    private static void clear(ServerLevel level, BlockPos o) {
        BlockState air = Blocks.AIR.defaultBlockState(), floor = Blocks.OBSIDIAN.defaultBlockState();
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
        for (BlockPos q : BlockPos.betweenClosed(o.offset(-6, -1, -6), o.offset(6, 7, 6))) {
            BlockState want = q.getY() < o.getY() ? floor : air;
            if (level.getBlockState(q) != want) level.setBlock(q, want, flags);
        }
        level.getEntitiesOfClass(ItemEntity.class, area(o)).forEach(ItemEntity::discard);
    }
}
