package sk.realms.economy.content;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.world.PlayerBankService;

/** Spoločné pre pobočku a bankomat banky hráča: priradenie banke pri položení. */
final class PlayerBankLinks {
    private PlayerBankLinks() {
    }

    /**
     * Položiť smie len vlastník fungujúcej banky; blok sa priradí jeho banke. Inak sa blok hneď odstráni a vráti
     * ako predmet so správou.
     */
    static boolean linkOnPlace(Level level, BlockPos pos, @Nullable LivingEntity by) {
        if (!(level instanceof ServerLevel sl)) return true;
        NpcBank bank = by instanceof ServerPlayer sp ? PlayerBankService.ownedBy(sp) : null;
        if (bank == null) {
            if (by instanceof ServerPlayer sp) sp.displayClientMessage(Component.translatable("realms_economy.pbank.msg.place_no_bank"), true);
            level.destroyBlock(pos, !(by instanceof ServerPlayer sp && sp.isCreative()));
            return false;
        }
        if (level.getBlockEntity(pos) instanceof BankLinkBlockEntity be) be.link(sl, bank.id(), bank.displayName());
        return true;
    }

    /** Priradenie bez hráča (testy, scenár snímok). */
    static void linkDirect(Level level, BlockPos pos, String bankId, String name) {
        if (level instanceof ServerLevel sl && level.getBlockEntity(pos) instanceof BankLinkBlockEntity be) be.link(sl, bankId, name);
    }

    static final int UPDATE = Block.UPDATE_ALL;
}
