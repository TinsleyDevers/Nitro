package com.tinsl.nitro.culling;

/** Follows a straight line through the block grid and stops at the first solid block. */
final class Sight {
    interface Blocks {
        boolean solid(int x, int y, int z);
    }

    private Sight() {}

    /**
     * True if nothing solid lies between the two points. The blocks holding the end points do not
     * count: the camera can be inside a leaf and the target can stand in a block of its own.
     */
    static boolean clear(Blocks blocks, double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
        int x = floor(fromX);
        int y = floor(fromY);
        int z = floor(fromZ);
        int endX = floor(toX);
        int endY = floor(toY);
        int endZ = floor(toZ);
        double dx = toX - fromX;
        double dy = toY - fromY;
        double dz = toZ - fromZ;
        int stepX = dx > 0 ? 1 : -1;
        int stepY = dy > 0 ? 1 : -1;
        int stepZ = dz > 0 ? 1 : -1;
        // How far along the line, from 0 to 1, the next border on each axis is and how far apart they are.
        double everyX = dx == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dx);
        double everyY = dy == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dy);
        double everyZ = dz == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dz);
        double nextX = dx == 0 ? Double.POSITIVE_INFINITY : (dx > 0 ? x + 1 - fromX : fromX - x) * everyX;
        double nextY = dy == 0 ? Double.POSITIVE_INFINITY : (dy > 0 ? y + 1 - fromY : fromY - y) * everyY;
        double nextZ = dz == 0 ? Double.POSITIVE_INFINITY : (dz > 0 ? z + 1 - fromZ : fromZ - z) * everyZ;
        int left = Math.abs(endX - x) + Math.abs(endY - y) + Math.abs(endZ - z);
        while (left-- > 1) {
            if (nextX <= nextY && nextX <= nextZ) {
                x += stepX;
                nextX += everyX;
            } else if (nextY <= nextZ) {
                y += stepY;
                nextY += everyY;
            } else {
                z += stepZ;
                nextZ += everyZ;
            }
            if (blocks.solid(x, y, z)) {
                return false;
            }
        }
        return true;
    }

    /** True if any corner or the middle of the box can be seen. */
    static boolean anyPartVisible(Blocks blocks, double x, double y, double z,
                                  double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        if (clear(blocks, x, y, z, (minX + maxX) / 2, (minY + maxY) / 2, (minZ + maxZ) / 2)) {
            return true;
        }
        for (int corner = 0; corner < 8; corner++) {
            if (clear(blocks, x, y, z, (corner & 1) == 0 ? minX : maxX, (corner & 2) == 0 ? minY : maxY, (corner & 4) == 0 ? minZ : maxZ)) {
                return true;
            }
        }
        return false;
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
