package com.towerconquest;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

public final class ArenaBuilder {
    private ArenaBuilder() {}

    public static BlockPos build(ServerWorld world) {
        BlockPos spawn = world.getSpawnPos();
        int cx = spawn.getX();
        int cz = spawn.getZ();
        int floorY = Math.max(world.getBottomY() + 8,
                world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, cx, cz) - 1);

        // Clear the play space and lay a flat, symmetric arena.
        for (int x = cx - 18; x <= cx + 18; x++) {
            for (int z = cz - 29; z <= cz + 29; z++) {
                for (int y = floorY; y <= floorY + 19; y++) {
                    world.setBlockState(new BlockPos(x, y, z), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
                }
                world.setBlockState(new BlockPos(x, floorY - 1, z), Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS);

                boolean lane = Math.abs(x - cx) <= 1;
                boolean goldLine = Math.abs(x - cx) == 4 && Math.abs(z - cz) < 20;
                if (lane) {
                    world.setBlockState(new BlockPos(x, floorY, z), Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState(), Block.NOTIFY_LISTENERS);
                } else if (goldLine) {
                    world.setBlockState(new BlockPos(x, floorY, z), Blocks.GOLD_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
                } else {
                    Block tile = ((x + z) & 1) == 0 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE;
                    world.setBlockState(new BlockPos(x, floorY, z), tile.getDefaultState(), Block.NOTIFY_LISTENERS);
                }
            }
        }

        // Arena boundary.
        for (int x = cx - 18; x <= cx + 18; x++) {
            for (int y = floorY + 1; y <= floorY + 2; y++) {
                world.setBlockState(new BlockPos(x, y, cz - 29), Blocks.STONE_BRICK_WALL.getDefaultState(), Block.NOTIFY_LISTENERS);
                world.setBlockState(new BlockPos(x, y, cz + 29), Blocks.STONE_BRICK_WALL.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
        }
        for (int z = cz - 29; z <= cz + 29; z++) {
            for (int y = floorY + 1; y <= floorY + 2; y++) {
                world.setBlockState(new BlockPos(cx - 18, y, z), Blocks.STONE_BRICK_WALL.getDefaultState(), Block.NOTIFY_LISTENERS);
                world.setBlockState(new BlockPos(cx + 18, y, z), Blocks.STONE_BRICK_WALL.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
        }

        buildTower(world, cx, cz - 22, floorY, true);
        buildTower(world, cx, cz + 22, floorY, false);

        // Spawn plaza and decorative lights.
        for (int x = cx - 2; x <= cx + 2; x++) {
            for (int z = cz - 2; z <= cz + 2; z++) {
                world.setBlockState(new BlockPos(x, floorY, z), Blocks.CHISELED_STONE_BRICKS.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
        }
        world.setBlockState(new BlockPos(cx, floorY + 1, cz), Blocks.SEA_LANTERN.getDefaultState(), Block.NOTIFY_LISTENERS);
        return new BlockPos(cx, floorY + 1, cz);
    }

    private static void buildTower(ServerWorld world, int cx, int cz, int y, boolean red) {
        Block team = red ? Blocks.RED_CONCRETE : Blocks.BLUE_CONCRETE;
        Block trim = red ? Blocks.RED_WOOL : Blocks.BLUE_WOOL;

        // Broad stone foundation.
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                world.setBlockState(new BlockPos(cx + x, y, cz + z),
                        Blocks.POLISHED_DEEPSLATE.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
        }

        // Four corner pillars and colored outer walls.
        for (int h = 1; h <= 13; h++) {
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    boolean edge = Math.abs(x) == 4 || Math.abs(z) == 4;
                    if (edge) {
                        Block material = (h == 1 || h == 13) ? team : Blocks.STONE_BRICKS;
                        world.setBlockState(new BlockPos(cx + x, y + h, cz + z),
                                material.getDefaultState(), Block.NOTIFY_LISTENERS);
                    } else {
                        world.setBlockState(new BlockPos(cx + x, y + h, cz + z),
                                Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
                    }
                }
            }
            for (int sx : new int[]{-4, 4}) {
                for (int sz : new int[]{-4, 4}) {
                    world.setBlockState(new BlockPos(cx + sx, y + h, cz + sz),
                            team.getDefaultState(), Block.NOTIFY_LISTENERS);
                }
            }
        }

        // Battlements.
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                if (Math.abs(x) == 5 || Math.abs(z) == 5) {
                    world.setBlockState(new BlockPos(cx + x, y + 14, cz + z),
                            ((x + z) & 1) == 0 ? team.getDefaultState() : Blocks.STONE_BRICK_WALL.getDefaultState(),
                            Block.NOTIFY_LISTENERS);
                }
            }
        }

        // Inner core, stairs-like entrance and colored crest.
        world.setBlockState(new BlockPos(cx, y + 1, cz), Blocks.GOLD_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
        world.setBlockState(new BlockPos(cx, y + 2, cz), Blocks.SEA_LANTERN.getDefaultState(), Block.NOTIFY_LISTENERS);
        world.setBlockState(new BlockPos(cx, y + 3, cz), trim.getDefaultState(), Block.NOTIFY_LISTENERS);
        world.setBlockState(new BlockPos(cx, y + 4, cz), Blocks.GLOWSTONE.getDefaultState(), Block.NOTIFY_LISTENERS);
        world.setBlockState(new BlockPos(cx, y + 5, cz), trim.getDefaultState(), Block.NOTIFY_LISTENERS);

        // Open a three-block-wide gate through the actual tower walls.
        for (int h = 1; h <= 4; h++) {
            for (int dx = -1; dx <= 1; dx++) {
                world.setBlockState(new BlockPos(cx + dx, y + h, cz - 4), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
                world.setBlockState(new BlockPos(cx + dx, y + h, cz + 4), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
        }
        world.setBlockState(new BlockPos(cx, y + 10, cz - 4), Blocks.LANTERN.getDefaultState(), Block.NOTIFY_LISTENERS);
        world.setBlockState(new BlockPos(cx, y + 10, cz + 4), Blocks.LANTERN.getDefaultState(), Block.NOTIFY_LISTENERS);
    }
}
