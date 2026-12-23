package com.google.common.reflect;

/**
 * Our own, instead of Guava's: that one reads its type from generics, which TeaVM doesn't keep. In the whole game only Mojang's
 * data fixers use it, in 13 places, and only ask whether one type is a parent of another. The answers are written down here,
 * taken from the original. Without it, worlds from older versions can't be opened.
 */
public abstract class TypeToken<T> {
	private static final String[] NAMES = {
		"FunctionType$Instance$Mu$1", "optics.profunctors.AffineP$Mu$1", "optics.profunctors.Cartesian$Mu$1", "optics.profunctors.Closed$Mu$1",
		"optics.profunctors.Cocartesian$Mu$1", "optics.profunctors.Profunctor$Mu$1", "optics.profunctors.TraversalP$Mu$1",
		"Typed$1", "Typed$2", "Typed$3", "Typed$4", "Typed$5", "Typed$6"
	};
	/** One line for each name: which of the others are its parents, or itself. */
	private static final String[] PARENTS = {
		"1110111000000", "0110110000000", "0010010000000", "0001010000000", "0000110000000", "0000010000000", "0110111000000",
		"0010010100000", "0010010010000", "0110110001000", "0110110000100", "0110110000010", "0110110000001"
	};

	private final int kind;

	protected TypeToken() {
		String name = this.getClass().getName();
		int found = -1;
		for (int i = 0; i < NAMES.length; i++) {
			if (name.equals("com.mojang.datafixers." + NAMES[i])) {
				found = i;
				break;
			}
		}
		if (found < 0) {
			throw new IllegalArgumentException("Unknown type: " + name);
		}
		this.kind = found;
	}

	public final boolean isSupertypeOf(TypeToken<?> type) {
		return PARENTS[type.kind].charAt(this.kind) == '1';
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof TypeToken<?> t && t.kind == this.kind;
	}

	@Override
	public int hashCode() {
		return this.kind;
	}

	@Override
	public String toString() {
		return NAMES[this.kind];
	}
}
