package sk.realms.economy.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.net.AmountRequest;

/** Políčko na napísanie sumy (len číslice, max. 9) a odoslanie požiadavky serveru. */
final class AmountInput {
    private AmountInput() {
    }

    static EditBox create(Font font, int x, int y, int w, int h) {
        EditBox box = new EditBox(font, x, y, w, h, Component.translatable("realms_economy.bank.amount_field"));
        box.setMaxLength(9);
        box.setFilter(s -> s.isEmpty() || s.chars().allMatch(Character::isDigit));
        box.setHint(sk.realms.economy.client.ui.Ui.hint(Component.translatable("realms_economy.bank.amount_hint")));
        return box;
    }

    /** Napísaná suma, 0 ak je políčko prázdne. */
    static long value(EditBox box) {
        String s = box.getValue();
        if (s.isEmpty()) return 0;
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static void send(int containerId, int action, long amount) {
        if (amount > 0 && amount <= AmountRequest.MAX) ClientPacketDistributor.sendToServer(new AmountRequest(containerId, action, amount));
    }

    /** Kým sa píše do políčka, klávesy (E, čísla 1–9) nezatvárajú okno ani nepresúvajú predmety. Ako kováčska stolica. */
    static boolean consumesKey(EditBox box, KeyEvent event) {
        return box.isFocused() && (box.keyPressed(event) || box.canConsumeInput()) && !event.isEscape();
    }
}
