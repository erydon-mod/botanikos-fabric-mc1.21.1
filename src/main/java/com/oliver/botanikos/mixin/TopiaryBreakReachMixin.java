package com.oliver.botanikos.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.oliver.botanikos.TopiaryInteraction;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.network.ServerPlayerInteractionManager;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayerInteractionManager.class)
abstract class TopiaryBreakReachMixin {
    @Shadow @Final protected ServerPlayerEntity player;

    @ModifyExpressionValue(method = "processBlockBreakingAction", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/network/ServerPlayerEntity;canInteractWithBlockAt(Lnet/minecraft/util/math/BlockPos;D)Z"))
    private boolean botanikos$canReach(boolean vanilla, BlockPos pos) {
        if (vanilla) return true;
        Vec3d center = Vec3d.ofCenter(pos);
        return TopiaryInteraction.reachPoint(player, center, null) != center;
    }
}
