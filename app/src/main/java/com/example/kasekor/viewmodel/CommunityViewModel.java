package com.example.kasekor.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import com.example.kasekor.model.PostCardItem;
import com.example.kasekor.repository.PostCardCommunityRepository;

import java.util.List;

public class CommunityViewModel extends ViewModel {

    private final PostCardCommunityRepository repository;
    private final LiveData<List<PostCardItem>> pagedPostsLiveData;

    public CommunityViewModel() {
        repository = new PostCardCommunityRepository();
        pagedPostsLiveData = repository.getPagedPostsLiveData();
    }

    public LiveData<List<PostCardItem>> getPagedPostsLiveData() {
        return pagedPostsLiveData;
    }

    public void startListening() {
        repository.startListening();
    }

    public void stopListening() {
        repository.stopListening();
    }

    public void loadMorePosts() {
        repository.loadMorePosts();
    }

    public boolean isLastPage() {
        return repository.isLastPage();
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        repository.stopListening();
    }
}
