package de.smartlager.app.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.util.Size;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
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
import de.smartlager.app.R;
import de.smartlager.app.utils.OcrUtils;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ScannerActivity extends AppCompatActivity {
    private static final int CAMERA_PERMISSION_CODE = 101;

    private PreviewView previewView;
    private ExecutorService cameraExecutor;
    private ImageCapture imageCapture;
    private Camera boundCamera;
    private BarcodeScanner barcodeScanner;
    private TextRecognizer textRecognizer;
    private AlertDialog mhdDialog;
    private View btnCapture;
    private boolean isProcessing = false;
    private boolean ocrMode = false;
    private boolean torchEnabled = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(
            this,
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        );
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scanner);
        View root = findViewById(android.R.id.content);
        if (root != null) {
            ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
                Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return insets;
            });
        }
        previewView = findViewById(R.id.previewView);
        cameraExecutor = Executors.newSingleThreadExecutor();
        ocrMode = getIntent().getBooleanExtra("OCR_MODE", false);
        barcodeScanner = BarcodeScanning.getClient(
            new BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS).build()
        );
        textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        setupUI();

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_CODE);
        }
    }

    private void setupUI() {
        TextView tvPrompt = findViewById(R.id.tvPrompt);
        btnCapture = findViewById(R.id.btnCapture);
        View scannerFrame = findViewById(R.id.viewScannerFrame);

        View btnClose = findViewById(R.id.btnScannerClose);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> finish());
        }

        View btnFlash = findViewById(R.id.btnToggleFlash);
        if (btnFlash != null) {
            btnFlash.setOnClickListener(v -> toggleTorch());
        }

        if (ocrMode) {
            tvPrompt.setText("MHD deutlich in den Rahmen halten und Foto aufnehmen");
            btnCapture.setVisibility(View.VISIBLE);
            scannerFrame.setScaleY(0.55f);
            btnCapture.setOnClickListener(v -> {
                v.setEnabled(false);
                takePhotoAndProcess();
            });
        }
    }

    private void toggleTorch() {
        if (boundCamera == null || !boundCamera.getCameraInfo().hasFlashUnit()) {
            Toast.makeText(this, "Kein Blitzlicht verfügbar", Toast.LENGTH_SHORT).show();
            return;
        }
        torchEnabled = !torchEnabled;
        boundCamera.getCameraControl().enableTorch(torchEnabled);
        ImageView ivFlash = findViewById(R.id.ivFlashIcon);
        if (ivFlash != null) {
            ivFlash.setColorFilter(torchEnabled ? 0xFFFACC15 : 0xFFFFFFFF);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startCamera();
            } else {
                Toast.makeText(this, "Kameraberechtigung wird zum Scannen benötigt", Toast.LENGTH_LONG).show();
                finish();
            }
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                ProcessCameraProvider provider = future.get();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());
                imageCapture = new ImageCapture.Builder().build();
                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                        .setTargetResolution(new Size(1280, 720))
                        .build();
                analysis.setAnalyzer(cameraExecutor, image -> {
                    if (!ocrMode && !isProcessing) {
                        processBarcode(image);
                    } else {
                        image.close();
                    }
                });
                provider.unbindAll();
                boundCamera = provider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture,
                    analysis
                );
            } catch (Exception e) {
                Log.e("Scanner", "Camera fail", e);
                Toast.makeText(this, "Kamera konnte nicht gestartet werden", Toast.LENGTH_SHORT).show();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    @SuppressWarnings("UnsafeOptInUsageError")
    private void processBarcode(ImageProxy imageProxy) {
        if (imageProxy.getImage() == null) {
            imageProxy.close();
            return;
        }
        InputImage image = InputImage.fromMediaImage(imageProxy.getImage(), imageProxy.getImageInfo().getRotationDegrees());
        barcodeScanner.process(image)
            .addOnSuccessListener(barcodes -> {
                for (Barcode b : barcodes) {
                    if (b.getRawValue() != null && !b.getRawValue().trim().isEmpty()) {
                        isProcessing = true;
                        handleResult(b.getRawValue());
                        break;
                    }
                }
            })
            .addOnCompleteListener(t -> imageProxy.close());
    }

    private void takePhotoAndProcess() {
        if (isProcessing || imageCapture == null) {
            if (btnCapture != null) btnCapture.setEnabled(true);
            return;
        }
        isProcessing = true;
        imageCapture.takePicture(cameraExecutor, new ImageCapture.OnImageCapturedCallback() {
            @Override
            public void onCaptureSuccess(@NonNull ImageProxy proxy) {
                processOcr(proxy);
            }

            @Override
            public void onError(@NonNull ImageCaptureException e) {
                isProcessing = false;
                runOnUiThread(() -> {
                    if (btnCapture != null) btnCapture.setEnabled(true);
                    Toast.makeText(ScannerActivity.this, "Aufnahme fehlgeschlagen", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    @SuppressWarnings("UnsafeOptInUsageError")
    private void processOcr(ImageProxy proxy) {
        if (proxy.getImage() == null) {
            proxy.close();
            isProcessing = false;
            runOnUiThread(() -> {
                if (btnCapture != null) btnCapture.setEnabled(true);
            });
            return;
        }
        InputImage image = InputImage.fromMediaImage(proxy.getImage(), proxy.getImageInfo().getRotationDegrees());
        textRecognizer.process(image)
            .addOnSuccessListener(text -> {
                String date = OcrUtils.findDateInText(text.getText());
                if (date != null) {
                    handleResult(date);
                } else {
                    runOnUiThread(() -> mhdDialog = OcrUtils.showManualDateDialog(
                        this,
                        this::handleResult,
                        () -> {
                            isProcessing = false;
                            if (btnCapture != null) btnCapture.setEnabled(true);
                        }
                    ));
                }
            })
            .addOnFailureListener(e -> {
                isProcessing = false;
                runOnUiThread(() -> {
                    if (btnCapture != null) btnCapture.setEnabled(true);
                    Toast.makeText(ScannerActivity.this, "Texterkennung fehlgeschlagen", Toast.LENGTH_SHORT).show();
                });
            })
            .addOnCompleteListener(t -> proxy.close());
    }

    private void handleResult(String result) {
        Intent i = new Intent();
        i.putExtra("SCAN_RESULT", result);
        setResult(RESULT_OK, i);
        finish();
    }

    @Override
    protected void onDestroy() {
        if (mhdDialog != null && mhdDialog.isShowing()) {
            mhdDialog.dismiss();
        }
        super.onDestroy();
        cameraExecutor.shutdown();
        barcodeScanner.close();
        textRecognizer.close();
    }
}
