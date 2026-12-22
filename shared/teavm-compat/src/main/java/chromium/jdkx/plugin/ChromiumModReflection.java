package chromium.jdkx.plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import org.teavm.classlib.ReflectionContext;
import org.teavm.classlib.ReflectionSupplier;
import org.teavm.model.ClassReader;
import org.teavm.model.FieldReader;
import org.teavm.model.MethodReader;
import org.teavm.model.MethodDescriptor;

/**
 * Chromium Client: lets mods use reflection on their own classes (all fields, constructors and methods).
 * TeaVM only asks about classes a mod actually hands to reflection (a settings class given to Gson,
 * an event object, a data class read from JSON), so other classes cost nothing. Minecraft, the game's
 * libraries and the Java library keep their normal (small) reflection set.
 */
public class ChromiumModReflection implements ReflectionSupplier {
	/** false: fields and constructors only (smaller; used when the full set makes the build too big). */
	protected boolean methods() {
		return true;
	}

	private static final String[] SKIP = { "java.", "javax.", "jdk.", "sun.", "com.sun.", "org.teavm.", "net.minecraft.", "com.mojang.",
			"net.lax1dude.", "io.netty.", "it.unimi.", "com.google.", "org.apache.", "org.joml.", "org.slf4j.", "org.lwjgl.",
			"org.spongepowered.", "com.llamalad7.", "chromium.jdkx.", "org.threeten." };

	static boolean modClass(String name) {
		for (String s : SKIP) if (name.startsWith(s)) return false;
		return true;
	}

	@Override
	public Collection<String> getAccessibleFields(ReflectionContext context, String className) {
		if (!modClass(className)) return Collections.emptyList();
		ClassReader c = context.getClassSource().get(className);
		if (c == null) return Collections.emptyList();
		List<String> out = new ArrayList<>();
		for (FieldReader f : c.getFields()) out.add(f.getName());
		return out;
	}

	@Override
	public Collection<MethodDescriptor> getAccessibleMethods(ReflectionContext context, String className) {
		if (!modClass(className)) return Collections.emptyList();
		ClassReader c = context.getClassSource().get(className);
		if (c == null) return Collections.emptyList();
		List<MethodDescriptor> out = new ArrayList<>();
		for (MethodReader m : c.getMethods()) {
			if (m.getName().equals("<clinit>") || m.getProgram() == null && !m.getName().equals("<init>")) continue;
			if (!methods() && !m.getName().equals("<init>")) continue;
			// a program's main(String[]) is the browser's entry point; TeaVM can't also call it by reflection
			if (m.getName().equals("main") && m.parameterCount() == 1 && m.parameterType(0).toString().equals("java.lang.String[]")) continue;
			out.add(m.getDescriptor());
		}
		return out;
	}
}
