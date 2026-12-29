package sk.realms.world.folk;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.world.RealmsWorld;

/** Obyvatelia, strážcovia a vládcovia národov. Zoznam a modely robí tools/art/world/postavy.py. */
public final class Folks {
    /** Rozmery tela, výdrž a sila; boss má pruh života a útočí sám. */
    public record Kind(String key, float width, float height, int health, int damage, float speed, boolean boss) { }

    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(RealmsWorld.MODID);
    public static final Map<Kind, DeferredHolder<EntityType<?>, EntityType<Folk>>> ALL = new LinkedHashMap<>();

    static {
        for (String line : RealmsWorld.list("postavy.txt")) {
            String[] a = line.split(" ");
            Kind k = new Kind(a[0], Float.parseFloat(a[1]), Float.parseFloat(a[2]), Integer.parseInt(a[3]), Integer.parseInt(a[4]), Float.parseFloat(a[5]), a[6].equals("1"));
            ALL.put(k, ENTITIES.registerEntityType(k.key(), Folk::new, k.boss() ? MobCategory.MONSTER : MobCategory.CREATURE, t -> {
                t.sized(k.width(), k.height()).eyeHeight(k.height() * 0.88F).clientTrackingRange(12);
                // vládcovia bývajú pri láve, nesmú v nej zhorieť skôr, než k nim hráč príde
                return k.boss() || k.key().startsWith("drake") ? t.fireImmune() : t;
            }));
        }
    }

    private Folks() {
    }

    static Kind kind(EntityType<?> type) {
        for (var e : ALL.entrySet()) if (e.getValue().get() == type) return e.getKey();
        throw new IllegalStateException(String.valueOf(type));
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> ALL.forEach((k, t) -> e.put(t.get(), Folk.createMobAttributes().add(Attributes.MAX_HEALTH, k.health()).add(Attributes.ATTACK_DAMAGE, k.damage())
                .add(Attributes.MOVEMENT_SPEED, k.speed()).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, k.boss() ? 1 : 0).build())));
    }
}
