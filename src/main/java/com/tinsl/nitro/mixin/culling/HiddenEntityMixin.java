package com.tinsl.nitro.mixin.culling;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tinsl.nitro.culling.Hideable;
import com.tinsl.nitro.culling.HiddenObjects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderDispatcher.class)
public abstract class HiddenEntityMixin {
    /** Names and glowing outlines show through walls, so whatever has one is always drawn. */
    @ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
    private boolean nitro$skipHidden(boolean draw, Entity entity, Frustum frustum, double x, double y, double z) {
        return draw && (entity.noCulling || entity.shouldShowName() || entity.hasCustomName() || entity.isVehicle()
            || Minecraft.getInstance().shouldEntityAppearGlowing(entity)
            || !HiddenObjects.hides((Hideable) entity, entity.getBoundingBoxForCulling()));
    }
}
