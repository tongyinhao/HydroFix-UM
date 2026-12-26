package com.ecocodelabs.hydrofixum.ai;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.ecocodelabs.hydrofixum.R;

import java.io.InputStream;

public class AiTestActivity extends AppCompatActivity {
    private EditText etApiKey;
    private EditText etModelId;
    private Spinner spFacilityHint;
    private ImageView ivPreview;
    private Button btnAnalyze;
    private ProgressBar progressBar;
    private TextView tvOutput;

    private Bitmap selectedBitmap;
    private GeminiLeakClassifierService activeService;

    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), this::loadImageFromUri);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_test);

        etApiKey = findViewById(R.id.etApiKey);
        etModelId = findViewById(R.id.etModelId);
        spFacilityHint = findViewById(R.id.spFacilityHint);
        ivPreview = findViewById(R.id.ivPreview);
        btnAnalyze = findViewById(R.id.btnAnalyze);
        progressBar = findViewById(R.id.progressBar);
        tvOutput = findViewById(R.id.tvOutput);

        ArrayAdapter<FacilityType> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                FacilityType.values()
        );
        spFacilityHint.setAdapter(adapter);
        spFacilityHint.setSelection(FacilityType.UNKNOWN.ordinal());

        Button btnPickImage = findViewById(R.id.btnPickImage);
        btnPickImage.setOnClickListener(v -> pickImageLauncher.launch("image/*"));
        btnAnalyze.setOnClickListener(v -> runClassification());
    }

    private void loadImageFromUri(Uri uri) {
        if (uri == null) {
            return;
        }
        try (InputStream stream = getContentResolver().openInputStream(uri)) {
            selectedBitmap = BitmapFactory.decodeStream(stream);
            if (selectedBitmap != null) {
                ivPreview.setImageBitmap(selectedBitmap);
                btnAnalyze.setEnabled(true);
            } else {
                Toast.makeText(this, "Could not decode image.", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Failed to load image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void runClassification() {
        if (selectedBitmap == null) {
            Toast.makeText(this, "Please pick an image first.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (activeService != null) {
            activeService.shutdown();
        }

        String apiKey = etApiKey.getText().toString().trim();
        String modelId = etModelId.getText().toString().trim();
        FacilityType hint = (FacilityType) spFacilityHint.getSelectedItem();

        progressBar.setVisibility(View.VISIBLE);
        btnAnalyze.setEnabled(false);
        tvOutput.setText("Analyzing...");

        activeService = new GeminiLeakClassifierService(apiKey, modelId);
        activeService.classifyAsync(selectedBitmap, hint, result -> {
            progressBar.setVisibility(View.GONE);
            btnAnalyze.setEnabled(true);
            tvOutput.setText(result.toDisplaySummary() + "\n\nJSON:\n" + result.toJsonString());
        });
    }

    @Override
    protected void onDestroy() {
        if (activeService != null) {
            activeService.shutdown();
        }
        super.onDestroy();
    }
}
