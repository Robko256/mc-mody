package sk.realms.economy.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import org.junit.jupiter.api.Test;

class LongTextTest {
    @Test
    void longStateSurvivesSaving() throws Exception {
        String s = "Poistka č. 1 €; ".repeat(20_000); // cez 300 000 znakov, jeden NBT text unesie 65 535 bajtov
        CompoundTag root = new CompoundTag();
        root.put("state", LongText.CODEC.encodeStart(NbtOps.INSTANCE, s).getOrThrow());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        NbtIo.write(root, new DataOutputStream(out));
        CompoundTag back = NbtIo.read(new DataInputStream(new ByteArrayInputStream(out.toByteArray())));
        assertTrue(s.equals(LongText.CODEC.parse(NbtOps.INSTANCE, back.get("state")).getOrThrow()));
    }

    @Test
    void readsOldSingleText() {
        assertEquals("{\"seed\":1}", LongText.CODEC.parse(NbtOps.INSTANCE, StringTag.valueOf("{\"seed\":1}")).getOrThrow());
    }
}
