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

	/** A list of things from a file. Gson doesn't find out here what is in a List, and would make maps of them (1.16.1 and older read their player lists so). */
	public static <T> java.util.List<T> list(com.google.gson.Gson gson, java.io.Reader in, Class<T> kind) {
		com.google.gson.JsonElement all = gson.fromJson(in, com.google.gson.JsonElement.class);
		if (all == null || all.isJsonNull()) {
			return null;
		}
		if (!all.isJsonArray()) {
			throw new com.google.gson.JsonParseException("not a list");
		}
		java.util.List<T> out = new java.util.ArrayList<>();
		for (com.google.gson.JsonElement e : all.getAsJsonArray()) {
			out.add(gson.fromJson(e, kind));
		}
		return out;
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
