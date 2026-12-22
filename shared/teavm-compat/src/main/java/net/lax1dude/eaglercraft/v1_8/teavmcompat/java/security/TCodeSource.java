package net.lax1dude.eaglercraft.v1_8.teavmcompat.java.security;

/* Chromium Client: Java library class the browser build lacked (added by !! 37). TeaVM maps T<Name> to the real name. */
import java.net.URL;
import java.security.cert.Certificate;

/** Where code came from. In the browser everything is baked into one program, so there is no location. */
public class TCodeSource {
	private final URL location;
	private final Certificate[] certs;
	public TCodeSource(URL location, Certificate[] certs) { this.location = location; this.certs = certs; }
	public final URL getLocation() { return location; }
	public final Certificate[] getCertificates() { return certs == null ? null : certs.clone(); }
}
