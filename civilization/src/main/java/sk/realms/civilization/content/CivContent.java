package sk.realms.civilization.content;

import com.mojang.serialization.Codec;
import java.util.List;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.build.BuildOrder;
import sk.realms.civilization.menu.CivMenu;
import sk.realms.civilization.menu.Place;
import sk.realms.civilization.world.CitizenEntity;

/** Registrácia obsahu Civilization (radnica, sklad, kronika, obyvateľ, menu). */
public final class CivContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsCivilization.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsCivilization.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsCivilization.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RealmsCivilization.MODID);
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(RealmsCivilization.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RealmsCivilization.MODID);

    public static final DeferredBlock<TownHallBlock> TOWN_HALL = BLOCKS.registerBlock("town_hall", TownHallBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(3.0F, 6.0F).sound(SoundType.WOOD).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> TOWN_HALL_ITEM = ITEMS.registerSimpleBlockItem(TOWN_HALL, p -> p.stacksTo(1));
    public static final DeferredBlock<WarehouseBlock> WAREHOUSE = BLOCKS.registerBlock("warehouse", WarehouseBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(2.5F, 6.0F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> WAREHOUSE_ITEM = ITEMS.registerSimpleBlockItem(WAREHOUSE);
    public static final DeferredBlock<DeskBlock> DRAFTING_TABLE = BLOCKS.registerBlock("drafting_table", p -> new DeskBlock(p, Place.BUILDER, 16), p -> wooden(p));
    public static final DeferredItem<BlockItem> DRAFTING_TABLE_ITEM = ITEMS.registerSimpleBlockItem(DRAFTING_TABLE);
    public static final DeferredBlock<DeskBlock> HOME_BOOK = BLOCKS.registerBlock("home_book", p -> new DeskBlock(p, Place.HOME, 14), p -> wooden(p));
    public static final DeferredItem<BlockItem> HOME_BOOK_ITEM = ITEMS.registerSimpleBlockItem(HOME_BOOK);
    public static final DeferredBlock<ShelfBlock> STORAGE_SHELF = BLOCKS.registerBlock("storage_shelf", ShelfBlock::new, p -> wooden(p));
    public static final DeferredItem<BlockItem> STORAGE_SHELF_ITEM = ITEMS.registerSimpleBlockItem(STORAGE_SHELF);
    public static final DeferredBlock<SiteBoardBlock> SITE_BOARD = BLOCKS.registerBlock("site_board", SiteBoardBlock::new, p -> wooden(p).noLootTable());
    public static final DeferredItem<BuildingPlanItem> BUILDING_PLAN = ITEMS.registerItem("building_plan", BuildingPlanItem::new, p -> p.stacksTo(1));
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, RealmsCivilization.MODID);
    public static final DeferredHolder<net.minecraft.core.component.DataComponentType<?>, net.minecraft.core.component.DataComponentType<BuildOrder>> BUILD_ORDER =
            COMPONENTS.registerComponentType("build_order", b -> b.persistent(BuildOrder.CODEC).networkSynchronized(BuildOrder.STREAM_CODEC));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShelfBlockEntity>> SHELF_BE =
            BLOCK_ENTITIES.register("storage_shelf", () -> new BlockEntityType<>(ShelfBlockEntity::new, Set.of(STORAGE_SHELF.get())));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SiteBoardBlockEntity>> SITE_BOARD_BE =
            BLOCK_ENTITIES.register("site_board", () -> new BlockEntityType<>(SiteBoardBlockEntity::new, Set.of(SITE_BOARD.get())));
    /** Plagát „Hľadá sa“ (docs/civilization/38). */
    public static final DeferredBlock<WantedPosterBlock> WANTED_POSTER = BLOCKS.registerBlock("wanted_poster", WantedPosterBlock::new,
            p -> p.mapColor(MapColor.SAND).instabreak().noCollision().noOcclusion().sound(SoundType.WOOL).noLootTable().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WantedPosterBlockEntity>> WANTED_POSTER_BE =
            BLOCK_ENTITIES.register("wanted_poster", () -> new BlockEntityType<>(WantedPosterBlockEntity::new, Set.of(WANTED_POSTER.get())));
    // C3: pracoviská
    public static final DeferredBlock<DeskBlock> SAWHORSE = desk("sawhorse", Place.WORK, 13);
    public static final DeferredBlock<DeskBlock> GRANARY = desk("granary", Place.WORK, 16);
    public static final DeferredBlock<DeskBlock> STOVE = BLOCKS.registerBlock("stove", p -> new DeskBlock(p, Place.WORK, 16),
            p -> p.mapColor(MapColor.STONE).strength(3.0F, 6.0F).sound(SoundType.STONE).noOcclusion().lightLevel(st -> 10));
    public static final DeferredBlock<DeskBlock> TAP = desk("tap", Place.TAVERN, 16);
    public static final DeferredBlock<DeskBlock> BREW_VAT = desk("brew_vat", Place.WORK, 16);
    public static final DeferredBlock<PropBlock> FEEDER = BLOCKS.registerBlock("feeder", p -> new PropBlock(p, 9), p -> wooden(p));
    public static final DeferredBlock<PropBlock> SCARECROW = BLOCKS.registerBlock("scarecrow", p -> new PropBlock(p, 16), p -> wooden(p));
    public static final DeferredBlock<GrapeVineBlock> GRAPE_VINE = BLOCKS.registerBlock("grape_vine", GrapeVineBlock::new,
            p -> p.mapColor(MapColor.PLANT).noCollision().randomTicks().instabreak().sound(SoundType.CROP).pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY));
    // C4: škola, ošetrovňa, cintorín
    public static final DeferredBlock<DeskBlock> TEACHER_DESK = desk("teacher_desk", Place.WORK, 16), MEDICINE_CABINET = desk("medicine_cabinet", Place.REHAB, 16);
    // C5: remeslá a baňa
    public static final DeferredBlock<DeskBlock> SAW_BENCH = desk("saw_bench", Place.WORK, 12), ORE_BOARD = desk("ore_board", Place.WORK, 16);
    public static final DeferredBlock<DeskBlock> FORGE = stoneDesk("forge", 12), MASON_BENCH = stoneDesk("mason_bench", 0), BREAD_OVEN = stoneDesk("bread_oven", 10);
    // C6: tržnica, pokladnica, kataster
    public static final DeferredBlock<DeskBlock> MARKET_STALL = desk("market_stall", Place.WORK, 16), CITY_TREASURY = desk("city_treasury", Place.TREASURY, 16), CADASTRE_BOOK = desk("cadastre_book", Place.CADASTRE, 13);
    // C7: strážne stanovište
    public static final DeferredBlock<DeskBlock> GUARD_POST = desk("guard_post", Place.WORK, 16);
    // C9: pulty inštitúcií
    public static final DeferredBlock<DeskBlock> HARBOR_DESK = desk("harbor_desk", Place.WORK, 14), SHIP_TABLE = desk("ship_table", Place.WORK, 12), ALTAR = stoneDesk("altar", 0),
            RUNE_LECTERN = desk("rune_lectern", Place.WORK, 14), OFFICE_DESK = desk("office_desk", Place.WORK, 13);
    /** Kúpele a aréna (docs/civilization/35). */
    public static final DeferredBlock<BathStoveBlock> BATH_STOVE = BLOCKS.registerBlock("town_bath_stove", BathStoveBlock::new, p -> p.mapColor(MapColor.STONE).strength(3.0F, 6.0F).sound(SoundType.STONE).noOcclusion().lightLevel(st -> 11));
    public static final DeferredBlock<DeskBlock> GAMES_GONG = desk("town_gong", Place.WORK, 16);
    // Podsvetie: kamenný palác
    public static final DeferredBlock<DeskBlock> GUEST_BOOK = desk("guest_book", Place.DEN, 14), DEN_BAR = desk("den_bar", Place.DEN, 13), SECRET_CABINET = desk("secret_cabinet", Place.DEN_SECRETS, 16),
            BOND_CHEST = desk("bond_chest", Place.DEN_PEOPLE, 13), DEN_TABLE = desk("den_table", Place.DEN_CELLAR, 15), LISTENING_TUBE = desk("listening_tube", Place.DEN_SECRETS, 16);
    public static final DeferredBlock<DenBlock> RED_LANTERN = BLOCKS.registerBlock("red_lantern", p -> new DenBlock(p, DenBlock.Use.LANTERN), p -> iron(p).lightLevel(st -> st.getValue(DenBlock.OPEN) ? 13 : 0));
    public static final DeferredBlock<DenBlock> LODGE_CURTAIN = BLOCKS.registerBlock("lodge_curtain", p -> new DenBlock(p, DenBlock.Use.CURTAIN),
            p -> p.mapColor(MapColor.COLOR_RED).strength(0.8F).sound(SoundType.WOOL).noOcclusion().forceSolidOff());
    public static final DeferredBlock<DenBlock> FALSE_WALL = BLOCKS.registerBlock("false_wall", p -> new DenBlock(p, DenBlock.Use.WALL),
            p -> p.mapColor(MapColor.STONE).strength(2.0F, 6.0F).sound(SoundType.STONE).noOcclusion());
    public static final DeferredBlock<PropBlock> STAGE = BLOCKS.registerBlock("stage", p -> new PropBlock(p, 8, 0), p -> wooden(p).lightLevel(st -> 9));
    // Podsvetie P3: bylinkáreň a dielňa v jej pivnici
    public static final DeferredBlock<DeskBlock> HERB_COUNTER = desk("herb_counter", Place.LAB, 16);
    public static final DeferredBlock<LabBlock> DRYING_RACK = lab("drying_rack", LabBlock.Use.RACK, 16), SPARK_MILL = lab("spark_mill", LabBlock.Use.MILL, 15), COPPER_KETTLE = lab("copper_kettle", LabBlock.Use.KETTLE, 14),
            SEAL_TABLE = lab("seal_table", LabBlock.Use.TABLE, 13), VENT_SHAFT = lab("vent_shaft", LabBlock.Use.VENT, 16);
    public static final DeferredBlock<GrowBlock> HIDDEN_BED = BLOCKS.registerBlock("hidden_bed", p -> new GrowBlock(p, LabBlock.Use.BED, 13), p -> wooden(p).randomTicks()),
            NIGHT_HIVE = BLOCKS.registerBlock("night_hive", p -> new GrowBlock(p, LabBlock.Use.HIVE, 15), p -> wooden(p).randomTicks()),
            SPARK_FUNGUS = BLOCKS.registerBlock("spark_fungus", p -> new GrowBlock(p, LabBlock.Use.FUNGUS, 9),
                    p -> p.mapColor(MapColor.COLOR_ORANGE).noCollision().randomTicks().instabreak().lightLevel(st -> 4 + 2 * st.getValue(GrowBlock.AGE)).sound(SoundType.FUNGUS).pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY));
    public static final DeferredBlock<DeskBlock> MEMORIAL_STONE = BLOCKS.registerBlock("memorial_stone", p -> new DeskBlock(p, Place.MEMORIAL, 16),
            p -> p.mapColor(MapColor.QUARTZ).strength(2.0F, 6.0F).sound(SoundType.STONE).noOcclusion().lightLevel(st -> 10));
    public static final DeferredBlock<PropBlock> HEADSTONE = BLOCKS.registerBlock("headstone", p -> new PropBlock(p, 13),
            p -> p.mapColor(MapColor.QUARTZ).strength(1.5F, 6.0F).sound(SoundType.STONE).noOcclusion().forceSolidOff());
    /** Stopy z príbehu pekárky Etely (docs/civilization/41); čo znamenajú, vie {@code world/TaleService}. */
    public static final DeferredBlock<TaleBlock> PLACE_SETTING = BLOCKS.registerBlock("place_setting", p -> new TaleBlock.Setting(p), p -> wooden(p).noCollision().strength(0.5F));
    public static final DeferredBlock<TaleBlock> LOW_CHAIR = tale("low_chair", new double[]{3, 0, 3, 13, 12, 13}), HEIGHT_MARKS = tale("height_marks", new double[]{5, 0, 15, 11, 16, 16}),
            CHILD_DRAWING = tale("child_drawing", new double[]{1, 1, 15, 15, 15, 16}), WOODEN_HORSE = tale("wooden_horse", new double[]{3, 0, 0, 13, 14, 15}), CHILD_BED = tale("child_bed", new double[]{1, 0, 0, 15, 8, 16});
    // Vybavenie nie je pevný blok (forceSolidOff), inak by sa vyšliapaný chodník pod ním zmenil na hlinu.
    // Pouličné vybavenie: železné k dlažbe, drevené k chodníku. Hráč ho môže klásť aj sám.
    public static final DeferredBlock<StreetPartBlock> STREET_LAMP = BLOCKS.registerBlock("street_lamp", p -> new StreetPartBlock(p, 4, 15), p -> iron(p).lightLevel(st -> 15));
    public static final DeferredBlock<StreetPostBlock> STREET_POST = BLOCKS.registerBlock("street_post", StreetPostBlock::new, p -> iron(p).forceSolidOff());
    public static final DeferredBlock<StreetPartBlock> PATH_LAMP = BLOCKS.registerBlock("path_lamp", p -> new StreetPartBlock(p, 4, 13), p -> wooden(p).lightLevel(st -> 15));
    public static final DeferredBlock<StreetPostBlock> PATH_POST = BLOCKS.registerBlock("path_post", StreetPostBlock::new, p -> wooden(p).forceSolidOff());
    public static final DeferredBlock<PropBlock> STREET_BENCH = BLOCKS.registerBlock("street_bench", p -> new PropBlock(p, 8), p -> wooden(p).forceSolidOff());
    public static final DeferredBlock<PropBlock> STREET_PLANTER = BLOCKS.registerBlock("street_planter", p -> new PropBlock(p, 10),
            p -> p.mapColor(MapColor.STONE).strength(1.5F, 6.0F).sound(SoundType.STONE).noOcclusion().forceSolidOff());
    /** Nesie tabuľky zo štyroch strán, preto sa ráta ako pevná opora. */
    public static final DeferredBlock<StreetPartBlock> SIGNPOST = BLOCKS.registerBlock("signpost", p -> new StreetPartBlock(p, 2, 16), p -> iron(p).forceSolidOn());
    public static final DeferredBlock<net.minecraft.world.level.block.Block> STREET_DRAIN = BLOCKS.registerBlock("street_drain", net.minecraft.world.level.block.Block::new,
            p -> p.mapColor(MapColor.STONE).strength(1.5F, 6.0F).sound(SoundType.STONE));
    /** Nábytok osady v štyroch drevinách: {@code <drevina>_<kus>}. */
    public static final List<DeferredItem<BlockItem>> FURNITURE_ITEMS = Furniture.WOODS.stream().flatMap(w -> furniture(w).stream()).map(b -> ITEMS.registerSimpleBlockItem(b)).toList();
    /** Fasády mesta (docs/civilization/34): {@code town_<kus>}. */
    public static final List<DeferredItem<BlockItem>> TOWN_ITEMS = town().stream().map(b -> ITEMS.registerSimpleBlockItem(b)).toList();
    public static final List<DeferredItem<BlockItem>> STREET_ITEMS = java.util.stream.Stream.of(STREET_LAMP, STREET_POST, PATH_LAMP, PATH_POST, STREET_BENCH, STREET_PLANTER, SIGNPOST, STREET_DRAIN)
            .map(b -> ITEMS.registerSimpleBlockItem(b)).toList();
    public static final List<DeferredItem<BlockItem>> WORK_ITEMS = java.util.stream.Stream.of(SAWHORSE, GRANARY, STOVE, TAP, BREW_VAT, TEACHER_DESK, MEDICINE_CABINET, MEMORIAL_STONE, HEADSTONE, PLACE_SETTING, LOW_CHAIR, HEIGHT_MARKS, CHILD_DRAWING, WOODEN_HORSE, CHILD_BED, FEEDER, SCARECROW, SAW_BENCH, FORGE, MASON_BENCH, BREAD_OVEN, ORE_BOARD, MARKET_STALL, CITY_TREASURY, CADASTRE_BOOK, GUARD_POST, HARBOR_DESK, SHIP_TABLE, ALTAR, RUNE_LECTERN, OFFICE_DESK, GUEST_BOOK, RED_LANTERN, STAGE, DEN_BAR, LODGE_CURTAIN, DEN_TABLE, LISTENING_TUBE, SECRET_CABINET, BOND_CHEST, FALSE_WALL, HERB_COUNTER, HIDDEN_BED, NIGHT_HIVE, SPARK_FUNGUS, DRYING_RACK, SPARK_MILL, COPPER_KETTLE, SEAL_TABLE, VENT_SHAFT).map(b -> ITEMS.registerSimpleBlockItem(b)).toList();
    /** Hrozno: jedlo, surovina na víno a zároveň sadenica viniča. */
    public static final DeferredItem<BlockItem> GRAPES = ITEMS.registerItem("grapes", p -> new BlockItem(GRAPE_VINE.get(), p),
            p -> p.useItemDescriptionPrefix().food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.3F).build()));
    public static final DeferredItem<DrinkItem> BEER = drink("beer", 1), WINE = drink("wine", 2), BRANDY = drink("brandy", 3);
    /** Suroviny a látky podsvetia; všetko je vymyslené. */
    public static final DeferredItem<net.minecraft.world.item.Item> MIST_LEAF = ITEMS.registerSimpleItem("mist_leaf"), SPARK_CAP = ITEMS.registerSimpleItem("spark_cap"), NIGHT_HONEY = ITEMS.registerSimpleItem("night_honey");
    public static final DeferredItem<SubstanceItem> MIST = substance("mist", sk.realms.civilization.core.Substance.MIST), SPARK = substance("spark", sk.realms.civilization.core.Substance.SPARK),
            BLACK_HONEY = substance("black_honey", sk.realms.civilization.core.Substance.HONEY);
    public static final DeferredHolder<net.minecraft.core.component.DataComponentType<?>, net.minecraft.core.component.DataComponentType<SubstanceItem.Pack>> PACK =
            COMPONENTS.registerComponentType("pack", b -> b.persistent(SubstanceItem.Pack.CODEC).networkSynchronized(SubstanceItem.Pack.STREAM_CODEC));
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, RealmsCivilization.MODID);
    /** Podnapitosť hráča v percentách. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Integer>> DRUNK = ATTACHMENTS.register("drunk",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT.fieldOf("percent"), v -> v > 0).build());
    /** Návyk hráča; smrťou nezmizne, liečba ho vždy vynuluje. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<sk.realms.civilization.core.Habits.Habit>> HABIT = ATTACHMENTS.register("habit",
            () -> AttachmentType.builder(() -> new sk.realms.civilization.core.Habits.Habit()).serialize(sk.realms.civilization.core.Habits.Habit.CODEC.fieldOf("habit"), h -> !h.empty()).copyOnDeath().build());

    private static List<DeferredBlock<?>> furniture(String wood) {
        java.util.function.UnaryOperator<net.minecraft.world.level.block.state.BlockBehaviour.Properties> soft = p -> wooden(p).forceSolidOff();
        return List.of(BLOCKS.registerBlock(wood + "_chair", p -> new Furniture.Seat(p, true), soft), BLOCKS.registerBlock(wood + "_bench", p -> new Furniture.Seat(p, false), soft),
                BLOCKS.registerBlock(wood + "_table", Furniture.Table::new, p -> soft.apply(p).lightLevel(s -> s.getValue(Furniture.Table.SET) == 1 ? 7 : 0)),
                BLOCKS.registerBlock(wood + "_counter", p -> new Furniture.Dressed(p, Furniture.Dressed.Form.COUNTER), soft),
                BLOCKS.registerBlock(wood + "_wall_shelf", p -> new Furniture.Dressed(p, Furniture.Dressed.Form.SHELF), p -> soft.apply(p).noCollision()),
                BLOCKS.registerBlock(wood + "_wardrobe", Furniture.Wardrobe::new, soft),
                BLOCKS.registerBlock(wood + "_nightstand", Furniture.Nightstand::new, p -> soft.apply(p).lightLevel(s -> s.getValue(Furniture.Nightstand.LIT) ? 9 : 0)),
                BLOCKS.registerBlock(wood + "_hanger", p -> new Furniture.Dressed(p, Furniture.Dressed.Form.HANGER), p -> soft.apply(p).noCollision()),
                BLOCKS.registerBlock(wood + "_curtain", Furniture.Curtain::new, p -> soft.apply(p).noCollision().strength(0.4F).sound(SoundType.WOOL).ignitedByLava()));
    }

    /** Kamenné a hlinené kusy mesta. */
    private static net.minecraft.world.level.block.state.BlockBehaviour.Properties masonry(net.minecraft.world.level.block.state.BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.QUARTZ).strength(1.8F, 6.0F).sound(SoundType.STONE);
    }

    /** Kus mestskej sady podľa mena bez predpony {@code town_}. */
    public static net.minecraft.world.level.block.Block town(String name) {
        net.minecraft.world.level.block.Block b = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "town_" + name));
        if (b == net.minecraft.world.level.block.Blocks.AIR) throw new IllegalStateException("Chýba blok town_" + name);
        return b;
    }

    private static List<DeferredBlock<?>> town() {
        List<DeferredBlock<?>> all = new java.util.ArrayList<>();
        java.util.function.UnaryOperator<net.minecraft.world.level.block.state.BlockBehaviour.Properties> stone = CivContent::masonry, open = p -> masonry(p).noOcclusion(),
                glass = p -> masonry(p).noOcclusion().sound(SoundType.GLASS).strength(0.6F).forceSolidOff().isRedstoneConductor((s, l, at) -> false).isSuffocating((s, l, at) -> false).isViewBlocking((s, l, at) -> false),
                hang = p -> wooden(p).strength(0.4F).noCollision().forceSolidOff();
        for (String n : List.of("marble", "brick_red", "brick_amber", "paving")) all.add(BLOCKS.registerBlock("town_" + n, net.minecraft.world.level.block.Block::new, stone));
        for (String c : Facade.PLASTERS) all.add(BLOCKS.registerBlock("town_plaster_" + c, net.minecraft.world.level.block.Block::new, stone));
        for (String n : List.of("marble", "paving")) all.add(BLOCKS.registerBlock("town_" + n + "_stairs", p -> new net.minecraft.world.level.block.StairBlock(net.minecraft.world.level.block.Blocks.QUARTZ_BLOCK.defaultBlockState(), p), stone));
        all.add(BLOCKS.registerBlock("town_marble_slab", net.minecraft.world.level.block.SlabBlock::new, stone));
        all.add(BLOCKS.registerBlock("town_column", p -> new Facade.Joined(p, Facade.Form.WALL, true), stone));
        for (String n : List.of("mosaic", "cornice")) all.add(BLOCKS.registerBlock("town_" + n, p -> new Facade(p, Facade.Form.WALL), stone));
        all.add(BLOCKS.registerBlock("town_arch", p -> new Facade.Joined(p, Facade.Form.WALL, false), glass));
        all.add(BLOCKS.registerBlock("town_glazing", p -> new Facade(p, Facade.Form.PANE), glass));
        for (String n : List.of("window", "casement")) all.add(BLOCKS.registerBlock("town_" + n, p -> new Facade.Joined(p, Facade.Form.WALL, true), glass));
        for (String c : Facade.CLOTHS) all.add(BLOCKS.registerBlock("town_awning_" + c, p -> new Facade.Joined(p, Facade.Form.HANG, false), hang));
        for (String c : Facade.CLOTHS) all.add(BLOCKS.registerBlock("town_banner_" + c, p -> new Facade.Joined(p, Facade.Form.HANG, true), hang));
        for (String n : List.of("flower_box", "medallion")) all.add(BLOCKS.registerBlock("town_" + n, p -> new Facade(p, Facade.Form.HANG), hang));
        all.add(BLOCKS.registerBlock("town_lantern", p -> new Facade(p, Facade.Form.HANG), p -> hang.apply(p).lightLevel(s -> 15)));
        all.add(BLOCKS.registerBlock("town_garland", p -> new Facade(p, Facade.Form.ROPE), hang));
        all.add(BLOCKS.registerBlock("town_goods", Facade.Goods::new, p -> wooden(p).forceSolidOff()));
        all.add(BLOCKS.registerBlock("town_balustrade", p -> new Facade(p, Facade.Form.RAIL), p -> open.apply(p).forceSolidOff()));
        all.add(BLOCKS.registerBlock("town_pedestal", p -> new Facade(p, Facade.Form.FLOOR), p -> open.apply(p).forceSolidOff()));
        // Verejné budovy (docs/civilization/35).
        for (String n : List.of("clock", "tower_clock")) all.add(BLOCKS.registerBlock("town_" + n, p -> new Facade.Clock(p, n.startsWith("tower")), hang));
        all.add(BLOCKS.registerBlock("town_arcade", p -> new Facade.Joined(p, Facade.Form.WALL, false), p -> open.apply(p).forceSolidOff()));
        all.add(BLOCKS.registerBlock("town_pillar", p -> new Facade.Joined(p, Facade.Form.POST, true), open));
        for (String n : List.of("lion", "statue")) all.add(BLOCKS.registerBlock("town_" + n, p -> new Facade(p, Facade.Form.STATUE), open));
        all.add(BLOCKS.registerBlock("town_spout", Facade.Spout::new, hang));
        all.add(BLOCKS.registerBlock("town_door", p -> new net.minecraft.world.level.block.DoorBlock(net.minecraft.world.level.block.state.properties.BlockSetType.COPPER, p), open));
        all.add(BATH_STOVE);
        all.add(GAMES_GONG);
        return all;
    }

    private static DeferredBlock<TaleBlock> tale(String name, double[] box) { return BLOCKS.registerBlock(name, p -> new TaleBlock(p, box), p -> wooden(p).strength(1.0F)); }

    private static DeferredBlock<LabBlock> lab(String name, LabBlock.Use use, double height) { return BLOCKS.registerBlock(name, p -> new LabBlock(p, use, height), p -> use == LabBlock.Use.VENT || use == LabBlock.Use.KETTLE ? iron(p) : wooden(p)); }

    private static DeferredItem<SubstanceItem> substance(String name, sk.realms.civilization.core.Substance what) {
        return ITEMS.registerItem(name, p -> new SubstanceItem(p, what), p -> p.stacksTo(16).component(DataComponents.CONSUMABLE, Consumables.DEFAULT_FOOD));
    }

    private static DeferredBlock<DeskBlock> desk(String name, Place place, double height) {
        return BLOCKS.registerBlock(name, p -> new DeskBlock(p, place, height), p -> wooden(p));
    }

    private static DeferredBlock<DeskBlock> stoneDesk(String name, int light) {
        return BLOCKS.registerBlock(name, p -> new DeskBlock(p, Place.WORK, 16), p -> p.mapColor(MapColor.STONE).strength(2.0F, 6.0F).sound(SoundType.STONE).noOcclusion().lightLevel(st -> light));
    }

    private static DeferredItem<DrinkItem> drink(String name, int order) {
        return ITEMS.registerItem(name, p -> new DrinkItem(p, order - 1), p -> p.stacksTo(16).component(DataComponents.CONSUMABLE, Consumables.DEFAULT_DRINK));
    }

    public static final DeferredItem<ChronicleItem> CHRONICLE = ITEMS.registerItem("chronicle", ChronicleItem::new, p -> p.stacksTo(1));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WarehouseBlockEntity>> WAREHOUSE_BE =
            BLOCK_ENTITIES.register("warehouse", () -> new BlockEntityType<>(WarehouseBlockEntity::new, Set.of(WAREHOUSE.get())));

    public static final DeferredHolder<EntityType<?>, EntityType<CitizenEntity>> CITIZEN = ENTITIES.registerEntityType("citizen",
            CitizenEntity::new, MobCategory.MISC, b -> b.sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(10));

    public static final DeferredHolder<EntityType<?>, EntityType<sk.realms.civilization.world.BirdEntity>> BIRD = ENTITIES.registerEntityType("bird",
            sk.realms.civilization.world.BirdEntity::new, MobCategory.MISC, b -> b.sized(0.4F, 0.5F).eyeHeight(0.4F).clientTrackingRange(5).noSave().noLootTable());
    private static final DeferredRegister<net.minecraft.sounds.SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, RealmsCivilization.MODID);
    public static final DeferredHolder<net.minecraft.sounds.SoundEvent, net.minecraft.sounds.SoundEvent> COO = SOUNDS.register("bird.coo", net.minecraft.sounds.SoundEvent::createVariableRangeEvent),
            HONK = SOUNDS.register("bird.honk", net.minecraft.sounds.SoundEvent::createVariableRangeEvent);

    public static final DeferredHolder<MenuType<?>, MenuType<CivMenu>> TOWN_HALL_MENU = MENUS.register("town_hall",
            () -> new MenuType<>(CivMenu::new, FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<MenuType<?>, MenuType<sk.realms.civilization.menu.FolkMenu>> FOLK_MENU = MENUS.register("folk",
            () -> new MenuType<>((id, inventory) -> new sk.realms.civilization.menu.FolkMenu(id), FeatureFlags.VANILLA_SET));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("civilization", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.realms_civilization.civilization"))
                    .icon(() -> TOWN_HALL_ITEM.get().getDefaultInstance())
                    .displayItems((params, output) -> {
                        output.accept(TOWN_HALL_ITEM.get());
                        output.accept(WAREHOUSE_ITEM.get());
                        output.accept(STORAGE_SHELF_ITEM.get());
                        output.accept(DRAFTING_TABLE_ITEM.get());
                        output.accept(HOME_BOOK_ITEM.get());
                        WORK_ITEMS.forEach(i -> output.accept(i.get()));
                        STREET_ITEMS.forEach(i -> output.accept(i.get()));
                        TOWN_ITEMS.forEach(i -> output.accept(i.get()));
                        FURNITURE_ITEMS.forEach(i -> output.accept(i.get()));
                        output.accept(GRAPES.get());
                        output.accept(BEER.get());
                        output.accept(WINE.get());
                        output.accept(BRANDY.get());
                        output.accept(MIST_LEAF.get());
                        output.accept(SPARK_CAP.get());
                        output.accept(NIGHT_HONEY.get());
                        output.accept(MIST.get());
                        output.accept(SPARK.get());
                        output.accept(BLACK_HONEY.get());
                        output.accept(CHRONICLE.get());
                    })
                    .build());

    private static net.minecraft.world.level.block.state.BlockBehaviour.Properties wooden(net.minecraft.world.level.block.state.BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.WOOD).strength(2.5F, 6.0F).sound(SoundType.WOOD).noOcclusion();
    }

    private static net.minecraft.world.level.block.state.BlockBehaviour.Properties iron(net.minecraft.world.level.block.state.BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.METAL).strength(2.0F, 6.0F).sound(SoundType.LANTERN).noOcclusion();
    }

    private CivContent() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        SOUNDS.register(modBus);
        TABS.register(modBus);
        sk.realms.economy.content.TabFill.register(modBus, RealmsCivilization.MODID, TAB.getKey(), i -> false);
        COMPONENTS.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> {
            e.put(CITIZEN.get(), CitizenEntity.attributes().build());
            e.put(BIRD.get(), sk.realms.civilization.world.BirdEntity.attributes().build());
        });
    }
}
