package com.tinsl.nitro.mixin.particle;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.tinsl.nitro.frame.Feature;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/**
 * Each particle looks up its light every frame and searches for blocks to bump into every tick. Light
 * is kept for a tick, and the search is skipped where there is nothing but air.
 */
@Mixin(Particle.class)
public abstract class ParticleMixin {
    /** Fences and walls reach half a block out of their own block. */
    @Unique private static final double NITRO$REACH = 1;

    @Shadow @Final protected ClientLevel level;
    @Shadow protected double x;
    @Shadow protected double y;
    @Shadow protected double z;

    @Unique private long nitro$litBlock;
    @Unique private long nitro$litTick = Long.MIN_VALUE;
    @Unique private int nitro$light;

    @WrapMethod(method = "getLightColor")
    private int nitro$lightOncePerTick(float partialTick, Operation<Integer> original) {
        if (!Feature.PARTICLES.on()) {
            return original.call(partialTick);
        }
        long tick = level.getGameTime();
        long block = BlockPos.asLong(Mth.floor(x), Mth.floor(y), Mth.floor(z));
        if (tick != nitro$litTick || block != nitro$litBlock) {
            nitro$light = original.call(partialTick);
            nitro$litTick = tick;
            nitro$litBlock = block;
        }
        return nitro$light;
    }

    @WrapOperation(method = "move(DDD)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;collideBoundingBox(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Lnet/minecraft/world/level/Level;Ljava/util/List;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 nitro$nothingInAir(Entity entity, Vec3 movement, AABB box, Level world, List<VoxelShape> shapes, Operation<Vec3> original) {
        return Feature.PARTICLES.on() && nitro$onlyAir(box.expandTowards(movement).inflate(NITRO$REACH))
            ? movement : original.call(entity, movement, box, world, shapes);
    }

    @Unique
    private boolean nitro$onlyAir(AABB box) {
        int minX = SectionPos.posToSectionCoord(box.minX);
        int minY = SectionPos.posToSectionCoord(box.minY);
        int minZ = SectionPos.posToSectionCoord(box.minZ);
        int maxX = SectionPos.posToSectionCoord(box.maxX);
        int maxY = SectionPos.posToSectionCoord(box.maxY);
        int maxZ = SectionPos.posToSectionCoord(box.maxZ);
        for (int chunkX = minX; chunkX <= maxX; chunkX++) {
            for (int chunkZ = minZ; chunkZ <= maxZ; chunkZ++) {
                LevelChunk chunk = level.getChunkSource().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
                if (chunk == null) {
                    return false;
                }
                for (int section = Math.max(minY, level.getMinSection()); section <= Math.min(maxY, level.getMaxSection() - 1); section++) {
                    if (!chunk.getSection(level.getSectionIndexFromSectionY(section)).hasOnlyAir()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }
}
