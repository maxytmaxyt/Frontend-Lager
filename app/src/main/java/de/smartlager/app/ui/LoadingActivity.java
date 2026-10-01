package de.smartlager.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import de.smartlager.app.R;
import de.smartlager.app.utils.PermissionUtils;

public class LoadingActivity extends AppCompatActivity {

    private static final int PERM_CODE = 123;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_loading);
        TextView tvStatus = findViewById(R.id.tvLoadingStatus);

        tvStatus.setText("Berechtigungen werden geprüft...");
        
        if (PermissionUtils.hasAllPermissions(this)) {
            new android.os.Handler().postDelayed(this::startMainActivity, 500);
        } else {
            PermissionUtils.requestAll(this, PERM_CODE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERM_CODE) {
            startMainActivity();
        }
    }

    private void startMainActivity() {
        if (isFinishing()) return;
        Intent intent = new Intent(this, MainActivity.class);
        startActivity(intent);
        finish();
    }
}
