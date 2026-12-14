package com.tinsl.nitro.mixin.telemetry;

import com.tinsl.nitro.diagnostics.ReloadTimings;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(MultiPackResourceManager.class)
abstract class ResourceManagerKindMixin implements ReloadTimings.TypedResources {
    @Unique
    private ReloadTimings.Kind nitro$kind;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void nitro$rememberResourceType(PackType type, List<PackResources> packs, CallbackInfo ci) {
        nitro$kind = type == PackType.CLIENT_RESOURCES
            ? ReloadTimings.Kind.CLIENT_RESOURCES : ReloadTimings.Kind.SERVER_DATA;
    }

    @Override
    public ReloadTimings.Kind nitro$reloadKind() {
        return nitro$kind;
    }
}
