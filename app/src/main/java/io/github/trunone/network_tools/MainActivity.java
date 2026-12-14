package io.github.trunone.network_tools;

import android.content.Intent;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.navigation.NavigationView;

public class MainActivity extends AppCompatActivity implements NavigationView.OnNavigationItemSelectedListener {

    private static final String STATE_TITLE = "state_title";
    private static final String STATE_ITEM = "state_item";

    private DrawerLayout drawerLayout;
    private MaterialToolbar toolbar;
    private int selectedItemId = R.id.nav_local_network;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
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
        return super.onOptionsItemSelected(item);
    }

    private void shareCurrentOutput() {
        Fragment fragment = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        String text = fragment instanceof NetworkFragment
                ? ((NetworkFragment) fragment).getShareText()
                : "";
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
