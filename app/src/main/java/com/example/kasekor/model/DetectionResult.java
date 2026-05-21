package com.example.kasekor.model;

import android.graphics.RectF;

public class DetectionResult {
    public String label;
    public float confidence;
    public RectF box;

    public DetectionResult(String label, float confidence, RectF box) {
        this.label = label;
        this.confidence = confidence;
        this.box = box;
    }
}
