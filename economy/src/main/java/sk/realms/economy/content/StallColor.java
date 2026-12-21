package sk.realms.economy.content;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.DyeColor;
import org.jspecify.annotations.Nullable;

/** Farba markízy a vlajky trhového stánku. Majiteľ ju zmení farbivom (napr. modré farbivo → modrý stánok). */
public enum StallColor implements StringRepresentable {
    RED("red"), ORANGE("orange"), YELLOW("yellow"), GREEN("green"), BLUE("blue"), PURPLE("purple");

    private final String id;

    StallColor(String id) {
        this.id = id;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    /** Farbivo → farba stánku; príbuzné odtiene sa zlúčia, ostatné farbivá ({@code null}) stánok neprefarbia. */
    public static @Nullable StallColor fromDye(DyeColor dye) {
        return switch (dye) {
            case RED, BROWN -> RED;
            case ORANGE -> ORANGE;
            case YELLOW -> YELLOW;
            case GREEN, LIME -> GREEN;
            case BLUE, LIGHT_BLUE, CYAN -> BLUE;
            case PURPLE, MAGENTA, PINK -> PURPLE;
            default -> null;
        };
    }
}
