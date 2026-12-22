package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Methods with empty bodies stand for the real class's own methods and are never copied. */
public final class HttpClientBuilderExtras {
	/** The browser follows redirects by itself. */
	public java.net.http.HttpClient.Builder followRedirects(java.net.http.HttpClient.Redirect r) { return (java.net.http.HttpClient.Builder) (Object) this; }
}
