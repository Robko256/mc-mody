package sk.realms.civilization.content;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import sk.realms.civilization.core.Lab;
import sk.realms.civilization.core.Substance;
import sk.realms.civilization.world.PlayerHabits;

/** Balíček vymyslenej látky s kvalitou, riedením a pečaťou dielne. */
public class SubstanceItem extends Item {
    /** Čo je na obale. */
    public record Pack(int grade, int dilution, int seal) {
        public static final Codec<Pack> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, 2).fieldOf("grade").forGetter(Pack::grade),
                Codec.intRange(0, 100).fieldOf("dilution").forGetter(Pack::dilution),
                Codec.intRange(0, Lab.SEALS - 1).fieldOf("seal").forGetter(Pack::seal)).apply(i, Pack::new));
        public static final StreamCodec<ByteBuf, Pack> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Pack::grade, ByteBufCodecs.VAR_INT, Pack::dilution, ByteBufCodecs.VAR_INT, Pack::seal, Pack::new);
        static final Pack PLAIN = new Pack(0, 0, 0);

        public Substance.Grade quality() { return Substance.Grade.values()[grade]; }
    }

    private final Substance what;

    public SubstanceItem(Properties properties, Substance what) {
        super(properties);
        this.what = what;
    }

    private static Pack pack(ItemStack stack) { return stack.getOrDefault(CivContent.PACK.get(), Pack.PLAIN); }

    public static ItemStack stack(Lab.Lot l) {
        ItemStack out = new ItemStack(l.what().item(), l.count());
        out.set(CivContent.PACK.get(), new Pack(l.grade().ordinal(), l.dilution(), l.seal()));
        return out;
    }

    /** Záznam pre skrýšu, alebo {@code null}, ak predmet nie je látka. */
    public static Lab.Lot lot(ItemStack stack) {
        if (!(stack.getItem() instanceof SubstanceItem i)) return null;
        Pack p = pack(stack);
        return new Lab.Lot(i.what, p.quality(), p.dilution, p.seal, stack.getCount());
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        Pack p = pack(stack);
        ItemStack left = super.finishUsingItem(stack, level, entity);
        if (entity instanceof ServerPlayer player) PlayerHabits.take(player, what, p);
        return left;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        Pack p = pack(stack);
        lines.accept(Component.translatable(what.translationKey() + ".about").withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("realms_civilization.pack.grade", Component.translatable(p.quality().translationKey()), p.dilution).withStyle(ChatFormatting.GOLD));
        lines.accept(Component.translatable("realms_civilization.pack.hook", what.hook()).withStyle(ChatFormatting.RED));
    }
}
