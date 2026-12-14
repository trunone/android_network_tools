package io.github.trunone.network_tools;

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
import com.google.android.material.textfield.TextInputLayout;

public class PingFragment extends NetworkFragment {

    private static final String STATE_OUTPUT = "ping_output";

    private EditText etHost;
    private EditText etCount;
    private EditText etTimeout;
    private EditText etPort;
    private TextInputLayout tilPort;
    private MaterialButtonToggleGroup toggleMode;
    private TextView tvOutput;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_ping, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        etHost = view.findViewById(R.id.et_ping_host);
        etCount = view.findViewById(R.id.et_ping_count);
        etTimeout = view.findViewById(R.id.et_ping_timeout);
        etPort = view.findViewById(R.id.et_ping_port);
        tilPort = view.findViewById(R.id.til_ping_port);
        toggleMode = view.findViewById(R.id.toggle_ping_mode);
        tvOutput = view.findViewById(R.id.tv_ping_output);
        Button btnRun = view.findViewById(R.id.btn_run_ping);

        restoreOutput(savedInstanceState, tvOutput, STATE_OUTPUT);
        toggleMode.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (isChecked) {
                updatePortVisibility();
            }
        });
        updatePortVisibility();
        btnRun.setOnClickListener(v -> runPing());
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        updatePortVisibility();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        saveOutput(outState, tvOutput, STATE_OUTPUT);
    }

    private void updatePortVisibility() {
        if (tilPort == null || toggleMode == null) {
            return;
        }
        boolean tcp = toggleMode.getCheckedButtonId() == R.id.btn_ping_tcp;
        tilPort.setVisibility(tcp ? View.VISIBLE : View.GONE);
    }

    private void runPing() {
        String host = etHost.getText().toString().trim();
        String countStr = etCount.getText().toString();
        String timeoutStr = etTimeout.getText().toString();

        int count = 4;
        try {
            count = Integer.parseInt(countStr);
        } catch (NumberFormatException e) {
            // default
        }

        int timeout = 1;
        try {
            timeout = Integer.parseInt(timeoutStr);
        } catch (NumberFormatException e) {
            // default
        }

        int port = 443;
        try {
            port = Integer.parseInt(etPort.getText().toString());
        } catch (NumberFormatException e) {
            // default
        }

        tvOutput.setText(getString(R.string.pinging, host));
        final int finalCount = count;
        final int finalTimeout = timeout;
        final int finalPort = port;
        final int mode = toggleMode.getCheckedButtonId();

        cancelTasks();
        if (mode == R.id.btn_ping_tcp) {
            runTask(tvOutput, () -> NetworkUtils.pingTcp(host, finalPort, finalCount, finalTimeout * 1000));
        } else if (mode == R.id.btn_ping_http) {
            runTask(tvOutput, () -> NetworkUtils.pingHttp(host, finalCount, finalTimeout));
        } else {
            runTask(tvOutput, () -> NetworkUtils.ping(host, finalCount, finalTimeout));
        }
    }
}
