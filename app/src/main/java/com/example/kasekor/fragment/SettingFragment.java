package com.example.kasekor.fragment;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Toast;

import com.example.kasekor.R;
import com.google.android.material.button.MaterialButton;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.kasekor.HomeActivity;
import com.example.kasekor.databinding.FragmentSettingBinding;
import com.example.kasekor.util.ThemeHelper;
import com.example.kasekor.viewmodel.SharedUserViewModel;
import androidx.lifecycle.ViewModelProvider;
import com.example.kasekor.model.User;

public class SettingFragment extends Fragment {

    private static final String TAG = "SettingFragment";

    private FragmentSettingBinding binding;
    private SharedUserViewModel sharedUserViewModel;
    private String userId;

    // Khmer labels for the three theme modes (system / light / dark)
    private static final String[] THEME_LABELS_KH = {"ប្រព័ន្ធ", "ភ្លឺ", "ងងឹត"};

    public SettingFragment() {

    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sharedUserViewModel = new ViewModelProvider(requireActivity()).get(SharedUserViewModel.class);
    }

    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentSettingBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        if (getActivity() instanceof HomeActivity) {
            HomeActivity homeActivity = (HomeActivity) getActivity();
            userId = homeActivity.getCurrentUserId();
        }

        if (userId == null || sharedUserViewModel == null) {
            Log.w(TAG, "User ID or SharedUserViewModel is null");
            return;
        }

        // ── Dark-mode toggle ──────────────────────────────────────
        updateThemeLabel();
        binding.btnDarkMode.setOnClickListener(v -> showThemeChooserDialog());

        binding.btnLanguage.setOnClickListener(v->{
            Toast.makeText(getActivity(), "សូមអធ្យាស្រ័យពួកយើងមិនទាន់ធ្វើហើយទេ!", Toast.LENGTH_SHORT).show();
        });

        binding.btnSavedPosts.setOnClickListener(v -> {
            if (getActivity() instanceof HomeActivity) {
                HomeActivity homeActivity = (HomeActivity) getActivity();
                homeActivity.LoadFragment(new SavedCommunityPostsFragment());
            }
        });

        binding.buttonAboutApp.setOnClickListener(v -> {
            if (getActivity() instanceof HomeActivity) {
                HomeActivity homeActivity = (HomeActivity) getActivity();
                homeActivity.LoadFragment(new AboutAppFragment());
            }
        });

        binding.btnLogout.setOnClickListener(v -> {
            if (getActivity() instanceof HomeActivity) {
                HomeActivity homeActivity = (HomeActivity) getActivity();
                homeActivity.signOut();
            }
        });

        binding.buttonContactUs.setOnClickListener(v -> {
            if (getActivity() instanceof HomeActivity) {
                HomeActivity homeActivity = (HomeActivity) getActivity();
                homeActivity.LoadFragment(new ContactUsFragment());
            }
        });


        binding.btnBack.setOnClickListener(v -> {
            if (isAdded() && getActivity() != null) {
                requireActivity().onBackPressed();
            }
        });

        sharedUserViewModel.getCurrentUser().observe(getViewLifecycleOwner(), user -> {
             if (!isAdded() || getActivity() == null || binding == null) {
                 return;
             }
             if (user != null) {
                 String fullName = user.getFirstName() + " " + user.getLastName();
                 binding.btnBack.setText(fullName);
             } else {
                 binding.btnBack.setText("Back");
             }
        });
    }

    // ── Theme chooser dialog ──────────────────────────────────────

    private void showThemeChooserDialog() {
        if (!isAdded() || getContext() == null) return;

        int currentMode = ThemeHelper.getSavedThemeMode(requireContext());

        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(requireContext());
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        View view = inflater.inflate(R.layout.dialog_theme_chooser, null);
        builder.setView(view);

        android.app.AlertDialog dialog = builder.create();

        if (dialog.getWindow() != null) {
            dialog.setCancelable(false);
            dialog.setCanceledOnTouchOutside(false);
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        RadioGroup radioGroup = view.findViewById(R.id.radioGroupTheme);
        if (currentMode == 0) {
            radioGroup.check(R.id.radioSystem);
        } else if (currentMode == 1) {
            radioGroup.check(R.id.radioLight);
        } else if (currentMode == 2) {
            radioGroup.check(R.id.radioDark);
        }

        radioGroup.setOnCheckedChangeListener((group, checkedId) -> {
            int selectedMode = 0;
            if (checkedId == R.id.radioSystem) {
                selectedMode = 0;
            } else if (checkedId == R.id.radioLight) {
                selectedMode = 1;
            } else if (checkedId == R.id.radioDark) {
                selectedMode = 2;
            }

            ThemeHelper.setThemeMode(requireContext(), selectedMode);
            updateThemeLabel();
            dialog.dismiss();
        });

        MaterialButton btnCancel = view.findViewById(R.id.btnCancel);
        btnCancel.setOnClickListener(v -> dialog.dismiss());

        dialog.show();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(
                    (int) (getResources().getDisplayMetrics().widthPixels * 0.9),
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
        }
    }

    private void updateThemeLabel() {
        if (binding == null || getContext() == null) return;
        int mode = ThemeHelper.getSavedThemeMode(requireContext());
        binding.tvThemeLabel.setText(THEME_LABELS_KH[mode]);
    }

    @Override
    public void onResume() {
        super.onResume();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
    }
}