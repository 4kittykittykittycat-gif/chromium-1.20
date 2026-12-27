package net.minecraft.server.packs;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.lax1dude.eaglercraft.v1_8.minecraft.EaglerHosted;
import net.minecraft.resources.ResourceLocation;

/** The game's own files, from the page's asset map. VanillaPackResources asks here instead of looking in the jar. */
public final class AssetMapPack {
	/** File names by "assets/minecraft/textures": listing would otherwise scan every file each time. */
	private static final Map<String, List<String>> INDEX = new HashMap<>();
	private static Map<String, byte[]> indexed;

	private AssetMapPack() {
	}

	private static String group(String key) {
		int p = -1;
		for (int i = 0; i < 3; i++) {
			int n = key.indexOf('/', p + 1);
			if (n < 0) {
				break;
			}
			p = n;
		}
		return p < 0 ? "" : key.substring(0, p);
	}

	private static synchronized List<String> group(Map<String, byte[]> files, String name) {
		if (indexed != files) {
			INDEX.clear();
			for (String k : files.keySet()) {
				INDEX.computeIfAbsent(group(k), x -> new ArrayList<>()).add(k);
			}
			indexed = files;
		}
		return INDEX.getOrDefault(name, List.of());
	}

	@Nullable
	public static InputStream open(String path) {
		byte[] data = EaglerHosted.webAssetMapSupplier.get().get(path.startsWith("/") ? path.substring(1) : path);
		return data == null ? null : new ByteArrayInputStream(data);
	}

	public static boolean has(String path) {
		return EaglerHosted.webAssetMapSupplier.get().containsKey(path.startsWith("/") ? path.substring(1) : path);
	}

	public static Collection<ResourceLocation> list(PackType type, String namespace, String directory, Predicate<ResourceLocation> filter) {
		Map<String, byte[]> files = EaglerHosted.webAssetMapSupplier.get();
		String base = type.getDirectory() + "/" + namespace + "/";
		String prefix = base + directory + "/";
		String group = group(prefix);
		List<ResourceLocation> out = new ArrayList<>();
		for (String key : group(files, group)) {
			if (key.startsWith(prefix) && !key.endsWith(".mcmeta")) {
				ResourceLocation id = ResourceLocation.tryBuild(namespace, key.substring(base.length()));
				if (id != null && filter.test(id)) {
					out.add(id);
				}
			}
		}
		return out;
	}
}
