package com.minecraftcitiesnetwork.exams.util;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.jetbrains.annotations.NotNull;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class BlockPosition implements Serializable {

    private final UUID world;
    private final int x;
    private final int y;
    private final int z;

    public BlockPosition(@NotNull World world, int x, int y, int z) {
        this.world = Objects.requireNonNull(world, "world cannot be null!").getUID();
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public static BlockPosition from(@NotNull Block block) {
        return new BlockPosition(block.getWorld(), block.getX(), block.getY(), block.getZ());
    }

    public static BlockPosition from(@NotNull Location location) {
        if (location.getWorld() == null) {
            throw new IllegalStateException("world cannot be null!");
        }
        return new BlockPosition(location.getWorld(), location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    public static BlockPosition from(@NotNull World world, long packed) {
        int x = (int) (packed >> 38);
        int y = (int) (packed & 0xFFF);
        int z = (int) (packed << 26 >> 38);
        return new BlockPosition(world, x, y, z);
    }

    public @NotNull World getWorld() {
        final World world = Bukkit.getWorld(this.world);
        if (world == null) {
            throw new IllegalStateException("Null world!");
        }
        return world;
    }

    public @NotNull Block getBlock() {
        return getWorld().getBlockAt(this.x, this.y, this.z);
    }

    public int x() {
        return this.x;
    }

    public int y() {
        return this.y;
    }

    public int z() {
        return this.z;
    }


    public int chunkX() {
        return this.x >> 4;
    }


    public int chunkZ() {
        return this.z >> 4;
    }

    public @NotNull Location toLocation() {
        return new Location(getWorld(), this.x, this.y, this.z);
    }

    public long packToLong() {
        return ((long) (this.x & 0x3FFFFFF) << 38) | ((long) (this.z & 0x3FFFFFF) << 12) | (this.y & 0xFFF);
    }

    @Override
    public int hashCode() {
        int result = world.hashCode();
        result = 31 * result + x;
        result = 31 * result + y;
        result = 31 * result + z;
        return result;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }

        BlockPosition that = (BlockPosition) o;

        if (x != that.x) {
            return false;
        }
        if (y != that.y) {
            return false;
        }
        if (z != that.z) {
            return false;
        }
        return world.equals(that.world);
    }

    @Override
    public String toString() {
        return "BlockPosition{" +
                "world=" + world +
                ", x=" + x +
                ", y=" + y +
                ", z=" + z +
                '}';
    }

}
