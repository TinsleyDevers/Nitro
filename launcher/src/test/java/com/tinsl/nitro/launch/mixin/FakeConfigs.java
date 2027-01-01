package com.tinsl.nitro.launch.mixin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Mixin's MixinConfig is not public either, and lives in another package than the index. */
public final class FakeConfigs {
    public static final Class<?> TYPE = MixinConfig.class;

    private FakeConfigs() {}

    public static Object config(String mixinPackage, String... targets) {
        return new MixinConfig(mixinPackage, targets);
    }
}

final class MixinConfig {
    private final transient Map<String, List<Object>> mixinMapping = new HashMap<>();
    private final String mixinPackage;

    MixinConfig(String mixinPackage, String... targets) {
        this.mixinPackage = mixinPackage;
        for (String target : targets) {
            mixinMapping.put(target, List.of());
        }
    }

    public String getMixinPackage() {
        return mixinPackage;
    }
}
