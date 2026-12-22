package net.lax1dude.eaglercraft.v1_8.teavmcompat.inject;

import java.io.IOException;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.FileStore;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.FileAttributeView;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.UserPrincipal;
import java.util.Set;

/**
 * java.nio.file.Files methods the browser has no equivalent for. They behave the way the JDK does
 * on a file system without that feature (null view, IOException), so callers that already handle
 * that case keep running instead of crashing on an UnsupportedOperationException.
 * Chromium Client: getFileAttributeView, newByteChannel and setLastModifiedTime changed
 * (F3+L profiling archive and F3+S texture dump crashed the game).
 */
public final class FilesInject {
	public static FileStore getFileStore(Path path) throws IOException {
		throw new IOException("Files.getFileStore is unsupported in the browser runtime");
	}

	public static Path createLink(Path link, Path existing) throws IOException {
		throw new UnsupportedOperationException("Files.createLink is unsupported in the browser runtime");
	}

	// JDK: "returns null if the attribute view type is not available"
	public static <V extends FileAttributeView> V getFileAttributeView(Path path, Class<V> type, LinkOption... options) {
		return null;
	}

	public static Object getAttribute(Path path, String attribute, LinkOption... options) throws IOException {
		throw new UnsupportedOperationException("Files.getAttribute is unsupported in the browser runtime");
	}

	public static UserPrincipal getOwner(Path path, LinkOption... options) throws IOException {
		throw new UnsupportedOperationException("Files.getOwner is unsupported in the browser runtime");
	}

	public static Set<PosixFilePermission> getPosixFilePermissions(Path path, LinkOption... options) throws IOException {
		throw new UnsupportedOperationException("Files.getPosixFilePermissions is unsupported in the browser runtime");
	}

	public static SeekableByteChannel newByteChannel(Path path, Set<? extends OpenOption> options, FileAttribute<?>... attrs) throws IOException {
		throw new IOException("Files.newByteChannel is unsupported in the browser runtime: " + path);
	}

	public static Path setLastModifiedTime(Path path, FileTime time) throws IOException {
		return path;
	}

	public static Path setPosixFilePermissions(Path path, Set<PosixFilePermission> perms) throws IOException {
		throw new UnsupportedOperationException("Files.setPosixFilePermissions is unsupported in the browser runtime");
	}
}
