package dk.leifibsen.nfcapp;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class EventLog {
    enum Action {
        READ,
        ERASE
    }

    static final class Entry {
        private final long timestamp;
        private final Action action;
        private final boolean success;
        private final String tagId;
        private final String url;

        Entry(long timestamp, Action action, boolean success, String tagId, String url) {
            this.timestamp = timestamp;
            this.action = action;
            this.success = success;
            this.tagId = tagId;
            this.url = url;
        }

        long getTimestamp() {
            return timestamp;
        }

        Action getAction() {
            return action;
        }

        boolean isSuccess() {
            return success;
        }

        String getTagId() {
            return tagId;
        }

        String getUrl() {
            return url;
        }
    }

    private static final String PREFERENCES_NAME = "nfc_event_log";
    private static final String KEY_EVENTS = "events";
    private static final int MAX_EVENTS = 10;
    private static final Object LOCK = new Object();

    private final SharedPreferences preferences;

    EventLog(Context context) {
        preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE);
    }

    void add(Action action, boolean success, String tagId, String url) {
        synchronized (LOCK) {
            JSONArray events = loadEvents();
            try {
                JSONObject event = new JSONObject();
                event.put("time", System.currentTimeMillis());
                event.put("action", action.name());
                event.put("success", success);
                event.put("tagId", tagId == null ? "" : tagId);
                event.put("url", url == null ? "" : url);
                JSONArray updatedEvents = new JSONArray();
                updatedEvents.put(event);
                for (int index = 0; index < events.length(); index++) {
                    updatedEvents.put(events.opt(index));
                }
                trim(updatedEvents);
                save(updatedEvents);
            } catch (JSONException ignored) {
            }
        }
    }

    List<Entry> getEntries() {
        synchronized (LOCK) {
            return readEntries(loadEvents());
        }
    }

    private JSONArray loadEvents() {
        try {
            return new JSONArray(preferences.getString(KEY_EVENTS, "[]"));
        } catch (JSONException exception) {
            return new JSONArray();
        }
    }

    private List<Entry> readEntries(JSONArray events) {
        List<Entry> result = new ArrayList<>();
        for (int index = 0; index < events.length(); index++) {
            JSONObject object = events.optJSONObject(index);
            if (object == null) {
                continue;
            }
            String actionName = object.optString("action");
            Action action;
            try {
                action = Action.valueOf(actionName);
            } catch (IllegalArgumentException exception) {
                continue;
            }
            result.add(new Entry(
                    object.optLong("time"),
                    action,
                    object.optBoolean("success"),
                    object.optString("tagId"),
                    object.optString("url")));
        }
        return result;
    }

    private void trim(JSONArray events) {
        while (events.length() > MAX_EVENTS) {
            events.remove(events.length() - 1);
        }
    }

    private void save(JSONArray events) {
        preferences.edit().putString(KEY_EVENTS, events.toString()).commit();
    }
}
