package com.example.emsismartpresence;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class StudentsAdapter extends RecyclerView.Adapter<StudentsAdapter.StudentViewHolder> {

    private final List<Student> studentsList;
    private final OnAttendanceChangeListener listener;

    public interface OnAttendanceChangeListener {
        void onAttendanceChanged();
    }

    public StudentsAdapter(List<Student> studentsList, OnAttendanceChangeListener listener) {
        this.studentsList = studentsList;
        this.listener = listener;
    }

    @NonNull
    @Override
    public StudentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_student, parent, false);
        return new StudentViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull StudentViewHolder holder, int position) {
        Student student = studentsList.get(position);
        holder.bind(student);
    }

    @Override
    public int getItemCount() {
        return studentsList.size();
    }

    class StudentViewHolder extends RecyclerView.ViewHolder {
        private final TextView textStudentName;
        private final TextView textStudentNumber;
        private final TextView textStudentEmail;
        private final CheckBox checkBoxPresent;

        public StudentViewHolder(@NonNull View itemView) {
            super(itemView);
            textStudentName = itemView.findViewById(R.id.text_student_name);
            textStudentNumber = itemView.findViewById(R.id.text_student_number);
            textStudentEmail = itemView.findViewById(R.id.text_student_email);
            checkBoxPresent = itemView.findViewById(R.id.checkbox_present);
        }

        public void bind(Student student) {
            textStudentName.setText(student.getName());
            textStudentNumber.setText("N°: " + student.getStudentNumber());
            textStudentEmail.setText(student.getEmail());

            // Set checkbox state without triggering listener
            checkBoxPresent.setOnCheckedChangeListener(null);
            checkBoxPresent.setChecked(student.isPresent());

            // Set the listener after setting the state
            checkBoxPresent.setOnCheckedChangeListener((buttonView, isChecked) -> {
                student.setPresent(isChecked);
                if (listener != null) {
                    listener.onAttendanceChanged();
                }
            });

            // Also allow clicking on the entire item to toggle attendance
            itemView.setOnClickListener(v -> {
                boolean newState = !student.isPresent();
                student.setPresent(newState);
                checkBoxPresent.setChecked(newState);
                if (listener != null) {
                    listener.onAttendanceChanged();
                }
            });
        }
    }
}