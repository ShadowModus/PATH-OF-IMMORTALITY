package ru.pathofimmortality.world;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.server.ServerWorld;

import java.util.function.Predicate;

/**
 * Подбирает для руины место на суше. Биомы берутся прямо из генератора мира,
 * поэтому чанки при поиске не создаются и сервер не нагружается.
 */
final class RuinSiteFinder {
    private static final int STEP = 80;
    private static final int MAX_RING = 128;
    /** Половина проверяемого квадрата: новая руина (50) и запас на подходы. */
    private static final int MARGIN = 60;

    private RuinSiteFinder() { }

    static Biome.Category category(ServerWorld world, int x, int z) {
        return world.getNoiseBiomeRaw(x >> 2, 16, z >> 2).getCategory();
    }

    private static boolean isDry(Biome.Category category) {
        return category != Biome.Category.OCEAN && category != Biome.Category.RIVER
                && category != Biome.Category.BEACH && category != Biome.Category.SWAMP;
    }

    static boolean isGoodSite(ServerWorld world, int x, int z) {
        Biome.Category center = category(world, x, z);
        // В горах площадка почти всегда слишком крутая для комплекса 101x101.
        if (!isDry(center) || center == Biome.Category.EXTREME_HILLS) return false;
        for (int dx = -MARGIN; dx <= MARGIN; dx += 24) {
            for (int dz = -MARGIN; dz <= MARGIN; dz += 24) {
                if (!isDry(category(world, x + dx, z + dz))) return false;
            }
        }
        return true;
    }

    /** Ближайшее к исходной точке место (по расширяющимся квадратам), подходящее под условие. */
    static BlockPos find(ServerWorld world, int originX, int originZ, Predicate<BlockPos> allowed) {
        for (int ring = 0; ring <= MAX_RING; ring++) {
            for (int i = -ring; i <= ring; i++) {
                int[][] points = {{i, -ring}, {i, ring}, {-ring, i}, {ring, i}};
                for (int[] p : points) {
                    BlockPos pos = new BlockPos(chunkCenter(originX + p[0] * STEP), 64,
                            chunkCenter(originZ + p[1] * STEP));
                    if (allowed.test(pos) && isGoodSite(world, pos.getX(), pos.getZ())) return pos;
                }
            }
        }
        return null;
    }

    private static int chunkCenter(int coordinate) {
        return Math.floorDiv(coordinate, 16) * 16 + 8;
    }
}
