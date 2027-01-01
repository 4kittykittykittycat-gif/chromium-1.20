package net.minecraft.client.gui.components;

import java.util.List;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

/**
 * What our browser tests can see: the open screen, where its buttons are, and the player's state, as JSON. It only
 * reads, and only runs while the page asks for it (window.__eoTest). Clicks and keys in tests are real browser input.
 */
public final class TestView {

	private TestView() {
	}

	private static void text(StringBuilder b, String s) {
		b.append('"');
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == '"' || c == '\\') {
				b.append('\\').append(c);
			} else if (c < ' ') {
				b.append(' ');
			} else {
				b.append(c);
			}
		}
		b.append('"');
	}

	private static String name(Object o) {
		String s = o.getClass().getName();
		return s.substring(s.lastIndexOf('.') + 1);
	}

	private static void widget(StringBuilder b, Object o, String label, double x, double y, double w, double h, boolean active) {
		if (b.charAt(b.length() - 1) == '}') {
			b.append(',');
		}
		b.append("{\"type\":");
		text(b, name(o));
		b.append(",\"text\":");
		text(b, label);
		b.append(",\"x\":").append((int) x).append(",\"y\":").append((int) y).append(",\"w\":").append((int) w).append(",\"h\":").append((int) h);
		b.append(",\"active\":").append(active).append('}');
	}

	private static void children(StringBuilder b, List<? extends GuiEventListener> list, int depth) {
		for (GuiEventListener g : list) {
			if (g instanceof AbstractSelectionList<?> l) {
				widget(b, l, "", l.getX(), l.getY(), l.getWidth(), l.getHeight(), true);
				for (int i = 0; i < l.children().size(); i++) {
					int top = l.getRowTop(i);
					if (top + l.itemHeight < l.getY() || top > l.getBottom()) {
						continue;
					}
					Object e = l.children().get(i);
					String label = e instanceof ObjectSelectionList.Entry<?> o ? o.getNarration().getString() : "";
					widget(b, e, label, l.getRowLeft(), top, l.getRowWidth(), l.itemHeight, true);
					if (e instanceof ContainerEventHandler c) {
						children(b, c.children(), depth + 1);
					}
				}
			} else if (g instanceof AbstractWidget w) {
				if (w.visible) {
					widget(b, w, w instanceof EditBox e ? e.getValue() : w.getMessage().getString(), w.getX(), w.getY(), w.getWidth(), w.getHeight(), w.active);
				}
				if (w instanceof ContainerEventHandler c && depth < 5) {
					children(b, c.children(), depth + 1);
				}
			} else if (g instanceof ContainerEventHandler c && depth < 5) {
				children(b, c.children(), depth + 1);
			}
		}
	}

	private static String item(ItemStack s) {
		return s.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(s.getItem()).getPath() + " " + s.getCount();
	}

	public static String json() {
		Minecraft mc = Minecraft.getInstance();
		StringBuilder b = new StringBuilder(2048);
		Screen s = mc.screen;
		b.append("{\"scale\":").append(mc.getWindow().getGuiScale()).append(",\"fps\":").append(mc.getFps());
		b.append(",\"overlay\":").append(mc.getOverlay() != null).append(",\"grabbed\":").append(mc.mouseHandler.isMouseGrabbed());
		b.append(",\"name\":");
		text(b, mc.getUser().getName());
		b.append(",\"paused\":").append(mc.isPaused()).append(",\"screen\":");
		text(b, s == null ? "" : name(s));
		b.append(",\"title\":");
		text(b, s == null ? "" : s.getTitle().getString());
		if (s instanceof net.minecraft.client.gui.screens.TitleScreen) {
			b.append(",\"me\":").append(eaglercraftonline.MenuPlayer.view());
		}
		b.append(",\"emotes\":").append(eaglercraftonline.emotes.Emotes.json());
		b.append(",\"widgets\":[");
		if (s != null) {
			children(b, s.children(), 0);
		}
		b.append(']');
		if (s instanceof AbstractContainerScreen<?> c) {
			b.append(",\"left\":").append(c.leftPos).append(",\"top\":").append(c.topPos);
			b.append(",\"carried\":");
			text(b, item(c.getMenu().getCarried()));
		}
		b.append(",\"slots\":[");
		if (s instanceof AbstractContainerScreen<?> c) {
			boolean first = true;
			for (Slot slot : c.getMenu().slots) {
				b.append(first ? "" : ",").append("{\"x\":").append(slot.x).append(",\"y\":").append(slot.y).append(",\"item\":");
				text(b, item(slot.getItem()));
				b.append('}');
				first = false;
			}
		}
		b.append(']');
		b.append(",\"saves\":").append(net.lax1dude.eaglercraft.v1_8.minecraft.WorldClient.saves());
		b.append(",\"down\":[");
		String next = "";
		for (net.minecraft.client.KeyMapping k : mc.options.keyMappings) {
			if (k.isDown()) {
				b.append(next);
				next = ",";
				text(b, k.getName());
			}
		}
		b.append(']');
		if (mc.player != null && mc.level != null) {
			b.append(",\"world\":{\"dim\":");
			text(b, mc.level.dimension().location().getPath());
			b.append(",\"x\":").append(mc.player.getX()).append(",\"y\":").append(mc.player.getY()).append(",\"z\":").append(mc.player.getZ());
			b.append(",\"yaw\":").append(mc.player.getYRot()).append(",\"pitch\":").append(mc.player.getXRot());
			b.append(",\"health\":").append(mc.player.getHealth()).append(",\"food\":").append(mc.player.getFoodData().getFoodLevel());
			b.append(",\"onGround\":").append(mc.player.onGround()).append(",\"time\":").append(mc.level.getDayTime());
			b.append(",\"chunks\":").append(mc.level.getChunkSource().getLoadedChunksCount());
			b.append(",\"entities\":").append(mc.level.getEntityCount()).append(",\"slot\":").append(mc.player.getInventory().selected);
			b.append(",\"mode\":");
			text(b, mc.gameMode == null ? "" : mc.gameMode.getPlayerMode().getName());
			b.append(",\"hit\":");
			if (mc.hitResult instanceof BlockHitResult h) {
				text(b, BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(h.getBlockPos()).getBlock()).getPath() + " " + h.getBlockPos().toShortString());
			} else if (mc.hitResult instanceof EntityHitResult h) {
				text(b, BuiltInRegistries.ENTITY_TYPE.getKey(h.getEntity().getType()).getPath());
			} else {
				text(b, "");
			}
			b.append(",\"state\":");
			text(b, mc.hitResult instanceof BlockHitResult h ? mc.level.getBlockState(h.getBlockPos()).toString() : "");
			b.append(",\"riding\":");
			text(b, mc.player.getVehicle() == null ? "" : BuiltInRegistries.ENTITY_TYPE.getKey(mc.player.getVehicle().getType()).getPath());
			net.minecraft.world.entity.Entity v = mc.player.getVehicle();
			if (v != null) {
				b.append(",\"vehicle\":");
				text(b, v.position() + " moves " + v.getDeltaMovement() + " yaw " + v.getYRot() + " mine " + v.isControlledByLocalInstance() + " ground " + v.onGround() + " wall " + v.horizontalCollision
					+ " water " + v.isInWater() + " keys " + mc.player.input.up + mc.player.input.getMoveVector().y + " riders " + v.getPassengers().size() + " removed " + v.isRemoved()
					+ " known " + (mc.level.getEntity(v.getId()) == v) + (v instanceof net.minecraft.world.entity.vehicle.Boat boat ? " paddle " + boat.getPaddleState(0) : ""));
			}
			b.append(",\"sprinting\":").append(mc.player.isSprinting());
			b.append(",\"sleeping\":").append(mc.player.isSleeping()).append(",\"alive\":").append(mc.player.isAlive());
			b.append(",\"sections\":").append(mc.levelRenderer.countRenderedSections()).append(",\"drawn\":").append(mc.levelRenderer.hasRenderedAllSections());
			b.append(",\"tab\":[");
			String comma = "";
			for (net.minecraft.client.multiplayer.PlayerInfo p : mc.player.connection.getListedOnlinePlayers()) {
				b.append(comma);
				comma = ",";
				text(b, mc.gui.getTabList().getNameForDisplay(p).getString());
			}
			b.append("]");
			b.append(",\"items\":[");
			for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
				b.append(i == 0 ? "" : ",");
				text(b, item(mc.player.getInventory().getItem(i)));
			}
			b.append("]}");
		}
		b.append(",\"chat\":[");
		List<GuiMessage> chat = mc.gui.getChat().allMessages;
		for (int i = 0; i < Math.min(12, chat.size()); i++) {
			b.append(i == 0 ? "" : ",");
			text(b, chat.get(i).content().getString());
		}
		return b.append("]}").toString();
	}
}
