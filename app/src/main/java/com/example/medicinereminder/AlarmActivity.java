package com.example.medicinereminder;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class AlarmActivity extends AppCompatActivity {

    private static final String TAG = "AlarmActivity";
    private static Ringtone ringtone;
    private static Vibrator vibrator;
    private PowerManager.WakeLock wakeLock;

    private int medicineId;
    private String medicineName;
    private String medicineDosage;
    private int timeIndex;
    private boolean isAlarmMuted = false;

    private TextView tvMedicineName;
    private TextView tvMedicineDosage;
    private TextView tvAlarmTime;
    private Button btnDismiss;
    private Button btnSnooze;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // CRITICAL: Acquire wake lock first
        PowerManager powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
        wakeLock = powerManager.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK |
                        PowerManager.ACQUIRE_CAUSES_WAKEUP |
                        PowerManager.ON_AFTER_RELEASE,
                "MedicineReminder::AlarmActivityWakeLock"
        );
        wakeLock.acquire(10 * 60 * 1000L); // 10 minutes timeout

        // Show alarm over lock screen
        setupWindowFlags();

        setContentView(R.layout.activity_alarm);

        // Get data from intent
        Intent intent = getIntent();
        medicineId = intent.getIntExtra("medicineId", -1);
        medicineName = intent.getStringExtra("medicineName");
        medicineDosage = intent.getStringExtra("medicineDosage");
        timeIndex = intent.getIntExtra("timeIndex", 0);

        if (medicineId == -1 || medicineName == null) {
            Log.e(TAG, "Invalid medicine data");
            finish();
            return;
        }

        initializeViews();
        startAlarmSound();
        startVibration();
    }

    private void setupWindowFlags() {
        // CRITICAL: Set all flags to show over lock screen and turn screen on
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
            KeyguardManager keyguardManager = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            if (keyguardManager != null) {
                keyguardManager.requestDismissKeyguard(this, null);
            }
        } else {
            getWindow().addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
                            WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD |
                            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            );
        }

        // Keep screen on and show over everything
        getWindow().addFlags(
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON |
                        WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON
        );

        // For Android 10+ (API 29+), request to show on lock screen
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
    }

    private void initializeViews() {
        tvMedicineName = findViewById(R.id.tvAlarmMedicineName);
        tvMedicineDosage = findViewById(R.id.tvAlarmMedicineDosage);
        tvAlarmTime = findViewById(R.id.tvAlarmTime);
        btnDismiss = findViewById(R.id.btnDismissAlarm);
        btnSnooze = findViewById(R.id.btnSnoozeAlarm);

        // Set medicine details
        tvMedicineName.setText(medicineName);

        if (medicineDosage != null && !medicineDosage.isEmpty()) {
            tvMedicineDosage.setText("Dosage: " + medicineDosage);
            tvMedicineDosage.setVisibility(View.VISIBLE);
        } else {
            tvMedicineDosage.setVisibility(View.GONE);
        }

        // Set current time
        SimpleDateFormat timeFormat = new SimpleDateFormat("hh:mm a", Locale.getDefault());
        tvAlarmTime.setText(timeFormat.format(new Date()));

        // Set click listeners
        btnDismiss.setOnClickListener(v -> dismissAlarm());
        btnSnooze.setOnClickListener(v -> snoozeAlarm());
    }

    private void startAlarmSound() {
        try {
            // Get default alarm sound
            Uri alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (alarmUri == null) {
                alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            }
            if (alarmUri == null) {
                alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            }

            ringtone = RingtoneManager.getRingtone(getApplicationContext(), alarmUri);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                AudioAttributes attributes = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .setFlags(AudioAttributes.FLAG_AUDIBILITY_ENFORCED)
                        .build();
                ringtone.setAudioAttributes(attributes);
            } else {
                ringtone.setStreamType(AudioManager.STREAM_ALARM);
            }

            // CRITICAL: Set volume to maximum for alarm stream
            AudioManager audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (audioManager != null) {
                int maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM);
                int currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM);

                // If volume is too low, set to 70% of max
                if (currentVolume < maxVolume * 0.3) {
                    audioManager.setStreamVolume(AudioManager.STREAM_ALARM,
                            (int)(maxVolume * 0.7), 0);
                }
            }

            if (ringtone != null && !isAlarmMuted) {
                ringtone.play();
                Log.d(TAG, "Alarm sound started");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error playing alarm sound: " + e.getMessage());
        }
    }

    private void startVibration() {
        try {
            vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null && vibrator.hasVibrator() && !isAlarmMuted) {
                long[] pattern = {0, 1000, 500, 1000, 500, 1000, 500, 1000}; // Vibration pattern

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    VibrationEffect effect = VibrationEffect.createWaveform(pattern, 0); // 0 means repeat
                    vibrator.vibrate(effect);
                } else {
                    vibrator.vibrate(pattern, 0);
                }
                Log.d(TAG, "Vibration started");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error starting vibration: " + e.getMessage());
        }
    }

    private void stopAlarmSound() {
        try {
            if (ringtone != null && ringtone.isPlaying()) {
                ringtone.stop();
                Log.d(TAG, "Alarm sound stopped");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error stopping alarm sound: " + e.getMessage());
        }
    }

    private void stopVibration() {
        try {
            if (vibrator != null) {
                vibrator.cancel();
                Log.d(TAG, "Vibration stopped");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error stopping vibration: " + e.getMessage());
        }
    }

    private void muteAlarm() {
        if (!isAlarmMuted) {
            stopAlarmSound();
            stopVibration();
            isAlarmMuted = true;
            Toast.makeText(this, "Alarm muted - Press Dismiss or Snooze", Toast.LENGTH_SHORT).show();
            Log.d(TAG, "Alarm muted by volume key");
        }
    }

    private void dismissAlarm() {
        // Mark medicine as taken
        DatabaseHelper dbHelper = new DatabaseHelper(this);
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
        String date = dateFormat.format(new Date());
        String time = timeFormat.format(new Date());

        if (dbHelper.addMedicineHistoryForTime(medicineId, date, time, "Taken", timeIndex)) {
            Toast.makeText(this, "✓ " + medicineName + " marked as taken", Toast.LENGTH_SHORT).show();

            // Cancel repeating reminders
            AlarmReceiver.cancelRepeatingReminders(this, medicineId, timeIndex);
        }

        stopAlarmSound();
        stopVibration();
        finish();
        Log.d(TAG, "Alarm dismissed - Medicine marked as taken");
    }

    private void snoozeAlarm() {
        // Schedule snooze for 5 minutes
        AlarmScheduler.scheduleSnoozeAlarm(this, medicineId, medicineName, medicineDosage, timeIndex, 5);

        Toast.makeText(this, "⏰ Alarm snoozed for 5 minutes", Toast.LENGTH_SHORT).show();

        stopAlarmSound();
        stopVibration();
        finish();
        Log.d(TAG, "Alarm snoozed for 5 minutes");
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        // Handle volume keys (side keys) - MUTE
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            muteAlarm();
            return true; // Consume the event
        }

        // Handle power button - SNOOZE
        if (keyCode == KeyEvent.KEYCODE_POWER) {
            snoozeAlarm();
            return true; // Consume the event
        }

        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void onBackPressed() {
        // Prevent back button from dismissing alarm
        // User must use Dismiss or Snooze buttons
        Toast.makeText(this, "Please use Dismiss or Snooze", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        stopAlarmSound();
        stopVibration();

        // Release wake lock
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }

        super.onDestroy();
        Log.d(TAG, "AlarmActivity destroyed");
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Don't stop alarm when activity goes to background
        // This ensures alarm keeps ringing even if user accidentally minimizes
    }
}