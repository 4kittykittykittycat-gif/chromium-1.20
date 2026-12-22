package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Methods with empty bodies stand for the real class's own methods and are never copied. */
public final class FilesExtras {
	/** Files.newDirectoryStream(dir, "*.json"): the entries whose file name matches the glob. */
	public static java.nio.file.DirectoryStream<java.nio.file.Path> newDirectoryStream(java.nio.file.Path dir, String glob) throws java.io.IOException {
		return chromium.jdkx.support.GlobDirectoryStream.open(dir, glob);
	}
	public static java.nio.file.Path setAttribute(java.nio.file.Path p, String attr, Object value, java.nio.file.LinkOption... options) { return p; }
}
