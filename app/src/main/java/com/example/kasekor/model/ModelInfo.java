package com.example.kasekor.model;

import com.google.gson.annotations.SerializedName;

public class ModelInfo {
    @SerializedName("key")
    private String key;

    @SerializedName("name")
    private String name;

    @SerializedName("description")
    private String description;

    @SerializedName("loaded")
    private boolean loaded;

    @SerializedName("is_active")
    private boolean isActive;

    public String getKey() {
        return key;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public boolean isLoaded() {
        return loaded;
    }

    public boolean isActive() {
        return isActive;
    }
}
