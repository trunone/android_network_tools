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

public class HttpHeaderFragment extends NetworkFragment {

    private static final String STATE_OUTPUT = "http_output";

    private EditText etUrl;
    private TextView tvOutput;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_http_header, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        etUrl = view.findViewById(R.id.et_http_url);
        tvOutput = view.findViewById(R.id.tv_http_output);
        Button btnRun = view.findViewById(R.id.btn_run_http_inspect);

        restoreOutput(savedInstanceState, tvOutput, STATE_OUTPUT);
        btnRun.setOnClickListener(v -> runInspect());
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        saveOutput(outState, tvOutput, STATE_OUTPUT);
    }

    private void runInspect() {
        String url = etUrl.getText().toString().trim();
        tvOutput.setText(R.string.loading);

        cancelTasks();
        runTask(tvOutput, () -> NetworkUtils.httpInspect(url));
    }
}
