package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Random;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;

/** Návštevník krčmy: vie remeslo a usadí sa, keď dostane, čo žiada. V deň {@code leaves} odíde ďalej. */
public record Guest(Citizen citizen, Job trade, ItemStackTemplate wish, int count, long leaves) {
    public static final Codec<Guest> CODEC = RecordCodecBuilder.create(i -> i.group(
            Citizen.CODEC.fieldOf("citizen").forGetter(Guest::citizen),
            Codec.STRING.xmap(Job::of, Job::name).fieldOf("trade").forGetter(Guest::trade),
            ItemStackTemplate.CODEC.fieldOf("wish").forGetter(Guest::wish),
            Codec.INT.fieldOf("count").forGetter(Guest::count),
            Codec.LONG.fieldOf("leaves").forGetter(Guest::leaves)).apply(i, Guest::new));

    /** Lepší remeselník žiada viac. */
    public static Guest of(Citizen c, Random rng, long day) {
        Job[] trades = {Job.FARMER, Job.COOK, Job.FORESTER, Job.INNKEEPER, Job.BREWER, Job.TEACHER, Job.HEALER};
        Job trade = trades[rng.nextInt(trades.length)];
        int skill = 15 + rng.nextInt(56);
        c.setSkill(trade, skill);
        record Wish(ItemStackTemplate item, int base) { }
        List<Wish> wishes = List.of(new Wish(new ItemStackTemplate(Items.BREAD), 6), new Wish(new ItemStackTemplate(Items.OAK_LOG), 12),
                new Wish(new ItemStackTemplate(Items.WHITE_WOOL), 3), new Wish(new ItemStackTemplate(Items.IRON_INGOT), 2), new Wish(new ItemStackTemplate(Drink.BEER.item()), 4));
        Wish w = wishes.get(rng.nextInt(wishes.size()));
        return new Guest(c, trade, w.item, Math.max(1, w.base * (50 + skill) / 60), day + 3);
    }
}
