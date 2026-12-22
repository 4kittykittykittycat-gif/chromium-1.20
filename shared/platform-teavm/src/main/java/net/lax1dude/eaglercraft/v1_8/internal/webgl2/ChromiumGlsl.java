package net.lax1dude.eaglercraft.v1_8.internal.webgl2;

import com.mojang.blaze3d.shaders.ShaderType;
import java.util.HashMap;
import net.lax1dude.eaglercraft.v1_8.internal.PlatformRuntime;
import net.lax1dude.eaglercraft.v1_8.internal.webgl2.glsl.GlslFix;
import net.lax1dude.eaglercraft.v1_8.internal.webgl2.glsl.ShaderTranslator;
import org.teavm.jso.webgl.WebGLShader;

/**
 * Chromium Client: shaders for the game's renderer (vanilla and mods that draw through Blaze3D, like Distant
 * Horizons). The original simple translation is kept whenever WebGL accepts it; when it's rejected or doesn't
 * compile, the full desktop-GLSL translator (the one raw-OpenGL mods use) is tried, and the one that compiles wins.
 */
public final class ChromiumGlsl {
   private ChromiumGlsl() {
   }

   private static final int VERTEX_SHADER = 0x8B31, FRAGMENT_SHADER = 0x8B30, COMPILE_STATUS = 0x8B81;
   private static WebGL2RenderingContextExt gl;
   private static boolean noGl;

   public static String translate(String source, ShaderType type) {
      boolean fragment = type == ShaderType.FRAGMENT;
      String original = null;
      IllegalArgumentException rejected = null;
      try {
         original = WebGL2ShaderTranslator.translateOriginal(source, type);
      } catch (IllegalArgumentException e) {
         rejected = e;
      }
      if (original != null && compiles(original, fragment) != Boolean.FALSE) return original;
      String full;
      try {
         full = ShaderTranslator.translate(GlslFix.fix(source, fragment), fragment, new HashMap<String, Integer>());
         int nl = full.indexOf('\n');
         full = full.substring(0, nl + 1) + "#define EAGLER_WEBGL2 1\n#define EAGLER_SHADER_PACK_API 1\n" + full.substring(nl + 1);
      } catch (Throwable t) {
         if (original != null) return original;
         throw rejected != null ? rejected : new IllegalArgumentException("shader translation failed: " + t);
      }
      if (original == null || compiles(full, fragment) == Boolean.TRUE) {
         System.out.println("[Chromium GL] a " + (fragment ? "fragment" : "vertex") + " shader was translated with the full desktop-GLSL translator");
         return full;
      }
      return original; // neither compiles: the original error is the one to show
   }

   /** TRUE / FALSE, or null when there's no WebGL context to ask. */
   private static Boolean compiles(String src, boolean fragment) {
      if (noGl) return null;
      try {
         if (gl == null) gl = PlatformRuntime.getWebGL2Context();
         if (gl == null) {
            noGl = true;
            return null;
         }
         WebGLShader s = gl.createShader(fragment ? FRAGMENT_SHADER : VERTEX_SHADER);
         gl.shaderSource(s, src);
         gl.compileShader(s);
         boolean ok = gl.getShaderParameterb(s, COMPILE_STATUS);
         gl.deleteShader(s);
         return ok;
      } catch (Throwable t) {
         noGl = true;
         return null;
      }
   }
}
