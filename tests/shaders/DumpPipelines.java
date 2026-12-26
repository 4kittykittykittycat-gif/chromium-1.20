import java.nio.file.*; import java.util.*; import java.util.regex.*;
import net.lax1dude.eaglercraft.v1_8.gpu.WebShaders;
/** For versions with the new renderer: every pipeline of the game with its own defines, translated, for pipelines.py.
 *  Usage (after scripts/dev/regen.sh <id>): java DumpPipelines <game>/resources/assets/minecraft/shaders <out.js>, with <port>/check/out, the libraries and client-named.jar on the class path. */
public class DumpPipelines {
  static Path R;
  static String q(String s){return "\""+s.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n").replace("\r","").replace("\t","\\t")+"\"";}
  static Set<String> seen; static String imps(String s) throws Exception { seen=new HashSet<>(); return imp(s); }
  static String imp(String s) throws Exception { Matcher m=Pattern.compile("#moj_import\\s*<([^>]*)>").matcher(s); StringBuilder o=new StringBuilder(); int p=0; while(m.find()){o.append(s,p,m.start()); String f=m.group(1); f=f.substring(f.indexOf(':')+1); if(seen.add(f)) o.append(imp(Files.readString(R.resolve("include").resolve(f)).replaceAll("(?m)^#version.*$",""))); p=m.end();} return o.append(s.substring(p)).toString(); }
  public static void main(String[] a) throws Exception {
    R=Path.of(a[0]);
    StringBuilder sb=new StringBuilder("window.P=[");
    for (var p : net.minecraft.client.renderer.RenderPipelines.getStaticPipelines()) {
      String v=com.mojang.blaze3d.preprocessor.GlslPreprocessor.injectDefines(imps(Files.readString(R.resolve(p.getVertexShader().getPath()+".vsh"))),p.getShaderDefines());
      String f=com.mojang.blaze3d.preprocessor.GlslPreprocessor.injectDefines(imps(Files.readString(R.resolve(p.getFragmentShader().getPath()+".fsh"))),p.getShaderDefines());
      sb.append("{n:").append(q(p.getLocation().toString())).append(",v:").append(q(WebShaders.translate(v,false))).append(",f:").append(q(WebShaders.translate(f,true))).append(",a:[");
      var fmt=p.getVertexFormat(); for(int i=0;i<fmt.getElements().size();i++){var e=fmt.getElements().get(i); boolean fl=e.type()==com.mojang.blaze3d.vertex.VertexFormatElement.Type.FLOAT||e.usage()==com.mojang.blaze3d.vertex.VertexFormatElement.Usage.COLOR||e.usage()==com.mojang.blaze3d.vertex.VertexFormatElement.Usage.NORMAL; sb.append("[").append(q(fmt.getElementAttributeNames().get(i))).append(",").append(fl).append("],");}
      sb.append("],s:["); for(String s:p.getSamplers()) sb.append(q(s)).append(","); sb.append("],u:["); for(var u:p.getUniforms()) sb.append("[").append(q(u.name())).append(",").append(q(u.type().name())).append("],"); sb.append("]},\n");
    }
    sb.append("];window.Q=[");
    for (Path d : (Iterable<Path>)Files.walk(R.resolve("post"))::iterator) if(d.toString().endsWith("sh")) sb.append("[").append(q(d.getFileName().toString())).append(",").append(q(WebShaders.translate(imps(Files.readString(d)),d.toString().endsWith("fsh")))).append("],\n");
    Files.writeString(Path.of(a[1]),sb.append("];").toString());
  }
}
