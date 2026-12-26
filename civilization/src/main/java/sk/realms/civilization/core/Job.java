package sk.realms.civilization.core;

import java.util.Locale;

/** Práca obyvateľa. Okrem staviteľa patrí každé povolanie k svojmu pracovisku ({@code Blueprint.Kind#job()}). */
public enum Job {
    NONE,
    BUILDER,
    FARMER,
    COOK,
    FORESTER,
    INNKEEPER,
    BREWER,
    TEACHER,
    HEALER,
    CARPENTER,
    SMITH,
    MASON,
    BAKER,
    MINER,
    COURIER,
    TRADER,
    GUARD,
    KEEPER,
    /** Správca úradu: určuje ho len hráč a pracovisko nemá. */ STEWARD,
    /** Človek kamenného paláca; čo v ňom robí, určuje {@link House.Post}. */ HOST,
    HERBALIST,
    /** Povolania inštitúcií (C9); pravidlá im môže zmeniť ďalší mod. */ FISHER, SHIPWRIGHT, PRIEST, SCHOLAR, CLERK,
    /** Kúpele a aréna. */ BATHER, GLADIATOR;

    public String key() { return name().toLowerCase(Locale.ROOT); }

    public String translationKey(boolean female) {
        return "realms_civilization.job." + key() + (female ? ".f" : ".m");
    }

    /** Má toto povolanie vlastné pracovisko? */
    public boolean workplace() { return ordinal() > BUILDER.ordinal() && this != STEWARD; }

    /** Nástroj, ktorý povolanie opotrebúva, alebo {@code null}. */
    public net.minecraft.world.item.Item tool() {
        return switch (this) {
            case FARMER -> net.minecraft.world.item.Items.IRON_HOE;
            case FORESTER, CARPENTER, SHIPWRIGHT -> net.minecraft.world.item.Items.IRON_AXE;
            case MINER, MASON -> net.minecraft.world.item.Items.IRON_PICKAXE;
            default -> null;
        };
    }

    public static Job of(String name) {
        for (Job j : values()) if (j.name().equals(name)) return j;
        return NONE;
    }
}
