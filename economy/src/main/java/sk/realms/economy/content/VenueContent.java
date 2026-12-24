package sk.realms.economy.content;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;

/** Stavebná sada podnikov: zdieľané bloky {@code biz_*}, z ktorých sa skladajú predpripravené stavby. Okrem výťahu nemajú predmety, kladie ich hra. */
public final class VenueContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsEconomy.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsEconomy.MODID);
    public static final Map<String, DeferredBlock<VenueBlock>> SET = new LinkedHashMap<>();

    /** Výťah do vysokých budov; ako jediný blok sady sa dá vyrobiť a položiť aj mimo stavieb. */
    public static final DeferredBlock<LiftBlock> LIFT = BLOCKS.registerBlock("lift", LiftBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(3F, 6F).sound(SoundType.COPPER).lightLevel(s -> 10).requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> LIFT_ITEM = ITEMS.registerSimpleBlockItem(LIFT);

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, RealmsEconomy.MODID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<VenueOrder>> ORDER = COMPONENTS.registerComponentType("venue_order",
            b -> b.persistent(VenueOrder.CODEC).networkSynchronized(VenueOrder.STREAM_CODEC));
    /** Dáva ho len register firiem majiteľovi firmy; nemá recept ani miesto v kreatívnej záložke. */
    public static final DeferredItem<VenuePlanItem> PLAN = ITEMS.registerItem("venue_plan", VenuePlanItem::new, p -> p.stacksTo(1));

    static {
        for (VenueParts.Entry e : VenueParts.all().values()) {
            SoundType sound = switch (e.sound()) {
                case "metal" -> SoundType.METAL;
                case "glass" -> SoundType.GLASS;
                case "grass" -> SoundType.GRASS;
                case "stone" -> SoundType.STONE;
                default -> SoundType.WOOD;
            };
            SET.put(e.id(), BLOCKS.registerBlock(e.id(), p -> VenueBlock.create(e, p),
                    p -> p.mapColor(sound == SoundType.WOOD ? MapColor.WOOD : sound == SoundType.GRASS ? MapColor.PLANT : MapColor.STONE).strength(2F, 6F).sound(sound)
                            .lightLevel(s -> e.light() > 0 && s.getValue(VenueBlock.LIT) ? e.light() : 0).noLootTable().noOcclusion().pushReaction(PushReaction.BLOCK)
                            .isValidSpawn((s, l, q, t) -> false).isSuffocating((s, l, q) -> false).isViewBlocking((s, l, q) -> false)));
        }
    }

    private VenueContent() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        LiftBlock.register(NeoForge.EVENT_BUS);
    }
}
