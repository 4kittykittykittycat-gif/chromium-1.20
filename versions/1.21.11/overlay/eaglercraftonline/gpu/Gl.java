package eaglercraftonline.gpu;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;

/** Mojang's words for things, in WebGL's numbers. The renderer in this folder comes from our 26.2. */
final class Gl {
	static final int TEXTURE_2D = 3553, TEXTURE_CUBE_MAP = 34067, TEXTURE0 = 33984;
	static final int FRAMEBUFFER = 36160, READ_FRAMEBUFFER = 36008, DRAW_FRAMEBUFFER = 36009, COLOR_ATTACHMENT0 = 36064, DEPTH_ATTACHMENT = 36096;
	static final int ARRAY_BUFFER = 34962, ELEMENT_ARRAY_BUFFER = 34963, UNIFORM_BUFFER = 35345, COPY_READ_BUFFER = 36662, COPY_WRITE_BUFFER = 36663;
	static final int PIXEL_PACK_BUFFER = 35051, PIXEL_UNPACK_BUFFER = 35052;
	static final int UNPACK_ROW_LENGTH = 3314, UNPACK_SKIP_ROWS = 3315, UNPACK_SKIP_PIXELS = 3316, UNPACK_ALIGNMENT = 3317, PACK_ROW_LENGTH = 3330, PACK_ALIGNMENT = 3333;
	static final int COLOR_BIT = 16384, DEPTH_BIT = 256;
	static final int NEAREST = 9728, LINEAR = 9729, NEAREST_MIPMAP_LINEAR = 9986, LINEAR_MIPMAP_LINEAR = 9987, CLAMP_TO_EDGE = 33071;
	static final int TEXTURE_MAG_FILTER = 10240, TEXTURE_MIN_FILTER = 10241, TEXTURE_WRAP_S = 10242, TEXTURE_WRAP_T = 10243;
	static final int TEXTURE_BASE_LEVEL = 33084, TEXTURE_MAX_LEVEL = 33085, TEXTURE_MAX_LOD = 33083, TEXTURE_COMPARE_MODE = 34892, TEXTURE_MAX_ANISOTROPY = 34046;
	static final int DEPTH_TEST = 2929, CULL_FACE = 2884, BLEND = 3042, SCISSOR_TEST = 3089, POLYGON_OFFSET_FILL = 32823;
	static final int UNSIGNED_BYTE = 5121, OUT_OF_MEMORY = 1285;
	static final int[] CUBE_FACES = {34069, 34070, 34071, 34072, 34073, 34074};

	private Gl() {
	}

	static int of(DepthTestFunction f) {
		return switch (f) {
			case NO_DEPTH_TEST -> 519;
			case EQUAL_DEPTH_TEST -> 514;
			case LESS_DEPTH_TEST -> 513;
			case GREATER_DEPTH_TEST -> 516;
			default -> 515;
		};
	}

	static int of(SourceFactor f) {
		return factor(f.name());
	}

	static int of(DestFactor f) {
		return factor(f.name());
	}

	private static int factor(String name) {
		return switch (name) {
			case "ZERO" -> 0;
			case "ONE" -> 1;
			case "SRC_COLOR" -> 768;
			case "ONE_MINUS_SRC_COLOR" -> 769;
			case "SRC_ALPHA" -> 770;
			case "ONE_MINUS_SRC_ALPHA" -> 771;
			case "DST_ALPHA" -> 772;
			case "ONE_MINUS_DST_ALPHA" -> 773;
			case "DST_COLOR" -> 774;
			case "ONE_MINUS_DST_COLOR" -> 775;
			case "SRC_ALPHA_SATURATE" -> 776;
			case "CONSTANT_COLOR" -> 32769;
			case "ONE_MINUS_CONSTANT_COLOR" -> 32770;
			case "CONSTANT_ALPHA" -> 32771;
			case "ONE_MINUS_CONSTANT_ALPHA" -> 32772;
			default -> throw new IllegalArgumentException(name);
		};
	}

	static int of(VertexFormat.Mode m) {
		return switch (m) {
			case DEBUG_LINES -> 1;
			case DEBUG_LINE_STRIP -> 3;
			case POINTS -> 0;
			case TRIANGLE_STRIP -> 5;
			case TRIANGLE_FAN -> 6;
			default -> 4;
		};
	}

	static int of(VertexFormat.IndexType t) {
		return t == VertexFormat.IndexType.SHORT ? 5123 : 5125;
	}

	static int of(AddressMode m) {
		return m == AddressMode.REPEAT ? 10497 : CLAMP_TO_EDGE;
	}

	static int of(VertexFormatElement.Type t) {
		return switch (t) {
			case FLOAT -> 5126;
			case UBYTE -> 5121;
			case BYTE -> 5120;
			case USHORT -> 5123;
			case SHORT -> 5122;
			case UINT -> 5125;
			case INT -> 5124;
		};
	}

	/** What the pixels are, for data that comes from Java. */
	static int of(NativeImage.Format f) {
		return switch (f) {
			case RGBA -> 6408;
			case RGB -> 6407;
			case LUMINANCE_ALPHA -> 33319;
			case LUMINANCE -> 6403;
		};
	}

	static int inside(TextureFormat f) {
		return switch (f) {
			case RGBA8 -> 32856;
			case RED8 -> 33321;
			case RED8I -> 33329;
			case DEPTH32 -> 36012;
		};
	}

	static int outside(TextureFormat f) {
		return switch (f) {
			case RGBA8 -> 6408;
			case RED8 -> 6403;
			case RED8I -> 36244;
			case DEPTH32 -> 6402;
		};
	}

	static int type(TextureFormat f) {
		return switch (f) {
			case RED8I -> 5120;
			case DEPTH32 -> 5126;
			default -> UNSIGNED_BYTE;
		};
	}

	static int usage(@GpuBuffer.Usage int usage) {
		boolean client = (usage & GpuBuffer.USAGE_HINT_CLIENT_STORAGE) != 0;
		if ((usage & GpuBuffer.USAGE_MAP_WRITE) != 0) {
			return client ? 35040 : 35044;
		}
		return (usage & GpuBuffer.USAGE_MAP_READ) != 0 ? client ? 35041 : 35045 : 35044;
	}

	/** WebGL never lets a buffer be both for corners and for anything else, so its first place decides. */
	static int target(@GpuBuffer.Usage int usage) {
		if ((usage & GpuBuffer.USAGE_INDEX) != 0) {
			return ELEMENT_ARRAY_BUFFER;
		}
		return (usage & GpuBuffer.USAGE_VERTEX) != 0 ? ARRAY_BUFFER : (usage & GpuBuffer.USAGE_UNIFORM) != 0 ? UNIFORM_BUFFER : COPY_WRITE_BUFFER;
	}
}
