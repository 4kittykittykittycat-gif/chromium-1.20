package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.lang;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.io.File;

/** ProcessBuilder.Redirect: processes can't start in the browser, so these are only remembered. */
public class TProcessBuilder$Redirect {
	public static final TProcessBuilder$Redirect PIPE = new TProcessBuilder$Redirect(TProcessBuilder$Redirect$Type.PIPE, null);
	public static final TProcessBuilder$Redirect INHERIT = new TProcessBuilder$Redirect(TProcessBuilder$Redirect$Type.INHERIT, null);
	public static final TProcessBuilder$Redirect DISCARD = new TProcessBuilder$Redirect(TProcessBuilder$Redirect$Type.WRITE, null);
	private final TProcessBuilder$Redirect$Type type;
	private final File file;

	private TProcessBuilder$Redirect(TProcessBuilder$Redirect$Type type, File file) {
		this.type = type;
		this.file = file;
	}

	public TProcessBuilder$Redirect$Type type() { return type; }
	public File file() { return file; }
	public static TProcessBuilder$Redirect from(File f) { return new TProcessBuilder$Redirect(TProcessBuilder$Redirect$Type.READ, f); }
	public static TProcessBuilder$Redirect to(File f) { return new TProcessBuilder$Redirect(TProcessBuilder$Redirect$Type.WRITE, f); }
	public static TProcessBuilder$Redirect appendTo(File f) { return new TProcessBuilder$Redirect(TProcessBuilder$Redirect$Type.APPEND, f); }
}
