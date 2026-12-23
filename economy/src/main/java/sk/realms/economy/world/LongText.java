package sk.realms.economy.world;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;

/**
 * Dlhý text v uloženom svete. Jeden text v NBT smie mať najviac 65 535 bajtov a dlhší hra pri ukladaní nahradí prázdnym, čím
 * by sa stav stratil; preto sa delí na kúsky. Staršie uloženie jedným textom sa načíta tiež.
 */
public final class LongText {
    private static final int PIECE = 16_000; // aj trojbajtové znaky sa zmestia

    public static final Codec<String> CODEC = Codec.withAlternative(Codec.STRING.listOf().xmap(p -> String.join("", p), LongText::split), Codec.STRING);

    private LongText() {
    }

    private static List<String> split(String s) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < s.length(); i += PIECE) out.add(s.substring(i, Math.min(s.length(), i + PIECE)));
        return out;
    }
}
