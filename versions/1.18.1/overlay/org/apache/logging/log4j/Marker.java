package org.apache.logging.log4j;

/** Ours, see Logger. */
public interface Marker {
	String getName();

	Marker setParents(Marker... parents);

	Marker addParents(Marker... parents);
}
