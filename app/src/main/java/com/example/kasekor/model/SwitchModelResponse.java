package com.example.kasekor.model;

import com.google.gson.annotations.SerializedName;

public class SwitchModelResponse {
    @SerializedName("success")
    private boolean success;

    @SerializedName("active_model")
    private String activeModel;

    @SerializedName("message")
    private String message;

    public boolean isSuccess() {
        return success;
    }

    public String getActiveModel() {
        return activeModel;
    }

    public String getMessage() {
        return message;
    }
}
