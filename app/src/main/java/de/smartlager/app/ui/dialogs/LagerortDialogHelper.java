package de.smartlager.app.ui.dialogs;

import android.content.Context;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import de.smartlager.app.data.repository.LagerRepository;

import java.util.List;

public class LagerortDialogHelper {

    public interface OnLagerortChangedListener {
        void onChanged();
    }

    public static void showAddLagerortDialog(Context context, OnLagerortChangedListener listener) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(60, 20, 60, 0);

        final MaterialAutoCompleteTextView etName = new MaterialAutoCompleteTextView(context);
        etName.setHint("Name (z.B. Keller / Lager)");
        etName.setThreshold(1);
        etName.setOnClickListener(v -> etName.showDropDown());
        etName.setOnFocusChangeListener((v, hasFocus) -> { if (hasFocus) etName.showDropDown(); });
        layout.addView(etName);

        LagerRepository.fetchLagerortNames(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> names) {
                etName.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_dropdown_item_1line, names));
            }
            @Override public void onError(String msg) {}
        });

        final EditText etBarcode = new EditText(context);
        etBarcode.setHint("Barcode (optional)");
        layout.addView(etBarcode);

        new MaterialAlertDialogBuilder(context)
            .setTitle("Neuer Lagerort")
            .setView(layout)
            .setPositiveButton("Speichern", (d, w) -> {
                String name = etName.getText().toString().trim();
                String bc = etBarcode.getText().toString().trim();
                if (!name.isEmpty()) {
                    LagerRepository.upsertLagerort(name, bc, -1, new LagerRepository.Callback<Void>() {
                        @Override public void onResult(Void r) {
                            Toast.makeText(context, "Gespeichert", Toast.LENGTH_SHORT).show();
                            if (listener != null) listener.onChanged();
                        }
                        @Override public void onError(String msg) {
                            Toast.makeText(context, "Fehler: " + msg, Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            })
            .setNegativeButton("Abbrechen", null)
            .show();
    }

    public static void showEditLagerortDialog(Context context, long id, String currentName, String currentBarcode, OnLagerortChangedListener listener) {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(60, 20, 60, 0);

        final EditText etName = new EditText(context);
        etName.setHint("Name");
        etName.setText(currentName);
        layout.addView(etName);

        final EditText etBarcode = new EditText(context);
        etBarcode.setHint("Barcode");
        etBarcode.setText(currentBarcode);
        layout.addView(etBarcode);

        new MaterialAlertDialogBuilder(context)
            .setTitle("Lagerort bearbeiten")
            .setView(layout)
            .setPositiveButton("Speichern", (d, w) -> {
                String name = etName.getText().toString().trim();
                String bc = etBarcode.getText().toString().trim();
                LagerRepository.upsertLagerort(name, bc, id, new LagerRepository.Callback<Void>() {
                    @Override public void onResult(Void r) {
                        Toast.makeText(context, "Aktualisiert", Toast.LENGTH_SHORT).show();
                        if (listener != null) listener.onChanged();
                    }
                    @Override public void onError(String msg) {
                        Toast.makeText(context, "Fehler: " + msg, Toast.LENGTH_SHORT).show();
                    }
                });
            })
            .setNegativeButton("Abbrechen", null)
            .show();
    }
}
