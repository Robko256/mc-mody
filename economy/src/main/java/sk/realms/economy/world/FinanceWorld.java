package sk.realms.economy.world;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.FinanceBlockEntity;
import sk.realms.economy.content.FinanceContent;
import sk.realms.economy.content.FinancePanel;
import sk.realms.economy.content.FinanceWallBlock;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.CreditBook;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.finance.FinanceState;
import sk.realms.economy.finance.HoldingBook;
import sk.realms.economy.finance.Loan;
import sk.realms.economy.finance.TradeBook;

/**
 * Úverové listy na dverách a živé bloky financií vo svete. Po zrušenej poisťovni (docs/economy/59) tu ostalo len
 * upratovanie: páska, trosky a stavbári zo starých svetov zmiznú. Nič nedrží načítané chunky; čo sa nedá, počká.
 */
public final class FinanceWorld {
    private static final Gson GSON = new Gson();
    private static final String BUILDER = "realms_economy_builder";

    private FinanceWorld() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(EntityJoinLevelEvent.class, e -> {
            // Stavbári poisťovne z uloženého sveta sa už nevrátia.
            if (e.getLevel() instanceof ServerLevel && e.loadedFromDisk() && e.getEntity().entityTags().contains(BUILDER)) e.setCanceled(true);
        });
    }

    private static FinanceState state(ServerLevel level) { return FinanceService.state(level.getServer()); }

    private static String dim(Level level) { return level.dimension().identifier().toString(); }

    private static @Nullable ServerLevel level(MinecraftServer server, String dim) {
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(dim)));
    }

    static String pack(Level level, BlockPos p) { return dim(level) + "|" + p.getX() + "|" + p.getY() + "|" + p.getZ(); }

    static BlockPos unpack(String s) {
        String[] t = s.split("\\|");
        return new BlockPos(Integer.parseInt(t[1]), Integer.parseInt(t[2]), Integer.parseInt(t[3]));
    }

    static @Nullable ServerLevel levelOf(MinecraftServer server, String s) { return level(server, s.substring(0, s.indexOf('|'))); }

    // ---------------------------------------------------------------- tik

    public static void tick(MinecraftServer server) {
        if (server.overworld().getGameTime() % 100 == 11) {
            letters(server);
            cleanup(server);
        }
    }

    /** Doručí upomienky hráčom, ktorí sú na serveri: list do inventára a na dom pri mieste oživenia. */
    private static void letters(MinecraftServer server) {
        CreditBook b = FinanceService.state(server).credit;
        if (b.letters.isEmpty()) return;
        b.letters.removeIf(l -> l.owner().length() != 36); // dlžník nie je hráč (magnát)
        for (CreditBook.Letter l : List.copyOf(b.letters)) {
            if (!(server.getPlayerList().getPlayer(UUID.fromString(l.owner())) instanceof ServerPlayer p)) continue;
            b.letters.remove(l);
            int level = Math.max(1, Math.min(3, l.level()));
            for (var old : FinanceContent.REMINDERS) p.getInventory().clearOrCountMatchingItems(s -> s.is(old.get()), 1, p.inventoryMenu.getCraftSlots());
            p.getInventory().placeItemBackInInventory(new ItemStack(FinanceContent.REMINDERS.get(level - 1).get()));
            p.sendSystemMessage(Component.translatable("realms_economy.finance.letter.new", level, CompanyService.money(l.owed())));
            String old = b.posted.remove(l.loan());
            if (old != null) FinanceService.state(server).cleanup.add(old);
            cleanup(server);
            String at = post(server, p, level);
            if (at != null) b.posted.put(l.loan(), at);
            FinanceSavedData.get(server).setDirty();
        }
    }

    /** Miesto na stene vedľa dverí najbližších k miestu oživenia, z vonkajšej (svetlejšej) strany. */
    private static @Nullable String post(MinecraftServer server, ServerPlayer p, int seals) {
        ServerPlayer.RespawnConfig home = p.getRespawnConfig();
        if (home == null) return null;
        ServerLevel level = server.getLevel(home.respawnData().globalPos().dimension());
        BlockPos bed = home.respawnData().globalPos().pos();
        if (level == null || !level.isLoaded(bed)) return null;
        for (BlockPos q : BlockPos.withinManhattan(bed, 12, 4, 12)) {
            if (!level.isLoaded(q) || !(level.getBlockState(q).getBlock() instanceof DoorBlock)) continue;
            Direction facing = level.getBlockState(q).getValue(DoorBlock.FACING);
            BlockPos eye = level.getBlockState(q.below()).getBlock() instanceof DoorBlock ? q : q.above();
            for (Direction out : level.getBrightness(LightLayer.SKY, eye.relative(facing)) >= level.getBrightness(LightLayer.SKY, eye.relative(facing.getOpposite()))
                    ? new Direction[]{facing, facing.getOpposite()} : new Direction[]{facing.getOpposite(), facing}) {
                for (Direction side : new Direction[]{out.getClockWise(), out.getCounterClockWise()}) {
                    BlockPos wall = eye.relative(side);
                    BlockPos spot = wall.relative(out);
                    BlockState letter = FinanceContent.REMINDER_LETTER.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, out).setValue(FinanceWallBlock.Letter.LEVEL, seals);
                    if (!level.getBlockState(spot).isAir() || !letter.canSurvive(level, spot)) continue;
                    level.setBlock(spot, letter, Block.UPDATE_ALL);
                    return pack(level, spot);
                }
            }
        }
        return null;
    }

    public static String letterOwner(ServerLevel level, BlockPos pos) {
        CreditBook b = state(level).credit;
        String at = pack(level, pos);
        for (Map.Entry<Long, String> e : b.posted.entrySet()) {
            Loan l = b.loan(e.getKey());
            if (e.getValue().equals(at) && l != null) return l.owner;
        }
        return "";
    }

    /** Listy splatených dlhov a páska po oprave zmiznú, keď je ich miesto načítané. */
    private static void cleanup(MinecraftServer server) {
        FinanceState f = FinanceService.state(server);
        f.credit.posted.entrySet().removeIf(e -> {
            Loan l = f.credit.loan(e.getKey());
            if (l != null && l.open() && l.owed() > 0) return false;
            f.cleanup.add(e.getValue());
            return true;
        });
        if (f.cleanup.isEmpty()) return;
        boolean changed = f.cleanup.removeIf(s -> {
            ServerLevel level = levelOf(server, s);
            BlockPos pos = unpack(s);
            if (level == null) return true;
            if (!level.isLoaded(pos)) return false;
            BlockState b = level.getBlockState(pos);
            if (b.is(FinanceContent.HAZARD_TAPE.get())) { // škoda vyplatená alebo zmluva zrušená: likvidátor odíde s páskou
                for (Villager v : level.getEntitiesOfClass(Villager.class, new AABB(pos).inflate(12), v -> v.entityTags().contains(BUILDER))) v.discard();
            }
            if (b.is(FinanceContent.HAZARD_TAPE.get()) || b.is(FinanceContent.REPAIR_PROP.get()) || b.is(FinanceContent.REMINDER_LETTER.get())) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            return true;
        });
        if (changed) FinanceSavedData.get(server).setDirty();
    }

    // ---------------------------------------------------------------- živé bloky

    /** Text tabule príchodov: najbližšie zásielky všetkých hráčov (JSON pre {@code TradeBoardRenderer}). */
    public static final class BoardData {
        public record Row(String good, long units, int city, boolean export, long days) {
        }

        public List<Row> rows = new ArrayList<>();
        public List<Integer> storms = new ArrayList<>();

        public static BoardData parse(String json) {
            BoardData d = json.isEmpty() ? null : GSON.fromJson(json, BoardData.class);
            return d == null ? new BoardData() : d;
        }
    }

    public static void refresh(ServerLevel level, BlockPos pos, FinanceBlockEntity be) {
        BlockState s = level.getBlockState(pos);
        FinanceState f = state(level);
        if (s.getBlock() instanceof FinancePanel.TradeBoard) {
            BoardData d = new BoardData();
            long day = Math.max(f.lastDay, 0);
            f.trade.shipments.stream().filter(x -> x.status == TradeBook.TRAVELLING).sorted(java.util.Comparator.comparingLong(x -> x.arrives)).limit(6)
                    .forEach(x -> d.rows.add(new BoardData.Row(x.good, x.units, x.city, x.export, Math.max(0, x.arrives - day))));
            for (TradeBook.City city : TradeBook.City.values()) if (f.trade.storm(city)) d.storms.add(city.ordinal());
            be.setText(GSON.toJson(d));
        } else if (s.getBlock() instanceof FinancePanel.Cart cart) {
            boolean home = f.trade.travelling(be.owner()).isEmpty();
            if (s.getValue(FinancePanel.HOME) != home) {
                BlockPos origin = FinancePanel.originOf(pos, s);
                for (int part = 0; part < cart.parts(); part++) {
                    BlockPos q = cart.pos(origin, s.getValue(HorizontalDirectionalBlock.FACING), part);
                    BlockState x = level.getBlockState(q);
                    if (x.is(cart)) level.setBlock(q, x.setValue(FinancePanel.HOME, home), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
        } else if (s.getBlock() instanceof FinancePanel.Tree tree) {
            int[] leaves = leaves(level, f, be.owner());
            be.setText(GSON.toJson(daughters(level, f, be.owner())));
            BlockPos origin = FinancePanel.originOf(pos, s);
            for (int i = 0; i < FinancePanel.BRANCHES.length; i++) {
                BlockPos q = tree.pos(origin, s.getValue(HorizontalDirectionalBlock.FACING), FinancePanel.BRANCHES[i]);
                BlockState x = level.getBlockState(q);
                if (x.is(tree) && x.getValue(FinancePanel.LEAF) != leaves[i]) level.setBlock(q, x.setValue(FinancePanel.LEAF, leaves[i]), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    /** Mená dcér na erboch stromu v poradí konárov (NPC firma má kľúč prekladu). */
    private static List<String> daughters(ServerLevel level, FinanceState f, String owner) {
        Finance.Ctx c = FinanceService.ctx(level.getServer());
        for (Company h : c.companies().ownedBy(OwnerKind.PLAYER, owner)) {
            if (!h.active() || h.type() != CompanyType.HOLDING || !f.holding.groups.containsKey(h.id())) continue;
            return f.holding.groups.get(h.id()).daughters.keySet().stream().limit(FinancePanel.BRANCHES.length).map(id -> HoldingBook.name(c, id)).toList();
        }
        return List.of();
    }

    private static int[] leaves(ServerLevel level, FinanceState f, String owner) {
        int[] out = new int[FinancePanel.BRANCHES.length];
        Finance.Ctx c = FinanceService.ctx(level.getServer());
        for (Company h : c.companies().ownedBy(OwnerKind.PLAYER, owner)) {
            if (!h.active() || h.type() != CompanyType.HOLDING || !f.holding.groups.containsKey(h.id())) continue;
            int i = 0;
            for (Map.Entry<String, HoldingBook.Daughter> e : f.holding.groups.get(h.id()).daughters.entrySet()) {
                if (i >= out.length) break;
                out[i++] = c.ledger().balance(HoldingBook.account(c, e.getKey())) <= 0 ? 3 : e.getValue().lastProfit < 0 ? 2 : 1;
            }
            break;
        }
        return out;
    }

    private static void tell(ServerPlayer p, Component text) { p.sendSystemMessage(text, true); }
}
