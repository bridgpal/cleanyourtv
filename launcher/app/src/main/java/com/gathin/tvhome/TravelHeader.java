package com.gathin.tvhome;

import android.app.Activity;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.TextClock;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Objects;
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
    private Network network;
    private long next;
    private int generation;
    private static final long MINUTE = 60_000L;
    private static final long FRESH = 30 * MINUTE;
    private final int boot;

    TravelHeader(Activity activity, Consumer<ZoneId> zoneChanged) {
        this.zoneChanged = zoneChanged;
        connectivity = activity.getSystemService(ConnectivityManager.class);
        prefs = activity.getSharedPreferences("travel", 0);
        boot = android.provider.Settings.Global.getInt(activity.getContentResolver(),
                android.provider.Settings.Global.BOOT_COUNT, -1);
        clocks = new TextClock[]{activity.findViewById(R.id.clock),
                activity.findViewById(R.id.ampm), activity.findViewById(R.id.date)};
        weather = activity.findViewById(R.id.travelWeather);
    }

    void start() {
        active = true;
        applyZone(ZoneId.of(prefs.getString("zone", ZoneId.systemDefault().getId())));
        refresh();
    }

    void stop() {
        active = false;
        main.removeCallbacks(refreshTask);
    }

    private void applyZone(ZoneId zone) {
        for (TextClock clock : clocks) clock.setTimeZone(zone.getId());
        zoneChanged.accept(zone);
    }

    static boolean fresh(int boot, int savedBoot, long network, long savedNetwork, long now, long until) {
        return boot >= 0 && boot == savedBoot && network == savedNetwork && until > now;
    }

    void refresh() {
        if (!active) return;
        main.removeCallbacks(refreshTask);
        Network current = connectivity.getActiveNetwork();
        if (!Objects.equals(current, network)) {
            network = current;
            generation++;
            next = 0;
            weather.setVisibility(View.GONE);
            // Network handles can be reused after a reboot. Cache only the displayed
            // conditions, never the response body, public IP or coordinates.
            long until = prefs.getLong("until", 0);
            if (current != null && fresh(boot, prefs.getInt("boot", -1), current.getNetworkHandle(),
                    prefs.getLong("network", 0), SystemClock.elapsedRealtime(), until)) {
                next = until;
                weather.setText(prefs.getString("conditions", ""));
                weather.setVisibility(View.VISIBLE);
            }
        }
        if (current == null) return;
        long wait = next - SystemClock.elapsedRealtime();
        if (wait > 0) {
            main.postDelayed(refreshTask, wait);
            return;
        }
        int request = ++generation;
        next = SystemClock.elapsedRealtime() + MINUTE;
        new Thread(() -> fetch(current, request), "TravelHeader").start();
    }

    private void fetch(Network source, int request) {
        String line = "";
        try {
            JSONObject place = get(source, "https://ipwho.is/?fields=success,latitude,longitude,timezone.id");
            if (!place.getBoolean("success")) throw new java.io.IOException();
            ZoneId zone = ZoneId.of(place.getJSONObject("timezone").getString("id"));
            main.post(() -> {
                if (request != generation || !source.equals(connectivity.getActiveNetwork())) return;
                prefs.edit().putString("zone", zone.getId()).apply();
                applyZone(zone);
            });
            String url = String.format(Locale.US, "https://api.open-meteo.com/v1/forecast"
                    + "?latitude=%.2f&longitude=%.2f&current=temperature_2m,weather_code&temperature_unit=fahrenheit",
                    place.getDouble("latitude"), place.getDouble("longitude"));
            JSONObject conditions = get(source, url).getJSONObject("current");
            line = Math.round(conditions.getDouble("temperature_2m")) + "°F  ·  "
                    + description(conditions.getInt("weather_code"));
        } catch (Exception failure) {
            android.util.Log.w("TravelHeader", "Conditions unavailable: " + failure.getClass().getSimpleName());
        }
        String result = line;
        main.post(() -> {
            if (request != generation || !source.equals(connectivity.getActiveNetwork())) return;
            weather.setText(result);
            weather.setVisibility(result.isEmpty() ? View.GONE : View.VISIBLE);
            next = SystemClock.elapsedRealtime() + (result.isEmpty() ? 2 * MINUTE : FRESH);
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
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                connection.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder body = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) body.append(line);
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
