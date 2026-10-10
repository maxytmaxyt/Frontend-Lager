package de.smartlager.app.model;

import java.util.Locale;

public class OffProduct {
    public final String barcode;
    public final String productName;
    public final String brand;
    public final String category;
    public final String weight;

    public OffProduct(String barcode, String productName, String brand, String category, String weight) {
        this.barcode = barcode != null ? barcode.trim() : "";
        this.productName = productName != null ? productName.trim() : "";
        this.brand = brand != null ? brand.trim() : "";
        this.category = category != null ? category.trim() : "";
        this.weight = weight != null ? weight.trim() : "";
    }

    public String getDisplayName() {
        if (productName.isEmpty()) {
            return !brand.isEmpty() ? brand : "Unbekannt";
        }
        if (!brand.isEmpty() && !productName.toLowerCase(Locale.ROOT).contains(brand.toLowerCase(Locale.ROOT).split(",")[0].trim())) {
            return brand.split(",")[0].trim() + " " + productName;
        }
        return productName;
    }
}
