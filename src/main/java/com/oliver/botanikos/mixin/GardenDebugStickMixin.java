package com.oliver.botanikos.mixin;

import com.oliver.botanikos.options.OptionPolicy;
import net.minecraft.block.BlockState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DebugStickStateComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.DebugStickItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.property.Property;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep automatic hedge connections and legacy topiary parts out of the selectable properties. */
@Mixin(DebugStickItem.class)
abstract class GardenDebugStickMixin {
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void botanikos$edit(PlayerEntity player, BlockState state, WorldAccess world, BlockPos pos,
                                boolean update, ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        var id = Registries.BLOCK.getId(state.getBlock());
        if (!"botanikos".equals(id.getNamespace())) return;
        result.setReturnValue(false);
        if (!(player instanceof ServerPlayerEntity server) || !server.isCreativeLevelTwoOp()
                || server.getServerWorld() != world || !server.canModifyAt(server.getServerWorld(), pos)
                || !server.getServerWorld().canPlayerModifyAt(server, pos)) return;
        var list = OptionPolicy.controls(world, pos, state);
        if (list.isEmpty()) {
            server.sendMessage(Text.translatable("item.minecraft.debug_stick.empty", id.toString()), true);
            return;
        }
        var holder = state.getBlock().getRegistryEntry();
        var saved = stack.getOrDefault(DataComponentTypes.DEBUG_STICK_STATE,
                DebugStickStateComponent.DEFAULT).properties().get(holder);
        int step = player.shouldCancelInteraction() ? -1 : 1;
        int index = -1;
        for (int i = 0; i < list.size(); ++i) if (list.get(i) == saved) index = i;
        if (index < 0) index = 0;
        else if (!update) index = Math.floorMod(index + step, list.size());
        Property<?> property = list.get(index);
        stack.apply(DataComponentTypes.DEBUG_STICK_STATE, DebugStickStateComponent.DEFAULT,
                selection -> selection.with(holder, property));
        BlockState shown = state;
        if (update) {
            var choices = OptionPolicy.choices(world, pos, state, property);
            if (choices.isEmpty()) return;
            shown = choices.get(Math.floorMod(choices.indexOf(state) + step, choices.size()));
            if (!OptionPolicy.apply(server, pos, state, shown)) return;
        }
        String action = update ? "item.minecraft.debug_stick.update" : "item.minecraft.debug_stick.select";
        server.sendMessage(Text.translatable(action, property.getName(), shown.get(property).toString()), true);
        result.setReturnValue(true);
    }
}
