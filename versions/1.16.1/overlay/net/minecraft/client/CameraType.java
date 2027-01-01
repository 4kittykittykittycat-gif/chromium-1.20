package net.minecraft.client;

/** Ours. 1.16.2 and later have a class like this. Here the camera is a number in the options: 0, 1 or 2. */
public enum CameraType {
	FIRST_PERSON, THIRD_PERSON_BACK, THIRD_PERSON_FRONT;

	static final CameraType[] ALL = values();

	public boolean isFirstPerson() {
		return this == FIRST_PERSON;
	}
}
