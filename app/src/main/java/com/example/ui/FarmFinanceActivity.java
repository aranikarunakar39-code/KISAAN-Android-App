package com.example.ui;

import android.os.Bundle;
import android.view.Gravity;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.R;
import com.example.data.KisaanRepository;
import com.example.data.SessionManager;
import com.example.databinding.ActivityFarmFinanceBinding;
import com.example.model.FinanceEntry;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class FarmFinanceActivity extends AppCompatActivity {
    private ActivityFarmFinanceBinding binding;
    private KisaanRepository repository;
    private long farmerId;
    private String activeFilter = "ALL";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityFarmFinanceBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, binding.getRoot(), binding.toolbar, null);

        repository = new KisaanRepository(this);
        farmerId = new SessionManager(this).getFarmerId();

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.fabAddFinance.setOnClickListener(v -> showAddEntryDialog());

        binding.chipGroupFinanceFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipFinIncome) activeFilter = FinanceEntry.TYPE_INCOME;
            else if (id == R.id.chipFinExpense) activeFilter = FinanceEntry.TYPE_EXPENSE;
            else activeFilter = "ALL";
            refreshLedger();
        });

        refreshLedger();
    }

    private void refreshLedger() {
        double income = repository.getFinanceTotalByType(farmerId, FinanceEntry.TYPE_INCOME);
        double expense = repository.getFinanceTotalByType(farmerId, FinanceEntry.TYPE_EXPENSE);
        double net = income - expense;

        binding.tvNetBalance.setText(String.format(Locale.US, "₹%,.2f", net));
        binding.tvTotalIncome.setText(getString(R.string.label_income_total, String.format(Locale.US, "%,.0f", income)));
        binding.tvTotalExpense.setText(getString(R.string.label_expense_total, String.format(Locale.US, "%,.0f", expense)));

        float incW = (float) Math.max(0.05, income);
        float expW = (float) Math.max(0.05, expense);
        if (income == 0 && expense == 0) {
            incW = 1f;
            expW = 1f;
        }
        LinearLayout.LayoutParams lpInc = (LinearLayout.LayoutParams) binding.barIncome.getLayoutParams();
        LinearLayout.LayoutParams lpExp = (LinearLayout.LayoutParams) binding.barExpense.getLayoutParams();
        lpInc.weight = incW;
        lpExp.weight = expW;
        binding.barIncome.setLayoutParams(lpInc);
        binding.barExpense.setLayoutParams(lpExp);

        binding.containerFinanceEntries.removeAllViews();
        List<FinanceEntry> entries = repository.getFinanceEntries(farmerId, activeFilter);
        if (entries.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.empty_finance);
            empty.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(40), dp(20), dp(40));
            binding.containerFinanceEntries.addView(empty);
            return;
        }

        for (FinanceEntry e : entries) {
            boolean isInc = FinanceEntry.TYPE_INCOME.equals(e.type);
            MaterialCardView card = new MaterialCardView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            card.setLayoutParams(lp);
            card.setRadius(dp(16));
            card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.surface_card));
            card.setStrokeColor(ContextCompat.getColor(this, R.color.mint_divider));
            card.setStrokeWidth(dp(1));

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(12), dp(6), dp(12));

            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            left.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView title = new TextView(this);
            title.setText(e.title);
            title.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            title.setTextSize(14.5f);
            title.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView meta = new TextView(this);
            meta.setText(e.category + " • " + e.entryDate);
            meta.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            meta.setTextSize(12f);

            left.addView(title);
            left.addView(meta);

            TextView amount = new TextView(this);
            amount.setText(String.format(Locale.US, "%s₹%,.0f", isInc ? "+" : "-", e.amount));
            amount.setTextColor(ContextCompat.getColor(this,
                    isInc ? R.color.emerald_success : R.color.coral_danger));
            amount.setTextSize(15f);
            amount.setTypeface(null, android.graphics.Typeface.BOLD);

            ImageButton del = new ImageButton(this);
            del.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
            del.setBackgroundColor(0);
            del.setImageResource(R.drawable.ic_delete);
            del.setContentDescription(getString(R.string.btn_delete));
            del.setOnClickListener(v -> {
                repository.deleteFinanceEntry(e.id, farmerId);
                refreshLedger();
            });

            row.addView(left);
            row.addView(amount);
            row.addView(del);
            card.addView(row);
            binding.containerFinanceEntries.addView(card);
        }
    }

    private void showAddEntryDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(10), dp(20), dp(4));

        String[] types = {FinanceEntry.TYPE_EXPENSE, FinanceEntry.TYPE_INCOME};
        AutoCompleteTextView typeView = new AutoCompleteTextView(this);
        typeView.setHint(getString(R.string.hint_type));
        typeView.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, types));
        typeView.setText(FinanceEntry.TYPE_EXPENSE, false);
        typeView.setInputType(0);
        typeView.setOnClickListener(v -> typeView.showDropDown());

        String[] cats = {"Seeds", "Fertilizer", "Labor", "Irrigation", "Pesticide", "Equipment", "Harvest Sale", "Other"};
        AutoCompleteTextView catView = new AutoCompleteTextView(this);
        catView.setHint(getString(R.string.hint_category));
        catView.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, cats));
        catView.setText("Seeds", false);
        catView.setInputType(0);
        catView.setOnClickListener(v -> catView.showDropDown());

        EditText etTitle = new EditText(this);
        etTitle.setHint(getString(R.string.hint_finance_title));

        EditText etAmount = new EditText(this);
        etAmount.setHint(getString(R.string.hint_amount_rs));
        etAmount.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);

        form.addView(typeView);
        form.addView(catView);
        form.addView(etTitle);
        form.addView(etAmount);

        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.title_add_transaction))
                .setView(form)
                .setPositiveButton(R.string.btn_save, (dialog, which) -> {
                    String title = etTitle.getText().toString().trim();
                    double amt;
                    try {
                        amt = Double.parseDouble(etAmount.getText().toString().trim());
                    } catch (Exception e) {
                        amt = 0.0;
                    }
                    if (title.isEmpty() || amt <= 0.0) {
                        Toast.makeText(this, getString(R.string.err_finance_fields), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
                    repository.addFinanceEntry(farmerId, typeView.getText().toString().trim(),
                            catView.getText().toString().trim().isEmpty() ? "Other" : catView.getText().toString().trim(),
                            title, amt, today, "");
                    refreshLedger();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
