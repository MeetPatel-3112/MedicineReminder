package com.example.medicinereminder;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.telephony.SmsManager;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.util.Locale;
import java.util.Random;

public class ForgotPasswordActivity extends AppCompatActivity {

    private LinearLayout layoutPhone, layoutOtp, layoutPassword;
    private EditText etPhone, etOtp, etNewPassword, etConfirmPassword;
    private Button btnVerifyPhone, btnVerifyOtp, btnResetPassword, btnResendOtp;
    private ImageView ivBack;
    private TextView tvTimer;

    private DatabaseHelper dbHelper;
    private String phoneNumber;
    private String generatedOtp;
    private CountDownTimer otpTimer;
    private int userId = -1;
    private TextView tvTestOtp;
    private SharedPreferences sharedPreferences;
    private static final String PREFS_NAME = "MedicineReminderPrefs";
    private static final String KEY_SHOW_TEST_OTP = "show_test_otp";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        dbHelper = new DatabaseHelper(this);
        initializeViews();
        setupClickListeners();

        // Show phone number layout first
        showPhoneLayout();
    }

    private void initializeViews() {
        layoutPhone = findViewById(R.id.layoutPhone);
        layoutOtp = findViewById(R.id.layoutOtp);
        layoutPassword = findViewById(R.id.layoutPassword);

        etPhone = findViewById(R.id.etPhone);
        etOtp = findViewById(R.id.etOtp);
        etNewPassword = findViewById(R.id.etNewPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);

        btnVerifyPhone = findViewById(R.id.btnVerifyPhone);
        btnVerifyOtp = findViewById(R.id.btnVerifyOtp);
        btnResetPassword = findViewById(R.id.btnResetPassword);
        btnResendOtp = findViewById(R.id.btnResendOtp);

        ivBack = findViewById(R.id.ivBack);
        tvTimer = findViewById(R.id.tvTimer);
        tvTestOtp = findViewById(R.id.tvTestOtp); // Add this TextView in your XML

        // Initialize SharedPreferences
        sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
    }

    private void setupClickListeners() {
        ivBack.setOnClickListener(v -> finish());

        btnVerifyPhone.setOnClickListener(v -> verifyPhoneNumber());

        btnVerifyOtp.setOnClickListener(v -> verifyOtp());

        btnResetPassword.setOnClickListener(v -> resetPassword());

        btnResendOtp.setOnClickListener(v -> resendOtp());
    }

    private void showPhoneLayout() {
        layoutPhone.setVisibility(View.VISIBLE);
        layoutOtp.setVisibility(View.GONE);
        layoutPassword.setVisibility(View.GONE);
    }

    private void showOtpLayout() {
        layoutPhone.setVisibility(View.GONE);
        layoutOtp.setVisibility(View.VISIBLE);
        layoutPassword.setVisibility(View.GONE);
    }

    private void showPasswordLayout() {
        layoutPhone.setVisibility(View.GONE);
        layoutOtp.setVisibility(View.GONE);
        layoutPassword.setVisibility(View.VISIBLE);
    }

    private void verifyPhoneNumber() {
        phoneNumber = etPhone.getText().toString().trim();

        if (TextUtils.isEmpty(phoneNumber)) {
            etPhone.setError("Phone number is required");
            return;
        }

        if (phoneNumber.length() != 10) {
            etPhone.setError("Enter valid 10-digit phone number");
            return;
        }

        // Check if phone number is registered
        userId = dbHelper.getUserIdByPhone(phoneNumber);

        if (userId == -1) {
            Toast.makeText(this, "Phone number not registered. Please register yourself first.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        // Generate and send OTP
        generateAndSendOtp();
        showOtpLayout();
    }

    private void generateAndSendOtp() {
        // Generate 6-digit OTP
        Random random = new Random();
        generatedOtp = String.format(Locale.US, "%06d", random.nextInt(999999));

        // Send OTP via SMS
        sendOtpSms(phoneNumber, generatedOtp);

        // Start countdown timer (2 minutes)
        startOtpTimer();

        Toast.makeText(this, "OTP sent to your phone number", Toast.LENGTH_SHORT).show();
    }

    private void sendOtpSms(String phoneNumber, String otp) {
        try {
            String message = "Medicine Reminder App\n\n" +
                    "Subject: OTP for Change Password\n\n" +
                    "Your OTP is: " + otp + "\n\n" +
                    "Note: Do not share this OTP if this request was not made by you.\n\n" +
                    "This OTP is valid for 2 minutes.";

            SmsManager smsManager = SmsManager.getDefault();
            smsManager.sendTextMessage("+91" + phoneNumber, null, message, null, null);

            Toast.makeText(this, "OTP sent successfully", Toast.LENGTH_SHORT).show();

            // Hide test OTP if SMS sent successfully
            tvTestOtp.setVisibility(View.GONE);

        } catch (Exception e) {
            Toast.makeText(this, "Failed to send OTP: " + e.getMessage(), Toast.LENGTH_LONG).show();

            // Show test OTP only if SharedPreference is enabled
            if (sharedPreferences.getBoolean(KEY_SHOW_TEST_OTP, true)) {
                tvTestOtp.setText("TEST OTP: " + otp);
                tvTestOtp.setVisibility(View.VISIBLE);
            }
        }
    }

    public void toggleTestOtpDisplay(boolean showTestOtp) {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putBoolean(KEY_SHOW_TEST_OTP, showTestOtp);
        editor.apply();
    }

    private void startOtpTimer() {
        btnResendOtp.setEnabled(false);
        tvTimer.setVisibility(View.VISIBLE);

        otpTimer = new CountDownTimer(120000, 1000) { // 2 minutes
            @Override
            public void onTick(long millisUntilFinished) {
                int seconds = (int) (millisUntilFinished / 1000);
                int minutes = seconds / 60;
                seconds = seconds % 60;
                tvTimer.setText(String.format(Locale.US, "Resend OTP in %02d:%02d", minutes, seconds));
            }

            @Override
            public void onFinish() {
                tvTimer.setVisibility(View.GONE);
                btnResendOtp.setEnabled(true);
            }
        }.start();
    }

    private void verifyOtp() {
        String enteredOtp = etOtp.getText().toString().trim();

        if (TextUtils.isEmpty(enteredOtp)) {
            etOtp.setError("Enter OTP");
            return;
        }

        if (enteredOtp.length() != 6) {
            etOtp.setError("OTP must be 6 digits");
            return;
        }

        if (enteredOtp.equals(generatedOtp)) {
            // OTP verified successfully
            if (otpTimer != null) {
                otpTimer.cancel();
            }
            Toast.makeText(this, "OTP verified successfully", Toast.LENGTH_SHORT).show();
            showPasswordLayout();
        } else {
            Toast.makeText(this, "Invalid OTP. Please try again.", Toast.LENGTH_SHORT).show();
            etOtp.setError("Invalid OTP");
        }
    }

    private void resendOtp() {
        etOtp.setText("");
        generateAndSendOtp();
    }

    private void resetPassword() {
        String newPassword = etNewPassword.getText().toString().trim();
        String confirmPassword = etConfirmPassword.getText().toString().trim();

        if (TextUtils.isEmpty(newPassword)) {
            etNewPassword.setError("Password is required");
            return;
        }

        if (newPassword.length() < 6) {
            etNewPassword.setError("Password must be at least 6 characters");
            return;
        }

        if (TextUtils.isEmpty(confirmPassword)) {
            etConfirmPassword.setError("Confirm password is required");
            return;
        }

        if (!newPassword.equals(confirmPassword)) {
            etConfirmPassword.setError("Passwords do not match");
            return;
        }

        // Update password in database
        if (dbHelper.resetPassword(userId, newPassword)) {
            Toast.makeText(this, "Password reset successfully! Please login with new password.",
                    Toast.LENGTH_LONG).show();
            finish();
        } else {
            Toast.makeText(this, "Failed to reset password. Please try again.",
                    Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (otpTimer != null) {
            otpTimer.cancel();
        }
    }
}