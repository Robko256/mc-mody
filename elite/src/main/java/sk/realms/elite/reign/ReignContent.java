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
import sk.realms.elite.core.Akuma;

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
    public static final DeferredHolder<EntityType<?>, EntityType<FormEntity>> HUMAN = body("created_human", 0.6F, 1.95F);
    public static final DeferredHolder<EntityType<?>, EntityType<FormEntity>> GUARD = body("created_guard", 1.1F, 2.6F);
    public static final DeferredHolder<EntityType<?>, EntityType<FormEntity>> HOUND = body("created_hound", 0.9F, 1.25F);
    public static final DeferredHolder<EntityType<?>, EntityType<FormEntity>> RAVEN = body("created_raven", 0.7F, 0.9F);
    /** Zvonárova bublina okolo väzňa. */
    public static final DeferredHolder<EntityType<?>, EntityType<FormEntity>> BUBBLE = body("bubble", 0.1F, 0.1F);
    /** Sedemnásť amokov; Sentidouble má v cudzej koži telo človeka. */
    public static final java.util.Map<sk.realms.elite.core.Senti, DeferredHolder<EntityType<?>, EntityType<AmokEntity>>> SENTI = new java.util.EnumMap<>(sk.realms.elite.core.Senti.class);
    static {
        for (sk.realms.elite.core.Senti k : sk.realms.elite.core.Senti.values()) SENTI.put(k, ENTITIES.registerEntityType("amok_" + k.key(), (type, level) -> new AmokEntity(type, level, k), MobCategory.MISC, b -> b.sized(k.width, k.height).eyeHeight(k.height * 0.85F).clientTrackingRange(10).updateInterval(2).noSave().noSummon()));
    }
    /** Dvadsaťosem akumov. */
    public static final java.util.Map<Akuma, DeferredHolder<EntityType<?>, EntityType<AkumaEntity>>> AKUMA = new java.util.EnumMap<>(Akuma.class);
    static {
        // Na telo, ktoré sa nedá uložiť, hra nepustí jazdca; páva preto neukladá až AkumaEntity.
        for (Akuma k : Akuma.values()) AKUMA.put(k, ENTITIES.registerEntityType("akuma_" + k.key(), (type, level) -> new AkumaEntity(type, level, k), MobCategory.MISC, b -> (k == Akuma.PAV ? b : b.noSave()).sized(k.width(), k.height()).eyeHeight(k.height() * 0.85F).passengerAttachments(k.height() * 0.86F).clientTrackingRange(10).updateInterval(2).noSummon()));
    }
    public static final DeferredHolder<EntityType<?>, EntityType<Echo>> ECHO = ENTITIES.registerEntityType("amok_echo", Echo::new, MobCategory.MISC, b -> b.sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(8).updateInterval(3).noSave().noSummon().fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<Prop>> PROP = ENTITIES.registerEntityType("amok_prop", Prop::new, MobCategory.MISC, b -> b.sized(0.9F, 0.9F).clientTrackingRange(10).updateInterval(20).noSave().noSummon().fireImmune());
    public static final DeferredItem<PortraitItem> PORTRAIT = ITEMS.registerItem("portrait", PortraitItem::new, p -> p.stacksTo(1).rarity(Rarity.RARE));
    public static final DeferredHolder<EntityType<?>, EntityType<FormEntity>> PEAFOWL = body("peafowl", 0.9F, 1.3F);
    public static final DeferredHolder<MenuType<?>, MenuType<ReignMenu>> MENU = MENUS.register("reign", () -> new MenuType<>((id, inv) -> new ReignMenu(id), FeatureFlags.VANILLA_SET));

    private ReignContent() {
    }

    private static DeferredHolder<EntityType<?>, EntityType<FormEntity>> body(String name, float w, float h) {
        return ENTITIES.registerEntityType(name, FormEntity::new, MobCategory.MISC, b -> b.sized(w, h).eyeHeight(h * 0.85F).clientTrackingRange(8).updateInterval(2).noSave().noSummon());
    }

    static sk.realms.elite.core.Senti kind(EntityType<?> type) {
        for (var e : SENTI.entrySet()) if (e.getValue().get() == type) return e.getKey();
        return sk.realms.elite.core.Senti.BUTLER;
    }

    static Akuma akuma(EntityType<?> type) {
        for (var e : AKUMA.entrySet()) if (e.getValue().get() == type) return e.getKey();
        return Akuma.VERBATIM;
    }

    public static EntityType<? extends FormEntity> type(sk.realms.elite.core.Reign.Servant s) {
        if (s.is(sk.realms.elite.core.Senti.SENTIDOUBLE) && !s.told.isEmpty()) return HUMAN.get();
        if (s.senti > 0) return SENTI.get(s.monster()).get();
        if (s.akuma > 0) return AKUMA.get(s.demon()).get();
        return (switch (s.body()) {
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
        Acid.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> {
            for (var t : java.util.List.of(HUMAN, GUARD, HOUND, RAVEN, BUBBLE, PEAFOWL)) e.put(t.get(), FormEntity.attributes().build());
            for (var t : SENTI.values()) e.put(t.get(), FormEntity.attributes().build());
            for (var t : AKUMA.values()) e.put(t.get(), FormEntity.attributes().add(net.minecraft.world.entity.ai.attributes.Attributes.FLYING_SPEED, 0.6).build());
            e.put(ECHO.get(), FormEntity.attributes().build());
        });
    }
}
