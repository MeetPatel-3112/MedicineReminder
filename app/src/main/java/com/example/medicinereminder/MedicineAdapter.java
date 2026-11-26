package com.example.medicinereminder;

import android.content.Context;
import android.database.Cursor;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MedicineAdapter extends RecyclerView.Adapter<MedicineAdapter.MedicineViewHolder> {

    private Context context;
    private List<Medicine> medicineList;
    private OnMedicineClickListener listener;
    private DatabaseHelper dbHelper;

    public interface OnMedicineClickListener {
        void onMedicineClick(Medicine medicine);
    }

    public MedicineAdapter(Context context, List<Medicine> medicineList, OnMedicineClickListener listener) {
        this.context = context;
        this.medicineList = medicineList;
        this.listener = listener;
        this.dbHelper = new DatabaseHelper(context);
    }

    @NonNull
    @Override
    public MedicineViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_medicine, parent, false);
        return new MedicineViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MedicineViewHolder holder, int position) {
        Medicine medicine = medicineList.get(position);

        holder.tvMedicineName.setText(medicine.getName());
        holder.tvDosage.setText(medicine.getDosage());
        holder.tvTime.setText(medicine.getTime());
        holder.tvFrequency.setText(medicine.getFrequency());

        // Get today's status for this medicine
        String status = getTodayStatus(medicine.getId());

        // Set text color based on status
        if ("Taken".equals(status)) {
            // Green color for taken medicines
            holder.tvMedicineName.setTextColor(ContextCompat.getColor(context, R.color.success_color));
        } else if ("Missed".equals(status)) {
            // Red color for missed medicines
            holder.tvMedicineName.setTextColor(ContextCompat.getColor(context, R.color.error_color));
        } else {
            // Default color for pending medicines
            holder.tvMedicineName.setTextColor(ContextCompat.getColor(context, R.color.text_primary));
        }

        holder.cardView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onMedicineClick(medicine);
            }
        });
    }

    // Get today's status for a medicine
    private String getTodayStatus(int medicineId) {
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        String today = dateFormat.format(new Date());

        Cursor historyCursor = dbHelper.getMedicineHistory(medicineId);

        String status = null;
        while (historyCursor.moveToNext()) {
            String date = historyCursor.getString(historyCursor.getColumnIndexOrThrow("date"));
            String historyStatus = historyCursor.getString(historyCursor.getColumnIndexOrThrow("status"));

            if (date.equals(today)) {
                // Prioritize "Taken" status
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

    @Override
    public int getItemCount() {
        return medicineList.size();
    }

    public void updateList(List<Medicine> newList) {
        medicineList.clear();
        medicineList.addAll(newList);
        notifyDataSetChanged();
    }

    static class MedicineViewHolder extends RecyclerView.ViewHolder {
        CardView cardView;
        TextView tvMedicineName, tvDosage, tvTime, tvFrequency;

        public MedicineViewHolder(@NonNull View itemView) {
            super(itemView);
            cardView = itemView.findViewById(R.id.cvMedicine);
            tvMedicineName = itemView.findViewById(R.id.tvMedicineName);
            tvDosage = itemView.findViewById(R.id.tvDosage);
            tvTime = itemView.findViewById(R.id.tvTime);
            tvFrequency = itemView.findViewById(R.id.tvFrequency);
        }
    }
}