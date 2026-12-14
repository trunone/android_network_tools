package io.github.trunone.network_tools;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class WifiFragment extends NetworkFragment {

    private static final String STATE_OUTPUT = "wifi_output";

    private TextView tvOutput;
    private ActivityResultLauncher<String[]> permissionLauncher;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        permissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(),
                result -> {
                    boolean granted = true;
                    for (Boolean value : result.values()) {
                        if (!value) {
                            granted = false;
                            break;
                        }
                    }
                    if (granted) {
                        scanWifi();
                    } else if (tvOutput != null) {
                        tvOutput.setText(R.string.wifi_permission_required);
                    }
                });
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_wifi, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tvOutput = view.findViewById(R.id.tv_wifi_output);
        Button btnScan = view.findViewById(R.id.btn_scan_wifi);

        restoreOutput(savedInstanceState, tvOutput, STATE_OUTPUT);
        btnScan.setOnClickListener(v -> requestOrScan());
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        saveOutput(outState, tvOutput, STATE_OUTPUT);
    }

    private void requestOrScan() {
        List<String> missing = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            // Android 12+ requires requesting coarse and fine location together.
            missing.add(Manifest.permission.ACCESS_COARSE_LOCATION);
            missing.add(Manifest.permission.ACCESS_FINE_LOCATION);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.NEARBY_WIFI_DEVICES)
                != PackageManager.PERMISSION_GRANTED) {
            missing.add(Manifest.permission.NEARBY_WIFI_DEVICES);
        }
        if (!missing.isEmpty()) {
            permissionLauncher.launch(missing.toArray(new String[0]));
            return;
        }
        scanWifi();
    }

    private void scanWifi() {
        tvOutput.setText(R.string.wifi_scanning);
        Context context = getContext();
        final Context appContext = context != null ? context.getApplicationContext() : null;

        cancelTasks();
        runTask(tvOutput, () -> {
            if (appContext == null) {
                return "Context is unavailable.";
            }
            WifiManager wifiManager = (WifiManager) appContext.getSystemService(Context.WIFI_SERVICE);
            if (wifiManager == null) {
                return "Wi-Fi management is not available on this device.";
            }
            if (!wifiManager.isWifiEnabled()) {
                return "Wi-Fi is disabled. Turn Wi-Fi on and try again.";
            }

            LocationManager locationManager =
                    (LocationManager) appContext.getSystemService(Context.LOCATION_SERVICE);
            if (locationManager != null) {
                boolean locationEnabled;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    locationEnabled = locationManager.isLocationEnabled();
                } else {
                    locationEnabled = android.provider.Settings.Secure.getInt(
                            appContext.getContentResolver(),
                            android.provider.Settings.Secure.LOCATION_MODE,
                            android.provider.Settings.Secure.LOCATION_MODE_OFF)
                            != android.provider.Settings.Secure.LOCATION_MODE_OFF;
                }
                if (!locationEnabled) {
                    return "Location services are off. Android requires them for Wi-Fi scans.";
                }
            }

            boolean started = wifiManager.startScan();
            try {
                Thread.sleep(1500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return "Scan stopped.";
            }

            StringBuilder sb = new StringBuilder();
            WifiInfo info = wifiManager.getConnectionInfo();
            if (info != null) {
                sb.append("Current connection\n");
                sb.append("  SSID:       ").append(cleanSsid(info.getSSID())).append("\n");
                sb.append("  BSSID:      ").append(info.getBSSID()).append("\n");
                sb.append("  Signal:     ").append(info.getRssi()).append(" dBm\n");
                sb.append("  Link speed: ").append(info.getLinkSpeed()).append(" Mbps\n");
                sb.append("  Frequency:  ").append(info.getFrequency()).append(" MHz\n\n");
            }

            List<ScanResult> results;
            try {
                results = wifiManager.getScanResults();
            } catch (SecurityException e) {
                return "Android denied the Wi-Fi scan. Check the location permission.";
            }
            if (results == null) {
                results = new ArrayList<>();
            }
            results.sort((a, b) -> Integer.compare(b.level, a.level));

            long newestScan = 0;
            for (ScanResult result : results) {
                newestScan = Math.max(newestScan, result.timestamp);
            }
            if (newestScan > 0) {
                long ageSeconds = Math.max(0,
                        (SystemClock.elapsedRealtime() - newestScan) / 1000L);
                sb.append("Scan age: ").append(ageSeconds).append(" s\n");
            }
            sb.append("Visible networks (").append(results.size()).append(")\n\n");
            int shown = 0;
            for (ScanResult result : results) {
                if (shown >= 40) {
                    sb.append("… ").append(results.size() - shown).append(" more network(s)\n");
                    break;
                }
                String ssid = result.SSID == null || result.SSID.isEmpty()
                        ? "<hidden>"
                        : result.SSID;
                sb.append(ssid).append("\n");
                sb.append("  BSSID:     ").append(result.BSSID).append("\n");
                sb.append("  Signal:    ").append(result.level).append(" dBm\n");
                sb.append("  Frequency: ").append(result.frequency).append(" MHz (channel ")
                  .append(channelForFrequency(result.frequency)).append(")\n");
                sb.append("  Security:  ").append(result.capabilities).append("\n\n");
                shown++;
            }
            if (results.isEmpty()) {
                sb.append("No networks returned. Android may have throttled the scan; try again in a few seconds.\n");
            }
            if (!started) {
                sb.append("\nNote: the system refused a new scan; results may be cached.\n");
            }
            return sb.toString();
        });
    }

    private static String cleanSsid(String ssid) {
        if (ssid == null) {
            return "<unknown>";
        }
        return ssid.replace("\"", "");
    }

    private static String channelForFrequency(int frequency) {
        if (frequency >= 2412 && frequency <= 2484) {
            return String.valueOf((frequency - 2407) / 5);
        }
        if (frequency >= 5000) {
            return String.valueOf((frequency - 5000) / 5);
        }
        return "?";
    }
}
