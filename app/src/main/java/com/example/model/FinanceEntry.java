package com.example.model;

public class FinanceEntry {
    public static final String TYPE_INCOME = "INCOME";
    public static final String TYPE_EXPENSE = "EXPENSE";

    public final long id;
    public final long farmerId;
    public final String type;
    public final String category;
    public final String title;
    public final double amount;
    public final String entryDate;
    public final String notes;

    public FinanceEntry(long id, long farmerId, String type, String category,
                        String title, double amount, String entryDate, String notes) {
        this.id = id;
        this.farmerId = farmerId;
        this.type = type;
        this.category = category;
        this.title = title;
        this.amount = amount;
        this.entryDate = entryDate;
        this.notes = notes;
    }
}
