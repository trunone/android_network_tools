package io.github.trunone.network_tools;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class ArpFragment extends NetworkFragment {

    private static final String STATE_OUTPUT = "arp_output";

    private TextView tvOutput;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_arp, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tvOutput = view.findViewById(R.id.tv_arp_output);
        Button btnRefresh = view.findViewById(R.id.btn_refresh_arp);

        restoreOutput(savedInstanceState, tvOutput, STATE_OUTPUT);
        btnRefresh.setOnClickListener(v -> loadArpTable());

        // Auto load on first view
        if (savedInstanceState == null) {
            loadArpTable();
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        saveOutput(outState, tvOutput, STATE_OUTPUT);
    }

    private void loadArpTable() {
        tvOutput.setText(R.string.loading_arp);
        Context context = getContext();
        final Context appContext = context != null ? context.getApplicationContext() : null;

        cancelTasks();
        runTask(tvOutput, () -> NetworkUtils.getArpTable(appContext));
    }
}
