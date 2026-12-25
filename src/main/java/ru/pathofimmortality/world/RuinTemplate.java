package ru.pathofimmortality.world;

import net.minecraft.block.BlockState;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.ListNBT;
import net.minecraft.nbt.NBTUtil;
import ru.pathofimmortality.PathOfImmortality;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Разобранный шаблон руины. Читаем .nbt сами, чтобы ставить блоки порциями:
 * ванильный Template умеет только целиком. Блоки в файле отсортированы снизу вверх.
 */
final class RuinTemplate {
    static final class Entry {
        final int x, y, z;
        final BlockState state;
        final ListNBT items;

        private Entry(int x, int y, int z, BlockState state, ListNBT items) {
            this.x = x; this.y = y; this.z = z; this.state = state; this.items = items;
        }
    }

    static List<Entry> load(String sectId) {
        String path = "/data/" + PathOfImmortality.MOD_ID + "/structures/ruin_" + sectId + ".nbt";
        try (InputStream in = RuinTemplate.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("Missing ruin template " + path);
            CompoundNBT root = CompressedStreamTools.readCompressed(in);
            ListNBT paletteTag = root.getList("palette", 10);
            BlockState[] palette = new BlockState[paletteTag.size()];
            for (int i = 0; i < palette.length; i++) palette[i] = NBTUtil.readBlockState(paletteTag.getCompound(i));
            ListNBT blocks = root.getList("blocks", 10);
            List<Entry> result = new ArrayList<>(blocks.size());
            for (int i = 0; i < blocks.size(); i++) {
                CompoundNBT block = blocks.getCompound(i);
                ListNBT pos = block.getList("pos", 3);
                result.add(new Entry(pos.getInt(0), pos.getInt(1), pos.getInt(2), palette[block.getInt("state")],
                        block.contains("nbt") ? block.getCompound("nbt").getList("Items", 10) : null));
            }
            return result;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read ruin template " + path, e);
        }
    }
}
