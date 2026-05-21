package com.example.kasekor.service;

import com.example.kasekor.model.ModelInfo;
import com.example.kasekor.model.PredictionResponse;
import com.example.kasekor.model.SwitchModelRequest;
import com.example.kasekor.model.SwitchModelResponse;

import java.util.List;

import okhttp3.MultipartBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.POST;
import retrofit2.http.Part;

public interface CornDiseaseApiService {

    @GET("models")
    Call<List<ModelInfo>> getModels();

    @POST("models/switch")
    Call<SwitchModelResponse> switchModel(@Body SwitchModelRequest request);

    @Multipart
    @POST("predict")
    Call<PredictionResponse> predict(
            @Part MultipartBody.Part file
    );
}
