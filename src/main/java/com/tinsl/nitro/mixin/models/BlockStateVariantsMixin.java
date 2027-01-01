package com.tinsl.nitro.mixin.models;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.client.model.StateSelector;
import net.minecraft.client.resources.model.BlockStateModelLoader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;
import java.util.stream.Stream;

/** Looks up the states of a variant instead of testing all of them, see {@link StateSelector}. */
@Mixin(BlockStateModelLoader.class)
public abstract class BlockStateVariantsMixin {
    @Inject(method = "predicate", at = @At("HEAD"), cancellable = true)
    private static void nitro$selector(StateDefinition<Block, BlockState> definition, String variant,
                                       CallbackInfoReturnable<Predicate<BlockState>> result) {
        result.setReturnValue(StateSelector.parse(definition, variant));
    }

    /** The filtered stream is always the definition's own state list. */
    @WrapOperation(
        method = "lambda$loadBlockStateDefinitions$8",
        at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;filter(Ljava/util/function/Predicate;)Ljava/util/stream/Stream;")
    )
    private Stream<BlockState> nitro$selectDirectly(Stream<BlockState> states, Predicate<BlockState> predicate,
                                                    Operation<Stream<BlockState>> original) {
        return predicate instanceof StateSelector selector ? selector.states() : original.call(states, predicate);
    }

    @Inject(method = "loadAllBlockStates", at = @At("RETURN"))
    private void nitro$forgetLayout(CallbackInfo callback) {
        StateSelector.forget();
    }
}
