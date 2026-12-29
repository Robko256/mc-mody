package sk.realms.religion.content;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.religion.RealmsReligion;
import sk.realms.religion.core.God;
import sk.realms.religion.menu.CultMenu;

/** Zariadenie krypty, pečať krypty, ľudia kultu a okno kultu. */
public final class CultContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsReligion.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsReligion.MODID);
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(RealmsReligion.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsReligion.MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, RealmsReligion.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RealmsReligion.MODID);

    /** Oltár je širší než blok: presahuje na obe strany. */
    public static final DeferredBlock<Block> ALTAR = furniture("altar", Shapes.box(-1.25, 0, 0, 2.25, 1.06, 1), 13, p -> p.sound(SoundType.POLISHED_DEEPSLATE).strength(4, 30));
    public static final DeferredBlock<Block> PEW = furniture("pew", Shapes.or(Shapes.box(0, 0, .15, 1, .5, .8), Shapes.box(0, .5, .1, 1, 1.2, .3)), 0, p -> p.sound(SoundType.WOOD).strength(2));
    public static final DeferredBlock<Block> CANDELABRUM = furniture("candelabrum", Shapes.box(.25, 0, .25, .75, 1.9, .75), 14, p -> p.sound(SoundType.LANTERN).strength(2));
    public static final DeferredBlock<Block> MARK = furniture("mark", Shapes.box(0, 0, 0, 1, .06, 1), 7, p -> p.noCollision().instabreak());
    /** Presvetlená mora za oltárom; široká je osem blokov, telo má len v strede. */
    public static final DeferredBlock<Block> WINDOW = furniture("window", Shapes.box(.25, 0, 0, .75, 1, .4), 15, p -> p.noCollision().sound(SoundType.GLASS).strength(2));
    /** Trón boha v sieni; sadne si naň len zakladateľ Elity. */
    public static final DeferredBlock<Block> THRONE = BLOCKS.registerBlock("throne", p -> new CryptFurniture.Throne(p, Shapes.or(Shapes.box(-.4, 0, .1, 1.4, .5, .95), Shapes.box(-.4, .5, .75, 1.4, 2, .95))),
            p -> p.mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().lightLevel(s -> 9).sound(SoundType.POLISHED_DEEPSLATE).strength(4, 30).pushReaction(PushReaction.BLOCK));
    /** Truhlička s peniazmi, ktorú raz za týždeň prinesú veriaci. */
    public static final DeferredBlock<Block> GIFT = BLOCKS.registerBlock("gift", p -> new CryptFurniture.Gift(p, Shapes.box(.05, 0, .15, .95, .75, .85)),
            p -> p.mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().lightLevel(s -> 8).sound(SoundType.WOOD).strength(-1, 3600000).pushReaction(PushReaction.BLOCK));
    /** Skriňa s tajomstvami; svieti, keď v nej niečo je. Boh si v nej prečíta archív. */
    public static final DeferredBlock<Block> ARCHIVE = BLOCKS.registerBlock("archive", p -> new CryptFurniture.Desk(p, Shapes.box(0, 0, .06, 1, 1.97, .8), CultMenu.ARCHIVE),
            p -> p.mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().lightLevel(s -> s.getValue(CryptFurniture.LIT) ? 7 : 0).sound(SoundType.WOOD).strength(2).pushReaction(PushReaction.BLOCK));
    /** Biskupov stôl s modelom mesta, dva bloky široký. */
    public static final DeferredBlock<Block> DESK = BLOCKS.registerBlock("desk", p -> new CryptFurniture.Desk(p, Shapes.box(-.56, 0, 0, 1.56, .94, 1), -1),
            p -> p.mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().lightLevel(s -> 10).sound(SoundType.WOOD).strength(2).pushReaction(PushReaction.BLOCK));
    /** Pápežov úrad: stôl s mapou ľudí, listy na morách a zlatý vejár; boh z neho otvorí zoznam ľudí. */
    public static final DeferredBlock<Block> OFFICE = BLOCKS.registerBlock("office", p -> new CryptFurniture.Desk(p, Shapes.box(-1, 0, 0, 2, 1, 1), CultMenu.PEOPLE),
            p -> p.mapColor(MapColor.GOLD).noOcclusion().noLootTable().lightLevel(s -> 10).sound(SoundType.WOOD).strength(2).pushReaction(PushReaction.BLOCK));
    /** Pozlátený obklad krypty. Vlastný blok bez koristi, aby sa z krypty nedalo ťažiť zlato. */
    public static final DeferredBlock<Block> GILT = BLOCKS.registerBlock("gilt", Block::new,
            p -> p.mapColor(MapColor.GOLD).noLootTable().lightLevel(s -> 4).sound(SoundType.METAL).strength(2).pushReaction(PushReaction.BLOCK));
    /** Záves cez tajný prechod: dá sa ním prejsť. */
    public static final DeferredBlock<Block> CURTAIN = furniture("curtain", Shapes.box(0, 0, .4, 1, 1.95, .7), 0, p -> p.noCollision().sound(SoundType.WOOL).strength(.8F));
    public static final DeferredBlock<Block> DISPLAY = furniture("display", Shapes.or(Shapes.box(0, 0, 0, 1, .3, .85), Shapes.box(0, .3, 0, 1, .95, .5)), 6, p -> p.sound(SoundType.WOOD).strength(2));
    public static final DeferredBlock<Block> SHOPSIGN = furniture("shopsign", Shapes.box(.38, 0, 0, .56, 1, 1), 12, p -> p.noCollision().sound(SoundType.LANTERN).strength(1));
    /** Znaky štyroch mocí v kabinete kardinála, v poradí {@link sk.realms.religion.core.Cult.Power}; svieti len ten, ktorý drží. */
    public static final java.util.List<DeferredBlock<Block>> EMBLEMS = java.util.Arrays.stream(sk.realms.religion.core.Cult.Power.values()).map(w ->
            BLOCKS.<Block>registerBlock("power_" + w.key(), p -> new CryptFurniture.Emblem(p, Shapes.or(Shapes.box(.1, 0, .1, .9, 1, .9), Shapes.box(.2, 1, .2, .8, 1.75, .8)), w),
                    p -> p.mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().lightLevel(s -> s.getValue(CryptFurniture.LIT) ? 12 : 0).sound(SoundType.POLISHED_DEEPSLATE).strength(3).pushReaction(PushReaction.BLOCK))).toList();
    /** Okrúhly stôl siene zasadnutí, tri bloky široký, a jeho kreslá. */
    public static final DeferredBlock<Block> COUNCIL = furniture("council", Shapes.box(-.9, 0, -.9, 1.9, .95, 1.9), 13, p -> p.sound(SoundType.POLISHED_DEEPSLATE).strength(4, 30));
    public static final DeferredBlock<Block> CHAIR = furniture("chair", Shapes.or(Shapes.box(.1, 0, .1, .9, .55, .9), Shapes.box(.1, .55, .1, .9, 1.9, .25)), 0, p -> p.sound(SoundType.WOOD).strength(2));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CryptFurniture.Body>> FURNITURE =
            BLOCK_ENTITIES.register("furniture", () -> new BlockEntityType<>(CryptFurniture.Body::new, BLOCKS.getEntries().stream().map(b -> (Block) b.get()).collect(java.util.stream.Collectors.toSet())));
    /** Pečať krypty, každý boh má svoju; poradie ako {@link God}. */
    public static final java.util.List<DeferredItem<CryptSealItem>> SEALS = java.util.Arrays.stream(God.values()).map(g ->
            ITEMS.registerItem(g.art("crypt_seal"), p -> new CryptSealItem(p, g), p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant())).toList();
    public static final DeferredHolder<EntityType<?>, EntityType<Cultist>> CULTIST = ENTITIES.registerEntityType("cultist", Cultist::new, MobCategory.MISC,
            b -> b.sized(.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(6).noSummon());
    /** Kukla s mŕtvym v sieni zakladateľa. */
    public static final DeferredHolder<EntityType<?>, EntityType<CocoonEntity>> COCOON = ENTITIES.registerEntityType("cocoon", CocoonEntity::new, MobCategory.MISC,
            b -> b.sized(.8F, 2.6F).clientTrackingRange(6).updateInterval(20).noSave().noSummon());
    /** Veriaci a fanatici cez deň v meste. */
    public static final DeferredHolder<EntityType<?>, EntityType<Townsman>> TOWNSMAN = ENTITIES.registerEntityType("townsman", Townsman::new, MobCategory.MISC,
            b -> b.sized(.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(6).updateInterval(2).noSave().noSummon());
    /** Biskup, kardinál a pápež katolíckej cirkvi. */
    public static final DeferredHolder<EntityType<?>, EntityType<Cleric>> CLERIC = ENTITIES.registerEntityType("cleric", Cleric::new, MobCategory.MISC,
            b -> b.sized(.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(6).updateInterval(3).noSave().noSummon());
    public static final DeferredHolder<MenuType<?>, MenuType<sk.realms.religion.church.ChurchMenu>> CHURCH_MENU =
            MENUS.register("church", () -> new MenuType<>((id, inv) -> new sk.realms.religion.church.ChurchMenu(id), FeatureFlags.VANILLA_SET));
    /** Mora s listom od pápeža. */
    public static final DeferredHolder<EntityType<?>, EntityType<Courier>> COURIER = ENTITIES.registerEntityType("courier", Courier::new, MobCategory.MISC,
            b -> b.sized(.8F, .8F).clientTrackingRange(6).updateInterval(1).noSave().noSummon().fireImmune());
    public static final DeferredHolder<MenuType<?>, MenuType<CultMenu>> MENU = MENUS.register("cult", () -> new MenuType<>((id, inv) -> new CultMenu(id), FeatureFlags.VANILLA_SET));

    /** Vlastné zvuky krypty (tools/art/religion/sounds.py). */
    public static final DeferredHolder<SoundEvent, SoundEvent> CHANT = sound("chant"), WHISPER = sound("whisper"), BELL = sound("bell"), WINGS = sound("wings");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) { return SOUNDS.register(name, SoundEvent::createVariableRangeEvent); }

    private CultContent() {
    }

    private static DeferredBlock<Block> furniture(String name, VoxelShape shape, int light, java.util.function.UnaryOperator<BlockBehaviour.Properties> more) {
        return BLOCKS.registerBlock(name, p -> new CryptFurniture(p, shape),
                p -> more.apply(p.mapColor(MapColor.COLOR_PURPLE).noOcclusion().noLootTable().lightLevel(s -> s.getValue(CryptFurniture.LIT) ? light : 0).pushReaction(PushReaction.BLOCK)));
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        MENUS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        SOUNDS.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> {
            e.put(CULTIST.get(), Mob.createMobAttributes().build());
            e.put(COCOON.get(), Mob.createMobAttributes().build());
            e.put(TOWNSMAN.get(), net.minecraft.world.entity.npc.villager.Villager.createAttributes().build());
            e.put(CLERIC.get(), net.minecraft.world.entity.npc.villager.Villager.createAttributes().build());
        });
    }
}
