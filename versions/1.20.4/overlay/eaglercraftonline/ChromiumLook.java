package eaglercraftonline;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.lax1dude.eaglercraft.v1_8.EagRuntime;
import net.lax1dude.eaglercraft.v1_8.profile.CustomSkin;
import net.lax1dude.eaglercraft.v1_8.profile.EaglerProfile;
import net.lax1dude.eaglercraft.v1_8.profile.SkinModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * What players picked in the launcher's Wardrobe: skin, cape with elytra, hat. On yourself, and on the players
 * here who are on Chromium Client. chromium-look.js knows who wears what and draws the pictures, this puts them on.
 */
public final class ChromiumLook {
	private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("Looks");
	private static final String HAT = "look/hat_";

	private static final class Look {
		private int asked = -1000, used;
		private String answer = "";
		private ResourceLocation given, givenCape, skin, cape;
		private PlayerSkin worn;
	}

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
		pictures.values().removeIf(p -> {
			if (worn.contains(p)) return false;
			Minecraft.getInstance().getTextureManager().release(p);
			return true;
		});
	}

	private static boolean isMe(UUID id) {
		Minecraft mc = Minecraft.getInstance();
		return id != null && (id.equals(mc.getUser().getProfileId()) || mc.getConnection() != null && id.equals(mc.getConnection().getLocalGameProfile().getId()));
	}

	/** The skin and cape a player in the world or in the tab list is drawn with. given: what the game has for them. */
	public static PlayerSkin of(GameProfile player, PlayerSkin given) {
		try {
			String name = player.getName();
			UUID id = player.getId();
			boolean me = isMe(id);
			if (!me && !ChromiumTag.isHere(name)) return given;
			return look(me ? "" : name, id, me, given);
		} catch (Throwable t) {
			return given;
		}
	}

	/** Edit Profile: this skin with your own cape and hat. */
	public static PlayerSkin preview(PlayerSkin given) {
		try {
			return look("\n" + texture(given), null, true, given);
		} catch (Throwable t) {
			return given;
		}
	}

	private static PlayerSkin look(String key, UUID id, boolean me, PlayerSkin given) {
		Look l = looks.get(key);
		if (l == null) looks.put(key, l = new Look());
		l.used = ticks;
		ResourceLocation skin = texture(given), cape = cape(given);
		boolean other = !skin.equals(l.given) || !java.util.Objects.equals(cape, l.givenCape);
		if (other || ticks - l.asked >= 20) {
			l.asked = ticks;
			l.given = skin;
			l.givenCape = cape;
			String answer = ask(key, id, me, skin);
			if (answer.equals("~")) { // its picture is still being put together: nothing changes until it's there
				l.asked = ticks - 18;
				if (other) {
					l.worn = null;
					l.skin = l.cape = null;
				}
			} else if (other || !answer.equals(l.answer)) {
				l.answer = answer;
				l.worn = null;
				l.skin = l.cape = null;
				String[] p = answer.split("\t", -1);
				if (p.length == 4) {
					l.skin = picture(p[0], p[2]);
					l.cape = picture(p[3], "");
					if (l.skin != null || l.cape != null) l.worn = dress(given, l.skin, p[1], l.cape);
				}
			}
		}
		return l.worn != null ? l.worn : given;
	}

	private static String ask(String key, UUID id, boolean me, ResourceLocation skin) {
		boolean checked = id != null && id.version() == 4 && skin.getPath().startsWith("skins/") && !skin.getNamespace().equals("eagler");
		String arg = (me ? "me" : key) + "\t" + (me ? "me" : checked ? "java" : "other") + "\t" + skin;
		String r = EaglercraftOnlineNet.call("__eaglercraftOnlineLook", arg);
		if ("?".equals(r)) {
			EaglercraftOnlineNet.call("__eaglercraftOnlineLookBase", skin + "\t" + pixels(skin));
			r = EaglercraftOnlineNet.call("__eaglercraftOnlineLook", arg);
		}
		return r == null || r.equals("?") ? "" : r;
	}

	/** One of the game's own skins for the page to draw on: the PNG, or the 64x64 pixels of a skin from Edit Profile. */
	private static String pixels(ResourceLocation skin) {
		for (CustomSkin c : EaglerProfile.customSkins) {
			if (skin.equals(c.getResource())) return Base64.getEncoder().encodeToString(c.texture);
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
			try {
				loc = CustomSkin.register("eagler:" + (hat.isEmpty() ? "look/" : HAT + hat + "/") + key, NativeImage.read(new ByteArrayInputStream(Base64.getDecoder().decode(b))));
			} catch (java.io.IOException | RuntimeException e) {
				LOGGER.warn("A look can't be read", e);
				return null;
			}
			pictures.put(key, loc);
		}
		return loc;
	}

	public static ResourceLocation texture(PlayerSkin s) {
		return s.texture();
	}

	private static ResourceLocation cape(PlayerSkin s) {
		return s.capeTexture();
	}

	private static PlayerSkin dress(PlayerSkin given, ResourceLocation skin, String model, ResourceLocation cape) {
		return new PlayerSkin(skin != null ? skin : given.texture(), null, cape != null ? cape : given.capeTexture(), cape != null ? null : given.elytraTexture(),
				model.isEmpty() ? given.model() : ("slim".equals(model) ? SkinModel.ALEX : SkinModel.STEVE).getPlayerModelType(), false);
	}

	/** The hat of one of our skins that have a hat's cloth in them, "" for every other skin. */
	public static String hat(ResourceLocation skin) {
		if (skin == null || !skin.getPath().startsWith(HAT)) return "";
		String s = skin.getPath().substring(HAT.length());
		return s.substring(0, s.indexOf('/'));
	}

	/** How much higher a name floats over somebody who wears a hat. */
	public static float lift(Entity e) {
		return e instanceof AbstractClientPlayer p ? Hats.lift(texture(p.getSkin())) : 0.0F;
	}

	public static Vec3 lift(Entity e, Vec3 name) {
		return name == null ? null : name.add(0.0, lift(e), 0.0);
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

	/** Your cape as Edit Profile shows it: the launcher's, or your own one from a file. */
	public static ResourceLocation myCape() {
		for (String[] c : capes()) {
			if (c[2].equals("1")) return capePicture(c);
		}
		return EaglerProfile.getActiveCapeResourceLocation();
	}

	private static String picked = "";

	private static String skinNow() {
		int i = EaglerProfile.customSkinId;
		if (EaglerProfile.presetSkinId != -1 || i < 0 || i >= EaglerProfile.customSkins.size()) return "preset " + EaglerProfile.presetSkinId;
		CustomSkin c = EaglerProfile.customSkins.get(i);
		return c.model.id + " " + java.util.Arrays.hashCode(c.texture);
	}

	/** Edit Profile opens, or the launcher sent a skin: this one is known there already. */
	public static void skinKnown() {
		picked = skinNow();
	}

	/** Edit Profile was left: a new name or skin goes to the launcher, and from there to every version and to the other players. */
	public static void profilePicked() {
		if (!EaglercraftOnlineAccounts.inLauncher()) return;
		String[] a = EaglercraftOnlineAccounts.active();
		String name = EaglerProfile.getName();
		if (canEdit("name") && !name.equals(a[1])) EaglercraftOnlineNet.call("__eaglercraftOnlineSetName", name);
		if (!canEdit("skin") || skinNow().equals(picked)) return;
		skinKnown();
		String px = pixels(EaglerProfile.getActiveSkinResourceLocation());
		if (!px.isEmpty()) EaglercraftOnlineAccounts.skinSent(EaglercraftOnlineNet.call("__eaglercraftOnlineSetSkin", "classic\t" + px));
	}
}
