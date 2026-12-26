package sk.realms.elite.reign.client;

import static sk.realms.elite.reign.client.PlumeClient.tr;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.mind.Emotion;
import sk.realms.elite.core.Flock.Might;
import sk.realms.elite.core.Senti;
import sk.realms.elite.reign.PlumeNetwork;

/**
 * Koleso Argosa: vpravo štyri moci páva, vľavo štyri mory; drž kláves, ukáž smer a pusti, v strede sa roztvorí pávie koleso. Rovnako
 * sa vyberá, aké sentimonštrum vystúpi z pierka, aký cit človeku našepká a na čo z videného sa zmení.
 */
public final class PlumeWheel extends Screen {
    public enum Kind { MIGHT, SENTI, WHISPER, SEEN }

    private static final int DARK = 0xFF0B0E18, WHITE = 0xFFFFFFFF, SILVER = 0xFFC8D0E0;
    /** Farba citu v poradí {@link Emotion}: hnev, strach, smútok, frustrácia, závisť, ambície, spokojnosť, dôvera, lojalita, pomsta, krivda, náklonnosť. */
    private static final int[] MOOD = {0xFFFF5A4A, 0xFFB08CFF, 0xFF6E8CFF, 0xFFFF9A4A, 0xFFC95AD8, 0xFFFFD25A, 0xFFFFF0C0, 0xFF9AD8FF, 0xFF4A78FF, 0xFFC02A3A, 0xFFA8A0B8, 0xFFFF9AC8};
    private final Kind kind;
    private final boolean mights;
    private final int n, radius, disc;
    /** Vybrané miesto, n = stred, −1 = nič. */
    private int picked = -1;
    /** Snímky na kontrolu: koleso ukazuje na túto položku bez myši (−1 = vypnuté). */
    public static int point = -1;

    public PlumeWheel(Kind kind) {
        super(tr(switch (kind) {
            case MIGHT -> "might.wheel";
            case SENTI -> "senti.wheel";
            case WHISPER -> "might.whisper";
            case SEEN -> "might.metamorphosis";
        }));
        this.kind = kind;
        mights = kind == Kind.MIGHT;
        n = switch (kind) {
            case MIGHT -> Might.values().length;
            case SENTI -> Senti.values().length;
            case WHISPER -> Emotion.values().length;
            case SEEN -> Math.max(1, PlumeClient.kinds.size());
        };
        radius = mights ? 78 : kind == Kind.SENTI ? 100 : 90;
        disc = mights ? 24 : kind == Kind.SENTI ? 17 : 19;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) { g.fill(0, 0, width, height, 0x70080A12); }

    /** Prvá moc páva je hore vpravo, posledná moc mory hore vľavo. */
    private double angle(double i) { return -Math.PI / 2 + (i + (mights ? 0.5 : 0)) * Math.PI * 2 / n; }

    private int cy() { return height / 2 - 20; }

    private int at(double mx, double my) {
        double dx = mx - width / 2.0, dy = my - cy(), d = Math.hypot(dx, dy);
        if (d < 28) return n;
        return d > radius + 46 ? -1 : Math.floorMod((int) Math.round((Math.atan2(dy, dx) + Math.PI / 2) / (Math.PI * 2 / n) - (mights ? 0.5 : 0)), n);
    }

    private static int color(boolean blue, boolean on) { return blue ? on ? 0xFF2A4FD8 : 0xFF14225E : on ? 0xFF6E32C8 : 0xFF341A5C; }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        picked = point >= 0 ? point : at(mouseX, mouseY);
        int cx = width / 2, cy = cy();
        Ui.disc(g, cx, cy, radius + disc + 5, 0, 0xB00B0E18);
        Ui.disc(g, cx, cy, radius + disc + 5, radius + disc + 4, SILVER);
        // Od stredu k vybranému miestu vedie pierko alebo cesta mory z bodiek.
        if (picked >= 0 && picked < n) for (int i = 0; i < 8; i++) {
            double r = 34 + i * (radius - disc - 36) / 7.0;
            int x = cx + (int) Math.round(Math.cos(angle(picked)) * r), y = cy + (int) Math.round(Math.sin(angle(picked)) * r);
            g.fill(x - 1, y - 1, x + 1, y + 1, blue(picked) ? PlumeClient.BLUE : PlumeClient.MOTH);
        }
        for (int i = 0; i < n; i++) {
            int x = cx + (int) Math.round(Math.cos(angle(i)) * radius), y = cy + (int) Math.round(Math.sin(angle(i)) * radius), wait = mights ? PlumeClient.wait(i, false) : 0;
            boolean on = i == picked, chosen = mights && PlumeClient.now != null && i == PlumeClient.now.selected();
            Ui.disc(g, x, y, disc + 1, 0, DARK);
            Ui.disc(g, x, y, disc, 0, on ? WHITE : chosen ? PlumeClient.GOLD : blue(i) ? 0xFF3E5BB8 : 0xFF6B48A0);
            Ui.disc(g, x, y, disc - 2, 0, color(blue(i), on));
            int s = disc * 2 - (mights ? 14 : 8);
            if (kind == Kind.SEEN) g.item(egg(i), x - 8, y - 8);
            else if (kind == Kind.WHISPER) PlumeClient.draw(g, "noc", x - s / 2, y - s / 2, s, MOOD[i % MOOD.length]);
            else PlumeClient.draw(g, mights ? Might.of(i).icon : "amok_" + Senti.of(i).key(), x - s / 2, y - s / 2, s, wait != 0 ? 0x60FFFFFF : -1);
            if (wait == 0) continue;
            String t = Integer.toString(wait);
            int w = Ui.width(font, t, Ui.BOLD);
            g.fill(x - w / 2 - 3, y + 6, x + w / 2 + 3, y + 18, 0xD00B0E18);
            Ui.bold(g, font, Component.literal(t), x - w / 2, y + 8, 60, WHITE);
        }
        Ui.disc(g, cx, cy, 27, 0, picked == n ? WHITE : SILVER);
        Ui.disc(g, cx, cy, 25, 0, picked == n && mights ? color(true, true) : DARK);
        PlumeClient.draw(g, mights ? "oci" : kind == Kind.WHISPER ? "noc" : kind == Kind.SEEN ? "dvojnik" : "pierko", cx - 18, cy - 18, 36, -1);
        int w = 330, x0 = cx - w / 2, h = mights ? 66 : 46, y0 = Math.min(height - h - 2, cy + radius + disc + 10);
        Skin.ELITE.panel(g, x0, y0, x0 + w, y0 + h, picked >= 0);
        if (mights && picked >= 0 && picked < n) {
            Might m = Might.of(picked);
            int half = w / 2 - 12;
            for (int d = 0; d < 2; d++) {
                String key = "might." + m.key(d == 1);
                int x = x0 + 8 + d * (half + 8);
                Ui.bold(g, font, tr(key), x, y0 + 5, half - 50, WHITE);
                Component press = tr(d == 0 ? "might.tap" : "might.hold", PlumeClient.KEY.getTranslatedKeyMessage());
                Ui.text(g, font, press, x + half - Ui.width(font, press.getString()), y0 + 5, 60, m.peacock() ? PlumeClient.BLUE : PlumeClient.MOTH);
                Ui.wrap(g, font, tr(key + ".text"), x, y0 + 17, half, Skin.ELITE.ink(), 5);
            }
            return;
        }
        Component name, text;
        if (picked < 0) {
            name = title;
            text = tr(kind == Kind.SENTI ? "senti.wheel.text" : mights ? "might.wheel.text" : kind == Kind.WHISPER ? "might.whisper.text" : "might.metamorphosis.text");
        } else if (picked == n) {
            name = tr(mights ? "might.authority" : kind == Kind.SENTI ? "senti.wheel.close" : "might.close");
            text = tr(mights ? "might.authority.text" : kind == Kind.SENTI ? "senti.wheel.close.text" : "might.close.text");
        } else if (kind == Kind.SENTI) {
            name = tr("senti." + Senti.of(picked).key());
            text = tr("senti." + Senti.of(picked).key() + ".text");
        } else if (kind == Kind.WHISPER) {
            name = Component.translatable(Emotion.values()[picked].key());
            text = tr("might.whisper.pick");
        } else {
            name = seen(picked);
            text = tr("might.metamorphosis.pick");
        }
        Ui.bold(g, font, name, x0 + 8, y0 + 5, w - 16, WHITE);
        Ui.wrap(g, font, text, x0 + 8, y0 + 17, w - 14, Skin.ELITE.ink(), 3);
    }

    private boolean blue(int i) { return kind == Kind.SENTI || kind == Kind.SEEN || mights && i < 4; }

    private static Component seen(int i) {
        if (i >= PlumeClient.kinds.size()) return Component.empty();
        String name = PlumeClient.names.get(i);
        return name.isEmpty() ? Component.translatable(net.minecraft.util.Util.makeDescriptionId("entity", Identifier.parse(PlumeClient.kinds.get(i)))) : sk.realms.economy.mind.Folk.name(name);
    }

    /** Tvor má svoje vajíčko, človek hlavu. */
    private static ItemStack egg(int i) {
        if (i >= PlumeClient.kinds.size()) return ItemStack.EMPTY;
        Identifier kind = Identifier.parse(PlumeClient.kinds.get(i));
        return BuiltInRegistries.ITEM.getOptional(kind.withSuffix("_spawn_egg")).map(ItemStack::new).orElseGet(() -> new ItemStack(Items.PLAYER_HEAD));
    }

    private void choose(int i) {
        onClose();
        if (i < 0) return;
        if (i == n) {
            if (mights) PlumeClient.send(PlumeNetwork.AUTHORITY, 0);
            return;
        }
        PlumeClient.send(switch (kind) {
            case MIGHT -> PlumeNetwork.SELECT;
            case SENTI -> PlumeNetwork.SUMMON;
            case WHISPER -> PlumeNetwork.WHISPER;
            case SEEN -> PlumeNetwork.BECOME;
        }, i);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        choose(at(event.x(), event.y()));
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (mights && PlumeClient.KEY.matches(event)) {
            choose(picked);
            return true;
        }
        return super.keyReleased(event);
    }
}
