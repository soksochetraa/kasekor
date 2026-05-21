package com.example.kasekor.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class PredictionResponse {
    @SerializedName("success")
    private boolean success;

    @SerializedName("model_used")
    private String modelUsed;

    @SerializedName("detections")
    private List<ApiDetection> detections;

    @SerializedName("total_detections")
    private int totalDetections;

    @SerializedName("processing_time_ms")
    private float processingTimeMs;

    public boolean isSuccess() {
        return success;
    }

    public String getModelUsed() {
        return modelUsed;
    }

    public List<ApiDetection> getDetections() {
        return detections;
    }

    public int getTotalDetections() {
        return totalDetections;
    }

    public float getProcessingTimeMs() {
        return processingTimeMs;
    }
}
