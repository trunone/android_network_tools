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

public class LanScanFragment extends NetworkFragment {

    private static final String STATE_OUTPUT = "lan_scan_output";

    private EditText etCidr;
    private EditText etTimeout;
    private TextView tvOutput;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_lan_scan, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        etCidr = view.findViewById(R.id.et_lan_cidr);
        etTimeout = view.findViewById(R.id.et_lan_timeout);
        tvOutput = view.findViewById(R.id.tv_lan_output);
        Button btnScan = view.findViewById(R.id.btn_run_lan_scan);

        restoreOutput(savedInstanceState, tvOutput, STATE_OUTPUT);
        btnScan.setOnClickListener(v -> scanLan());
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        saveOutput(outState, tvOutput, STATE_OUTPUT);
    }

    private void scanLan() {
        String cidr = etCidr.getText().toString().trim();
        int timeout = 300;
        try {
            timeout = Integer.parseInt(etTimeout.getText().toString());
        } catch (NumberFormatException e) {
            // default
        }

        String label = cidr.isEmpty() ? getString(R.string.local_network) : cidr;
        tvOutput.setText(getString(R.string.scanning_lan, label));

        cancelTasks();
        int finalTimeout = timeout;
        runTask(tvOutput, () -> NetworkUtils.scanLan(cidr, finalTimeout));
    }
}
