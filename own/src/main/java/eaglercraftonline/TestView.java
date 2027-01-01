package eaglercraftonline;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.lax1dude.eaglercraft.profile.EaglerProfile;
import net.lax1dude.eaglercraft.profile.GuiScreenEditCape;
import net.lax1dude.eaglercraft.profile.GuiScreenEditProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.IGuiEventListener;
import net.minecraft.client.gui.INestedGuiEventHandler;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.inventory.ContainerScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.Widget;
import net.minecraft.client.gui.widget.list.AbstractList;
import net.minecraft.client.network.play.NetworkPlayerInfo;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.inventory.container.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.EntityRayTraceResult;
import net.minecraft.util.registry.Registry;

/**
 * What our browser tests can see: the open screen, where its buttons are, and the player's state, as JSON, in the same
 * words as our other versions. It only reads, and only on a page that a test opened (window.__eoTesting). Clicks and
 * keys in tests are real browser input.
 */
public final class TestView {
	private TestView() {
	}

	private static final Map<String, String> NAMES = new HashMap<>();
	private static Boolean testing;

	static {
		String[] n = { "MainMenuScreen", "TitleScreen", "MultiplayerScreen", "JoinMultiplayerScreen", "WorldSelectionScreen", "SelectWorldScreen", "IngameMenuScreen", "PauseScreen",
				"CreativeScreen", "CreativeModeInventoryScreen", "ConnectingScreen", "ConnectScreen", "DownloadTerrainScreen", "ReceivingLevelScreen", "ServerListScreen", "DirectJoinServerScreen",
				"AddServerScreen", "EditServerScreen", "WorldLoadProgressScreen", "LevelLoadingScreen", "ShareToLanScreen", "ShareToLanScreen", "CraftingScreen", "CraftingScreen" };
		for (int i = 0; i < n.length; i += 2) NAMES.put(n[i], n[i + 1]);
	}

	/** The start and the end of a frame's work, for measuring. */
	public static void mark(boolean start) {
		if (testing != null && testing) EaglercraftOnlineNet.call("__eaglercraftOnlineFrame", start ? "1" : "");
	}

	/** Every frame. */
	public static void frame() {
		if (testing == null) testing = "1".equals(EaglercraftOnlineNet.call("__eaglercraftOnlineTesting", ""));
		if (!testing) return;
		String want = EaglercraftOnlineNet.call("__eaglercraftOnlineTest", "");
		if ("1".equals(want)) EaglercraftOnlineNet.call("__eaglercraftOnlineTest", json());
		if ("light".equals(want)) EaglercraftOnlineNet.call("__eaglercraftOnlineTest", light());
	}

	/** Every light value around the player (256 + sky * 16 + block; one alone: all the same) and a number for the blocks, per section. "still": nothing waits. */
	private static String light() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.world == null || mc.player == null) return "{}";
		StringBuilder b = new StringBuilder("{\"still\":").append(!mc.world.getChunkProvider().getLightManager().func_215570_a()).append(",\"light\":{");
		net.minecraft.util.math.BlockPos.MutableBlockPos p = new net.minecraft.util.math.BlockPos.MutableBlockPos();
		int cx = (int) Math.floor(mc.player.posX) >> 4, cz = (int) Math.floor(mc.player.posZ) >> 4;
		String comma = "";
		char[] light = new char[4096];
		for (int x = cx - 4; x <= cx + 4; ++x) for (int z = cz - 4; z <= cz + 4; ++z) for (int y = 0; y < 16; ++y) {
			int blocks = 0;
			boolean one = true;
			for (int i = 0; i < 4096; ++i) {
				p.setPos((x << 4) + (i & 15), (y << 4) + (i >> 8), (z << 4) + (i >> 4 & 15));
				light[i] = (char) (256 + mc.world.getLightFor(net.minecraft.world.LightType.SKY, p) * 16 + mc.world.getLightFor(net.minecraft.world.LightType.BLOCK, p));
				one &= light[i] == light[0];
				blocks = blocks * 31 + net.minecraft.block.Block.getStateId(mc.world.getBlockState(p));
			}
			b.append(comma).append('"').append(x).append(' ').append(y).append(' ').append(z).append("\":[").append(blocks).append(",\"").append(light, 0, one ? 1 : 4096).append("\"]");
			comma = ",";
		}
		return b.append("}}").toString();
	}

	private static void text(StringBuilder b, String s) {
		b.append('"');
		for (int i = 0; s != null && i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == '"' || c == '\\') b.append('\\').append(c);
			else b.append(c < ' ' ? ' ' : c);
		}
		b.append('"');
	}

	private static String name(Object o) {
		if (o instanceof GuiScreenEditProfile) return "EaglerProfileScreen";
		if (o instanceof GuiScreenEditCape) return "EaglerCapeScreen";
		if (o instanceof TextFieldWidget) return "EditBox";
		String s = o.getClass().getName();
		s = s.substring(s.lastIndexOf('.') + 1);
		return NAMES.getOrDefault(s, s);
	}

	private static void widget(StringBuilder b, String type, String label, int x, int y, int w, int h, boolean active) {
		if (b.charAt(b.length() - 1) == '}') b.append(',');
		b.append("{\"type\":");
		text(b, type);
		b.append(",\"text\":");
		text(b, label);
		b.append(",\"x\":").append(x).append(",\"y\":").append(y).append(",\"w\":").append(w).append(",\"h\":").append(h).append(",\"active\":").append(active).append('}');
	}

	private static void children(StringBuilder b, List<? extends IGuiEventListener> list, int depth) {
		for (IGuiEventListener g : list) {
			if (g instanceof AbstractList) {
				AbstractList<?> l = (AbstractList<?>) g;
				int[] box = l.eoBox();
				widget(b, name(l), "", box[0], box[1], box[2], box[3], true);
				for (int i = 0; i < l.children().size(); i++) {
					int[] at = l.eoRow(i);
					if (at[1] + box[4] < box[1] || at[1] > box[1] + box[3]) continue;
					Object e = l.children().get(i);
					String label = "";
					if (e instanceof net.minecraft.client.gui.screen.ServerSelectionList.NormalEntry) label = ((net.minecraft.client.gui.screen.ServerSelectionList.NormalEntry) e).getServerData().serverName;
					if (e instanceof net.minecraft.client.gui.screen.WorldSelectionList.Entry) label = ((net.minecraft.client.gui.screen.WorldSelectionList.Entry) e).getDisplayName();
					widget(b, name(e), label, at[0], at[1], l.getRowWidth(), box[4], true);
					if (e instanceof INestedGuiEventHandler) children(b, ((INestedGuiEventHandler) e).children(), depth + 1);
				}
			} else if (g instanceof Widget) {
				Widget w = (Widget) g;
				if (w.visible) widget(b, name(w), w instanceof TextFieldWidget ? ((TextFieldWidget) w).getText() : w.getMessage(), w.x, w.y, w.getWidth(), w.eoHeight(), w.active);
				if (w instanceof INestedGuiEventHandler && depth < 5) children(b, ((INestedGuiEventHandler) w).children(), depth + 1);
			} else if (g instanceof INestedGuiEventHandler && depth < 5) {
				children(b, ((INestedGuiEventHandler) g).children(), depth + 1);
			}
		}
	}

	private static String item(ItemStack s) {
		return s.isEmpty() ? "" : Registry.ITEM.getKey(s.getItem()).getPath() + " " + s.getCount();
	}

	public static String json() {
		Minecraft mc = Minecraft.getInstance();
		StringBuilder b = new StringBuilder(2048);
		Screen s = mc.currentScreen;
		b.append("{\"scale\":").append(mc.mainWindow.getGuiScaleFactor()).append(",\"fps\":").append(Minecraft.getDebugFPS());
		b.append(",\"overlay\":").append(mc.loadingGui != null).append(",\"grabbed\":").append(mc.mouseHelper.isMouseGrabbed());
		b.append(",\"name\":");
		text(b, EaglerProfile.getName());
		b.append(",\"paused\":").append(mc.isGamePaused()).append(",\"screen\":");
		text(b, s == null ? "" : name(s));
		b.append(",\"title\":");
		text(b, s == null || s.getTitle() == null ? "" : s.getTitle().getString());
		if (s instanceof net.minecraft.client.gui.screen.DisconnectedScreen) {
			b.append(",\"reason\":");
			text(b, ((net.minecraft.client.gui.screen.DisconnectedScreen) s).message.getString());
		}
		b.append(",\"widgets\":[");
		if (s != null) {
			children(b, s.children(), 0);
			if (s instanceof GuiScreenEditProfile) { // drawn by hand
				widget(b, "Link", "Capes", s.width / 2 - 118, s.height / 6 - 1, 28, 8, true);
				widget(b, "EditBox", EaglerProfile.getName(), s.width / 2 - 19, s.height / 6 + 25, 138, 20, EaglercraftOnlineAccounts.nameFree());
				widget(b, "EaglerDropdownWidget", "", s.width / 2 - 20, s.height / 6 + 82, 140, 22, true);
			} else if (s instanceof GuiScreenEditCape) {
				widget(b, "EaglerDropdownWidget", "", s.width / 2 - 20, s.height / 6 + 52, 140, 22, true);
			}
		}
		b.append(']');
		if (s instanceof net.minecraft.client.gui.screen.MainMenuScreen) {
			ResourceLocation worn = ChromiumLook.preview(EaglerProfile.getActiveSkinResourceLocation()).skin, cape = ChromiumLook.myCape();
			b.append(",\"me\":{\"x\":").append(MenuPlayer.x).append(",\"feet\":").append(MenuPlayer.feet).append(",\"tall\":").append(MenuPlayer.tall).append(",\"over\":").append(MenuPlayer.over).append(",\"yaw\":").append(MenuPlayer.yaw()).append(",\"hat\":");
			text(b, ChromiumLook.hat(worn));
			b.append(",\"skin\":");
			text(b, String.valueOf(worn));
			b.append(",\"cape\":");
			text(b, String.valueOf(cape));
			b.append('}');
		}
		b.append(",\"slots\":[");
		ContainerScreen<?> c = s instanceof ContainerScreen ? (ContainerScreen<?>) s : null;
		if (c != null) {
			String comma = "";
			for (Slot slot : c.getContainer().inventorySlots) {
				b.append(comma).append("{\"x\":").append(slot.xPos).append(",\"y\":").append(slot.yPos).append(",\"item\":");
				text(b, item(slot.getStack()));
				b.append('}');
				comma = ",";
			}
		}
		b.append(']');
		if (c != null && mc.player != null) {
			b.append(",\"left\":").append(c.eoLeft()).append(",\"top\":").append(c.eoTop()).append(",\"carried\":");
			text(b, item(mc.player.inventory.getItemStack()));
		}
		b.append(",\"emotes\":").append(eaglercraftonline.emotes.Emotes.json());
		b.append(",\"down\":[");
		String next = "";
		for (KeyBinding k : mc.gameSettings.keyBindings) {
			if (k.isKeyDown()) {
				b.append(next);
				next = ",";
				text(b, k.getKeyDescription());
			}
		}
		b.append(']');
		if (mc.player != null && mc.world != null) {
			b.append(",\"world\":{\"dim\":");
			text(b, net.minecraft.world.dimension.DimensionType.getKey(mc.world.getDimension().getType()).getPath());
			b.append(",\"x\":").append(mc.player.posX).append(",\"y\":").append(mc.player.posY).append(",\"z\":").append(mc.player.posZ);
			b.append(",\"yaw\":").append(mc.player.rotationYaw).append(",\"pitch\":").append(mc.player.rotationPitch);
			b.append(",\"health\":").append(mc.player.getHealth()).append(",\"food\":").append(mc.player.getFoodStats().getFoodLevel());
			b.append(",\"onGround\":").append(mc.player.onGround).append(",\"time\":").append(mc.world.getDayTime());
			b.append(",\"chunks\":").append(mc.world.getChunkProvider().func_217252_g());
			b.append(",\"entities\":").append(mc.world.func_217425_f()).append(",\"slot\":").append(mc.player.inventory.currentItem);
			b.append(",\"mode\":");
			text(b, mc.playerController == null ? "" : mc.playerController.getCurrentGameType().getName());
			b.append(",\"hit\":");
			if (mc.objectMouseOver instanceof BlockRayTraceResult) {
				net.minecraft.util.math.BlockPos p = ((BlockRayTraceResult) mc.objectMouseOver).getPos();
				text(b, Registry.BLOCK.getKey(mc.world.getBlockState(p).getBlock()).getPath() + " " + p.getX() + ", " + p.getY() + ", " + p.getZ());
				b.append(",\"state\":");
				text(b, mc.world.getBlockState(p).toString());
			} else {
				text(b, mc.objectMouseOver instanceof EntityRayTraceResult ? Registry.ENTITY_TYPE.getKey(((EntityRayTraceResult) mc.objectMouseOver).getEntity().getType()).getPath() : "");
				b.append(",\"state\":\"\"");
			}
			b.append(",\"riding\":");
			text(b, mc.player.getRidingEntity() == null ? "" : Registry.ENTITY_TYPE.getKey(mc.player.getRidingEntity().getType()).getPath());
			b.append(",\"sprinting\":").append(mc.player.isSprinting()).append(",\"sleeping\":").append(mc.player.isSleeping()).append(",\"alive\":").append(mc.player.isAlive());
			b.append(",\"sections\":").append(mc.worldRenderer.getRenderedChunks()).append(",\"drawn\":").append(mc.worldRenderer.hasNoChunkUpdates());
			b.append(",\"tab\":[");
			String comma = "";
			for (NetworkPlayerInfo p : mc.player.connection.getPlayerInfoMap()) {
				b.append(comma);
				comma = ",";
				text(b, p.getGameProfile().getName());
			}
			b.append("],\"items\":[");
			for (int i = 0; i < mc.player.inventory.getSizeInventory(); i++) {
				b.append(i == 0 ? "" : ",");
				text(b, item(mc.player.inventory.getStackInSlot(i)));
			}
			b.append("]}");
		}
		b.append(",\"chat\":[");
		List<String> chat = mc.ingameGUI.getChatGUI().eoLines(12);
		for (int i = 0; i < chat.size(); i++) {
			b.append(i == 0 ? "" : ",");
			text(b, chat.get(i));
		}
		return b.append("]}").toString();
	}
}
