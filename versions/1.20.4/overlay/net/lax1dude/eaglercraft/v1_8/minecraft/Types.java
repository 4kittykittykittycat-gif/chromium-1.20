package net.lax1dude.eaglercraft.v1_8.minecraft;

import com.google.gson.reflect.TypeToken;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Arrays;

/** Gson type tokens like List of String. Gson normally reads them from generics, which TeaVM doesn't keep. */
public final class Types {

	private Types() {
	}

	@SuppressWarnings("unchecked")
	public static <T> TypeToken<T> of(Class<?> raw, Type... arguments) {
		return (TypeToken<T>) TypeToken.get(new Generic(raw, arguments));
	}

	private static final class Generic implements ParameterizedType {
		private final Class<?> raw;
		private final Type[] arguments;

		Generic(Class<?> raw, Type[] arguments) {
			this.raw = raw;
			this.arguments = arguments;
		}

		@Override
		public Type[] getActualTypeArguments() {
			return this.arguments.clone();
		}

		@Override
		public Type getRawType() {
			return this.raw;
		}

		@Override
		public Type getOwnerType() {
			return null;
		}

		@Override
		public boolean equals(Object o) {
			return o instanceof ParameterizedType p && this.raw.equals(p.getRawType()) && Arrays.equals(this.arguments, p.getActualTypeArguments());
		}

		@Override
		public int hashCode() {
			return this.raw.hashCode() ^ Arrays.hashCode(this.arguments);
		}
	}
}
