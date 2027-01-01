package com.tinsl.nitro.mixin.culling;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tinsl.nitro.culling.Hideable;
import com.tinsl.nitro.culling.HiddenObjects;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockEntityRenderDispatcher.class)
public abstract class HiddenBlockEntityMixin {
    @Shadow @Nullable
    public abstract <E extends BlockEntity> BlockEntityRenderer<E> getRenderer(E blockEntity);

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private <E extends BlockEntity> void nitro$skipHidden(E blockEntity, float partialTick, PoseStack pose, MultiBufferSource buffers, CallbackInfo callback) {
        BlockEntityRenderer<E> renderer = getRenderer(blockEntity);
        // Blocks drawn on machines' screens or in guidebooks have no place in the world.
        if (renderer != null && blockEntity.hasLevel() && blockEntity.getLevel().isLoaded(blockEntity.getBlockPos())
            && blockEntity.getLevel().getBlockEntity(blockEntity.getBlockPos()) == blockEntity
            && !renderer.shouldRenderOffScreen(blockEntity)
            && HiddenObjects.hides((Hideable) blockEntity, renderer.getRenderBoundingBox(blockEntity))) {
            callback.cancel();
        }
    }
}
