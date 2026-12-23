package net.lax1dude.eaglercraft.v1_8.teavmcompat.plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import org.teavm.classlib.ReflectionContext;
import org.teavm.classlib.ReflectionSupplier;
import org.teavm.model.ClassReader;
import org.teavm.model.FieldReader;
import org.teavm.model.MethodDescriptor;
import org.teavm.model.MethodReader;
import org.teavm.model.ValueType;

/**
 * Chromium Client: lets mod config classes use reflection in the browser.
 *
 * TeaVM only keeps reflection data for classes a ReflectionSupplier asks for, so libraries that build
 * configs by reflection (Gson, toml4j, ukulib's ReflectionUtils.newInstance) fail with
 * IllegalAccessException / NoSuchMethodException. This opens the fields and the no-argument
 * constructor of mod classes that are Serializable (config objects) and classes nested in those.
 * Game, JDK and library classes are left alone so the client does not grow (enums need no reflection:
 * Gson's enum adapter is replaced with one that uses Class.getEnumConstants()).
 */
public class ChromiumConfigReflectionSupplier implements ReflectionSupplier {
    private static final String[] SKIP_PREFIXES = {
        "java.", "javax.", "jdk.", "sun.", "com.sun.", "org.teavm.", "net.minecraft.", "com.mojang.",
        "net.lax1dude.", "io.netty.", "it.unimi.", "com.google.", "org.apache.", "org.joml.", "org.slf4j.",
        "org.lwjgl.", "org.spongepowered.", "com.llamalad7.", "net.fabricmc.", "org.objectweb.", "kotlin.",
        "chromium.", "org.jspecify.", "org.jetbrains.", "com.ibm.", "org.osgi.", "com.lmax.", "joptsimple.",
        "org.tukaani.", "net.jpountz.", "com.jcraft.", "org.json.", "oshi.", "com.sun.jna."
    };

    /** Settings classes that aren't Serializable and are read or made by reflection. */
    private static final java.util.Set<String> SETTINGS = java.util.Set.of(
        "dev.suh.simplestrokes.Config", "me.sootysplash.box.Config", "com.keyshow.KeyShowConfig",
        "dev.tr7zw.trender.gui.impl.client.config.LibGuiConfig", "dev.tr7zw.transition.config.TransitionConfig");
    /** Settings classes that extend this one are made by EmLib by reflection (SmoothGui). */
    private static final String EMLIB = "com.ezzenix.emlib.config.EmConfig";

    private static boolean skipped(String className) {
        for (String p : SKIP_PREFIXES) {
            if (className.startsWith(p)) return true;
        }
        return false;
    }

    private static final java.util.Map<String, Boolean> CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    private static boolean looksLikeConfig(ReflectionContext context, String className) {
        Boolean cached = CACHE.get(className);
        if (cached != null) return cached;
        boolean result = compute(context, className);
        CACHE.put(className, result);
        return result;
    }

    private static boolean compute(ReflectionContext context, String className) {
        if (skipped(className)) return false;
        ClassReader cls = context.getClassSource().get(className);
        if (cls == null) return false;
        if (SETTINGS.contains(className) || EMLIB.equals(cls.getParent())) return true;
        // config objects: ukulib requires configs to be Serializable, and so do most config libraries
        for (String itf : cls.getInterfaces()) {
            if ("java.io.Serializable".equals(itf)) return true;
        }
        // nested classes of a config class (Config$Section, ...)
        int dollar = className.lastIndexOf('$');
        return dollar > 0 && looksLikeConfig(context, className.substring(0, dollar));
    }

    @Override
    public Collection<String> getAccessibleFields(ReflectionContext context, String className) {
        if (!looksLikeConfig(context, className)) return Collections.emptyList();
        ClassReader cls = context.getClassSource().get(className);
        if (cls == null) return Collections.emptyList();
        List<String> names = new ArrayList<>();
        for (FieldReader field : cls.getFields()) {
            names.add(field.getName());
        }
        return names;
    }

    @Override
    public Collection<MethodDescriptor> getAccessibleMethods(ReflectionContext context, String className) {
        // Mojang's converter for older worlds copies a BitSet with Commons Lang's ObjectUtils.clone, which calls clone() by reflection
        if ("java.util.BitSet".equals(className)) return Collections.singletonList(new MethodDescriptor("clone", ValueType.object("java.lang.Object")));
        if (!looksLikeConfig(context, className)) return Collections.emptyList();
        ClassReader cls = context.getClassSource().get(className);
        if (cls == null) return Collections.emptyList();
        MethodReader init = cls.getMethod(new MethodDescriptor("<init>", ValueType.VOID));
        return init == null ? Collections.emptyList() : Collections.singletonList(init.getDescriptor());
    }
}
