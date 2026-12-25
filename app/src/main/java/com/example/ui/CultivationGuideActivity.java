package com.example.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.R;
import com.example.data.AgronomyKnowledge;
import com.example.databinding.ActivityCultivationGuideBinding;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;
import java.util.Locale;

public class CultivationGuideActivity extends AppCompatActivity {
    private ActivityCultivationGuideBinding binding;
    private List<AgronomyKnowledge.CultivationGuide> allGuides;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCultivationGuideBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, binding.getRoot(), binding.toolbar, null);

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        allGuides = AgronomyKnowledge.getAllGuides();

        binding.etSearchGuide.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                renderGuides(s != null ? s.toString() : "");
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        renderGuides("");
    }

    private void renderGuides(String query) {
        binding.containerGuides.removeAllViews();
        String q = query.trim().toLowerCase(Locale.ROOT);
        for (AgronomyKnowledge.CultivationGuide g : allGuides) {
            if (!q.isEmpty() && !g.crop.toLowerCase(Locale.ROOT).contains(q)
                    && !g.season.toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            MaterialCardView card = new MaterialCardView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);
            card.setLayoutParams(lp);
            card.setRadius(dp(18));
            card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.surface_card));
            card.setStrokeColor(ContextCompat.getColor(this, R.color.mint_divider));
            card.setStrokeWidth(dp(1));
            card.setClickable(true);
            card.setFocusable(true);

            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(16), dp(14), dp(16), dp(14));

            TextView title = new TextView(this);
            title.setText(g.crop);
            title.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            title.setTextSize(16f);
            title.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView meta = new TextView(this);
            meta.setText(g.season + " • " + g.durationDays);
            meta.setTextColor(ContextCompat.getColor(this, R.color.mint_primary));
            meta.setTextSize(12.5f);
            meta.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView sub = new TextView(this);
            sub.setText(getString(R.string.label_soil_prefix, g.soil));
            sub.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            sub.setTextSize(13f);
            sub.setPadding(0, dp(4), 0, 0);

            body.addView(title);
            body.addView(meta);
            body.addView(sub);
            card.addView(body);
            card.setOnClickListener(v -> showDetailDialog(g));
            binding.containerGuides.addView(card);
        }
    }

    private void showDetailDialog(AgronomyKnowledge.CultivationGuide g) {
        String details = "Season: " + g.season + "\n"
                + "Duration: " + g.durationDays + "\n\n"
                + "Soil Preparation:\n" + g.soil + "\n\n"
                + "Seed Rate / Acre:\n" + g.seedRatePerAcre + "\n\n"
                + "Spacing:\n" + g.spacing + "\n\n"
                + "Irrigation:\n" + g.irrigation + "\n\n"
                + "Nutrients:\n" + g.nutrients + "\n\n"
                + "Pest & Disease Care:\n" + g.pestsAndDisease + "\n\n"
                + "Harvest Indicator:\n" + g.harvestTip;

        new MaterialAlertDialogBuilder(this)
                .setTitle(g.crop + " Playbook")
                .setMessage(details)
                .setPositiveButton(R.string.btn_close, null)
                .show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
