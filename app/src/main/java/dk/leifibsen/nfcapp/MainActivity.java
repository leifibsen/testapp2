package dk.leifibsen.nfcapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.nfc.FormatException;
import android.nfc.NdefMessage;
import android.nfc.NdefRecord;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.nfc.tech.Ndef;
import android.os.Build;
import android.os.Bundle;
import android.os.Parcelable;
import android.widget.LinearLayout;
import android.widget.TabHost;
import android.widget.TextView;

import java.io.IOException;
import java.text.DateFormat;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int READER_FLAGS = NfcAdapter.FLAG_READER_NFC_A
            | NfcAdapter.FLAG_READER_NFC_B
            | NfcAdapter.FLAG_READER_NFC_F
            | NfcAdapter.FLAG_READER_NFC_V;
    private static final String TAB_READING = "reading";
    private static final String TAB_DELETION = "deletion";

    private final ExecutorService nfcExecutor = Executors.newSingleThreadExecutor();
    private EventLog eventLog;
    private SoundPlayer soundPlayer;
    private NfcAdapter nfcAdapter;
    private boolean readerModeEnabled;
    private EventLog.Action currentAction = EventLog.Action.READ;
    private AlertDialog eraseConfirmation;
    private TextView statusText;
    private TextView dataText;
    private LinearLayout logContainer;
    private TabHost tabHost;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        statusText = findViewById(R.id.status_text);
        dataText = findViewById(R.id.data_text);
        logContainer = findViewById(R.id.log_container);
        tabHost = findViewById(R.id.tab_host);
        eventLog = new EventLog(this);
        soundPlayer = new SoundPlayer(this);
        setupTabs();
        renderLog();

        nfcAdapter = NfcAdapter.getDefaultAdapter(this);
        if (nfcAdapter == null) {
            statusText.setText(R.string.nfc_unavailable);
            return;
        }

        handleIntent(getIntent());
    }

    private void setupTabs() {
        tabHost.setup();
        tabHost.addTab(tabHost.newTabSpec(TAB_READING)
                .setIndicator(getString(R.string.tab_reading))
                .setContent(R.id.reading_page));
        tabHost.addTab(tabHost.newTabSpec(TAB_DELETION)
                .setIndicator(getString(R.string.tab_deletion))
                .setContent(R.id.deletion_page));
        tabHost.setOnTabChangedListener(this::onTabChanged);
        tabHost.setCurrentTab(0);
        onTabChanged(TAB_READING);
    }

    private void onTabChanged(String tabId) {
        currentAction = TAB_DELETION.equals(tabId)
                ? EventLog.Action.ERASE
                : EventLog.Action.READ;
        dataText.setText("");
        statusText.setText(currentAction == EventLog.Action.ERASE
                ? R.string.deletion_ready
                : R.string.reading_ready);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (nfcAdapter != null && !readerModeEnabled) {
            nfcAdapter.enableReaderMode(this, this::onTagDiscovered, READER_FLAGS, null);
            readerModeEnabled = true;
        }
    }

    @Override
    protected void onPause() {
        if (nfcAdapter != null && readerModeEnabled) {
            nfcAdapter.disableReaderMode(this);
            readerModeEnabled = false;
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (eraseConfirmation != null) {
            eraseConfirmation.dismiss();
            eraseConfirmation = null;
        }
        soundPlayer.release();
        nfcExecutor.shutdownNow();
        super.onDestroy();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        if (nfcAdapter == null || intent == null) {
            return;
        }
        Tag discoveredTag = tagFromIntent(intent);
        if (discoveredTag != null) {
            handleTag(discoveredTag, urlFromIntent(intent));
        }
    }

    private void onTagDiscovered(Tag tag) {
        runOnUiThread(() -> handleTag(tag, ""));
    }

    private void handleTag(Tag tag, String url) {
        if (tag == null || (eraseConfirmation != null && eraseConfirmation.isShowing())) {
            return;
        }
        dataText.setText("");
        if (currentAction == EventLog.Action.ERASE) {
            statusText.setText(R.string.tag_erase_ready);
            confirmErase(tag, url);
        } else {
            statusText.setText(R.string.tag_ready);
            readTag(tag, url);
        }
    }

    private void confirmErase(Tag tag, String url) {
        if (eraseConfirmation != null && eraseConfirmation.isShowing()) {
            return;
        }
        eraseConfirmation = new AlertDialog.Builder(this)
                .setTitle(R.string.erase_confirm_title)
                .setMessage(R.string.erase_confirm_message)
                .setPositiveButton(R.string.erase_confirm_yes,
                        (dialog, which) -> eraseTag(tag, url))
                .setNegativeButton(R.string.erase_confirm_no,
                        (dialog, which) -> statusText.setText(R.string.erase_cancelled))
                .create();
        eraseConfirmation.setOnDismissListener(dialog -> eraseConfirmation = null);
        eraseConfirmation.show();
    }

    private void readTag(Tag tag, String tagUrl) {
        String tagId = hexTagId(tag);
        Ndef ndef = Ndef.get(tag);
        if (ndef == null) {
            showError(R.string.tag_not_ndef, EventLog.Action.READ, tagId, tagUrl);
            return;
        }
        statusText.setText(R.string.reading);
        nfcExecutor.execute(() -> {
            try {
                ndef.connect();
                NdefMessage message = ndef.getNdefMessage();
                String result = isEmptyMessage(message)
                        ? getString(R.string.tag_empty)
                        : formatMessage(message);
                showReadSuccess(result, tagId, urlFromMessage(message));
            } catch (IOException | FormatException | SecurityException exception) {
                showError(R.string.read_failed, EventLog.Action.READ, tagId, tagUrl);
            } finally {
                closeQuietly(ndef);
            }
        });
    }

    private void eraseTag(Tag tag, String tagUrl) {
        String tagId = hexTagId(tag);
        Ndef ndef = Ndef.get(tag);
        if (ndef == null) {
            showError(R.string.tag_not_ndef, EventLog.Action.ERASE, tagId, tagUrl);
            return;
        }
        if (!ndef.isWritable()) {
            showError(R.string.tag_not_writable, EventLog.Action.ERASE, tagId, tagUrl);
            return;
        }
        statusText.setText(R.string.erasing);
        nfcExecutor.execute(() -> {
            try {
                ndef.connect();
                NdefRecord emptyRecord = new NdefRecord(NdefRecord.TNF_EMPTY, null, null, null);
                ndef.writeNdefMessage(new NdefMessage(emptyRecord));
                showEraseSuccess(tagId);
            } catch (IOException | FormatException | IllegalArgumentException | SecurityException exception) {
                showError(R.string.erase_failed, EventLog.Action.ERASE, tagId, tagUrl);
            } finally {
                closeQuietly(ndef);
            }
        });
    }

    @SuppressWarnings("deprecation")
    private Tag tagFromIntent(Intent intent) {
        if (intent == null) {
            return null;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag.class);
        }
        return intent.getParcelableExtra(NfcAdapter.EXTRA_TAG);
    }

    @SuppressWarnings("deprecation")
    private String urlFromIntent(Intent intent) {
        if (intent == null) {
            return "";
        }
        Parcelable[] messages;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            messages = intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, NdefMessage.class);
        } else {
            messages = intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES);
        }
        if (messages == null) {
            return "";
        }
        for (Parcelable parcelable : messages) {
            if (parcelable instanceof NdefMessage) {
                String url = urlFromMessage((NdefMessage) parcelable);
                if (!url.isEmpty()) {
                    return url;
                }
            }
        }
        return "";
    }

    private void showReadSuccess(String result, String tagId, String url) {
        runOnUiThread(() -> {
            dataText.setText(result);
            statusText.setText(R.string.tag_read);
            showOperationSuccess(EventLog.Action.READ, tagId, url);
        });
    }

    private void showEraseSuccess(String tagId) {
        runOnUiThread(() -> {
            dataText.setText(R.string.tag_empty);
            statusText.setText(R.string.tag_erased);
            showOperationSuccess(EventLog.Action.ERASE, tagId, "");
        });
    }

    private void showError(int messageId, EventLog.Action action, String tagId, String url) {
        runOnUiThread(() -> {
            statusText.setText(messageId);
            eventLog.add(action, false, tagId, url);
            renderLog();
            soundPlayer.playError();
        });
    }

    private void showOperationSuccess(EventLog.Action action, String tagId, String url) {
        eventLog.add(action, true, tagId, url);
        renderLog();
        soundPlayer.playOk();
    }

    private void renderLog() {
        logContainer.removeAllViews();
        List<EventLog.Entry> entries = eventLog.getEntries();
        if (entries.isEmpty()) {
            logContainer.addView(createLogView(getString(R.string.log_empty)));
            return;
        }
        DateFormat dateFormat = DateFormat.getDateTimeInstance(
                DateFormat.MEDIUM, DateFormat.MEDIUM, Locale.forLanguageTag("da-DK"));
        for (int index = 0; index < entries.size(); index++) {
            EventLog.Entry entry = entries.get(index);
            String action = entry.getAction() == EventLog.Action.READ
                    ? getString(R.string.log_read)
                    : getString(R.string.log_erase);
            String status = entry.isSuccess()
                    ? getString(R.string.log_ok)
                    : getString(R.string.log_error);
            String tagId = entry.getTagId() == null || entry.getTagId().isEmpty()
                    ? getString(R.string.log_none)
                    : entry.getTagId();
            String url = entry.getUrl() == null || entry.getUrl().isEmpty()
                    ? getString(R.string.log_none)
                    : entry.getUrl();
            String eventText = getString(R.string.log_event_number, index + 1)
                    + "\n" + dateFormat.format(new Date(entry.getTimestamp()))
                    + "\n" + action + " – " + status + "\n"
                    + getString(R.string.log_nfc_id, tagId) + "\n"
                    + getString(R.string.log_url, url);
            logContainer.addView(createLogView(eventText));
        }
    }

    private TextView createLogView(String text) {
        TextView view = new TextView(this);
        view.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        view.setPadding(0, 0, 0, getResources().getDimensionPixelSize(R.dimen.element_spacing));
        view.setTextColor(getColor(R.color.text_secondary));
        view.setTextSize(16);
        view.setText(text);
        return view;
    }

    private String urlFromMessage(NdefMessage message) {
        if (message == null) {
            return "";
        }
        try {
            for (NdefRecord record : message.getRecords()) {
                Uri uri = record.toUri();
                if (uri != null && !uri.toString().isEmpty()) {
                    return uri.toString();
                }
            }
        } catch (RuntimeException ignored) {
        }
        return "";
    }

    private void closeQuietly(Ndef ndef) {
        try {
            ndef.close();
        } catch (IOException | SecurityException ignored) {
        }
    }

    private boolean isEmptyMessage(NdefMessage message) {
        if (message == null) {
            return true;
        }
        for (NdefRecord record : message.getRecords()) {
            if (record.getTnf() != NdefRecord.TNF_EMPTY) {
                return false;
            }
        }
        return true;
    }

    private String formatMessage(NdefMessage message) {
        NdefRecord[] records = message.getRecords();
        StringBuilder result = new StringBuilder(getString(R.string.record_count, records.length));
        for (int index = 0; index < records.length; index++) {
            result.append("\n\n")
                    .append(getString(R.string.record_number, index + 1))
                    .append("\n")
                    .append(describeRecord(records[index]));
        }
        return result.toString();
    }

    private String describeRecord(NdefRecord record) {
        if (record.getTnf() == NdefRecord.TNF_EMPTY) {
            return getString(R.string.record_empty);
        }
        byte[] type = record.getType();
        if (record.getTnf() == NdefRecord.TNF_WELL_KNOWN && type != null) {
            if (Arrays.equals(type, new byte[]{'T'})) {
                return decodeTextRecord(record.getPayload());
            }
            if (Arrays.equals(type, new byte[]{'U'})) {
                return decodeUriRecord(record.getPayload());
            }
        }
        byte[] payload = record.getPayload();
        if (payload.length == 0) {
            return getString(R.string.record_empty);
        }
        return getString(R.string.record_data, toHex(payload));
    }

    private String decodeTextRecord(byte[] payload) {
        if (payload.length == 0) {
            return getString(R.string.record_empty);
        }
        int status = payload[0] & 0xff;
        int offset = 1 + (status & 0x3f);
        if (offset >= payload.length) {
            return getString(R.string.record_empty);
        }
        Charset charset = (status & 0x80) == 0 ? StandardCharsets.UTF_8 : StandardCharsets.UTF_16;
        return new String(payload, offset, payload.length - offset, charset);
    }

    private String decodeUriRecord(byte[] payload) {
        if (payload.length <= 1) {
            return getString(R.string.record_empty);
        }
        String prefix = uriPrefix(payload[0] & 0xff);
        String address = new String(payload, 1, payload.length - 1, StandardCharsets.UTF_8);
        return prefix + address;
    }

    private String uriPrefix(int code) {
        switch (code) {
            case 0x01:
                return "http://www.";
            case 0x02:
                return "http://";
            case 0x03:
                return "https://www.";
            case 0x04:
                return "https://";
            case 0x05:
                return "tel:";
            case 0x06:
                return "mailto:";
            default:
                return "";
        }
    }

    private String hexTagId(Tag tag) {
        byte[] id = tag.getId();
        return id == null ? "" : toHex(id);
    }

    private String toHex(byte[] bytes) {
        StringBuilder result = new StringBuilder(bytes.length * 3);
        for (byte value : bytes) {
            if (result.length() > 0) {
                result.append(' ');
            }
            result.append(String.format(Locale.ROOT, "%02X", value & 0xff));
        }
        return result.toString();
    }
}
