package com.tinsl.nitro.launch;

import nitro.agent.boot.NitroHooks;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.io.InputStream;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.jar.JarOutputStream;
import java.util.zip.ZipEntry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JarContentsPatchTest {
    private static final String NAME = "cpw.mods.jarhandling.JarContents";

    @TempDir Path dir;

    @AfterEach
    void removeHook() {
        NitroHooks.JAR_OPENER = null;
    }

    /** Loads the patched interface next to the real one, so the JVM verifies it. */
    private static Class<?> patched() throws Exception {
        byte[] original;
        try (InputStream in = cpw.mods.jarhandling.JarContents.class.getResourceAsStream("JarContents.class")) {
            original = in.readAllBytes();
        }
        byte[] bytes = LoaderPatches.patchJarContents(original);
        assertNotNull(bytes);
        return new ClassLoader(JarContentsPatchTest.class.getClassLoader()) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                return name.equals(NAME) ? defined() : super.loadClass(name, resolve);
            }

            private Class<?> defined() {
                Class<?> loaded = findLoadedClass(NAME);
                return loaded != null ? loaded : defineClass(NAME, bytes, 0, bytes.length);
            }
        }.loadClass(NAME);
    }

    @Test
    void returnsWhatTheHookOpened() throws Exception {
        Class<?> type = patched();
        InvocationHandler nothing = (proxy, method, args) -> null;
        Object opened = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, nothing);
        NitroHooks.JAR_OPENER = paths -> opened;
        Method of = type.getMethod("of", Collection.class);
        assertSame(opened, of.invoke(null, List.of(dir)));
        assertSame(opened, type.getMethod("of", Path.class).invoke(null, dir));
    }

    @Test
    void preloadHandsEachJarOutOnceAndLeavesBrokenOnesToTheLoader() throws Exception {
        Path mods = Files.createDirectory(dir.resolve("mods"));
        Path good = mods.resolve("good.jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(good))) {
            out.putNextEntry(new ZipEntry("some/pack/Thing.class"));
            out.closeEntry();
        }
        Path broken = Files.writeString(mods.resolve("broken.jar"), "not a zip");
        JarPreload preload = JarPreload.start(dir);
        var contents = (cpw.mods.jarhandling.JarContents) preload.open(List.of(good));
        assertEquals(java.util.Set.of("some.pack"), contents.getPackages());
        assertEquals(good.toAbsolutePath(), contents.getPrimaryPath());
        assertNull(preload.open(List.of(good)));
        assertNull(preload.open(List.of(broken)));
        assertThrows(Exception.class, () -> cpw.mods.jarhandling.JarContents.of(broken));
        contents.close();
        preload.closeUnused();
    }

    /** They would end up in the hook, waiting for a jar that they are to open themselves. */
    @Test
    void openersDoNotCallThePatchedMethod() throws Exception {
        try (InputStream in = JarPreload.class.getResourceAsStream("JarPreload.class")) {
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String method, String descriptor, String signature, String[] exceptions) {
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitMethodInsn(int opcode, String owner, String name, String desc, boolean itf) {
                            assertFalse(owner.equals(NAME.replace('.', '/')) && name.equals("of"), method);
                        }
                    };
                }
            }, 0);
        }
    }

    /** A jar in a jar in a jar, looked up the way FML's JarInJarDependencyLocator does it. */
    @Test
    void preloadKnowsTheJarsInsideOfJars() throws Exception {
        Path mods = Files.createDirectory(dir.resolve("mods"));
        byte[] inner = jar(Map.of("inner/pack/Thing.class", new byte[0]));
        byte[] middle = jar(Map.of("middle/pack/Thing.class", new byte[0], "META-INF/jarjar/inner.jar", inner,
            "META-INF/jarjar/metadata.json", "{\"jars\":[{\"path\": \"META-INF/jarjar/inner.jar\"}]}".getBytes()));
        Path outer = Files.write(mods.resolve("outer.jar"), jar(Map.of("META-INF/jarjar/middle.jar", middle,
            "META-INF/jarjar/metadata.json", "{\"jars\":[{\"path\": \"META-INF/jarjar/middle.jar\"}]}".getBytes())));
        JarPreload preload = JarPreload.start(dir);
        var outerJar = cpw.mods.jarhandling.SecureJar.from((cpw.mods.jarhandling.JarContents) preload.open(List.of(outer)));
        var middleJar = nested(preload, outerJar, "META-INF/jarjar/middle.jar", "middle.pack");
        nested(preload, middleJar, "META-INF/jarjar/inner.jar", "inner.pack");
        preload.closeUnused();
    }

    private static cpw.mods.jarhandling.SecureJar nested(JarPreload preload, cpw.mods.jarhandling.SecureJar parent, String name, String pack) throws Exception {
        Path path = parent.getPath(name);
        var uri = new java.net.URI("jij:" + path.toAbsolutePath().toUri().getRawSchemeSpecificPart()).normalize();
        // No waiting: whoever has the outer jar finds the ones inside of it open too.
        var contents = (cpw.mods.jarhandling.JarContents) preload.open(
            List.of(java.nio.file.FileSystems.newFileSystem(uri, Map.of("packagePath", path)).getPath("/")));
        assertNotNull(contents, name);
        assertEquals(java.util.Set.of(pack), contents.getPackages());
        assertSame(contents, preload.open(List.of(java.nio.file.FileSystems.newFileSystem(uri, Map.of("packagePath", path)).getPath("/"))));
        return cpw.mods.jarhandling.SecureJar.from(contents);
    }

    private static byte[] jar(Map<String, byte[]> files) throws Exception {
        var bytes = new java.io.ByteArrayOutputStream();
        try (JarOutputStream out = new JarOutputStream(bytes)) {
            for (var file : files.entrySet()) {
                out.putNextEntry(new ZipEntry(file.getKey()));
                out.write(file.getValue());
                out.closeEntry();
            }
        }
        return bytes.toByteArray();
    }
}
