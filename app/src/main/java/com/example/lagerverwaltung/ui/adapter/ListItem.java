package com.example.lagerverwaltung.ui.adapter;

import com.example.lagerverwaltung.ui.models.Article;

public class ListItem {
    public static final int TYPE_CATEGORY = 0, TYPE_ARTICLE = 1;
    public int type;
    public String categoryName;
    public boolean isCollapsed;
    public Article article;

    public ListItem(String name, boolean collapsed) {
        type = TYPE_CATEGORY; categoryName = name; isCollapsed = collapsed;
    }
    public ListItem(Article a) {
        type = TYPE_ARTICLE; article = a;
    }
}
