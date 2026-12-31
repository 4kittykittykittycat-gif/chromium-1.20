package eaglercraftonline;

import com.mojang.util.UndashedUuid;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import net.lax1dude.eaglercraft.v1_8.opengl.ImageData;
import net.lax1dude.eaglercraft.v1_8.profile.EaglerProfile;
import net.lax1dude.eaglercraft.v1_8.profile.SkinConverter;
import net.lax1dude.eaglercraft.v1_8.profile.SkinModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.core.UUIDUtil;

/** Accounts shared with the launcher and every version (page side: eaglercraft-online-net.js). */
public final class EaglercraftOnlineAccounts {
	private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("Accounts");

	private EaglercraftOnlineAccounts() {
	}

	/** id, kind (java/offline), name, active ("1"/"0") */
	public static List<String[]> list() {
		List<String[]> out = new ArrayList<>();
		String r = EaglercraftOnlineNet.call("__eaglercraftOnlineAcctList", "");
		if (r == null || r.isEmpty()) return out;
		for (String line : r.split("\n")) {
			String[] p = line.split("\t", -1);
			if (p.length >= 4) out.add(p);
		}
		return out;
	}

	/** kind and name of the account in use; kind "default" means the Eaglercraft Online profile name. */
	public static String[] active() {
		String r = EaglercraftOnlineNet.call("__eaglercraftOnlineAcctActive", "");
		String[] p = r == null ? new String[0] : r.split("\t", -1);
		return p.length >= 2 ? p : new String[] { "default", "" };
	}

	public static boolean isDefault() {
		String[] a = active();
		return "default".equals(a[0]) || a[1].isEmpty();
	}

	public static void start(String kind) {
		EaglercraftOnlineNet.call("__eaglercraftOnlineAcctStart", kind);
	}

	public static void cancel() {
		EaglercraftOnlineNet.call("__eaglercraftOnlineAcctCancel", "");
	}

	/** state, code, url, message, name */
	public static String[] state() {
		String r = EaglercraftOnlineNet.call("__eaglercraftOnlineAcctState", "");
		String[] p = r == null ? new String[0] : r.split("\t", -1);
		return p.length >= 5 ? p : new String[] { "idle", "", "", "", "" };
	}

	public static boolean useOffline(String name) {
		return "ok".equals(EaglercraftOnlineNet.call("__eaglercraftOnlineAcctOffline", name));
	}

	public static void use(String id) {
		EaglercraftOnlineNet.call("__eaglercraftOnlineAcctUse", id);
	}

	public static boolean inLauncher() {
		return "1".equals(EaglercraftOnlineNet.call("__eaglercraftOnlineInLauncher", ""));
	}

	public static void openLauncherAccounts() {
		EaglercraftOnlineNet.call("__eaglercraftOnlineOpenAccounts", "");
	}

	/** Puts the account's name on the profile (called at start and after a change). */
	public static void applyName() {
		EaglerProfile.readIfNeeded();
		String current = EaglerProfile.getName();
		String[] a = active();
		String keep = EaglercraftOnlineNet.call("__eaglercraftOnlineGetKV", "profileName");
		String name;
		if ("default".equals(a[0]) || a[1].isEmpty()) {
			// back to the Eaglercraft Online profile: the name chosen in Edit Profile before an account was used
			name = keep != null && !keep.isEmpty() ? keep : current;
			EaglercraftOnlineNet.call("__eaglercraftOnlineSetKV", "profileName\t");
		} else {
			if (keep == null || keep.isEmpty()) EaglercraftOnlineNet.call("__eaglercraftOnlineSetKV", "profileName\t" + current);
			name = a[1];
		}
		name = name.replaceAll("[^A-Za-z0-9_]", "");
		if (name.length() > 16) name = name.substring(0, 16);
		while (name.length() < 3) name = name + "_";
		if (!name.equals(current)) {
			EaglerProfile.setName(name);
			try {
				EaglerProfile.save();
			} catch (RuntimeException e) {
				LOGGER.error("Could not save the profile", e);
			}
		}
	}

	private static User user;
	private static String javaUser = "";
	private static int userWait;

	/** Who the player is right now: the signed-in Java account, or the name from Edit Profile. Both can change while the game runs. */
	public static User user(User start) {
		String[] java = javaUser.split("\t", -1);
		String name;
		UUID id;
		if (java.length == 2 && java[0].length() == 32) {
			name = java[1];
			id = UndashedUuid.fromString(java[0]);
		} else {
			EaglerProfile.readIfNeeded();
			name = EaglerProfile.getName();
			if (name == null || name.isEmpty()) {
				return start;
			}
			id = null;
		}
		if (user == null || !user.getName().equals(name) || !lastJava.equals(javaUser)) {
			lastJava = javaUser;
			user = new User(name, id == null ? UUIDUtil.createOfflinePlayerUUID(name) : id, start.getAccessToken(), start.getXuid(), start.getClientId(), start.getType());
		}
		return user;
	}

	private static String lastJava = "";

	/** true while the account in use brings its own skin that can't be changed here (a Java account) */
	public static boolean skinLocked() {
		return lockedSkin && !(inLauncher() && ChromiumLook.canEdit("skin"));
	}

	/** Can the name be typed in Edit Profile? In the launcher it goes back there. */
	public static boolean nameFree() {
		return isDefault() || inLauncher() && ChromiumLook.canEdit("name");
	}

	/** Goes up when the launcher or an account puts another skin on, so that Edit Profile can follow. */
	public static int skinChanges() {
		return skinChanges;
	}

	/** This skin went to the launcher from here: when it comes back there is nothing to do. */
	static void skinSent(String skin) {
		if (skin != null && skin.indexOf('|') > 0) lastSkin = skin;
	}

	private static int skinChanges;
	private static String lastRev = "";
	private static String lastSkin = "";
	private static boolean lockedSkin = false;
	private static int skinWait = 0;

	/** Called every client tick: picks up account and skin changes from the launcher or the account screens. */
	public static void tick() {
		ChromiumLook.tick();
		if (--userWait <= 0 && Minecraft.getInstance().getConnection() == null) { // nobody changes while on a server
			userWait = 10;
			String now = EaglercraftOnlineNet.call("__eaglercraftOnlineAcctUser", "");
			javaUser = now == null ? "" : now;
		}
		String rev = EaglercraftOnlineNet.call("__eaglercraftOnlineAcctRev", "");
		if (rev == null) return;
		boolean changed = !rev.equals(lastRev);
		if (!changed && (skinWait <= 0 || --skinWait % 20 != 0)) return;
		lastRev = rev;
		if (changed) {
			applyName();
			skinWait = 400; // the skin can arrive a few seconds later
		}
		String sk = EaglercraftOnlineNet.call("__eaglercraftOnlineAcctSkin", "");
		if (sk == null || sk.isEmpty()) {
			lockedSkin = false;
			lastSkin = ""; // signing in again puts it on again
			if (!"java".equals(active()[0])) wearOwnSkin(); // a Java account's skin is still on its way
			return;
		}
		lockedSkin = true;
		skinWait = 0;
		if (sk.equals(lastSkin)) return;
		lastSkin = sk;
		applySkin(sk);
	}

	private static final String SKIN_NAME = "Account skin";

	/** Another profile was imported: the account's skin goes on top of it again. */
	public static void profileReplaced() {
		lastSkin = "";
		skinWait = 400;
	}

	/** Remembers the skin picked in Edit Profile while an account's skin is worn, like the name. */
	private static void keepOwnSkin() {
		String keep = EaglercraftOnlineNet.call("__eaglercraftOnlineGetKV", "profileSkin");
		if (keep != null && !keep.isEmpty()) return;
		int custom = EaglerProfile.customSkinId;
		if (EaglerProfile.presetSkinId != -1) {
			keep = "preset " + EaglerProfile.presetSkinId;
		} else if (custom >= 0 && custom < EaglerProfile.customSkins.size() && !SKIN_NAME.equals(EaglerProfile.customSkins.get(custom).name)) {
			keep = "custom " + EaglerProfile.customSkins.get(custom).name;
		} else {
			return;
		}
		EaglercraftOnlineNet.call("__eaglercraftOnlineSetKV", "profileSkin\t" + keep);
	}

	/** Back to the Eaglercraft Online profile: the skin from before the account. */
	private static void wearOwnSkin() {
		String keep = EaglercraftOnlineNet.call("__eaglercraftOnlineGetKV", "profileSkin");
		if (keep == null || keep.isEmpty()) return;
		EaglercraftOnlineNet.call("__eaglercraftOnlineSetKV", "profileSkin\t");
		int preset = 0, custom = -1;
		try {
			if (keep.startsWith("preset ")) preset = Integer.parseInt(keep.substring(7));
		} catch (NumberFormatException e) {
			LOGGER.warn("Not a skin: {}", keep);
		}
		for (int i = 0; keep.startsWith("custom ") && i < EaglerProfile.customSkins.size(); ++i) {
			if (keep.substring(7).equals(EaglerProfile.customSkins.get(i).name)) custom = i;
		}
		EaglerProfile.customSkinId = custom;
		EaglerProfile.presetSkinId = custom == -1 ? preset : -1;
		++skinChanges;
		try {
			EaglerProfile.save();
		} catch (RuntimeException e) {
			LOGGER.error("Could not save the profile", e);
		}
	}

	private static void applySkin(String sk) {
		try {
			int bar = sk.indexOf('|');
			boolean slim = sk.startsWith("slim|");
			ImageData img = ImageData.loadImageFile(Base64.getDecoder().decode(sk.substring(bar + 1)), "image/png");
			if (img == null) return;
			if (img.width == 64 && img.height == 32) {
				ImageData n = new ImageData(64, 64, true);
				SkinConverter.convert64x32to64x64(img, n);
				img = n;
			}
			if (img.width != 64 || img.height != 64) return;
			keepOwnSkin();
			byte[] raw = new byte[16384];
			for (int i = 0; i < 4096; ++i) {
				int j = i << 2, k = img.pixels[i];
				raw[j] = (byte) (k >>> 24);
				raw[j + 1] = (byte) (k >>> 16);
				raw[j + 2] = (byte) (k >>> 8);
				raw[j + 3] = (byte) (k & 0xFF);
			}
			for (int y = 20; y < 32; ++y) for (int x = 16; x < 40; ++x) raw[(y << 8) | (x << 2)] = (byte) 0xff;
			for (int i = EaglerProfile.customSkins.size() - 1; i >= 0; --i) {
				if (SKIN_NAME.equals(EaglerProfile.customSkins.get(i).name)) EaglerProfile.customSkins.remove(i);
			}
			int idx = EaglerProfile.addCustomSkin(SKIN_NAME, raw);
			if (idx < 0) return;
			EaglerProfile.customSkins.get(idx).model = slim ? SkinModel.ALEX : SkinModel.STEVE;
			EaglerProfile.customSkinId = idx;
			EaglerProfile.presetSkinId = -1;
			EaglerProfile.save();
			ChromiumLook.skinKnown();
			++skinChanges;
		} catch (RuntimeException e) {
			LOGGER.warn("The account's skin is not usable, keeping the current one", e);
		}
	}
}
