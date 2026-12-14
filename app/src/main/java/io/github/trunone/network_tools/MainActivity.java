package io.github.trunone.network_tools;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.GravityCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.navigation.NavigationView;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity implements NavigationView.OnNavigationItemSelectedListener {

    private static final String STATE_TITLE = "state_title";
    private static final String STATE_ITEM = "state_item";

    private DrawerLayout drawerLayout;
    private MaterialToolbar toolbar;
    private int selectedItemId = R.id.nav_local_network;

    private String pendingSaveText;

    private final ActivityResultLauncher<String> localNetworkPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (!granted) {
                    Toast.makeText(this, R.string.local_network_permission_denied,
                            Toast.LENGTH_LONG).show();
                }
            });

    private final ActivityResultLauncher<String> saveDocument =
            registerForActivityResult(new ActivityResultContracts.CreateDocument("text/plain"), uri -> {
                if (uri != null && pendingSaveText != null) {
                    writeText(uri, pendingSaveText);
                }
                pendingSaveText = null;
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_main);

        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        drawerLayout = findViewById(R.id.drawer_layout);
        NavigationView navigationView = findViewById(R.id.nav_view);
        navigationView.setNavigationItemSelectedListener(this);

        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(this, drawerLayout, toolbar,
                R.string.navigation_drawer_open, R.string.navigation_drawer_close);
        drawerLayout.addDrawerListener(toggle);
        toggle.syncState();

        setupEdgeToEdge(navigationView);
        maybeRequestLocalNetworkPermission();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                    setEnabled(true);
                }
            }
        });

        if (savedInstanceState == null) {
            loadFragment(new LocalNetworkFragment(), getString(R.string.local_network));
            navigationView.setCheckedItem(R.id.nav_local_network);
        } else {
            // The fragment manager restores the tool fragment; restore the title
            // and drawer selection that belong to it.
            selectedItemId = savedInstanceState.getInt(STATE_ITEM, R.id.nav_local_network);
            navigationView.setCheckedItem(selectedItemId);
            String title = savedInstanceState.getString(STATE_TITLE);
            if (title != null && getSupportActionBar() != null) {
                getSupportActionBar().setTitle(title);
            }
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_share) {
            shareCurrentOutput();
            return true;
        }
        if (item.getItemId() == R.id.action_save) {
            saveCurrentOutput();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private String currentOutput() {
        Fragment fragment = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        return fragment instanceof NetworkFragment
                ? ((NetworkFragment) fragment).getShareText()
                : "";
    }

    private void shareCurrentOutput() {
        String text = currentOutput();
        if (text.isEmpty()) {
            Toast.makeText(this, R.string.nothing_to_share, Toast.LENGTH_SHORT).show();
            return;
        }
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(Intent.EXTRA_SUBJECT, getString(R.string.share_subject));
        share.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(share, getString(R.string.share)));
    }

    private void saveCurrentOutput() {
        String text = currentOutput();
        if (text.isEmpty()) {
            Toast.makeText(this, R.string.nothing_to_share, Toast.LENGTH_SHORT).show();
            return;
        }
        pendingSaveText = text;
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        saveDocument.launch("network-tools-" + stamp + ".txt");
    }

    private void writeText(Uri uri, String text) {
        new Thread(() -> {
            try (OutputStream output = getContentResolver().openOutputStream(uri)) {
                if (output == null) {
                    throw new java.io.IOException("No output stream");
                }
                output.write(text.getBytes(StandardCharsets.UTF_8));
                runOnUiThread(() -> Toast.makeText(this, R.string.saved,
                        Toast.LENGTH_SHORT).show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, R.string.save_failed,
                        Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void setupEdgeToEdge(NavigationView navigationView) {
        View appBar = findViewById(R.id.app_bar);
        View fragmentContainer = findViewById(R.id.fragment_container);

        ViewCompat.setOnApplyWindowInsetsListener(drawerLayout, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            appBar.setPadding(0, bars.top, 0, 0);
            navigationView.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            fragmentContainer.setPadding(bars.left, 0, bars.right, bars.bottom);
            return insets;
        });
        ViewCompat.requestApplyInsets(drawerLayout);

        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        controller.setAppearanceLightStatusBars(false);
        boolean night = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        controller.setAppearanceLightNavigationBars(!night);
    }

    @SuppressLint("NewApi")
    private void maybeRequestLocalNetworkPermission() {
        if (Build.VERSION.SDK_INT < 37) {
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_LOCAL_NETWORK)
                == PackageManager.PERMISSION_GRANTED) {
            return;
        }
        if (isFinishing() || isDestroyed()) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.local_network_permission_title)
                .setMessage(R.string.local_network_permission_rationale)
                .setPositiveButton(R.string.continue_label, (dialog, which) ->
                        localNetworkPermission.launch(Manifest.permission.ACCESS_LOCAL_NETWORK))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_ITEM, selectedItemId);
        if (getSupportActionBar() != null && getSupportActionBar().getTitle() != null) {
            outState.putString(STATE_TITLE, getSupportActionBar().getTitle().toString());
        }
    }

    @Override
    public boolean onNavigationItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        selectedItemId = id;
        if (id == R.id.nav_local_network) {
            loadFragment(new LocalNetworkFragment(), getString(R.string.local_network));
        } else if (id == R.id.nav_ping) {
            loadFragment(new PingFragment(), getString(R.string.ping));
        } else if (id == R.id.nav_traceroute) {
            loadFragment(new TracerouteFragment(), getString(R.string.traceroute));
        } else if (id == R.id.nav_arp) {
            loadFragment(new ArpFragment(), getString(R.string.arp));
        } else if (id == R.id.nav_lan_scan) {
            loadFragment(new LanScanFragment(), getString(R.string.lan_scan));
        } else if (id == R.id.nav_watcher) {
            loadFragment(new WatcherFragment(), getString(R.string.watcher));
        } else if (id == R.id.nav_dns_lookup) {
            loadFragment(new DnsLookupFragment(), getString(R.string.dns_lookup));
        } else if (id == R.id.nav_port_scanner) {
            loadFragment(new PortScannerFragment(), getString(R.string.port_scanner));
        } else if (id == R.id.nav_subnet_calculator) {
            loadFragment(new SubnetCalculatorFragment(), getString(R.string.subnet_calculator));
        } else if (id == R.id.nav_wake_on_lan) {
            loadFragment(new WakeOnLanFragment(), getString(R.string.wake_on_lan));
        } else if (id == R.id.nav_ip_geo) {
            loadFragment(new PublicIpFragment(), getString(R.string.ip_geolocation));
        } else if (id == R.id.nav_whois) {
            loadFragment(new WhoisFragment(), getString(R.string.whois_lookup));
        } else if (id == R.id.nav_http_inspect) {
            loadFragment(new HttpHeaderFragment(), getString(R.string.http_inspect));
        } else if (id == R.id.nav_bonjour) {
            loadFragment(new BonjourFragment(), getString(R.string.bonjour));
        } else if (id == R.id.nav_upnp) {
            loadFragment(new UpnpFragment(), getString(R.string.upnp));
        } else if (id == R.id.nav_speed_test) {
            loadFragment(new SpeedTestFragment(), getString(R.string.speed_test));
        } else if (id == R.id.nav_iperf) {
            loadFragment(new IperfFragment(), getString(R.string.iperf));
        } else if (id == R.id.nav_geo_ping) {
            loadFragment(new GeoPingFragment(), getString(R.string.geo_ping));
        } else if (id == R.id.nav_wifi) {
            loadFragment(new WifiFragment(), getString(R.string.wifi));
        }

        drawerLayout.closeDrawer(GravityCompat.START);
        return true;
    }

    private void loadFragment(Fragment fragment, String title) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit();
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(title);
        }
    }

}
