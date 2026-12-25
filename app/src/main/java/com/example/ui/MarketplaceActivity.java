package com.example.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.R;
import com.example.data.KisaanRepository;
import com.example.data.SessionManager;
import com.example.databinding.ActivityMarketplaceBinding;
import com.example.model.Farmer;
import com.example.model.MarketplaceItem;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;
import java.util.Locale;

public class MarketplaceActivity extends AppCompatActivity {
    private ActivityMarketplaceBinding binding;
    private KisaanRepository repository;
    private Farmer currentFarmer;
    private String activeCategory = "All";
    private String activeQuery = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMarketplaceBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, binding.getRoot(), binding.toolbar, null);

        repository = new KisaanRepository(this);
        currentFarmer = repository.findFarmerById(new SessionManager(this).getFarmerId());

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.fabPostListing.setOnClickListener(v -> showPostDialog());

        binding.etSearchMarket.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                activeQuery = s != null ? s.toString() : "";
                refreshListings();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        binding.chipGroupMarketCat.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            int id = checkedIds.get(0);
            if (id == R.id.chipCatSeeds) activeCategory = "Seeds";
            else if (id == R.id.chipCatTools) activeCategory = "Tools";
            else if (id == R.id.chipCatInputs) activeCategory = "Inputs";
            else if (id == R.id.chipCatProduce) activeCategory = "Direct Produce";
            else activeCategory = "All";
            refreshListings();
        });

        refreshListings();
    }

    private void refreshListings() {
        binding.containerMarketItems.removeAllViews();
        List<MarketplaceItem> items = repository.getMarketplaceItems(activeCategory, activeQuery);
        if (items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.empty_marketplace);
            empty.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(40), dp(20), dp(40));
            binding.containerMarketItems.addView(empty);
            return;
        }

        for (MarketplaceItem item : items) {
            MaterialCardView card = new MaterialCardView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);
            card.setLayoutParams(lp);
            card.setRadius(dp(18));
            card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.surface_card));
            card.setStrokeColor(ContextCompat.getColor(this, R.color.mint_divider));
            card.setStrokeWidth(dp(1));

            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(16), dp(14), dp(16), dp(12));

            TextView badge = new TextView(this);
            badge.setText(item.category.toUpperCase(Locale.ROOT) + " • " + item.status);
            badge.setTextColor(ContextCompat.getColor(this,
                    "ACTIVE".equals(item.status) ? R.color.mint_primary : R.color.text_muted));
            badge.setTextSize(11.5f);
            badge.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView title = new TextView(this);
            title.setText(item.title);
            title.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            title.setTextSize(16f);
            title.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView price = new TextView(this);
            price.setText(String.format(Locale.US, "₹%,.0f / %s", item.priceInr, item.unit));
            price.setTextColor(ContextCompat.getColor(this, R.color.emerald_success));
            price.setTextSize(15f);
            price.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView seller = new TextView(this);
            seller.setText(item.sellerName + " • " + item.district + ", " + item.state);
            seller.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            seller.setTextSize(12f);

            body.addView(badge);
            body.addView(title);
            body.addView(price);
            body.addView(seller);
            if (item.description != null && !item.description.isEmpty()) {
                TextView desc = new TextView(this);
                desc.setText(item.description);
                desc.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
                desc.setTextSize(13f);
                desc.setPadding(0, dp(4), 0, 0);
                body.addView(desc);
            }

            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.setPadding(0, dp(8), 0, 0);

            MaterialButton btnCall = new MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            btnCall.setText(R.string.btn_call_seller);
            btnCall.setMinimumHeight(dp(48));
            btnCall.setOnClickListener(v -> {
                Intent dial = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + item.sellerPhone));
                startActivity(dial);
            });
            actions.addView(btnCall);

            if (currentFarmer != null && item.sellerFarmerId == currentFarmer.id) {
                MaterialButton btnDelete = new MaterialButton(this, null, com.google.android.material.R.attr.borderlessButtonStyle);
                btnDelete.setText(R.string.btn_delete);
                btnDelete.setMinimumHeight(dp(48));
                btnDelete.setTextColor(ContextCompat.getColor(this, R.color.coral_danger));
                btnDelete.setOnClickListener(v -> {
                    repository.deleteMarketplaceItem(item.id);
                    refreshListings();
                });
                actions.addView(btnDelete);
            }

            body.addView(actions);
            card.addView(body);
            binding.containerMarketItems.addView(card);
        }
    }

    private void showPostDialog() {
        if (currentFarmer == null) return;
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(10), dp(20), dp(4));

        EditText etTitle = new EditText(this);
        etTitle.setHint(getString(R.string.hint_listing_title));

        String[] cats = {"Seeds", "Tools", "Inputs", "Direct Produce"};
        AutoCompleteTextView catView = new AutoCompleteTextView(this);
        catView.setHint(getString(R.string.hint_category));
        catView.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, cats));
        catView.setText("Seeds", false);
        catView.setInputType(0);
        catView.setOnClickListener(v -> catView.showDropDown());

        EditText etPrice = new EditText(this);
        etPrice.setHint(getString(R.string.hint_price_rs));
        etPrice.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);

        EditText etUnit = new EditText(this);
        etUnit.setHint(getString(R.string.hint_unit_example));

        EditText etDesc = new EditText(this);
        etDesc.setHint(getString(R.string.hint_details_opt));

        form.addView(etTitle);
        form.addView(catView);
        form.addView(etPrice);
        form.addView(etUnit);
        form.addView(etDesc);

        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.title_post_listing))
                .setView(form)
                .setPositiveButton(R.string.btn_save, (dialog, which) -> {
                    String title = etTitle.getText().toString().trim();
                    String unit = etUnit.getText().toString().trim();
                    double price;
                    try {
                        price = Double.parseDouble(etPrice.getText().toString().trim());
                    } catch (Exception e) {
                        price = 0.0;
                    }
                    if (title.isEmpty() || unit.isEmpty() || price <= 0.0) {
                        Toast.makeText(this, getString(R.string.err_marketplace_fields), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    repository.addMarketplaceItem(currentFarmer.id, currentFarmer.fullName,
                            currentFarmer.phone, title, catView.getText().toString().trim(),
                            price, unit, currentFarmer.state, currentFarmer.district,
                            etDesc.getText().toString().trim());
                    refreshListings();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
