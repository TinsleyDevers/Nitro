package com.tinsl.nitro.frame;

/** Things Nitro can switch while the game runs, which lets it check that they help on this PC. */
public enum Feature {
    HUD_CACHE("hudCache"),
    SHADOWS("shadowRefreshRate"),
    HIDDEN_ENTITIES("hiddenEntities"),
    PARTICLES("fastParticles");

    public final String key;
    private boolean installed;
    private boolean enabled = true;
    private boolean rejected;

    Feature(String key) {
        this.key = key;
    }

    public boolean on() {
        return installed && enabled && !rejected;
    }

    boolean installed() {
        return installed;
    }

    /** @param installed false when the config or another mod keeps the feature's code out of the game */
    public void install(boolean installed) {
        this.installed = installed;
    }

    /** For the rest of the session, because it measured slower. */
    void reject() {
        rejected = true;
    }

    void enable(boolean enabled) {
        this.enabled = enabled;
    }
}
