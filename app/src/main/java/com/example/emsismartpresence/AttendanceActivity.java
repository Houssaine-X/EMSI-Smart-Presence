package com.example.emsismartpresence;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.util.Log;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import android.widget.TextView;
import android.view.Menu;
import android.view.MenuItem;
import android.content.Intent;

public class AttendanceActivity extends AppCompatActivity {

    private AutoCompleteTextView spinnerGroups, spinnerSites;
    private RecyclerView recyclerStudents;
    private TextInputEditText editRemarks;
    private TextView textPresentCount;

    private FirebaseFirestore db;
    private StudentsAdapter studentsAdapter;
    private List<Student> studentsList;
    private List<String> sitesList, groupsList;

    private String selectedSite = "";
    private String selectedGroup = "";
    private Calendar selectedDateTime;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_attendance);               // ✅ First inflate the layout

        MaterialToolbar toolbar = findViewById(R.id.toolbar); // ✅ Now we can find views
        setSupportActionBar(toolbar);                         // ✅ Set valid toolbar as ActionBar

        initializeViews();
        initializeFirebase();
        setupAdapters();
        loadSites();

        selectedDateTime = Calendar.getInstance();
    }

    private void initializeViews() {
        spinnerSites = findViewById(R.id.spinner_sites);
        spinnerGroups = findViewById(R.id.spinner_groups);
        recyclerStudents = findViewById(R.id.recycler_students);
        editRemarks = findViewById(R.id.edit_remarks);
        MaterialButton btnSave = findViewById(R.id.btn_save);
        MaterialButton btnMarkAllPresent = findViewById(R.id.btn_mark_all_present);
        MaterialButton btnMarkAllAbsent = findViewById(R.id.btn_mark_all_absent);
        textPresentCount = findViewById(R.id.text_present_count);

        // Add date/time picker to save button (long press)
        btnSave.setOnLongClickListener(v -> {
            showDateTimePicker();
            return true;
        });

        btnSave.setOnClickListener(v -> saveAttendance());
        btnMarkAllPresent.setOnClickListener(v -> markAllStudents(true));
        btnMarkAllAbsent.setOnClickListener(v -> markAllStudents(false));
    }

    private void initializeFirebase() {
        db = FirebaseFirestore.getInstance();
        studentsList = new ArrayList<>();
        sitesList = new ArrayList<>();
        groupsList = new ArrayList<>();
    }

    private void setupAdapters() {
        // Setup students adapter
        studentsAdapter = new StudentsAdapter(studentsList, new StudentsAdapter.OnAttendanceChangeListener() {
            @Override
            public void onAttendanceChanged() {
                updatePresentCount();
            }
        });
        recyclerStudents.setLayoutManager(new LinearLayoutManager(this));
        recyclerStudents.setAdapter(studentsAdapter);

        // Setup site selection - FIXED to prevent hint overlap
        spinnerSites.setOnItemClickListener((parent, view, position, id) -> {
            selectedSite = sitesList.get(position);
            spinnerSites.setText(selectedSite, false); // This line prevents hint overlap
            loadGroupsForSite(selectedSite);
        });

        // Setup group selection - FIXED to prevent hint overlap
        spinnerGroups.setOnItemClickListener((parent, view, position, id) -> {
            selectedGroup = groupsList.get(position);
            spinnerGroups.setText(selectedGroup, false); // This line prevents hint overlap
            loadStudentsForGroup(selectedSite, selectedGroup);
        });
    }

    private void loadSites() {
        db.collection("sites")
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        sitesList.clear();
                        for (QueryDocumentSnapshot document : task.getResult()) {
                            sitesList.add(document.getId());
                        }

                        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                                AttendanceActivity.this,
                                android.R.layout.simple_dropdown_item_1line,
                                sitesList
                        );
                        spinnerSites.setAdapter(adapter);
                    } else {
                        Toast.makeText(AttendanceActivity.this, "Erreur lors du chargement des sites", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();

        if (id == R.id.action_setup) {
            Log.d("MENU_DEBUG", "Setup menu item clicked");
            Intent intent = new Intent(AttendanceActivity.this, SetupActivity.class);
            startActivity(intent);
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    private void loadGroupsForSite(String siteName) {
        db.collection("sites").document(siteName).collection("groups")
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        groupsList.clear();
                        for (QueryDocumentSnapshot document : task.getResult()) {
                            groupsList.add(document.getId());
                        }

                        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                                AttendanceActivity.this,
                                android.R.layout.simple_dropdown_item_1line,
                                groupsList
                        );
                        spinnerGroups.setAdapter(adapter);

                        // Clear previous students
                        studentsList.clear();
                        studentsAdapter.notifyDataSetChanged();
                        updatePresentCount();
                    } else {
                        Toast.makeText(AttendanceActivity.this, "Erreur lors du chargement des groupes", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void loadStudentsForGroup(String siteName, String groupName) {
        db.collection("sites").document(siteName)
                .collection("groups").document(groupName)
                .collection("students")
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        studentsList.clear();
                        for (QueryDocumentSnapshot document : task.getResult()) {
                            Student student = new Student();
                            student.setId(document.getId());
                            student.setName(document.getString("name"));
                            student.setEmail(document.getString("email"));
                            student.setStudentNumber(document.getString("studentNumber"));
                            student.setPresent(false); // Default to absent
                            studentsList.add(student);
                        }

                        studentsAdapter.notifyDataSetChanged();
                        updatePresentCount();
                    } else {
                        Toast.makeText(AttendanceActivity.this, "Erreur lors du chargement des étudiants", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void markAllStudents(boolean present) {
        for (Student student : studentsList) {
            student.setPresent(present);
        }
        studentsAdapter.notifyDataSetChanged();
        updatePresentCount();
    }

    private void updatePresentCount() {
        int presentCount = 0;
        for (Student student : studentsList) {
            if (student.isPresent()) {
                presentCount++;
            }
        }
        textPresentCount.setText("Présents: " + presentCount + "/" + studentsList.size());
    }

    private void showDateTimePicker() {
        Calendar calendar = Calendar.getInstance();

        DatePickerDialog datePickerDialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    selectedDateTime.set(Calendar.YEAR, year);
                    selectedDateTime.set(Calendar.MONTH, month);
                    selectedDateTime.set(Calendar.DAY_OF_MONTH, dayOfMonth);

                    // Show time picker after date is selected
                    TimePickerDialog timePickerDialog = new TimePickerDialog(
                            this,
                            (view1, hourOfDay, minute) -> {
                                selectedDateTime.set(Calendar.HOUR_OF_DAY, hourOfDay);
                                selectedDateTime.set(Calendar.MINUTE, minute);

                                SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
                                Toast.makeText(this, "Date/Heure sélectionnée: " + sdf.format(selectedDateTime.getTime()), Toast.LENGTH_SHORT).show();
                            },
                            calendar.get(Calendar.HOUR_OF_DAY),
                            calendar.get(Calendar.MINUTE),
                            true
                    );
                    timePickerDialog.show();
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );
        datePickerDialog.show();
    }

    private void saveAttendance() {
        if (selectedSite.isEmpty() || selectedGroup.isEmpty()) {
            Toast.makeText(this, "Veuillez sélectionner un site et un groupe", Toast.LENGTH_SHORT).show();
            return;
        }

        if (studentsList.isEmpty()) {
            Toast.makeText(this, "Aucun étudiant trouvé", Toast.LENGTH_SHORT).show();
            return;
        }

        // Create attendance record
        Map<String, Object> attendanceRecord = new HashMap<>();
        attendanceRecord.put("site", selectedSite);
        attendanceRecord.put("group", selectedGroup);
        attendanceRecord.put("date", selectedDateTime.getTime());
        attendanceRecord.put("remarks", Objects.requireNonNull(editRemarks.getText()).toString().trim());
        attendanceRecord.put("createdAt", new Date());

        // Create students attendance list
        List<Map<String, Object>> studentsAttendance = new ArrayList<>();
        for (Student student : studentsList) {
            Map<String, Object> studentRecord = new HashMap<>();
            studentRecord.put("studentId", student.getId());
            studentRecord.put("studentName", student.getName());
            studentRecord.put("studentNumber", student.getStudentNumber());
            studentRecord.put("present", student.isPresent());
            studentsAttendance.add(studentRecord);
        }
        attendanceRecord.put("students", studentsAttendance);

        // Generate document ID based on site, group, and date
        SimpleDateFormat sdf = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault());
        String documentId = selectedSite + "_" + selectedGroup + "_" + sdf.format(selectedDateTime.getTime());

        // Save to Firestore
        db.collection("attendance").document(documentId)
                .set(attendanceRecord)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(AttendanceActivity.this, "Présences enregistrées avec succès!", Toast.LENGTH_SHORT).show();
                    // Clear form
                    editRemarks.setText("");
                    // Reset all students to absent
                    markAllStudents(false);
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(AttendanceActivity.this, "Erreur lors de l'enregistrement: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }
}