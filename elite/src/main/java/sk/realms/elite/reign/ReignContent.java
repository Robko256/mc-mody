package sk.realms.elite.reign;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.elite.RealmsElite;

/** Telá, predmety a okno Autority a Esencie. */
public final class ReignContent {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsElite.MODID);
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(RealmsElite.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsElite.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, RealmsElite.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<AnchorItem.Link>> LINK = COMPONENTS.registerComponentType("reign_link", b -> b.persistent(AnchorItem.Link.CODEC).networkSynchronized(AnchorItem.Link.STREAM));
    /** Cit vložený do veci (moc Relic): poradie emócie. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> RELIC = COMPONENTS.registerComponentType("relic", b -> b.persistent(com.mojang.serialization.Codec.INT).networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));
    public static final DeferredItem<AnchorItem> ULTRAKUMA = ITEMS.registerItem("ultrakuma", AnchorItem::new, p -> p.stacksTo(1).rarity(Rarity.EPIC));
    public static final DeferredItem<AnchorItem> AMOK = ITEMS.registerItem("amok", AnchorItem::new, p -> p.stacksTo(1).rarity(Rarity.EPIC));
    public static final DeferredHolder<EntityType<?>, EntityType<FormEntity>> AGENT = body("agent", 0.6F, 1.95F);
    public static final DeferredHolder<EntityType<?>, EntityType<FormEntity>> HUMAN = body("created_human", 0.6F, 1.95F);
    public static final DeferredHolder<EntityType<?>, EntityType<FormEntity>> GUARD = body("created_guard", 1.1F, 2.6F);
    public static final DeferredHolder<EntityType<?>, EntityType<FormEntity>> HOUND = body("created_hound", 0.9F, 1.25F);
    public static final DeferredHolder<EntityType<?>, EntityType<FormEntity>> RAVEN = body("created_raven", 0.7F, 0.9F);
    /** Zvonárova bublina okolo väzňa. */
    public static final DeferredHolder<EntityType<?>, EntityType<FormEntity>> BUBBLE = body("bubble", 0.1F, 0.1F);
    /** Pätnásť sentimonštier; Dvojník vlastné telo nemá, žije v tele toho, koho kopíruje. */
    public static final java.util.Map<sk.realms.elite.core.Senti, DeferredHolder<EntityType<?>, EntityType<FormEntity>>> SENTI = new java.util.EnumMap<>(sk.realms.elite.core.Senti.class);
    static {
        for (sk.realms.elite.core.Senti k : sk.realms.elite.core.Senti.values()) if (k != sk.realms.elite.core.Senti.DVOJNIK) SENTI.put(k, body("senti_" + k.key(), k.width, k.height));
    }
    public static final DeferredHolder<EntityType<?>, EntityType<FormEntity>> PEAFOWL = body("peafowl", 0.9F, 1.3F);
    public static final DeferredHolder<MenuType<?>, MenuType<ReignMenu>> MENU = MENUS.register("reign", () -> new MenuType<>((id, inv) -> new ReignMenu(id), FeatureFlags.VANILLA_SET));

    private ReignContent() {
    }

    private static DeferredHolder<EntityType<?>, EntityType<FormEntity>> body(String name, float w, float h) {
        return ENTITIES.registerEntityType(name, FormEntity::new, MobCategory.MISC, b -> b.sized(w, h).eyeHeight(h * 0.85F).clientTrackingRange(8).updateInterval(2).noSave().noSummon());
    }

    public static EntityType<FormEntity> type(sk.realms.elite.core.Reign.Servant s) {
        if (s.senti > 0) return SENTI.get(s.monster()).get();
        return (!s.being ? AGENT : switch (s.body()) {
            case HUMAN -> HUMAN;
            case GUARD -> GUARD;
            case HOUND -> HOUND;
            case RAVEN -> RAVEN;
        }).get();
    }

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> {
            for (var t : java.util.List.of(AGENT, HUMAN, GUARD, HOUND, RAVEN, BUBBLE, PEAFOWL)) e.put(t.get(), FormEntity.attributes().build());
            for (var t : SENTI.values()) e.put(t.get(), FormEntity.attributes().build());
        });
    }
}
