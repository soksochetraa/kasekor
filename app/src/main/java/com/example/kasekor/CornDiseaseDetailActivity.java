package com.example.kasekor;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.util.Log;

import androidx.appcompat.app.AppCompatActivity;

import com.example.kasekor.databinding.ActivityCornDiseaseDetailBinding;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.google.firebase.storage.UploadTask;

import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CornDiseaseDetailActivity extends AppCompatActivity {

    private ActivityCornDiseaseDetailBinding binding;
    private String label;
    private float confidence;
    private String imagePath;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCornDiseaseDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        label = getIntent().getStringExtra("label");
        confidence = getIntent().getFloatExtra("confidence", 0.0f);
        imagePath = getIntent().getStringExtra("imagePath");

        if (imagePath != null) {
            Bitmap bitmap = BitmapFactory.decodeFile(imagePath);
            if (bitmap != null) {
                binding.ivDetailImage.setImageBitmap(bitmap);
                uploadScanData(bitmap);
            }
        }

        binding.btnBack.setOnClickListener(v -> finish());
        
        setupDiseaseDetails(label, confidence);
    }

    private void setupDiseaseDetails(String label, float confidence) {
        if (label == null) label = "Unknown";
        
        binding.tvConfidence.setText(String.format("ភាពច្បាស់: %.1f%%", confidence * 100));

        String title = "មិនស្គាល់";
        String causes = "មិនមានព័ត៌មាន";
        String symptoms = "មិនមានព័ត៌មាន";
        String treatment = "មិនមានព័ត៌មាន";

        switch (label.toLowerCase()) {
            case "blight":
                title = "ជំងឺស្លោកស្លឹក (Blight)";
                causes = "បង្កដោយមេរោគផ្សិត Exserohilum turcicum ដែលចូលចិត្តលូតលាស់ក្នុងអាកាសធាតុត្រជាក់និងសើម។";
                symptoms = "មានស្នាមអុចពណ៌ប្រផេះឬត្នោតរាងពងក្រពើវែងៗនៅលើស្លឹក។ វារាលដាលពីស្លឹកក្រោមឡើងទៅលើ។";
                treatment = "• ប្រើប្រាស់ពូជដែលធន់នឹងជំងឺ\n• ដកហូតនិងដុតចោលស្លឹកដែលមានជំងឺ\n• ប្រើប្រាស់ថ្នាំកម្ចាត់ផ្សិត (Fungicides) ដូចជា Mancozeb ឬ Chlorothalonil។";
                break;
            case "common_rust":
                title = "ជំងឺច្រែះស៊ីស្លឹក (Common Rust)";
                causes = "បង្កដោយផ្សិត Puccinia sorghi រីករាលដាលខ្លាំងនៅពេលមានសំណើមខ្ពស់និងសីតុណ្ហភាពមធ្យម។";
                symptoms = "មានពងទឹកតូចៗពណ៌ក្រហមឬត្នោតដូចច្រែះនៅលើសងខាងនៃស្លឹកពោត។";
                treatment = "• ប្រើថ្នាំសម្លាប់ផ្សិតនៅពេលឃើញរោគសញ្ញាដំបូង\n• ផ្លាស់ប្តូរមុខដំណាំ (Crop rotation)\n• ប្រើប្រាស់ពូជធន់នឹងជំងឺ។";
                break;
            case "gray_spot":
                title = "ជំងឺអុចប្រផេះ (Gray Leaf Spot)";
                causes = "បង្កដោយផ្សិត Cercospora zeae-maydis ច្រើនកើតក្នុងបរិយាកាសក្តៅនិងមានសំណើម។";
                symptoms = "ស្នាមអុចតូចៗពណ៌ប្រផេះរាងចតុកោណកែងស្របតាមសរសៃស្លឹក។ ស្លឹកអាចប្រែពណ៌លឿងនិងងាប់។";
                treatment = "• សម្អាតកាកសំណល់ដំណាំចាស់ៗ\n• កាត់បន្ថយការដាំញឹកពេក\n• បាញ់ថ្នាំផ្សិតឲ្យទាន់ពេលវេលា។";
                break;
            case "downy_mildew":
                title = "ជំងឺផ្សិតសន្សើម (Downy Mildew)";
                causes = "បង្កដោយពពួក Peronosclerospora ទាក់ទងនឹងដីដែលមានសំណើមខ្ពស់ខ្លាំង។";
                symptoms = "ស្លឹកមានឆ្នូតពណ៌លឿងឬសស្របតាមទ្រនុងស្លឹក មានម្សៅពណ៌សនៅផ្នែកខាងក្រោមស្លឹក។";
                treatment = "• ប្រើប្រាស់គ្រាប់ពូជដែលបានព្យាបាលជាមួយថ្នាំផ្សិត\n• ដកដើមដែលមានជំងឺចោលជាបន្ទាន់\n• រៀបចំប្រព័ន្ធរំដោះទឹកឲ្យបានល្អ។";
                break;
            case "fall_armyworm_frass":
            case "fall_armyworm_larva":
            case "fall_armyworm_larval_damage":
                title = "ការខូចខាតដោយដង្កូវហ្វូង (Fall Armyworm)";
                causes = "បង្កដោយដង្កូវហ្វូង Spodoptera frugiperda ដែលស៊ីបំផ្លាញស្លឹកពោតយ៉ាងលឿន។";
                symptoms = "មានស្នាមប្រហោងធំៗលើស្លឹក ឃើញលាមកដង្កូវ (Frass) ក្នុងបណ្តូលពោត ឬឃើញកូនដង្កូវ។";
                treatment = "• បាញ់ថ្នាំសម្លាប់សត្វល្អិត (Insecticides) ចូលក្នុងបណ្តូលពោត\n• ប្រើវិធីសាស្ត្រជីវសាស្រ្តដូចជាប្រើសត្វល្អិតមានប្រយោជន៍\n• ត្រួតពិនិត្យចម្ការជាប្រចាំ។";
                break;
            case "healthy_leaf":
            case "healthy_corn":
                title = "ពោតមានសុខភាពល្អ (Healthy)";
                causes = "ការថែទាំបានល្អ ស្រោចទឹកនិងដាក់ជីបានត្រឹមត្រូវ។";
                symptoms = "ស្លឹកមានពណ៌បៃតងស្រស់ គ្មានស្នាមអុចឬស្នាមខូចខាត លូតលាស់បានល្អ។";
                treatment = "• បន្តការថែទាំតាមស្តង់ដារ\n• ផ្តល់ជីបំប៉នឲ្យបានគ្រប់គ្រាន់\n• តាមដានជាប្រចាំ។";
                break;
            case "maize_streak_disease":
                title = "ជំងឺឆ្នូតស្លឹក (Maize Streak Virus)";
                causes = "បង្កដោយវីរុសដែលចម្លងដោយសត្វល្អិត Cicadulina (Leafhoppers)។";
                symptoms = "មានឆ្នូតតូចៗពណ៌លឿងឬសដាច់ៗលើស្លឹក។ ដើមក្រិននិងមិនសូវចេញផ្លែ។";
                treatment = "• កម្ចាត់សត្វល្អិតចម្លងរោគ (Leafhoppers)\n• ដកដើមឈឺចោលឲ្យអស់\n• ប្រើប្រាស់ពូជធន់។";
                break;
            case "ear_rot":
                title = "ជំងឺរលួយស្នៀត (Ear Rot)";
                causes = "បង្កដោយមេរោគផ្សិតដូចជា Fusarium ឬ Diplodia ច្រើនកើតពេលភ្លៀងធ្លាក់នៅចុងរដូវ។";
                symptoms = "ស្នៀតពោតមានដុះផ្សិតពណ៌ស ផ្កាឈូក ឬត្នោត។ គ្រាប់ពោតស្អុយរលួយ។";
                treatment = "• ប្រមូលផលឲ្យទាន់ពេលវេលា\n• សម្ងួតគ្រាប់ពោតឲ្យបានឆាប់\n• គ្រប់គ្រងសត្វល្អិតកុំឲ្យខាំបំផ្លាញស្នៀតដែលជាច្រកឲ្យផ្សិតចូល។";
                break;
        }

        binding.tvDiseaseName.setText(title);
        binding.tvCauses.setText(causes);
        binding.tvSymptoms.setText(symptoms);
        binding.tvTreatment.setText(treatment);
    }
    
    private void uploadScanData(Bitmap bitmap) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Log.d("CornDiseaseDetail", "User not logged in, skipping upload");
            return; 
        }

        String uid = user.getUid();
        String scanId = UUID.randomUUID().toString();

        StorageReference storageRef = FirebaseStorage.getInstance().getReference().child("scans/" + uid + "/" + scanId + ".jpg");

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 70, baos);
        byte[] data = baos.toByteArray();

        UploadTask uploadTask = storageRef.putBytes(data);
        uploadTask.addOnSuccessListener(taskSnapshot -> {
            storageRef.getDownloadUrl().addOnSuccessListener(uri -> {
                saveToDatabase(uid, scanId, uri.toString(), label, confidence);
            });
        }).addOnFailureListener(e -> {
            Log.e("CornDiseaseDetail", "Failed to upload image", e);
        });
    }

    private void saveToDatabase(String uid, String scanId, String imageUrl, String label, float confidence) {
        DatabaseReference dbRef = FirebaseDatabase.getInstance().getReference("user_scans").child(uid).child(scanId);

        Map<String, Object> scanData = new HashMap<>();
        scanData.put("scanId", scanId);
        scanData.put("imageUrl", imageUrl);
        scanData.put("disease", label);
        scanData.put("confidence", confidence);
        scanData.put("timestamp", System.currentTimeMillis());

        dbRef.setValue(scanData).addOnSuccessListener(aVoid -> {
            Log.d("CornDiseaseDetail", "Scan data saved to realtime database");
        }).addOnFailureListener(e -> {
            Log.e("CornDiseaseDetail", "Failed to save scan data", e);
        });
    }
}
