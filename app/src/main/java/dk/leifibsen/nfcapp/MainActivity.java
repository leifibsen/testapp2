package dk.leifibsen.nfcapp;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.IntentFilter;
import android.nfc.FormatException;
import android.nfc.NdefMessage;
import android.nfc.NdefRecord;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.nfc.tech.Ndef;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private final ExecutorService nfcExecutor = Executors.newSingleThreadExecutor();
    private NfcAdapter nfcAdapter;
    private PendingIntent nfcPendingIntent;
    private IntentFilter[] nfcFilters;
    private Tag currentTag;
    private TextView statusText;
    private TextView dataText;
    private Button readButton;
    private Button eraseButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        statusText = findViewById(R.id.status_text);
        dataText = findViewById(R.id.data_text);
        readButton = findViewById(R.id.read_button);
        eraseButton = findViewById(R.id.erase_button);

        readButton.setOnClickListener(view -> readTag());
        eraseButton.setOnClickListener(view -> eraseTag());

        nfcAdapter = NfcAdapter.getDefaultAdapter(this);
        if (nfcAdapter == null) {
            statusText.setText(R.string.nfc_unavailable);
            readButton.setEnabled(false);
            eraseButton.setEnabled(false);
            return;
        }

        Intent intent = new Intent(this, getClass()).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int pendingIntentFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            pendingIntentFlags |= PendingIntent.FLAG_MUTABLE;
        }
        nfcPendingIntent = PendingIntent.getActivity(this, 0, intent, pendingIntentFlags);
        nfcFilters = new IntentFilter[]{
                new IntentFilter(NfcAdapter.ACTION_NDEF_DISCOVERED),
                new IntentFilter(NfcAdapter.ACTION_TECH_DISCOVERED)
        };
        handleIntent(getIntent());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (nfcAdapter != null) {
            nfcAdapter.enableForegroundDispatch(this, nfcPendingIntent, nfcFilters, null);
        }
    }

    @Override
    protected void onPause() {
        if (nfcAdapter != null) {
            nfcAdapter.disableForegroundDispatch(this);
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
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
            currentTag = discoveredTag;
            dataText.setText("");
            statusText.setText(R.string.tag_ready);
        }
    }

    private void readTag() {
        Tag tag = getCurrentTag();
        if (tag == null) {
            return;
        }
        Ndef ndef = Ndef.get(tag);
        if (ndef == null) {
            statusText.setText(R.string.tag_not_ndef);
            return;
        }
        setOperationInProgress(true);
        statusText.setText(R.string.reading);
        nfcExecutor.execute(() -> {
            try {
                ndef.connect();
                NdefMessage message = ndef.getNdefMessage();
                String result = isEmptyMessage(message)
                        ? getString(R.string.tag_empty)
                        : formatMessage(message);
                runOnUiThread(() -> {
                    dataText.setText(result);
                    statusText.setText(R.string.tag_read);
                });
            } catch (IOException | FormatException | SecurityException exception) {
                showStatusOnUi(R.string.read_failed);
            } finally {
                closeQuietly(ndef);
                runOnUiThread(() -> setOperationInProgress(false));
            }
        });
    }

    private void eraseTag() {
        Tag tag = getCurrentTag();
        if (tag == null) {
            return;
        }
        Ndef ndef = Ndef.get(tag);
        if (ndef == null) {
            statusText.setText(R.string.tag_not_ndef);
            return;
        }
        if (!ndef.isWritable()) {
            statusText.setText(R.string.tag_not_writable);
            return;
        }
        setOperationInProgress(true);
        statusText.setText(R.string.erasing);
        nfcExecutor.execute(() -> {
            try {
                ndef.connect();
                NdefRecord emptyRecord = new NdefRecord(NdefRecord.TNF_EMPTY, null, null, null);
                ndef.writeNdefMessage(new NdefMessage(emptyRecord));
                runOnUiThread(() -> {
                    dataText.setText(R.string.tag_empty);
                    statusText.setText(R.string.tag_erased);
                });
            } catch (IOException | FormatException | IllegalArgumentException | SecurityException exception) {
                showStatusOnUi(R.string.erase_failed);
            } finally {
                closeQuietly(ndef);
                runOnUiThread(() -> setOperationInProgress(false));
            }
        });
    }

    private Tag getCurrentTag() {
        if (currentTag == null && nfcAdapter != null) {
            currentTag = tagFromIntent(getIntent());
        }
        if (currentTag == null) {
            statusText.setText(R.string.no_tag);
        }
        return currentTag;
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

    private void setOperationInProgress(boolean inProgress) {
        boolean enabled = nfcAdapter != null && !inProgress;
        readButton.setEnabled(enabled);
        eraseButton.setEnabled(enabled);
    }

    private void showStatusOnUi(int messageId) {
        runOnUiThread(() -> statusText.setText(messageId));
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
