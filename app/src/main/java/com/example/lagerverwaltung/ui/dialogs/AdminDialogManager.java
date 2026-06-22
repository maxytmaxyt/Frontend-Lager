package com.example.lagerverwaltung.ui.dialogs;

import android.app.Activity;
import android.content.Intent;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;
import com.example.lagerverwaltung.R;
import com.example.lagerverwaltung.config.LagerConfig;
import com.example.lagerverwaltung.ui.AdminActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class AdminDialogManager {

    public static androidx.appcompat.app.AlertDialog showExitDialog(Activity activity) {
        final EditText input = new EditText(activity);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setHint(R.string.admin_pin_hint);
        
        int padding = (int) (16 * activity.getResources().getDisplayMetrics().density);
        FrameLayout container = new FrameLayout(activity);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 
                ViewGroup.LayoutParams.WRAP_CONTENT);
        params.leftMargin = padding;
        params.rightMargin = padding;
        input.setLayoutParams(params);
        container.addView(input);

        return new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.admin_title)
                .setView(container)
                .setPositiveButton(R.string.btn_confirm, (d, w) -> {
                    if (input.getText().toString().equals(LagerConfig.MASTER_PIN)) {
                        activity.startActivity(new Intent(activity, AdminActivity.class));
                    } else {
                        Toast.makeText(activity, R.string.admin_wrong_pin, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }
}
