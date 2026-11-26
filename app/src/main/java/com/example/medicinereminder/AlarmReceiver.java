package com.example.medicinereminder;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.os.Build;
import android.os.PowerManager;
import android.util.Log;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Calendar;

public class AlarmReceiver extends BroadcastReceiver {

    private static final String TAG = "AlarmReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        // CRITICAL: Acquire wake lock to ensure device wakes up
        PowerManager powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        PowerManager.WakeLock wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "MedicineReminder::AlarmWakeLock"
        );
        wakeLock.acquire(60000); // 1 minute timeout

        try {
            String action = intent.getAction();

            // Handle boot completed - reschedule all alarms
            if (Intent.ACTION_BOOT_COMPLETED.equals(action)) {
                Log.d(TAG, "Boot completed - rescheduling alarms");
                rescheduleAllAlarms(context);
                return;
            }

            int medicineId = intent.getIntExtra("medicineId", -1);
            String medicineName = intent.getStringExtra("medicineName");
            String medicineDosage = intent.getStringExtra("medicineDosage");
            int timeIndex = intent.getIntExtra("timeIndex", 0);

            if (medicineId == -1 || medicineName == null) {
                Log.e(TAG, "Invalid medicine data received");
                return;
            }

            Log.d(TAG, "Alarm received for: " + medicineName + " (ID: " + medicineId + ", Time Index: " + timeIndex + ")");

            // Check if medicine was already taken today for this specific time
            if (isMedicineTakenToday(context, medicineId, timeIndex)) {
                Log.d(TAG, "Medicine already taken today for this time, skipping alarm");
                cancelRepeatingReminders(context, medicineId, timeIndex);

                // Reschedule for tomorrow
                rescheduleForTomorrow(context, medicineId, medicineName, medicineDosage, timeIndex);
                return;
            }

            // Launch full-screen alarm activity
            launchAlarmActivity(context, medicineId, medicineName, medicineDosage, timeIndex);

            // Schedule repeat reminder in 5 minutes if not taken
            scheduleRepeatReminder(context, medicineId, medicineName, medicineDosage, timeIndex);

            // Reschedule the main alarm for tomorrow (for Android 6.0+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                rescheduleForTomorrow(context, medicineId, medicineName, medicineDosage, timeIndex);
            }

        } finally {
            // Release wake lock
            if (wakeLock.isHeld()) {
                wakeLock.release();
            }
        }
    }

    private void launchAlarmActivity(Context context, int medicineId, String medicineName,
                                     String medicineDosage, int timeIndex) {
        Intent alarmIntent = new Intent(context, AlarmActivity.class);
        alarmIntent.putExtra("medicineId", medicineId);
        alarmIntent.putExtra("medicineName", medicineName);
        alarmIntent.putExtra("medicineDosage", medicineDosage);
        alarmIntent.putExtra("timeIndex", timeIndex);

        // CRITICAL: Flags to show activity over lock screen and start from background
        alarmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK |
                Intent.FLAG_ACTIVITY_CLEAR_TOP |
                Intent.FLAG_ACTIVITY_NO_HISTORY |
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);

        context.startActivity(alarmIntent);
        Log.d(TAG, "Alarm activity launched for: " + medicineName);
    }

    private boolean isMedicineTakenToday(Context context, int medicineId, int timeIndex) {
        DatabaseHelper dbHelper = new DatabaseHelper(context);
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        String today = dateFormat.format(new Date());

        Cursor cursor = dbHelper.getMedicineHistoryForTime(medicineId, timeIndex);
        boolean isTaken = false;

        while (cursor.moveToNext()) {
            String date = cursor.getString(cursor.getColumnIndexOrThrow("date"));
            String status = cursor.getString(cursor.getColumnIndexOrThrow("status"));

            if (date.equals(today) && "Taken".equals(status)) {
                isTaken = true;
                break;
            }
        }
        cursor.close();
        return isTaken;
    }

    private void scheduleRepeatReminder(Context context, int medicineId, String medicineName,
                                        String medicineDosage, int timeIndex) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        Intent intent = new Intent(context, AlarmReceiver.class);
        intent.setAction("com.example.medicinereminder.ALARM_ACTION");
        intent.putExtra("medicineId", medicineId);
        intent.putExtra("medicineName", medicineName);
        intent.putExtra("medicineDosage", medicineDosage);
        intent.putExtra("timeIndex", timeIndex);

        // Use unique request code for repeat reminders
        int requestCode = medicineId * 100 + timeIndex + 10000;

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.MINUTE, 5); // Repeat after 5 minutes

        if (alarmManager != null) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            calendar.getTimeInMillis(),
                            pendingIntent
                    );
                } else {
                    alarmManager.setExact(
                            AlarmManager.RTC_WAKEUP,
                            calendar.getTimeInMillis(),
                            pendingIntent
                    );
                }
                Log.d(TAG, "Scheduled repeat reminder in 5 minutes for: " + medicineName);
            } catch (SecurityException e) {
                Log.e(TAG, "Permission denied for exact alarm: " + e.getMessage());
            }
        }
    }

    private void rescheduleForTomorrow(Context context, int medicineId, String medicineName,
                                       String medicineDosage, int timeIndex) {
        // Get the original alarm time from database
        DatabaseHelper dbHelper = new DatabaseHelper(context);
        Cursor cursor = dbHelper.getMedicineById(medicineId);

        if (cursor != null && cursor.moveToFirst()) {
            String timeString = cursor.getString(cursor.getColumnIndexOrThrow("time"));
            String[] times = timeString.split(",");

            if (timeIndex < times.length) {
                String time = times[timeIndex].trim();

                // Schedule for tomorrow at the same time
                AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

                try {
                    SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
                    Date medicineTime = timeFormat.parse(time);

                    Calendar calendar = Calendar.getInstance();
                    calendar.add(Calendar.DAY_OF_MONTH, 1); // Tomorrow

                    Calendar medicineCalendar = Calendar.getInstance();
                    medicineCalendar.setTime(medicineTime);

                    calendar.set(Calendar.HOUR_OF_DAY, medicineCalendar.get(Calendar.HOUR_OF_DAY));
                    calendar.set(Calendar.MINUTE, medicineCalendar.get(Calendar.MINUTE));
                    calendar.set(Calendar.SECOND, 0);
                    calendar.set(Calendar.MILLISECOND, 0);

                    Intent intent = new Intent(context, AlarmReceiver.class);
                    intent.setAction("com.example.medicinereminder.ALARM_ACTION");
                    intent.putExtra("medicineId", medicineId);
                    intent.putExtra("medicineName", medicineName);
                    intent.putExtra("medicineDosage", medicineDosage);
                    intent.putExtra("timeIndex", timeIndex);

                    int requestCode = medicineId * 100 + timeIndex;

                    PendingIntent pendingIntent = PendingIntent.getBroadcast(
                            context,
                            requestCode,
                            intent,
                            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                    );

                    if (alarmManager != null) {
                        alarmManager.setExactAndAllowWhileIdle(
                                AlarmManager.RTC_WAKEUP,
                                calendar.getTimeInMillis(),
                                pendingIntent
                        );
                        Log.d(TAG, "Rescheduled alarm for tomorrow: " + medicineName);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error rescheduling alarm: " + e.getMessage());
                }
            }
            cursor.close();
        }
    }

    public static void cancelRepeatingReminders(Context context, int medicineId, int timeIndex) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        Intent intent = new Intent(context, AlarmReceiver.class);
        intent.setAction("com.example.medicinereminder.ALARM_ACTION");
        int requestCode = medicineId * 100 + timeIndex + 10000;

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        if (alarmManager != null) {
            alarmManager.cancel(pendingIntent);
            Log.d(TAG, "Cancelled repeating reminders for medicine ID: " + medicineId + ", time index: " + timeIndex);
        }
    }

    private void rescheduleAllAlarms(Context context) {
        // Get all medicines from database and reschedule their alarms
        DatabaseHelper dbHelper = new DatabaseHelper(context);
        Cursor cursor = dbHelper.getAllMedicinesForAllUsers();

        if (cursor != null) {
            while (cursor.moveToNext()) {
                int medicineId = cursor.getInt(cursor.getColumnIndexOrThrow("medicine_id"));
                String medicineName = cursor.getString(cursor.getColumnIndexOrThrow("medicine_name"));
                String medicineDosage = cursor.getString(cursor.getColumnIndexOrThrow("dosage"));
                String timeString = cursor.getString(cursor.getColumnIndexOrThrow("time"));
                String startDate = cursor.getString(cursor.getColumnIndexOrThrow("start_date"));

                String[] times = timeString.split(",");
                for (int i = 0; i < times.length; i++) {
                    AlarmScheduler.scheduleMedicineAlarm(context, medicineId, medicineName,
                            medicineDosage, times[i].trim(), startDate);
                }
            }
            cursor.close();
        }

        Log.d(TAG, "All alarms rescheduled after boot");
    }
}