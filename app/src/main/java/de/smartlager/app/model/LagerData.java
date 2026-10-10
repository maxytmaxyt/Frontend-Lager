package de.smartlager.app.model;

import java.util.ArrayList;
import java.util.List;

public class LagerData {
    public List<Article> articles = new ArrayList<>();
    public List<String[]> lagerorte = new ArrayList<>();
    public List<String> categories = new ArrayList<>();
    public List<HistoryEntry> history = new ArrayList<>();
}
