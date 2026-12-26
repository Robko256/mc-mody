package sk.realms.elite.home;

import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;

/** Tlačidlá vo výťahu: poschodia posiela server ako čísla (najviac {@link #MOST}), klik odošle výšku. */
public final class LiftMenu extends AbstractContainerMenu {
    public static final int MOST = 7;
    private final @Nullable MotorEntity motor;
    /** Pre každé podlažie výška + 1 (0 = žiadne) a číslo mena; posledný údaj je, kde kabína stojí. */
    private final DataSlot[] up = new DataSlot[MOST], floor = new DataSlot[MOST];
    private final DataSlot at = DataSlot.standalone();

    public LiftMenu(int id, @Nullable MotorEntity motor) {
        super(HomeContent.LIFT_MENU.get(), id);
        this.motor = motor;
        List<MotorEntity.Stop> stops = motor == null ? List.of() : motor.stops();
        for (int i = 0; i < MOST; i++) {
            addDataSlot(up[i] = DataSlot.standalone());
            addDataSlot(floor[i] = DataSlot.standalone());
            if (i >= stops.size()) continue;
            up[i].set(stops.get(i).up() + 1);
            floor[i].set(stops.get(i).floor());
        }
        addDataSlot(at);
        if (motor != null) at.set(motor.at());
    }

    static void open(ServerPlayer sp, MotorEntity m) { sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new LiftMenu(id, m), Component.translatable("realms_elite.home.lift"))); }

    /** Výška i-teho podlažia, −1 = nie je. */
    public int up(int i) { return up[i].get() - 1; }

    public int floor(int i) { return floor[i].get(); }

    public int at() { return at.get(); }

    void go(ServerPlayer sp, int up) {
        if (motor == null || motor.isRemoved()) return;
        sp.closeContainer();
        motor.go(up);
    }

    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
    @Override public boolean stillValid(Player player) { return motor == null || !motor.isRemoved() && player.distanceToSqr(motor.getBlockPos().getX() + 0.5, player.getY(), motor.getBlockPos().getZ() + 0.5) < 64; }

    public record Go(int menu, int up) implements CustomPacketPayload {
        public static final Type<Go> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "lift_go"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Go> CODEC = StreamCodec.of((b, g) -> b.writeVarInt(g.menu).writeVarInt(g.up), b -> new Go(b.readVarInt(), b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
