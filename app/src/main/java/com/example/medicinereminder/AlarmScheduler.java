package com.example.medicinereminder;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class AlarmScheduler {

    private static final String TAG = "AlarmScheduler";

    /**
     * Schedule multiple alarms for a medicine with multiple times
     */
    public static void scheduleMedicineAlarms(Context context, int medicineId, String medicineName,
                                              String medicineDosage, List<String> times, String startDate) {
        for (int i = 0; i < times.size(); i++) {
            scheduleSingleAlarm(context, medicineId, medicineName, medicineDosage,
                    times.get(i), startDate, i);
        }
    }

    /**
     * Schedule a single REPEATING alarm for a medicine at specific time
     */
    private static void scheduleSingleAlarm(Context context, int medicineId, String medicineName,
                                            String medicineDosage, String time, String startDate, int timeIndex) {
        try {
            AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

            if (alarmManager == null) {
                Log.e(TAG, "AlarmManager is null");
                return;
            }

            // Parse the time (HH:mm format)
            SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
            SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

            Date medicineTime = timeFormat.parse(time);
            Date start = dateFormat.parse(startDate);

            if (medicineTime == null || start == null) {
                Log.e(TAG, "Failed to parse time or date");
                return;
            }

            // Create calendar for today with medicine time
            Calendar calendar = Calendar.getInstance();
            Calendar medicineCalendar = Calendar.getInstance();
            medicineCalendar.setTime(medicineTime);

            calendar.set(Calendar.HOUR_OF_DAY, medicineCalendar.get(Calendar.HOUR_OF_DAY));
            calendar.set(Calendar.MINUTE, medicineCalendar.get(Calendar.MINUTE));
            calendar.set(Calendar.SECOND, 0);
            calendar.set(Calendar.MILLISECOND, 0);

            // If the time has already passed today, schedule for tomorrow
            if (calendar.getTimeInMillis() <= System.currentTimeMillis()) {
                calendar.add(Calendar.DAY_OF_MONTH, 1);
            }

            // Check if start date is in the future
            Calendar startCalendar = Calendar.getInstance();
            startCalendar.setTime(start);
            startCalendar.set(Calendar.HOUR_OF_DAY, medicineCalendar.get(Calendar.HOUR_OF_DAY));
            startCalendar.set(Calendar.MINUTE, medicineCalendar.get(Calendar.MINUTE));
            startCalendar.set(Calendar.SECOND, 0);

            // If start date is in the future, use that instead
            if (startCalendar.getTimeInMillis() > calendar.getTimeInMillis()) {
                calendar = startCalendar;
            }

            Intent intent = new Intent(context, AlarmReceiver.class);
            intent.setAction("com.example.medicinereminder.ALARM_ACTION");
            intent.putExtra("medicineId", medicineId);
            intent.putExtra("medicineName", medicineName);
            intent.putExtra("medicineDosage", medicineDosage);
            intent.putExtra("timeIndex", timeIndex);

            // Use unique request code for each time (medicineId * 100 + timeIndex)
            int requestCode = medicineId * 100 + timeIndex;

            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );

            // CRITICAL: Use setRepeating for daily repeating alarms
            // This ensures the alarm fires every day even when app is closed
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                // For Android 6.0+, use setExactAndAllowWhileIdle but reschedule after each alarm
                alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        calendar.getTimeInMillis(),
                        pendingIntent
                );
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                alarmManager.setExact(
                        AlarmManager.RTC_WAKEUP,
                        calendar.getTimeInMillis(),
                        pendingIntent
                );
            } else {
                // For older versions, use setRepeating (works reliably)
                alarmManager.setRepeating(
                        AlarmManager.RTC_WAKEUP,
                        calendar.getTimeInMillis(),
                        AlarmManager.INTERVAL_DAY,
                        pendingIntent
                );
            }

            SimpleDateFormat displayFormat = new SimpleDateFormat("MMM dd, yyyy 'at' hh:mm a", Locale.getDefault());
            Log.d(TAG, "Alarm " + (timeIndex + 1) + " scheduled for " + medicineName + " at " + displayFormat.format(calendar.getTime()));

        } catch (Exception e) {
            Log.e(TAG, "Error scheduling alarm: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Schedule alarm for a medicine at specific time (backward compatibility)
     */
    public static void scheduleMedicineAlarm(Context context, int medicineId, String medicineName,
                                             String medicineDosage, String time, String startDate) {
        try {
            AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

            if (alarmManager == null) {
                Log.e(TAG, "AlarmManager is null");
                return;
            }

            // Check if time contains multiple times (comma-separated)
            String[] times = time.split(",");

            for (int i = 0; i < times.length; i++) {
                scheduleSingleAlarm(context, medicineId, medicineName, medicineDosage,
                        times[i].trim(), startDate, i);
            }

        } catch (Exception e) {
            Log.e(TAG, "Error scheduling alarm: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Schedule snooze alarm for specific minutes
     */
    public static void scheduleSnoozeAlarm(Context context, int medicineId, String medicineName,
                                           String medicineDosage, int timeIndex, int minutes) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        Intent intent = new Intent(context, AlarmReceiver.class);
        intent.setAction("com.example.medicinereminder.ALARM_ACTION");
        intent.putExtra("medicineId", medicineId);
        intent.putExtra("medicineName", medicineName);
        intent.putExtra("medicineDosage", medicineDosage);
        intent.putExtra("timeIndex", timeIndex);

        // Use different request code for snooze (20000 range)
        int requestCode = medicineId * 100 + timeIndex + 20000;

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.MINUTE, minutes);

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
                Log.d(TAG, "Snooze alarm scheduled for " + minutes + " minutes");
            } catch (SecurityException e) {
                Log.e(TAG, "Permission denied for exact alarm: " + e.getMessage());
            }
        }
    }

    /**
     * Cancel all alarms for a specific medicine
     */
    public static void cancelMedicineAlarm(Context context, int medicineId) {
        try {
            AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

            // Cancel up to 10 possible time slots (should cover all cases)
            for (int timeIndex = 0; timeIndex < 10; timeIndex++) {
                Intent intent = new Intent(context, AlarmReceiver.class);
                intent.setAction("com.example.medicinereminder.ALARM_ACTION");
                int requestCode = medicineId * 100 + timeIndex;

                PendingIntent pendingIntent = PendingIntent.getBroadcast(
                        context,
                        requestCode,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                );

                if (alarmManager != null) {
                    alarmManager.cancel(pendingIntent);
                }
            }

            Log.d(TAG, "All alarms cancelled for medicine ID: " + medicineId);

            // Also cancel repeat reminders (10000 range)
            for (int timeIndex = 0; timeIndex < 10; timeIndex++) {
                Intent repeatIntent = new Intent(context, AlarmReceiver.class);
                repeatIntent.setAction("com.example.medicinereminder.ALARM_ACTION");
                int repeatRequestCode = medicineId * 100 + timeIndex + 10000;

                PendingIntent repeatPendingIntent = PendingIntent.getBroadcast(
                        context,
                        repeatRequestCode,
                        repeatIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                );

                if (alarmManager != null) {
                    alarmManager.cancel(repeatPendingIntent);
                }
            }

            // Cancel snooze alarms (20000 range)
            for (int timeIndex = 0; timeIndex < 10; timeIndex++) {
                Intent snoozeIntent = new Intent(context, AlarmReceiver.class);
                snoozeIntent.setAction("com.example.medicinereminder.ALARM_ACTION");
                int snoozeRequestCode = medicineId * 100 + timeIndex + 20000;

                PendingIntent snoozePendingIntent = PendingIntent.getBroadcast(
                        context,
                        snoozeRequestCode,
                        snoozeIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                );

                if (alarmManager != null) {
                    alarmManager.cancel(snoozePendingIntent);
                }
            }

        } catch (Exception e) {
            Log.e(TAG, "Error cancelling alarm: " + e.getMessage());
        }
    }

    /**
     * Check if app can schedule exact alarms (Android 12+)
     */
    public static boolean canScheduleExactAlarms(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            return alarmManager != null && alarmManager.canScheduleExactAlarms();
        }
        return true;
    }
}