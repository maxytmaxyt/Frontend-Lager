package com.example.lagerverwaltung;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ScannerActivity extends AppCompatActivity {

    private PreviewView previewView;
    private ExecutorService cameraExecutor;
    private ImageCapture imageCapture;
    private BarcodeScanner barcodeScanner;
    private TextRecognizer textRecognizer;
    private boolean isProcessing = false;
    private boolean ocrMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scanner);

        previewView = findViewById(R.id.previewView);
        cameraExecutor = Executors.newSingleThreadExecutor();
        ocrMode = getIntent().getBooleanExtra("OCR_MODE", false);

        barcodeScanner = BarcodeScanning.getClient(new BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS).build());
        textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);

        TextView tvPrompt = findViewById(R.id.tvPrompt);
        View btnCapture = findViewById(R.id.btnCapture);
        View scannerFrame = findViewById(R.id.viewScannerFrame);

        if (ocrMode) {
            tvPrompt.setText("MHD deutlich fotografieren");
            btnCapture.setVisibility(View.VISIBLE);
            scannerFrame.setScaleY(0.5f); // Flacherer Rahmen für Datum
            btnCapture.setOnClickListener(v -> {
                v.setEnabled(false);
                takePhotoAndProcess();
            });
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, 101);
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(this);
        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();
                
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                imageCapture = new ImageCapture.Builder().build();

                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();

                analysis.setAnalyzer(cameraExecutor, image -> {
                    if (!ocrMode && !isProcessing) {
                        processBarcode(image);
                    } else {
                        image.close();
                    }
                });

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture, analysis);
            } catch (Exception e) {
                Log.e("Scanner", "Camera fail", e);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    @SuppressWarnings("UnsafeOptInUsageError")
    private void processBarcode(ImageProxy imageProxy) {
        if (imageProxy.getImage() == null) return;
        InputImage image = InputImage.fromMediaImage(imageProxy.getImage(), imageProxy.getImageInfo().getRotationDegrees());
        barcodeScanner.process(image)
                .addOnSuccessListener(barcodes -> {
                    for (Barcode b : barcodes) {
                        if (b.getRawValue() != null) {
                            isProcessing = true;
                            handleResult(b.getRawValue());
                            break;
                        }
                    }
                })
                .addOnCompleteListener(t -> imageProxy.close());
    }

    private void takePhotoAndProcess() {
        if (isProcessing) return;
        isProcessing = true;
        
        imageCapture.takePicture(cameraExecutor, new ImageCapture.OnImageCapturedCallback() {
            @Override
            public void onCaptureSuccess(@NonNull ImageProxy imageProxy) {
                processOcr(imageProxy);
            }
            @Override
            public void onError(@NonNull ImageCaptureException exception) {
                isProcessing = false;
                runOnUiThread(() -> Toast.makeText(ScannerActivity.this, "Fehler beim Foto", Toast.LENGTH_SHORT).show());
            }
        });
    }

    @SuppressWarnings("UnsafeOptInUsageError")
    private void processOcr(ImageProxy imageProxy) {
        if (imageProxy.getImage() == null) return;
        InputImage image = InputImage.fromMediaImage(imageProxy.getImage(), imageProxy.getImageInfo().getRotationDegrees());
        textRecognizer.process(image)
                .addOnSuccessListener(text -> {
                    String date = findDateInText(text.getText());
                    if (date != null) handleResult(date);
                    else {
                        isProcessing = false;
                        runOnUiThread(() -> Toast.makeText(ScannerActivity.this, "Kein Datum erkannt. Bitte nochmal versuchen.", Toast.LENGTH_LONG).show());
                    }
                })
                .addOnCompleteListener(t -> imageProxy.close());
    }

    private String findDateInText(String text) {
        // Bereinige Text von offensichtlichen Lesefehlern
        String cleanText = text.replace(",", ".").replace(" ", ".");
        
        // Verschiedene Datumsformate
        String[] patterns = {
            "(\\d{2})\\.(\\d{2})\\.(\\d{4})", // DD.MM.YYYY
            "(\\d{2})\\.(\\d{2})\\.(\\d{2})",   // DD.MM.YY
            "(\\d{4})-(\\d{2})-(\\d{2})"      // YYYY-MM-DD
        };

        for (String pattern : patterns) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(pattern).matcher(cleanText);
            if (m.find()) {
                if (pattern.contains("-")) return m.group(0); // Schon ISO
                
                String day = m.group(1);
                String month = m.group(2);
                String year = m.group(3);
                
                if (year != null && year.length() == 2) {
                    year = "20" + year; // Annahme 21. Jahrhundert
                }
                
                return year + "-" + month + "-" + day;
            }
        }
        
        // Sonderfall: Nur MM.YYYY oder MM/YYYY (oft bei MHD)
        java.util.regex.Matcher m2 = java.util.regex.Pattern.compile("(\\d{2})[./](\\d{4})").matcher(cleanText);
        if (m2.find()) {
            return m2.group(2) + "-" + m2.group(1) + "-01"; // Erster des Monats
        }

        return null;
    }

    private void handleResult(String result) {
        Intent i = new Intent();
        i.putExtra("SCAN_RESULT", result);
        setResult(RESULT_OK, i);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cameraExecutor.shutdown();
        barcodeScanner.close();
        textRecognizer.close();
    }
}
