package sk.realms.economy.content;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;

/**
 * Stavebné bloky miest: spoločná sada pre stavby Economy aj Civilization. Každé zameranie mesta má škridlu, kvádre, omietku,
 * hrazdenie, okenicu, dvere a olovené sklo vo vlastných farbách. Tvary a správanie sú bežné bloky hry, líši sa len textúra.
 */
public final class CityContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsEconomy.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsEconomy.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RealmsEconomy.MODID);
    public static final Map<String, DeferredBlock<Block>> SET = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<BlockItem>> ITEM_SET = new LinkedHashMap<>();

    static {
        for (CityParts.Part part : CityParts.ALL) {
            boolean wood = part.id().contains("_frame") || part.kind().equals("trapdoor") || part.kind().equals("door");
            boolean glass = part.kind().equals("glass") || part.kind().equals("pane");
            DeferredBlock<Block> block = BLOCKS.registerBlock(part.id(), p -> create(part, p), p -> {
                BlockBehaviour.Properties q = glass ? p.strength(0.3F).sound(SoundType.GLASS).noOcclusion()
                        : wood ? p.mapColor(MapColor.WOOD).strength(2F, 3F).sound(SoundType.WOOD)
                        : p.mapColor(mapColor(part.id())).strength(1.5F, 6F).sound(SoundType.STONE).requiresCorrectToolForDrops();
                if (part.kind().equals("trapdoor") || part.kind().equals("door")) q = q.noOcclusion();
                if (part.kind().equals("wall")) q = q.forceSolidOn();
                return q;
            });
            SET.put(part.id(), block);
            ITEM_SET.put(part.id(), ITEMS.registerSimpleBlockItem(block));
        }
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("city", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.realms_economy.city"))
            .icon(() -> new ItemStack(ITEM_SET.get("city_trade_frame_cross").get()))
            .displayItems((params, out) -> ITEM_SET.values().forEach(i -> out.accept(i.get())))
            .build());

    private CityContent() {
    }

    /** Farba na mape a v náhľade stavby: strechy majú farbu svojho mesta, steny farbu kameňa či omietky. */
    private static MapColor mapColor(String id) {
        if (!id.contains("_tile")) return id.contains("_industry") ? MapColor.DEEPSLATE : id.contains("_harbor") ? MapColor.STONE : MapColor.SAND;
        return id.contains("_trade") ? MapColor.COLOR_RED : id.contains("_finance") ? MapColor.WARPED_STEM : id.contains("_university") ? MapColor.TERRACOTTA_BLUE
                : id.contains("_harbor") ? MapColor.COLOR_LIGHT_BLUE : id.contains("_craft") ? MapColor.COLOR_BROWN : MapColor.DEEPSLATE;
    }

    private static Block create(CityParts.Part part, BlockBehaviour.Properties p) {
        return switch (part.kind()) {
            case "stairs" -> new StairBlock(SET.get(part.id().replace("_stairs", "")).get().defaultBlockState(), p);
            case "slab" -> new SlabBlock(p);
            case "wall" -> new WallBlock(p);
            case "trapdoor" -> new TrapDoorBlock(BlockSetType.OAK, p);
            case "door" -> new DoorBlock(BlockSetType.OAK, p);
            case "glass" -> new TransparentBlock(p);
            case "pane" -> new IronBarsBlock(p);
            default -> new Block(p);
        };
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TABS.register(modBus);
    }
}
