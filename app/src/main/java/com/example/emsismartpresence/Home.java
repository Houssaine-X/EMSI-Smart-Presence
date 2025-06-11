package com.example.emsismartpresence;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class Home extends AppCompatActivity {
    private FirebaseFirestore db;
    private FirebaseUser currentUser;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        // Firebase
        FirebaseAuth mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        currentUser = mAuth.getCurrentUser();

        // Load name into the subtitle TextView
        TextView dashboardAdminName = findViewById(R.id.dashboard_adminName);
        loadUserName(dashboardAdminName);

        // Set current date
        TextView currentDate = findViewById(R.id.currentDate);
        SimpleDateFormat dateFormat = new SimpleDateFormat("EEEE, MMMM dd", Locale.getDefault());
        currentDate.setText(dateFormat.format(new Date()));

        // Prepare the dashboard items
        List<DashboardItem> items = Arrays.asList(
                new DashboardItem(R.drawable.centres, "Centres"),
                new DashboardItem(R.drawable.documents, "Documents"),
                new DashboardItem(R.drawable.emploi, "Emploie du Temps"),
                new DashboardItem(R.drawable.rattrapage, "Rattrapage"),
                new DashboardItem(R.drawable.absence, "Absence"),
                new DashboardItem(R.drawable.assistant, "Assistant")
        );

        // Set up RecyclerView
        RecyclerView grid = findViewById(R.id.dashboardGrid);
        GridLayoutManager glm = new GridLayoutManager(this, 2);
        grid.setLayoutManager(glm);

        DashboardAdapter adapter = new DashboardAdapter(items);
        Log.d("Home", "Dashboard items count: " + items.size());

        grid.setAdapter(adapter);

        // Handle clicks
        adapter.setOnItemClickListener(position -> {
            Intent i;
            switch (position) {
                case 0:
                    i = new Intent(this, Maps.class);
                    break;
                case 1:
                    i = new Intent(this, DocumentActivity.class);
                    break;
                case 5: // Fixed index for assistant
                    i = new Intent(this, Assistant.class);
                    break;
                case 2:
                    i = new Intent(this, WeeklyScheduleActivity.class);
                    break;
                case 3:
                    i = new Intent(this, Rattrapage.class);
                    break;
                case 4:
                    i = new Intent(this, AttendanceActivity.class);
                    break;
                default:
                    return;
            }
            startActivity(i);
        });
    }

    private void loadUserName(TextView tv) {
        if (currentUser == null) {
            tv.setText("Mr/Mme Invité");
            return;
        }
        db.collection("users")
                .document(currentUser.getUid())
                .get()
                .addOnSuccessListener(doc -> {
                    String name = doc.getString("name");
                    if (name != null) tv.setText(name);
                })
                .addOnFailureListener(e -> Log.e("Home", "Error loading name", e));
    }

}