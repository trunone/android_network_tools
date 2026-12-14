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

public class SpeedTestFragment extends NetworkFragment {

    private static final String STATE_OUTPUT = "speed_test_output";

    private EditText etUrl;
    private TextView tvOutput;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_speed_test, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        etUrl = view.findViewById(R.id.et_speed_url);
        tvOutput = view.findViewById(R.id.tv_speed_output);
        Button btnRun = view.findViewById(R.id.btn_run_speed_test);

        restoreOutput(savedInstanceState, tvOutput, STATE_OUTPUT);
        btnRun.setOnClickListener(v -> runTest());
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        saveOutput(outState, tvOutput, STATE_OUTPUT);
    }

    private void runTest() {
        String url = etUrl.getText().toString().trim();
        tvOutput.setText(R.string.running_speed_test);

        cancelTasks();
        runTask(tvOutput, () -> NetworkUtils.speedTestMulti(url, 4, 8));
    }
}
