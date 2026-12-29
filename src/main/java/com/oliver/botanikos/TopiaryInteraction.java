package com.oliver.botanikos;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

public final class TopiaryInteraction {
    private TopiaryInteraction() {
    }

    /** Only grant extra reach to a visible overhang hit within the player’s interaction range. */
    public static Vec3d reachPoint(ServerPlayerEntity player, Vec3d center, Vec3d clicked) {
        Vec3d eye = player.getEyePos();
        double reach = player.getBlockInteractionRange() + 1.0;
        double reachSquared = reach * reach;
        double distanceSquared = eye.squaredDistanceTo(center);
        boolean insideCellTolerance = clicked == null || (Math.abs(clicked.x - center.x) < 1.0
            && Math.abs(clicked.y - center.y) < 1.0 && Math.abs(clicked.z - center.z) < 1.0);
        if (clicked != null && insideCellTolerance) {
            return center;
        }
        // A large grass plume can be three blocks above the anchor centre and slightly off-axis.
        if (distanceSquared > (reach + 3.5) * (reach + 3.5)) {
            return center;
        }
        if (clicked != null && !(clicked.squaredDistanceTo(eye) <= reachSquared + 0.0001)) {
            return center;
        }
        ServerWorld world = player.getServerWorld();
        BlockPos anchor = BlockPos.ofFloored(center);
        if (!world.isChunkLoaded(anchor) || !TopiaryRaycast.isOverhangingPlant(world.getBlockState(anchor))) {
            return center;
        }
        Vec3d direction = clicked == null ? player.getRotationVec(1.0f) : clicked.subtract(eye).normalize();
        var hit = world.raycast(new RaycastContext(eye, eye.add(direction.multiply(reach)),
            RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, player));
        if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(anchor)
            && (clicked == null || clicked.squaredDistanceTo(hit.getPos()) < 0.0025)) {
            return hit.getPos();
        }
        return center;
    }
}
