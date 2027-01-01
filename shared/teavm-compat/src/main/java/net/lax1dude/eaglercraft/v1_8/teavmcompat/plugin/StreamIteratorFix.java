package net.lax1dude.eaglercraft.v1_8.teavmcompat.plugin;

import org.teavm.model.ClassHolder;
import org.teavm.model.ClassHolderTransformer;
import org.teavm.model.ClassHolderTransformerContext;
import org.teavm.model.MethodHolder;

/**
 * TeaVM's iterator of a stream forgets the element hasNext() already took when forEachRemaining() goes on from there, so one
 * element is lost without a word. Mojang's NbtOps and JsonOps merge maps exactly that way: chests of upgraded worlds lost items.
 * Without its own forEachRemaining it uses the one of java.util.Iterator, which is right.
 */
public class StreamIteratorFix implements ClassHolderTransformer {
	@Override
	public void transformClass(ClassHolder cls, ClassHolderTransformerContext context) {
		if (!cls.getName().endsWith("StreamIterator") || !cls.getName().contains("java.util.stream.")) return; // the ones for int, long and double too
		for (MethodHolder m : cls.getMethods().toArray(new MethodHolder[0])) if (m.getName().equals("forEachRemaining")) cls.removeMethod(m);
	}
}
