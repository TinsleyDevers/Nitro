package com.tinsl.nitro.mixin.unlock;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.recipes.UnlockListeners;
import com.tinsl.nitro.recipes.UnlockListenersAccess;
import net.minecraft.advancements.critereon.RecipeUnlockedTrigger;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.server.PlayerAdvancements;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.function.Function;

@Mixin(SimpleCriterionTrigger.class)
public abstract class CriterionListenersMixin implements UnlockListenersAccess {
    @Shadow @Final private Map<PlayerAdvancements, ?> players;

    @WrapOperation(method = "addPlayerListener", at = @At(value = "INVOKE",
        target = "Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;"))
    private Object nitro$sortByRecipe(Map<?, ?> map, Object player, Function<?, ?> create, Operation<Object> original) {
        Function<Object, Object> sorted = unused -> new UnlockListeners();
        return original.call(map, player, (Object) this instanceof RecipeUnlockedTrigger ? sorted : create);
    }

    @Override
    @Nullable
    public UnlockListeners nitro$listeners(PlayerAdvancements player) {
        return players.get(player) instanceof UnlockListeners listeners ? listeners : null;
    }
}
