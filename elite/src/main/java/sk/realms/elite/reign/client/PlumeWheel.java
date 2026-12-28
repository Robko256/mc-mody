package sk.realms.elite.reign.client;

import static sk.realms.elite.reign.client.PlumeClient.tr;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import sk.realms.economy.client.ui.Wheel;
import sk.realms.economy.mind.Emotion;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.core.Flock.Might;
import sk.realms.elite.core.Senti;
import sk.realms.elite.reign.PlumeNetwork;

/**
 * Koleso Argosa: vpravo pávi vejár so štyrmi mocami, vľavo krídlo mory so štyrmi. Ukáž a pusti, moc sa hneď použije; kto potiahne až za oblúk,
 * použije jej hlbšiu podobu. Rovnako sa vyberá, aký amok vystúpi z pierka, aký cit človeku našepká a na čo z videného sa zmení.
 */
public final class PlumeWheel extends Wheel {
    public enum Kind { MIGHT, SENTI, WHISPER, SEEN }

    /** Najširšie miesto dielika moci; rovnaké ako {@code top} v koleso.cjs. */
    private static final int[] RIM = {338, 338, 338, 338, 300, 300, 396, 392};
    /** Farba citu v poradí {@link Emotion}: hnev, strach, smútok, frustrácia, závisť, ambície, spokojnosť, dôvera, lojalita, pomsta, krivda, náklonnosť. */
    private static final int[] MOOD = {0xFFFF5A4A, 0xFFB08CFF, 0xFF6E8CFF, 0xFFFF9A4A, 0xFFC95AD8, 0xFFFFD25A, 0xFFFFF0C0, 0xFF9AD8FF, 0xFF4A78FF, 0xFFC02A3A, 0xFFA8A0B8, 0xFFFF9AC8};
    private final Kind kind;

    public PlumeWheel(Kind kind) {
        super(tr(switch (kind) {
            case MIGHT -> "might.wheel";
            case SENTI -> "senti.wheel";
            case WHISPER -> "might.whisper";
            case SEEN -> "might.metamorphosis";
        }), kind == Kind.MIGHT ? PlumeClient.KEY : null, switch (kind) {
            case MIGHT -> new Look(art("argos"), 0.5, PlumeClient.BLUE, 232, 237, 237, 232, 183, 188, 260, 246);
            case SENTI -> new Look(art("amoky"), 0, PlumeClient.BLUE, 292);
            case WHISPER -> new Look(art("city"), 0, PlumeClient.MOTH, 262);
            case SEEN -> new Look(null, 0, PlumeClient.BLUE, 260);
        }, switch (kind) {
            case MIGHT -> Might.values().length;
            case SENTI -> Senti.values().length;
            case WHISPER -> Emotion.values().length;
            case SEEN -> Math.max(1, PlumeClient.kinds.size());
        }, kind == Kind.MIGHT && PlumeClient.now != null ? PlumeClient.now.selected() : -1);
        this.kind = kind;
    }

    private static Identifier art(String name) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/gui/koleso/" + name); }

    @Override
    protected void icon(GuiGraphicsExtractor g, int i, int tint) {
        switch (kind) {
            case MIGHT -> PlumeClient.sign(g, Might.of(i).key(), -16, -16, 32, (tint >>> 24) << 24 | (tint == -1 ? 0xFFFFFF : i < 4 ? 0xC3D2FF : 0xE0C8FF));
            case SENTI -> PlumeClient.draw(g, "amok_" + Senti.of(i).key(), -16, -16, 32, tint);
            case WHISPER -> PlumeClient.sign(g, "akuma", -14, -14, 28, (tint >>> 24) << 24 | MOOD[i % MOOD.length] & 0xFFFFFF);
            case SEEN -> {
                g.pose().pushMatrix();
                g.pose().scale(1.8F);
                g.item(egg(i), -8, -8);
                g.pose().popMatrix();
            }
        }
    }

    @Override
    protected void center(GuiGraphicsExtractor g, boolean on) { PlumeClient.sign(g, "oko", -50, -50, 100, -1); }

    @Override
    protected boolean hub() { return kind == Kind.MIGHT; }

    @Override
    protected int rim(int i) { return kind == Kind.MIGHT ? RIM[i] : 0; }

    @Override
    protected int wait(int i, boolean deep) { return kind == Kind.MIGHT ? PlumeClient.wait(i, deep) * 20 : 0; }

    @Override
    protected Component name(int i, boolean deep) {
        if (i < 0) return title;
        if (i == count) return tr("might.authority");
        return switch (kind) {
            case MIGHT -> tr("might." + Might.of(i).key(deep));
            case SENTI -> tr("senti." + Senti.of(i).key());
            case WHISPER -> Component.translatable(Emotion.values()[i].key());
            case SEEN -> seen(i);
        };
    }

    @Override
    protected Component about(int i, boolean deep) {
        return tr(i == count ? "might.authority.short" : switch (kind) {
            case MIGHT -> "might." + Might.of(i).key(deep) + ".short";
            case SENTI -> "senti." + Senti.of(i).key() + ".text";
            case WHISPER -> "might.whisper.pick";
            case SEEN -> "might.metamorphosis.pick";
        });
    }

    @Override
    protected void idle(GuiGraphicsExtractor g, int cx, int y) {
        Component t = kind != Kind.MIGHT || PlumeClient.now == null ? tr(kind == Kind.SENTI ? "senti.wheel.text" : kind == Kind.WHISPER ? "might.whisper.pick" : "might.metamorphosis.pick") : tr("might.wheel.idle", PlumeClient.now.moths(), PlumeClient.now.sleepers());
        sk.realms.economy.client.ui.Ui.snug(g, font, t.getString(), cx, y, width - 16, 0xFFD5D8E6, sk.realms.economy.client.ui.Ui.BODY);
    }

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

    @Override
    protected void done(int i, boolean deep) {
        if (i == count) {
            if (kind == Kind.MIGHT) PlumeClient.send(PlumeNetwork.AUTHORITY, 0);
            return;
        }
        switch (kind) {
            case MIGHT -> PlumeClient.might(i, deep);
            case SENTI -> PlumeClient.send(PlumeNetwork.SUMMON, i);
            case WHISPER -> PlumeClient.send(PlumeNetwork.WHISPER, i);
            case SEEN -> PlumeClient.send(PlumeNetwork.BECOME, i);
        }
    }
}
