package com.oliver.botanikos;

import com.oliver.botanikos.options.OptionPolicy;

import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;

/** One planting block owns the entire clump, including the overhanging leaves and plumes. */
public final class OrnamentalGrassBlock extends Block {
    public static final IntProperty SIZE = IntProperty.of("size", 1, 3);
    public static final IntProperty LAYERS = Properties.LAYERS;
    private final OrnamentalGrass grass;
    private final VoxelShape[][] outlines = new VoxelShape[3][8];

    OrnamentalGrassBlock(Settings settings, OrnamentalGrass grass) {
        super(settings);
        this.grass = grass;
        setDefaultState(getDefaultState().with(SIZE, 2).with(LAYERS, 8));
        for (int size = 1; size <= 3; size++) {
            VoxelShape shape = outline(size);
            for (int layers = 1; layers <= 8; layers++) {
                outlines[size - 1][layers - 1] = shape.offset(0, PlantingSurface.verticalOffset(layers), 0);
            }
        }
    }

    public OrnamentalGrass grass() {
        return grass;
    }

    public static float verticalOffset(BlockState state) {
        return PlantingSurface.verticalOffset(state.get(LAYERS));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(SIZE, LAYERS);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext context) {
        BlockPos pos = context.getBlockPos();
        World world = context.getWorld();
        BlockState state = getDefaultState().with(LAYERS, PlantingSurface.layersUnder(world, pos));
        return pos.getY() + verticalOffset(state) + grass.height(state.get(SIZE)) <= world.getTopY() ? state : null;
    }

    @Override
    public BlockState getStateForNeighborUpdate(BlockState state, Direction direction, BlockState neighbor,
                                                WorldAccess world, BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN
            ? state.with(LAYERS, PlantingSurface.layersAt(world, neighborPos, neighbor)) : state;
    }

    @Override
    public ItemActionResult onUseWithItem(ItemStack heldStack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand,
                              BlockHitResult hit) {
        if (hand != Hand.MAIN_HAND || player.isSpectator()
                || !(heldStack.isOf(asItem()) ? !player.shouldCancelInteraction()
                        : OptionPolicy.primary(state, heldStack, player.getOffHandStack(), player.shouldCancelInteraction()))) {
            return ItemActionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!world.isClient && player.canModifyAt(world, pos)) {
            var choices = OptionPolicy.choices(world, pos, state, SIZE);
            if (!choices.isEmpty()) {
                int step = player.shouldCancelInteraction() ? -1 : 1;
                int next = Math.floorMod(choices.indexOf(state) + step, choices.size());
                world.setBlockState(pos, choices.get(next), Block.NOTIFY_ALL);
            }
        }
        return ItemActionResult.success(world.isClient);
    }

    @Override
    public void appendTooltip(ItemStack stack, net.minecraft.item.Item.TooltipContext source, List<Text> tooltip, TooltipType context) {
        String key = grass.isLavender() ? "tooltip.botanikos.lavender.resize" : "tooltip.botanikos.grass.resize";
        tooltip.add(Text.translatable(key).formatted(Formatting.GRAY));
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return outlines[state.get(SIZE) - 1][state.get(LAYERS) - 1];
    }

    @Override
    public float getAmbientOcclusionLightLevel(BlockState state, BlockView world, BlockPos pos) {
        return 1.0f;
    }

    private VoxelShape outline(int size) {
        // Keep the wispy outer ends clear for builders targeting the planting bed next door.
        double radius = Math.min(1.375, grass.width(size) * .38);
        double h = grass.height(size);
        double plume = radius * (grass == OrnamentalGrass.REED || grass.isLavender() ? .84 : .68);
        return VoxelShapes.union(
            tier(0, .13 * h, radius * .55),
            tier(.13 * h, .45 * h, radius),
            tier(.45 * h, .64 * h, radius * .86),
            tier(.64 * h, .88 * h, plume),
            tier(.88 * h, h, plume * .5));
    }

    private static VoxelShape tier(double y0, double y1, double r) {
        double inner = r * .66;
        return VoxelShapes.union(
            VoxelShapes.cuboid(.5 - inner, y0, .5 - r, .5 + inner, y1, .5 + r),
            VoxelShapes.cuboid(.5 - r, y0, .5 - inner, .5 + r, y1, .5 + inner));
    }
}
