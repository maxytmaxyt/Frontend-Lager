package de.smartlager.app.utils;

import android.app.Activity;
import android.text.InputType;
import android.widget.LinearLayout;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class OcrUtils {

    public interface DateCallback { void onDateEntered(String date); }
    public interface CancelCallback { void onCancel(); }

    public static String findDateInText(String text) {
        if (text == null || text.trim().isEmpty()) return null;
        String cleanText = text.replace(",", ".").replace("/", ".").replaceAll("\\s+", ".");
        String[] patterns = { "(\\d{2})\\.(\\d{2})\\.(\\d{4})", "(\\d{2})\\.(\\d{2})\\.(\\d{2})", "(\\d{4})-(\\d{2})-(\\d{2})" };
        for (String p : patterns) {
            Matcher m = Pattern.compile(p).matcher(cleanText);
            while (m.find()) {
                if (p.contains("-")) {
                    int y = parseIntSafe(m.group(1));
                    int mo = parseIntSafe(m.group(2));
                    int d = parseIntSafe(m.group(3));
                    if (isValidDate(d, mo, y)) {
                        return String.format(java.util.Locale.ROOT, "%02d.%02d.%04d", d, mo, y);
                    }
                } else {
                    int d = parseIntSafe(m.group(1));
                    int mo = parseIntSafe(m.group(2));
                    int y = parseIntSafe(m.group(3));
                    if (m.group(3).length() == 2) y += 2000;
                    if (isValidDate(d, mo, y)) {
                        return String.format(java.util.Locale.ROOT, "%02d.%02d.%04d", d, mo, y);
                    }
                }
            }
        }
        Matcher m2 = Pattern.compile("(\\d{2})\\.(\\d{4})").matcher(cleanText);
        while (m2.find()) {
            int mo = parseIntSafe(m2.group(1));
            int y = parseIntSafe(m2.group(2));
            if (mo >= 1 && mo <= 12 && y >= 2000 && y <= 2100) {
                return String.format(java.util.Locale.ROOT, "01.%02d.%04d", mo, y);
            }
        }
        return null;
    }

    public static String normalizeManualDate(String raw) {
        if (raw == null) return null;
        String val = raw.trim();
        if (val.matches("\\d{2}\\.\\d{2}\\.\\d{4}")) {
            String[] p = val.split("\\.");
            int d = parseIntSafe(p[0]), mo = parseIntSafe(p[1]), y = parseIntSafe(p[2]);
            if (isValidDate(d, mo, y)) return val;
        } else if (val.matches("\\d{4}-\\d{2}-\\d{2}")) {
            String[] p = val.split("-");
            int y = parseIntSafe(p[0]), mo = parseIntSafe(p[1]), d = parseIntSafe(p[2]);
            if (isValidDate(d, mo, y)) {
                return String.format(java.util.Locale.ROOT, "%02d.%02d.%04d", d, mo, y);
            }
        }
        return null;
    }

    private static int parseIntSafe(String s) {
        try { return Integer.parseInt(s); } catch (Exception e) { return -1; }
    }

    private static boolean isValidDate(int day, int month, int year) {
        return year >= 2000 && year <= 2100 && month >= 1 && month <= 12 && day >= 1 && day <= 31;
    }

    public static AlertDialog showManualDateDialog(Activity activity, DateCallback callback, CancelCallback cancel) {
        int pad = (int) (20 * activity.getResources().getDisplayMetrics().density);
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(pad, pad / 2, pad, 0);

        TextInputLayout til = new TextInputLayout(activity, null, com.google.android.material.R.style.Widget_MaterialComponents_TextInputLayout_OutlinedBox);
        til.setHint("TT.MM.JJJJ oder JJJJ-MM-TT");
        TextInputEditText input = new TextInputEditText(til.getContext());
        input.setInputType(InputType.TYPE_CLASS_DATETIME);
        til.addView(input);
        container.addView(til);

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle("MHD nicht erkannt")
                .setMessage("Bitte Mindesthaltbarkeitsdatum eingeben (z. B. 31.12.2026).")
                .setView(container)
                .setCancelable(false)
                .setPositiveButton("Übernehmen", null)
                .setNegativeButton("Abbrechen", (d, w) -> cancel.onCancel())
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String normalized = normalizeManualDate(input.getText() != null ? input.getText().toString() : "");
            if (normalized != null) {
                dialog.dismiss();
                callback.onDateEntered(normalized);
            } else {
                til.setError("Ungültiges Datum (z. B. 31.12.2026)");
            }
        });
        return dialog;
    }
}
