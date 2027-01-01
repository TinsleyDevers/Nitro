package com.tinsl.nitro.mixin.unlock;

import com.tinsl.nitro.recipes.UnlockListeners;
import com.tinsl.nitro.recipes.UnlockListenersAccess;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.RecipeUnlockedTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.storage.loot.LootContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Optional;

/**
 * Every recipe has an advancement waiting for it, and each unlocked recipe asked all of them. With Quark
 * unlocking every recipe for a new player that is 20,000 times 20,000, four seconds of frozen server.
 */
@Mixin(RecipeUnlockedTrigger.class)
public abstract class RecipeUnlockedMixin {
    @Inject(method = "trigger(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/crafting/RecipeHolder;)V", at = @At("HEAD"), cancellable = true)
    private void nitro$askOnlyThoseWaiting(ServerPlayer player, RecipeHolder<?> recipe, CallbackInfo callback) {
        UnlockListeners listeners = ((UnlockListenersAccess) this).nitro$listeners(player.getAdvancements());
        if (listeners == null) {
            return;
        }
        callback.cancel();
        List<CriterionTrigger.Listener<RecipeUnlockedTrigger.TriggerInstance>> waiting = listeners.with(recipe.id());
        if (waiting.isEmpty()) {
            return;
        }
        LootContext context = EntityPredicate.createContext(player, player);
        // All conditions are checked before the first reward, as in the original.
        waiting.stream().filter(listener -> {
            Optional<ContextAwarePredicate> condition = listener.trigger().player();
            return condition.isEmpty() || condition.get().matches(context);
        }).toList().forEach(listener -> listener.run(player.getAdvancements()));
    }
}
