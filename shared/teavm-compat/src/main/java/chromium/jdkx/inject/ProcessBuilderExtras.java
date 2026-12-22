package chromium.jdkx.inject;

/* Chromium Client: methods added to the browser's Java library (ChromiumJdkExtras copies the ones the class lacks).
 * Processes can't start in the browser; redirects are accepted and do nothing. */
public final class ProcessBuilderExtras {
	public ProcessBuilder redirectOutput(ProcessBuilder.Redirect r) { return (ProcessBuilder) (Object) this; }
	public ProcessBuilder redirectError(ProcessBuilder.Redirect r) { return (ProcessBuilder) (Object) this; }
	public ProcessBuilder redirectInput(ProcessBuilder.Redirect r) { return (ProcessBuilder) (Object) this; }
	public ProcessBuilder redirectOutput(java.io.File f) { return (ProcessBuilder) (Object) this; }
	public ProcessBuilder redirectError(java.io.File f) { return (ProcessBuilder) (Object) this; }
	public ProcessBuilder redirectInput(java.io.File f) { return (ProcessBuilder) (Object) this; }
	public ProcessBuilder.Redirect redirectOutput() { return ProcessBuilder.Redirect.PIPE; }
	public ProcessBuilder.Redirect redirectError() { return ProcessBuilder.Redirect.PIPE; }
	public ProcessBuilder.Redirect redirectInput() { return ProcessBuilder.Redirect.PIPE; }
}
