package sk.realms.civilization.build;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.core.Material;

/**
 * Koľko dielov akej suroviny stojí blok stavby. Rovnaká cena sa vráti pri zbúraní, takže stavbou sa nedá nič získať.
 * Zem, zeleň a voda sú zadarmo: patria k pozemku.
 */
public record Cost(Material material, int units) {
    public static final Cost FREE = new Cost(Material.WOOD, 0);
    private static final Map<Block, Cost> CACHE = new ConcurrentHashMap<>();

    public boolean free() { return units == 0; }

    public static Cost of(BlockState state) {
        if (state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) return FREE;
        if (state.getBlock() instanceof BedBlock && state.getValue(BedBlock.PART) == BedPart.HEAD) return FREE;
        Cost c = of(state.getBlock());
        if (c == null) throw new IllegalArgumentException("Blok bez ceny: " + state);
        return c;
    }

    /** Cena bloku, alebo {@code null}, ak ju tabuľka nepozná (plány kontroluje test). */
    public static @Nullable Cost of(Block block) {
        return CACHE.computeIfAbsent(block, b -> {
            Cost c = compute(b);
            return c == null ? new Cost(Material.WOOD, -1) : c;
        }) instanceof Cost c && c.units >= 0 ? c : null;
    }

    private static Cost c(Material m, int units) { return new Cost(m, units); }

    private static @Nullable Cost compute(Block b) {
        BlockState s = b.defaultBlockState();
        String n = BuiltInRegistries.BLOCK.getKey(b).getPath();
        if (s.isAir() || s.liquid() || free(b, s, n)) return FREE;
        // Remeselné kusy s vlastnou cenou.
        switch (n) {
            case "torch", "wall_torch", "redstone_wall_torch", "redstone_torch", "candle", "end_rod" -> { return c(Material.COAL, 1); }
            case "lantern", "iron_chain", "tripwire_hook" -> { return c(Material.IRON, 1); }
            case "glowstone", "sea_lantern" -> { return c(Material.COAL, 4); }
            case "campfire" -> { return c(Material.COAL, 4); }
            case "anvil", "iron_block" -> { return c(Material.IRON, 36); }
            case "iron_trapdoor" -> { return c(Material.IRON, 16); }
            case "heavy_weighted_pressure_plate" -> { return c(Material.IRON, 8); }
            case "blast_furnace" -> { return c(Material.STONE, 32); }
            case "lever" -> { return c(Material.STONE, 1); }
            case "smithing_table", "grindstone" -> { return c(Material.WOOD, 6); }
            case "cake" -> { return c(Material.WHEAT, 12); }
            case "iron_bars", "rail" -> { return c(Material.IRON, 2); }
            case "bell" -> { return c(Material.IRON, 12); }
            case "cauldron", "water_cauldron", "lift" -> { return c(Material.IRON, 16); }
            case "furnace", "smoker", "stove" -> { return c(Material.STONE, 32); }
            // Seno si čata nakosí na pozemku: prvý statok nesmie čakať na pšenicu, ktorú má sám dopestovať.
            case "hay_block", "bamboo_mosaic", "bamboo_mosaic_stairs", "bamboo_mosaic_slab" -> { return FREE; }
            case "flower_pot" -> { return c(Material.CLAY, 4); }
            case "chest", "barrel", "town_hall", "warehouse", "storage_shelf", "drafting_table", "home_book", "cartography_table", "sawhorse", "granary", "tap", "brew_vat", "teacher_desk", "medicine_cabinet", "saw_bench", "ore_board", "market_stall", "city_treasury", "cadastre_book", "guard_post", "den_bar", "guest_book", "secret_cabinet", "bond_chest", "den_table", "herb_counter", "hidden_bed", "night_hive", "drying_rack", "spark_mill", "copper_kettle", "seal_table", "vent_shaft", "spark_fungus", "harbor_desk", "ship_table", "rune_lectern", "office_desk" -> { return c(Material.WOOD, 8); }
            case "crafting_table", "loom", "composter", "lectern", "bookshelf" -> { return c(Material.WOOD, 6); }
            case "memorial_stone", "altar" -> { return c(Material.STONE, 16); }
            case "red_lantern", "listening_tube" -> { return c(Material.IRON, 4); }
            case "stage" -> { return c(Material.WOOD, 4); }
            case "lodge_curtain" -> { return c(Material.WOOL, 8); }
            case "false_wall" -> { return c(Material.STONE, 6); }
            case "forge" -> { return c(Material.IRON, 12); }
            case "mason_bench", "bread_oven" -> { return c(Material.STONE, 16); }
            case "headstone" -> { return c(Material.STONE, 6); }
            case "street_lamp" -> { return c(Material.IRON, 4); }
            case "street_post" -> { return c(Material.IRON, 1); }
            case "path_lamp" -> { return c(Material.COAL, 2); }
            case "path_post" -> { return c(Material.WOOD, 1); }
            case "street_bench", "signpost" -> { return c(Material.WOOD, 4); }
            case "street_planter", "street_drain" -> { return c(Material.STONE, 4); }
            case "ladder" -> { return c(Material.WOOD, 1); }
            default -> { }
        }
        if (b instanceof sk.realms.civilization.content.Furniture || b instanceof sk.realms.civilization.content.Furniture.Table) return n.endsWith("_curtain") ? c(Material.WOOL, 1) : c(Material.WOOD, n.endsWith("_counter") || n.endsWith("_wardrobe") ? 2 : 1);
        if (n.startsWith("korun_")) {
            Material m = n.contains("window") || n.contains("shopfront") ? Material.SAND : n.contains("awning") ? Material.WOOL : n.contains("clock") || n.contains("crest") ? Material.IRON
                    : n.contains("brick") || n.contains("plaster") || n.contains("tile") || n.contains("chimney") ? Material.CLAY : n.contains("vine") ? null
                    : n.contains("frame") || n.contains("joists") || n.contains("beam") || n.contains("boards") || n.contains("door") || n.contains("shutter") || n.contains("flowerbox") || n.contains("sign") ? Material.WOOD : Material.STONE;
            return m == null ? FREE : c(m, m == Material.CLAY || m == Material.STONE || n.contains("boards") ? shape(n, m) : 2);
        }
        if (n.startsWith("town_")) {
            Material m = n.contains("window") || n.contains("casement") || n.contains("glazing") || n.equals("town_arch") ? Material.SAND : n.contains("awning") || n.contains("banner") || n.contains("garland") ? Material.WOOL
                    : n.contains("brick") || n.contains("plaster") ? Material.CLAY : n.contains("goods") || n.contains("flower") ? Material.WOOD : n.contains("lantern") || n.contains("clock") || n.contains("medallion") || n.contains("lion") || n.contains("spout") || n.contains("gong") || n.contains("door") ? Material.IRON : Material.STONE;
            return c(m, m == Material.CLAY || m == Material.STONE ? shape(n, m) : 2);
        }
        if (n.startsWith("potted_")) return c(Material.CLAY, 4);
        if (s.is(BlockTags.BEDS)) return c(Material.WOOL, 12);
        if (s.is(BlockTags.WOOL)) return c(Material.WOOL, 4);
        if (s.is(BlockTags.WOOL_CARPETS)) return c(Material.WOOL, 2);
        if (n.endsWith("glass_pane")) return c(Material.SAND, 2);
        if (n.endsWith("glass")) return c(Material.SAND, 4);
        // Kusy stavebnej sady Economy (stavby podnikov): cena podľa toho, z čoho sú.
        if (n.startsWith("biz_")) return n.equals("biz_plant") ? FREE : n.equals("biz_window") ? c(Material.SAND, 4) : n.equals("biz_lamp") ? c(Material.IRON, 1) : n.equals("biz_glow") ? c(Material.COAL, 2)
                : n.equals("biz_safe") ? c(Material.IRON, 8) : n.startsWith("biz_own") || n.equals("biz_trim") || n.equals("biz_decor") ? c(Material.STONE, 2) : c(Material.WOOD, 4);
        if (n.equals("light") || n.equals("vine")) return FREE;
        Material m = n.contains("_frame") || n.contains("shutter") || n.endsWith("_door") || wood(s, n) ? Material.WOOD
                : n.contains("_tile") || n.contains("copper") || n.contains("plaster") || n.contains("terracotta") || n.contains("mud_brick") || n.startsWith("red_nether_brick") ? Material.CLAY
                : n.contains("sandstone") || n.contains("concrete") || n.equals("sand") ? Material.SAND
                : stone(n) ? Material.STONE : null;
        if (m == null) return null;
        return c(m, shape(n, m));
    }

    private static boolean free(Block b, BlockState s, String n) {
        return b == Blocks.GRAVEL || n.equals("dirt_path") || n.endsWith("_leaves") || b instanceof DoublePlantBlock || s.is(BlockTags.DIRT) || s.is(BlockTags.FLOWERS)
                || s.is(BlockTags.SAPLINGS) || b == Blocks.SHORT_GRASS || b == Blocks.FERN || b == Blocks.DEAD_BUSH || b == Blocks.GRASS_BLOCK || b == Blocks.COARSE_DIRT;
    }

    private static boolean wood(BlockState s, String n) {
        return s.is(BlockTags.LOGS) || s.is(BlockTags.PLANKS) || s.is(BlockTags.WOODEN_STAIRS) || s.is(BlockTags.WOODEN_SLABS) || s.is(BlockTags.WOODEN_FENCES)
                || s.is(BlockTags.FENCE_GATES) || s.is(BlockTags.WOODEN_TRAPDOORS) || s.is(BlockTags.WOODEN_BUTTONS) || s.is(BlockTags.WOODEN_PRESSURE_PLATES)
                || s.is(BlockTags.SIGNS) || s.is(BlockTags.WALL_SIGNS) || n.endsWith("_wood");
    }

    private static boolean stone(String n) {
        for (String k : new String[]{"ashlar", "stone", "granite", "andesite", "diorite", "deepslate", "basalt", "quartz", "prismarine", "nether_brick", "bone_block", "tuff"}) if (n.contains(k)) return true;
        return false;
    }

    private static int shape(String n, Material m) {
        if (n.endsWith("_button") || n.endsWith("_pressure_plate")) return 1;
        if (n.endsWith("_slab")) return m == Material.WOOD ? 1 : 2;
        if (n.endsWith("_stairs") || n.endsWith("_slope") || n.contains("_steep_")) return m == Material.WOOD ? 1 : 3;
        if (n.endsWith("_sign") || n.endsWith("shutter") || n.endsWith("_trapdoor") || n.endsWith("_fence") && m == Material.WOOD || n.endsWith("_fence_gate")) return 2;
        if (n.endsWith("_door")) return 4;
        if (n.endsWith("_planks")) return 1;
        return 4;
    }
}
