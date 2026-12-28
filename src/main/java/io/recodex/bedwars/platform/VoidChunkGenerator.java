package io.recodex.bedwars.platform;

import java.util.Random;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.generator.ChunkGenerator;

/**
 * 100% empty void ChunkGenerator compatible with Bukkit/Spigot/Purpur 1.8.8 and 1.21.4.
 * Generates zero blocks, zero bedrock, zero structures, zero water/terrain.
 */
public final class VoidChunkGenerator extends ChunkGenerator {
    @SuppressWarnings("deprecation")
    public byte[] generate(World world, Random random, int x, int z) {
        return new byte[32768];
    }

    @Override
    @SuppressWarnings("deprecation")
    public ChunkData generateChunkData(World world, Random random, int x, int z, BiomeGrid biome) {
        return createChunkData(world);
    }

    @Override
    public boolean canSpawn(World world, int x, int z) {
        return true;
    }

    @Override
    public Location getFixedSpawnLocation(World world, Random random) {
        return new Location(world, 0.5, 65.0, 0.5);
    }

    public boolean shouldGenerateNoise() { return false; }
    public boolean shouldGenerateSurface() { return false; }
    public boolean shouldGenerateBedrock() { return false; }
    public boolean shouldGenerateCaves() { return false; }
    public boolean shouldGenerateDecorations() { return false; }
    public boolean shouldGenerateMobs() { return false; }
    public boolean shouldGenerateStructures() { return false; }
}
