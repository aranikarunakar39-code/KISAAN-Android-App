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
import com.example.data.AgronomyKnowledge;
import com.example.data.KisaanRepository;
import com.example.data.SessionManager;
import com.example.databinding.ActivityMyCropsBinding;
import com.example.model.CropItem;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MyCropsActivity extends AppCompatActivity {
    private ActivityMyCropsBinding binding;
    private KisaanRepository repository;
    private long farmerId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMyCropsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.enable(this, binding.getRoot(), binding.toolbar, null);

        repository = new KisaanRepository(this);
        farmerId = new SessionManager(this).getFarmerId();

        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.fabAddCrop.setOnClickListener(v -> showAddCropDialog());
        refreshCrops();
    }

    private void refreshCrops() {
        binding.containerCrops.removeAllViews();
        List<CropItem> crops = repository.getCropsForFarmer(farmerId);
        if (crops.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.empty_my_crops);
            empty.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(48), dp(20), dp(48));
            binding.containerCrops.addView(empty);
            return;
        }

        for (CropItem c : crops) {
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
            card.setOnClickListener(v -> showStageDialog(c));

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), dp(14), dp(8), dp(14));

            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            left.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView title = new TextView(this);
            String label = c.name + (c.variety != null && !c.variety.isEmpty() ? " (" + c.variety + ")" : "");
            title.setText(label);
            title.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
            title.setTextSize(15.5f);
            title.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView stage = new TextView(this);
            stage.setText(String.format(Locale.US, "Stage: %s • %.2f acres", c.stage, c.areaAcres));
            stage.setTextColor(ContextCompat.getColor(this, R.color.mint_primary));
            stage.setTextSize(13f);
            stage.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView meta = new TextView(this);
            meta.setText(getString(R.string.label_planted_meta, c.plantedDate));
            meta.setTextColor(ContextCompat.getColor(this, R.color.text_muted));
            meta.setTextSize(11.5f);

            left.addView(title);
            left.addView(stage);
            left.addView(meta);

            ImageButton del = new ImageButton(this);
            del.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
            del.setBackgroundColor(0);
            del.setImageResource(R.drawable.ic_delete);
            del.setContentDescription(getString(R.string.btn_delete));
            del.setOnClickListener(v -> {
                repository.deleteCrop(c.id, farmerId);
                refreshCrops();
            });

            row.addView(left);
            row.addView(del);
            card.addView(row);
            binding.containerCrops.addView(card);
        }
    }

    private void showStageDialog(CropItem item) {
        String[] stages = AgronomyKnowledge.GROWTH_STAGES;
        int idx = 0;
        for (int i = 0; i < stages.length; i++) {
            if (stages[i].equals(item.stage)) {
                idx = i;
                break;
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.title_update_stage, item.name))
                .setSingleChoiceItems(stages, idx, (dialog, which) -> {
                    repository.updateCropStage(item.id, stages[which]);
                    dialog.dismiss();
                    refreshCrops();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private void showAddCropDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(10), dp(20), dp(4));

        AutoCompleteTextView etCrop = new AutoCompleteTextView(this);
        etCrop.setHint(getString(R.string.hint_crop_name));
        etCrop.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line,
                AgronomyKnowledge.CALCULATOR_CROPS));

        EditText etVariety = new EditText(this);
        etVariety.setHint(getString(R.string.hint_variety_opt));

        EditText etArea = new EditText(this);
        etArea.setHint(getString(R.string.hint_area_acres));
        etArea.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);

        AutoCompleteTextView etStage = new AutoCompleteTextView(this);
        etStage.setHint(getString(R.string.label_growth_stage));
        etStage.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line,
                AgronomyKnowledge.GROWTH_STAGES));
        etStage.setText("Seedling", false);
        etStage.setInputType(0);
        etStage.setOnClickListener(v -> etStage.showDropDown());

        EditText etNotes = new EditText(this);
        etNotes.setHint(getString(R.string.hint_plot_notes_opt));

        form.addView(etCrop);
        form.addView(etVariety);
        form.addView(etArea);
        form.addView(etStage);
        form.addView(etNotes);

        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.title_add_crop))
                .setView(form)
                .setPositiveButton(R.string.btn_save, (dialog, which) -> {
                    String name = etCrop.getText().toString().trim();
                    double area;
                    try {
                        area = Double.parseDouble(etArea.getText().toString().trim());
                    } catch (Exception e) {
                        area = 0.0;
                    }
                    if (name.isEmpty() || area <= 0.0) {
                        Toast.makeText(this, getString(R.string.err_crop_fields), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
                    repository.addCrop(farmerId, name, etVariety.getText().toString(),
                            area, etStage.getText().toString().trim().isEmpty() ? "Seedling" : etStage.getText().toString().trim(),
                            today, etNotes.getText().toString());
                    refreshCrops();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
