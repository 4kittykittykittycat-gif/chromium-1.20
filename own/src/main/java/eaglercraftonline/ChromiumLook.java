package eaglercraftonline;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.EaglercraftUUID;
import net.lax1dude.eaglercraft.opengl.ImageData;
import net.lax1dude.eaglercraft.profile.DefaultCapes;
import net.lax1dude.eaglercraft.profile.EaglerProfile;
import net.lax1dude.eaglercraft.profile.EaglerSkinTexture;
import net.lax1dude.eaglercraft.profile.GuiScreenEditProfile;
import net.lax1dude.eaglercraft.profile.SkinModel;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * What players picked in the launcher's Wardrobe: skin, cape with elytra, hat. On yourself, and on the players
 * here who are on Chromium Client. chromium-look.js knows who wears what and draws the pictures, this puts them on.
 */
public final class ChromiumLook {
	private static final Logger LOGGER = LogManager.getLogger("Looks");
	private static final String HAT = "look/hat_";

	/** What somebody wears now. Nothing in a field: the game's own stays. */
	public static final class Look {
		private int asked = -1000, used;
		private String answer = "";
		private ResourceLocation given;
		public ResourceLocation skin, cape;
		public SkinModel model;
	}

	private static final Look NONE = new Look();
	private static final Map<String, Look> looks = new HashMap<>();
	private static final Map<String, ResourceLocation> pictures = new HashMap<>();
	private static int ticks;

	private ChromiumLook() {
	}

	/** Every client tick. */
	public static void tick() {
		if (++ticks % 1200 != 0) return;
		Set<ResourceLocation> worn = new HashSet<>();
		for (Iterator<Look> all = looks.values().iterator(); all.hasNext();) {
			Look l = all.next();
			if (ticks - l.used > 2400) {
				all.remove();
			} else {
				worn.add(l.skin);
				worn.add(l.cape);
			}
		}
		if (pictures.size() < 150) return;
		for (Iterator<ResourceLocation> all = pictures.values().iterator(); all.hasNext();) {
			ResourceLocation p = all.next();
			if (worn.contains(p)) continue;
			Minecraft.getInstance().getTextureManager().deleteTexture(p);
			all.remove();
		}
	}

	/** You, in the skin from Edit Profile. */
	public static Look me() {
		return of("", null, true, EaglerProfile.getActiveSkinResourceLocation());
	}

	/** Somebody else. given: the skin the server has for them. */
	public static Look of(GameProfile player, ResourceLocation given) {
		String name = player.getName();
		return ChromiumTag.isHere(name) ? of(name, player.getId(), false, given) : NONE;
	}

	/** Edit Profile: this skin with your own hat. */
	public static Look preview(ResourceLocation skin) {
		return of("\n" + skin, null, true, skin);
	}

	private static Look of(String key, EaglercraftUUID id, boolean me, ResourceLocation given) {
		try {
			Look l = looks.get(key);
			if (l == null) looks.put(key, l = new Look());
			l.used = ticks;
			boolean other = !given.equals(l.given);
			if (other || ticks - l.asked >= 20) {
				l.asked = ticks;
				l.given = given;
				String answer = ask(key, id, me, given);
				if (answer.equals("~")) { // its picture is still being put together: nothing changes until it's there
					l.asked = ticks - 18;
					if (other) l.skin = l.cape = null;
				} else if (other || !answer.equals(l.answer)) {
					l.answer = answer;
					l.skin = l.cape = null;
					l.model = null;
					String[] p = answer.split("\t", -1);
					if (p.length == 4) {
						l.skin = picture(p[0], p[2]);
						l.cape = picture(p[3], "");
						if (l.skin != null && !p[1].isEmpty()) l.model = "slim".equals(p[1]) ? SkinModel.ALEX : SkinModel.STEVE;
					}
				}
			}
			return l;
		} catch (Throwable t) {
			return NONE;
		}
	}

	private static String ask(String key, EaglercraftUUID id, boolean me, ResourceLocation skin) {
		// a server that checks accounts gives ids of version 4, and the skin with them
		boolean checked = id != null && (id.msb >> 12 & 15L) == 4L && skin.getNamespace().equals("eagler") && skin.getPath().startsWith("skins/") && !skin.getPath().endsWith(".png");
		String arg = (me ? "me" : key) + "\t" + (me ? "me" : checked ? "java" : "other") + "\t" + (checked ? "skins/00000000000000000000" : skin);
		String r = EaglercraftOnlineNet.call("__eaglercraftOnlineLook", arg);
		if ("?".equals(r)) {
			EaglercraftOnlineNet.call("__eaglercraftOnlineLookBase", skin + "\t" + pixels(skin));
			r = EaglercraftOnlineNet.call("__eaglercraftOnlineLook", arg);
		}
		return r == null || r.equals("?") ? "" : r;
	}

	/** One of the game's own skins for the page to draw on: the PNG, or the 64x64 pixels of a skin from Edit Profile. */
	private static String pixels(ResourceLocation skin) {
		for (GuiScreenEditProfile.CustomSkin c : GuiScreenEditProfile.customSkins) {
			if (skin.equals(c.getResource())) return Base64.getEncoder().encodeToString(c.data);
		}
		byte[] png = EagRuntime.getResourceBytes("/assets/" + skin.getNamespace() + "/" + skin.getPath());
		return png == null ? "" : Base64.getEncoder().encodeToString(png);
	}

	/** One of the page's finished pictures as a texture. */
	private static ResourceLocation picture(String key, String hat) {
		if (key.isEmpty()) return null;
		ResourceLocation loc = pictures.get(key);
		if (loc == null) {
			String b = EaglercraftOnlineNet.call("__eaglercraftOnlineLookPicture", key);
			if (b == null || b.isEmpty()) return null;
			ImageData img = ImageData.loadImageFile(Base64.getDecoder().decode(b), "image/png");
			if (img == null) {
				LOGGER.warn("A look can't be read");
				return null;
			}
			loc = new ResourceLocation("eagler", (hat.isEmpty() ? "look/" : HAT + hat + "/") + key);
			Minecraft.getInstance().getTextureManager().loadTexture(loc, new EaglerSkinTexture(img.pixels, img.width, img.height));
			pictures.put(key, loc);
		}
		return loc;
	}

	/** The hat of one of our skins that have a hat's cloth in them, "" for every other skin. */
	public static String hat(ResourceLocation skin) {
		if (skin == null || !skin.getPath().startsWith(HAT)) return "";
		String s = skin.getPath().substring(HAT.length());
		return s.substring(0, s.indexOf('/'));
	}

	// ---- Edit Profile ----

	/** Can the player change this here ("name", "skin", "cape")? In the launcher it says what. */
	public static boolean canEdit(String what) {
		return "1".equals(EaglercraftOnlineNet.call("__eaglercraftOnlineCanEdit", what));
	}

	/** The capes you may wear, from the launcher: id, name, "1" if worn, picture. */
	public static List<String[]> capes() {
		List<String[]> out = new ArrayList<>();
		String r = EaglercraftOnlineNet.call("__eaglercraftOnlineCapes", "");
		if (r == null || r.isEmpty()) return out;
		for (String line : r.split("\n")) {
			String[] p = line.split("\t", -1);
			if (p.length == 4) out.add(p);
		}
		return out;
	}

	public static ResourceLocation capePicture(String[] cape) {
		return picture(cape[3], "");
	}

	public static void wearCape(String id) {
		EaglercraftOnlineNet.call("__eaglercraftOnlineSetCape", id);
		for (Look l : looks.values()) l.asked = -1000;
	}

	/** Your cape: the launcher's, or your own one from Edit Cape. */
	public static ResourceLocation myCape() {
		Look l = me();
		return l.cape != null ? l.cape : EaglerProfile.getActiveCapeResourceLocation();
	}

	private static String picked = "";

	private static String skinNow() {
		int i = EaglerProfile.customSkinId;
		if (EaglerProfile.presetSkinId != -1 || i < 0 || i >= GuiScreenEditProfile.customSkins.size()) return "preset " + EaglerProfile.presetSkinId;
		GuiScreenEditProfile.CustomSkin c = GuiScreenEditProfile.customSkins.get(i);
		return c.model + " " + java.util.Arrays.hashCode(c.data);
	}

	/** Edit Profile opens, or the launcher sent a skin: this one is known there already. */
	public static void skinKnown() {
		picked = skinNow();
	}

	/** Edit Profile was left: a new name or skin goes to the launcher, and from there to every version and to the other players. */
	public static void profilePicked() {
		if (!EaglercraftOnlineAccounts.inLauncher()) return;
		String[] a = EaglercraftOnlineAccounts.active();
		if (canEdit("name") && !EaglerProfile.username.equals(a[1])) EaglercraftOnlineNet.call("__eaglercraftOnlineSetName", EaglerProfile.username);
		if (!canEdit("skin") || skinNow().equals(picked)) return;
		skinKnown();
		String px = pixels(EaglerProfile.getActiveSkinResourceLocation());
		if (!px.isEmpty()) EaglercraftOnlineAccounts.skinSent(EaglercraftOnlineNet.call("__eaglercraftOnlineSetSkin", "classic\t" + px));
	}
}
