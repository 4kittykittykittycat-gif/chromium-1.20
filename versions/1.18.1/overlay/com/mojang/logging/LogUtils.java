package com.mojang.logging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Ours, for our own files: this version doesn't have Mojang's logging library yet. */
public final class LogUtils {
	private LogUtils() {
	}

	public static Logger getLogger() {
		return LoggerFactory.getLogger("Eaglercraft Online");
	}
}
