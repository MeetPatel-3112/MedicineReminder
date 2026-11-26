package com.example.medicinereminder;

import android.Manifest;
import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private TextView tvWelcome, tvTodayDate, tvTotalMedicines, tvTodayMedicines, tvTakenMedicines, tvMissedMedicines;
    private TextView tvNoPreviousMedicines, tvNoTodayMedicines, tvNoUpcomingMedicines;
    private RecyclerView rvTodayMedicines, rvPreviousMedicines, rvUpcomingMedicines;
    private FloatingActionButton fabAddMedicine;
    private CardView cvViewAll, cvProfile;
    private DatabaseHelper dbHelper;
    private int userId;
    private String username;
    private MedicineAdapter todayAdapter, previousAdapter, upcomingAdapter;
    private List<Medicine> todayMedicines, previousMedicines, upcomingMedicines;

    // Permission launcher for Android 13+
    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    android.widget.Toast.makeText(this, "Notification permission granted",
                            android.widget.Toast.LENGTH_SHORT).show();
                    checkExactAlarmPermission();
                } else {
                    showPermissionDeniedDialog();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        dbHelper = new DatabaseHelper(this);

        SharedPreferences prefs = getSharedPreferences("MedicineReminderPrefs", MODE_PRIVATE);
        userId = prefs.getInt("userId", -1);
        username = prefs.getString("username", "User");

        initializeViews();
        requestNotificationPermissions();
        checkBatteryOptimization(); // Check battery optimization
        loadDashboardData();
        setupClickListeners();
    }

    private void initializeViews() {
        tvWelcome = findViewById(R.id.tvWelcome);
        tvTodayDate = findViewById(R.id.tvTodayDate);
        tvTotalMedicines = findViewById(R.id.tvTotalMedicines);
        tvTodayMedicines = findViewById(R.id.tvTodayMedicines);
        tvTakenMedicines = findViewById(R.id.tvTakenMedicines);
        tvMissedMedicines = findViewById(R.id.tvMissedMedicines);

        rvPreviousMedicines = findViewById(R.id.rvPreviousMedicines);
        rvTodayMedicines = findViewById(R.id.rvTodayMedicines);
        rvUpcomingMedicines = findViewById(R.id.rvUpcomingMedicines);

        tvNoPreviousMedicines = findViewById(R.id.tvNoPreviousMedicines);
        tvNoTodayMedicines = findViewById(R.id.tvNoTodayMedicines);
        tvNoUpcomingMedicines = findViewById(R.id.tvNoUpcomingMedicines);

        fabAddMedicine = findViewById(R.id.fabAddMedicine);
        cvViewAll = findViewById(R.id.cvViewAll);
        cvProfile = findViewById(R.id.cvProfile);

        tvWelcome.setText("Welcome, " + username + "!");

        SimpleDateFormat dateFormat = new SimpleDateFormat("EEEE, MMM dd, yyyy", Locale.getDefault());
        tvTodayDate.setText(dateFormat.format(new Date()));

        // Initialize lists and adapters
        previousMedicines = new ArrayList<>();
        todayMedicines = new ArrayList<>();
        upcomingMedicines = new ArrayList<>();

        previousAdapter = new MedicineAdapter(this, previousMedicines, this::onPreviousMedicineClick);
        todayAdapter = new MedicineAdapter(this, todayMedicines, this::onMedicineClick);
        upcomingAdapter = new MedicineAdapter(this, upcomingMedicines, this::onUpcomingMedicineClick);

        rvPreviousMedicines.setLayoutManager(new LinearLayoutManager(this));
        rvPreviousMedicines.setAdapter(previousAdapter);

        rvTodayMedicines.setLayoutManager(new LinearLayoutManager(this));
        rvTodayMedicines.setAdapter(todayAdapter);

        rvUpcomingMedicines.setLayoutManager(new LinearLayoutManager(this));
        rvUpcomingMedicines.setAdapter(upcomingAdapter);
    }

    private void requestNotificationPermissions() {
        // For Android 13 and above, request notification permission
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            } else {
                checkExactAlarmPermission();
            }
        } else {
            checkExactAlarmPermission();
        }
    }

    private void checkExactAlarmPermission() {
        // For Android 12 and above, check exact alarm permission
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlarmManager alarmManager = (AlarmManager) getSystemService(ALARM_SERVICE);
            if (alarmManager != null && !alarmManager.canScheduleExactAlarms()) {
                showExactAlarmPermissionDialog();
            }
        }
    }

    private void checkBatteryOptimization() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PowerManager powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
            String packageName = getPackageName();

            if (powerManager != null && !powerManager.isIgnoringBatteryOptimizations(packageName)) {
                new AlertDialog.Builder(this)
                        .setTitle("Battery Optimization")
                        .setMessage("For reliable medicine reminders, please disable battery optimization for this app. " +
                                "This ensures alarms work even when the app is closed or phone is in deep sleep.")
                        .setPositiveButton("Disable", (dialog, which) -> {
                            try {
                                Intent intent = new Intent();
                                intent.setAction(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                                intent.setData(Uri.parse("package:" + packageName));
                                startActivity(intent);
                            } catch (Exception e) {
                                // Fallback to battery optimization settings
                                Intent intent = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                                startActivity(intent);
                            }
                        })
                        .setNegativeButton("Later", null)
                        .show();
            }
        }
    }

    private void showExactAlarmPermissionDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Permission Required")
                .setMessage("This app needs permission to schedule exact alarms for medicine reminders. " +
                        "Please enable 'Alarms & reminders' permission in settings.")
                .setPositiveButton("Open Settings", (dialog, which) -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                        intent.setData(Uri.parse("package:" + getPackageName()));
                        startActivity(intent);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showPermissionDeniedDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Permission Denied")
                .setMessage("Notification permission is required to send medicine reminders. " +
                        "You can enable it in app settings.")
                .setPositiveButton("Settings", (dialog, which) -> {
                    Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                    intent.setData(Uri.parse("package:" + getPackageName()));
                    startActivity(intent);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void setupClickListeners() {
        fabAddMedicine.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, AddMedicineActivity.class);
            startActivity(intent);
        });

        cvViewAll.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, MedicineListActivity.class);
            startActivity(intent);
        });

        cvProfile.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, ProfileActivity.class);
            startActivity(intent);
        });
    }

    private void loadDashboardData() {
        Cursor cursor = dbHelper.getAllMedicines(userId);

        if (cursor == null) {
            android.util.Log.e("MainActivity", "Cursor is null");
            return;
        }

        int totalCount = cursor.getCount();

        previousMedicines.clear();
        todayMedicines.clear();
        upcomingMedicines.clear();

        // Get today's date
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        String today = dateFormat.format(new Date());

        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.DAY_OF_YEAR, 1);
        String tomorrow = dateFormat.format(calendar.getTime());

        while (cursor.moveToNext()) {
            int id = cursor.getInt(cursor.getColumnIndexOrThrow("medicine_id"));
            String name = cursor.getString(cursor.getColumnIndexOrThrow("medicine_name"));
            String dosage = cursor.getString(cursor.getColumnIndexOrThrow("dosage"));
            String time = cursor.getString(cursor.getColumnIndexOrThrow("time"));
            String frequency = cursor.getString(cursor.getColumnIndexOrThrow("frequency"));
            String startDate = cursor.getString(cursor.getColumnIndexOrThrow("start_date"));
            String endDate = cursor.getString(cursor.getColumnIndexOrThrow("end_date"));
            String notes = cursor.getString(cursor.getColumnIndexOrThrow("notes"));

            Medicine medicine = new Medicine(id, userId, name, dosage, time, frequency,
                    startDate, endDate, notes);

            // Check if medicine is scheduled for today
            if (isMedicineScheduledForToday(startDate, endDate, frequency, today)) {
                todayMedicines.add(medicine);
            }
            // Check if medicine is from previous days (before today)
            else if (isMedicineScheduledForPreviousDays(startDate, endDate, frequency, today)) {
                previousMedicines.add(medicine);
            }
            // Check if medicine is for upcoming days (after today)
            else if (isMedicineScheduledForUpcomingDays(startDate, endDate, frequency, today)) {
                upcomingMedicines.add(medicine);
            }
        }
        cursor.close();

        // Count taken and missed medicines
        int takenCount = getTodayTakenCount();
        int missedCount = getTodayMissedCount();

        tvTotalMedicines.setText(String.valueOf(totalCount));
        tvTodayMedicines.setText(String.valueOf(todayMedicines.size()));
        tvTakenMedicines.setText(String.valueOf(takenCount));
        tvMissedMedicines.setText(String.valueOf(missedCount));

        // Update adapters
        previousAdapter.notifyDataSetChanged();
        todayAdapter.notifyDataSetChanged();
        upcomingAdapter.notifyDataSetChanged();

        // Show/hide empty state messages
        tvNoPreviousMedicines.setVisibility(previousMedicines.isEmpty() ? View.VISIBLE : View.GONE);
        rvPreviousMedicines.setVisibility(previousMedicines.isEmpty() ? View.GONE : View.VISIBLE);

        tvNoTodayMedicines.setVisibility(todayMedicines.isEmpty() ? View.VISIBLE : View.GONE);
        rvTodayMedicines.setVisibility(todayMedicines.isEmpty() ? View.GONE : View.VISIBLE);

        tvNoUpcomingMedicines.setVisibility(upcomingMedicines.isEmpty() ? View.VISIBLE : View.GONE);
        rvUpcomingMedicines.setVisibility(upcomingMedicines.isEmpty() ? View.GONE : View.VISIBLE);
    }

    // Get count of medicines marked as "Taken" today
    private int getTodayTakenCount() {
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        String today = dateFormat.format(new Date());

        int count = 0;
        for (Medicine medicine : todayMedicines) {
            // Get number of times for this medicine
            String[] times = medicine.getTime().split(",");

            // Check each time index
            for (int i = 0; i < times.length; i++) {
                String status = getTodayStatus(medicine.getId(), today, i);
                if ("Taken".equals(status)) {
                    count++;
                }
            }
        }
        return count;
    }

    // Get count of medicines that are scheduled today but NOT taken (missed)
    private int getTodayMissedCount() {
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        String today = dateFormat.format(new Date());

        int count = 0;
        for (Medicine medicine : todayMedicines) {
            String[] times = medicine.getTime().split(",");

            for (int i = 0; i < times.length; i++) {
                String status = getTodayStatus(medicine.getId(), today, i);
                // Count as missed only if status is null (not taken, not explicitly marked as missed)
                if (status == null) {
                    // Check if the scheduled time has passed
                    if (hasMedicineTimePassed(times[i].trim())) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    // Check if medicine time has passed
    private boolean hasMedicineTimePassed(String medicineTime) {
        try {
            SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
            Date currentTime = new Date();
            Date scheduledTime = timeFormat.parse(medicineTime);

            // Get current time and scheduled time for comparison
            String currentTimeStr = timeFormat.format(currentTime);
            Date currentTimeParsed = timeFormat.parse(currentTimeStr);

            return currentTimeParsed.after(scheduledTime);
        } catch (Exception e) {
            return false;
        }
    }

    // Get today's status for a medicine and specific time index
    private String getTodayStatus(int medicineId, String today, int timeIndex) {
        Cursor historyCursor = dbHelper.getMedicineHistoryForTime(medicineId, timeIndex);

        String status = null;
        while (historyCursor.moveToNext()) {
            String date = historyCursor.getString(historyCursor.getColumnIndexOrThrow("date"));
            String historyStatus = historyCursor.getString(historyCursor.getColumnIndexOrThrow("status"));

            if (date.equals(today)) {
                // Return the latest status for today
                // If "Taken" is found, prioritize it
                if ("Taken".equals(historyStatus)) {
                    status = "Taken";
                    break;
                } else if ("Missed".equals(historyStatus) && status == null) {
                    status = "Missed";
                }
            }
        }
        historyCursor.close();

        return status;
    }

    private boolean isMedicineScheduledForToday(String startDate, String endDate, String frequency, String today) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            Date todayDate = sdf.parse(today);
            Date start = sdf.parse(startDate);
            Date end = endDate != null && !endDate.isEmpty() ? sdf.parse(endDate) : null;

            // Check if today is within the medicine's date range
            if (todayDate.before(start)) {
                return false; // Haven't started yet
            }

            if (end != null && todayDate.after(end)) {
                return false; // Already ended
            }

            // Check if today equals start date or is within range
            return !todayDate.before(start) && (end == null || !todayDate.after(end));

        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Date parsing error: " + e.getMessage());
            return false;
        }
    }

    private boolean isMedicineScheduledForPreviousDays(String startDate, String endDate, String frequency, String today) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            Date todayDate = sdf.parse(today);
            Date start = sdf.parse(startDate);
            Date end = endDate != null && !endDate.isEmpty() ? sdf.parse(endDate) : null;

            // Medicine is from previous days if:
            // 1. Start date is before today AND
            // 2. End date is before today (if end date exists)
            if (start.before(todayDate)) {
                // If there's an end date, check if it's before today
                if (end != null && end.before(todayDate)) {
                    return true;
                }
                // If no end date but start is before today, don't show in previous
                // (it might be ongoing, so it should be in today's section)
                return false;
            }

            return false;

        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Date parsing error: " + e.getMessage());
            return false;
        }
    }

    private boolean isMedicineScheduledForUpcomingDays(String startDate, String endDate, String frequency, String today) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            Date todayDate = sdf.parse(today);
            Date start = sdf.parse(startDate);

            // Medicine is upcoming if start date is after today
            return start.after(todayDate);

        } catch (Exception e) {
            android.util.Log.e("MainActivity", "Date parsing error: " + e.getMessage());
            return false;
        }
    }

    // Handler for previous medicine clicks
    private void onPreviousMedicineClick(Medicine medicine) {
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

        // Get the actual date this medicine was scheduled (using end date or last day before today)
        String medicineDate = medicine.getEndDate();
        if (medicineDate == null || medicineDate.isEmpty()) {
            Calendar cal = Calendar.getInstance();
            cal.add(Calendar.DAY_OF_YEAR, -1); // Yesterday
            medicineDate = dateFormat.format(cal.getTime());
        }

        String status = getStatusForDate(medicine.getId(), medicineDate);
        String statusText = status != null ? "\nStatus: " + status : "\nStatus: Missed";

        new AlertDialog.Builder(this)
                .setTitle(medicine.getName())
                .setMessage("Dosage: " + medicine.getDosage() + "\n" +
                        "Time: " + medicine.getTime() + "\n" +
                        "Frequency: " + medicine.getFrequency() + "\n" +
                        "Date: " + medicineDate + statusText)
                .setPositiveButton("Close", null)
                .show();
    }

    // Handler for today's medicine clicks
    private void onMedicineClick(Medicine medicine) {
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        String today = dateFormat.format(new Date());

        String[] times = medicine.getTime().split(",");

        // Build status for each time
        StringBuilder statusBuilder = new StringBuilder();
        for (int i = 0; i < times.length; i++) {
            String status = getTodayStatus(medicine.getId(), today, i);
            String statusText = status != null ? status : "Pending";
            statusBuilder.append("Time ").append(i + 1).append(" (").append(times[i].trim())
                    .append("): ").append(statusText).append("\n");
        }

        new AlertDialog.Builder(this)
                .setTitle(medicine.getName())
                .setMessage("Dosage: " + medicine.getDosage() + "\n" +
                        "Frequency: " + medicine.getFrequency() + "\n\n" +
                        statusBuilder.toString())
                .setPositiveButton("Mark as Taken", (dialog, which) -> {
                    // Show dialog to select which time to mark
                    showMarkTakenDialog(medicine, times, today);
                })
                .setNeutralButton("Close", null)
                .show();
    }

    private void showMarkTakenDialog(Medicine medicine, String[] times, String today) {
        String[] timeOptions = new String[times.length];
        for (int i = 0; i < times.length; i++) {
            String status = getTodayStatus(medicine.getId(), today, i);
            String statusText = status != null ? " - " + status : " - Pending";
            timeOptions[i] = "Time " + (i + 1) + " (" + times[i].trim() + ")" + statusText;
        }

        new AlertDialog.Builder(this)
                .setTitle("Select Time to Mark as Taken")
                .setItems(timeOptions, (dialog, which) -> {
                    markMedicineStatus(medicine.getId(), "Taken", which);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // Handler for upcoming medicine clicks
    private void onUpcomingMedicineClick(Medicine medicine) {
        new AlertDialog.Builder(this)
                .setTitle(medicine.getName())
                .setMessage("Dosage: " + medicine.getDosage() + "\n" +
                        "Time: " + medicine.getTime() + "\n" +
                        "Frequency: " + medicine.getFrequency() + "\n" +
                        "Start Date: " + medicine.getStartDate() + "\n" +
                        "Status: Scheduled")
                .setPositiveButton("Close", null)
                .show();
    }

    // Get status for a specific date (without time index for backward compatibility)
    private String getStatusForDate(int medicineId, String date) {
        Cursor historyCursor = dbHelper.getMedicineHistory(medicineId);

        String status = null;
        while (historyCursor.moveToNext()) {
            String historyDate = historyCursor.getString(historyCursor.getColumnIndexOrThrow("date"));
            String historyStatus = historyCursor.getString(historyCursor.getColumnIndexOrThrow("status"));

            if (historyDate.equals(date)) {
                if ("Taken".equals(historyStatus)) {
                    status = "Taken";
                    break;
                } else if ("Missed".equals(historyStatus) && status == null) {
                    status = "Missed";
                }
            }
        }
        historyCursor.close();

        return status;
    }

    private void markMedicineStatus(int medicineId, String status, int timeIndex) {
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
        String date = dateFormat.format(new Date());
        String time = timeFormat.format(new Date());

        if (dbHelper.addMedicineHistoryForTime(medicineId, date, time, status, timeIndex)) {
            android.widget.Toast.makeText(this, "Marked as " + status,
                    android.widget.Toast.LENGTH_SHORT).show();

            // Cancel repeating reminders when marked as taken
            if ("Taken".equals(status)) {
                AlarmReceiver.cancelRepeatingReminders(this, medicineId, timeIndex);
            }

            loadDashboardData(); // Refresh the dashboard
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadDashboardData();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_logout) {
            logout();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void logout() {
        new AlertDialog.Builder(this)
                .setTitle("Logout")
                .setMessage("Are you sure you want to logout?")
                .setIcon(R.drawable.ic_logout)
                .setPositiveButton("Yes", (dialog, which) -> {
                    // Clear SharedPreferences
                    SharedPreferences prefs = getSharedPreferences("MedicineReminderPrefs", MODE_PRIVATE);
                    prefs.edit().clear().apply();

                    // Navigate to Login screen and clear back stack
                    Intent intent = new Intent(MainActivity.this, LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("No", null)
                .setCancelable(true)
                .show();
    }
}