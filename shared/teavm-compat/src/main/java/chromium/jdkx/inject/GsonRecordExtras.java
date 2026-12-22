package chromium.jdkx.inject;

/* Chromium Client: replaces Gson's reflective "is this class a record?" with a direct check (see ChromiumJdkExtras.REPLACE). */
public final class GsonRecordExtras {
	public boolean isRecord(Class<?> raw) { return raw.getSuperclass() == java.lang.Record.class; }
}
