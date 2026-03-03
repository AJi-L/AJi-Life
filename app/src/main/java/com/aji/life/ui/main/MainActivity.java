package com.aji.life.ui.main;

import android.os.Bundle;
import android.view.MenuItem;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.aji.life.R;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        BottomNavigationView bottomNav = findViewById(R.id.bottom_navigation);
        bottomNav.setOnNavigationItemSelectedListener(navListener);

        getSupportFragmentManager().beginTransaction().replace(R.id.fragment_container, new DiaryFragment()).commit();

        if (com.aji.life.utils.SharedPrefsHelper.isGitBound(this) && com.aji.life.utils.SharedPrefsHelper.isAutoPullEnabled(this)) {
            com.aji.life.utils.GitSyncManager.performSync(getApplicationContext(), new com.aji.life.utils.GitSyncManager.SyncCallback() {
                @Override
                public void onSuccess(String message) {
                }
                @Override public void onError(String error) { }
            });
        }
    }

    private final BottomNavigationView.OnNavigationItemSelectedListener navListener =
            new BottomNavigationView.OnNavigationItemSelectedListener() {
                @Override
                public boolean onNavigationItemSelected(@NonNull MenuItem item) {
                    Fragment selectedFragment = null;
                    int itemId = item.getItemId();
                    if (itemId == R.id.nav_diary) {
                        selectedFragment = new DiaryFragment();
                    } else if (itemId == R.id.nav_history) {
                        selectedFragment = new HistoryFragment();
                    } else if (itemId == R.id.nav_settings) {
                        selectedFragment = new SettingsFragment();
                    }

                    if (selectedFragment != null) {
                        getSupportFragmentManager().beginTransaction().replace(R.id.fragment_container, selectedFragment).commit();
                        return true;
                    }
                    return false;
                }
            };
}