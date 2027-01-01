package com.tinsl.nitro.shapes;

import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ShapeJoinTest {
    private static BitSet random(Random random, int cells) {
        BitSet bits = new BitSet();
        for (int i = 0; i < cells; i++) {
            if (random.nextInt(3) > 0) {
                bits.set(i);
            }
        }
        return bits;
    }

    private static AxisMap map(Random random, int size, int first, int second) {
        AxisMap map = new AxisMap(1);
        for (int i = 0; i < size; i++) {
            map.add(random.nextInt(first + 2) - 1, random.nextInt(second + 2) - 1, i);
        }
        return map;
    }

    private static boolean full(RowJoin.Grid grid, int x, int y, int z) {
        return x >= 0 && y >= 0 && z >= 0 && x < grid.sizeX() && y < grid.sizeY() && z < grid.sizeZ()
            && grid.cells().get((x * grid.sizeY() + y) * grid.sizeZ() + z);
    }

    @Test
    void matchesOneVoxelAtATime() {
        Random random = new Random(7);
        for (int round = 0; round < 3000; round++) {
            RowJoin.Grid a = new RowJoin.Grid(random(random, 1000), 1 + random.nextInt(5), 1 + random.nextInt(5), 1 + random.nextInt(20));
            RowJoin.Grid b = new RowJoin.Grid(random(random, 1000), 1 + random.nextInt(5), 1 + random.nextInt(5), 1 + random.nextInt(20));
            a.cells().clear(a.sizeX() * a.sizeY() * a.sizeZ(), 1001);
            b.cells().clear(b.sizeX() * b.sizeY() * b.sizeZ(), 1001);
            int sizeX = 1 + random.nextInt(6);
            int sizeY = 1 + random.nextInt(6);
            int sizeZ = random.nextInt(4) == 0 ? 64 : 1 + random.nextInt(63);
            AxisMap xs = map(random, sizeX, a.sizeX(), b.sizeX());
            AxisMap ys = map(random, sizeY, a.sizeY(), b.sizeY());
            AxisMap zs = map(random, sizeZ, a.sizeZ(), b.sizeZ());
            int op = random.nextInt(8);
            RowJoin.Result result = RowJoin.join(a, b, xs, ys, zs, (op & 1) != 0, (op & 2) != 0, (op & 4) != 0);
            BitSet expected = new BitSet();
            int maxX = Integer.MIN_VALUE;
            int minZ = Integer.MAX_VALUE;
            for (int x = 0; x < sizeX; x++) {
                for (int y = 0; y < sizeY; y++) {
                    for (int z = 0; z < sizeZ; z++) {
                        boolean inA = full(a, xs.first[x], ys.first[y], zs.first[z]);
                        boolean inB = full(b, xs.second[x], ys.second[y], zs.second[z]);
                        if (inA ? (op & (inB ? 1 : 2)) != 0 : inB && (op & 4) != 0) {
                            expected.set((x * sizeY + y) * sizeZ + z);
                            maxX = Math.max(maxX, x);
                            minZ = Math.min(minZ, z);
                        }
                    }
                }
            }
            assertEquals(expected, result.cells);
            assertEquals(maxX + 1, result.maxX);
            assertEquals(minZ, result.minZ);
        }
    }

    private static VoxelShape detailed(Random random, int boxes, double grid) {
        List<VoxelShape> parts = new ArrayList<>();
        for (int i = 0; i < boxes; i++) {
            double x = random.nextInt(14) / grid;
            double y = random.nextInt(14) / grid;
            double z = random.nextInt(14) / grid;
            parts.add(Shapes.box(x, y, z, x + (1 + random.nextInt(5)) / grid, y + (1 + random.nextInt(5)) / grid, z + (1 + random.nextInt(5)) / grid));
        }
        VoxelShape all = Shapes.empty();
        for (VoxelShape part : parts) {
            all = Shapes.joinUnoptimized(all, part, BooleanOp.OR);
        }
        return all;
    }

    /** The unit test runs without mixins, so optimize() here is vanilla's. */
    @Test
    void unionCoversTheSameSpaceAsVanilla() {
        Random random = new Random(11);
        for (int round = 0; round < 400; round++) {
            VoxelShape shape = detailed(random, 1 + random.nextInt(8), round % 3 == 0 ? 16 : round % 3 == 1 ? 8 : 13);
            VoxelShape vanilla = shape.optimize();
            VoxelShape ours = BoxUnion.optimize(shape);
            assertFalse(Shapes.joinIsNotEmpty(vanilla, ours, BooleanOp.NOT_SAME));
            assertEquals(vanilla.bounds(), ours.bounds());
        }
    }

    @Test
    void reportsSpeed() {
        Random random = new Random(3);
        List<VoxelShape> shapes = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            shapes.add(detailed(random, 8, 16));
        }
        long vanilla = 0;
        long ours = 0;
        for (int round = 0; round < 30; round++) {
            long start = System.nanoTime();
            shapes.forEach(VoxelShape::optimize);
            long middle = System.nanoTime();
            shapes.forEach(BoxUnion::optimize);
            vanilla = middle - start;
            ours = System.nanoTime() - middle;
        }
        System.out.printf("optimize(): vanilla %d us, Nitro %d us, %.1fx%n", vanilla / 60_000, ours / 60_000, (double) vanilla / ours);
    }
}
