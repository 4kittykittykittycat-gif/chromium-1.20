package com.mojang.realmsclient.client;

import com.mojang.realmsclient.dto.UploadInfo;
import com.mojang.realmsclient.gui.screens.UploadResult;
import java.io.File;
import java.util.function.Consumer;
import net.minecraft.client.User;

/** World uploads to Mojang's paid Realms. Our Realms don't use it. */
public class FileUpload {
	public FileUpload(File file, long world, int slot, UploadInfo info, User user, String version, UploadStatus status) {
	}

	public void upload(Consumer<UploadResult> done) {
		done.accept(new UploadResult.Builder().withErrorMessage("Not available").build());
	}

	public void cancel() {
	}

	public boolean isFinished() {
		return true;
	}
}
