package sk.realms.elite.beast;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.beast.Beast.Breed;

/** Štyri druhy tvorov, puto svorky a okno Vládcu. */
public final class BeastContent {
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(RealmsElite.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsElite.MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, RealmsElite.MODID);

    public static final Map<Breed, DeferredHolder<EntityType<?>, EntityType<Beast>>> BEASTS = new EnumMap<>(Breed.class);
    public static final DeferredHolder<MenuType<?>, MenuType<BeastMenu>> MENU = MENUS.register("beastlord", () -> new MenuType<>((id, inv) -> new BeastMenu(id), FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Kin>> KIN = ATTACHMENTS.register("kin", () -> AttachmentType.builder(() -> new Kin(new UUID(0, 0), 0, 0)).serialize(Kin.CODEC).sync(Kin.STREAM).build());

    static {
        body(Breed.PAHREBNIK, 0.75F, 1.05F);
        body(Breed.SEPOTKA, 0.6F, 0.8F);
        body(Breed.PEROROZEC, 1.1F, 2.3F);
        body(Breed.BALVANEC, 1.5F, 1.75F);
    }

    private BeastContent() {
    }

    private static void body(Breed b, float w, float h) {
        BEASTS.put(b, ENTITIES.registerEntityType(b.key(), Beast::new, MobCategory.CREATURE, t -> {
            t.sized(w, h).eyeHeight(h * 0.85F).clientTrackingRange(10);
            return b == Breed.PAHREBNIK ? t.fireImmune() : t;
        }));
    }

    public static EntityType<Beast> type(Breed b) { return BEASTS.get(b).get(); }

    static Breed breed(EntityType<?> type) {
        for (var e : BEASTS.entrySet()) if (e.getValue().get() == type) return e.getKey();
        return Breed.PAHREBNIK;
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        MENUS.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> BEASTS.forEach((b, t) -> e.put(t.get(), Beast.attributes(b).build())));
        modBus.addListener(RegisterSpawnPlacementsEvent.class, e -> {
            for (var t : BEASTS.values()) e.register(t.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Beast::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        });
    }
}
