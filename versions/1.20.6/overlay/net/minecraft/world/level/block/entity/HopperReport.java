package net.minecraft.world.level.block.entity;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

/** B-612: says what was missing when a hopper crashes the world. The crash itself goes on as it was. */
final class HopperReport {
	private HopperReport() {
	}

	static NullPointerException tell(NullPointerException crash, Level level, HopperBlockEntity hopper) {
		StringBuilder text = new StringBuilder("B-612 hopper:");
		BlockPos above = BlockPos.containing(hopper.getLevelX(), hopper.getLevelY() + 1.0, hopper.getLevelZ());
		step(text, "above", () -> level.getBlockState(above));
		step(text, "container", () -> HopperBlockEntity.getContainerAt(level, above));
		step(text, "constant", () -> Hopper.SUCK_AABB);
		step(text, "box", () -> hopper.getSuckAabb());
		step(text, "shape", () -> Block.box(0.0, 11.0, 0.0, 16.0, 32.0, 16.0));
		step(text, "boxes", () -> {
			List<AABB> boxes = Block.box(0.0, 11.0, 0.0, 16.0, 32.0, 16.0).toAabbs();
			return boxes.size() + " " + boxes.get(0);
		});
		step(text, "items", () -> {
			AABB box = new AABB(above).inflate(0.5);
			StringBuilder all = new StringBuilder();
			for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box)) {
				all.append(item.getItem()).append(' ');
			}
			return all;
		});
		step(text, "same call again", () -> HopperBlockEntity.getItemsAtAndAbove(level, hopper).size());
		System.err.println(text);
		return crash;
	}

	private static void step(StringBuilder text, String name, java.util.function.Supplier<Object> value) {
		text.append(" | ").append(name).append(": ");
		try {
			text.append(value.get());
		} catch (RuntimeException e) {
			text.append(e.getClass().getName());
		}
	}
}
