package org.lwjgl.system;

/**
 * Chromium Client: LWJGL pointer constants for the browser build. Fake-heap
 * addresses are 64-bit handles, so pointers are always 8 bytes here.
 */
public interface Pointer {

	int POINTER_SIZE = 8;
	int POINTER_SHIFT = 3;
	int CLONG_SIZE = 8;
	int CLONG_SHIFT = 3;
	boolean BITS32 = false;
	boolean BITS64 = true;

	long address();
}
