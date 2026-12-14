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

public class PublicIpFragment extends NetworkFragment {

    private static final String STATE_OUTPUT = "ip_geo_output";

    private EditText etQuery;
    private TextView tvOutput;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_public_ip, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        etQuery = view.findViewById(R.id.et_ip_geo_query);
        tvOutput = view.findViewById(R.id.tv_ip_geo_output);
        Button btnRun = view.findViewById(R.id.btn_run_ip_geo);

        restoreOutput(savedInstanceState, tvOutput, STATE_OUTPUT);
        btnRun.setOnClickListener(v -> runQuery());
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        saveOutput(outState, tvOutput, STATE_OUTPUT);
    }

    private void runQuery() {
        String query = etQuery.getText().toString().trim();
        tvOutput.setText(R.string.loading);

        cancelTasks();
        runTask(tvOutput, () -> NetworkUtils.getIpGeoInfo(query));
    }
}
