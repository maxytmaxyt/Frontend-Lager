package com.example.lagerverwaltung.utils;

import android.app.Activity;
import android.text.InputType;
import android.widget.EditText;
import android.widget.Toast;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.Calendar;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class OcrUtils {

    public interface DateCallback { void onDateEntered(String date); }
    public interface CancelCallback { void onCancel(); }

    public static String findDateInText(String text) {
        String cleanText = text.replace(",", ".").replace(" ", ".");
        String[] patterns = { "(\\d{2})\\.(\\d{2})\\.(\\d{4})", "(\\d{2})\\.(\\d{2})\\.(\\d{2})", "(\\d{4})-(\\d{2})-(\\d{2})" };
        for (String p : patterns) {
            Matcher m = Pattern.compile(p).matcher(cleanText);
            if (m.find()) {
                if (p.contains("-")) return m.group(0);
                String d = m.group(1), mo = m.group(2), y = m.group(3);
                if (y.length() == 2) y = "20" + y;
                return y + "-" + mo + "-" + d;
            }
        }
        Matcher m2 = Pattern.compile("(\\d{2})[./](\\d{4})").matcher(cleanText);
        if (m2.find()) return m2.group(2) + "-" + m2.group(1) + "-01";
        return null;
    }

    public static androidx.appcompat.app.AlertDialog showManualDateDialog(Activity activity, DateCallback callback, CancelCallback cancel) {
        EditText input = new EditText(activity);
        input.setHint("YYYY-MM-DD");
        input.setInputType(InputType.TYPE_CLASS_DATETIME);
        input.setText(Calendar.getInstance().get(Calendar.YEAR) + "-");
        input.setSelection(input.getText().length());

        return new MaterialAlertDialogBuilder(activity).setTitle("MHD nicht erkannt").setMessage("JJJJ-MM-TT eingeben")
                .setView(input).setCancelable(false)
                .setPositiveButton("Übernehmen", (d, w) -> {
                    String val = input.getText().toString().trim();
                    if (val.matches("\\d{4}-\\d{2}-\\d{2}")) callback.onDateEntered(val);
                    else { Toast.makeText(activity, "Format falsch!", Toast.LENGTH_SHORT).show(); cancel.onCancel(); }
                })
                .setNegativeButton("Abbrechen", (d, w) -> cancel.onCancel()).show();
    }
}
