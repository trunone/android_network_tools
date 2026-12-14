package io.github.trunone.network_tools;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Base class for tool screens that run a network operation on a background
 * thread. A fragment owns a single worker thread, drops results that belong to
 * a cancelled run, and never touches a destroyed view.
 */
public abstract class NetworkFragment extends Fragment {

    private static final String SUFFIX_INTERRUPTED = "_interrupted";

    private ExecutorService executor;
    private final AtomicInteger generation = new AtomicInteger();
    private volatile boolean taskRunning;
    private TextView lastOutput;

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        ensureExecutor();
    }

    private void ensureExecutor() {
        if (executor == null || executor.isShutdown()) {
            executor = Executors.newSingleThreadExecutor();
        }
    }

    /**
     * Cancels the task that is currently running, if any. The old worker thread
     * may still be blocked in socket or process I/O, but its result is discarded.
     */
    protected final void cancelTasks() {
        generation.incrementAndGet();
        taskRunning = false;
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    protected final void runTask(@NonNull TextView target, @NonNull Callable<String> task) {
        runTask(target, task, null);
    }

    protected final void runTask(@NonNull TextView target, @NonNull Callable<String> task,
                                 @Nullable Runnable onComplete) {
        ensureExecutor();
        final int runGeneration = generation.get();
        taskRunning = true;
        try {
            executor.submit(() -> {
                String result;
                try {
                    result = task.call();
                } catch (Exception e) {
                    result = "Error: " + e.getMessage();
                } finally {
                    if (runGeneration == generation.get()) {
                        taskRunning = false;
                    }
                }
                if (runGeneration != generation.get()) {
                    return;
                }
                final String text = result;
                FragmentActivity activity = getActivity();
                if (activity == null) {
                    return;
                }
                activity.runOnUiThread(() -> {
                    if (runGeneration == generation.get() && isAdded()) {
                        if (!text.isEmpty() && target.getWindowToken() != null) {
                            target.setText(text);
                        }
                        if (onComplete != null) {
                            onComplete.run();
                        }
                    }
                });
            });
        } catch (RejectedExecutionException ignored) {
            // The fragment view was destroyed before the task could start.
            taskRunning = false;
        }
    }

    protected final void saveOutput(@Nullable Bundle outState, @Nullable TextView target, @NonNull String key) {
        if (outState == null || target == null) {
            return;
        }
        outState.putBoolean(key + SUFFIX_INTERRUPTED, taskRunning);
        if (!taskRunning) {
            outState.putString(key, target.getText().toString());
        }
    }

    protected final void restoreOutput(@Nullable Bundle state, @NonNull TextView target, @NonNull String key) {
        lastOutput = target;
        if (state == null) {
            return;
        }
        if (state.getBoolean(key + SUFFIX_INTERRUPTED, false)) {
            target.setText(R.string.output_interrupted);
            return;
        }
        String text = state.getString(key);
        if (text != null && !text.isEmpty()) {
            target.setText(text);
        }
    }

    /**
     * Appends a line to the console from a worker thread. Used by streaming
     * tools such as the watcher.
     */
    protected final void appendOutput(@NonNull TextView target, @NonNull String text) {
        final int postGeneration = generation.get();
        FragmentActivity activity = getActivity();
        if (activity == null) {
            return;
        }
        activity.runOnUiThread(() -> {
            if (postGeneration == generation.get() && isAdded()
                    && target.getWindowToken() != null) {
                target.append(text);
            }
        });
    }

    /**
     * Text of the most recent console, shared by the toolbar share action.
     */
    public String getShareText() {
        return lastOutput != null ? lastOutput.getText().toString() : "";
    }

    @Override
    public void onDestroyView() {
        cancelTasks();
        super.onDestroyView();
    }
}
