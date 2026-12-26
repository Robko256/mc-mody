package sk.realms.elite.client.mesh;

import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.cache.model.ModelProperties;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * Model pre GeckoLib zo skosených plôch (tools/art/religion/mesh.cjs, mesh.py). GeckoLib v súbore pozná len kocky,
 * preto sa kostra skladá tu; animácie, kontroléry a vrstvy sú jeho. Použitie: {@code GeoModel.getBakedModel} vráti {@link #get}.
 */
public final class MeshModel {
    private static final Map<Identifier, BakedGeoModel> LOADED = new HashMap<>();

    private MeshModel() { }

    /** Model assets/(mod)/mesh/(cesta).json; po prvý raz z disku, potom z pamäte. Volať z vykresľovacieho vlákna. */
    public static BakedGeoModel get(Identifier id) { return LOADED.computeIfAbsent(id, MeshModel::load); }

    /** Po výmene balíka textúr sa modely načítajú znova. */
    public static void clear() { LOADED.clear(); }

    private static BakedGeoModel load(Identifier id) {
        try (Reader in = Minecraft.getInstance().getResourceManager().openAsReader(id.withPath("mesh/" + id.getPath() + ".json"))) {
            JsonObject root = JsonParser.parseReader(in).getAsJsonObject();
            int w = root.get("width").getAsInt(), h = root.get("height").getAsInt();
            Map<String, List<JsonObject>> tree = new HashMap<>();
            for (var e : root.getAsJsonArray("bones")) {
                JsonObject b = e.getAsJsonObject();
                tree.computeIfAbsent(b.has("parent") ? b.get("parent").getAsString() : "", k -> new ArrayList<>()).add(b);
            }
            GeoBone[] top = bones("", null, tree, w, h);
            return new BakedGeoModel(top, Map.of(), new ModelProperties(id, id.toString(), 4F, 4F, new Vec3(0, 1, 0), w, h));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static GeoBone[] bones(String of, GeoBone parent, Map<String, List<JsonObject>> tree, int w, int h) {
        List<JsonObject> list = tree.getOrDefault(of, List.of());
        GeoBone[] out = new GeoBone[list.size()];
        for (int i = 0; i < out.length; i++) out[i] = bone(list.get(i), parent, tree, w, h);
        return out;
    }

    private static GeoBone bone(JsonObject b, GeoBone parent, Map<String, List<JsonObject>> tree, int w, int h) {
        String name = b.get("name").getAsString();
        JsonArray pivot = b.getAsJsonArray("pivot"), quads = b.has("quads") ? b.getAsJsonArray("quads") : new JsonArray();
        // Deti vzniknú prvé, ohyb sa odvoláva na ne; rodiča GeckoLib pri kreslení nepotrebuje.
        GeoBone[] children = bones(name, parent, tree, w, h);
        List<MeshBone.Bend> bends = new ArrayList<>();
        if (b.has("bends")) for (var e : b.getAsJsonArray("bends")) {
            JsonObject o = e.getAsJsonObject();
            String by = o.get("by").getAsString();
            for (GeoBone c : children) if (c.name().equals(by)) bends.add(new MeshBone.Bend(c, o.get("from").getAsFloat(), o.get("to").getAsFloat()));
        }
        int n = quads.size() / 23;
        float[] vertices = new float[n * 20], normals = new float[n * 3];
        for (int q = 0; q < n; q++) {
            for (int a = 0; a < 3; a++) normals[q * 3 + a] = quads.get(q * 23 + a).getAsInt() / 100F;
            for (int v = 0; v < 4; v++) {
                int from = q * 23 + 3 + v * 5, to = (q * 4 + v) * 5;
                for (int a = 0; a < 3; a++) vertices[to + a] = quads.get(from + a).getAsInt() / 1600F;
                vertices[to + 3] = quads.get(from + 3).getAsInt() / 10F / w;
                vertices[to + 4] = quads.get(from + 4).getAsInt() / 10F / h;
            }
        }
        return new MeshBone(parent, name, children, pivot.get(0).getAsFloat(), pivot.get(1).getAsFloat(), pivot.get(2).getAsFloat(), vertices, normals, bends.toArray(MeshBone.Bend[]::new));
    }
}
