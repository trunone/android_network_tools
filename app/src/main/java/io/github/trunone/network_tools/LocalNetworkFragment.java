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

public class LocalNetworkFragment extends NetworkFragment {

    private static final String STATE_OUTPUT = "local_network_output";

    private TextView tvNetworkInfo;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_local_network, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tvNetworkInfo = view.findViewById(R.id.tv_network_info);
        Button btnRefresh = view.findViewById(R.id.btn_refresh);

        restoreOutput(savedInstanceState, tvNetworkInfo, STATE_OUTPUT);
        btnRefresh.setOnClickListener(v -> refreshInfo());

        if (savedInstanceState == null) {
            refreshInfo();
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        saveOutput(outState, tvNetworkInfo, STATE_OUTPUT);
    }

    private void refreshInfo() {
        tvNetworkInfo.setText(R.string.loading);
        Context context = getContext();
        final Context appContext = context != null ? context.getApplicationContext() : null;

        cancelTasks();
        runTask(tvNetworkInfo, () -> NetworkUtils.getLocalNetworkInfo(appContext));
    }
}
