package com.mojang.realmsclient.client;

import com.mojang.realmsclient.dto.WorldDownload;
import com.mojang.realmsclient.gui.screens.RealmsDownloadLatestWorldScreen;
import net.minecraft.world.level.storage.LevelStorageSource;

/** World downloads from Mojang's paid Realms. Our Realms don't use it, so it only reports an error. */
public class FileDownload {
	public long contentLength(String url) {
		return 0L;
	}

	public void download(WorldDownload world, String name, RealmsDownloadLatestWorldScreen.DownloadStatus status, LevelStorageSource storage) {
	}

	public void cancel() {
	}

	public boolean isFinished() {
		return false;
	}

	public boolean isError() {
		return true;
	}

	public boolean isExtracting() {
		return false;
	}
}
