package com.gathin.tvhome;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayDeque;

/**
 * Tells Home Assistant what happens on screen, as a {@code lumax_event} that automations can react to: a tile
 * pressed, or an app opened or closed on the Streamer or on the linked TV. Without Home Assistant nothing is sent.
 *
 * <p>Events get their own connection, since Home's closes while another app is in front. It closes again after
 * a quiet half minute. The Luma Home integration fires the event for any user; without it, Home Assistant's own
 * {@code fire_event} is tried, which needs an admin's token.
 */
final class LumaEvents {
    private static final String TAG = "LumaEvents";
    static final String EVENT = "lumax_event";
    static final String TILE_PRESSED = "tile_pressed", APP_OPENED = "app_opened", APP_CLOSED = "app_closed";
    static final String STREAMER = "streamer", TV = "tv";
    private static final int MAX_QUEUED = 20, MAX_TEXT = 200;
    private static final long IDLE_MS = 30_000;
    private static LumaEvents instance;

    private final Context context;
    private final LumaPreferences credentials;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LumaSocket socket = new LumaSocket();
    private final ArrayDeque<JSONObject> queue = new ArrayDeque<>();
    private final Runnable idle;
    private boolean connecting;

    static synchronized LumaEvents get(Context context) {
        if (instance == null) instance = new LumaEvents(context.getApplicationContext());
        return instance;
    }

    private LumaEvents(Context context) {
        this.context = context;
        this.credentials = new LumaPreferences(context.getSharedPreferences("lumax", Context.MODE_PRIVATE));
        this.idle = socket::close;
    }

    /** Home Assistant is set up in LumaX, so events have somewhere to go. */
    static boolean wanted(Context context) {
        return get(context).configured();
    }

    private boolean configured() {
        JSONObject settings = settings();
        return !settings.optString("url").isEmpty() && !settings.optString("token").isEmpty();
    }

    private JSONObject settings() {
        try {
            return new JSONObject(credentials.get());
        } catch (JSONException e) {
            return new JSONObject();
        }
    }

    /** Sends one event; from any thread. */
    void send(String action, String where, String id, String name) {
        main.post(() -> {
            JSONObject data = data(action, where, id, name, LumaLink.deviceName(context));
            if (data == null) return;
            if (queue.size() >= MAX_QUEUED) queue.poll();
            queue.add(data);
            flush();
        });
    }

    /** A tile's id for automations: the Android package, or the LumaX tile key ("app.netflix", "input1",
     *  "soundbar.HDMI_IN1") without its internal prefix. */
    static String tileId(String pkg) {
        return pkg != null && pkg.startsWith(LumaHome.REMOTE) ? pkg.substring(LumaHome.REMOTE.length()) : pkg;
    }

    /** The event's data, or null when there is nothing to name. */
    static JSONObject data(String action, String where, String id, String name, String device) {
        if (action == null || action.isEmpty() || id == null || id.isEmpty()) return null;
        return LumaSocket.json("action", action, "where", where == null ? STREAMER : where, "id", clip(id),
                "name", clip(name), "device", clip(device));
    }

    private static String clip(String text) {
        if (text == null) return "";
        return text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT) : text;
    }

    private void flush() {
        if (socket.isReady()) {
            while (!queue.isEmpty()) fire(queue.poll());
            main.removeCallbacks(idle);
            main.postDelayed(idle, IDLE_MS);
            return;
        }
        if (connecting) return;
        JSONObject settings = settings();
        String url = settings.optString("url"), token = settings.optString("token");
        if (url.isEmpty() || token.isEmpty()) { queue.clear(); return; }
        connecting = true;
        socket.open(url, token, () -> { connecting = false; flush(); }, why -> {
            connecting = false;
            queue.clear();
            Log.d(TAG, "not sent: " + why);
        });
    }

    private void fire(JSONObject data) {
        socket.request("luma_home/lumax/event", message(data), result -> {
            if (result != null) return;
            socket.request("fire_event", LumaSocket.json("event_type", EVENT, "event_data", copy(data)), plain -> {
                if (plain == null) Log.d(TAG, "Home Assistant refused " + data.optString("action"));
            });
        });
    }

    /** The integration's message: "id" numbers websocket messages, so the tile or app goes as "item". */
    static JSONObject message(JSONObject data) {
        JSONObject out = copy(data);
        out.remove("id");
        LumaSocket.put(out, "item", data.optString("id"));
        return out;
    }

    private static JSONObject copy(JSONObject data) {
        try {
            return new JSONObject(data.toString());
        } catch (JSONException e) {
            return new JSONObject();
        }
    }
}
