package sk.realms.civilization.core;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import sk.realms.civilization.content.CivContent;

/** Na čo slúži pozemok pracoviska: polia a pastvina statku, lesy lesníka. */
public enum ZoneUse {
    WHEAT(Job.FARMER, 0xFFD8B13C, 2, () -> Blocks.WHEAT, () -> Items.WHEAT, 3),
    POTATO(Job.FARMER, 0xFFB98A4A, 2, () -> Blocks.POTATOES, () -> Items.POTATO, 1),
    CARROT(Job.FARMER, 0xFFE07B28, 2, () -> Blocks.CARROTS, () -> Items.CARROT, 1),
    GRAPE(Job.FARMER, 0xFF7B3F8C, 3, () -> CivContent.GRAPE_VINE.get(), () -> CivContent.GRAPES.get(), 1),
    PASTURE(Job.FARMER, 0xFF7FB65A, 1, () -> Blocks.AIR, () -> Items.AIR, 0),
    OAK(Job.FORESTER, 0xFF3F7A33, 3, () -> Blocks.OAK_SAPLING, () -> Items.OAK_LOG, 5),
    BIRCH(Job.FORESTER, 0xFFA9C46C, 3, () -> Blocks.BIRCH_SAPLING, () -> Items.BIRCH_LOG, 5),
    SPRUCE(Job.FORESTER, 0xFF2B5548, 3, () -> Blocks.SPRUCE_SAPLING, () -> Items.SPRUCE_LOG, 5);

    private final Job job;
    private final int color, days, yield;
    private final Supplier<? extends Block> plant;
    private final Supplier<? extends Item> product;

    ZoneUse(Job job, int color, int days, Supplier<? extends Block> plant, Supplier<? extends Item> product, int yield) {
        this.job = job;
        this.color = color;
        this.days = days;
        this.plant = plant;
        this.product = product;
        this.yield = yield;
    }

    public Job job() { return job; }
    /** Farba na mape osady. */
    public int color() { return color; }
    /** Dni rastu (pastvina: ako často dáva úžitok). */
    public int days() { return days; }
    public Block plant() { return plant.get(); }
    public Item product() { return product.get(); }
    /** Úroda z jedného políčka alebo kmene z vysadeného stromu. */
    public int yield() { return yield; }
    public boolean forest() { return job == Job.FORESTER; }
    public boolean field() { return job == Job.FARMER && this != PASTURE; }
    public String translationKey() { return "realms_civilization.zone." + name().toLowerCase(Locale.ROOT); }

    public static List<ZoneUse> of(Job job) { return java.util.Arrays.stream(values()).filter(u -> u.job == job).toList(); }
}
