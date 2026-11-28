package de.smartlager.app.ui.dialogs;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import de.smartlager.app.data.repository.LagerRepository;

import java.util.List;

public class LagerortDialogHelper {

    public interface OnLagerortChangedListener {
        void onChanged();
    }

    public static void showAddLagerortDialog(Context context, OnLagerortChangedListener listener) {
        int pad = (int) (20 * context.getResources().getDisplayMetrics().density);
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(pad, pad / 2, pad, 0);

        TextInputLayout tilName = new TextInputLayout(context, null, com.google.android.material.R.style.Widget_MaterialComponents_TextInputLayout_OutlinedBox_ExposedDropdownMenu);
        tilName.setHint("Name (z. B. Keller / Gefrierschrank)");
        MaterialAutoCompleteTextView etName = new MaterialAutoCompleteTextView(tilName.getContext());
        etName.setThreshold(1);
        etName.setOnClickListener(v -> etName.showDropDown());
        etName.setOnFocusChangeListener((v, hasFocus) -> { if (hasFocus) etName.showDropDown(); });
        tilName.addView(etName);
        layout.addView(tilName, fieldParams(context));

        LagerRepository.fetchLagerortNames(new LagerRepository.Callback<List<String>>() {
            @Override public void onResult(List<String> names) {
                etName.setAdapter(new ArrayAdapter<>(context, android.R.layout.simple_dropdown_item_1line, names));
            }
            @Override public void onError(String msg) {}
        });

        TextInputLayout tilBarcode = new TextInputLayout(context, null, com.google.android.material.R.style.Widget_MaterialComponents_TextInputLayout_OutlinedBox);
        tilBarcode.setHint("Barcode / Etikett (optional)");
        TextInputEditText etBarcode = new TextInputEditText(tilBarcode.getContext());
        tilBarcode.addView(etBarcode);
        layout.addView(tilBarcode, fieldParams(context));

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
            .setTitle("Neuer Lagerort")
            .setView(layout)
            .setPositiveButton("Speichern", null)
            .setNegativeButton("Abbrechen", null)
            .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = etName.getText() != null ? etName.getText().toString().trim() : "";
            String bc = etBarcode.getText() != null ? etBarcode.getText().toString().trim() : "";
            if (name.isEmpty()) {
                tilName.setError("Name erforderlich");
                return;
            }
            tilName.setError(null);
            LagerRepository.upsertLagerort(name, bc, -1, new LagerRepository.Callback<Void>() {
                @Override public void onResult(Void r) {
                    dialog.dismiss();
                    Toast.makeText(context, "Lagerort gespeichert", Toast.LENGTH_SHORT).show();
                    if (listener != null) listener.onChanged();
                }
                @Override public void onError(String msg) {
                    Toast.makeText(context, "Fehler: " + msg, Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    public static void showEditLagerortDialog(Context context, long id, String currentName, String currentBarcode, OnLagerortChangedListener listener) {
        int pad = (int) (20 * context.getResources().getDisplayMetrics().density);
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(pad, pad / 2, pad, 0);

        TextInputLayout tilName = new TextInputLayout(context, null, com.google.android.material.R.style.Widget_MaterialComponents_TextInputLayout_OutlinedBox);
        tilName.setHint("Name");
        TextInputEditText etName = new TextInputEditText(tilName.getContext());
        etName.setText(currentName);
        tilName.addView(etName);
        layout.addView(tilName, fieldParams(context));

        TextInputLayout tilBarcode = new TextInputLayout(context, null, com.google.android.material.R.style.Widget_MaterialComponents_TextInputLayout_OutlinedBox);
        tilBarcode.setHint("Barcode / Etikett (optional)");
        TextInputEditText etBarcode = new TextInputEditText(tilBarcode.getContext());
        etBarcode.setText(currentBarcode);
        tilBarcode.addView(etBarcode);
        layout.addView(tilBarcode, fieldParams(context));

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
            .setTitle("Lagerort bearbeiten")
            .setView(layout)
            .setNeutralButton("Löschen", (d, w) ->
                LagerRepository.deleteLagerort(id, new LagerRepository.Callback<Void>() {
                    @Override public void onResult(Void r) {
                        Toast.makeText(context, "Lagerort gelöscht", Toast.LENGTH_SHORT).show();
                        if (listener != null) listener.onChanged();
                    }
                    @Override public void onError(String msg) {
                        Toast.makeText(context, "Fehler: " + msg, Toast.LENGTH_SHORT).show();
                    }
                })
            )
            .setPositiveButton("Speichern", null)
            .setNegativeButton("Abbrechen", null)
            .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = etName.getText() != null ? etName.getText().toString().trim() : "";
            String bc = etBarcode.getText() != null ? etBarcode.getText().toString().trim() : "";
            if (name.isEmpty()) {
                tilName.setError("Name erforderlich");
                return;
            }
            tilName.setError(null);
            LagerRepository.upsertLagerort(name, bc, id, new LagerRepository.Callback<Void>() {
                @Override public void onResult(Void r) {
                    dialog.dismiss();
                    Toast.makeText(context, "Aktualisiert", Toast.LENGTH_SHORT).show();
                    if (listener != null) listener.onChanged();
                }
                @Override public void onError(String msg) {
                    Toast.makeText(context, "Fehler: " + msg, Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private static LinearLayout.LayoutParams fieldParams(Context context) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = (int) (10 * context.getResources().getDisplayMetrics().density);
        return params;
    }
}
