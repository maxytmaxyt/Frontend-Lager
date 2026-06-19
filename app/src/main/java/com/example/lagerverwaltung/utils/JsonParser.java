package com.example.lagerverwaltung.utils;

import com.example.lagerverwaltung.ui.models.Article;
import com.example.lagerverwaltung.ui.models.MhdEntry;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class JsonParser {

    public static List<Article> parseArticles(String body) {
        List<Article> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONObject(body).getJSONArray("data");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                Article art = new Article(obj.getString("name"), obj.optString("kategorie", "Unsortiert"),
                        obj.optString("image_url", ""), obj.getInt("menge"), parseMhd(obj));
                art.id = obj.getInt("id");
                list.add(art);
            }
        } catch (Exception e) { e.printStackTrace(); }
        return list;
    }

    private static List<MhdEntry> parseMhd(JSONObject obj) throws Exception {
        List<MhdEntry> list = new ArrayList<>();
        if (obj.has("varianten")) {
            JSONArray vArr = obj.getJSONArray("varianten");
            for (int i = 0; i < vArr.length(); i++) {
                JSONObject vObj = vArr.getJSONObject(i);
                String name = vObj.getString("bezeichnung");
                if (vObj.has("bestand")) {
                    JSONArray bArr = vObj.getJSONArray("bestand");
                    for (int j = 0; j < bArr.length(); j++) {
                        JSONObject b = bArr.getJSONObject(j);
                        MhdEntry me = new MhdEntry(name, b.optString("mhd", "Kein MHD"), b.getInt("menge"));
                        me.id = b.getInt("id");
                        list.add(me);
                    }
                }
            }
        }
        return list;
    }
}
