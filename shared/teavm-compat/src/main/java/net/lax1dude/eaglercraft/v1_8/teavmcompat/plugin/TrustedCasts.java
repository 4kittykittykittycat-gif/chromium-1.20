package net.lax1dude.eaglercraft.v1_8.teavmcompat.plugin;

import org.teavm.model.BasicBlock;
import org.teavm.model.ClassHolder;
import org.teavm.model.ClassHolderTransformer;
import org.teavm.model.ClassHolderTransformerContext;
import org.teavm.model.Instruction;
import org.teavm.model.MethodHolder;
import org.teavm.model.ValueType;
import org.teavm.model.instructions.CastInstruction;

/**
 * Checking that an object is a java.util.function.Function means a walk through thousands of lambda classes, and Mojang's
 * DataFixerUpper does it for every step of every value (63 % of all its time). Those casts only come from generics and can't
 * fail, so they're not checked. Every other check stays.
 */
public class TrustedCasts implements ClassHolderTransformer {
	@Override
	public void transformClass(ClassHolder cls, ClassHolderTransformerContext context) {
		if (!cls.getName().startsWith("com.mojang.datafixers.") && !cls.getName().startsWith("com.mojang.serialization.") && !cls.getName().startsWith("java.util.function.")) return;
		for (MethodHolder m : cls.getMethods()) {
			if (m.getProgram() == null) continue;
			for (BasicBlock b : m.getProgram().getBasicBlocks()) for (Instruction i : b) {
				if (i instanceof CastInstruction c && c.getTargetType() instanceof ValueType.Object o && (o.getClassName().startsWith("java.util.function.") || o.getClassName().startsWith("com.mojang."))) c.setWeak(true);
			}
		}
	}
}
