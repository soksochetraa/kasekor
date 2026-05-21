package com.example.kasekor.fragment;

import android.graphics.Rect;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.kasekor.BuildConfig;
import com.example.kasekor.HomeActivity;
import com.example.kasekor.R;
import com.example.kasekor.adapter.FragmentHomeLearninghubAdapter;
import com.example.kasekor.adapter.FragmentHomePostCardItemAdapter;

import com.example.kasekor.databinding.FragmentHomeBinding;

import com.example.kasekor.model.Comment;
import com.example.kasekor.model.LearninghubCard;
import com.example.kasekor.model.PostCardItem;
import com.example.kasekor.repository.LearningHubRepository;
import com.example.kasekor.repository.PostCardItemRepository;
import com.example.kasekor.repository.UserRepository;
import com.example.kasekor.repository.NotificationRepository;
import com.example.kasekor.repository.IApiCallback;
import com.example.kasekor.model.Notification;
import com.example.kasekor.viewmodel.HomeViewModel;
import com.example.kasekor.viewmodel.SharedUserViewModel;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import java.util.Collections;

import org.json.JSONArray;
import org.json.JSONObject;

import android.Manifest;
import android.content.pm.PackageManager;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.Priority;
import android.location.Location;
import com.google.android.gms.tasks.OnSuccessListener;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private FragmentHomePostCardItemAdapter postAdapter;
    private FragmentHomeLearninghubAdapter learninghubAdapter;
    private FirebaseUser currentUser;

    private LearningHubRepository learninghubRepository;
    private PostCardItemRepository postRepository;
    private NotificationRepository notificationRepository;
    private UserRepository userRepository;

    private FirebaseAuth mAuth;
    private HomeViewModel weatherViewModel;
    private SharedUserViewModel sharedUserViewModel;
    private HomeActivity homeActivity;
    private String userId;
    private DatabaseReference postRef;
    private ValueEventListener postListener;

    private static final String BASE_URL_COORD =
            "https://api.openweathermap.org/data/2.5/weather?lat=%f&lon=%f&appid=%s&units=metric&lang=kh";

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean fineLocationGranted = result.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false);
                Boolean coarseLocationGranted = result.getOrDefault(Manifest.permission.ACCESS_COARSE_LOCATION, false);
                if ((fineLocationGranted != null && fineLocationGranted) || 
                    (coarseLocationGranted != null && coarseLocationGranted)) {
                    getLastKnownLocation();
                } else {
                    fetchWeatherDataByDefaultCity();
                }
            });


    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {

        binding = FragmentHomeBinding.inflate(inflater, container, false);

        weatherViewModel = new ViewModelProvider(requireActivity()).get(HomeViewModel.class);
        sharedUserViewModel = new ViewModelProvider(requireActivity()).get(SharedUserViewModel.class);
        learninghubRepository = new LearningHubRepository();
        postRepository = new PostCardItemRepository();
        userRepository = new UserRepository();
        notificationRepository = new NotificationRepository();
        mAuth = FirebaseAuth.getInstance();

        homeActivity = (HomeActivity) getActivity();
        if (homeActivity != null) {
            userId = homeActivity.getCurrentUserId();
        }

        setupMenuAndProfileListeners();
        setupPostRecyclerView();
        setupLearninghubRecyclerView();

        setCurrentDate();

        loadPostCardItems();
        loadLearninghubItems();
        checkLocationPermissionAndFetchWeather();

        FirebaseUser firebaseUser = mAuth.getCurrentUser();
        if (firebaseUser != null) {
            sharedUserViewModel.getCurrentUser().observe(getViewLifecycleOwner(), user -> {
                if (user != null) {
                    binding.tvUsername.setText(user.getLastName());
                    Glide.with(requireContext()).load(user.getProfileImageUrl()).into(binding.btnProfile);
                    
                    if (user.getModeration() != null) {
                        if (user.isWarned()) {
                            if (homeActivity != null) homeActivity.showDialog(
                                    "គណនីរបស់អ្នកត្រូវបានព្រមាន!\n"+user.getModeration().getWarningMessage(),
                                    "យល់ព្រម",
                                    null,
                                    null,
                                    null,
                                    true
                            );
                        } else if (user.isSuspension()) {
                            if (homeActivity != null) homeActivity.showDialog(
                                    "គណនីរបស់អ្នកត្រូវបានបិទ!\n"+user.getModeration().getSuspensionReason()+"\n"+user.getModeration().getSuspendedUntil(),
                                    "យល់ព្រម",
                                    null,
                                    null,
                                    null,
                                    true
                            );
                        }
                    }
                }
            });
        }

        weatherViewModel.getTemperature().observe(getViewLifecycleOwner(), temp -> {
            String icon = weatherViewModel.getWeatherIcon().getValue();
            if (temp != null && icon != null && binding != null) updateWeatherUI(temp, icon);
        });

        weatherViewModel.getWeatherIcon().observe(getViewLifecycleOwner(), icon -> {
            Double temp = weatherViewModel.getTemperature().getValue();
            if (temp != null && icon != null && binding != null) updateWeatherUI(temp, icon);
        });

        return binding.getRoot();
    }

    private void setupMenuAndProfileListeners() {
        binding.btnProfile.setOnClickListener(v -> {
            if (homeActivity != null) homeActivity.navigateToMyProfile();
        });

        binding.btnNotification.setOnClickListener(v -> {
            if (homeActivity != null) {
                homeActivity.LoadFragment(new NotificationFragment());
            }
        });

        binding.goToLearninghub.setOnClickListener(v -> {
            if (homeActivity != null) {
                homeActivity.LoadFragment(new LearninghubFragment());
            }
        });

        binding.goToScanner.setOnClickListener(v -> {
            if (homeActivity != null) {
                homeActivity.LoadFragment(new CornDiseaseScannerFragment());
            }
        });

        binding.textView11.setOnClickListener(v -> {
            if (homeActivity != null) {
                homeActivity.navigateTo(R.id.nav_community, new CommunityFragment());
            }
        });
    }

    private void setupPostRecyclerView() {
        postAdapter = new FragmentHomePostCardItemAdapter(requireContext());
        binding.rvListCardForum.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvListCardForum.setAdapter(postAdapter);
    }

    private void setupLearninghubRecyclerView() {
        learninghubAdapter = new FragmentHomeLearninghubAdapter(requireContext());
        
        learninghubAdapter.setOnSaveClickListener((card, isSaved) -> {
            if (learninghubRepository != null) {
                learninghubRepository.toggleSaveCard(card.getUuid(), isSaved);
            }
        });

        binding.rvListCardLearninghub.setLayoutManager(
                new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvListCardLearninghub.setAdapter(learninghubAdapter);

        binding.tvLearninghubMore.setOnClickListener(v -> {
            if (homeActivity != null) {
                homeActivity.LoadFragment(new LearninghubFragment());
            }
        });

        binding.rvListCardLearninghub.addItemDecoration(new RecyclerView.ItemDecoration() {
            @Override
            public void getItemOffsets(@NonNull Rect outRect,
                                       @NonNull View view,
                                       @NonNull RecyclerView parent,
                                       @NonNull RecyclerView.State state) {
                int spacing = getResources().getDimensionPixelSize(R.dimen.item_spacing);
                int pos = parent.getChildAdapterPosition(view);
                if (pos == 0) outRect.left = spacing;
                outRect.right = spacing;
            }
        });
    }

    private void loadLearninghubItems() {
        learninghubRepository.getCardsLiveData().observe(getViewLifecycleOwner(), result -> {
            if (result != null && !result.isEmpty()) {
                // Create a copy to reverse safely
                List<LearninghubCard> copy = new ArrayList<>(result);
                Collections.reverse(copy);
                int count = Math.min(copy.size(), 5);
                if (learninghubAdapter != null) {
                    learninghubAdapter.setItems(copy.subList(0, count));
                }
            }
        });
        learninghubRepository.loadCards();
    }

    private long parseTimestamp(String ts) {
        if (ts == null) return 0;
        if (ts.matches("\\d+")) {
            try { return Long.parseLong(ts); }
            catch (Exception e) { return 0; }
        }
        try {
            return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssX", Locale.US).parse(ts).getTime();
        } catch (Exception e) {
            return 0;
        }
    }

    private void loadPostCardItems() {
        postRef = FirebaseDatabase.getInstance().getReference("postCardItems");
        postListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<PostCardItem> list = new ArrayList<>();
                for (DataSnapshot child : snapshot.getChildren()) {
                    PostCardItem item = child.getValue(PostCardItem.class);
                    if (item != null) {
                        item.setItemId(child.getKey());
                        list.add(item);
                    }
                }
                Collections.sort(list, (p1, p2) -> {
                    long t1 = parseTimestamp(p1.getTimestamp());
                    long t2 = parseTimestamp(p2.getTimestamp());
                    return Long.compare(t2, t1);
                });
                
                if (list.size() > 2) {
                    list = list.subList(0, 2);
                }
                if (postAdapter != null) {
                    postAdapter.setPostCardItemList(list);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e("HomeFragment", "Error loading posts", error.toException());
            }
        };
        postRef.addValueEventListener(postListener);
    }

    private void setCurrentDate() {
        Calendar cal = Calendar.getInstance();
        Locale km = new Locale("km", "KH");
        SimpleDateFormat df = new SimpleDateFormat("EEEE, dd MMMM yyyy", km);
        binding.tvDate.setText(df.format(cal.getTime()));
    }

    private void checkLocationPermissionAndFetchWeather() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            getLastKnownLocation();
        } else {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    private void getLastKnownLocation() {
        FusedLocationProviderClient fusedLocationClient =
                LocationServices.getFusedLocationProviderClient(requireActivity());
        try {
            fusedLocationClient.getLastLocation()
                    .addOnSuccessListener(requireActivity(), new OnSuccessListener<Location>() {
                        @Override
                        public void onSuccess(Location location) {
                            if (location != null) {
                                fetchWeatherData(location.getLatitude(), location.getLongitude());
                            } else {
                                requestNewLocationData();
                            }
                        }
                    });
        } catch (SecurityException e) {
            Log.e("HomeFragment", "Location permission security exception", e);
            fetchWeatherDataByDefaultCity();
        }
    }

    private void requestNewLocationData() {
        FusedLocationProviderClient fusedLocationClient =
                LocationServices.getFusedLocationProviderClient(requireActivity());
        LocationRequest locationRequest = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000)
                .setMinUpdateIntervalMillis(2000)
                .setMaxUpdates(1)
                .build();
        LocationCallback locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult locationResult) {
                Location location = locationResult.getLastLocation();
                if (location != null) {
                    fetchWeatherData(location.getLatitude(), location.getLongitude());
                } else {
                    fetchWeatherDataByDefaultCity();
                }
            }
        };
        try {
            fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, android.os.Looper.getMainLooper());
        } catch (SecurityException e) {
            Log.e("HomeFragment", "Error requesting location updates", e);
            fetchWeatherDataByDefaultCity();
        }
    }

    private void fetchWeatherDataByDefaultCity() {
        fetchWeatherData(11.5564, 104.9282); // Coordinates of Phnom Penh
    }

    private void fetchWeatherData(double lat, double lon) {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        executor.execute(() -> {
            try {
                String url = String.format(Locale.getDefault(), BASE_URL_COORD,
                        lat, lon, BuildConfig.OPENWEATHER_API_KEY);

                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setRequestMethod("GET");
                if (conn.getResponseCode() != 200) return;

                BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();

                JSONObject json = new JSONObject(sb.toString());
                double temp = json.getJSONObject("main").getDouble("temp");
                String icon = json.getJSONArray("weather").getJSONObject(0).getString("icon");
                String cityName = json.getString("name");

                requireActivity().runOnUiThread(() -> {
                    if (binding != null) {
                        binding.tvWeatherLocation.setText(cityName);
                    }
                });
                weatherViewModel.setWeatherData(temp, icon);

            } catch (Exception ignored) {
            }
        });
    }

    private void updateWeatherUI(double temp, String icon) {
        binding.tvWeatherNumber.setText(String.format(Locale.getDefault(), "%.0f°", temp));
        binding.weatherIcon.setImageResource(R.drawable.pcloudy);
    }

    private void showLoading() {
        if (homeActivity != null) homeActivity.showLoading();
    }

    private void hideLoading() {
        if (homeActivity != null) homeActivity.hideLoading();
    }

    @Override
    public void onResume() {
        super.onResume();
        checkUnreadNotifications();
    }

    private void checkUnreadNotifications() {
        if (userId != null) {
            notificationRepository.getUserNotifications(userId, new IApiCallback<java.util.Map<String, Notification>>() {
                @Override
                public void onSuccess(java.util.Map<String, Notification> data) {
                    boolean hasUnread = false;
                    for (Notification notification : data.values()) {
                        boolean isForUser = notification.getReceiverId() != null &&
                                notification.getReceiverId().equals(userId);
                        boolean isFromAdmin = notification.getSender() != null &&
                                notification.getSender().equalsIgnoreCase("admin");

                        if ((isForUser || isFromAdmin) && notification.isUnread()) {
                            hasUnread = true;
                            break;
                        }
                    }
                    boolean finalHasUnread = hasUnread;
                    if (getActivity() != null) {
                        getActivity().runOnUiThread(() -> {
                            if (binding != null && binding.notificationBadge != null) {
                                binding.notificationBadge.setVisibility(finalHasUnread ? View.VISIBLE : View.GONE);
                            }
                        });
                    }
                }

                @Override
                public void onError(String error) {
                    if (getActivity() != null) {
                        getActivity().runOnUiThread(() -> {
                            if (binding != null && binding.notificationBadge != null) {
                                binding.notificationBadge.setVisibility(View.GONE);
                            }
                        });
                    }
                }
            });
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (postRef != null && postListener != null) {
            postRef.removeEventListener(postListener);
        }
        binding = null;
    }
}