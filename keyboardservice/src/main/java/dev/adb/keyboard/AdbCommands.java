package dev.adb.keyboard;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Pure parsing for the ADB broadcast extras. No Android types here, so it
 * runs in plain JVM unit tests.
 */
final class AdbCommands {

	/** One key press: the meta state flags and the key code. */
	static final class MetaKey {
		final int metaState;
		final int keyCode;

		MetaKey(int metaState, int keyCode) {
			this.metaState = metaState;
			this.keyCode = keyCode;
		}
	}

	private AdbCommands() {
	}

	/**
	 * Decodes a base64 message to UTF-8 text.
	 * Returns null when the input is null or not valid base64.
	 * The MIME decoder skips line breaks, as the Android Base64.DEFAULT flag did.
	 */
	static String decodeBase64Text(String b64) {
		if (b64 == null) {
			return null;
		}
		try {
			byte[] bytes = Base64.getMimeDecoder().decode(b64);
			return new String(bytes, StandardCharsets.UTF_8);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	/**
	 * Parses the "mcode" extra: comma-separated pairs of "metaFlags,keyCode".
	 * metaFlags may hold several flags joined with '+', which are OR-ed together.
	 * A malformed pair is skipped. A trailing unpaired value is ignored.
	 */
	static List<MetaKey> parseMetaCodes(String mcodes) {
		List<MetaKey> result = new ArrayList<>();
		if (mcodes == null || mcodes.isEmpty()) {
			return result;
		}
		String[] parts = mcodes.split(",");
		for (int i = 0; i + 1 < parts.length; i += 2) {
			try {
				int meta = 0;
				for (String flag : parts[i].split("\\+")) {
					meta |= Integer.parseInt(flag.trim());
				}
				int keyCode = Integer.parseInt(parts[i + 1].trim());
				result.add(new MetaKey(meta, keyCode));
			} catch (NumberFormatException e) {
				// Skip this pair; keep parsing the rest.
			}
		}
		return result;
	}
}
