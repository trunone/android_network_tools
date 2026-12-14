package io.github.trunone.network_tools;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.google.android.material.button.MaterialButtonToggleGroup;

public class TracerouteFragment extends NetworkFragment {

    private static final String STATE_OUTPUT = "traceroute_output";

    private EditText etHost;
    private EditText etMaxHops;
    private EditText etTimeout;
    private MaterialButtonToggleGroup toggleMode;
    private TextView tvOutput;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_traceroute, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        etHost = view.findViewById(R.id.et_trace_host);
        etMaxHops = view.findViewById(R.id.et_trace_hops);
        etTimeout = view.findViewById(R.id.et_trace_timeout);
        toggleMode = view.findViewById(R.id.toggle_trace_mode);
        tvOutput = view.findViewById(R.id.tv_trace_output);
        Button btnRun = view.findViewById(R.id.btn_run_trace);

        restoreOutput(savedInstanceState, tvOutput, STATE_OUTPUT);
        btnRun.setOnClickListener(v -> runTraceroute());
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        saveOutput(outState, tvOutput, STATE_OUTPUT);
    }

    private void runTraceroute() {
        String host = etHost.getText().toString().trim();
        String hopsStr = etMaxHops.getText().toString();
        String timeoutStr = etTimeout.getText().toString();

        int maxHops = 30;
        try {
            maxHops = Integer.parseInt(hopsStr);
        } catch (NumberFormatException e) {
            // default
        }

        int timeout = 1;
        try {
            timeout = Integer.parseInt(timeoutStr);
        } catch (NumberFormatException e) {
            // default
        }

        tvOutput.setText(getString(R.string.tracing, host));
        final int finalMaxHops = maxHops;
        final int finalTimeout = timeout;

        cancelTasks();
        if (toggleMode.getCheckedButtonId() == R.id.btn_trace_udp) {
            long networkHandle = 0L;
            ConnectivityManager manager = (ConnectivityManager) requireContext()
                    .getSystemService(Context.CONNECTIVITY_SERVICE);
            if (manager != null) {
                Network active = manager.getActiveNetwork();
                if (active != null) {
                    networkHandle = active.getNetworkHandle();
                }
            }
            final long finalHandle = networkHandle;
            runTask(tvOutput, () -> NetworkUtils.tracerouteUdp(
                    host, finalMaxHops, finalTimeout, finalHandle));
        } else {
            runTask(tvOutput, () -> NetworkUtils.traceroute(host, finalMaxHops, finalTimeout));
        }
    }
}
