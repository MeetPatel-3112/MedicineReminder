package com.example.medicinereminder;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.textfield.TextInputLayout;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class AddMedicineActivity extends AppCompatActivity {

    private static final String TAG = "AddMedicineActivity";

    private EditText etMedicineName, etDosage, etStartDate, etEndDate, etNotes;
    private Spinner spFrequency;
    private Button btnSave, btnCancel;
    private LinearLayout timeInputContainer;
    private DatabaseHelper dbHelper;
    private int userId;
    private int medicineId = -1;
    private boolean isEditMode = false;
    private Calendar startDateCalendar, endDateCalendar;

    private List<EditText> timeInputFields = new ArrayList<>();
    private List<Calendar> timeCalendars = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_medicine);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        dbHelper = new DatabaseHelper(this);

        SharedPreferences prefs = getSharedPreferences("MedicineReminderPrefs", MODE_PRIVATE);
        userId = prefs.getInt("userId", -1);

        startDateCalendar = Calendar.getInstance();
        endDateCalendar = Calendar.getInstance();

        initializeViews();
        setupSpinner();
        checkEditMode();
        setupClickListeners();
    }

    private void initializeViews() {
        etMedicineName = findViewById(R.id.etMedicineName);
        etDosage = findViewById(R.id.etDosage);
        spFrequency = findViewById(R.id.spFrequency);
        timeInputContainer = findViewById(R.id.timeInputContainer);
        etStartDate = findViewById(R.id.etStartDate);
        etEndDate = findViewById(R.id.etEndDate);
        etNotes = findViewById(R.id.etNotes);
        btnSave = findViewById(R.id.btnSave);
        btnCancel = findViewById(R.id.btnCancel);
    }

    private void setupSpinner() {
        String[] frequencies = {"Once Daily", "Twice Daily", "Thrice Daily", "Every 6 Hours",
                "Every 8 Hours", "Every 12 Hours", "Weekly", "As Needed"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, frequencies);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spFrequency.setAdapter(adapter);

        // Add listener to frequency spinner
        spFrequency.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String frequency = parent.getItemAtPosition(position).toString();
                updateTimeInputs(frequency);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void updateTimeInputs(String frequency) {
        // Clear existing time inputs
        timeInputContainer.removeAllViews();
        timeInputFields.clear();
        timeCalendars.clear();

        int numberOfTimes = getNumberOfTimesForFrequency(frequency);

        // Create time input fields based on frequency
        for (int i = 0; i < numberOfTimes; i++) {
            addTimeInputField(i + 1, numberOfTimes);
        }
    }

    private int getNumberOfTimesForFrequency(String frequency) {
        switch (frequency) {
            case "Once Daily":
            case "Weekly":
            case "As Needed":
                return 1;
            case "Twice Daily":
            case "Every 12 Hours":
                return 2;
            case "Thrice Daily":
            case "Every 8 Hours":
                return 3;
            case "Every 6 Hours":
                return 4;
            default:
                return 1;
        }
    }

    private void addTimeInputField(int number, int total) {
        // Create TextInputLayout
        TextInputLayout textInputLayout = new TextInputLayout(this);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        layoutParams.topMargin = 24;
        textInputLayout.setLayoutParams(layoutParams);
        textInputLayout.setBoxStrokeColor(getResources().getColor(R.color.primary_color));
        textInputLayout.setHintTextColor(getResources().getColorStateList(R.color.primary_color));
        textInputLayout.setEndIconMode(TextInputLayout.END_ICON_CUSTOM);
        textInputLayout.setEndIconDrawable(R.drawable.ic_time);

        String hint = total == 1 ? "Time" : "Time " + number;
        textInputLayout.setHint(hint);

        // Create EditText
        EditText etTime = new EditText(this);
        etTime.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        etTime.setFocusable(false);
        etTime.setClickable(true);
        etTime.setMaxLines(1);
        etTime.setPadding(16, 16, 16, 16);

        // Add calendar for this time field
        Calendar timeCalendar = Calendar.getInstance();
        timeCalendars.add(timeCalendar);

        final int index = timeInputFields.size();
        etTime.setOnClickListener(v -> showTimePicker(index));

        textInputLayout.addView(etTime);
        timeInputContainer.addView(textInputLayout);
        timeInputFields.add(etTime);
    }

    private void checkEditMode() {
        medicineId = getIntent().getIntExtra("medicineId", -1);
        if (medicineId != -1) {
            isEditMode = true;
            setTitle("Edit Medicine");
            loadMedicineData();
        } else {
            setTitle("Add Medicine");
            // Initialize with default frequency (Once Daily)
            updateTimeInputs("Once Daily");
        }
    }

    private void loadMedicineData() {
        Cursor cursor = dbHelper.getMedicineById(medicineId);
        if (cursor.moveToFirst()) {
            etMedicineName.setText(cursor.getString(cursor.getColumnIndexOrThrow("medicine_name")));
            etDosage.setText(cursor.getString(cursor.getColumnIndexOrThrow("dosage")));

            String frequency = cursor.getString(cursor.getColumnIndexOrThrow("frequency"));
            ArrayAdapter adapter = (ArrayAdapter) spFrequency.getAdapter();
            int position = adapter.getPosition(frequency);
            spFrequency.setSelection(position);

            // This will trigger updateTimeInputs through the listener
            // Then we need to populate the time fields
            String timesString = cursor.getString(cursor.getColumnIndexOrThrow("time"));

            // Parse times and populate fields after a short delay to ensure fields are created
            timeInputContainer.post(() -> {
                String[] times = timesString.split(",");
                for (int i = 0; i < times.length && i < timeInputFields.size(); i++) {
                    timeInputFields.get(i).setText(times[i].trim());
                }
            });

            etStartDate.setText(cursor.getString(cursor.getColumnIndexOrThrow("start_date")));
            etEndDate.setText(cursor.getString(cursor.getColumnIndexOrThrow("end_date")));
            etNotes.setText(cursor.getString(cursor.getColumnIndexOrThrow("notes")));
        }
        cursor.close();
    }

    private void setupClickListeners() {
        etStartDate.setOnClickListener(v -> showDatePicker(true));
        etEndDate.setOnClickListener(v -> showDatePicker(false));

        btnSave.setOnClickListener(v -> saveMedicine());
        btnCancel.setOnClickListener(v -> finish());
    }

    private void showTimePicker(int index) {
        Calendar timeCalendar = timeCalendars.get(index);
        int hour = timeCalendar.get(Calendar.HOUR_OF_DAY);
        int minute = timeCalendar.get(Calendar.MINUTE);

        TimePickerDialog timePickerDialog = new TimePickerDialog(this,
                (view, selectedHour, selectedMinute) -> {
                    timeCalendar.set(Calendar.HOUR_OF_DAY, selectedHour);
                    timeCalendar.set(Calendar.MINUTE, selectedMinute);

                    SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
                    timeInputFields.get(index).setText(timeFormat.format(timeCalendar.getTime()));
                }, hour, minute, true);

        timePickerDialog.show();
    }

    private void showDatePicker(boolean isStartDate) {
        Calendar calendar = isStartDate ? startDateCalendar : endDateCalendar;

        DatePickerDialog datePickerDialog = new DatePickerDialog(this,
                (view, year, month, dayOfMonth) -> {
                    calendar.set(Calendar.YEAR, year);
                    calendar.set(Calendar.MONTH, month);
                    calendar.set(Calendar.DAY_OF_MONTH, dayOfMonth);

                    SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
                    String dateString = dateFormat.format(calendar.getTime());

                    if (isStartDate) {
                        etStartDate.setText(dateString);
                    } else {
                        etEndDate.setText(dateString);
                    }
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH));

        if (isStartDate) {
            datePickerDialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
        }

        datePickerDialog.show();
    }

    private void saveMedicine() {
        String name = etMedicineName.getText().toString().trim();
        String dosage = etDosage.getText().toString().trim();
        String frequency = spFrequency.getSelectedItem().toString();
        String startDate = etStartDate.getText().toString().trim();
        String endDate = etEndDate.getText().toString().trim();
        String notes = etNotes.getText().toString().trim();

        // Validation
        if (TextUtils.isEmpty(name)) {
            etMedicineName.setError("Medicine name is required");
            etMedicineName.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(dosage)) {
            etDosage.setError("Dosage is required");
            etDosage.requestFocus();
            return;
        }

        // Validate all time inputs
        List<String> times = new ArrayList<>();
        for (int i = 0; i < timeInputFields.size(); i++) {
            String time = timeInputFields.get(i).getText().toString().trim();
            if (TextUtils.isEmpty(time)) {
                timeInputFields.get(i).setError("Time is required");
                timeInputFields.get(i).requestFocus();
                return;
            }
            times.add(time);
        }

        // Combine all times into a single string separated by commas
        String timeString = TextUtils.join(",", times);

        if (TextUtils.isEmpty(startDate)) {
            etStartDate.setError("Start date is required");
            etStartDate.requestFocus();
            return;
        }

        // Check if exact alarm permission is available
        if (!AlarmScheduler.canScheduleExactAlarms(this)) {
            Toast.makeText(this,
                    "Please enable exact alarm permission in settings to receive timely reminders",
                    Toast.LENGTH_LONG).show();
        }

        boolean success;
        if (isEditMode) {
            Log.d(TAG, "Cancelling old alarms for medicine ID: " + medicineId);
            AlarmScheduler.cancelMedicineAlarm(this, medicineId);

            success = dbHelper.updateMedicine(medicineId, name, dosage, timeString, frequency,
                    startDate, endDate, notes);

            if (success) {
                Log.d(TAG, "Medicine updated successfully");
            }
        } else {
            long id = dbHelper.addMedicine(userId, name, dosage, timeString, frequency,
                    startDate, endDate, notes);
            success = id != -1;

            if (success) {
                medicineId = (int) id;
                Log.d(TAG, "Medicine added with ID: " + medicineId);
            }
        }

        if (success) {
            // Schedule alarms for all times
            Log.d(TAG, "Scheduling alarms for: " + name);
            AlarmScheduler.scheduleMedicineAlarms(this, medicineId, name, dosage, times, startDate);

            String message = isEditMode ? "Medicine Updated ✓" : "Medicine Added ✓";
            Toast.makeText(this, message + "\nReminders set for " + times.size() + " time(s)",
                    Toast.LENGTH_SHORT).show();

            finish();
        } else {
            Log.e(TAG, "Failed to save medicine");
            Toast.makeText(this, "Failed to save medicine. Please try again.",
                    Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}