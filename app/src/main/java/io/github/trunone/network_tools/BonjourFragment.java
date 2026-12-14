package io.github.trunone.network_tools;

import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class BonjourFragment extends NetworkFragment {

    private static final String STATE_OUTPUT = "bonjour_output";

    private static final String[] SERVICE_TYPES = {
            "_http._tcp",
            "_https._tcp",
            "_ipp._tcp",
            "_ipps._tcp",
            "_printer._tcp",
            "_googlecast._tcp",
            "_airplay._tcp",
            "_raop._tcp",
            "_smb._tcp",
            "_ssh._tcp",
            "_workstation._tcp",
            "_afpovertcp._tcp"
    };

    private TextView tvOutput;
    private Button btnToggle;
    private NsdManager nsdManager;
    private final List<NsdManager.DiscoveryListener> listeners = new ArrayList<>();
    private final Set<String> seen = new HashSet<>();
    private boolean discovering;
    private int found;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable autoStop = () -> {
        if (discovering) {
            stopDiscovery(true);
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_bonjour, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tvOutput = view.findViewById(R.id.tv_bonjour_output);
        btnToggle = view.findViewById(R.id.btn_discover_bonjour);

        restoreOutput(savedInstanceState, tvOutput, STATE_OUTPUT);
        updateButton();
        btnToggle.setOnClickListener(v -> {
            if (discovering) {
                stopDiscovery(true);
            } else {
                startDiscovery();
            }
        });
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        saveOutput(outState, tvOutput, STATE_OUTPUT);
    }

    private void updateButton() {
        if (btnToggle != null) {
            btnToggle.setText(discovering ? R.string.stop_discovery : R.string.discover_bonjour);
        }
    }

    private void startDiscovery() {
        Context context = getContext();
        if (context == null) {
            return;
        }
        nsdManager = (NsdManager) context.getApplicationContext()
                .getSystemService(Context.NSD_SERVICE);
        if (nsdManager == null) {
            tvOutput.setText(R.string.bonjour_unavailable);
            return;
        }

        discovering = true;
        found = 0;
        seen.clear();
        listeners.clear();
        updateButton();
        tvOutput.setText(R.string.bonjour_scanning);
        tvOutput.append("\n\n");
        handler.removeCallbacks(autoStop);
        handler.postDelayed(autoStop, 10_000L);

        for (String type : SERVICE_TYPES) {
            NsdManager.DiscoveryListener listener = new NsdManager.DiscoveryListener() {
                @Override
                public void onDiscoveryStarted(String serviceType) {
                }

                @Override
                public void onServiceFound(NsdServiceInfo serviceInfo) {
                    handleService(serviceInfo, type);
                }

                @Override
                public void onServiceLost(NsdServiceInfo serviceInfo) {
                }

                @Override
                public void onDiscoveryStopped(String serviceType) {
                }

                @Override
                public void onStartDiscoveryFailed(String serviceType, int errorCode) {
                    appendServiceLine("Discovery failed for " + serviceType + " (error " + errorCode + ")\n");
                }

                @Override
                public void onStopDiscoveryFailed(String serviceType, int errorCode) {
                }
            };
            listeners.add(listener);
            try {
                nsdManager.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener);
            } catch (Exception e) {
                appendServiceLine("Discovery failed for " + type + ": " + e.getMessage() + "\n");
            }
        }
    }

    private void handleService(NsdServiceInfo serviceInfo, String requestedType) {
        String type = serviceInfo.getServiceType() != null
                ? serviceInfo.getServiceType()
                : requestedType;
        String key = type + "|" + serviceInfo.getServiceName();
        if (!seen.add(key)) {
            return;
        }
        found++;
        appendServiceLine(type + "  " + serviceInfo.getServiceName() + "\n");

        NsdManager manager = nsdManager;
        if (manager == null) {
            return;
        }
        try {
            manager.resolveService(serviceInfo, new NsdManager.ResolveListener() {
                @Override
                public void onResolveFailed(NsdServiceInfo info, int errorCode) {
                    // The service is already listed; resolution is best effort.
                }

                @Override
                public void onServiceResolved(NsdServiceInfo info) {
                    String host = info.getHost() != null
                            ? info.getHost().getHostAddress()
                            : "unknown";
                    appendServiceLine("    " + host + ":" + info.getPort() + "\n");
                }
            });
        } catch (Exception ignored) {
            // Resolution can race with stopping discovery.
        }
    }

    private void appendServiceLine(String line) {
        if (!isAdded() || tvOutput == null) {
            return;
        }
        appendOutput(tvOutput, line);
    }

    private void stopDiscovery(boolean userInitiated) {
        handler.removeCallbacks(autoStop);
        discovering = false;
        updateButton();
        NsdManager manager = nsdManager;
        if (manager != null) {
            for (NsdManager.DiscoveryListener listener : listeners) {
                try {
                    manager.stopServiceDiscovery(listener);
                } catch (Exception ignored) {
                    // Listener was not registered or discovery already stopped.
                }
            }
        }
        listeners.clear();
        nsdManager = null;
        if (userInitiated && found == 0 && tvOutput != null) {
            appendOutput(tvOutput, getString(R.string.bonjour_none) + "\n");
        }
    }

    @Override
    public void onDestroyView() {
        stopDiscovery(false);
        super.onDestroyView();
    }
}
