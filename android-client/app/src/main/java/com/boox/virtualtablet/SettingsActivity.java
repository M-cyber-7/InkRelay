package com.boox.virtualtablet;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.PopupMenu;
import android.widget.RadioGroup;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;

public class SettingsActivity extends Activity {
    private static final String PREFS_NAME = "VirtualTabletPrefs";
    private static final String KEY_HOST_IP = "host_ip";
    private static final String KEY_PORT = "port";
    private static final String KEY_MODE = "mode";
    private static final String KEY_RECENT_WIFI_HOSTS = "recent_wifi_hosts";
    private static final String WIFI_TEMPLATE = "192.168.1.X";
    private static final String USB_HOST_LABEL = "127.0.0.1 (Auto)";
    private static final int HISTORY_LIMIT = 10;

    private SharedPreferences prefs;
    private RadioGroup radioGroupMode;
    private EditText editHostIp;
    private EditText editPort;
    private Button recentWifiHosts;
    private List<String> wifiHistory;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        radioGroupMode = findViewById(R.id.radioGroupMode);
        editHostIp = findViewById(R.id.editHostIp);
        editPort = findViewById(R.id.editPort);
        recentWifiHosts = findViewById(R.id.btnRecentWifiHosts);
        Button btnSave = findViewById(R.id.btnSave);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String savedHost = prefs.getString(KEY_HOST_IP, "");
        wifiHistory = loadWifiHistory(savedHost);
        boolean usb = "tcp".equals(prefs.getString(KEY_MODE, "udp"));
        radioGroupMode.check(usb ? R.id.radioTcp : R.id.radioUdp);
        showMode(usb, isWifiHistoryEntry(savedHost) ? savedHost : WIFI_TEMPLATE);
        editPort.setText(String.valueOf(prefs.getInt(KEY_PORT, 9999)));

        radioGroupMode.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.radioTcp || checkedId == R.id.radioUdp) {
                showMode(checkedId == R.id.radioTcp, WIFI_TEMPLATE);
            }
        });
        recentWifiHosts.setOnClickListener(view -> showWifiHistory());
        btnSave.setOnClickListener(view -> saveSettings());
    }

    private void showMode(boolean usb, String wifiHost) {
        editHostIp.setEnabled(!usb);
        editHostIp.setText(usb ? USB_HOST_LABEL : wifiHost);
        if (!usb) {
            int end = wifiHost.length();
            editHostIp.setSelection(WIFI_TEMPLATE.equals(wifiHost) ? end - 1 : end, end);
        }
        recentWifiHosts.setVisibility(usb || wifiHistory.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void showWifiHistory() {
        PopupMenu menu = new PopupMenu(this, recentWifiHosts);
        for (String address : wifiHistory) {
            menu.getMenu().add(address);
        }
        menu.setOnMenuItemClickListener(item -> {
            editHostIp.setText(item.getTitle());
            editHostIp.setSelection(editHostIp.length());
            return true;
        });
        menu.show();
    }

    private List<String> loadWifiHistory(String savedHost) {
        List<String> addresses = new ArrayList<>();
        try {
            JSONArray stored = new JSONArray(prefs.getString(KEY_RECENT_WIFI_HOSTS, "[]"));
            for (int index = 0; index < stored.length() && addresses.size() < HISTORY_LIMIT; index++) {
                String address = stored.optString(index, "");
                if (isWifiHistoryEntry(address) && !addresses.contains(address)) {
                    addresses.add(address);
                }
            }
        } catch (JSONException ignored) {
            // A malformed history can be replaced on the next save.
        }

        // Seed the list from settings saved before history was introduced.
        if (addresses.isEmpty() && isWifiHistoryEntry(savedHost)) {
            addresses.add(savedHost);
        }
        return addresses;
    }

    private static boolean isWifiHistoryEntry(String address) {
        return !address.trim().isEmpty() && !WIFI_TEMPLATE.equalsIgnoreCase(address)
                && !"127.0.0.1".equals(address) && !USB_HOST_LABEL.equals(address);
    }

    private void saveSettings() {
        boolean usb = radioGroupMode.getCheckedRadioButtonId() == R.id.radioTcp;
        String address = editHostIp.getText().toString().trim();
        if (!usb && (address.isEmpty() || WIFI_TEMPLATE.equalsIgnoreCase(address))) {
            editHostIp.setError("Enter the host IP address shown in InkRelay");
            editHostIp.requestFocus();
            return;
        }

        int port;
        try {
            port = Integer.parseInt(editPort.getText().toString().trim());
            if (port < 1 || port > 65535) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Please enter a valid port (1-65535)", Toast.LENGTH_SHORT).show();
            return;
        }

        SharedPreferences.Editor editor = prefs.edit().putString(KEY_MODE, usb ? "tcp" : "udp")
                .putInt(KEY_PORT, port);
        if (!usb) {
            editor.putString(KEY_HOST_IP, address);
            if (isWifiHistoryEntry(address)) {
                wifiHistory.remove(address);
                wifiHistory.add(0, address);
                if (wifiHistory.size() > HISTORY_LIMIT) {
                    wifiHistory.remove(HISTORY_LIMIT);
                }
                editor.putString(KEY_RECENT_WIFI_HOSTS, new JSONArray(wifiHistory).toString());
            }
        }
        editor.apply();

        Toast.makeText(this, "Settings saved. Returning to tablet mode.", Toast.LENGTH_SHORT).show();
        finish();
    }
}
