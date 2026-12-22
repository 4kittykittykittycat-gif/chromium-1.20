package chromium.jdkx.plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import org.teavm.classlib.ReflectionContext;
import org.teavm.classlib.ReflectionSupplier;
import org.teavm.model.AnnotationReader;
import org.teavm.model.AnnotationValue;
import org.teavm.model.ClassReader;
import org.teavm.model.FieldReader;
import org.teavm.model.MethodDescriptor;
import org.teavm.model.MethodReader;

/**
 * Chromium Client: reflection for the mod classes the Mod Converter marked. When a mod uses reflection
 * or method handles, the converter marks the classes it names (Settings.class, an event class...) with
 * {@code @Reflected(flags)}: 1 = fields, 2 = methods, 4 = constructors. Only those classes get the
 * extra reflection data, which keeps the build small (opening every mod class made it run out of memory).
 */
public class ChromiumMarkedReflection implements ReflectionSupplier {
	static final String[] MARKS = { "chromium.compat.shared2.Reflected", "chromium.compat.Reflected" };

	static int flags(ReflectionContext context, String className) {
		ClassReader c = context.getClassSource().get(className);
		if (c == null) return 0;
		for (String mark : MARKS) {
			AnnotationReader a = c.getAnnotations().get(mark);
			if (a == null) continue;
			AnnotationValue v = a.getValue("value");
			return v == null ? 7 : v.getInt();
		}
		return 0;
	}

	@Override
	public Collection<String> getAccessibleFields(ReflectionContext context, String className) {
		if ((flags(context, className) & 1) == 0) return Collections.emptyList();
		List<String> out = new ArrayList<>();
		for (FieldReader f : context.getClassSource().get(className).getFields()) out.add(f.getName());
		return out;
	}

	@Override
	public Collection<MethodDescriptor> getAccessibleMethods(ReflectionContext context, String className) {
		int f = flags(context, className);
		if ((f & 6) == 0) return Collections.emptyList();
		List<MethodDescriptor> out = new ArrayList<>();
		for (MethodReader m : context.getClassSource().get(className).getMethods()) {
			String n = m.getName();
			if (n.equals("<clinit>")) continue;
			if (n.equals("<init>") ? (f & 4) == 0 : (f & 2) == 0 || m.getProgram() == null) continue;
			if (n.equals("main") && m.parameterCount() == 1) continue;
			out.add(m.getDescriptor());
		}
		return out;
	}
}
