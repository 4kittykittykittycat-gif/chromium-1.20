import java.io.File; import java.util.*;
import org.teavm.tooling.*; import org.teavm.vm.*;
public class Run {
	public static void main(String[] a) throws Exception {
		TeaVMTool t = new TeaVMTool();
		t.setTargetType(TeaVMTargetType.WEBASSEMBLY_GC);
		t.setMainClass(a[0]); t.setTargetDirectory(new File(a[1])); t.setTargetFileName("classes.wasm");
		t.setOptimizationLevel(TeaVMOptimizationLevel.valueOf(a[2]));
		List<File> fs = new ArrayList<>(); for (String x : a[4].split(":")) if (!x.isEmpty()) fs.add(new File(x)); t.setClassPath(fs);
		List<java.net.URL> u = new ArrayList<>(); for (String s : a[4].split(":")) u.add(new File(s).toURI().toURL());
		t.setClassLoader(new java.net.URLClassLoader(u.toArray(new java.net.URL[0]), Run.class.getClassLoader()));
		t.setStrict(true); t.setLog(new ConsoleTeaVMToolLog(false));
		t.generate();
		t.getProblemProvider().getSevereProblems().forEach(p -> System.out.println(p.getText() + " " + Arrays.toString(p.getParams())));
	}
}
