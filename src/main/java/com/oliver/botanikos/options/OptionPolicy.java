package com.oliver.botanikos.options;

import com.oliver.botanikos.Botanikos;
import com.oliver.botanikos.MowedLawnBlock;
import com.oliver.botanikos.MowedLawnLayerBlock;
import com.oliver.botanikos.OrnamentalGrassBlock;
import com.oliver.botanikos.PlantLayers;
import com.oliver.botanikos.TopiaryBlock;
import com.oliver.botanikos.WisteriaBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Property;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;

import java.util.List;
import java.util.function.Predicate;

import static net.minecraft.state.property.Properties.LAYERS;

/** A planting level is editable. Joins, legacy parts and other derived values stay automatic. */
public final class OptionPolicy {
    private OptionPolicy() {}

    public static BlockPos anchor(BlockView world, BlockPos pos) {
        return pos;
    }

    public static List<Property<?>> controls(BlockView world, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof TopiaryBlock && state.contains(TopiaryBlock.SIZE)) {
            // Changing the draft's level must never unlock an occupied support.
            var original = world.getBlockState(pos);
            if (TopiaryBlock.supportsCrown(world, pos, original.isOf(state.getBlock()) ? original : state))
                return List.of(LAYERS);
            return List.of(TopiaryBlock.SIZE, LAYERS);
        }
        if (state.getBlock() instanceof OrnamentalGrassBlock) return List.of(OrnamentalGrassBlock.SIZE, LAYERS);
        if (Botanikos.isHedge(state.getBlock())) return List.of(LAYERS);
        if (state.getBlock() instanceof WisteriaBlock) return List.of(WisteriaBlock.GROWTH);
        if (state.getBlock() instanceof MowedLawnLayerBlock) return List.of(MowedLawnLayerBlock.LAYERS, MowedLawnBlock.FACING);
        if (state.getBlock() instanceof MowedLawnBlock) return List.of(MowedLawnBlock.FACING);
        return List.of();
    }

    public static List<BlockState> choices(BlockView world, BlockPos pos, BlockState state, Property<?> property) {
        if (!controls(world, pos, state).contains(property)) return List.of();
        var values = Options.values(state, property);
        if (Botanikos.isHedge(state.getBlock())) {
            return values.stream().map(v -> v == state ? v : PlantLayers.connections(world, pos, v)).toList();
        }
        if (state.getBlock() instanceof TopiaryBlock) {
            int room = world.getTopY() - pos.getY();
            return values.stream().filter(v -> v.get(TopiaryBlock.SIZE) <= room).toList();
        }
        if (state.getBlock() instanceof OrnamentalGrassBlock grass) {
            int room = world.getTopY() - pos.getY();
            return values.stream().filter(v -> grass.grass().height(v.get(OrnamentalGrassBlock.SIZE))
                    + OrnamentalGrassBlock.verticalOffset(v) <= room).toList();
        }
        return values;
    }

    public static boolean apply(ServerPlayerEntity player, BlockPos pos, BlockState expected, BlockState desired) {
        var world = player.getServerWorld();
        return apply(world, pos, expected, desired,
                at -> world.canPlayerModifyAt(player, at) && player.canModifyAt(world, at));
    }

    static boolean apply(ServerWorld world, BlockPos pos, BlockState expected, BlockState desired,
                         Predicate<BlockPos> allowed) {
        if (!world.isChunkLoaded(pos) || world.getBlockState(pos) != expected) return false;
        if (!valid(world, pos, expected, desired)) return false;
        var changes = PlantLayers.edits(world, pos, expected, desired);
        if (changes.get(pos) != desired) return false;
        for (var at : changes.keySet()) {
            if (world.isOutOfHeightLimit(at) || !world.isChunkLoaded(at) || !world.getWorldBorder().contains(at)
                    || !allowed.test(at)) return false;
        }
        for (var entry : changes.entrySet()) {
            // Updating the bottom of a hedge normally propagates up the column already.
            if (world.getBlockState(entry.getKey()) != entry.getValue()
                    && !world.setBlockState(entry.getKey(), entry.getValue(), Block.NOTIFY_ALL)) return false;
        }
        return true;
    }

    static boolean valid(BlockView world, BlockPos pos, BlockState expected, BlockState desired) {
        if (expected == desired || !desired.isOf(expected.getBlock())) return false;
        var editable = controls(world, pos, expected);
        if (Botanikos.isHedge(expected.getBlock())) return choices(world, pos, expected, LAYERS).contains(desired);
        for (var property : expected.getProperties()) {
            if (expected.get(property).equals(desired.get(property))) continue;
            if (!editable.contains(property) || !choices(world, pos, desired, property).contains(desired)) return false;
        }
        return true;
    }

    public static boolean primary(BlockState state, ItemStack main, ItemStack off, boolean sneaking) {
        return primary(state, main.isEmpty() ? off : main, sneaking);
    }

    public static boolean primary(BlockState state, ItemStack stack, boolean sneaking) {
        return !(sneaking && stack.getItem() instanceof BlockItem) && Options.primary(state, stack);
    }
}
