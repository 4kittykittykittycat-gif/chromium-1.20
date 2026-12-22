package net.minecraft.server.packs;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.resources.IoSupplier;

/** The game's own pack, or one of the packs inside it, read from the page's asset map. */
public class AssetMapPack extends VanillaPackResources {

	private final Map<String, byte[]> files;
	private final String root;
	private final String id;
	private final Set<String> namespaces;
	/** File names by "assets/minecraft/textures": listing would otherwise scan every file each time. */
	private static final Map<String, List<String>> INDEX = new HashMap<>();
	private static Map<String, byte[]> indexed;

	public AssetMapPack(BuiltInMetadata metadata, Set<String> namespaces, Map<String, byte[]> files, String root, String id) {
		super(metadata, namespaces, List.of(), Map.of(PackType.CLIENT_RESOURCES, List.of(), PackType.SERVER_DATA, List.of()));
		this.files = files;
		this.root = root;
		this.id = id;
		this.namespaces = namespaces;
	}

	/** Names of the packs below a folder, such as "data/minecraft/datapacks/". */
	public static Set<String> packsBelow(Map<String, byte[]> files, String folder) {
		Set<String> out = new TreeSet<>();
		for (String k : files.keySet()) {
			if (k.startsWith(folder) && k.endsWith("/pack.mcmeta")) {
				out.add(k.substring(folder.length(), k.length() - 12));
			}
		}
		return out;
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
				INDEX.computeIfAbsent(group(k), x -> new java.util.ArrayList<>()).add(k);
			}
			indexed = files;
		}
		return INDEX.getOrDefault(name, List.of());
	}

	private IoSupplier<InputStream> open(String key) {
		byte[] data = this.files.get(this.root + key);
		return data == null ? null : () -> new ByteArrayInputStream(data);
	}

	@Override
	public IoSupplier<InputStream> getRootResource(String... path) {
		return this.open(String.join("/", path));
	}

	@Override
	public IoSupplier<InputStream> getResource(PackType type, ResourceLocation id) {
		return this.open(type.getDirectory() + "/" + id.getNamespace() + "/" + id.getPath());
	}

	@Override
	public void listResources(PackType type, String namespace, String directory, PackResources.ResourceOutput output) {
		String base = this.root + type.getDirectory() + "/" + namespace + "/";
		String prefix = base + directory + "/";
		for (String key : group(this.files, group(prefix))) {
			if (key.startsWith(prefix)) {
				ResourceLocation id = ResourceLocation.tryBuild(namespace, key.substring(base.length()));
				if (id != null) {
					byte[] data = this.files.get(key);
					output.accept(id, () -> new ByteArrayInputStream(data));
				}
			}
		}
	}

	@Override
	public void listRawPaths(PackType type, ResourceLocation id, Consumer<Path> output) {
	}

	@Override
	public Set<String> getNamespaces(PackType type) {
		return this.namespaces;
	}

	/** Packs inside the game have a real pack.mcmeta. The game's own metadata is built in. */
	@Override
	public <T> T getMetadataSection(MetadataSectionSerializer<T> serializer) {
		if (!this.root.isEmpty()) {
			IoSupplier<InputStream> meta = this.getRootResource("pack.mcmeta");
			if (meta != null) {
				try (InputStream in = meta.get()) {
					return AbstractPackResources.getMetadataFromStream(serializer, in);
				} catch (Exception e) {
					return null;
				}
			}
		}
		return super.getMetadataSection(serializer);
	}

	@Override
	public String packId() {
		return this.id;
	}
}
