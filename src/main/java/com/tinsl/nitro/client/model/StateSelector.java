package com.tinsl.nitro.client.model;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The block states a blockstate variant such as {@code facing=north,open=true} stands for.
 *
 * A state's position in its block's list is a number in mixed base: each property is a digit. The
 * matching states can therefore be counted out directly. Vanilla tests every state of the block
 * against every variant, which is quadratic for blocks with thousands of states.
 */
public final class StateSelector implements Predicate<BlockState> {
    /** How one block numbers its states. Null strides mean the list is not in the usual order. */
    private record Layout(StateDefinition<Block, BlockState> definition, List<BlockState> states, Property<?>[] properties, int[] strides) {
        static Layout of(StateDefinition<Block, BlockState> definition) {
            List<BlockState> states = definition.getPossibleStates();
            Property<?>[] properties = definition.getProperties().toArray(Property<?>[]::new);
            int[] strides = new int[properties.length];
            int stride = 1;
            for (int i = properties.length - 1; i >= 0; i--) {
                strides[i] = stride;
                stride *= properties[i].getPossibleValues().size();
            }
            Layout layout = new Layout(definition, states, properties, strides);
            return stride == states.size() && layout.matchesOrder() ? layout : new Layout(definition, states, properties, null);
        }

        private boolean matchesOrder() {
            for (int i = 0; i < properties.length; i++) {
                Object[] values = properties[i].getPossibleValues().toArray();
                for (int at = 0; at < states.size(); at++) {
                    if (!states.get(at).getValue(properties[i]).equals(values[at / strides[i] % values.length])) {
                        return false;
                    }
                }
            }
            return true;
        }
    }

    /** All variants of a block are read in a row, so the last layout is nearly always the right one. */
    private static final ThreadLocal<Layout> LAST = new ThreadLocal<>();

    private final Layout layout;
    /** Wanted value per property, null where the variant does not mention it. */
    private final Comparable<?>[] wanted;

    private StateSelector(Layout layout) {
        this.layout = layout;
        this.wanted = new Comparable<?>[layout.properties.length];
    }

    /** Accepts and rejects the same text as vanilla, with the same messages. */
    public static StateSelector parse(StateDefinition<Block, BlockState> definition, String variant) {
        Layout layout = LAST.get();
        if (layout == null || layout.definition != definition) {
            layout = Layout.of(definition);
            LAST.set(layout);
        }
        StateSelector selector = new StateSelector(layout);
        for (int from = 0; from <= variant.length(); ) {
            int comma = variant.indexOf(',', from);
            int end = comma < 0 ? variant.length() : comma;
            selector.require(variant.substring(from, end));
            from = end + 1;
        }
        return selector;
    }

    private void require(String condition) {
        String[] parts = condition.split("=", 2);
        String name = parts[0];
        Property<?> property = layout.definition.getProperty(name);
        if (property == null || parts.length < 2) {
            if (!name.isEmpty()) {
                throw new RuntimeException("Unknown blockstate property: '" + name + "'");
            }
            return;
        }
        Comparable<?> value = property.getValue(parts[1]).orElse(null);
        if (value == null) {
            throw new RuntimeException("Unknown value: '" + parts[1] + "' for blockstate property: '" + name + "' " + property.getPossibleValues());
        }
        wanted[Arrays.asList(layout.properties).indexOf(property)] = value;
    }

    /** Matching states in the order the block lists them. */
    public Stream<BlockState> states() {
        if (layout.strides == null) {
            return layout.states.stream().filter(this);
        }
        int[] sizes = new int[wanted.length];
        int[] digits = new int[wanted.length];
        for (int i = 0; i < wanted.length; i++) {
            List<?> values = new ArrayList<>(layout.properties[i].getPossibleValues());
            sizes[i] = values.size();
            digits[i] = wanted[i] == null ? -1 : values.indexOf(wanted[i]);
        }
        return Arrays.stream(positions(sizes, digits)).mapToObj(layout.states::get);
    }

    /** Every number with these digits, ascending, in the mixed base {@code sizes}. A digit of -1 is free. */
    static int[] positions(int[] sizes, int[] digits) {
        int[] positions = {0};
        for (int i = 0; i < sizes.length; i++) {
            int size = sizes[i];
            int digit = digits[i];
            positions = Arrays.stream(positions)
                .flatMap(at -> digit < 0 ? IntStream.range(at * size, at * size + size) : IntStream.of(at * size + digit)).toArray();
        }
        return positions;
    }

    @Override
    public boolean test(BlockState state) {
        if (state == null || !state.is(layout.definition.getOwner())) {
            return false;
        }
        for (int i = 0; i < wanted.length; i++) {
            if (wanted[i] != null && !state.getValue(layout.properties[i]).equals(wanted[i])) {
                return false;
            }
        }
        return true;
    }

    /** The layout keeps a block's states alive, which only matters after registries are rebuilt in tests. */
    public static void forget() {
        LAST.remove();
    }
}
