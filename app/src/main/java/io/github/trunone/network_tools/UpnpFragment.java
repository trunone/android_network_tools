package io.github.trunone.network_tools;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class UpnpFragment extends NetworkFragment {

    private static final String STATE_OUTPUT = "upnp_output";

    private TextView tvOutput;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_upnp, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tvOutput = view.findViewById(R.id.tv_upnp_output);
        Button btnDiscover = view.findViewById(R.id.btn_discover_upnp);

        restoreOutput(savedInstanceState, tvOutput, STATE_OUTPUT);
        btnDiscover.setOnClickListener(v -> discover());
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        saveOutput(outState, tvOutput, STATE_OUTPUT);
    }

    private void discover() {
        tvOutput.setText(R.string.upnp_scanning);
        tvOutput.append("\n");
        Context context = getContext();
        final Context appContext = context != null ? context.getApplicationContext() : null;

        cancelTasks();
        runTask(tvOutput, () -> {
            WifiManager.MulticastLock lock = null;
            if (appContext != null) {
                WifiManager wifiManager = (WifiManager) appContext.getSystemService(Context.WIFI_SERVICE);
                if (wifiManager != null) {
                    lock = wifiManager.createMulticastLock("networkToolsSsdp");
                    lock.setReferenceCounted(true);
                    lock.acquire();
                }
            }
            try {
                return NetworkUtils.discoverUpnp(3000);
            } finally {
                if (lock != null) {
                    lock.release();
                }
            }
        });
    }
}
