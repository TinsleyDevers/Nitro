package nitro.agent.boot;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.PrintStream;
import java.lang.module.Configuration;
import java.lang.module.ModuleDescriptor;
import java.lang.module.ModuleFinder;
import java.lang.module.ModuleReader;
import java.lang.module.ModuleReference;
import java.lang.module.ResolutionException;
import java.lang.module.ResolvedModule;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Runs against the resolver of the Java the tests run on, so that one missing method there does not go unnoticed. */
class ResolverPatchTest {
    @Test
    void everythingThePatchNeedsExistsInThisJava() throws Exception {
        FastGraph.selfTest();
        FastExports.selfTest();
        try (InputStream in = Object.class.getResourceAsStream("/java/lang/module/Resolver.class")) {
            assertNotNull(ResolverPatch.patch(in.readAllBytes()));
        }
    }

    @Test
    void acceptsTheModulesOfARunningJava() throws Exception {
        assertNull(compare(ModuleLayer.boot().configuration()));
    }

    @Test
    void failsLikeJavaDoes() throws Exception {
        Module automatic = new Module(ModuleDescriptor.newAutomaticModule("a").packages(Set.of("shared", "only.a")));
        Module same = new Module(ModuleDescriptor.newAutomaticModule("b").packages(Set.of("shared", "only.b")));
        assertNotNull(compareReading(automatic, same));

        Module exporter = new Module(ModuleDescriptor.newModule("c").exports("only.a"));
        assertNotNull(compareReading(automatic, exporter));

        Module user = new Module(ModuleDescriptor.newModule("d").uses("missing.Service"));
        assertNotNull(compareReading(user, exporter));
        Module provider = new Module(ModuleDescriptor.newModule("e").packages(Set.of("impl")).provides("missing.Service", List.of("impl.Provider")));
        assertNotNull(compareReading(provider, exporter));

        Module served = new Module(ModuleDescriptor.newModule("f").uses("only.a.Service"));
        assertNull(compareReading(served, exporter));
    }

    /** The first module reads the second one. */
    private static String compareReading(Module first, Module second) throws Exception {
        Configuration empty = Configuration.empty();
        Constructor<ResolvedModule> resolved = ResolvedModule.class.getDeclaredConstructor(Configuration.class, ModuleReference.class);
        resolved.setAccessible(true);
        ResolvedModule a = resolved.newInstance(empty, first);
        ResolvedModule b = resolved.newInstance(empty, second);
        return compare(Map.of(a, Set.of(b), b, Set.of()));
    }

    private static String compare(Configuration configuration) throws Exception {
        Map<ResolvedModule, Set<ResolvedModule>> graph = new HashMap<>();
        for (ResolvedModule module : configuration.modules()) {
            graph.put(module, module.reads().stream().collect(Collectors.toSet()));
        }
        return compare(graph);
    }

    /** @return what both Java and Nitro complain about, null if neither does */
    private static String compare(Map<ResolvedModule, Set<ResolvedModule>> graph) throws Exception {
        Class<?> type = Class.forName("java.lang.module.Resolver");
        Constructor<?> constructor = type.getDeclaredConstructor(ModuleFinder.class, List.class, ModuleFinder.class, PrintStream.class);
        constructor.setAccessible(true);
        Object resolver = constructor.newInstance(ModuleFinder.of(), List.of(Configuration.empty()), ModuleFinder.of(), null);
        Method check = type.getDeclaredMethod("checkExportSuppliers", Map.class);
        check.setAccessible(true);
        String java = complaint(g -> {
            try {
                check.invoke(resolver, g);
            } catch (InvocationTargetException e) {
                throw (RuntimeException) e.getCause();
            } catch (IllegalAccessException e) {
                throw new AssertionError(e);
            }
        }, graph);
        assertEquals(java, complaint(g -> FastExports.checkExportSuppliers(resolver, g), graph));
        return java;
    }

    private static String complaint(Consumer<Map<ResolvedModule, Set<ResolvedModule>>> check, Map<ResolvedModule, Set<ResolvedModule>> graph) {
        try {
            check.accept(graph);
            return null;
        } catch (ResolutionException e) {
            return e.getMessage();
        }
    }

    private static final class Module extends ModuleReference {
        Module(ModuleDescriptor.Builder descriptor) {
            super(descriptor.build(), null);
        }

        @Override
        public ModuleReader open() {
            throw new UnsupportedOperationException();
        }
    }
}
