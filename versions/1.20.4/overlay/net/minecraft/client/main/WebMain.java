package net.minecraft.client.main;

import com.mojang.authlib.properties.PropertyMap;
import com.mojang.blaze3d.platform.DisplayData;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import java.io.File;
import java.net.Proxy;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.CrashReport;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.Bootstrap;

/** Starts the game in the page. The game's own Main reads command line options by reflection and starts real threads. */
public final class WebMain {

	private WebMain() {
	}

	public static void main(String username) {
		SharedConstants.tryDetectVersion();
		Minecraft game = null;
		File dir = new File(".");
		String step = "Bootstrap";
		try {
			CrashReport.preload();
			Bootstrap.bootStrap();
			step = "Initializing game";
			User user = new User(username, UUIDUtil.createOfflinePlayerUUID(username), "0", Optional.empty(), Optional.empty(), User.Type.LEGACY);
			GameConfig config = new GameConfig(new GameConfig.UserData(user, new PropertyMap(), new PropertyMap(), Proxy.NO_PROXY),
					new DisplayData(854, 480, OptionalInt.empty(), OptionalInt.empty(), false),
					new GameConfig.FolderData(dir, new File(dir, "resourcepacks"), new File(dir, "assets"), null),
					new GameConfig.GameData(false, SharedConstants.getCurrentVersion().getName(), "release", false, false),
					new GameConfig.QuickPlayData(null, null, null, null));
			Thread.currentThread().setName("Render thread");
			RenderSystem.initRenderThread();
			RenderSystem.beginInitialization();
			game = new Minecraft(config);
			RenderSystem.finishInitialization();
		} catch (Throwable t) {
			CrashReport report = CrashReport.forThrowable(t, step);
			report.addCategory("Initialization");
			Minecraft.crash(game, dir, report);
			return;
		}
		RenderSystem.initGameThread(false);
		game.run();
		BufferUploader.reset();
		game.stop();
	}
}
