package sk.realms.elite.client;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import sk.realms.elite.RealmsElite;

/** Magické podoby hráčov, ako ich poslal server. Skin a plášť sa vymenia pri kreslení, meno nad hlavou zmizne. */
public final class Looks extends AvatarRenderStateModifier {
    /** Prvá je zakladateľova (core/Order.LOOKS), druhé miesto ostalo po zrušenom kabáte, ďalšie patria ostatným členom (trial/Trial.LOOKS). Tri astral_* sú zakladateľove v Astráli (core/Order.SPIRIT), letka je akuma, ktorou letí (core/Reign.MOTH). Nové pridávaj na koniec. */
    public static final String[] NAMES = {"mask", "mask", "necro_karmin", "necro_tyrkys", "dimenzionista", "prizrak", "astral_tien", "astral_hvezdar", "astral_hmlovina", "architekt", "sudca",
            "agent_herold", "agent_kadidlar", "agent_prach", "agent_nakaza", "agent_fatamorgana", "agent_kolos", "agent_lovec", "agent_strazca", "agent_roj", "agent_burkar", "agent_zvonar", "agent_priechodnik",
            "lovec", "alfa", "alfa_kridla", "alfa_skala", "alfa_hlbina", "alfa_pahreba", "letka"};
    /** Prvá z podôb agentov (poradie core/Reign.Power). */
    public static final int AGENT = sk.realms.elite.core.Reign.LOOK;
    private static final PlayerSkin[] SKINS = new PlayerSkin[NAMES.length];
    private static final Map<UUID, Integer> MAGIC = new ConcurrentHashMap<>();
    /** Podoba pre vrstvu doplnkov (voxel/VoxelLayer). */
    public static final net.minecraft.util.context.ContextKey<Integer> LOOK = new net.minecraft.util.context.ContextKey<>(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "look"));
    /** Ako veľmi má podoba roztiahnuté krídla (0–1). */
    public static final net.minecraft.util.context.ContextKey<Float> WINGS = new net.minecraft.util.context.ContextKey<>(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "wings"));
    /** Bežiaca premena člena (Metamorph). */
    public static final net.minecraft.util.context.ContextKey<Metamorph.Shift> SHIFT = new net.minecraft.util.context.ContextKey<>(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "shift"));
    private static final Map<UUID, float[]> OPEN = new java.util.HashMap<>();
    /** Náhľad v okne zakladateľa: postava sa nakreslí v tejto podobe bez ohľadu na skutočný stav (−1 = vypnuté). */
    public static int preview = -1;

    /** Pri premene treba nakresliť aj podobu, ktorú hráč práve nemá (reign/client/Morphs); {@link #HONEST} = platí skutočná. */
    public static final int HONEST = Integer.MIN_VALUE;
    public static int pretend = HONEST;

    static {
        for (int i = 0; i < NAMES.length; i++) SKINS[i] = PlayerSkin.insecure(texture("entity/look/empty"), null, null, PlayerModelType.WIDE);
    }

    private static ClientAsset.ResourceTexture texture(String path) { return new ClientAsset.ResourceTexture(Identifier.fromNamespaceAndPath(RealmsElite.MODID, path)); }

    /** Model podoby z drobných kociek (assets/realms_elite/voxel); skin hráča je pri ňom priehľadný. */
    public static Identifier model(int look) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, NAMES[Math.floorMod(look, NAMES.length)]); }

    public static PlayerSkin skin(int look) { return SKINS[Math.floorMod(look, SKINS.length)]; }

    /** Podoba hráča alebo −1. */
    public static int of(UUID who) { return preview >= 0 ? Math.floorMod(preview, NAMES.length) : Math.max(-1, MAGIC.getOrDefault(who, -1)); }

    public static void set(UUID who, int look) {
        int was = MAGIC.getOrDefault(who, -1);
        if (look == -1) MAGIC.remove(who);
        else MAGIC.put(who, look < 0 ? sk.realms.elite.core.Reign.HIDDEN : Math.floorMod(look, SKINS.length));
        Metamorph.changed(who, was, look);
    }

    public static void clear() {
        MAGIC.clear();
        Metamorph.clear();
        OPEN.clear();
        sk.realms.elite.client.voxel.Fan.clear();
    }

    /** Krídla sa otvárajú a skladajú plynule, asi štvrť sekundy. */
    private static float wings(Avatar avatar, float time) {
        boolean up = !avatar.onGround() && !avatar.isInWater() && !avatar.isPassenger();
        float[] v = OPEN.computeIfAbsent(avatar.getUUID(), k -> new float[]{up ? 1 : 0, time});
        float step = Math.clamp((time - v[1]) / 6, 0, 1);
        v[0] = Math.clamp(v[0] + (up ? step : -step), 0, 1);
        v[1] = time;
        return v[0];
    }

    public static boolean magic(UUID who) { return MAGIC.containsKey(who); }

    @Override
    public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
        Integer look = pretend != HONEST ? pretend < 0 ? null : Integer.valueOf(pretend) : preview >= 0 ? Integer.valueOf(Math.floorMod(preview, SKINS.length)) : MAGIC.get(avatar.getUUID());
        Metamorph.Shift shift = preview >= 0 ? null : Metamorph.of(avatar.getUUID());
        if (shift != null) state.setRenderData(SHIFT, shift);
        if (look == null) return;
        if (look == sk.realms.elite.core.Reign.HIDDEN) {
            // Projekcia, ktorú tento hráč nevidí: ani telo, ani meno, ani tieň.
            state.isInvisible = state.isInvisibleToPlayer = true;
            state.nameTag = null;
            state.shadowPieces.clear();
            state.showCape = false;
            state.headEquipment = state.chestEquipment = state.legsEquipment = state.feetEquipment = net.minecraft.world.item.ItemStack.EMPTY;
            state.rightHandItemState.clear();
            state.leftHandItemState.clear();
            return;
        }
        // Kým kostým nepokryje telo, ostáva pod ním skin hráča.
        if (shift == null || shift.from >= 0 || shift.at(state.ageInTicks) > 0.55F) state.skin = SKINS[look];
        state.showCape = false;
        // Brnenie by cez kostým trčalo; chráni ďalej, len ho nevidno.
        state.headEquipment = state.chestEquipment = state.legsEquipment = state.feetEquipment = net.minecraft.world.item.ItemStack.EMPTY;
        // V náhľade iného člena nemá čo robiť zakladateľova palica.
        // Rovnako v tele agenta a Alfy: do ich rúk predmet nepatrí. Lovec veci drží ako každý.
        if (preview >= sk.realms.elite.core.Order.LOOKS || look >= AGENT && NAMES[look].startsWith("a")) {
            state.rightHandItemState.clear();
            state.leftHandItemState.clear();
            state.rightArmPose = state.leftArmPose = net.minecraft.client.model.HumanoidModel.ArmPose.EMPTY;
        }
        sk.realms.elite.client.voxel.Fan.Held fan = preview >= 0 ? null : sk.realms.elite.client.voxel.Fan.of(avatar, state.ageInTicks);
        if (fan != null) {
            // Vejár kreslí vrstva podoby priamo v dlani, nie hra podľa ruky obyčajného hráča.
            state.setRenderData(sk.realms.elite.client.voxel.Fan.HELD, fan);
            (fan.arm() == net.minecraft.world.entity.HumanoidArm.LEFT ? state.leftHandItemState : state.rightHandItemState).clear();
        }
        state.setRenderData(LOOK, look);
        // Letiaca akuma ani astrálna podoba nič nedržia; pri kĺzaní má Argos ruky roztiahnuté a prázdne.
        if (sk.realms.elite.reign.client.Visions.glide(avatar.getId(), 0) > 0.2F || look == sk.realms.elite.core.Reign.MOTH || look >= sk.realms.elite.core.Order.SPIRIT && look < sk.realms.elite.core.Order.SPIRIT + sk.realms.elite.core.Order.SPIRITS) {
            state.setRenderData(sk.realms.elite.client.voxel.Fan.HELD, null);
            state.rightHandItemState.clear();
            state.leftHandItemState.clear();
            state.rightArmPose = state.leftArmPose = net.minecraft.client.model.HumanoidModel.ArmPose.EMPTY;
        }
        if (NAMES[look].equals("alfa_kridla")) state.setRenderData(WINGS, preview >= 0 ? 0F : wings(avatar, state.ageInTicks));
        // Vlastné meno hráč nevidí nikdy; ostatným ho magická podoba skryje.
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.getUUID().equals(avatar.getUUID())) state.nameTag = null;
    }
}
