package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Methods with empty bodies stand for the real class's own methods and are never copied. */
public final class FileExtras {
	public boolean setWritable(boolean w) { return false; }
	public boolean setWritable(boolean w, boolean ownerOnly) { return setWritable(w); }
	public boolean setReadable(boolean r, boolean ownerOnly) { return true; }
	public boolean setReadable(boolean r) { return true; }
	public boolean setExecutable(boolean x, boolean ownerOnly) { return false; }
	public boolean setExecutable(boolean x) { return false; }
}
