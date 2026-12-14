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
import com.google.android.material.checkbox.MaterialCheckBox;

public class IperfFragment extends NetworkFragment {

    private static final String STATE_OUTPUT = "iperf_output";

    private EditText etHost;
    private EditText etPort;
    private EditText etDuration;
    private EditText etStreams;
    private MaterialButtonToggleGroup toggleMode;
    private MaterialCheckBox cbReverse;
    private TextView tvOutput;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_iperf, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        etHost = view.findViewById(R.id.et_iperf_host);
        etPort = view.findViewById(R.id.et_iperf_port);
        etDuration = view.findViewById(R.id.et_iperf_duration);
        etStreams = view.findViewById(R.id.et_iperf_streams);
        toggleMode = view.findViewById(R.id.toggle_iperf_mode);
        cbReverse = view.findViewById(R.id.cb_iperf_reverse);
        tvOutput = view.findViewById(R.id.tv_iperf_output);
        Button btnRun = view.findViewById(R.id.btn_run_iperf);

        restoreOutput(savedInstanceState, tvOutput, STATE_OUTPUT);
        btnRun.setOnClickListener(v -> runIperf());
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        saveOutput(outState, tvOutput, STATE_OUTPUT);
    }

    private void runIperf() {
        String host = etHost.getText().toString().trim();
        int port = 5201;
        try {
            port = Integer.parseInt(etPort.getText().toString());
        } catch (NumberFormatException e) {
            // default
        }
        int duration = 10;
        try {
            duration = Integer.parseInt(etDuration.getText().toString());
        } catch (NumberFormatException e) {
            // default
        }
        int streams = 1;
        try {
            streams = Integer.parseInt(etStreams.getText().toString());
        } catch (NumberFormatException e) {
            // default
        }
        boolean reverse = cbReverse.isChecked();
        boolean udp = toggleMode.getCheckedButtonId() == R.id.btn_iperf_udp;

        tvOutput.setText(R.string.running_iperf);

        final int finalPort = port;
        final int finalDuration = duration;
        final int finalStreams = streams;
        final boolean finalReverse = reverse;
        final boolean finalUdp = udp;

        cancelTasks();
        runTask(tvOutput, () -> NetworkUtils.iperfClient(
                host, finalPort, finalDuration, finalStreams, finalReverse, finalUdp));
    }
}
