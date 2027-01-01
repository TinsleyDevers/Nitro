package com.tinsl.nitro.mixin.shapes;

import com.tinsl.nitro.shapes.BoxUnion;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Merges all boxes of a shape at once, see {@link BoxUnion}. */
@Mixin(VoxelShape.class)
public abstract class ShapeOptimizeMixin {
    @Inject(method = "optimize", at = @At("HEAD"), cancellable = true)
    private void nitro$mergeAtOnce(CallbackInfoReturnable<VoxelShape> result) {
        VoxelShape merged = BoxUnion.optimize((VoxelShape) (Object) this);
        if (merged != null) {
            result.setReturnValue(merged);
        }
    }
}
