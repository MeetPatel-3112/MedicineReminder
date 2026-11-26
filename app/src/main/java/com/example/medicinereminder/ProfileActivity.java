package com.example.medicinereminder;

import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

public class ProfileActivity extends AppCompatActivity {

    private ImageView ivProfileImage;
    private FloatingActionButton fabEditImage;
    private EditText etUsername, etEmail, etPhone, etOldPassword, etNewPassword, etConfirmNewPassword;
    private Button btnUpdateProfile, btnChangePassword;
    private DatabaseHelper dbHelper;
    private int userId;
    private String username;
    private String currentImagePath;

    private ActivityResultLauncher<Intent> imagePickerLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Profile");
        }

        dbHelper = new DatabaseHelper(this);

        SharedPreferences prefs = getSharedPreferences("MedicineReminderPrefs", MODE_PRIVATE);
        userId = prefs.getInt("userId", -1);
        username = prefs.getString("username", "User");

        initializeImagePicker();
        initializeViews();
        loadUserData();
        setupClickListeners();
    }

    private void initializeImagePicker() {
        imagePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        Uri imageUri = result.getData().getData();
                        if (imageUri != null) {
                            saveImageToInternalStorage(imageUri);
                        }
                    }
                });
    }

    private void initializeViews() {
        ivProfileImage = findViewById(R.id.ivProfileImage);
        fabEditImage = findViewById(R.id.fabEditImage);
        etUsername = findViewById(R.id.etProfileUsername);
        etEmail = findViewById(R.id.etProfileEmail);
        etPhone = findViewById(R.id.etProfilePhone);
        etOldPassword = findViewById(R.id.etOldPassword);
        etNewPassword = findViewById(R.id.etNewPassword);
        etConfirmNewPassword = findViewById(R.id.etConfirmNewPassword);
        btnUpdateProfile = findViewById(R.id.btnUpdateProfile);
        btnChangePassword = findViewById(R.id.btnChangePassword);
    }

    private void loadUserData() {
        Cursor cursor = dbHelper.getUserDetails(userId);
        if (cursor.moveToFirst()) {
            String dbUsername = cursor.getString(cursor.getColumnIndexOrThrow("username"));
            String email = cursor.getString(cursor.getColumnIndexOrThrow("email"));
            String phone = cursor.getString(cursor.getColumnIndexOrThrow("phone"));
            int imageIndex = cursor.getColumnIndex("profile_image");
            String imagePath = (imageIndex != -1) ? cursor.getString(imageIndex) : null;

            etUsername.setText(dbUsername);
            etEmail.setText(email);
            etPhone.setText(phone);

            currentImagePath = imagePath;
            loadProfileImage(imagePath);
        }
        cursor.close();
    }

    private void loadProfileImage(String imagePath) {
        if (imagePath != null && !imagePath.isEmpty()) {
            File imgFile = new File(imagePath);
            if (imgFile.exists()) {
                Bitmap bitmap = BitmapFactory.decodeFile(imgFile.getAbsolutePath());
                ivProfileImage.setImageBitmap(bitmap);
                ivProfileImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
                ivProfileImage.setPadding(0, 0, 0, 0);
                ivProfileImage.setColorFilter(null); // Remove any tint
                return;
            }
        }
        // Set default person icon
        ivProfileImage.setImageDrawable(ContextCompat.getDrawable(this, R.drawable.ic_person));
        ivProfileImage.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        ivProfileImage.setPadding(20, 20, 20, 20);
        // Apply tint for the default icon
        ivProfileImage.setColorFilter(ContextCompat.getColor(this, R.color.primary_color));
    }

    private void setupClickListeners() {
        fabEditImage.setOnClickListener(v -> showImageOptionsDialog());
        btnUpdateProfile.setOnClickListener(v -> updateProfile());
        btnChangePassword.setOnClickListener(v -> changePassword());
    }

    private void showImageOptionsDialog() {
        String[] options;
        if (currentImagePath != null && !currentImagePath.isEmpty()) {
            options = new String[]{"Choose from Gallery", "Remove Image"};
        } else {
            options = new String[]{"Choose from Gallery"};
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Profile Image")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        openImagePicker();
                    } else if (which == 1) {
                        removeProfileImage();
                    }
                })
                .show();
    }

    private void openImagePicker() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        imagePickerLauncher.launch(intent);
    }

    private void saveImageToInternalStorage(Uri imageUri) {
        try {
            InputStream inputStream = getContentResolver().openInputStream(imageUri);
            Bitmap bitmap = BitmapFactory.decodeStream(inputStream);

            // Resize bitmap to save storage space
            int maxSize = 500;
            int width = bitmap.getWidth();
            int height = bitmap.getHeight();
            float scale = Math.min(((float) maxSize / width), ((float) maxSize / height));

            Bitmap resizedBitmap = Bitmap.createScaledBitmap(bitmap,
                    (int) (width * scale), (int) (height * scale), true);

            // Save to internal storage
            File directory = new File(getFilesDir(), "profile_images");
            if (!directory.exists()) {
                directory.mkdirs();
            }

            File file = new File(directory, "profile_" + userId + ".jpg");
            FileOutputStream fos = new FileOutputStream(file);
            resizedBitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos);
            fos.close();

            String imagePath = file.getAbsolutePath();

            // Update database
            if (dbHelper.updateProfileImage(userId, imagePath)) {
                currentImagePath = imagePath;
                loadProfileImage(imagePath);
                Toast.makeText(this, "Profile image updated", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Failed to update image", Toast.LENGTH_SHORT).show();
            }

            bitmap.recycle();
            resizedBitmap.recycle();

        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Error loading image", Toast.LENGTH_SHORT).show();
        }
    }

    private void removeProfileImage() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Remove Profile Image")
                .setMessage("Are you sure you want to remove your profile image?")
                .setPositiveButton("Remove", (dialog, which) -> {
                    if (dbHelper.removeProfileImage(userId)) {
                        // Delete physical file
                        if (currentImagePath != null && !currentImagePath.isEmpty()) {
                            File file = new File(currentImagePath);
                            if (file.exists()) {
                                file.delete();
                            }
                        }

                        currentImagePath = null;
                        loadProfileImage(null);
                        Toast.makeText(this, "Profile image removed", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Failed to remove image", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void updateProfile() {
        String newUsername = etUsername.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();

        if (TextUtils.isEmpty(newUsername)) {
            etUsername.setError("Username is required");
            return;
        }

        if (newUsername.length() < 3) {
            etUsername.setError("Username must be at least 3 characters");
            return;
        }

        if (TextUtils.isEmpty(email)) {
            etEmail.setError("Email is required");
            return;
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("Invalid email format");
            return;
        }

        // Check if username already exists (for other users)
        if (!newUsername.equals(username) && dbHelper.isUsernameExists(newUsername, userId)) {
            etUsername.setError("Username already taken");
            return;
        }

        if (dbHelper.updateUserProfile(userId, newUsername, email, phone)) {
            // Update SharedPreferences with new username
            SharedPreferences prefs = getSharedPreferences("MedicineReminderPrefs", MODE_PRIVATE);
            SharedPreferences.Editor editor = prefs.edit();
            editor.putString("username", newUsername);
            editor.apply();

            username = newUsername;
            Toast.makeText(this, "Profile updated successfully", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Failed to update profile", Toast.LENGTH_SHORT).show();
        }
    }

    private void changePassword() {
        String oldPassword = etOldPassword.getText().toString().trim();
        String newPassword = etNewPassword.getText().toString().trim();
        String confirmPassword = etConfirmNewPassword.getText().toString().trim();

        if (TextUtils.isEmpty(oldPassword)) {
            etOldPassword.setError("Old password is required");
            return;
        }

        if (TextUtils.isEmpty(newPassword)) {
            etNewPassword.setError("New password is required");
            return;
        }

        if (newPassword.length() < 6) {
            etNewPassword.setError("Password must be at least 6 characters");
            return;
        }

        if (!newPassword.equals(confirmPassword)) {
            etConfirmNewPassword.setError("Passwords do not match");
            return;
        }

        if (dbHelper.changePassword(userId, oldPassword, newPassword)) {
            Toast.makeText(this, "Password changed successfully", Toast.LENGTH_SHORT).show();
            etOldPassword.setText("");
            etNewPassword.setText("");
            etConfirmNewPassword.setText("");
        } else {
            Toast.makeText(this, "Old password is incorrect", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}