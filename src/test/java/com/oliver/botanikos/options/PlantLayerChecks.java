package com.oliver.botanikos.options;

import com.oliver.botanikos.Botanikos;
import com.oliver.botanikos.OrnamentalGrass;
import com.oliver.botanikos.TopiaryBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Property;
import net.minecraft.test.TestContext;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;

import static net.minecraft.state.property.Properties.*;

/** Use the same draft, available values and write path as the shared Creative screen. */
public final class PlantLayerChecks {
    private static Draft draft(ServerWorld world, BlockPos pos, Predicate<BlockPos> permission) {
        var start = world.getBlockState(pos);
        return new Draft(Map.of("pos", pos, "state", start,
            "controls", (Function<BlockState, List<Property<?>>>) s -> OptionPolicy.controls(world, pos, s),
            "choices", (BiFunction<BlockState, Property<?>, List<BlockState>>) (s, p) -> OptionPolicy.choices(world, pos, s, p),
            "submit", (Predicate<List<BlockState>>) path ->
                OptionPolicy.apply(world, pos, start, path.get(path.size() - 1), permission)));
    }

    public static void run(TestContext test, Block box, Block yew, Block lawn) {
        var world = test.getWorld();
        var pos = test.getAbsolutePos(new BlockPos(1, 2, 1));
        var support = lawn.getDefaultState().with(LAYERS, 4);
        world.setBlockState(pos.down(), support, Block.NOTIFY_ALL);
        for (Block hedge : List.of(box, yew)) {
            var bush = hedge.getDefaultState().with(LAYERS, 4);
            world.setBlockState(pos, bush, Block.NOTIFY_ALL);
            world.setBlockState(pos.east(), bush, Block.NOTIFY_ALL);
            world.setBlockState(pos.up(), bush, Block.NOTIFY_ALL);
            var original = world.getBlockState(pos);
            test.assertTrue(original.get(EAST), "Hedge fixture needs a level join");
            var refused = draft(world, pos.up(), at -> !at.equals(pos));
            refused.cycle(LAYERS, 1);
            test.assertFalse(refused.apply(), "Protected base was ignored");
            test.assertTrue(world.getBlockState(pos) == original && world.getBlockState(pos.up()).get(LAYERS) == 4,
                "A denied edit moved part of a hedge");
            var edit = draft(world, pos, at -> true);
            edit.cycle(LAYERS, -1);
            test.assertFalse(edit.state().get(EAST), "Stale join in the draft");
            test.assertTrue(world.getBlockState(pos) == original, "Preview changed the world");
            edit.reset();
            test.assertTrue(edit.state().get(LAYERS) == 8, "Reset lost its default");
            edit.cycle(LAYERS, 1);
            test.assertTrue(edit.apply(), "Could not wrap from layer eight to one");
            test.assertTrue(world.getBlockState(pos.up()).get(LAYERS) == 1 && !world.getBlockState(pos).get(EAST)
                && !world.getBlockState(pos.east()).get(WEST), "Hedge stack or neighbour failed to update");
            var restore = draft(world, pos.up(), at -> true);
            restore.cycle(LAYERS, 3);
            test.assertTrue(restore.apply() && world.getBlockState(pos).get(EAST)
                && world.getBlockState(pos.east()).get(WEST), "Editing the top did not restore the level join");
            test.assertFalse(OptionPolicy.valid(world, pos, original, original.cycle(EAST)), "Forged hedge join");
            for (var at : List.of(pos.up(), pos.east(), pos)) world.removeBlock(at, false);
        }

        var ball = Registries.BLOCK.get(Identifier.of("botanikos", "topiary_ball_yew"));
        var base = ball.getDefaultState().with(TopiaryBlock.SIZE, 2).with(LAYERS, 4);
        world.setBlockState(pos, base, Block.NOTIFY_ALL);
        world.setBlockState(pos.up(2), base.with(TopiaryBlock.SIZE, 1), Block.NOTIFY_ALL);
        var linked = draft(world, pos, at -> true);
        linked.cycle(LAYERS, 1);
        test.assertFalse(linked.controls().contains(TopiaryBlock.SIZE), "Level change unlocked a supporting crown");
        test.assertTrue(linked.apply() && world.getBlockState(pos.up(2)).get(LAYERS) == 5, "Upper crown left behind");
        var upper = draft(world, pos.up(2), at -> true);
        upper.cycle(TopiaryBlock.SIZE, 1);
        upper.cycle(LAYERS, -1);
        test.assertTrue(upper.apply() && world.getBlockState(pos) == base
            && world.getBlockState(pos.up(2)) == base, "Combined level and crown size edit failed");
        world.removeBlock(pos.up(2), false);

        for (var species : OrnamentalGrass.values()) {
            var planted = Botanikos.grass(species).getDefaultState().with(LAYERS, 4);
            world.setBlockState(pos, planted, Block.NOTIFY_ALL);
            var edit = draft(world, pos, at -> true);
            edit.cycle(LAYERS, 3);
            test.assertTrue(edit.apply() && world.getBlockState(pos) == planted.with(LAYERS, 7), "Failed to move " + species);
            test.assertFalse(edit.apply(), "Accepted a stale edit");
        }
        test.assertTrue(world.getBlockState(pos.down()) == support, "Plant options modified the terrain");
        world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
        world.removeBlock(pos.down(), false);
    }
}
