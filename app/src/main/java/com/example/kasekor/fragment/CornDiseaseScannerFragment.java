package com.example.kasekor.fragment;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.TranslateAnimation;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.kasekor.HomeActivity;
import com.example.kasekor.R;
import com.example.kasekor.databinding.FragmentCornDiseaseScannerBinding;
import com.example.kasekor.model.DetectionResult;
import com.example.kasekor.model.ApiDetection;
import com.example.kasekor.model.PredictionResponse;
import com.example.kasekor.model.ModelInfo;
import com.example.kasekor.model.SwitchModelRequest;
import com.example.kasekor.model.SwitchModelResponse;
import com.example.kasekor.service.CornDiseaseApiService;
import com.example.kasekor.util.CornDiseaseApiClient;
import com.google.common.util.concurrent.ListenableFuture;

import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.ArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.example.kasekor.CornDiseaseDetailActivity;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CornDiseaseScannerFragment extends Fragment {

    private static final String TAG = "CornDiseaseScanner";

    private FragmentCornDiseaseScannerBinding binding;
    private ProcessCameraProvider cameraProvider;
    private Camera camera;
    private boolean isFlashOn = false;
    private Bitmap currentScanBitmap;
    private DetectionResult currentResult;
    private CornDiseaseApiService apiService;
    private List<ModelInfo> availableModels = new ArrayList<>();
    private String activeModelKey = "yolo26s"; // default
    private String activeModelName = "YOLO26s";
    private ExecutorService analysisExecutor = Executors.newSingleThreadExecutor();
    private boolean isAnalyzing = false;

    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    startCamera();
                } else {
                    Toast.makeText(getContext(), "Camera permission is required", Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<Intent> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == android.app.Activity.RESULT_OK && result.getData() != null) {
                    Uri imageUri = result.getData().getData();
                    handleSelectedImage(imageUri);
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentCornDiseaseScannerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        initApiService();
        setupClickListeners();
        startScannerAnimation();
        checkPermissionAndStartCamera();
    }

    private void initApiService() {
        apiService = CornDiseaseApiClient.getApiService();
        fetchAvailableModels();
    }

    private void fetchAvailableModels() {
        apiService.getModels().enqueue(new Callback<List<ModelInfo>>() {
            @Override
            public void onResponse(Call<List<ModelInfo>> call, Response<List<ModelInfo>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    availableModels = response.body();
                    for (ModelInfo info : availableModels) {
                        if (info.isActive()) {
                            activeModelKey = info.getKey();
                            activeModelName = info.getName();
                            updateModelSelectorUI();
                            break;
                        }
                    }
                } else {
                    Log.e(TAG, "Failed to load models from server");
                }
            }

            @Override
            public void onFailure(Call<List<ModelInfo>> call, Throwable t) {
                Log.e(TAG, "Error fetching models", t);
            }
        });
    }

    private void updateModelSelectorUI() {
        if (binding != null && getActivity() != null) {
            getActivity().runOnUiThread(() -> binding.tvSelectedModel.setText(activeModelName));
        }
    }


    private void setupClickListeners() {
        // Hide bottom nav for full-screen scanning experience
        if (getActivity() instanceof HomeActivity) {
            ((HomeActivity) getActivity()).hideBottomNavigation();
        }

        binding.btnBack.setOnClickListener(v -> {
            if (getActivity() != null) {
                getActivity().getSupportFragmentManager().popBackStack();
            }
        });

        binding.btnGallery.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            pickImageLauncher.launch(intent);
        });

        binding.btnFlash.setOnClickListener(v -> toggleFlash());

        binding.btnScan.setOnClickListener(v -> {
            if (binding.ivCapturedImage.getVisibility() == View.VISIBLE) {
                // Reset from gallery mode back to camera
                resetToCamera();
            } else {
                // Start analyzing the next camera frame
                isAnalyzing = true;
                binding.tvStatus.setText("កំពុងវិភាគ...");
                binding.tvStatus.setVisibility(View.VISIBLE);
                binding.analyzingOverlay.setVisibility(View.VISIBLE);
                binding.resultCard.setVisibility(View.GONE);
            }
        });

        binding.btnScanAgain.setOnClickListener(v -> {
            resetToCamera();
        });

        binding.btnViewDetails.setOnClickListener(v -> {
            if (currentScanBitmap != null && currentResult != null) {
                try {
                    // Save to cache
                    java.io.File cachePath = new java.io.File(requireContext().getCacheDir(), "images");
                    cachePath.mkdirs();
                    java.io.File file = new java.io.File(cachePath, "temp_scan.jpg");
                    java.io.FileOutputStream stream = new java.io.FileOutputStream(file);
                    currentScanBitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream);
                    stream.close();

                    android.content.Intent intent = new android.content.Intent(requireContext(), CornDiseaseDetailActivity.class);
                    intent.putExtra("label", currentResult.label);
                    intent.putExtra("confidence", currentResult.confidence);
                    intent.putExtra("imagePath", file.getAbsolutePath());
                    startActivity(intent);
                } catch (Exception e) {
                    Log.e(TAG, "Failed to launch detail activity", e);
                }
            }
        });

        binding.modelSelectorContainer.setOnClickListener(v -> showModelSelectionDialog());
    }

    private void showModelSelectionDialog() {
        if (availableModels.isEmpty()) {
            Toast.makeText(getContext(), "កំពុងទាញយកម៉ូដែលពីម៉ាស៊ីនមេ...", Toast.LENGTH_SHORT).show();
            fetchAvailableModels();
            return;
        }

        String[] modelNames = new String[availableModels.size()];
        int selectedIndex = -1;
        for (int i = 0; i < availableModels.size(); i++) {
            ModelInfo model = availableModels.get(i);
            modelNames[i] = model.getName() + " - " + model.getDescription();
            if (model.getKey().equals(activeModelKey)) {
                selectedIndex = i;
            }
        }

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle("ជ្រើសរើសម៉ូដែលវិភាគ")
                .setSingleChoiceItems(modelNames, selectedIndex, (dialog, which) -> {
                    dialog.dismiss();
                    switchActiveModel(availableModels.get(which));
                })
                .setNegativeButton("បោះបង់", null)
                .show();
    }

    private void switchActiveModel(ModelInfo selectedModel) {
        binding.tvStatus.setText("កំពុងប្តូរម៉ូដែល...");
        binding.tvStatus.setVisibility(View.VISIBLE);
        binding.analyzingOverlay.setVisibility(View.VISIBLE);

        apiService.switchModel(new SwitchModelRequest(selectedModel.getKey())).enqueue(new Callback<SwitchModelResponse>() {
            @Override
            public void onResponse(Call<SwitchModelResponse> call, Response<SwitchModelResponse> response) {
                binding.analyzingOverlay.setVisibility(View.GONE);
                binding.tvStatus.setVisibility(View.GONE);
                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                    activeModelKey = selectedModel.getKey();
                    activeModelName = selectedModel.getName();
                    updateModelSelectorUI();
                    Toast.makeText(getContext(), "បានប្តូរទៅម៉ូដែល " + activeModelName, Toast.LENGTH_SHORT).show();
                    fetchAvailableModels();
                } else {
                    Toast.makeText(getContext(), "ប្តូរម៉ូដែលមិនបានសម្រេច", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<SwitchModelResponse> call, Throwable t) {
                binding.analyzingOverlay.setVisibility(View.GONE);
                binding.tvStatus.setVisibility(View.GONE);
                Toast.makeText(getContext(), "កំហុសបណ្តាញ: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void resetToCamera() {
        binding.ivCapturedImage.setVisibility(View.GONE);
        binding.previewView.setVisibility(View.VISIBLE);
        binding.tvStatus.setText("ដាក់ស្លឹកពោតក្នុងស៊ុម");
        binding.tvStatus.setVisibility(View.VISIBLE);
        binding.resultCard.setVisibility(View.GONE);
        binding.analyzingOverlay.setVisibility(View.GONE);
        binding.scanFrameContainer.setVisibility(View.VISIBLE);
        startCamera();
    }

    private void startScannerAnimation() {
        TranslateAnimation animation = new TranslateAnimation(
                Animation.RELATIVE_TO_PARENT, 0.0f,
                Animation.RELATIVE_TO_PARENT, 0.0f,
                Animation.RELATIVE_TO_PARENT, 0.0f,
                Animation.RELATIVE_TO_PARENT, 0.9f
        );
        animation.setDuration(2000);
        animation.setRepeatCount(Animation.INFINITE);
        animation.setRepeatMode(Animation.REVERSE);
        binding.scannerLine.startAnimation(animation);
    }

    private void checkPermissionAndStartCamera() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            requestPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture =
                ProcessCameraProvider.getInstance(requireContext());

        cameraProviderFuture.addListener(() -> {
            try {
                cameraProvider = cameraProviderFuture.get();
                bindCameraUseCases(cameraProvider);
            } catch (ExecutionException | InterruptedException e) {
                Log.e(TAG, "Camera setup failed", e);
            }
        }, ContextCompat.getMainExecutor(requireContext()));
    }

    private void bindCameraUseCases(@NonNull ProcessCameraProvider cameraProvider) {
        Preview preview = new Preview.Builder().build();
        CameraSelector cameraSelector = new CameraSelector.Builder()
                .requireLensFacing(CameraSelector.LENS_FACING_BACK)
                .build();

        preview.setSurfaceProvider(binding.previewView.getSurfaceProvider());

        ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                .setTargetResolution(new android.util.Size(640, 640))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build();

        imageAnalysis.setAnalyzer(analysisExecutor, image -> {
            if (isAnalyzing && apiService != null) {
                analyzeImage(image);
            } else {
                image.close();
            }
        });

        cameraProvider.unbindAll();
        camera = cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageAnalysis);
    }

    private void analyzeImage(ImageProxy image) {
        try {
            Bitmap bitmap = toBitmap(image);
            image.close();

            if (bitmap != null) {
                if (getActivity() != null && isAdded()) {
                    Bitmap finalDisplayBitmap = bitmap.copy(bitmap.getConfig(), true);

                    getActivity().runOnUiThread(() -> {
                        currentScanBitmap = finalDisplayBitmap;
                        
                        // Show snapshot in UI
                        binding.ivCapturedImage.setImageBitmap(finalDisplayBitmap);
                        binding.ivCapturedImage.setVisibility(View.VISIBLE);
                        binding.previewView.setVisibility(View.GONE);

                        // Show loading state
                        binding.tvStatus.setText("កំពុងវិភាគ...");
                        binding.tvStatus.setVisibility(View.VISIBLE);
                        binding.analyzingOverlay.setVisibility(View.VISIBLE);
                        binding.resultCard.setVisibility(View.GONE);

                        performPrediction(finalDisplayBitmap);
                    });
                }
                bitmap.recycle();
            }
        } catch (Exception e) {
            Log.e(TAG, "Analysis failed", e);
            image.close();
            isAnalyzing = false;
        }
    }

    private void performPrediction(Bitmap bitmap) {
        isAnalyzing = false;

        analysisExecutor.execute(() -> {
            try {
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                bitmap.compress(Bitmap.CompressFormat.JPEG, 80, bos);
                byte[] bitmapData = bos.toByteArray();

                RequestBody requestFile = RequestBody.create(bitmapData, MediaType.parse("image/jpeg"));
                MultipartBody.Part body = MultipartBody.Part.createFormData("file", "scan_image.jpg", requestFile);

                apiService.predict(body).enqueue(new Callback<PredictionResponse>() {
                    @Override
                    public void onResponse(Call<PredictionResponse> call, Response<PredictionResponse> response) {
                        if (getActivity() != null && isAdded()) {
                            getActivity().runOnUiThread(() -> {
                                if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                                    mapAndShowResponse(response.body());
                                } else {
                                    showErrorResult("វិភាគមិនបានសម្រេច");
                                }
                            });
                        }
                    }

                    @Override
                    public void onFailure(Call<PredictionResponse> call, Throwable t) {
                        if (getActivity() != null && isAdded()) {
                            getActivity().runOnUiThread(() -> {
                                showErrorResult("កំហុសបណ្តាញ: " + t.getMessage());
                            });
                        }
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Failed to prepare image for API call", e);
                if (getActivity() != null && isAdded()) {
                    getActivity().runOnUiThread(() -> showErrorResult("វិភាគមិនបានសម្រេច"));
                }
            }
        });
    }

    private void mapAndShowResponse(PredictionResponse response) {
        if (response.getDetections() != null && !response.getDetections().isEmpty()) {
            ApiDetection highestDet = null;
            for (ApiDetection det : response.getDetections()) {
                if (highestDet == null || det.getConfidence() > highestDet.getConfidence()) {
                    highestDet = det;
                }
            }

            if (highestDet != null) {
                android.graphics.RectF box = null;
                if (highestDet.getBbox() != null && highestDet.getBbox().size() == 4) {
                    box = new android.graphics.RectF(
                            highestDet.getBbox().get(0),
                            highestDet.getBbox().get(1),
                            highestDet.getBbox().get(2),
                            highestDet.getBbox().get(3)
                    );
                }
                currentResult = new DetectionResult(highestDet.getClassName(), highestDet.getConfidence(), box);
                showResult(currentResult);
                return;
            }
        }

        currentResult = new DetectionResult("Unknown", 0.0f, null);
        showResult(currentResult);
    }

    private void showErrorResult(String message) {
        binding.analyzingOverlay.setVisibility(View.GONE);
        binding.scanFrameContainer.setVisibility(View.VISIBLE);
        binding.tvStatus.setText(message);
        binding.tvStatus.setVisibility(View.VISIBLE);
        binding.resultCard.setVisibility(View.GONE);
    }

    private String getKhmerLabel(String label) {
        switch (label.toLowerCase()) {
            case "blight": return "ជំងឺស្លោកស្លឹក";
            case "common_rust": return "ជំងឺច្រែះស៊ីស្លឹក";
            case "gray_spot": return "ជំងឺអុចប្រផេះ";
            case "downy_mildew": return "ជំងឺផ្សិតសន្សើម";
            case "fall_armyworm_frass": return "លាមកដង្កូវហ្វូង";
            case "fall_armyworm_larva": return "កូនដង្កូវហ្វូង";
            case "fall_armyworm_larval_damage": return "ការខូចខាតដោយដង្កូវហ្វូង";
            case "healthy_leaf": return "ស្លឹកមានសុខភាពល្អ";
            case "maize_streak_disease": return "ជំងឺឆ្នូតស្លឹក";
            case "ear_rot": return "ជំងឺរលួយស្នៀត";
            case "healthy_corn": return "ពោតមានសុខភាពល្អ";
            default: return label;
        }
    }

    private void showResult(DetectionResult result) {
        if (binding == null) return;

        binding.analyzingOverlay.setVisibility(View.GONE);
        binding.scanFrameContainer.setVisibility(View.GONE);
        binding.tvStatus.setVisibility(View.GONE);

        if (result.label.equals("Unknown") || result.confidence < 0.1f) {
            binding.tvStatus.setText("រកមិនឃើញ សូមព្យាយាមម្តងទៀត");
            binding.tvStatus.setVisibility(View.VISIBLE);
            binding.scanFrameContainer.setVisibility(View.VISIBLE);
            binding.resultCard.setVisibility(View.GONE);
            return;
        }

        binding.tvResult.setText(getKhmerLabel(result.label));
        binding.tvConfidence.setText(String.format("%.1f%%", result.confidence * 100));
        binding.confidenceBar.setProgress((int)(result.confidence * 100));
        binding.resultCard.setVisibility(View.VISIBLE);

        // Dynamic color based on result
        boolean isHealthy = result.label.toLowerCase().contains("healthy");
        if (isHealthy) {
            binding.tvResult.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_primary));
            binding.ivResultIcon.setColorFilter(ContextCompat.getColor(requireContext(), R.color.color_primary));
        } else {
            binding.tvResult.setTextColor(ContextCompat.getColor(requireContext(), R.color.color_error));
            binding.ivResultIcon.setColorFilter(ContextCompat.getColor(requireContext(), R.color.color_error));
        }
    }

    private Bitmap toBitmap(ImageProxy image) {
        try {
            ImageProxy.PlaneProxy[] planes = image.getPlanes();
            ByteBuffer yBuffer = planes[0].getBuffer();
            ByteBuffer uBuffer = planes[1].getBuffer();
            ByteBuffer vBuffer = planes[2].getBuffer();

            int ySize = yBuffer.remaining();
            int uSize = uBuffer.remaining();
            int vSize = vBuffer.remaining();

            byte[] nv21 = new byte[ySize + uSize + vSize];
            yBuffer.get(nv21, 0, ySize);
            vBuffer.get(nv21, ySize, vSize);
            uBuffer.get(nv21, ySize + vSize, uSize);

            android.graphics.YuvImage yuvImage = new android.graphics.YuvImage(
                    nv21, android.graphics.ImageFormat.NV21,
                    image.getWidth(), image.getHeight(), null);

            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            yuvImage.compressToJpeg(
                    new android.graphics.Rect(0, 0, image.getWidth(), image.getHeight()),
                    90, out);

            byte[] imageBytes = out.toByteArray();
            Bitmap bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.length);

            // Rotate bitmap based on camera sensor orientation
            int rotation = image.getImageInfo().getRotationDegrees();
            if (rotation != 0) {
                Matrix matrix = new Matrix();
                matrix.postRotate(rotation);
                Bitmap rotated = Bitmap.createBitmap(bitmap, 0, 0,
                        bitmap.getWidth(), bitmap.getHeight(), matrix, true);
                bitmap.recycle();
                return rotated;
            }
            return bitmap;

        } catch (Exception e) {
            Log.e(TAG, "toBitmap failed", e);
            return null;
        }
    }

    private void toggleFlash() {
        if (camera != null && camera.getCameraInfo().hasFlashUnit()) {
            isFlashOn = !isFlashOn;
            camera.getCameraControl().enableTorch(isFlashOn);
            binding.btnFlash.setImageResource(isFlashOn ? R.drawable.ic_flash_on : R.drawable.ic_flash_off);
        }
    }

    private void handleSelectedImage(Uri uri) {
        try {
            // STOP camera analysis immediately to prevent race conditions
            isAnalyzing = false;
            if (cameraProvider != null) {
                cameraProvider.unbindAll();
            }

            InputStream inputStream = requireContext().getContentResolver().openInputStream(uri);
            Bitmap bitmap = BitmapFactory.decodeStream(inputStream);
            if (inputStream != null) inputStream.close();

            if (bitmap == null) {
                Toast.makeText(getContext(), "Cannot read image", Toast.LENGTH_SHORT).show();
                return;
            }

            // Handle EXIF rotation
            bitmap = fixOrientation(uri, bitmap);

            binding.ivCapturedImage.setImageBitmap(bitmap);
            binding.ivCapturedImage.setVisibility(View.VISIBLE);
            binding.previewView.setVisibility(View.GONE);
            binding.scannerLine.clearAnimation();
            binding.scannerLine.setVisibility(View.GONE);

            binding.tvStatus.setText("កំពុងវិភាគរូបភាព...");
            binding.tvStatus.setVisibility(View.VISIBLE);
            binding.analyzingOverlay.setVisibility(View.VISIBLE);
            binding.resultCard.setVisibility(View.GONE);

            currentScanBitmap = bitmap;
            performPrediction(bitmap);

        } catch (Exception e) {
            Log.e(TAG, "handleSelectedImage failed", e);
            Toast.makeText(getContext(), "Error loading image", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Fix EXIF rotation. Gallery images may have rotation metadata that
     * BitmapFactory doesn't apply automatically.
     */
    private Bitmap fixOrientation(Uri uri, Bitmap bitmap) {
        try {
            InputStream exifStream = requireContext().getContentResolver().openInputStream(uri);
            if (exifStream == null) return bitmap;

            androidx.exifinterface.media.ExifInterface exif =
                    new androidx.exifinterface.media.ExifInterface(exifStream);
            int orientation = exif.getAttributeInt(
                    androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION,
                    androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL);
            exifStream.close();

            int rotation = 0;
            switch (orientation) {
                case androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90:
                    rotation = 90; break;
                case androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_180:
                    rotation = 180; break;
                case androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270:
                    rotation = 270; break;
            }

            if (rotation != 0) {
                Log.d(TAG, "Applying EXIF rotation: " + rotation + " degrees");
                Matrix matrix = new Matrix();
                matrix.postRotate(rotation);
                Bitmap rotated = Bitmap.createBitmap(bitmap, 0, 0,
                        bitmap.getWidth(), bitmap.getHeight(), matrix, true);
                bitmap.recycle();
                return rotated;
            }
        } catch (Exception e) {
            Log.w(TAG, "Could not read EXIF data", e);
        }
        return bitmap;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // Restore bottom navigation when leaving scanner
        if (getActivity() instanceof HomeActivity) {
            ((HomeActivity) getActivity()).showBottomNavigation();
        }
        analysisExecutor.shutdown();
        binding = null;
    }
}
