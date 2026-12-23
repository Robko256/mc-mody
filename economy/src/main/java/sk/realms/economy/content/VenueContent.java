package sk.realms.economy.content;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;

/** Stavebná sada podnikov: zdieľané bloky {@code biz_*}, z ktorých sa skladajú predpripravené stavby. Nemajú predmety, kladie ich hra. */
public final class VenueContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsEconomy.MODID);
    public static final Map<String, DeferredBlock<VenueBlock>> SET = new LinkedHashMap<>();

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
                            .lightLevel(s -> e.light()).noLootTable().noOcclusion().pushReaction(PushReaction.BLOCK)
                            .isValidSpawn((s, l, q, t) -> false).isSuffocating((s, l, q) -> false).isViewBlocking((s, l, q) -> false)));
        }
    }

    private VenueContent() {
    }

    public static void register(IEventBus modBus) { BLOCKS.register(modBus); }
}
