package com.tinsl.nitro.mixin.sable;

import com.google.common.collect.ImmutableList;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.Nitro;
import com.tinsl.nitro.compat.SableProperties;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.function.BiConsumer;

/**
 * Sable applies its data-driven physics block properties to every block state of every block each
 * time a ServerLevel is constructed. The properties are stored on the (global) BlockState objects
 * and depend only on the loaded definitions, so with 46 dimensions the same work is done 46 times
 * (~0.3 s each, all on the server thread while the world opens). Apply once per data pack load,
 * and that one time on all cores: no two blocks share a state.
 */
@Mixin(targets = "dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertiesDefinitionLoader", remap = false)
public abstract class SableApplyOnceMixin {
    @Unique private static BiConsumer<BlockState, StateDefinition<Block, BlockState>> nitro$definition;

    /** Definitions were (re)loaded from data packs: the next applyAll must run. */
    @Inject(method = "apply", at = @At("RETURN"))
    private void nitro$markDirty(CallbackInfo ci) {
        SableProperties.current = false;
    }

    @WrapMethod(method = "applyAll")
    private void nitro$applyOnce(Operation<Void> original) {
        if (SableProperties.current) {
            return;
        }
        long start = System.nanoTime();
        SableProperties.applyOnAllCores(original::call);
        SableProperties.current = true;
        Nitro.LOGGER.info("Nitro: applied Sable physics block properties in {} ms, once for this data pack load instead of once per dimension",
            (System.nanoTime() - start) / 1_000_000L);
    }

    @Inject(method = "applyToBlocks", at = @At("HEAD"))
    private static void nitro$remember(@Coerce Object definition, CallbackInfo callback) throws ReflectiveOperationException {
        Class<?> state = Class.forName("dev.ryanhcode.sable.mixinterface.block_properties.BlockStateExtension", false, definition.getClass().getClassLoader());
        MethodHandle load = MethodHandles.publicLookup().findVirtual(state, "sable$loadProperties",
                MethodType.methodType(void.class, StateDefinition.class, definition.getClass()))
            .asType(MethodType.methodType(void.class, BlockState.class, StateDefinition.class, Object.class));
        nitro$definition = (blockState, block) -> {
            try {
                load.invokeExact(blockState, block, definition);
            } catch (RuntimeException | Error e) {
                throw e;
            } catch (Throwable t) {
                throw new IllegalStateException(t);
            }
        };
    }

    @WrapOperation(method = "applyToBlocks", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/state/StateDefinition;getPossibleStates()Lcom/google/common/collect/ImmutableList;"))
    private static ImmutableList<BlockState> nitro$later(StateDefinition<Block, BlockState> block, Operation<ImmutableList<BlockState>> original) {
        return SableProperties.later(block, nitro$definition) ? ImmutableList.of() : original.call(block);
    }
}
