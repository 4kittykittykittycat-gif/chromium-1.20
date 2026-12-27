package org.apache.logging.log4j;

/** Ours, see Logger. */
public final class MarkerManager {
	private MarkerManager() {
	}

	public static Marker getMarker(String name, Marker parent) {
		return getMarker(name);
	}

	public static Marker getMarker(String name) {
		return new Marker() {
			@Override
			public String getName() {
				return name;
			}

			@Override
			public Marker setParents(Marker... parents) {
				return this;
			}

			@Override
			public Marker addParents(Marker... parents) {
				return this;
			}
		};
	}
}
