package com.tinsl.nitro.shapes;

import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import net.minecraft.world.phys.shapes.CubeVoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Arrays;

/**
 * Union of a shape's boxes in one step. Vanilla's optimize() joins them one at a time and builds
 * a new grid for every box, which is quadratic for detailed block models.
 */
public final class BoxUnion {
    /** Vanilla treats coordinates this close as equal. */
    private static final double EPSILON = 1.0E-7;
    /** Vanilla keeps evenly divided grids up to this many cells. */
    private static final int MAX_EVEN_CELLS = 256;

    private double[] boxes = new double[48];
    private int count;

    private BoxUnion() {}

    /** @return the merged shape, or null if it does not fit the row format and vanilla should do it */
    public static VoxelShape optimize(VoxelShape shape) {
        BoxUnion union = new BoxUnion();
        shape.forAllBoxes(union::add);
        return union.build();
    }

    private void add(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        // Shapes.box() turns a box thinner than this into nothing
        if (maxX - minX < EPSILON || maxY - minY < EPSILON || maxZ - minZ < EPSILON) {
            return;
        }
        int at = count++ * 6;
        if (at == boxes.length) {
            boxes = Arrays.copyOf(boxes, at * 2);
        }
        boxes[at] = minX;
        boxes[at + 1] = minY;
        boxes[at + 2] = minZ;
        boxes[at + 3] = maxX;
        boxes[at + 4] = maxY;
        boxes[at + 5] = maxZ;
    }

    private VoxelShape build() {
        if (count == 0) {
            return Shapes.empty();
        }
        if (count == 1) {
            return Shapes.box(boxes[0], boxes[1], boxes[2], boxes[3], boxes[4], boxes[5]);
        }
        int x = divisions(0);
        int y = divisions(1);
        int z = divisions(2);
        if (x > 0 && y > 0 && z > 0 && x * y * z <= MAX_EVEN_CELLS) {
            int[] cells = new int[count * 6];
            int[] sizes = {x, y, z};
            for (int i = 0; i < cells.length; i++) {
                cells[i] = (int) Math.round(boxes[i] * sizes[i % 3]);
            }
            return new CubeVoxelShape(grid(cells, x, y, z));
        }
        double[] xs = coordinates(0);
        double[] ys = coordinates(1);
        double[] zs = coordinates(2);
        if (zs.length - 1 > RowJoin.MAX_ROW) {
            return null;
        }
        int[] cells = new int[count * 6];
        for (int i = 0; i < cells.length; i += 3) {
            cells[i] = cell(xs, boxes[i]);
            cells[i + 1] = cell(ys, boxes[i + 1]);
            cells[i + 2] = cell(zs, boxes[i + 2]);
        }
        return new ArrayVoxelShape(grid(cells, xs.length - 1, ys.length - 1, zs.length - 1),
            DoubleArrayList.wrap(xs), DoubleArrayList.wrap(ys), DoubleArrayList.wrap(zs));
    }

    private BitSetDiscreteVoxelShape grid(int[] cells, int x, int y, int z) {
        BitSetDiscreteVoxelShape shape = new BitSetDiscreteVoxelShape(x, y, z);
        RowJoin.Result filled = RowJoin.boxes(cells, count, x, y, z);
        if ((Object) shape instanceof VoxelGrid access) {
            access.nitro$fill(filled);
        } else {
            for (int bit = filled.cells.nextSetBit(0); bit >= 0; bit = filled.cells.nextSetBit(bit + 1)) {
                shape.fill(bit / (y * z), bit / z % y, bit % z);
            }
        }
        return shape;
    }

    /** The coarsest of 1, 2, 4 or 8 cells per block that every box lines up with on this axis; 0 if none. */
    private int divisions(int axis) {
        int size = 1;
        for (int i = axis; i < count * 6; i += 3) {
            double value = boxes[i];
            if (value < -EPSILON || value > 1.0 + EPSILON) {
                return 0;
            }
            while (Math.abs(value * size - Math.round(value * size)) >= EPSILON * size) {
                size *= 2;
                if (size > 8) {
                    return 0;
                }
            }
        }
        return size;
    }

    private double[] coordinates(int axis) {
        double[] values = new double[count * 2];
        for (int i = 0; i < values.length; i++) {
            values[i] = boxes[axis + i * 3];
        }
        return RowJoin.distinct(values, EPSILON);
    }

    /** Index of the last coordinate that is not past the value; distinct() keeps the lowest of a cluster. */
    private static int cell(double[] coordinates, double value) {
        int found = Arrays.binarySearch(coordinates, value);
        return found >= 0 ? found : -found - 2;
    }
}
