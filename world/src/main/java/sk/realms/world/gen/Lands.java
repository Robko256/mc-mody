package sk.realms.world.gen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import sk.realms.world.RealmsWorld;
import sk.realms.world.content.Blocks;
import terrablender.api.Region;
import terrablender.api.RegionType;
import terrablender.api.Regions;
import terrablender.api.SurfaceRuleManager;

/** Kraje dvanástich národov v bežnom svete. Jediná trieda, ktorá pozná TerraBlender. */
public final class Lands {
    /** Národ a kraje hry, ktorých podnebie preberá; na zvyšku sveta ostávajú pôvodné kraje. */
    public enum Land {
        DWARF(Biomes.WINDSWEPT_HILLS, Biomes.WINDSWEPT_GRAVELLY_HILLS, Biomes.WINDSWEPT_FOREST, Biomes.STONY_PEAKS, Biomes.STONY_SHORE),
        ELF(Biomes.FOREST, Biomes.BIRCH_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST),
        DUSK(Biomes.DARK_FOREST, Biomes.OLD_GROWTH_SPRUCE_TAIGA, Biomes.OLD_GROWTH_PINE_TAIGA),
        HILL(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS),
        DRAKE(Biomes.BADLANDS, Biomes.ERODED_BADLANDS, Biomes.WOODED_BADLANDS, Biomes.JUNGLE, Biomes.BAMBOO_JUNGLE),
        ORC(Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU, Biomes.WINDSWEPT_SAVANNA),
        GOBLIN(Biomes.SWAMP, Biomes.MANGROVE_SWAMP),
        SEA(Biomes.BEACH, Biomes.LUKEWARM_OCEAN, Biomes.WARM_OCEAN),
        GIANT(Biomes.SNOWY_PLAINS, Biomes.ICE_SPIKES, Biomes.SNOWY_TAIGA, Biomes.FROZEN_PEAKS, Biomes.JAGGED_PEAKS, Biomes.SNOWY_SLOPES, Biomes.GROVE),
        BIRD(Biomes.MEADOW, Biomes.FLOWER_FOREST, Biomes.CHERRY_GROVE),
        FOX(Biomes.TAIGA, Biomes.SPARSE_JUNGLE),
        DUNE(Biomes.DESERT);

        public final ResourceKey<Biome> biome = ResourceKey.create(Registries.BIOME, RealmsWorld.id(key()));
        private final List<ResourceKey<Biome>> instead;

        @SafeVarargs
        Land(ResourceKey<Biome>... instead) { this.instead = List.of(instead); }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    private Lands() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(() -> {
            Regions.register(new Nations());
            SurfaceRuleManager.addSurfaceRules(SurfaceRuleManager.RuleCategory.OVERWORLD, RealmsWorld.MODID, rules());
        }));
    }

    private static final class Nations extends Region {
        Nations() { super(RealmsWorld.id("nations"), RegionType.OVERWORLD, 14); }

        @Override
        public void addBiomes(Registry<Biome> biomes, Consumer<com.mojang.datafixers.util.Pair<Climate.ParameterPoint, ResourceKey<Biome>>> out) {
            addModifiedVanillaOverworldBiomes(out, b -> {
                for (Land l : Land.values()) l.instead.forEach(from -> b.replaceBiome(from, l.biome));
            });
        }
    }

    private static SurfaceRules.RuleSource rules() {
        List<SurfaceRules.RuleSource> all = new ArrayList<>();
        for (Land l : Land.values()) {
            var turf = block(l, "turf");
            var soil = block(l, "soil");
            var rock = block(l, "rock");
            all.add(SurfaceRules.ifTrue(SurfaceRules.isBiome(l.biome), SurfaceRules.sequence(
                    SurfaceRules.ifTrue(SurfaceRules.abovePreliminarySurface(), SurfaceRules.sequence(
                            SurfaceRules.ifTrue(SurfaceRules.steep(), rock),
                            SurfaceRules.ifTrue(SurfaceRules.ON_FLOOR, SurfaceRules.ifTrue(SurfaceRules.waterBlockCheck(l == Land.SEA ? -64 : -1, 0), turf)),
                            SurfaceRules.ifTrue(SurfaceRules.UNDER_FLOOR, soil))),
                    SurfaceRules.ifTrue(SurfaceRules.yBlockCheck(VerticalAnchor.absolute(35), 0), rock))));
        }
        return SurfaceRules.sequence(all.toArray(SurfaceRules.RuleSource[]::new));
    }

    private static SurfaceRules.RuleSource block(Land l, String part) { return SurfaceRules.state(Blocks.get(l.key() + "_" + part).defaultBlockState()); }
}
