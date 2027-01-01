package eaglercraftonline;

import java.util.List;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.TranslucencyPointOfView;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/** What the game has to know of a section that the chunk thread built: its corners are on the graphics card already (Terrain). */
public final class TerrainMesh implements SectionMesh {
	private final long sides;
	private final int layers;
	private final List<BlockEntity> blockEntities;
	private TranslucencyPointOfView from;

	public TerrainMesh(long sides, int layers, List<BlockEntity> blockEntities, Vec3 camera, long section) {
		this.sides = sides;
		this.layers = layers;
		this.blockEntities = blockEntities;
		this.sortedFrom(camera, section);
	}

	/** The see-through things were put in order for somebody who stands there. */
	public void sortedFrom(Vec3 camera, long section) {
		this.from = TranslucencyPointOfView.of(camera, section);
	}

	@Override
	public boolean isDifferentPointOfView(TranslucencyPointOfView now) {
		return !now.equals(this.from);
	}

	@Override
	public boolean hasRenderableLayers() {
		return this.layers != 0;
	}

	@Override
	public boolean hasTranslucentGeometry() {
		return !this.isEmpty(ChunkSectionLayer.TRANSLUCENT);
	}

	@Override
	public boolean isEmpty(ChunkSectionLayer layer) {
		return (this.layers >> Terrain.layer(layer) & 1) == 0;
	}

	@Override
	public List<BlockEntity> getRenderableBlockEntities() {
		return this.blockEntities;
	}

	@Override
	public boolean facesCanSeeEachother(Direction a, Direction b) {
		return (this.sides >> a.get3DDataValue() * 6 + b.get3DDataValue() & 1L) != 0L;
	}
}
