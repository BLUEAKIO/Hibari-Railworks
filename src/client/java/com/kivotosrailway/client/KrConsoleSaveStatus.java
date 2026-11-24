package com.kivotosrailway.client;

import com.kivotosrailway.KrStationCodeNetworking;

/** Tracks the server acknowledgement for one Minecraft-native console page. */
final class KrConsoleSaveStatus {
	static final int NONE = -1;
	static final int TIMEOUT = -2;
	private int pendingRequestId = -1;
	private long pendingSince;
	private String noticeKey = "";

	boolean pending() {
		return pendingRequestId >= 0;
	}

	String noticeKey() {
		return noticeKey;
	}

	void notice(String key) {
		noticeKey = key;
	}

	void begin(int requestId) {
		if (requestId < 0) {
			noticeKey = "gui.hibarirail.console_send_failed";
			return;
		}
		pendingRequestId = requestId;
		pendingSince = System.nanoTime();
		noticeKey = "";
	}

	int poll() {
		if (!pending()) return NONE;
		final int result = KrStationCodeClient.consoleResult(pendingRequestId);
		if (result < 0) {
			if (System.nanoTime() - pendingSince <= 10_000_000_000L) return NONE;
			pendingRequestId = -1;
			noticeKey = "gui.hibarirail.console_save_timeout";
			return TIMEOUT;
		}
		pendingRequestId = -1;
		noticeKey = switch (result) {
			case KrStationCodeNetworking.RESULT_OK -> "gui.hibarirail.console_save_success";
			case KrStationCodeNetworking.RESULT_NO_PERMISSION -> "gui.hibarirail.console_read_only";
			case KrStationCodeNetworking.RESULT_INVALID_TARGET -> "gui.hibarirail.console_invalid_target";
			case KrStationCodeNetworking.RESULT_INVALID_VALUE -> "gui.hibarirail.console_invalid_value";
			case KrStationCodeNetworking.RESULT_RATE_LIMIT -> "gui.hibarirail.console_rate_limit";
			case KrStationCodeNetworking.RESULT_CONFLICT -> "gui.hibarirail.console_conflict";
			case KrStationCodeNetworking.RESULT_STORAGE_ERROR -> "gui.hibarirail.storage_error";
			case KrStationCodeNetworking.RESULT_CODE_COLLISION -> "gui.hibarirail.code_collision_retry";
			default -> "gui.hibarirail.console_send_failed";
		};
		return result;
	}
}
