package sk.realms.civilization.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Čo vyrábajú dielne a čo vydá baňa. Recepty držia pomery hry (z jedného polena štyri dosky), výroba teda nič nepridáva.
 * Diamanty a smaragdy tu zámerne nie sú: tie nachádza len hráč.
 */
public enum Recipe {
    PLANKS(Job.CARPENTER, Items.OAK_PLANKS, 4, 3, 128, false, in(Material.WOOD, 1)),
    STICKS(Job.CARPENTER, Items.STICK, 4, 2, 64, false, in(Items.OAK_PLANKS, 2)),
    DOOR(Job.CARPENTER, Items.OAK_DOOR, 3, 12, 6, false, in(Items.OAK_PLANKS, 6)),
    FENCE(Job.CARPENTER, Items.OAK_FENCE, 3, 6, 24, false, in(Items.OAK_PLANKS, 4), in(Items.STICK, 2)),
    LADDER(Job.CARPENTER, Items.LADDER, 3, 5, 12, false, in(Items.STICK, 7)),
    CHEST(Job.CARPENTER, Items.CHEST, 1, 10, 4, false, in(Items.OAK_PLANKS, 8)),
    BED(Job.CARPENTER, Items.WHITE_BED, 1, 20, 2, false, in(Items.WHITE_WOOL, 3), in(Items.OAK_PLANKS, 3)),

    IRON(Job.SMITH, Items.IRON_INGOT, 1, 6, 64, true, in(Items.RAW_IRON, 1)),
    COPPER(Job.SMITH, Items.COPPER_INGOT, 1, 5, 32, true, in(Items.RAW_COPPER, 1)),
    GOLD(Job.SMITH, Items.GOLD_INGOT, 1, 10, 16, true, in(Items.RAW_GOLD, 1)),
    AXE(Job.SMITH, Items.IRON_AXE, 1, 25, 4, false, in(Items.IRON_INGOT, 3), in(Items.STICK, 2)),
    PICKAXE(Job.SMITH, Items.IRON_PICKAXE, 1, 25, 4, false, in(Items.IRON_INGOT, 3), in(Items.STICK, 2)),
    HOE(Job.SMITH, Items.IRON_HOE, 1, 20, 4, false, in(Items.IRON_INGOT, 2), in(Items.STICK, 2)),
    LANTERN(Job.SMITH, Items.LANTERN, 1, 10, 8, false, in(Items.IRON_INGOT, 1), in(Material.COAL, 1), in(Items.STICK, 1)),
    BUCKET(Job.SMITH, Items.BUCKET, 1, 12, 2, false, in(Items.IRON_INGOT, 3)),

    STONE(Job.MASON, Items.STONE, 1, 3, 64, true, in(Items.COBBLESTONE, 1)),
    STONE_BRICKS(Job.MASON, Items.STONE_BRICKS, 4, 6, 64, false, in(Items.STONE, 4)),
    SMOOTH_STONE(Job.MASON, Items.SMOOTH_STONE, 1, 3, 32, true, in(Items.STONE, 1)),
    BRICK(Job.MASON, Items.BRICK, 1, 3, 64, true, in(Items.CLAY_BALL, 1)),
    BRICKS(Job.MASON, Items.BRICKS, 1, 4, 16, false, in(Items.BRICK, 4)),
    FLOWER_POT(Job.MASON, Items.FLOWER_POT, 1, 5, 4, false, in(Items.BRICK, 3)),
    GLASS(Job.MASON, Items.GLASS, 1, 4, 32, true, in(Material.SAND, 1)),

    BREAD(Job.BAKER, Items.BREAD, 1, 3, 192, true, in(Items.WHEAT, 3)),
    BAKED_POTATO(Job.BAKER, Items.BAKED_POTATO, 1, 3, 64, true, in(Items.POTATO, 1)),

    COBBLESTONE(Job.MINER, Items.COBBLESTONE, 160, 4, 512),
    COAL(Job.MINER, Items.COAL, 40, 9, 128),
    RAW_IRON(Job.MINER, Items.RAW_IRON, 24, 14, 64),
    RAW_COPPER(Job.MINER, Items.RAW_COPPER, 24, 12, 32),
    RAW_GOLD(Job.MINER, Items.RAW_GOLD, 6, 40, 16),
    CLAY(Job.MINER, Items.CLAY_BALL, 48, 4, 128),
    SAND(Job.MINER, Items.SAND, 48, 4, 128),

    BOAT(Job.SHIPWRIGHT, Items.OAK_BOAT, 1, 15, 2, false, in(Items.OAK_PLANKS, 5)),
    CHEST_BOAT(Job.SHIPWRIGHT, Items.OAK_CHEST_BOAT, 1, 20, 1, false, in(Items.OAK_BOAT, 1), in(Items.CHEST, 1)),
    BARREL(Job.SHIPWRIGHT, Items.BARREL, 1, 10, 4, false, in(Items.OAK_PLANKS, 7));

    /** Surovina receptu: konkrétny predmet, alebo ktorýkoľvek druh danej suroviny (akékoľvek poleno). */
    public record Input(Item item, Material material, int count) {
        public Item icon() { return material == null ? item : material.item(); }
    }

    private static Input in(Item item, int n) { return new Input(item, null, n); }
    private static Input in(Material m, int n) { return new Input(null, m, n); }

    public final Job job;
    public final Item out;
    public final int yield;
    /** Práca v bodoch (jeden bežný človek, jedna sekunda). */
    public final int work;
    /** Predvolená zásoba, ktorú má osada držať. */
    public final int target;
    public final boolean fuel;
    public final List<Input> inputs;
    /** Koľko kusov denne vydá baňa bežnej kvality na prvej úrovni; 0 = recept dielne. */
    public final int daily;

    Recipe(Job job, Item out, int yield, int work, int target, boolean fuel, Input... inputs) {
        this.job = job;
        this.out = out;
        this.yield = yield;
        this.work = work;
        this.target = target;
        this.fuel = fuel;
        this.inputs = List.of(inputs);
        this.daily = 0;
    }

    Recipe(Job job, Item out, int daily, int work, int target) {
        this.job = job;
        this.out = out;
        this.yield = 1;
        this.work = work;
        this.target = target;
        this.fuel = false;
        this.inputs = List.of();
        this.daily = daily;
    }

    public String key() { return name().toLowerCase(Locale.ROOT); }

    public static List<Recipe> of(Job job) {
        List<Recipe> out = new ArrayList<>();
        for (Recipe r : values()) if (r.job == job) out.add(r);
        return out;
    }

    public static Recipe by(String name) {
        for (Recipe r : values()) if (r.name().equals(name)) return r;
        return null;
    }

    /** Kvalita ložiska v percentách, daná polohou bane. Kameň je všade, z ostatného vždy niečo chýba. */
    public static int quality(Recipe ore, long seed) {
        long h = seed * 0x9E3779B97F4A7C15L + ore.ordinal() * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        int roll = (int) Math.floorMod(h ^ h >>> 31, 100L);
        if (ore == COBBLESTONE) return 80 + roll * 40 / 100;
        boolean basic = ore == COAL || ore == RAW_IRON;
        if (!basic && roll < 30) return 0;
        return 60 + roll * 80 / 100;
    }

    /** Denná hranica ťažby: kvalita ložiska a každá ďalšia štôlňa pridá polovicu základu. */
    public int limit(long seed, int level) { return daily * quality(this, seed) / 100 * (1 + level) / 2; }
}
