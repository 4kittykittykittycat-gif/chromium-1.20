#!/usr/bin/env python3
"""1.18.1: all edits of 1.18.2 (edits_1182.py), except where the game is different. Those are here.

Usage: python3 -I scripts/edits_1181.py <working copy>/java
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from layers import *

MC = "net/minecraft/client/Minecraft"
GENERATOR = "net/minecraft/world/level/chunk/ChunkGenerator"
begin()

other(MC, "				v9.updateGlobals();\n", lambda o, n: (
    "				v9.serverResources().updateGlobals();\n",
    n.replace("v9.updateGlobals();", "v9.serverResources().updateGlobals();").replace("					v8.close();\n", "").replace("v5.close()", "v6.close()").replace("v5.getLevelId()", "v6.getLevelId()")))
other(MC, "			this.clearLevel();\n			this.progressListener.set(null);\n", lambda o, n: (o, n.replace("v5.getLevelPath", "v6.getLevelPath")))
other("net/minecraft/client/gui/screens/worldselection/WorldSelectionList", "			this.minecraft.setScreen(CreateWorldScreen.createFresh(null));", swap(("CreateWorldScreen.createFresh(", "CreateWorldScreen.create(")))
other("net/minecraft/server/level/ChunkMap", "v2.<Either>thenApplyAsync(", None)
other("net/minecraft/client/multiplayer/ClientPacketListener", "TagNetworkSerialization.deserializeTagsFromNetwork(", None)
other("net/minecraft/server/level/ChunkMap", "			this.visibleChunkMap.values().forEach(this::saveChunkIfNeeded);", swap(("			this.chunkSaveCooldowns.clear();\n", "")))
gone("net/minecraft/world/level/levelgen/structure/placement/ConcentricRingsStructurePlacement")
other(GENERATOR, "		List<ChunkPos> v2 = this.getRingPositionsFor(v1);", None)
other(GENERATOR, "flatMap(v0x -> ((ConfiguredStructureFeature)", None)
skip('f = R / "net/minecraft/world/level/chunk/ChunkGenerator.java"')

other("net/minecraft/client/gui/screens/TitleScreen", "		if (!this.minecraft.is64Bit()) {\n", lambda o, n: ("		this.minecraft.setConnectedToRealms(false);\n", (n[:n.index("		if (!this")] + "		this.minecraft.setConnectedToRealms(false);\n").replace("v3 + 104", "v1 + 104")))
other("net/minecraft/client/renderer/chunk/ChunkRenderDispatcher", "		public boolean resortTransparency(", swap(("			this.initialCompilationCancelCount.set(0);\n", "")))
other("net/minecraft/client/renderer/LevelRenderer", "				VertexConsumer v55 = v21.getBuffer(", swap(("v55 = v21.", "v54 = v21.")))
base("1.18.2")
ours("eaglercraftonline/Terrain", ("level.getBiome(at).value()", "level.getBiome(at)"))
ours("eaglercraftonline/AirParticles", (".value().getAmbientParticle()", ".getAmbientParticle()"))
ours("eaglercraftonline/mods/hud/Coordinates", ("mc.level.getBiome(at).unwrapKey()", "mc.level.registryAccess().registryOrThrow(net.minecraft.core.Registry.BIOME_REGISTRY).getResourceKey(mc.level.getBiome(at))"))

# --- strongholds: the same as in 1.19.2, see there. Only what they are made from has other names.
src = (ROOT / "scripts/edits_1192.py").read_text()
made = src[src.index("	/** The strongholds of a world, made ring by ring. */"):src.index("	/** Is there one exactly in this chunk? */")]
for a, b in (("		private final RandomState state;\n", ""), ("		private final HolderSet<Biome> biomes;", "		private final List<Biome> biomes = Lists.newArrayList();"), ("RandomSource random = RandomSource.create();", "Random random = new Random();"),
             ("EoRings(ChunkGenerator v0, RandomState v1, ConcentricRingsStructurePlacement v2) {", "EoRings(ChunkGenerator v0, StrongholdConfiguration v2) {"), ("			this.state = v1;\n", ""),
             ("			this.biomes = v2.preferredBiomes();\n", "			for (Biome v3 : v0.biomeSource.possibleBiomes()) {\n				if (validStrongholdBiome(v3)) {\n					this.biomes.add(v3);\n				}\n			}\n\n"),
             ("setSeed(v0 instanceof FlatLevelSource ? 0L : v1.legacyLevelSeed())", "setSeed(v0.strongholdSeed)"), ("this.state.sampler()", "this.generator.climateSampler()"),
             ("Pair<BlockPos, Holder<Biome>> v17", "BlockPos v17"), ("v17.getFirst().getX()", "v17.getX()"), ("v17.getFirst().getZ()", "v17.getZ()"), ("done = new ArrayList<>();", "done = Lists.newArrayList();")):
    if made.count(a) != 1:
        sys.exit("strongholds: " + a)
    made = made.replace(a, b)
f = R / (GENERATOR + ".java")
s = f.read_text()
a, b = s.index("	private void generateStrongholds() {"), s.index("	private static boolean validStrongholdBiome(")
s = s[:a] + made + """	private ChunkGenerator.EoRings eoRings;

	/** Null: this world has none. */
	private synchronized ChunkGenerator.EoRings eoRings() {
		if (this.eoRings == null) {
			StrongholdConfiguration v0 = this.settings.stronghold();
			if (v0 == null || v0.count() == 0) {
				return null;
			}

			this.eoRings = new ChunkGenerator.EoRings(this, v0);
		}

		return this.eoRings;
	}

	private List<ChunkPos> eoNearest(BlockPos from) {
		ChunkGenerator.EoRings v0 = this.eoRings();
		return v0 == null ? List.of() : v0.near(from.getX() / 16.0, from.getZ() / 16.0);
	}

""" + s[b:]
for a, b in (("	private final List<ChunkPos> strongholdPositions = Lists.newArrayList();\n", ""),
             ("			this.generateStrongholds();\n			BlockPos v5 = null;\n", "			BlockPos v5 = null;\n"), ("for (ChunkPos v8 : this.strongholdPositions) {", "for (ChunkPos v8 : this.eoNearest(v2)) {"),
             ("		this.generateStrongholds();\n		return this.strongholdPositions.contains(v0);", "		ChunkGenerator.EoRings v1 = this.eoRings();\n		return v1 != null && v1.isOne(v0.x, v0.z);")):
    if s.count(a) != 1:
        sys.exit("ChunkGenerator: " + a)
    s = s.replace(a, b)
f.write_text(s)

edit("net/minecraft/server/MinecraftServer", ("CompletableFuture<Void> v1 = CompletableFuture.<ImmutableList>supplyAsync(", "CompletableFuture<Void> v1 = CompletableFuture.<ImmutableList<net.minecraft.server.packs.PackResources>>supplyAsync("))  # decompiler: generics
edit("net/minecraft/server/level/ChunkHolder",
     ("	public CompletableFuture<Either<LevelChunk, ChunkHolder.ChunkLoadingFailure>> getFullChunkFuture() {\n", """	/** 1.18.2 has this. */
	@Nullable
	public LevelChunk getFullChunk() {
		Either<LevelChunk, ChunkHolder.ChunkLoadingFailure> v0 = this.getFullChunkFuture().getNow(null);
		return v0 == null ? null : v0.left().orElse(null);
	}

	public CompletableFuture<Either<LevelChunk, ChunkHolder.ChunkLoadingFailure>> getFullChunkFuture() {
"""))

# --- the world's server: its files and its settings are loaded one after the other here
f = OURS / "net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost.java"
s = f.read_text()
a, b = s.index("		WorldStem stem = onThisThread("), s.index("		YggdrasilAuthenticationService auth = ")
s = s[:a] + """		net.minecraft.core.RegistryAccess.RegistryHolder registries = net.minecraft.core.RegistryAccess.builtin();
		net.minecraft.world.level.DataPackConfig wanted = access.getDataPacks();
		if (wanted == null) {
			throw new IllegalStateException("Failed to load data pack config");
		}

		net.minecraft.world.level.DataPackConfig used = MinecraftServer.configurePackRepository(packs, wanted, safeMode);
		net.minecraft.server.ServerResources resources = onThisThread(here -> net.minecraft.server.ServerResources.loadResources(packs.openAllSelected(), registries, Commands.CommandSelection.INTEGRATED, 2, Util.backgroundExecutor(), here)).get();
		net.minecraft.world.level.storage.WorldData data = access.getDataTag(net.minecraft.resources.RegistryReadOps.createAndLoad(net.minecraft.nbt.NbtOps.INSTANCE, resources.getResourceManager(), registries), used);
		if (data == null) {
			throw new IllegalStateException("Failed to load world");
		}

		resources.updateGlobals();
""" + s[b:]
for a, b in (("new IntegratedServer(thread, null, access, packs, stem, sessions", "new IntegratedServer(thread, null, registries, access, packs, resources, data, sessions"), ("import net.minecraft.server.WorldStem;\n", "")):
    if s.count(a) != 1:
        sys.exit("WorldHost: " + a)
    s = s.replace(a, b)
f.write_text(s)

# --- log4j: the real one isn't in the build (see overlay/org/apache/logging/log4j)
edit("net/minecraft/Util",
     ('\tstatic {\n\t\tSystem.setProperty("log4j2.formatMsgNoLookups", "true");\n\t\tLoggerContext v0 = LoggerContext.getContext(false);\n\t\tPropertyChangeListener v1 = v1x -> {\n\t\t\tConfiguration v2 = v0.getConfiguration();\n\t\t\tif (v2 != null) {\n\t\t\t\tStrSubstitutor v3 = v2.getStrSubstitutor();\n\t\t\t\tif (v3 != null) {\n\t\t\t\t\tv3.setVariableResolver(null);\n\t\t\t\t}\n\t\t\t}\n\t\t};\n\t\tv1.propertyChange(null);\n\t\tv0.addPropertyChangeListener(v1);\n\t}\n', ""))

# --- B-912: finishing new land can itself wait for land. 1.18 and 1.18.1 do that inside the queue that would bring it: the world stops
# forever. 1.18.2 does it after the queue, taken from there.
edit("net/minecraft/server/level/ChunkMap",
     ("""v2.thenApplyAsync(v0x -> v0x.flatMap(v0xx -> {
			LevelChunk v1x = (LevelChunk)v0xx.get(v0xx.size() / 2);
			v1x.postProcessGeneration();
			this.level.startTickingChunk(v1x);
			return Either.left(v1x);
		}), v1x -> this.mainThreadMailbox.tell(ChunkTaskPriorityQueueSorter.message(v0, v1x)));
""", """v2.<Either<LevelChunk, ChunkHolder.ChunkLoadingFailure>>thenApplyAsync(
				v0x -> v0x.mapLeft(v0xx -> (LevelChunk)v0xx.get(v0xx.size() / 2)), v1x -> this.mainThreadMailbox.tell(ChunkTaskPriorityQueueSorter.message(v0, v1x))
			)
			.thenApplyAsync(v0x -> v0x.ifLeft(v0xx -> {
				v0xx.postProcessGeneration();
				this.level.startTickingChunk(v0xx);
			}), this.mainThreadExecutor);
"""))

# a wait that doesn't end says so in the log
edit("net/minecraft/server/level/ServerChunkCache",
     ("			this.mainThreadProcessor.managedBlock(v8::isDone);\n			long eoWaited", """			long[] eoSaid = {eoFrom + 60000L};
			this.mainThreadProcessor.managedBlock(() -> {
				if (!v8.isDone() && System.currentTimeMillis() > eoSaid[0]) {
					eoSaid[0] = Long.MAX_VALUE;
					org.slf4j.LoggerFactory.getLogger("World").error("Still waiting for chunk {} {} ({}) in {} after 60 s", v0, v1, v2, this.level.dimension().location(), new Throwable("needed by"));
				}

				return v8.isDone();
			});
			long eoWaited"""))

# --- our own files, where they say which version this is
for name in ("eaglercraftonline/ImportWorldScreen", "eaglercraftonline/ImportPackScreen"):
    ours(name, ("1.18.2", "1.18.1"))
ours("net/lax1dude/eaglercraft/v1_8/minecraft/WorldHost", ('"made_in_1.18.2"', '"made_in_1.18.1"'))

finish()
