package com.tinsl.nitro.mixin.safety;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.item.ItemPropertyFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;

/** Client setup runs on several threads and many mods register item properties there without queueing. */
@Mixin(ItemProperties.class)
public abstract class ItemPropertiesMixin {
    @WrapMethod(method = "register(Lnet/minecraft/world/item/Item;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/client/renderer/item/ItemPropertyFunction;)V")
    private static void nitro$oneAtATime(Item item, ResourceLocation name, ItemPropertyFunction property, Operation<Void> original) {
        synchronized (ItemProperties.class) {
            original.call(item, name, property);
        }
    }
}
