package sk.realms.elite.phantom;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.elite.RealmsElite;

/** Prízrakove preludy (nikdy sa neukladajú do sveta) a jeho okno. Žiadny predmet nepotrebuje. */
public final class PhantomContent {
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(RealmsElite.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsElite.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<Figment>> FIGMENT = ENTITIES.registerEntityType("figment", Figment::new, MobCategory.MISC,
            b -> b.sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(8).updateInterval(2).noSave().noSummon().noLootTable());
    public static final DeferredHolder<EntityType<?>, EntityType<FalseArmy>> ARMY = ENTITIES.registerEntityType("false_army", FalseArmy::new, MobCategory.MISC,
            b -> b.sized(1, 1).clientTrackingRange(8).updateInterval(20).noSave().noSummon().fireImmune().noLootTable());
    public static final DeferredHolder<EntityType<?>, EntityType<FalseWall>> WALL = ENTITIES.registerEntityType("false_wall", FalseWall::new, MobCategory.MISC,
            b -> b.sized(1, 1).clientTrackingRange(8).updateInterval(20).noSave().noSummon().fireImmune().noLootTable());
    public static final DeferredHolder<MenuType<?>, MenuType<PhantomMenu>> MENU = MENUS.register("phantom", () -> new MenuType<>((id, inv) -> new PhantomMenu(id), FeatureFlags.VANILLA_SET));

    private PhantomContent() {
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> e.put(FIGMENT.get(), Figment.attributes().build()));
    }
}
