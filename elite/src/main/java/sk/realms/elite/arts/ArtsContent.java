package sk.realms.elite.arts;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.elite.RealmsElite;

/** Jediná vec, ktorú činy členov naozaj postavia do sveta: múry bludiska. Do sveta sa neukladajú. */
public final class ArtsContent {
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(RealmsElite.MODID);
    public static final DeferredHolder<EntityType<?>, EntityType<MazeWall>> MAZE_WALL = ENTITIES.registerEntityType("maze_wall", MazeWall::new, MobCategory.MISC,
            b -> b.sized(MazeWall.THICK, MazeWall.HIGH).clientTrackingRange(6).updateInterval(20).noSave().noSummon().fireImmune().noLootTable());

    private ArtsContent() {
    }

    public static void register(IEventBus modBus) { ENTITIES.register(modBus); }
}
