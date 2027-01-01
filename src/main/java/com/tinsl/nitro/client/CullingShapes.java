package com.tinsl.nitro.client;

/** Which resource reload MoreCulling's culling shapes have to be from. */
public final class CullingShapes {
    /** A byte, because every block state keeps one. Comes round after 255 reloads. */
    private static volatile byte round = 1;

    private CullingShapes() {}

    public static byte round() {
        return round;
    }

    public static synchronized void startOver() {
        byte next = (byte) (round + 1);
        round = next == 0 ? 1 : next; // 0 is for states that have no shape yet
    }
}
