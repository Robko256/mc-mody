package sk.realms.elite.content;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.menu.EliteMenu;
import sk.realms.elite.world.InsectEntity;

/** Tvory, predmety, častice a okno modu Elite. */
public final class EliteContent {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsElite.MODID);
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(RealmsElite.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsElite.MODID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, RealmsElite.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RealmsElite.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<InsectEntity>> MOTH = insect("moth");
    public static final DeferredHolder<EntityType<?>, EntityType<InsectEntity>> BUTTERFLY = insect("butterfly");
    /** Hniezdo chovu (vajíčko, húsenica, kukla) a obraz človeka v spojení; oboje vytvára server a do sveta sa neukladá. */
    public static final DeferredHolder<EntityType<?>, EntityType<sk.realms.elite.astral.BroodEntity>> BROOD = ENTITIES.registerEntityType("brood", sk.realms.elite.astral.BroodEntity::new, MobCategory.MISC, b -> b.sized(1.3F, 1.7F).clientTrackingRange(6).updateInterval(20).noSave().noSummon().fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<sk.realms.elite.astral.EchoEntity>> ECHO = ENTITIES.registerEntityType("echo", sk.realms.elite.astral.EchoEntity::new, MobCategory.MISC, b -> b.sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(6).updateInterval(3).noSave().noSummon().fireImmune());
    public static final DeferredHolder<MenuType<?>, MenuType<sk.realms.elite.astral.MeetingMenu>> MEETING = MENUS.register("meeting", () -> new MenuType<>((id, inv) -> new sk.realms.elite.astral.MeetingMenu(id), FeatureFlags.VANILLA_SET));
    public static final DeferredItem<CaneItem> CANE = ITEMS.registerItem("cane", CaneItem::new, p -> p.stacksTo(1).rarity(Rarity.EPIC));
    public static final DeferredItem<FanItem> FAN = ITEMS.registerItem("fan", FanItem::new, p -> p.stacksTo(1).rarity(Rarity.EPIC));
    /** Prsteň, ktorý sa zhmotní, keď pierko nemá do čoho vletieť. */
    public static final DeferredItem<net.minecraft.world.item.Item> RING = ITEMS.registerItem("ring", net.minecraft.world.item.Item::new, p -> p.stacksTo(1).rarity(Rarity.RARE));
    public static final DeferredItem<KeepsakeItem> KEEPSAKE = ITEMS.registerItem("keepsake", KeepsakeItem::new, p -> p.stacksTo(1));
    public static final DeferredHolder<MenuType<?>, MenuType<EliteMenu>> MENU = MENUS.register("founder", () -> new MenuType<>((id, inv) -> new EliteMenu(id), FeatureFlags.VANILLA_SET));
    /** Častice kŕdľa pri premene; ich pohyb riadi klient (client/Swarm). */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SWARM_MOTH = PARTICLES.register("swarm_moth", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SWARM_BUTTERFLY = PARTICLES.register("swarm_butterfly", () -> new SimpleParticleType(true));
    /** Žiara, iskry, závoj a znak na zemi pri premene. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SWARM_FX = PARTICLES.register("swarm_fx", () -> new SimpleParticleType(true));
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("elite", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.realms_elite.elite")).icon(() -> CANE.get().getDefaultInstance())
            .displayItems((params, out) -> {
                out.accept(CANE.get());
                out.accept(FAN.get());
                sk.realms.elite.astral.AstralContent.ITEMIZED.forEach(b -> out.accept(b.get()));
            }).build());

    private EliteContent() {
    }

    private static DeferredHolder<EntityType<?>, EntityType<InsectEntity>> insect(String name) {
        return ENTITIES.registerEntityType(name, InsectEntity::new, MobCategory.AMBIENT, b -> b.sized(0.4F, 0.3F).eyeHeight(0.15F).clientTrackingRange(6));
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        MENUS.register(modBus);
        PARTICLES.register(modBus);
        TABS.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> {
            e.put(MOTH.get(), InsectEntity.attributes().build());
            e.put(BUTTERFLY.get(), InsectEntity.attributes().build());
            e.put(ECHO.get(), net.minecraft.world.entity.npc.villager.Villager.createAttributes().build());
        });
        modBus.addListener(RegisterSpawnPlacementsEvent.class, e -> {
            for (var type : java.util.List.of(MOTH, BUTTERFLY)) e.register(type.get(), net.minecraft.world.entity.SpawnPlacementTypes.NO_RESTRICTIONS,
                    net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, InsectEntity::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        });
    }
}
