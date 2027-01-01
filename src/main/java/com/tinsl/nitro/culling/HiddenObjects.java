package com.tinsl.nitro.culling;

import com.tinsl.nitro.Nitro;
import com.tinsl.nitro.compat.Shaders;
import com.tinsl.nitro.frame.Feature;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.LinkedTransferQueue;
import java.util.concurrent.TransferQueue;

/**
 * Finds out on another thread which mobs and block entities stand behind solid blocks, so that they
 * need not be drawn. Something new is drawn until the answer is in, and hidden things are asked about
 * more often than visible ones, so they are back within a frame or two of coming into view.
 */
public final class HiddenObjects {
    private static final long ASK_HIDDEN = 25_000_000;
    private static final long ASK_VISIBLE = 250_000_000;
    /** Boxes are only a rough outline of what gets drawn. */
    private static final double SLACK = 0.5;
    /** Larger things are nearly always partly visible, and nine lines say little about them. */
    private static final double LARGEST = 6;

    private static final TransferQueue<Visibility> questions = new LinkedTransferQueue<>();

    private static volatile ClientLevel level;
    private static volatile Vec3 eye = Vec3.ZERO;
    private static long now;
    private static boolean usable;

    private HiddenObjects() {}

    public static void start() {
        Thread thread = new Thread(HiddenObjects::answer, "Nitro culling");
        thread.setDaemon(true);
        thread.setPriority(Thread.NORM_PRIORITY - 1);
        thread.start();
    }

    /** Once per frame, before anything asks. */
    public static void beginFrame() {
        Minecraft minecraft = Minecraft.getInstance();
        Camera camera = minecraft.gameRenderer.getMainCamera();
        now = System.nanoTime();
        level = minecraft.level;
        eye = camera.getPosition();
        // From inside a wall, as a spectator, everything would count as hidden.
        usable = Feature.HIDDEN_ENTITIES.on() && level != null && minecraft.player != null && !minecraft.player.isSpectator()
            && !level.getBlockState(camera.getBlockPosition()).isSolidRender(level, camera.getBlockPosition());
    }

    public static boolean hides(Hideable object, AABB box) {
        // Things out of the camera's sight can still cast a visible shadow.
        if (!usable || Shaders.drawingShadows() || !(box.getSize() <= LARGEST)) {
            return false;
        }
        Visibility visibility = object.nitro$visibility();
        if (!visibility.waiting && now - visibility.asked > (visibility.hidden ? ASK_HIDDEN : ASK_VISIBLE)) {
            visibility.box = box.inflate(SLACK);
            visibility.asked = now;
            visibility.waiting = true;
            questions.add(visibility);
        }
        return visibility.hidden;
    }

    private static void answer() {
        Snapshot snapshot = new Snapshot();
        while (true) {
            Visibility visibility;
            try {
                visibility = questions.take();
            } catch (InterruptedException stop) {
                return;
            }
            boolean hidden = false;
            try {
                snapshot.use(level);
                hidden = snapshot.level != null && hidden(snapshot, eye, visibility.box);
            } catch (RuntimeException changedWhileReading) {
                // The render thread may replace a chunk at any moment. Shown until the next answer.
                Nitro.LOGGER.debug("Nitro: could not check whether something is hidden", changedWhileReading);
            }
            visibility.hidden = hidden;
            visibility.waiting = false;
            if (questions.isEmpty()) {
                // Blocks may change before the next question, and a world that was left must not be kept.
                snapshot.use(null);
            }
        }
    }

    private static boolean hidden(Snapshot snapshot, Vec3 from, AABB box) {
        return !box.contains(from)
            && !Sight.anyPartVisible(snapshot, from.x, from.y, from.z, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
    }

    /** Remembers the last section, since a line usually stays in one for several blocks. */
    private static final class Snapshot implements Sight.Blocks {
        private final BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
        private ClientLevel level;
        private LevelChunkSection section;
        private long at = Long.MIN_VALUE;

        void use(ClientLevel level) {
            if (this.level != level || level == null) {
                this.level = level;
                section = null;
                at = Long.MIN_VALUE;
            }
        }

        @Override
        public boolean solid(int x, int y, int z) {
            int sectionX = SectionPos.blockToSectionCoord(x);
            int sectionY = SectionPos.blockToSectionCoord(y);
            int sectionZ = SectionPos.blockToSectionCoord(z);
            long key = SectionPos.asLong(sectionX, sectionY, sectionZ);
            if (key != at) {
                at = key;
                section = find(sectionX, sectionY, sectionZ);
            }
            if (section == null || section.hasOnlyAir()) {
                return false;
            }
            BlockState state = section.getBlockState(x & 15, y & 15, z & 15);
            return state.canOcclude() && state.isSolidRender(level, position.set(x, y, z));
        }

        private LevelChunkSection find(int x, int y, int z) {
            if (y < level.getMinSection() || y >= level.getMaxSection()) {
                return null;
            }
            ChunkAccess chunk = level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
            return chunk == null ? null : chunk.getSection(level.getSectionIndexFromSectionY(y));
        }
    }
}
