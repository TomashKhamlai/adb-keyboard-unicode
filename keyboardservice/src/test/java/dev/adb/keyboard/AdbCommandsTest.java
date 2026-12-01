package dev.adb.keyboard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import org.junit.Test;

public class AdbCommandsTest {

	// --- decodeBase64Text ---

	@Test
	public void decodesUtf8Text() {
		String b64 = Base64.getEncoder().encodeToString("你好嗎? Hello?".getBytes(StandardCharsets.UTF_8));
		assertEquals("你好嗎? Hello?", AdbCommands.decodeBase64Text(b64));
	}

	@Test
	public void decodesEmptyMessage() {
		assertEquals("", AdbCommands.decodeBase64Text(""));
	}

	@Test
	public void ignoresLineBreaksInsideBase64() {
		String b64 = Base64.getEncoder().encodeToString("hello world, long enough to wrap".getBytes(StandardCharsets.UTF_8));
		String wrapped = b64.substring(0, 8) + "\n" + b64.substring(8);
		assertEquals("hello world, long enough to wrap", AdbCommands.decodeBase64Text(wrapped));
	}

	@Test
	public void nullInputReturnsNullInsteadOfCrashing() {
		assertNull(AdbCommands.decodeBase64Text(null));
	}

	@Test
	public void invalidBase64ReturnsNullInsteadOfCrashing() {
		assertNull(AdbCommands.decodeBase64Text("!!!not base64!!!"));
	}

	@Test
	public void singleLeftoverCharacterReturnsNull() {
		// One character cannot encode a byte: invalid.
		assertNull(AdbCommands.decodeBase64Text("Q"));
	}

	// --- parseMetaCodes ---

	@Test
	public void nullOrEmptyMetaCodesGiveNoKeys() {
		assertTrue(AdbCommands.parseMetaCodes(null).isEmpty());
		assertTrue(AdbCommands.parseMetaCodes("").isEmpty());
	}

	@Test
	public void parsesSingleFlagPair() {
		List<AdbCommands.MetaKey> keys = AdbCommands.parseMetaCodes("0,66");
		assertEquals(1, keys.size());
		assertEquals(0, keys.get(0).metaState);
		assertEquals(66, keys.get(0).keyCode);
	}

	@Test
	public void combinesPlusJoinedFlags() {
		// "1+2" means shift | alt; key code 66 is Enter.
		List<AdbCommands.MetaKey> keys = AdbCommands.parseMetaCodes("1+2,66");
		assertEquals(1, keys.size());
		assertEquals(3, keys.get(0).metaState);
		assertEquals(66, keys.get(0).keyCode);
	}

	@Test
	public void parsesSeveralPairsInOrder() {
		List<AdbCommands.MetaKey> keys = AdbCommands.parseMetaCodes("0,66,1,67");
		assertEquals(2, keys.size());
		assertEquals(66, keys.get(0).keyCode);
		assertEquals(67, keys.get(1).keyCode);
		assertEquals(1, keys.get(1).metaState);
	}

	@Test
	public void malformedPairIsSkippedAndParsingContinues() {
		// "x,66" is bad; the valid pair after it must still be read.
		List<AdbCommands.MetaKey> keys = AdbCommands.parseMetaCodes("x,66,0,67");
		assertEquals(1, keys.size());
		assertEquals(67, keys.get(0).keyCode);
	}

	@Test
	public void badKeyCodeIsSkipped() {
		assertTrue(AdbCommands.parseMetaCodes("0,abc").isEmpty());
	}

	@Test
	public void unpairedTrailingValueIsIgnored() {
		List<AdbCommands.MetaKey> keys = AdbCommands.parseMetaCodes("0,66,1");
		assertEquals(1, keys.size());
		assertEquals(66, keys.get(0).keyCode);
	}
}
