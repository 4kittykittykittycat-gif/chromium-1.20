import com.google.gson.*;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.preprocessor.GlslPreprocessor;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.renderer.*;

/**
 * For versions with Mojang's new renderer (1.21.5 and later): every pipeline of the game, with the shaders as our renderer gives them to WebGL.
 * Usage: DumpPipelines <assets/minecraft folder> <output .js>, then check_new.py <output .js>
 */
public class DumpPipelines {
	static Path assets;

	static String shader(String name, String end, ShaderDefines defines) throws Exception {
		Set<String> seen = new HashSet<>();
		GlslPreprocessor p = new GlslPreprocessor() {
			@Override
			public String applyImport(boolean near, String name) {
				try {
					return seen.add(name) ? Files.readString(assets.resolve("shaders/include/" + name.substring(name.indexOf(':') + 1))) : null;
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			}
		};
		String text = String.join("", p.process(Files.readString(assets.resolve("shaders/" + name + end))));
		return eaglercraftonline.gpu.WebShaders.translate(GlslPreprocessor.injectDefines(text, defines));
	}

	public static void main(String[] a) throws Exception {
		assets = Path.of(a[0]);
		JsonArray out = new JsonArray();
		for (RenderPipeline p : RenderPipelines.getStaticPipelines()) {
			JsonObject o = new JsonObject();
			o.addProperty("name", p.getLocation().toString());
			o.addProperty("v", shader(p.getVertexShader().getPath(), ".vsh", p.getShaderDefines()));
			o.addProperty("f", shader(p.getFragmentShader().getPath(), ".fsh", p.getShaderDefines()));
			JsonArray in = new JsonArray();
			for (VertexFormatElement e : p.getVertexFormat().getElements()) {
				JsonObject x = new JsonObject();
				x.addProperty("name", p.getVertexFormat().getElementName(e));
				x.addProperty("whole", e.type() != VertexFormatElement.Type.FLOAT && e.usage() != VertexFormatElement.Usage.NORMAL && e.usage() != VertexFormatElement.Usage.COLOR);
				in.add(x);
			}
			o.add("in", in);
			JsonArray want = new JsonArray();
			p.getUniforms().forEach(u -> want.add(u.name()));
			p.getSamplers().forEach(want::add);
			o.add("want", want);
			out.add(o);
		}
		int n = out.size();
		try (var files = Files.list(assets.resolve("post_effect"))) {
			for (Path f : (Iterable<Path>)files.sorted()::iterator) {
				for (JsonElement e : JsonParser.parseString(Files.readString(f)).getAsJsonObject().getAsJsonArray("passes")) {
					JsonObject pass = e.getAsJsonObject(), o = new JsonObject();
					String v = pass.get("vertex_shader").getAsString(), s = pass.get("fragment_shader").getAsString();
					o.addProperty("name", f.getFileName() + " " + s);
					o.addProperty("v", shader(v.substring(v.indexOf(':') + 1), ".vsh", ShaderDefines.EMPTY));
					o.addProperty("f", shader(s.substring(s.indexOf(':') + 1), ".fsh", ShaderDefines.EMPTY));
					o.add("in", new JsonArray());
					o.add("want", new JsonArray());
					out.add(o);
				}
			}
		}
		Files.writeString(Path.of(a[1]), "window.P=" + out);
		System.out.println(n + " pipelines and " + (out.size() - n) + " steps of effects");
	}
}
