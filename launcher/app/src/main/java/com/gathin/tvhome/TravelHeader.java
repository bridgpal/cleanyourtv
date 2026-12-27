package com.gathin.tvhome;

import android.app.Activity;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.TextClock;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Locale;
import java.util.TimeZone;
import java.util.function.Consumer;

/** Personal Home only. The system zone and clock are never changed. */
final class TravelHeader {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ConnectivityManager connectivity;
    private final TextClock[] clocks;
    private final TextView weather;
    private final SharedPreferences prefs;
    private final Consumer<ZoneId> zoneChanged;
    private final Runnable refreshTask = this::refresh;
    private boolean active;
    private final TravelState state = new TravelState();
    private boolean firstCheck = true;
    private boolean clockSynced;
    private ZoneId zone;
    private final int boot;

    TravelHeader(Activity activity, Consumer<ZoneId> zoneChanged) {
        this.zoneChanged = zoneChanged;
        connectivity = activity.getApplicationContext().getSystemService(ConnectivityManager.class);
        prefs = activity.getSharedPreferences("travel", 0);
        boot = android.provider.Settings.Global.getInt(activity.getContentResolver(),
                android.provider.Settings.Global.BOOT_COUNT, -1);
        clocks = new TextClock[]{activity.findViewById(R.id.clock),
                activity.findViewById(R.id.ampm), activity.findViewById(R.id.date)};
        weather = activity.findViewById(R.id.travelWeather);
    }

    void start() {
        active = true;
        ZoneId fallback = ZoneId.systemDefault();
        try {
            applyZone(ZoneId.of(prefs.getString("zone", fallback.getId())));
        } catch (DateTimeException invalidZone) {
            applyZone(fallback);
        }
        clockSynced = clockMatchesNetwork();
        refresh();
    }

    void stop() {
        active = false;
        state.cancel();
        main.removeCallbacks(refreshTask);
    }

    private void applyZone(ZoneId zone) {
        this.zone = zone;
        for (TextClock clock : clocks) clock.setTimeZone(zone.getId());
        zoneChanged.accept(zone);
    }

    static boolean fresh(int boot, int savedBoot, long network, long savedNetwork, long now, long until) {
        return boot >= 0 && boot == savedBoot && network == savedNetwork && until > now;
    }

    // Android 13+ exposes its last network sync without making another network request.
    private static boolean clockMatchesNetwork() {
        if (Build.VERSION.SDK_INT < 33) return true;
        try {
            long time = SystemClock.currentNetworkTimeClock().millis();
            return Math.abs(time - System.currentTimeMillis()) < 60_000;
        } catch (DateTimeException unavailable) {
            return false;
        }
    }

    void onClockChanged() {
        state.clockChanged();
        if (!active) return;
        clockSynced = clockMatchesNetwork();
        refresh();
    }

    private static boolean has(NetworkCapabilities caps, int capability) {
        return caps != null && caps.hasCapability(capability);
    }

    private TravelState.Link connection(Network current) {
        NetworkCapabilities caps = current == null ? null : connectivity.getNetworkCapabilities(current);
        boolean online = has(caps, NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        boolean portal = has(caps, NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL);
        // A hotel network can be waiting for login before it becomes the default route.
        if (!online && !portal) {
            for (Network candidate : connectivity.getAllNetworks()) {
                NetworkCapabilities other = connectivity.getNetworkCapabilities(candidate);
                if (has(other, NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)
                        && other.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    portal = true;
                    break;
                }
            }
        }
        return TravelState.classify(online, portal);
    }

    void refresh() {
        if (!active && firstCheck) return;
        main.removeCallbacks(refreshTask);
        Network current = connectivity.getActiveNetwork();
        TravelState.Link link = connection(current);
        long handle = current == null ? 0 : current.getNetworkHandle();
        long now = SystemClock.elapsedRealtime();
        if (state.observe(handle, link, now)) {
            long until = prefs.getLong("until", 0);
            if (firstCheck && link == TravelState.Link.ONLINE && fresh(boot, prefs.getInt("boot", -1),
                    handle, prefs.getLong("network", 0), now, until)) {
                state.restore(prefs.getString("conditions", ""), until);
            } else if (until != 0) {
                // Never restore a pre-login forecast after a portal or an interrupted connection.
                prefs.edit().remove("until").remove("conditions").remove("network").apply();
            }
            firstCheck = false;
        }
        if (!active) return;
        render(now);
        long wait = state.waitMillis(now);
        if (wait > 0) main.postDelayed(refreshTask, wait);
        if (wait == 0 && current != null) {
            int request = state.begin();
            new Thread(() -> fetch(current, request), "TravelHeader").start();
        }
    }

    private void render(long now) {
        TimeZone tz = TimeZone.getTimeZone(zone);
        String label = tz.getDisplayName(tz.inDaylightTime(new java.util.Date()), TimeZone.SHORT, Locale.US);
        String line = state.line(now, clockSynced, label);
        weather.setText(line);
        weather.setVisibility(line.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private boolean accept(Network source, int request) {
        if (!active || !state.pending(request)) return false;
        if (source.equals(connectivity.getActiveNetwork()) && connection(source) == TravelState.Link.ONLINE)
            return true;
        state.cancel();
        refresh();
        return false;
    }

    private void fetch(Network source, int request) {
        String line = "";
        try {
            JSONObject place = get(source, "https://ipwho.is/?fields=success,latitude,longitude,timezone.id");
            if (!place.getBoolean("success")) throw new java.io.IOException();
            ZoneId zone = ZoneId.of(place.getJSONObject("timezone").getString("id"));
            main.post(() -> {
                if (!accept(source, request)) return;
                prefs.edit().putString("zone", zone.getId()).apply();
                applyZone(zone);
                state.confirmZone();
                render(SystemClock.elapsedRealtime());
            });
            String url = String.format(Locale.US, "https://api.open-meteo.com/v1/forecast"
                    + "?latitude=%.2f&longitude=%.2f&current=temperature_2m,weather_code&temperature_unit=fahrenheit",
                    place.getDouble("latitude"), place.getDouble("longitude"));
            if (!state.pending(request)) return;
            JSONObject conditions = get(source, url).getJSONObject("current");
            line = Math.round(conditions.getDouble("temperature_2m")) + "°F  ·  "
                    + description(conditions.getInt("weather_code"));
        } catch (Exception failure) {
            android.util.Log.w("TravelHeader", "Conditions unavailable: " + failure.getClass().getSimpleName());
        }
        String result = line;
        main.post(() -> {
            if (!accept(source, request)) return;
            if (!clockSynced) clockSynced = clockMatchesNetwork();
            long next = state.finish(result, SystemClock.elapsedRealtime());
            if (!result.isEmpty()) prefs.edit().putString("conditions", result)
                    .putInt("boot", boot).putLong("network", source.getNetworkHandle())
                    .putLong("until", next).apply();
            refresh();
        });
    }

    private static JSONObject get(Network network, String url) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) network.openConnection(new URL(url));
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(7000);
        connection.setUseCaches(false);
        connection.setInstanceFollowRedirects(false);
        try (InputStreamReader reader = new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)) {
            if (connection.getResponseCode() != 200) throw new java.io.IOException();
            StringBuilder body = new StringBuilder();
            char[] buffer = new char[1024];
            int count;
            while ((count = reader.read(buffer)) != -1) {
                if (body.length() + count > 32_768) throw new java.io.IOException();
                body.append(buffer, 0, count);
            }
            return new JSONObject(body.toString());
        } finally {
            connection.disconnect();
        }
    }

    static String description(int code) {
        if (code == 0) return "Clear";
        if (code == 1) return "Mostly clear";
        if (code == 2) return "Partly cloudy";
        if (code == 3) return "Overcast";
        if (code == 45 || code == 48) return "Fog";
        if (code == 56 || code == 57 || code == 66 || code == 67) return "Freezing rain";
        if (code >= 51 && code <= 55) return "Drizzle";
        if (code >= 61 && code <= 65) return "Rain";
        if (code >= 80 && code <= 82) return "Showers";
        if (code >= 95) return "Thunderstorms";
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return "Snow";
        return "Outside";
    }
}
