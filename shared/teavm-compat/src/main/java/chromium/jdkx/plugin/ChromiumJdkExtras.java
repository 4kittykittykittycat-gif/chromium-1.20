package chromium.jdkx.plugin;

import java.util.HashMap;
import java.util.Map;
import org.teavm.model.ClassHolder;
import org.teavm.model.ClassHolderTransformer;
import org.teavm.model.ClassHolderTransformerContext;
import org.teavm.model.ClassReader;
import org.teavm.model.FieldHolder;
import org.teavm.model.FieldReference;
import org.teavm.model.MethodDescriptor;
import org.teavm.model.MethodHolder;
import org.teavm.model.Program;
import org.teavm.model.ReferenceCache;
import org.teavm.model.ValueType;
import org.teavm.model.Variable;
import org.teavm.model.instructions.BinaryInstruction;
import org.teavm.model.instructions.BinaryOperation;
import org.teavm.model.instructions.GetFieldInstruction;
import org.teavm.model.instructions.IntegerConstantInstruction;
import org.teavm.model.instructions.NumericOperandType;
import org.teavm.model.instructions.PutFieldInstruction;
import org.teavm.model.util.ModelUtils;
import org.teavm.parsing.ClassRefsRenamer;

/**
 * Chromium Client: copies methods (and fields) from small "donor" classes into Java library classes
 * the browser build already has, the same way teavm-compat's JdkMethodInjector does. Only methods
 * and fields the class doesn't have yet are added; nothing that exists is replaced.
 */
public class ChromiumJdkExtras implements ClassHolderTransformer {
	private static final String D = "chromium.jdkx.inject.";
	private static final String GSON_RECORDS = "com.google.gson.internal.reflect.ReflectionHelper$RecordSupportedHelper";
	private static final String LIST_ITERATOR = "java.util.AbstractList$TListIteratorImpl";
	private static final String[][] DONORS = {
		{ "java.util.zip.ZipEntry", "ZipEntryExtras" },
		{ "java.io.File", "FileExtras" },
		{ "java.lang.Class", "ClassExtras" },
		{ "java.lang.Integer", "IntegerExtras" },
		{ "java.lang.Long", "LongExtras" },
		{ "java.lang.Double", "DoubleExtras" },
		{ "java.lang.Float", "FloatExtras" },
		{ "java.net.URLConnection", "URLConnectionExtras" },
		{ "java.nio.file.Files", "FilesExtras" },
		{ "java.security.SecureRandom", "SecureRandomExtras" },
		{ "java.util.concurrent.CompletableFuture", "CompletableFutureExtras" },
		{ "java.net.ServerSocket", "ServerSocketExtras" },
		{ "java.net.DatagramSocket", "DatagramSocketExtras" },
		{ "java.lang.Process", "ProcessExtras" },
		{ "java.lang.reflect.Method", "MethodExtras" },
		{ "java.lang.reflect.Array", "ArrayExtras" },
		{ "java.lang.invoke.MethodHandles", "MethodHandlesExtras" },
		{ "java.lang.ProcessBuilder", "ProcessBuilderExtras" },
		{ "java.lang.reflect.Type", "TypeExtras" },
		{ "java.nio.file.WatchService", "WatchServiceExtras" },
		{ "java.net.http.HttpClient$Builder", "HttpClientBuilderExtras" },
		{ "java.net.http.HttpClient", "HttpClientExtras" },
		{ GSON_RECORDS, "GsonRecordExtras" },
	};

	/** Methods another plugin only stubs (they throw or return nothing): ours replace them. */
	private static final String[] REPLACE = { "java.net.URLConnection getContentLengthLong()J",
			// Gson asks Class.isRecord by reflection, which the browser refuses: every settings file read that way failed from the second start on
			GSON_RECORDS + " isRecord(Ljava/lang/Class;)Z" };
	private static final String COMPAT = "net.lax1dude.eaglercraft.v1_8.teavmcompat.";

	private final ReferenceCache referenceCache = new ReferenceCache();
	private final Map<String, String> donors = new HashMap<>();

	public ChromiumJdkExtras() {
		for (String[] d : DONORS) donors.put(d[0], D + d[1]);
	}

	@Override
	public void transformClass(ClassHolder cls, ClassHolderTransformerContext context) {
		if (cls.getName().equals(LIST_ITERATOR)) fixListIterator(cls, context);
		String donorName = donors.get(cls.getName());
		if (donorName == null) return;
		ClassReader donor = context.getHierarchy().getClassSource().get(donorName);
		if (donor == null) {
			context.getDiagnostics().error(null, "chromium jdk extras: donor class {{c0}} not found", donorName);
			return;
		}
		String target = cls.getName();
		ClassHolder copy = ModelUtils.copyClass(donor);
		ClassHolder renamed = new ClassRefsRenamer(referenceCache, n -> n.equals(donorName) ? target : javaName(n)).rename(copy);
		for (MethodHolder m : renamed.getMethods().toArray(new MethodHolder[0])) {
			String name = m.getName();
			if (name.equals("<clinit>") || name.equals("<init>") || m.getProgram() == null) continue;
			MethodHolder old = cls.getMethod(m.getDescriptor());
			if (old != null) {
				if (!replaces(target, m) && !(isStub(old) && !isStub(m) && !isPlaceholder(m))) continue;
				cls.removeMethod(old);
			}
			renamed.removeMethod(m);
			cls.addMethod(m);
		}
		for (FieldHolder f : renamed.getFields().toArray(new FieldHolder[0])) {
			if (cls.getField(f.getName()) != null) continue;
			renamed.removeField(f);
			cls.addField(f);
		}
	}

	/**
	 * TeaVM 0.13.1's ArrayList iterator forgets to count what add() puts in, so next() right after adding before the
	 * last element throws NoSuchElementException. Fabric's HudElementRegistry does exactly that: CatHud, Clarity, MasEffects,
	 * SimpleStrokes and PvP HUD never started. This adds the missing "sz++" at the start of add().
	 */
	private static void fixListIterator(ClassHolder cls, ClassHolderTransformerContext context) {
		MethodHolder add = cls.getMethod(new MethodDescriptor("add", ValueType.object("java.lang.Object"), ValueType.VOID));
		if (add == null || add.getProgram() == null || cls.getField("sz") == null) {
			context.getDiagnostics().error(null, "chromium jdk extras: ArrayList's iterator changed, check fixListIterator");
			return;
		}
		Program p = add.getProgram();
		FieldReference sz = new FieldReference(cls.getName(), "sz");
		Variable self = p.variableAt(0), old = p.createVariable(), one = p.createVariable(), sum = p.createVariable();
		GetFieldInstruction get = new GetFieldInstruction();
		get.setInstance(self);
		get.setField(sz);
		get.setFieldType(ValueType.INTEGER);
		get.setReceiver(old);
		IntegerConstantInstruction c = new IntegerConstantInstruction();
		c.setConstant(1);
		c.setReceiver(one);
		BinaryInstruction plus = new BinaryInstruction(BinaryOperation.ADD, NumericOperandType.INT);
		plus.setFirstOperand(old);
		plus.setSecondOperand(one);
		plus.setReceiver(sum);
		PutFieldInstruction put = new PutFieldInstruction();
		put.setInstance(self);
		put.setField(sz);
		put.setFieldType(ValueType.INTEGER);
		put.setValue(sum);
		p.basicBlockAt(0).addFirstAll(java.util.Arrays.asList(get, c, plus, put));
	}

	/** A method teavm-compat added that only throws ("eagler teavm-compat: ... stub"): ours is better. */
	private static boolean isStub(MethodHolder m) {
		org.teavm.model.Program p = m.getProgram();
		if (p == null) return false; // native: TeaVM implements it itself
		if (p.basicBlockCount() > 3) return false;
		boolean raises = false, message = false;
		int count = 0;
		for (int i = 0; i < p.basicBlockCount(); i++) {
			for (org.teavm.model.Instruction ins : p.basicBlockAt(i)) {
				count++;
				if (ins instanceof org.teavm.model.instructions.RaiseInstruction) raises = true;
				if (ins instanceof org.teavm.model.instructions.StringConstantInstruction) {
					String v = ((org.teavm.model.instructions.StringConstantInstruction) ins).getConstant();
					if (v != null && v.startsWith("eagler teavm-compat:")) message = true;
				}
			}
		}
		return raises && message && count <= 8;
	}

	/** Donor methods that stand for the real class's own method: an empty body returning 0/false/null, or doing nothing. */
	private static boolean isPlaceholder(MethodHolder m) {
		org.teavm.model.Program p = m.getProgram();
		if (p == null || p.basicBlockCount() != 1) return false;
		int n = 0;
		for (org.teavm.model.Instruction i : p.basicBlockAt(0)) {
			n++;
			if (!(i instanceof org.teavm.model.instructions.ExitInstruction || i instanceof org.teavm.model.instructions.NullConstantInstruction
					|| i instanceof org.teavm.model.instructions.IntegerConstantInstruction || i instanceof org.teavm.model.instructions.LongConstantInstruction)) return false;
		}
		return n <= 2;
	}

	private static boolean replaces(String cls, MethodHolder m) {
		String key = cls + " " + m.getName() + m.getDescriptor().signatureToString();
		for (String r : REPLACE) if (r.equals(key)) return true;
		return false;
	}

	/**
	 * Donors may name the browser library's own classes (TParameter, TProtectionDomain): those become
	 * their java.* names, the same way TeaVM renames them, so there is only ever one class.
	 */
	static String javaName(String n) {
		if (!n.startsWith(COMPAT)) return n;
		String rest = n.substring(COMPAT.length());
		if (!(rest.startsWith("java.") || rest.startsWith("javax.") || rest.startsWith("jdk.") || rest.startsWith("sun."))) return n;
		int dot = rest.lastIndexOf('.');
		String simple = rest.substring(dot + 1);
		return simple.startsWith("T") ? rest.substring(0, dot + 1) + simple.substring(1) : n;
	}
}
