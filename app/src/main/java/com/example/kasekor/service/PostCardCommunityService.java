package com.example.kasekor.service;

import com.example.kasekor.model.PostCardItem;

import java.util.Map;

import retrofit2.Call;
import retrofit2.http.GET;

public interface PostCardCommunityService {

    @GET("postCardItems.json")
    Call<Map<String, PostCardItem>> getAllPostCardItems();
}
