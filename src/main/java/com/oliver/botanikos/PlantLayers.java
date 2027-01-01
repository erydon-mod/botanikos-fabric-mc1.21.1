package com.oliver.botanikos;

import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;

import java.util.LinkedHashMap;
import java.util.Map;

import static net.minecraft.state.property.Properties.LAYERS;

/** Layers set the planting level. They never edit the support block or adjacent rows. */
public final class PlantLayers {
    private PlantLayers() {}

    public static BlockState connections(BlockView world, BlockPos pos, BlockState state) {
        return state.getBlock() instanceof BoxEdgingBlock hedge
            ? hedge.updateConnections(state, world, pos) : state;
    }

    private static boolean crown(BlockState state, int layers) {
        return state.getBlock() instanceof TopiaryBlock && state.contains(LAYERS) && state.get(LAYERS) == layers;
    }

    /** Collect before writing so a protected piece cannot leave a half-moved column. */
    public static Map<BlockPos, BlockState> edits(BlockView world, BlockPos pos, BlockState start, BlockState desired) {
        if (!start.contains(LAYERS) || start.get(LAYERS).equals(desired.get(LAYERS))) return Map.of(pos, desired);
        int before = start.get(LAYERS), after = desired.get(LAYERS);
        var changes = new LinkedHashMap<BlockPos, BlockState>();
        if (start.getBlock() instanceof BoxEdgingBlock) {
            // Every stacked piece inherits its level from the hedge immediately below.
            BlockPos base = pos;
            while (base.getY() > world.getBottomY() && world.getBlockState(base.down()).isOf(start.getBlock())) {
                base = base.down();
            }
            for (BlockPos at = base; at.getY() < world.getTopY(); at = at.up()) {
                var state = world.getBlockState(at);
                if (!state.isOf(start.getBlock())) break;
                changes.put(at, connections(world, at, state.with(LAYERS, after)));
            }
        } else if (crown(start, before)) {
            // Crowns occupy one anchor each. A size-three support is three cells below its crown.
            BlockPos base = pos;
            while (true) {
                BlockPos lower = null;
                for (int gap = 1; gap <= 3 && base.getY() - gap >= world.getBottomY(); gap++) {
                    var candidate = world.getBlockState(base.down(gap));
                    if (crown(candidate, before) && candidate.get(TopiaryBlock.SIZE) == gap) {
                        lower = base.down(gap);
                        break;
                    }
                }
                if (lower == null) break;
                base = lower;
            }
            for (BlockPos at = base; at.getY() < world.getTopY();) {
                var state = world.getBlockState(at);
                if (!crown(state, before)) break;
                changes.put(at, at.equals(pos) ? desired : state.with(LAYERS, after));
                at = at.up(state.get(TopiaryBlock.SIZE));
            }
        } else {
            return Map.of(pos, desired);
        }
        return changes;
    }
}
