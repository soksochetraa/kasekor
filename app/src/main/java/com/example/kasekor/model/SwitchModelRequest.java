package com.example.kasekor.model;

import com.google.gson.annotations.SerializedName;

public class SwitchModelRequest {
    @SerializedName("model")
    private String model;

    public SwitchModelRequest(String model) {
        this.model = model;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }
}
