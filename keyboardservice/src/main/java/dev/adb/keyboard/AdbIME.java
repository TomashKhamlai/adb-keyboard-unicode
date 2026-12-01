package dev.adb.keyboard;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.inputmethodservice.InputMethodService;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;

import androidx.core.content.ContextCompat;

import java.util.List;

public class AdbIME extends InputMethodService {
	private static final String TAG = "AdbIME";
	private static final String IME_MESSAGE = "ADB_INPUT_TEXT";
	private static final String IME_CHARS = "ADB_INPUT_CHARS";
	private static final String IME_KEYCODE = "ADB_INPUT_CODE";
	private static final String IME_EDITORCODE = "ADB_EDITOR_CODE";
	private static final String IME_MESSAGE_B64 = "ADB_INPUT_B64";
	private static final String IME_CLEAR_TEXT = "ADB_CLEAR_TEXT";
	private static final String IME_ACTION_SEARCH = "ADB_ACTION_SEARCH";
	private static final String IME_ACTION_GO = "ADB_ACTION_GO";
	private static final String IME_ACTION_DONE = "ADB_ACTION_DONE";
	private static final String IME_ACTION_NEXT = "ADB_ACTION_NEXT";
	private static final String IME_ACTION_SEND = "ADB_ACTION_SEND";
	private BroadcastReceiver mReceiver = null;

	@Override
	public void onCreate() {
		super.onCreate();
		registerAdbReceiver();
	}

	private void registerAdbReceiver() {
		if (mReceiver != null) {
			return;
		}
		IntentFilter filter = new IntentFilter(IME_MESSAGE);
		filter.addAction(IME_CHARS);
		filter.addAction(IME_KEYCODE);
		filter.addAction(IME_EDITORCODE);
		filter.addAction(IME_MESSAGE_B64);
		filter.addAction(IME_CLEAR_TEXT);
		filter.addAction(IME_ACTION_SEARCH);
		filter.addAction(IME_ACTION_GO);
		filter.addAction(IME_ACTION_DONE);
		filter.addAction(IME_ACTION_NEXT);
		filter.addAction(IME_ACTION_SEND);
		mReceiver = new AdbReceiver();
		// shell/adb is another UID, so the receiver must be exported. ContextCompat passes
		// the flag on API 33+ and registers the plain receiver on API 31-32.
		ContextCompat.registerReceiver(this, mReceiver, filter, ContextCompat.RECEIVER_EXPORTED);
	}

	// An input method's view takes its layout parameters from the IME window, so a null root is correct here.
	@SuppressLint("InflateParams")
	@Override
	public View onCreateInputView() {
		return getLayoutInflater().inflate(R.layout.view, null);
	}

	@Override
	public void onDestroy() {
		if (mReceiver != null) {
			unregisterReceiver(mReceiver);
			mReceiver = null;
		}
		super.onDestroy();
	}

	class AdbReceiver extends BroadcastReceiver {
		@Override
		public void onReceive(Context context, Intent intent) {
			if (intent == null) {
				return;
			}
			String action = intent.getAction();
			if (action == null) {
				return;
			}

			if (IME_MESSAGE.equals(action)) {
				// normal message
				String msg = intent.getStringExtra("msg");
				if (msg != null) {
					commitText(msg);
				}
				// meta codes
				sendMetaCodes(intent.getStringExtra("mcode"));
			}

			if (IME_MESSAGE_B64.equals(action)) {
				String msg = AdbCommands.decodeBase64Text(intent.getStringExtra("msg"));
				if (msg == null) {
					Log.w(TAG, "ADB_INPUT_B64: missing or invalid base64, nothing typed");
				} else {
					commitText(msg);
				}
			}

			if (IME_CHARS.equals(action)) {
				int[] chars = intent.getIntArrayExtra("chars");
				if (chars != null) {
					commitText(new String(chars, 0, chars.length));
				}
			}

			if (IME_KEYCODE.equals(action)) {
				int code = intent.getIntExtra("code", -1);
				if (code != -1) {
					InputConnection ic = getCurrentInputConnection();
					if (ic != null)
						ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
				}
			}

			if (IME_EDITORCODE.equals(action)) {
				int code = intent.getIntExtra("code", -1);
				if (code != -1) {
					InputConnection ic = getCurrentInputConnection();
					if (ic != null)
						ic.performEditorAction(code);
				}
			}

			if (IME_CLEAR_TEXT.equals(action)) {
				clearText();
			}

			// IME Actions - convenient shortcuts
			if (IME_ACTION_SEARCH.equals(action)) {
				performEditor(EditorInfo.IME_ACTION_SEARCH);
			}
			if (IME_ACTION_GO.equals(action)) {
				performEditor(EditorInfo.IME_ACTION_GO);
			}
			if (IME_ACTION_DONE.equals(action)) {
				performEditor(EditorInfo.IME_ACTION_DONE);
			}
			if (IME_ACTION_NEXT.equals(action)) {
				performEditor(EditorInfo.IME_ACTION_NEXT);
			}
			if (IME_ACTION_SEND.equals(action)) {
				performEditor(EditorInfo.IME_ACTION_SEND);
			}
		}
	}

	private void commitText(String text) {
		InputConnection ic = getCurrentInputConnection();
		if (ic != null)
			ic.commitText(text, 1);
	}

	private void performEditor(int editorAction) {
		InputConnection ic = getCurrentInputConnection();
		if (ic != null)
			ic.performEditorAction(editorAction);
	}

	private void sendMetaCodes(String mcodes) {
		List<AdbCommands.MetaKey> keys = AdbCommands.parseMetaCodes(mcodes);
		if (keys.isEmpty()) {
			return;
		}
		InputConnection ic = getCurrentInputConnection();
		if (ic == null) {
			return;
		}
		for (AdbCommands.MetaKey key : keys) {
			ic.sendKeyEvent(new KeyEvent(
					0,
					0,
					KeyEvent.ACTION_DOWN,
					key.keyCode,
					0,
					key.metaState,
					0,
					0,
					KeyEvent.FLAG_SOFT_KEYBOARD | KeyEvent.FLAG_KEEP_TOUCH_MODE,
					InputDevice.SOURCE_KEYBOARD));
		}
	}

	private void clearText() {
		InputConnection ic = getCurrentInputConnection();
		if (ic == null) {
			return;
		}
		// Try to get extracted text first
		ExtractedTextRequest req = new ExtractedTextRequest();
		req.hintMaxChars = 100000;
		req.hintMaxLines = 10000;
		ExtractedText et = ic.getExtractedText(req, 0);
		if (et != null && et.text != null) {
			CharSequence beforePos = ic.getTextBeforeCursor(et.text.length(), 0);
			CharSequence afterPos = ic.getTextAfterCursor(et.text.length(), 0);
			if (beforePos != null && afterPos != null) {
				ic.deleteSurroundingText(beforePos.length(), afterPos.length());
				return;
			}
		}
		// Fallback: select all and delete
		ic.performContextMenuAction(android.R.id.selectAll);
		ic.commitText("", 1);
	}
}
