package sk.realms.elite.reign;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Ultrakuma (moc agenta) a amok (život stvorenej bytosti). Predmet je len odkaz: číslo záznamu a poradové číslo, ktoré sa pri každej
 * strate zmení, takže skopírovaný alebo starý kus sa rozpadne a nič neurobí. Rozbije ho každý, kto naň v zakrádaní klikne.
 */
public class AnchorItem extends Item {
    /** Záznam a platné číslo. */
    public record Link(int servant, int serial) {
        public static final com.mojang.serialization.Codec<Link> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
                com.mojang.serialization.Codec.INT.fieldOf("servant").forGetter(Link::servant), com.mojang.serialization.Codec.INT.fieldOf("serial").forGetter(Link::serial)).apply(i, Link::new));
        public static final net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, Link> STREAM = net.minecraft.network.codec.StreamCodec.composite(
                net.minecraft.network.codec.ByteBufCodecs.VAR_INT, Link::servant, net.minecraft.network.codec.ByteBufCodecs.VAR_INT, Link::serial, Link::new);
    }

    public AnchorItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) {
            ReignService.shatter(sp.level(), player.getItemInHand(hand), sp.position().add(0, 1, 0));
            return InteractionResult.SUCCESS_SERVER;
        }
        return InteractionResult.SUCCESS;
    }

    /** Zhorí, vybuchne alebo spadne do lávy: moc je preč aj tak. */
    @Override
    public void onDestroyed(ItemEntity entity) {
        if (entity.level() instanceof net.minecraft.server.level.ServerLevel l) ReignService.shatter(l, entity.getItem(), entity.position());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        out.accept(Component.translatable(getDescriptionId() + ".hint").withStyle(ChatFormatting.GRAY));
    }
}
