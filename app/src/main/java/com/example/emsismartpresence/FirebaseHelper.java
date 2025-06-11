package com.example.emsismartpresence;

import android.content.Context;
import android.net.Uri;
import android.util.Log;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class FirebaseHelper {

    private static final String TAG = "FirebaseHelper";
    private final FirebaseFirestore db;

    public FirebaseHelper() {
        db = FirebaseFirestore.getInstance();
        FirebaseStorage storage = FirebaseStorage.getInstance();
    }

    /**
     * Upload and process Excel file containing student data
     * Expected Excel format:
     * Column A: Student Number
     * Column B: Student Name
     * Column C: Student Email
     */
    public void importStudentsFromExcel(Context context, Uri excelUri, String siteName, String groupName,
                                        OnImportCompleteListener listener) {

        try {
            InputStream inputStream = context.getContentResolver().openInputStream(excelUri);
            Workbook workbook = new XSSFWorkbook(Objects.requireNonNull(inputStream));
            Sheet sheet = workbook.getSheetAt(0); // Get first sheet

            int importedCount = 0;

            // Skip header row (start from row 1)
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row != null) {
                    String studentNumber = getCellValueAsString(row.getCell(0));
                    String studentName = getCellValueAsString(row.getCell(1));
                    String studentEmail = getCellValueAsString(row.getCell(2));

                    if (!studentNumber.isEmpty() && !studentName.isEmpty()) {
                        // Create student document
                        Map<String, Object> student = new HashMap<>();
                        student.put("studentNumber", studentNumber);
                        student.put("name", studentName);
                        student.put("email", studentEmail);
                        student.put("createdAt", System.currentTimeMillis());

                        // Add to Firestore
                        db.collection("sites").document(siteName)
                                .collection("groups").document(groupName)
                                .collection("students").document(studentNumber)
                                .set(student)
                                .addOnSuccessListener(aVoid -> {
                                    Log.d(TAG, "Student imported: " + studentName);
                                })
                                .addOnFailureListener(e -> {
                                    Log.e(TAG, "Error importing student: " + studentName, e);
                                });

                        importedCount++;
                    }
                }
            }

            workbook.close();
            inputStream.close();

            if (listener != null) {
                listener.onImportComplete(importedCount, null);
            }

        } catch (Exception e) {
            Log.e(TAG, "Error processing Excel file", e);
            if (listener != null) {
                listener.onImportComplete(0, e.getMessage());
            }
        }
    }

    /**
     * Create site and group structure in Firestore
     */
    public void createSiteAndGroup(String siteName, String groupName, OnCreateCompleteListener listener) {
        // Create site document
        Map<String, Object> siteData = new HashMap<>();
        siteData.put("name", siteName);
        siteData.put("createdAt", System.currentTimeMillis());

        db.collection("sites").document(siteName)
                .set(siteData)
                .addOnSuccessListener(aVoid -> {
                    // Create group document
                    Map<String, Object> groupData = new HashMap<>();
                    groupData.put("name", groupName);
                    groupData.put("createdAt", System.currentTimeMillis());

                    db.collection("sites").document(siteName)
                            .collection("groups").document(groupName)
                            .set(groupData)
                            .addOnSuccessListener(aVoid2 -> {
                                if (listener != null) {
                                    listener.onCreateComplete(true, null);
                                }
                            })
                            .addOnFailureListener(e -> {
                                if (listener != null) {
                                    listener.onCreateComplete(false, e.getMessage());
                                }
                            });
                })
                .addOnFailureListener(e -> {
                    if (listener != null) {
                        listener.onCreateComplete(false, e.getMessage());
                    }
                });
    }

    /**
     * Add sample data for testing
     */
    public void addSampleData() {
        // Create sample site and group
        createSiteAndGroup("Campus Principale", "Groupe A", new OnCreateCompleteListener() {
            @Override
            public void onCreateComplete(boolean success, String error) {
                if (success) {
                    // Add sample students
                    addSampleStudents("Campus Principale", "Groupe A");
                }
            }
        });

        createSiteAndGroup("Campus Annexe", "Groupe B", new OnCreateCompleteListener() {
            @Override
            public void onCreateComplete(boolean success, String error) {
                if (success) {
                    // Add sample students
                    addSampleStudents("Campus Annexe", "Groupe B");
                }
            }
        });
    }

    private void addSampleStudents(String siteName, String groupName) {
        String[] studentData = {
                "12345|Ahmed Ben Ali|ahmed.benali@email.com",
                "12346|Fatima Zahra|fatima.zahra@email.com",
                "12347|Mohamed Amine|mohamed.amine@email.com",
                "12348|Khadija El Alami|khadija.elalami@email.com",
                "12349|Youssef Bennani|youssef.bennani@email.com"
        };

        for (String data : studentData) {
            String[] parts = data.split("\\|");
            Map<String, Object> student = new HashMap<>();
            student.put("studentNumber", parts[0]);
            student.put("name", parts[1]);
            student.put("email", parts[2]);
            student.put("createdAt", System.currentTimeMillis());

            db.collection("sites").document(siteName)
                    .collection("groups").document(groupName)
                    .collection("students").document(parts[0])
                    .set(student);
        }
    }

    private String getCellValueAsString(Cell cell) {
        if (cell == null) return "";

        switch (cell.getCellType()) {
            case STRING:
                return cell.getStringCellValue().trim();
            case NUMERIC:
                return String.valueOf((long) cell.getNumericCellValue());
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            case FORMULA:
                return cell.getCellFormula();
            default:
                return "";
        }
    }

    // Interfaces for callbacks
    public interface OnCreateCompleteListener {
        void onCreateComplete(boolean success, String error);
    }

    public interface OnImportCompleteListener {
        void onImportComplete(int importedCount, String error);
    }
}