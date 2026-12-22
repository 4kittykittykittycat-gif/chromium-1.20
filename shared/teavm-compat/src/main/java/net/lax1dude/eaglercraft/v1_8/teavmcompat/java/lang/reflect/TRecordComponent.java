package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.lang.reflect;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.lang.reflect.Method;
import java.lang.reflect.Type;

/** One component of a record: its name, type and accessor method (found from the record's own fields and methods). */
public final class TRecordComponent {
	private final Class<?> record;
	private final String name;
	private final Class<?> type;
	private final Method accessor;

	public TRecordComponent(Class<?> record, String name, Class<?> type, Method accessor) {
		this.record = record;
		this.name = name;
		this.type = type;
		this.accessor = accessor;
	}

	public String getName() { return name; }
	public Class<?> getType() { return type; }
	public Type getGenericType() { return type; }
	public String getGenericSignature() { return null; }
	public Method getAccessor() { return accessor; }
	public Class<?> getDeclaringRecord() { return record; }
	@Override public String toString() { return type.getName() + " " + name; }
}
