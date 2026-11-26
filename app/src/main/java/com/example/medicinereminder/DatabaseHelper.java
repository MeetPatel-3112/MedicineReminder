package com.example.medicinereminder;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "MedicineReminderDB";
    private static final int DATABASE_VERSION = 3; // Incremented version for time_index

    // Users Table
    private static final String TABLE_USERS = "users";
    private static final String COL_USER_ID = "user_id";
    private static final String COL_USERNAME = "username";
    private static final String COL_PASSWORD = "password";
    private static final String COL_EMAIL = "email";
    private static final String COL_PHONE = "phone";
    private static final String COL_PROFILE_IMAGE = "profile_image";

    // Medicines Table
    private static final String TABLE_MEDICINES = "medicines";
    private static final String COL_MED_ID = "medicine_id";
    private static final String COL_MED_USER_ID = "user_id";
    private static final String COL_MED_NAME = "medicine_name";
    private static final String COL_MED_DOSAGE = "dosage";
    private static final String COL_MED_TIME = "time";
    private static final String COL_MED_FREQUENCY = "frequency";
    private static final String COL_MED_START_DATE = "start_date";
    private static final String COL_MED_END_DATE = "end_date";
    private static final String COL_MED_NOTES = "notes";

    // Medicine History Table
    private static final String TABLE_HISTORY = "medicine_history";
    private static final String COL_HIST_ID = "history_id";
    private static final String COL_HIST_MED_ID = "medicine_id";
    private static final String COL_HIST_DATE = "date";
    private static final String COL_HIST_TIME = "time";
    private static final String COL_HIST_STATUS = "status";
    private static final String COL_HIST_TIME_INDEX = "time_index"; // New column

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // Create Users Table with profile_image column
        String createUsersTable = "CREATE TABLE " + TABLE_USERS + "("
                + COL_USER_ID + " INTEGER PRIMARY KEY AUTOINCREMENT,"
                + COL_USERNAME + " TEXT UNIQUE NOT NULL,"
                + COL_PASSWORD + " TEXT NOT NULL,"
                + COL_EMAIL + " TEXT,"
                + COL_PHONE + " TEXT,"
                + COL_PROFILE_IMAGE + " TEXT)";

        // Create Medicines Table
        String createMedicinesTable = "CREATE TABLE " + TABLE_MEDICINES + "("
                + COL_MED_ID + " INTEGER PRIMARY KEY AUTOINCREMENT,"
                + COL_MED_USER_ID + " INTEGER,"
                + COL_MED_NAME + " TEXT NOT NULL,"
                + COL_MED_DOSAGE + " TEXT,"
                + COL_MED_TIME + " TEXT,"
                + COL_MED_FREQUENCY + " TEXT,"
                + COL_MED_START_DATE + " TEXT,"
                + COL_MED_END_DATE + " TEXT,"
                + COL_MED_NOTES + " TEXT,"
                + "FOREIGN KEY(" + COL_MED_USER_ID + ") REFERENCES "
                + TABLE_USERS + "(" + COL_USER_ID + "))";

        // Create History Table with time_index
        String createHistoryTable = "CREATE TABLE " + TABLE_HISTORY + "("
                + COL_HIST_ID + " INTEGER PRIMARY KEY AUTOINCREMENT,"
                + COL_HIST_MED_ID + " INTEGER,"
                + COL_HIST_DATE + " TEXT,"
                + COL_HIST_TIME + " TEXT,"
                + COL_HIST_STATUS + " TEXT,"
                + COL_HIST_TIME_INDEX + " INTEGER DEFAULT 0,"
                + "FOREIGN KEY(" + COL_HIST_MED_ID + ") REFERENCES "
                + TABLE_MEDICINES + "(" + COL_MED_ID + "))";

        db.execSQL(createUsersTable);
        db.execSQL(createMedicinesTable);
        db.execSQL(createHistoryTable);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            // Add profile_image column to existing users table
            db.execSQL("ALTER TABLE " + TABLE_USERS + " ADD COLUMN " + COL_PROFILE_IMAGE + " TEXT");
        }
        if (oldVersion < 3) {
            // Add time_index column to existing history table
            db.execSQL("ALTER TABLE " + TABLE_HISTORY + " ADD COLUMN " + COL_HIST_TIME_INDEX + " INTEGER DEFAULT 0");
        }
    }

    // Hash password using SHA-256
    private String hashPassword(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(password.getBytes());
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            e.printStackTrace();
            return password;
        }
    }

    // User Registration
    public boolean registerUser(String username, String password, String email, String phone) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_USERNAME, username);
        values.put(COL_PASSWORD, hashPassword(password));
        values.put(COL_EMAIL, email);
        values.put(COL_PHONE, phone);

        long result = db.insert(TABLE_USERS, null, values);
        return result != -1;
    }

    // User Login
    public boolean loginUser(String username, String password) {
        SQLiteDatabase db = this.getReadableDatabase();
        String hashedPassword = hashPassword(password);

        Cursor cursor = db.query(TABLE_USERS,
                new String[]{COL_USER_ID},
                COL_USERNAME + "=? AND " + COL_PASSWORD + "=?",
                new String[]{username, hashedPassword},
                null, null, null);

        boolean exists = cursor.getCount() > 0;
        cursor.close();
        return exists;
    }

    // Get User ID
    public int getUserId(String username) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_USERS,
                new String[]{COL_USER_ID},
                COL_USERNAME + "=?",
                new String[]{username},
                null, null, null);

        int userId = -1;
        if (cursor.moveToFirst()) {
            userId = cursor.getInt(0);
        }
        cursor.close();
        return userId;
    }

    // Get User Details
    public Cursor getUserDetails(int userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.query(TABLE_USERS,
                null,
                COL_USER_ID + "=?",
                new String[]{String.valueOf(userId)},
                null, null, null);
    }

    // Update User Profile
    public boolean updateUserProfile(int userId, String username, String email, String phone) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_USERNAME, username);
        values.put(COL_EMAIL, email);
        values.put(COL_PHONE, phone);

        int result = db.update(TABLE_USERS, values,
                COL_USER_ID + "=?",
                new String[]{String.valueOf(userId)});
        return result > 0;
    }

    // Update Profile Image
    public boolean updateProfileImage(int userId, String imagePath) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_PROFILE_IMAGE, imagePath);

        int result = db.update(TABLE_USERS, values,
                COL_USER_ID + "=?",
                new String[]{String.valueOf(userId)});
        return result > 0;
    }

    // Remove Profile Image
    public boolean removeProfileImage(int userId) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.putNull(COL_PROFILE_IMAGE);

        int result = db.update(TABLE_USERS, values,
                COL_USER_ID + "=?",
                new String[]{String.valueOf(userId)});
        return result > 0;
    }

    // Check if username exists
    public boolean isUsernameExists(String username, int excludeUserId) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_USERS,
                new String[]{COL_USER_ID},
                COL_USERNAME + "=? AND " + COL_USER_ID + "!=?",
                new String[]{username, String.valueOf(excludeUserId)},
                null, null, null);

        boolean exists = cursor.getCount() > 0;
        cursor.close();
        return exists;
    }

    // Change Password
    public boolean changePassword(int userId, String oldPassword, String newPassword) {
        SQLiteDatabase db = this.getReadableDatabase();
        String hashedOldPassword = hashPassword(oldPassword);

        Cursor cursor = db.query(TABLE_USERS,
                new String[]{COL_USER_ID},
                COL_USER_ID + "=? AND " + COL_PASSWORD + "=?",
                new String[]{String.valueOf(userId), hashedOldPassword},
                null, null, null);

        if (cursor.getCount() > 0) {
            cursor.close();
            ContentValues values = new ContentValues();
            values.put(COL_PASSWORD, hashPassword(newPassword));

            int result = db.update(TABLE_USERS, values,
                    COL_USER_ID + "=?",
                    new String[]{String.valueOf(userId)});
            return result > 0;
        }
        cursor.close();
        return false;
    }

    // Add Medicine
    public long addMedicine(int userId, String name, String dosage, String time,
                            String frequency, String startDate, String endDate, String notes) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_MED_USER_ID, userId);
        values.put(COL_MED_NAME, name);
        values.put(COL_MED_DOSAGE, dosage);
        values.put(COL_MED_TIME, time);
        values.put(COL_MED_FREQUENCY, frequency);
        values.put(COL_MED_START_DATE, startDate);
        values.put(COL_MED_END_DATE, endDate);
        values.put(COL_MED_NOTES, notes);

        return db.insert(TABLE_MEDICINES, null, values);
    }

    // Get All Medicines for User
    public Cursor getAllMedicines(int userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.query(TABLE_MEDICINES,
                null,
                COL_MED_USER_ID + "=?",
                new String[]{String.valueOf(userId)},
                null, null, COL_MED_TIME + " ASC");
    }

    // Get Medicine by ID
    public Cursor getMedicineById(int medicineId) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.query(
                TABLE_MEDICINES,
                null,
                "medicine_id = ?",
                new String[]{String.valueOf(medicineId)},
                null,
                null,
                null
        );
    }
    public Cursor getAllMedicinesForAllUsers() {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.query(
                TABLE_MEDICINES,
                null,
                null,
                null,
                null,
                null,
                "medicine_id ASC"
        );
    }
    // Update Medicine
    public boolean updateMedicine(int medicineId, String name, String dosage, String time,
                                  String frequency, String startDate, String endDate, String notes) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_MED_NAME, name);
        values.put(COL_MED_DOSAGE, dosage);
        values.put(COL_MED_TIME, time);
        values.put(COL_MED_FREQUENCY, frequency);
        values.put(COL_MED_START_DATE, startDate);
        values.put(COL_MED_END_DATE, endDate);
        values.put(COL_MED_NOTES, notes);

        int result = db.update(TABLE_MEDICINES, values,
                COL_MED_ID + "=?",
                new String[]{String.valueOf(medicineId)});
        return result > 0;
    }

    // Delete Medicine
    public boolean deleteMedicine(int medicineId) {
        SQLiteDatabase db = this.getWritableDatabase();
        int result = db.delete(TABLE_MEDICINES,
                COL_MED_ID + "=?",
                new String[]{String.valueOf(medicineId)});
        return result > 0;
    }

    // Search Medicines
    public Cursor searchMedicines(int userId, String searchQuery) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.query(TABLE_MEDICINES,
                null,
                COL_MED_USER_ID + "=? AND " + COL_MED_NAME + " LIKE ?",
                new String[]{String.valueOf(userId), "%" + searchQuery + "%"},
                null, null, COL_MED_TIME + " ASC");
    }

    // Add Medicine History (backward compatible)
    public boolean addMedicineHistory(int medicineId, String date, String time, String status) {
        return addMedicineHistoryForTime(medicineId, date, time, status, 0);
    }

    // Add Medicine History for specific time index
    public boolean addMedicineHistoryForTime(int medicineId, String date, String time, String status, int timeIndex) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_HIST_MED_ID, medicineId);
        values.put(COL_HIST_DATE, date);
        values.put(COL_HIST_TIME, time);
        values.put(COL_HIST_STATUS, status);
        values.put(COL_HIST_TIME_INDEX, timeIndex);

        long result = db.insert(TABLE_HISTORY, null, values);
        return result != -1;
    }

    // Get Medicine History (backward compatible - returns all time indexes)
    public Cursor getMedicineHistory(int medicineId) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.query(TABLE_HISTORY,
                null,
                COL_HIST_MED_ID + "=?",
                new String[]{String.valueOf(medicineId)},
                null, null, COL_HIST_DATE + " DESC");
    }

    // Get Medicine History for specific time index
    public Cursor getMedicineHistoryForTime(int medicineId, int timeIndex) {
        SQLiteDatabase db = this.getReadableDatabase();
        return db.query(TABLE_HISTORY,
                null,
                COL_HIST_MED_ID + "=? AND " + COL_HIST_TIME_INDEX + "=?",
                new String[]{String.valueOf(medicineId), String.valueOf(timeIndex)},
                null, null, COL_HIST_DATE + " DESC");
    }
    // Add these methods to your existing DatabaseHelper.java class

    // Get User ID by Phone Number
    public int getUserIdByPhone(String phone) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.query(TABLE_USERS,
                new String[]{COL_USER_ID},
                COL_PHONE + "=?",
                new String[]{phone},
                null, null, null);

        int userId = -1;
        if (cursor.moveToFirst()) {
            userId = cursor.getInt(0);
        }
        cursor.close();
        return userId;
    }

    // Reset Password (Direct reset for forgot password)
    public boolean resetPassword(int userId, String newPassword) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_PASSWORD, hashPassword(newPassword));

        int result = db.update(TABLE_USERS, values,
                COL_USER_ID + "=?",
                new String[]{String.valueOf(userId)});
        return result > 0;
    }



}