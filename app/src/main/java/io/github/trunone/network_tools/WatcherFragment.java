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

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class WatcherFragment extends NetworkFragment {

    private static final String STATE_OUTPUT = "watcher_output";

    private EditText etHost;
    private EditText etInterval;
    private EditText etTimeout;
    private TextView tvOutput;
    private Button btnToggle;
    private boolean watching;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_watcher, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        etHost = view.findViewById(R.id.et_watch_host);
        etInterval = view.findViewById(R.id.et_watch_interval);
        etTimeout = view.findViewById(R.id.et_watch_timeout);
        tvOutput = view.findViewById(R.id.tv_watch_output);
        btnToggle = view.findViewById(R.id.btn_toggle_watch);

        restoreOutput(savedInstanceState, tvOutput, STATE_OUTPUT);
        updateButton();
        btnToggle.setOnClickListener(v -> {
            if (watching) {
                stopWatcher();
            } else {
                startWatcher();
            }
        });
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        saveOutput(outState, tvOutput, STATE_OUTPUT);
    }

    private void updateButton() {
        if (btnToggle == null) {
            return;
        }
        btnToggle.setText(watching ? R.string.watcher_stop : R.string.watcher_start);
    }

    private void startWatcher() {
        String host = etHost.getText().toString().trim();
        int interval = 5;
        try {
            interval = Integer.parseInt(etInterval.getText().toString());
        } catch (NumberFormatException e) {
            // default
        }
        int timeout = 1;
        try {
            timeout = Integer.parseInt(etTimeout.getText().toString());
        } catch (NumberFormatException e) {
            // default
        }

        String validation = NetworkUtils.validateHost(host);
        if (validation != null) {
            tvOutput.setText(validation);
            return;
        }
        if (interval < 2 || interval > 3600) {
            tvOutput.setText(R.string.watcher_invalid_interval);
            return;
        }
        if (timeout < 1 || timeout > 10) {
            tvOutput.setText(R.string.watcher_invalid_timeout);
            return;
        }

        watching = true;
        updateButton();
        tvOutput.setText("");
        final int finalInterval = interval;
        final int finalTimeout = timeout;

        cancelTasks();
        runTask(tvOutput, () -> {
            SimpleDateFormat format = new SimpleDateFormat("HH:mm:ss", Locale.ROOT);
            while (!Thread.currentThread().isInterrupted()) {
                String line = format.format(new Date()) + "  "
                        + NetworkUtils.pingOnce(host, finalTimeout) + "\n";
                appendOutput(tvOutput, line);
                try {
                    Thread.sleep(finalInterval * 1000L);
                } catch (InterruptedException e) {
                    break;
                }
            }
            return "";
        });
    }

    private void stopWatcher() {
        watching = false;
        updateButton();
        cancelTasks();
    }
}
