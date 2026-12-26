package sk.realms.economy.client;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import sk.realms.economy.net.ShopVisits;

/** Zákazníci, ktorých server práve poslal k pultom; {@link ShopRenderer} ich kreslí. Každý pult má niekoľko miest, plné miesta nového človeka neukážu. */
public final class ShopCrowd {
    public static final int SLOTS = 4;
    /** Príchod, státie pri pulte, odchod (tiky). */
    public static final int WALK = 50, STAY = 90, WHOLE = 2 * WALK + STAY;

    /** Jeden človek na mieste {@code slot}; {@code seed} drží jeho podobu počas celej návštevy. */
    public record Guest(ShopVisits.Visit visit, long start, int seed) {
        public float age(long now, float partial) { return now - start + partial; }
    }

    private static final Map<BlockPos, Guest[]> AT = new HashMap<>();
    private static Level level;

    private ShopCrowd() {
    }

    public static void accept(ShopVisits v) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (level != mc.level) {
            AT.clear();
            level = mc.level;
        }
        long now = mc.level.getGameTime();
        Guest[] slots = AT.computeIfAbsent(v.pos(), k -> new Guest[SLOTS]);
        int late = 0;
        for (ShopVisits.Visit x : v.visits()) {
            for (int i = 0; i < SLOTS; i++) {
                if (slots[i] != null && slots[i].age(now, 0) < WHOLE) continue;
                slots[i] = new Guest(x, now + late, (int) (now * 31 + i * 7919));
                late += 14;
                break;
            }
        }
    }

    public static Guest[] at(BlockPos pos) { return level == Minecraft.getInstance().level ? AT.get(pos) : null; }

    /** Raz za tik: cinknutie, keď niekto zaplatí, a upratanie pultov, kde už nikto nie je. */
    static void tick(Minecraft mc) {
        if (mc.level == null || level != mc.level) return;
        long now = mc.level.getGameTime();
        for (Iterator<Map.Entry<BlockPos, Guest[]>> it = AT.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, Guest[]> e = it.next();
            boolean any = false;
            for (Guest g : e.getValue()) {
                if (g == null) continue;
                any |= g.age(now, 0) < WHOLE;
                if (g.age(now, 0) == WALK + STAY - 30 && g.visit.why() == 0)
                    mc.level.playLocalSound(e.getKey(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.25F, 0.7F, false);
            }
            if (!any) it.remove();
        }
    }
}
