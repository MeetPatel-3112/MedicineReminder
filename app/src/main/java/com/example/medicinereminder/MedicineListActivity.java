package com.example.medicinereminder;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;

public class MedicineListActivity extends AppCompatActivity {

    private RecyclerView rvMedicines;
    private EditText etSearch;
    private DatabaseHelper dbHelper;
    private MedicineAdapter adapter;
    private List<Medicine> medicineList;
    private int userId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_medicine_list);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("All Medicines");
        }

        dbHelper = new DatabaseHelper(this);
        SharedPreferences prefs = getSharedPreferences("MedicineReminderPrefs", MODE_PRIVATE);
        userId = prefs.getInt("userId", -1);

        etSearch = findViewById(R.id.etSearch);
        rvMedicines = findViewById(R.id.rvAllMedicines);

        medicineList = new ArrayList<>();
        adapter = new MedicineAdapter(this, medicineList, this::showMedicineOptions);
        rvMedicines.setLayoutManager(new LinearLayoutManager(this));
        rvMedicines.setAdapter(adapter);

        loadMedicines();
        setupSearch();
    }

    private void loadMedicines() {
        medicineList.clear();
        Cursor cursor = dbHelper.getAllMedicines(userId);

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
            medicineList.add(medicine);
        }
        cursor.close();
        adapter.notifyDataSetChanged();
    }

    private void setupSearch() {
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchMedicines(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void searchMedicines(String query) {
        if (query.isEmpty()) {
            loadMedicines();
            return;
        }

        medicineList.clear();
        Cursor cursor = dbHelper.searchMedicines(userId, query);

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
            medicineList.add(medicine);
        }
        cursor.close();
        adapter.notifyDataSetChanged();
    }

    private void showMedicineOptions(Medicine medicine) {
        String[] options = {"View Details", "Edit", "Delete"};

        new AlertDialog.Builder(this)
                .setTitle(medicine.getName())
                .setItems(options, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            showMedicineDetails(medicine);
                            break;
                        case 1:
                            editMedicine(medicine);
                            break;
                        case 2:
                            deleteMedicine(medicine.getId(), medicine.getName());
                            break;
                    }
                })
                .show();
    }

    private void showMedicineDetails(Medicine medicine) {
        String details = "Dosage: " + medicine.getDosage() + "\n" +
                "Time: " + medicine.getTime() + "\n" +
                "Frequency: " + medicine.getFrequency() + "\n" +
                "Start Date: " + medicine.getStartDate() + "\n" +
                "End Date: " + (medicine.getEndDate() != null ? medicine.getEndDate() : "Ongoing") + "\n" +
                "Notes: " + (medicine.getNotes() != null ? medicine.getNotes() : "None");

        new AlertDialog.Builder(this)
                .setTitle(medicine.getName())
                .setMessage(details)
                .setPositiveButton("OK", null)
                .show();
    }

    private void editMedicine(Medicine medicine) {
        Intent intent = new Intent(this, AddMedicineActivity.class);
        intent.putExtra("medicineId", medicine.getId());
        startActivity(intent);
    }

    private void deleteMedicine(int medicineId, String medicineName) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Medicine")
                .setMessage("Are you sure you want to delete " + medicineName + "?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    // Cancel all alarms for this medicine
                    AlarmScheduler.cancelMedicineAlarm(this, medicineId);

                    // Delete from database
                    boolean success = dbHelper.deleteMedicine(medicineId);

                    if (success) {
                        Toast.makeText(this, "Medicine deleted", Toast.LENGTH_SHORT).show();
                        // Refresh your list here
                        loadMedicines(); // or whatever method refreshes your list
                    } else {
                        Toast.makeText(this, "Failed to delete medicine", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
    @Override
    protected void onResume() {
        super.onResume();
        loadMedicines();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}