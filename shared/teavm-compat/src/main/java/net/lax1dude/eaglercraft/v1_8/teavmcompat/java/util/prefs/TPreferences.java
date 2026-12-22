package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.util.prefs;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Preferences kept for the session (the browser has no registry). Reading and writing works; they reset on reload. */
public class TPreferences {
	public static final int MAX_KEY_LENGTH = 80, MAX_VALUE_LENGTH = 8192, MAX_NAME_LENGTH = 80;
	private static final TPreferences USER = new TPreferences(null, "", true), SYSTEM = new TPreferences(null, "", false);
	private final TPreferences parent;
	private final String name;
	private final boolean user;
	private final Map<String, String> values = new LinkedHashMap<>();
	private final Map<String, TPreferences> kids = new LinkedHashMap<>();
	private boolean removed;

	protected TPreferences(TPreferences parent, String name, boolean user) { this.parent = parent; this.name = name; this.user = user; }

	public static TPreferences userRoot() { return USER; }
	public static TPreferences systemRoot() { return SYSTEM; }
	public static TPreferences userNodeForPackage(Class<?> c) { return USER.node(pkg(c)); }
	public static TPreferences systemNodeForPackage(Class<?> c) { return SYSTEM.node(pkg(c)); }

	private static String pkg(Class<?> c) {
		String n = c.getName();
		int i = n.lastIndexOf('.');
		return i < 0 ? "/<unnamed>" : "/" + n.substring(0, i).replace('.', '/');
	}

	public TPreferences node(String path) {
		if (path.isEmpty()) return this;
		if (path.startsWith("/")) return (user ? USER : SYSTEM).node(path.substring(1));
		TPreferences n = this;
		for (String part : path.split("/")) {
			if (part.isEmpty()) continue;
			TPreferences next = n.kids.get(part);
			if (next == null) { next = new TPreferences(n, part, user); n.kids.put(part, next); }
			n = next;
		}
		return n;
	}

	public boolean nodeExists(String path) {
		if (path.isEmpty()) return !removed;
		TPreferences n = path.startsWith("/") ? (user ? USER : SYSTEM) : this;
		for (String part : path.split("/")) {
			if (part.isEmpty()) continue;
			n = n.kids.get(part);
			if (n == null) return false;
		}
		return true;
	}

	public void removeNode() { if (parent != null) parent.kids.remove(name); removed = true; }
	public String name() { return name; }
	public String absolutePath() { return parent == null ? "/" : (parent.parent == null ? "" : parent.absolutePath()) + "/" + name; }
	public TPreferences parent() { return parent; }
	public boolean isUserNode() { return user; }
	public String[] keys() { return values.keySet().toArray(new String[0]); }
	public String[] childrenNames() { return kids.keySet().toArray(new String[0]); }
	public void clear() { values.clear(); }
	public void flush() { }
	public void sync() { }

	public void put(String k, String v) { if (k == null || v == null) throw new NullPointerException(); values.put(k, v); }
	public String get(String k, String def) { String v = values.get(k); return v == null ? def : v; }
	public void remove(String k) { values.remove(k); }
	public void putInt(String k, int v) { put(k, Integer.toString(v)); }
	public int getInt(String k, int def) { try { String v = values.get(k); return v == null ? def : Integer.parseInt(v); } catch (NumberFormatException e) { return def; } }
	public void putLong(String k, long v) { put(k, Long.toString(v)); }
	public long getLong(String k, long def) { try { String v = values.get(k); return v == null ? def : Long.parseLong(v); } catch (NumberFormatException e) { return def; } }
	public void putBoolean(String k, boolean v) { put(k, Boolean.toString(v)); }
	public boolean getBoolean(String k, boolean def) { String v = values.get(k); return v == null ? def : v.equalsIgnoreCase("true") ? true : v.equalsIgnoreCase("false") ? false : def; }
	public void putFloat(String k, float v) { put(k, Float.toString(v)); }
	public float getFloat(String k, float def) { try { String v = values.get(k); return v == null ? def : Float.parseFloat(v); } catch (NumberFormatException e) { return def; } }
	public void putDouble(String k, double v) { put(k, Double.toString(v)); }
	public double getDouble(String k, double def) { try { String v = values.get(k); return v == null ? def : Double.parseDouble(v); } catch (NumberFormatException e) { return def; } }
	public void putByteArray(String k, byte[] v) { put(k, java.util.Base64.getEncoder().encodeToString(v)); }
	public byte[] getByteArray(String k, byte[] def) { try { String v = values.get(k); return v == null ? def : java.util.Base64.getDecoder().decode(v); } catch (IllegalArgumentException e) { return def; } }
	@Override public String toString() { return (user ? "User" : "System") + " Preference Node: " + absolutePath(); }
}
