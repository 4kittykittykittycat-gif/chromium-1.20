package net.lax1dude.eaglercraft.v1_8.internal.teavm;

import net.lax1dude.eaglercraft.v1_8.internal.IEaglerFilesystem;
import net.lax1dude.eaglercraft.v1_8.internal.VFSFilenameIterator;
import net.lax1dude.eaglercraft.v1_8.internal.buffer.ByteBuffer;

/**
 * Chromium Client: browsers sometimes close the save database while the game is running
 * ("The database connection is closing"). Instead of crashing, reopen it and try once more.
 */
public class ReconnectingFilesystem implements IEaglerFilesystem {

	private final String dbName;
	private IEaglerFilesystem fs;
	private int reopens;

	private ReconnectingFilesystem(String dbName, IEaglerFilesystem fs) {
		this.dbName = dbName;
		this.fs = fs;
	}

	public static IEaglerFilesystem wrap(String dbName) {
		return new ReconnectingFilesystem(dbName, IndexedDBFilesystem.createFilesystemRaw(dbName));
	}

	static boolean isClosed(Throwable t) {
		for (int i = 0; t != null && i < 6; ++i, t = t.getCause()) {
			String m = String.valueOf(t.getMessage()).toLowerCase();
			if (m.contains("closing") || m.contains("closed database") || m.contains("database is closed")
					|| m.contains("connection is closed") || m.contains("invalidstateerror") || m.contains("idbdatabase is null")) {
				return true;
			}
		}
		return false;
	}

	private boolean reopen(RuntimeException e) {
		if (!isClosed(e) || reopens >= 50) return false;
		++reopens;
		IEaglerFilesystem old = fs;
		try {
			fs = IndexedDBFilesystem.createFilesystemRaw(dbName);
		} catch (Throwable t) {
			return false;
		}
		try {
			old.closeHandle();
		} catch (Throwable t) {
		}
		System.err.println("Chromium: save database was closed by the browser, reopened it (" + reopens + ")");
		return true;
	}

	public String getFilesystemName() { return fs.getFilesystemName(); }
	public String getInternalDBName() { return fs.getInternalDBName(); }
	public boolean isRamdisk() { return fs.isRamdisk(); }

	public boolean eaglerDelete(String p) {
		try { return fs.eaglerDelete(p); } catch (RuntimeException e) { if (!reopen(e)) throw e; return fs.eaglerDelete(p); }
	}

	public ByteBuffer eaglerRead(String p) {
		try { return fs.eaglerRead(p); } catch (RuntimeException e) { if (!reopen(e)) throw e; return fs.eaglerRead(p); }
	}

	public void eaglerWrite(String p, ByteBuffer d) {
		int pos = d.position();
		try { fs.eaglerWrite(p, d); } catch (RuntimeException e) { if (!reopen(e)) throw e; d.position(pos); fs.eaglerWrite(p, d); }
	}

	public void eaglerWriteBatch(String[] p, ByteBuffer[] d) {
		int[] pos = new int[d.length];
		for (int i = 0; i < d.length; ++i) pos[i] = d[i].position();
		try { fs.eaglerWriteBatch(p, d); } catch (RuntimeException e) {
			if (!reopen(e)) throw e;
			for (int i = 0; i < d.length; ++i) d[i].position(pos[i]);
			fs.eaglerWriteBatch(p, d);
		}
	}

	public void eaglerDeleteBatch(String[] p) {
		try { fs.eaglerDeleteBatch(p); } catch (RuntimeException e) { if (!reopen(e)) throw e; fs.eaglerDeleteBatch(p); }
	}

	public void eaglerDeleteRecursive(String p) {
		try { fs.eaglerDeleteRecursive(p); } catch (RuntimeException e) { if (!reopen(e)) throw e; fs.eaglerDeleteRecursive(p); }
	}

	public boolean eaglerExists(String p) {
		try { return fs.eaglerExists(p); } catch (RuntimeException e) { if (!reopen(e)) throw e; return fs.eaglerExists(p); }
	}

	public boolean eaglerMove(String a, String b) {
		try { return fs.eaglerMove(a, b); } catch (RuntimeException e) { if (!reopen(e)) throw e; return fs.eaglerMove(a, b); }
	}

	public int eaglerCopy(String a, String b) {
		try { return fs.eaglerCopy(a, b); } catch (RuntimeException e) { if (!reopen(e)) throw e; return fs.eaglerCopy(a, b); }
	}

	public int eaglerSize(String p) {
		try { return fs.eaglerSize(p); } catch (RuntimeException e) { if (!reopen(e)) throw e; return fs.eaglerSize(p); }
	}

	// Listing can't be safely repeated after names were already handed out, so only retry when it failed at the start.
	public void eaglerIterate(String p, VFSFilenameIterator itr, boolean recursive) {
		boolean[] any = new boolean[1];
		VFSFilenameIterator w = watch(itr, any);
		try { fs.eaglerIterate(p, w, recursive); } catch (RuntimeException e) { if (any[0] || !reopen(e)) throw e; fs.eaglerIterate(p, itr, recursive); }
	}

	public void eaglerIterateChildren(String p, VFSFilenameIterator itr) {
		boolean[] any = new boolean[1];
		VFSFilenameIterator w = watch(itr, any);
		try { fs.eaglerIterateChildren(p, w); } catch (RuntimeException e) { if (any[0] || !reopen(e)) throw e; fs.eaglerIterateChildren(p, itr); }
	}

	private static VFSFilenameIterator watch(VFSFilenameIterator itr, boolean[] any) {
		return new VFSFilenameIterator() {
			public void next(String n) { any[0] = true; itr.next(n); }
			public void end() { itr.end(); }
		};
	}

	public long eaglerGetRevision(String p) {
		try { return fs.eaglerGetRevision(p); } catch (RuntimeException e) { if (!reopen(e)) throw e; return fs.eaglerGetRevision(p); }
	}

	public void closeHandle() { fs.closeHandle(); }
}
