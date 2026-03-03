package com.aji.life.ui;

import android.graphics.Color;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.aji.life.R;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class CalendarAdapter extends RecyclerView.Adapter<CalendarAdapter.ViewHolder> {

    private List<Date> dateList = new ArrayList<>();
    private int selectedPosition = -1;
    private OnDateSelectedListener listener;
    private SimpleDateFormat dayFormat = new SimpleDateFormat("E", Locale.CHINA);
    private SimpleDateFormat numberFormat = new SimpleDateFormat("d", Locale.getDefault());
    private SimpleDateFormat monthFormat = new SimpleDateFormat("M月", Locale.CHINA);
    private SimpleDateFormat fullDateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());

    public interface OnDateSelectedListener {
        void onDateSelected(String date);
    }

    public CalendarAdapter(OnDateSelectedListener listener) {
        this.listener = listener;
        generateDates();
    }

    private void generateDates() {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -60);
        for (int i = 0; i < 121; i++) {
            dateList.add(cal.getTime());
            if (isSameDay(cal.getTime(), new Date())) {
                selectedPosition = i;
            }
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
    }

    private boolean isSameDay(Date d1, Date d2) {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyyMMdd", Locale.getDefault());
        return fmt.format(d1).equals(fmt.format(d2));
    }

    public int getPositionForDate(String dateStr) {
        for (int i = 0; i < dateList.size(); i++) {
            if (fullDateFormat.format(dateList.get(i)).equals(dateStr)) {
                return i;
            }
        }
        return -1;
    }

    public void setSelectedDate(String dateStr) {
        int pos = getPositionForDate(dateStr);
        if (pos != -1) {
            int oldPos = selectedPosition;
            selectedPosition = pos;
            notifyItemChanged(oldPos);
            notifyItemChanged(selectedPosition);
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_calendar_day, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Date date = dateList.get(position);
        holder.tvMonth.setText(monthFormat.format(date));
        holder.tvDayOfWeek.setText(dayFormat.format(date));
        holder.tvDayNumber.setText(numberFormat.format(date));

        boolean isToday = isSameDay(date, new Date());
        
        if (position == selectedPosition) {
            // 选中状态
            holder.layout.setBackgroundResource(R.drawable.bg_calendar_day_selected);
            holder.tvMonth.setTextColor(Color.parseColor("#E0E0E0"));
            holder.tvDayOfWeek.setTextColor(Color.WHITE);
            holder.tvDayNumber.setTextColor(Color.WHITE);
        } else if (isToday) {
            // 今天但未选中：背景淡蓝色，文字蓝色
            holder.layout.setBackgroundResource(R.drawable.bg_calendar_day_normal); // 可以考虑定义一个 bg_today
            holder.tvMonth.setTextColor(Color.parseColor("#BBBBBB"));
            holder.tvDayOfWeek.setTextColor(Color.parseColor("#2196F3"));
            holder.tvDayNumber.setTextColor(Color.parseColor("#2196F3"));
            holder.tvDayNumber.setTypeface(null, Typeface.BOLD);
        } else {
            // 普通状态
            holder.layout.setBackgroundResource(R.drawable.bg_calendar_day_normal);
            holder.tvMonth.setTextColor(Color.parseColor("#BBBBBB"));
            holder.tvDayOfWeek.setTextColor(Color.parseColor("#999999"));
            holder.tvDayNumber.setTextColor(Color.parseColor("#333333"));
            holder.tvDayNumber.setTypeface(null, Typeface.NORMAL);
        }

        holder.itemView.setOnClickListener(v -> {
            int oldPos = selectedPosition;
            selectedPosition = holder.getAdapterPosition();
            notifyItemChanged(oldPos);
            notifyItemChanged(selectedPosition);
            if (listener != null) {
                listener.onDateSelected(fullDateFormat.format(date));
            }
        });
    }

    @Override
    public int getItemCount() {
        return dateList.size();
    }

    public int getSelectedPosition() {
        return selectedPosition;
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvMonth, tvDayOfWeek, tvDayNumber;
        View layout;
        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            layout = itemView.findViewById(R.id.layout_day_item);
            tvMonth = itemView.findViewById(R.id.tv_month);
            tvDayOfWeek = itemView.findViewById(R.id.tv_day_of_week);
            tvDayNumber = itemView.findViewById(R.id.tv_day_number);
        }
    }
}