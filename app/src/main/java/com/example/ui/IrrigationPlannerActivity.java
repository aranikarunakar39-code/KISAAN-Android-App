package com.example.ui;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.R;
import com.example.data.AgronomyKnowledge;
import com.example.data.KisaanRepository;
import com.example.data.SessionManager;
import com.example.databinding.ActivityIrrigationPlannerBinding;
import com.example.model.IrrigationPlan;
import com.google.android.material.card.MaterialCardView;

import java.util.List;
import java.util.Locale;

public class IrrigationPlannerActivity extends AppCompatActivity {
    private ActivityIrrigationPlannerBinding binding;
    private KisaanRepository repository;
    private long farmerId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityIrrigationPlannerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, binding.getRoot(), binding.toolbar, null);

        repository = new KisaanRepository(this);
        farmerId = new SessionManager(this).getFarmerId();

        binding.toolbar.setNavigationOnClickListener(v -> finish());

        binding.actvIrrCrop.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, AgronomyKnowledge.CALCULATOR_CROPS));
        binding.actvIrrCrop.setText(AgronomyKnowledge.CALCULATOR_CROPS[0], false);

        binding.actvIrrSoil.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, AgronomyKnowledge.SOIL_TYPES));
        binding.actvIrrSoil.setText(AgronomyKnowledge.SOIL_TYPES[1], false);

        binding.actvIrrStage.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, AgronomyKnowledge.GROWTH_STAGES));
        binding.actvIrrStage.setText(AgronomyKnowledge.GROWTH_STAGES[1], false);

        binding.btnCalcIrrigation.setOnClickListener(v -> calculateAndSave());
        refreshSavedPlans();
    }

    private void calculateAndSave() {
        String crop = binding.actvIrrCrop.getText().toString().trim();
        String soil = binding.actvIrrSoil.getText().toString().trim();
        String stage = binding.actvIrrStage.getText().toString().trim();
        String areaStr = binding.etIrrArea.getText() != null ? binding.etIrrArea.getText().toString().trim() : "";

        double area;
        try {
            area = Double.parseDouble(areaStr);
        } catch (Exception e) {
            area = 0.0;
        }
        if (area <= 0.0) {
            Toast.makeText(this, getString(R.string.err_invalid_acreage), Toast.LENGTH_SHORT).show();
            return;
        }

        AgronomyKnowledge.IrrigationResult r = AgronomyKnowledge.calculateIrrigation(crop, soil, stage, area);
        binding.cardIrrResult.setVisibility(View.VISIBLE);
        binding.tvIrrResult.setText(String.format(Locale.US,
                "Recommended: %s\n"
                        + "Water per cycle: %,.0f Liters (%.1f mm depth)\n"
                        + "Irrigation interval: Every %d days\n\n%s",
                r.method, r.waterLitersPerCycle, r.waterMmPerCycle, r.intervalDays, r.guidance));

        if (farmerId > 0L) {
            repository.saveIrrigationPlan(farmerId, crop, soil, area,
                    r.waterLitersPerCycle, r.intervalDays, r.method);
            Toast.makeText(this, R.string.msg_saved, Toast.LENGTH_SHORT).show();
            refreshSavedPlans();
        }
    }

    private void refreshSavedPlans() {
        binding.containerSavedPlans.removeAllViews();
        if (farmerId <= 0L) return;
        List<IrrigationPlan> plans = repository.getIrrigationPlans(farmerId);
        if (plans.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.empty_irrigation);
            empty.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(16), dp(24), dp(16), dp(24));
            binding.containerSavedPlans.addView(empty);
            return;
        }

        for (IrrigationPlan p : plans) {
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
            row.setPadding(dp(14), dp(12), dp(8), dp(12));

            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            left.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView title = new TextView(this);
            title.setText(String.format(Locale.US, "%s • %.1f ac (%s)", p.cropName, p.areaAcres, p.soilType));
            title.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            title.setTextSize(14f);
            title.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView meta = new TextView(this);
            meta.setText(String.format(Locale.US, "%,.0f L every %d days • %s",
                    p.waterLitersPerCycle, p.intervalDays, p.recommendedMethod));
            meta.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            meta.setTextSize(12f);

            left.addView(title);
            left.addView(meta);

            ImageButton del = new ImageButton(this);
            del.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
            del.setBackgroundColor(0);
            del.setImageResource(R.drawable.ic_delete);
            del.setContentDescription(getString(R.string.btn_delete));
            del.setOnClickListener(v -> {
                repository.deleteIrrigationPlan(p.id, farmerId);
                refreshSavedPlans();
            });

            row.addView(left);
            row.addView(del);
            card.addView(row);
            binding.containerSavedPlans.addView(card);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
