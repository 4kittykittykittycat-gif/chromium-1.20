package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.beans;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.util.HashMap;
import java.util.Map;

public class TFeatureDescriptor {
	private String name, displayName, shortDescription;
	private boolean expert, hidden, preferred;
	private final Map<String, Object> values = new HashMap<>();

	public TFeatureDescriptor() { }
	public String getName() { return name; }
	public void setName(String n) { name = n; }
	public String getDisplayName() { return displayName == null ? name : displayName; }
	public void setDisplayName(String n) { displayName = n; }
	public String getShortDescription() { return shortDescription == null ? getDisplayName() : shortDescription; }
	public void setShortDescription(String s) { shortDescription = s; }
	public boolean isExpert() { return expert; }
	public void setExpert(boolean b) { expert = b; }
	public boolean isHidden() { return hidden; }
	public void setHidden(boolean b) { hidden = b; }
	public boolean isPreferred() { return preferred; }
	public void setPreferred(boolean b) { preferred = b; }
	public void setValue(String k, Object v) { values.put(k, v); }
	public Object getValue(String k) { return values.get(k); }
}
