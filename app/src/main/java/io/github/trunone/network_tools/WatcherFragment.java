package io.github.trunone.network_tools;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.material.checkbox.MaterialCheckBox;

public class WatcherFragment extends NetworkFragment {

    private static final String STATE_OUTPUT = "watcher_output";

    private EditText etHost;
    private EditText etInterval;
    private EditText etTimeout;
    private MaterialCheckBox cbSound;
    private TextView tvOutput;
    private Button btnToggle;
    private boolean watching;
    private boolean pendingStart;
    private int appendedLines;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (WatcherService.ACTION_LOG.equals(intent.getAction())) {
                String line = intent.getStringExtra(WatcherService.EXTRA_LINE);
                if (line != null && tvOutput != null) {
                    tvOutput.append(line + "\n");
                    appendedLines++;
                    if (appendedLines > 600) {
                        tvOutput.setText(WatcherLog.snapshot());
                        appendedLines = 0;
                    }
                }
            } else if (WatcherService.ACTION_STATE.equals(intent.getAction())) {
                watching = intent.getBooleanExtra(WatcherService.EXTRA_RUNNING, false);
                if (watching) {
                    fillFromService();
                    if (tvOutput != null) {
                        tvOutput.setText(WatcherLog.snapshot());
                    }
                }
                updateButton();
            }
        }
    };

    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!granted && isAdded()) {
                    Toast.makeText(requireContext(), R.string.watcher_notifications_denied,
                            Toast.LENGTH_LONG).show();
                }
                if (pendingStart && isAdded()) {
                    pendingStart = false;
                    startWatcherService();
                }
            });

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
        cbSound = view.findViewById(R.id.cb_watch_sound);
        tvOutput = view.findViewById(R.id.tv_watch_output);
        btnToggle = view.findViewById(R.id.btn_toggle_watch);

        restoreOutput(savedInstanceState, tvOutput, STATE_OUTPUT);
        if (WatcherService.isRunning()) {
            watching = true;
            fillFromService();
            tvOutput.setText(WatcherLog.snapshot());
            appendedLines = 0;
        }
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
    public void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter();
        filter.addAction(WatcherService.ACTION_LOG);
        filter.addAction(WatcherService.ACTION_STATE);
        ContextCompat.registerReceiver(requireContext(), receiver, filter,
                ContextCompat.RECEIVER_NOT_EXPORTED);
        if (WatcherService.isRunning()) {
            watching = true;
            fillFromService();
            if (tvOutput != null) {
                tvOutput.setText(WatcherLog.snapshot());
            }
            updateButton();
        }
    }

    @Override
    public void onStop() {
        try {
            requireContext().unregisterReceiver(receiver);
        } catch (IllegalArgumentException ignored) {
            // Already unregistered.
        }
        super.onStop();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        saveOutput(outState, tvOutput, STATE_OUTPUT);
    }

    private void fillFromService() {
        if (etHost == null) {
            return;
        }
        etHost.setText(WatcherService.getHost());
        etInterval.setText(String.valueOf(WatcherService.getInterval()));
        etTimeout.setText(String.valueOf(WatcherService.getTimeout()));
        cbSound.setChecked(WatcherService.isSoundEnabled());
    }

    private void updateButton() {
        if (btnToggle != null) {
            btnToggle.setText(watching ? R.string.watcher_stop : R.string.watcher_start);
        }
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

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            pendingStart = true;
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
            return;
        }
        startWatcherService();
    }

    private void startWatcherService() {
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

        Intent intent = new Intent(requireContext(), WatcherService.class)
                .setAction(WatcherService.ACTION_START)
                .putExtra(WatcherService.EXTRA_HOST, host)
                .putExtra(WatcherService.EXTRA_INTERVAL, interval)
                .putExtra(WatcherService.EXTRA_TIMEOUT, timeout)
                .putExtra(WatcherService.EXTRA_SOUND, cbSound.isChecked());
        ContextCompat.startForegroundService(requireContext(), intent);

        watching = true;
        appendedLines = 0;
        tvOutput.setText("");
        updateButton();
        Toast.makeText(getContext(), R.string.watcher_started, Toast.LENGTH_SHORT).show();
    }

    private void stopWatcher() {
        Intent intent = new Intent(requireContext(), WatcherService.class)
                .setAction(WatcherService.ACTION_STOP);
        requireContext().startService(intent);
        watching = false;
        updateButton();
    }
}
