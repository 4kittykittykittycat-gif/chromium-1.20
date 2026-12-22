import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.placement.*;
import java.util.*;
/** Our stronghold search against the original: run once with "vanilla", once with "ours" (our classes first on the class path), compare the two files. */
public class StrongholdCheck {
	public static void main(String[] a) throws Exception {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		HolderLookup.Provider p = VanillaRegistries.createLookup();
		boolean ours = a[0].equals("ours");
		var out = new StringBuilder();
		for (long seed : new long[]{1, 42, -77123456789L}) {
			var settings = p.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD).value();
			RandomState rs = RandomState.create(settings, p.lookupOrThrow(Registries.NOISE), seed);
			BiomeSource bs = MultiNoiseBiomeSource.createFromPreset(p.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD));
			var biomes = p.lookupOrThrow(Registries.BIOME);
			var liked = HolderSet.direct(biomes.getOrThrow(Biomes.PLAINS), biomes.getOrThrow(Biomes.FOREST), biomes.getOrThrow(Biomes.TAIGA), biomes.getOrThrow(Biomes.SAVANNA));
			var hold = Holder.direct((Structure) new net.minecraft.world.level.levelgen.structure.structures.StrongholdStructure(new Structure.StructureSettings(liked, Map.of(), GenerationStep.Decoration.STRONGHOLDS, TerrainAdjustment.NONE)));
			var set = new StructureSet(hold, new ConcentricRingsStructurePlacement(32, 3, 128, liked));
			var con = ChunkGeneratorStructureState.class.getDeclaredConstructor(RandomState.class, BiomeSource.class, long.class, long.class, List.class);
			con.setAccessible(true);
			var st = con.newInstance(rs, bs, seed, seed, List.of(Holder.direct(set)));
			var pl = (ConcentricRingsStructurePlacement) set.placement();
			long t = System.nanoTime();
			if (ours) { // ask in a mixed up order first, as playing does
				Random r = new Random(seed);
				for (int i = 0; i < 40; i++) pl.isStructureChunk(st, r.nextInt(400) - 200, r.nextInt(400) - 200);
			}
			List<ChunkPos> all = st.getRingPositionsFor(pl);
			out.append(seed).append(' ').append(all).append('\n');
			int hits = 0;
			for (ChunkPos c : all) for (int dx = -1; dx <= 1; dx++) if (pl.isStructureChunk(st, c.x + dx, c.z)) hits++;
			out.append("hits ").append(hits).append('\n');
			if (ours) {
				Random r = new Random(5);
				int wrong = 0;
				var near = ChunkGeneratorStructureState.class.getMethod("eoNearest", ConcentricRingsStructurePlacement.class, BlockPos.class);
				for (int i = 0; i < 3000; i++) {
					BlockPos b = new BlockPos(r.nextInt(50000) - 25000, 60, r.nextInt(50000) - 25000);
					Comparator<ChunkPos> d = Comparator.comparingDouble(c -> new BlockPos(c.x * 16 + 8, 32, c.z * 16 + 8).distSqr(b));
					if (!((List<ChunkPos>) near.invoke(st, pl, b)).stream().min(d).get().equals(all.stream().min(d).get())) wrong++;
				}
				System.err.println("nearest wrong: " + wrong + " of 3000");
			}
			System.err.println((System.nanoTime() - t) / 1000000 + " ms");
		}
		java.nio.file.Files.writeString(java.nio.file.Path.of(a[1]), out);
		System.exit(0);
	}
}
