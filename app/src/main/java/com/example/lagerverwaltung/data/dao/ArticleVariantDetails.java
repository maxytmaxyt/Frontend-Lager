package com.example.lagerverwaltung.data.dao;

public class ArticleVariantDetails {
    public String productName;
    public String variantName;
    public String category;
    public String imageUrl;
    public int totalQuantity;

    public ArticleVariantDetails() {}

    public ArticleVariantDetails(String productName, String variantName, String category, String imageUrl, int totalQuantity) {
        this.productName = productName;
        this.variantName = variantName;
        this.category = category;
        this.imageUrl = imageUrl;
        this.totalQuantity = totalQuantity;
    }
}
