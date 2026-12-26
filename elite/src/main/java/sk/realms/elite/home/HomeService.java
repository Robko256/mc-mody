package sk.realms.elite.home;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import sk.realms.economy.content.CentralSeat;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.core.Order;
import sk.realms.elite.menu.EliteMenu;
import sk.realms.elite.reign.Act;
import sk.realms.elite.reign.Arcana;
import sk.realms.elite.world.EliteService;
import sk.realms.elite.world.InsectEntity;

/** Čo spraví klik na kus domu a mory, ktoré sa rodia v streche. */
public final class HomeService {
    /** Najviac môr v komnate a po koľkých tikoch pribudne ďalšia. */
    private static final int MOTHS = 12, BIRTH = 60;
    /** Pieseň, ktorú klavír zahrá: poltóny od F♯, −1 = pomlka. */
    private static final int[] SONG = {3, 7, 10, 15, 14, 10, 7, -1, 2, 5, 10, 14, 12, 10, 5, -1, 0, 3, 7, 12, 10, 7, 3, -1, 2, 5, 8, 14, 15, -1, 10, 3};
    private static final java.util.Map<net.minecraft.core.GlobalPos, long[]> PLAYING = new java.util.HashMap<>();

    private HomeService() { }

    /** Koho dom vpustí bez zvonenia. */
    static boolean welcome(ServerPlayer sp) { return EliteService.founder(sp); }

    static void use(ServerPlayer sp, BlockPos pos, BlockState s, Piece piece) {
        ServerLevel level = sp.level();
        switch (piece.use) {
            case SEAT -> { if (sp.getMainHandItem().isEmpty() && !sp.isShiftKeyDown()) CentralSeat.sit(sp, pos); }
            case DESK -> EliteMenu.open(sp);
            case STORE -> { if (level.getBlockEntity(pos) instanceof MenuProvider m) sp.openMenu(m); }
            case WARDROBE, MIRROR -> {
                if (EliteService.acting(sp)) EliteService.change(sp);
            }
            case LIGHT -> light(level, pos, s, piece);
            case LIFT -> MotorEntity.call(sp, pos);
            case PIANO -> {
                var at = net.minecraft.core.GlobalPos.of(level.dimension(), pos.immutable());
                if (PLAYING.remove(at) == null) PLAYING.put(at, new long[] {level.getGameTime(), 0});
            }
            case DINNER -> {
                level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.4F, 1.7F);
                // Kto je v dome a má čas, príde k stolu.
                for (var m : level.getEntitiesOfClass(net.minecraft.world.entity.PathfinderMob.class, new AABB(pos).inflate(24, 10, 24))) m.getNavigation().moveTo(pos.getX() + 1.5, pos.getY() - 1, pos.getZ(), 1);
            }
            case RING -> {
                level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2, 1.2F);
                var founder = EliteService.order(level.getServer()).founder();
                ServerPlayer lord = founder == null ? null : level.getServer().getPlayerList().getPlayer(founder);
                if (lord != null && lord != sp) lord.sendSystemMessage(Component.translatable("realms_elite.home.rings", sp.getDisplayName()));
                if (welcome(sp)) MotorEntity.touch(sp, pos);
            }
            case WINDOW -> {
                MotorEntity w = MotorEntity.near(level, pos, 12, MotorBlock.Kind.WINDOW);
                if (w != null) w.toggle();
                level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1, 0.7F);
            }
            case NONE -> { }
        }
    }

    private static void light(ServerLevel level, BlockPos pos, BlockState s, Piece piece) {
        boolean on = !s.getValue(HomeBlock.LIT);
        level.setBlock(pos, s.setValue(HomeBlock.LIT, on), Block.UPDATE_ALL);
        // Lampa má dva diely.
        for (BlockPos q : piece.tall() ? new BlockPos[] {pos.above(), pos.below()} : new BlockPos[0]) if (level.getBlockState(q).is(s.getBlock())) level.setBlock(q, level.getBlockState(q).setValue(HomeBlock.LIT, on), Block.UPDATE_ALL);
        level.playSound(null, pos, on ? SoundEvents.LEVER_CLICK : SoundEvents.WOODEN_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 0.5F, on ? 1.2F : 0.9F);
    }

    /** Okno sa otvorilo: mory z neho vyletia nad mesto. */
    static void moths(ServerLevel level, BlockPos mid, Direction out) {
        Vec3 at = Vec3.atCenterOf(mid);
        for (int i = 0; i < 5; i++) {
            Vec3 from = at.add((level.getRandom().nextDouble() - 0.5) * 8, (level.getRandom().nextDouble() - 0.5) * 8, 0);
            Arcana.fly(level, from, from.add(out.getStepX() * 26 + (level.getRandom().nextDouble() - 0.5) * 16, 4 + level.getRandom().nextDouble() * 8, out.getStepZ() * 26), i % 2 == 0 ? Act.MORA : Act.MORA_BIELA);
        }
    }

    /** Každý tik: klavír hrá a v streche sa rodia mory. */
    public static void tick(ServerLevel level, BlockPos attic, AABB room) {
        PLAYING.entrySet().removeIf(e -> {
            if (e.getKey().dimension() != level.dimension()) return false;
            long[] t = e.getValue();
            if (level.getGameTime() < t[0]) return false;
            int note = SONG[(int) t[1] % SONG.length];
            if (note >= 0) level.playSound(null, e.getKey().pos(), SoundEvents.NOTE_BLOCK_HARP.value(), SoundSource.RECORDS, 1.2F, (float) Math.pow(2, (note - 12) / 12.0));
            t[0] = level.getGameTime() + 6;
            return ++t[1] >= SONG.length * 2L || !(level.getBlockState(e.getKey().pos()).getBlock() instanceof HomeBlock);
        });
        if (level.getGameTime() % BIRTH != 0 || !level.isLoaded(attic) || level.getNearestPlayer(attic.getX(), attic.getY(), attic.getZ(), 40, false) == null) return;
        if (level.getEntitiesOfClass(InsectEntity.class, room).size() >= MOTHS) return;
        InsectEntity m = EliteContent.MOTH.get().create(level, EntitySpawnReason.TRIGGERED);
        if (m == null) return;
        m.snapTo(attic.getX() + (level.getRandom().nextDouble() - 0.5) * 9, attic.getY() + 5 + level.getRandom().nextDouble() * 6, attic.getZ() + (level.getRandom().nextDouble() - 0.5) * 9, level.getRandom().nextFloat() * 360, 0);
        m.species(level.getRandom().nextInt(Order.SPECIES));
        var founder = EliteService.order(level.getServer()).founder();
        if (founder != null) m.claim(founder);
        level.addFreshEntity(m);
    }
}
