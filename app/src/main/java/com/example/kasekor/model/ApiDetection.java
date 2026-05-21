package com.example.kasekor.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class ApiDetection {
    @SerializedName("class_id")
    private int classId;

    @SerializedName("class_name")
    private String className;

    @SerializedName("confidence")
    private float confidence;

    @SerializedName("bbox")
    private List<Float> bbox;

    @SerializedName("center")
    private List<Float> center;

    @SerializedName("area")
    private float area;

    public int getClassId() {
        return classId;
    }

    public String getClassName() {
        return className;
    }

    public float getConfidence() {
        return confidence;
    }

    public List<Float> getBbox() {
        return bbox;
    }

    public List<Float> getCenter() {
        return center;
    }

    public float getArea() {
        return area;
    }
}
