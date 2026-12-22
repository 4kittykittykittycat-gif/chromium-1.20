package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Methods with empty bodies stand for the real class's own methods and are never copied. */
public final class ZipEntryExtras {
	/* donor fields start empty (null): their initial values aren't copied */
	private java.nio.file.attribute.FileTime chromium$atime, chromium$ctime;
	public long getTime() { return 0; }
	public void setTime(long t) { }
	public java.util.zip.ZipEntry setLastModifiedTime(java.nio.file.attribute.FileTime t) { setTime(t.toMillis()); return (java.util.zip.ZipEntry) (Object) this; }
	public java.nio.file.attribute.FileTime getLastModifiedTime() { long t = getTime(); return t == -1 ? null : java.nio.file.attribute.FileTime.fromMillis(t); }
	public java.util.zip.ZipEntry setLastAccessTime(java.nio.file.attribute.FileTime t) { chromium$atime = t; return (java.util.zip.ZipEntry) (Object) this; }
	public java.nio.file.attribute.FileTime getLastAccessTime() { return chromium$atime; }
	public java.util.zip.ZipEntry setCreationTime(java.nio.file.attribute.FileTime t) { chromium$ctime = t; return (java.util.zip.ZipEntry) (Object) this; }
	public java.nio.file.attribute.FileTime getCreationTime() { return chromium$ctime; }
}
