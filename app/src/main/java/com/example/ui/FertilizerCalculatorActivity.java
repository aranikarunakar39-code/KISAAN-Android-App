package com.example.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.R;
import com.example.data.AgronomyKnowledge;
import com.example.databinding.ActivityFertilizerCalculatorBinding;

import java.util.Locale;

public class FertilizerCalculatorActivity extends AppCompatActivity {
    private ActivityFertilizerCalculatorBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityFertilizerCalculatorBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, binding.getRoot(), binding.toolbar, null);

        binding.toolbar.setNavigationOnClickListener(v -> finish());

        binding.actvCrop.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, AgronomyKnowledge.CALCULATOR_CROPS));
        binding.actvCrop.setText(AgronomyKnowledge.CALCULATOR_CROPS[0], false);

        String[] units = {"Acres", "Hectares"};
        binding.actvUnit.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, units));
        binding.actvUnit.setText(units[0], false);

        binding.actvFertility.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_dropdown_item_1line, AgronomyKnowledge.FERTILITY_LEVELS));
        binding.actvFertility.setText(AgronomyKnowledge.FERTILITY_LEVELS[1], false);

        binding.btnCalcFertilizer.setOnClickListener(v -> calculate());
    }

    private void calculate() {
        String crop = binding.actvCrop.getText().toString().trim();
        String areaStr = binding.etArea.getText() != null ? binding.etArea.getText().toString().trim() : "";
        String unit = binding.actvUnit.getText().toString().trim();
        String fertility = binding.actvFertility.getText().toString().trim();

        double area;
        try {
            area = Double.parseDouble(areaStr);
        } catch (Exception e) {
            area = 0.0;
        }
        if (area <= 0.0) {
            Toast.makeText(this, getString(R.string.err_invalid_area), Toast.LENGTH_SHORT).show();
            return;
        }

        boolean isHectare = "Hectares".equalsIgnoreCase(unit);
        AgronomyKnowledge.FertilizerResult r =
                AgronomyKnowledge.calculateFertilizer(crop, area, fertility, isHectare);

        binding.cardFertResult.setVisibility(View.VISIBLE);
        binding.tvNpkSummary.setText(String.format(Locale.US,
                "Target NPK for %.2f %s %s\nN: %.1f kg • P₂O₅: %.1f kg • K₂O: %.1f kg",
                area, unit, crop, r.totalN, r.totalP, r.totalK));
        binding.tvBagsBreakdown.setText(String.format(Locale.US,
                "• DAP (18-46-0): %.1f kg  (≈ %.2f bags of 50 kg)\n"
                        + "• Urea (46%% N): %.1f kg  (≈ %.2f bags of 45 kg)\n"
                        + "• MOP (60%% K): %.1f kg  (≈ %.2f bags of 50 kg)",
                r.dapKg, r.dapBags50Kg, r.ureaKg, r.ureaBags45Kg, r.mopKg, r.mopBags50Kg));
        binding.tvSplitSchedule.setText(r.splitSchedule);
    }
}
