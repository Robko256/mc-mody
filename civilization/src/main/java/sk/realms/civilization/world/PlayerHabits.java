package sk.realms.civilization.world;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.content.SubstanceItem;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Habits;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Substance;

/** Návyk hráča: účinok, dojazd, chuť na ďalšiu a tri odvary na ošetrovni. Trvalý následok neexistuje. */
public final class PlayerHabits {
    /** Účinok trvá najviac tri minúty, dojazd najviac dve a pol. */
    private static final int EFFECT = 3600, CRASH = 1500;

    private PlayerHabits() {
    }

    public static Habits.Habit of(ServerPlayer player) { return player.getData(CivContent.HABIT.get()); }

    private static void give(ServerPlayer p, Holder<MobEffect> e, int ticks, int amplifier) { p.addEffect(new MobEffectInstance(e, ticks, amplifier, false, false, true)); }

    public static void take(ServerPlayer player, Substance what, SubstanceItem.Pack pack) {
        if (!RingService.substances()) return;
        Habits.Habit h = of(player);
        long day = CivilizationService.day(player.level().getServer());
        // Riedená dávka účinkuje slabšie, návyk však robí rovnaký.
        int ticks = EFFECT * h.effect() / 100 * (100 - pack.dilution() / 2) / 100;
        boolean treated = h.detox > 0;
        h.take(what);
        h.dose = day;
        h.hard = h.crash(pack.quality());
        h.crash = player.level().getGameTime() + ticks;
        switch (what) {
            case MIST -> {
                give(player, MobEffects.REGENERATION, ticks, 0);
                give(player, MobEffects.SLOWNESS, ticks, 0);
                player.removeEffect(MobEffects.DARKNESS);
            }
            case SPARK -> {
                give(player, MobEffects.HASTE, ticks, 1);
                give(player, MobEffects.SPEED, ticks, 0);
            }
            case HONEY -> {
                give(player, MobEffects.RESISTANCE, ticks, 1);
                give(player, MobEffects.ABSORPTION, ticks, 1);
            }
        }
        player.setData(CivContent.HABIT.get(), h);
        player.sendOverlayMessage(Component.translatable("realms_civilization.habit.level", h.level));
        if (treated) player.sendSystemMessage(Component.translatable("realms_civilization.rehab.broken"));
    }

    /** Každých päť sekúnd: začiatok dojazdu, chuť na ďalšiu a raz za deň pokles návyku. */
    public static void tick(ServerPlayer player) {
        if (!player.hasData(CivContent.HABIT.get())) return;
        Habits.Habit h = of(player);
        if (h.empty() || !RingService.substances()) return;
        long time = player.level().getGameTime(), day = CivilizationService.day(player.level().getServer());
        if (h.crash > 0 && time >= h.crash) {
            int ticks = CRASH * h.hard / 100;
            h.crash = 0;
            give(player, MobEffects.WEAKNESS, ticks, 0);
            give(player, h.what == Substance.MIST ? MobEffects.MINING_FATIGUE : MobEffects.HUNGER, ticks, 0);
            if (h.what == Substance.HONEY) give(player, MobEffects.SLOWNESS, ticks, 1);
            player.sendOverlayMessage(Component.translatable("realms_civilization.habit.crash"));
        }
        if (h.seen != day) {
            boolean skipped = h.seen >= 0;
            h.seen = day;
            if (h.risk > 0 && skipped) h.risk--;
            if (h.detox > 0 && h.brew < day - 1) {
                h.detox = 0;
                player.sendSystemMessage(Component.translatable("realms_civilization.rehab.broken"));
            }
            if (skipped && h.dose < day - 1 && h.detox == 0 && h.level > 0) h.level = Math.max(0, h.level - (h.level > Habits.HARD ? 1 : 3));
        }
        // Chuť sa hlási deň po dávke; pri odvykačke ju drží odvar.
        if (h.level >= Habits.OPEN && h.dose < day && h.detox == 0) {
            give(player, MobEffects.MINING_FATIGUE, 160, 0);
            if (h.level >= Habits.HARD) give(player, MobEffects.WEAKNESS, 160, 0);
            if (h.level >= Habits.LOST) give(player, MobEffects.HUNGER, 160, 0);
        }
        player.setData(CivContent.HABIT.get(), h);
    }

    /** Hráč si na ošetrovni vypýtal odvar; podá ho liečiteľ v službe. */
    public static String brew(ServerPlayer player, Settlement s) {
        boolean healer = false;
        for (Citizen c : CivilizationService.state(player.level().getServer()).citizensOf(s)) if (c.job() == Job.HEALER && !c.laid()) healer = true;
        if (!healer) return "realms_civilization.rehab.no_healer";
        Habits.Habit h = of(player);
        if (h.level == 0 && h.detox == 0) return "realms_civilization.rehab.clean";
        int left = h.brew(CivilizationService.day(player.level().getServer()));
        if (left < 0) return "realms_civilization.rehab.tomorrow";
        player.setData(CivContent.HABIT.get(), h);
        player.sendSystemMessage(left == 0 ? Component.translatable("realms_civilization.rehab.free") : Component.translatable("realms_civilization.rehab.brewed", left));
        return "";
    }
}
