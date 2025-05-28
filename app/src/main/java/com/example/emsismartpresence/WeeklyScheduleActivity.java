package com.example.emsismartpresence;

import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.Toast;


import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import org.apache.poi.ss.usermodel.*;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.HashSet;
import java.util.stream.Collectors;

import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.google.firebase.storage.UploadTask;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import android.provider.OpenableColumns;
import android.database.Cursor;
import android.app.ProgressDialog;

public class WeeklyScheduleActivity extends AppCompatActivity {
    private static final String TAG = "WeeklyScheduleActivity";
    private FirebaseStorage storage;
    private StorageReference storageRef;
    private FirebaseFirestore db;
    private ProgressDialog progressDialog;
    private String currentFileName = "";
    private Spinner spinnerGroups;
    private LinearLayout scheduleContainer;
    private List<ScheduleGroup> scheduleGroups;
    private ArrayAdapter<String> groupAdapter;
    private Map<String, String> timeSlotMap; // Use LinkedHashMap to preserve column order
    private final String[] days = {"Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche"};

    // Modern way to handle Activity for Result
    private final ActivityResultLauncher<String[]> openDocumentLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    parseExcelFile(uri);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_weekly_schedule);

        // Initialize Firebase
        storage = FirebaseStorage.getInstance();
        storageRef = storage.getReference();
        db = FirebaseFirestore.getInstance();

        initTimeSlots();
        initViews();
        setupListeners();
        scheduleGroups = new ArrayList<>();
        setupGroupSpinner();

        // Load previously uploaded schedules from Firebase
        loadSchedulesFromFirebase();
    }

    private void initTimeSlots() {
        timeSlotMap = new LinkedHashMap<>();
        // Don't pre-populate with fixed slots - let them be discovered from Excel
    }

    private void initViews() {
        Button btnUploadExcel = findViewById(R.id.btn_upload_xml);
        btnUploadExcel.setOnClickListener(v -> openFileChooser());
        spinnerGroups = findViewById(R.id.spinner_groups);
        scheduleContainer = findViewById(R.id.schedule_container);
    }

    private void setupListeners() {
        spinnerGroups.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (position > 0 && scheduleGroups.size() >= position) {
                    displaySchedule(scheduleGroups.get(position - 1));
                } else {
                    scheduleContainer.removeAllViews(); // Clear schedule if "Select a group" is chosen
                }
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });
    }

    private void setupGroupSpinner() {
        List<String> groupNames = new ArrayList<>();
        groupNames.add("Sélectionner un groupe...");

        groupAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, groupNames);
        groupAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerGroups.setAdapter(groupAdapter);
    }

    private void openFileChooser() {
        openDocumentLauncher.launch(new String[]{
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", // .xlsx
                "application/vnd.ms-excel" // .xls
        });
    }

    private void parseExcelFile(Uri uri) {
        // Get the actual file name
        currentFileName = getFileName(uri);

        // Show progress dialog
        showProgressDialog("Processing file...");

        try (InputStream inputStream = getContentResolver().openInputStream(uri)) {
            Workbook workbook = WorkbookFactory.create(Objects.requireNonNull(inputStream));

            // Re-initialize time slots to clear any data from a previously loaded file
            initTimeSlots();

            List<ScheduleGroup> groups = parseScheduleFromWorkbook(workbook, currentFileName);
            workbook.close();

            if (!groups.isEmpty()) {
                scheduleGroups.clear();
                scheduleGroups.addAll(groups);
                updateGroupSpinner();

                // Upload to Firebase
                uploadFileToFirebase(uri, currentFileName, groups);

                if (spinnerGroups.getCount() > 1) {
                    spinnerGroups.setSelection(1);
                }
            } else {
                hideProgressDialog();
                Toast.makeText(this, "No valid schedule data found in Excel", Toast.LENGTH_SHORT).show();
            }

        } catch (Exception e) {
            hideProgressDialog();
            Log.e(TAG, "Error parsing Excel file", e);
            Toast.makeText(this, "Error parsing file. Is it a valid Excel schedule?", Toast.LENGTH_LONG).show();
        }
    }

    private String getFileName(Uri uri) {
        String result = null;
        if (Objects.requireNonNull(uri.getScheme()).equals("content")) {
            try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (nameIndex >= 0) {
                        result = cursor.getString(nameIndex);
                    }
                }
            }
        }
        if (result == null) {
            result = uri.getPath();
            int cut = Objects.requireNonNull(result).lastIndexOf('/');
            if (cut != -1) {
                result = result.substring(cut + 1);
            }
        }

        // Remove file extension for cleaner display
        if (result.contains(".")) {
            result = result.substring(0, result.lastIndexOf('.'));
        }

        return result;
    }

    private List<ScheduleGroup> parseScheduleFromWorkbook(Workbook workbook, String fileName) {
        List<ScheduleGroup> groups = new ArrayList<>();

        if (workbook.getNumberOfSheets() == 1) {
            // If only one sheet, use the file name
            Sheet sheet = workbook.getSheetAt(0);
            ScheduleGroup group = new ScheduleGroup(fileName);
            parseSheetData(sheet, group);
            if (!group.getEntries().isEmpty()) {
                groups.add(group);
            }
        } else {
            // If multiple sheets, use sheet names with file prefix
            for (int sheetIndex = 0; sheetIndex < workbook.getNumberOfSheets(); sheetIndex++) {
                Sheet sheet = workbook.getSheetAt(sheetIndex);
                String groupName = fileName + " - " + sheet.getSheetName();
                ScheduleGroup group = new ScheduleGroup(groupName);
                parseSheetData(sheet, group);
                if (!group.getEntries().isEmpty()) {
                    groups.add(group);
                }
            }
        }
        return groups;
    }

    private void uploadFileToFirebase(Uri fileUri, String fileName, List<ScheduleGroup> groups) {
        updateProgressDialog("Uploading to Firebase...");

        StorageReference fileRef = storageRef.child("schedules/" + fileName + "_" + System.currentTimeMillis() + ".xlsx");

        UploadTask uploadTask = fileRef.putFile(fileUri);

        uploadTask.addOnProgressListener(taskSnapshot -> {
            double progress = (100.0 * taskSnapshot.getBytesTransferred()) / taskSnapshot.getTotalByteCount();
            updateProgressDialog("Uploading... " + (int) progress + "%");
        }).addOnSuccessListener(taskSnapshot -> {
            // File uploaded successfully, now get download URL
            fileRef.getDownloadUrl().addOnSuccessListener(downloadUri -> {
                // Save schedule metadata to Firestore
                saveScheduleMetadata(fileName, downloadUri.toString(), groups);
            });
        }).addOnFailureListener(e -> {
            hideProgressDialog();
            Log.e(TAG, "Upload failed", e);
            Toast.makeText(this, "Upload failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        });
    }

    private void saveScheduleMetadata(String fileName, String downloadUrl, List<ScheduleGroup> groups) {
        updateProgressDialog("Saving schedule info...");

        Map<String, Object> scheduleData = new HashMap<>();
        scheduleData.put("fileName", fileName);
        scheduleData.put("downloadUrl", downloadUrl);
        scheduleData.put("uploadDate", new Date());
        scheduleData.put("groupCount", groups.size());

        // Convert groups to a serializable format
        List<Map<String, Object>> groupsData = new ArrayList<>();
        for (ScheduleGroup group : groups) {
            Map<String, Object> groupData = new HashMap<>();
            groupData.put("name", group.getName());
            groupData.put("entryCount", group.getEntries().size());

            List<Map<String, Object>> entriesData = new ArrayList<>();
            for (ScheduleEntry entry : group.getEntries()) {
                Map<String, Object> entryData = new HashMap<>();
                entryData.put("subject", entry.getSubject());
                entryData.put("startTime", entry.getStartTime());
                entryData.put("endTime", entry.getEndTime());
                entryData.put("day", entry.getDay());
                entryData.put("room", entry.getRoom());
                entryData.put("instructor", entry.getInstructor());
                entriesData.add(entryData);
            }
            groupData.put("entries", entriesData);
            groupsData.add(groupData);
        }
        scheduleData.put("groups", groupsData);

        db.collection("schedules")
                .add(scheduleData)
                .addOnSuccessListener(documentReference -> {
                    hideProgressDialog();
                    Toast.makeText(this, "Schedule uploaded and saved successfully!", Toast.LENGTH_SHORT).show();
                    Log.d(TAG, "DocumentSnapshot added with ID: " + documentReference.getId());
                })
                .addOnFailureListener(e -> {
                    hideProgressDialog();
                    Log.w(TAG, "Error adding document", e);
                    Toast.makeText(this, "Error saving schedule metadata", Toast.LENGTH_SHORT).show();
                });
    }

    private void loadSchedulesFromFirebase() {
        showProgressDialog("Loading saved schedules...");

        db.collection("schedules")
                .orderBy("uploadDate", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .get()
                .addOnCompleteListener(task -> {
                    hideProgressDialog();
                    if (task.isSuccessful()) {
                        List<ScheduleGroup> allGroups = new ArrayList<>();

                        for (QueryDocumentSnapshot document : task.getResult()) {
                            List<Map<String, Object>> groupsData = (List<Map<String, Object>>) document.get("groups");
                            if (groupsData != null) {
                                for (Map<String, Object> groupData : groupsData) {
                                    ScheduleGroup group = new ScheduleGroup((String) groupData.get("name"));

                                    List<Map<String, Object>> entriesData = (List<Map<String, Object>>) groupData.get("entries");
                                    if (entriesData != null) {
                                        for (Map<String, Object> entryData : entriesData) {
                                            ScheduleEntry entry = new ScheduleEntry(
                                                    (String) entryData.get("subject"),
                                                    (String) entryData.get("startTime"),
                                                    (String) entryData.get("endTime"),
                                                    (String) entryData.get("day"),
                                                    (String) entryData.get("room"),
                                                    (String) entryData.get("instructor")
                                            );
                                            group.addEntry(entry);
                                        }
                                    }
                                    allGroups.add(group);
                                }
                            }
                        }

                        if (!allGroups.isEmpty()) {
                            scheduleGroups.clear();
                            scheduleGroups.addAll(allGroups);
                            updateGroupSpinner();
                            Toast.makeText(this, "Loaded " + allGroups.size() + " saved schedules", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        Log.w(TAG, "Error getting documents.", task.getException());
                    }
                });
    }

    private void showProgressDialog(String message) {
        if (progressDialog == null) {
            progressDialog = new ProgressDialog(this);
            progressDialog.setCancelable(false);
        }
        progressDialog.setMessage(message);
        progressDialog.show();
    }

    private void updateProgressDialog(String message) {
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.setMessage(message);
        }
    }

    private void hideProgressDialog() {
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
    }

    public void clearAllSavedSchedules() {
        db.collection("schedules")
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        for (QueryDocumentSnapshot document : task.getResult()) {
                            db.collection("schedules").document(document.getId()).delete();
                        }
                        scheduleGroups.clear();
                        updateGroupSpinner();
                        Toast.makeText(this, "All schedules cleared", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void parseSheetData(Sheet sheet, ScheduleGroup group) {
        Row headerRow = findHeaderRow(sheet);
        if (headerRow == null) {
            Log.e(TAG, "Header row with 'Jour' not found in sheet: " + sheet.getSheetName());
            return;
        }

        Map<Integer, String> timeSlotColumns = parseHeaderAndGetTimeSlots(headerRow);

        for (int i = headerRow.getRowNum() + 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;

            Cell dayCell = row.getCell(0);
            String dayName = getCellValueAsString(dayCell);

            if (dayName != null && isDayName(dayName)) {
                parseRowForDay(row, dayName, timeSlotColumns, group);
            }
        }
    }

    // POTENTIAL FIX 1: Enhanced header row detection
    private Row findHeaderRow(Sheet sheet) {
        Log.d(TAG, "Looking for header row in sheet: " + sheet.getSheetName());

        for (int i = 0; i <= Math.min(10, sheet.getLastRowNum()); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;

            Cell firstCell = row.getCell(0, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
            if (firstCell != null) {
                String cellValue = getCellValueAsString(firstCell);
                Log.d(TAG, "Checking row " + i + ", first cell: '" + cellValue + "'");

                // Try multiple variations of "jour"
                if (cellValue != null &&
                        (cellValue.toLowerCase().contains("jour") ||
                                cellValue.toLowerCase().contains("day") ||
                                cellValue.toLowerCase().equals("j"))) {
                    Log.d(TAG, "Found header row at: " + i);
                    return row;
                }
            }
        }

        Log.e(TAG, "No header row found!");
        return null;
    }

    // POTENTIAL FIX 2: More flexible time slot parsing
    private Map<Integer, String> parseHeaderAndGetTimeSlots(Row headerRow) {
        Map<Integer, String> timeSlotColumns = new LinkedHashMap<>();

        Log.d(TAG, "Parsing header row for time slots");

        for (Cell cell : headerRow) {
            if (cell.getColumnIndex() == 0) continue; // Skip the "Jour" column

            String cellValue = getCellValueAsString(cell);
            Log.d(TAG, "Header cell " + cell.getColumnIndex() + ": '" + cellValue + "'");

            if (cellValue != null && !cellValue.trim().isEmpty()) {
                // Split by newlines to separate slot ID from time range
                String[] headerParts = cellValue.split("\\r?\\n");

                if (headerParts.length >= 1) {
                    String timeSlotId = headerParts[0].trim().toUpperCase();

                    // More flexible matching for time slots
                    if (timeSlotId.matches("S\\d+") || timeSlotId.matches("SLOT\\d+") ||
                            timeSlotId.matches("\\d+") || timeSlotId.length() <= 3) {

                        // Ensure we have this slot in our map
                        if (!timeSlotMap.containsKey(timeSlotId)) {
                            timeSlotMap.put(timeSlotId, "");
                        }

                        timeSlotColumns.put(cell.getColumnIndex(), timeSlotId);

                        // Extract time range if available
                        if (headerParts.length > 1) {
                            String timeRange = headerParts[1].trim();
                            timeSlotMap.put(timeSlotId, timeRange);
                            Log.d(TAG, "Set time range for " + timeSlotId + ": " + timeRange);
                        } else {
                            // Try to extract time from the same cell if it contains time pattern
                            if (cellValue.contains(":") || cellValue.contains("-")) {
                                // Look for time patterns like "8:00-10:00" or "08:00-10:00"
                                String timePattern = cellValue.replaceAll("\\r?\\n", " ");
                                if (timePattern.matches(".*\\d{1,2}:\\d{2}.*\\d{1,2}:\\d{2}.*")) {
                                    timeSlotMap.put(timeSlotId, extractTimeRange(timePattern));
                                }
                            }
                        }

                        Log.d(TAG, "Added time slot column: " + timeSlotId + " at column " + cell.getColumnIndex());
                    }
                }
            }
        }

        return timeSlotColumns;
    }

    private View createModernCourseView(ScheduleEntry entry) {
        LinearLayout courseLayout = new LinearLayout(this);
        courseLayout.setOrientation(LinearLayout.VERTICAL);
        courseLayout.setPadding(12, 10, 12, 10);

        // Use different colors based on subject type or hash
        int backgroundResource = getCourseBackgroundColor(entry.getSubject());
        courseLayout.setBackgroundResource(backgroundResource);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(4, 6, 4, 6);
        courseLayout.setLayoutParams(params);

        // Subject text
        TextView subjectText = new TextView(this);
        subjectText.setText(entry.getSubject());
        subjectText.setTextSize(13);
        subjectText.setTypeface(null, Typeface.BOLD);
        subjectText.setTextColor(Color.WHITE);
        subjectText.setGravity(Gravity.CENTER_HORIZONTAL);
        subjectText.setSingleLine(false);
        courseLayout.addView(subjectText);

        // Time text (if available)
        if (!entry.getStartTime().isEmpty() && !entry.getEndTime().isEmpty()) {
            TextView timeText = new TextView(this);
            timeText.setText(entry.getStartTime() + " - " + entry.getEndTime());
            timeText.setTextSize(11);
            timeText.setTextColor(Color.parseColor("#E6FFFA"));
            timeText.setGravity(Gravity.CENTER_HORIZONTAL);
            timeText.setTypeface(null, Typeface.BOLD);
            LinearLayout.LayoutParams timeParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            timeParams.setMargins(0, 4, 0, 0);
            timeText.setLayoutParams(timeParams);
            courseLayout.addView(timeText);
        }

        // Room text
        if (entry.getRoom() != null && !entry.getRoom().isEmpty()) {
            TextView roomText = new TextView(this);
            roomText.setText("📍 " + entry.getRoom());
            roomText.setTextSize(11);
            roomText.setTextColor(Color.parseColor("#D1FAE5"));
            roomText.setGravity(Gravity.CENTER_HORIZONTAL);
            roomText.setSingleLine(false);
            LinearLayout.LayoutParams roomParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            roomParams.setMargins(0, 4, 0, 0);
            roomText.setLayoutParams(roomParams);
            courseLayout.addView(roomText);
        }

        // Instructor text (if available)
        if (entry.getInstructor() != null && !entry.getInstructor().isEmpty()) {
            TextView instructorText = new TextView(this);
            instructorText.setText("👨‍🏫 " + entry.getInstructor());
            instructorText.setTextSize(10);
            instructorText.setTextColor(Color.parseColor("#D1FAE5"));
            instructorText.setGravity(Gravity.CENTER_HORIZONTAL);
            instructorText.setTypeface(null, Typeface.ITALIC);
            LinearLayout.LayoutParams instructorParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            instructorParams.setMargins(0, 2, 0, 0);
            instructorText.setLayoutParams(instructorParams);
            courseLayout.addView(instructorText);
        }

        return courseLayout;
    }

    // Helper method to assign different colors based on subject
    private int getCourseBackgroundColor(String subject) {
        if (subject == null || subject.isEmpty()) {
            return R.drawable.course_background_modern;
        }

        // Use hash code to consistently assign colors
        int hash = Math.abs(subject.hashCode());
        int colorIndex = hash % 4;

        switch (colorIndex) {
            case 0:
                return R.drawable.course_background_modern; // Green
            case 1:
                return R.drawable.course_background_blue;   // Blue
            case 2:
                return R.drawable.course_background_purple; // Purple
            case 3:
                return R.drawable.course_background_orange; // Orange
            default:
                return R.drawable.course_background_modern;
        }
    }

    private String extractTimeRange(String text) {
        // Extract time range from text like "S1 8:00-10:00" or "Slot1\n08:00-10:00"
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("(\\d{1,2}:\\d{2})\\s*-\\s*(\\d{1,2}:\\d{2})");
        java.util.regex.Matcher matcher = pattern.matcher(text);
        if (matcher.find()) {
            return matcher.group(1) + " - " + matcher.group(2);
        }
        return "";
    }

    private void parseRowForDay(Row row, String dayName, Map<Integer, String> timeSlotColumns, ScheduleGroup group) {
        for (Map.Entry<Integer, String> entry : timeSlotColumns.entrySet()) {
            int columnIndex = entry.getKey();
            String timeSlotId = entry.getValue();

            Cell cell = row.getCell(columnIndex, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
            String cellContent = getCellValueAsString(cell);

            if (cellContent != null && !cellContent.trim().isEmpty()) {
                ScheduleEntry scheduleEntry = parseCellContent(cellContent, dayName, timeSlotId);
                if (scheduleEntry != null) {
                    group.addEntry(scheduleEntry);
                }
            }
        }
    }

    // In WeeklyScheduleActivity.java

    private ScheduleEntry parseCellContent(String cellContent, String dayName, String timeSlotId) {
        if (cellContent == null || cellContent.trim().isEmpty()) {
            return null;
        }

        String[] lines = cellContent.split("\\r?\\n");
        List<String> validLines = new ArrayList<>();

        for (String line : lines) {
            if (line != null && !line.trim().isEmpty()) {
                validLines.add(line.trim());
            }
        }

        if (validLines.isEmpty()) return null;

        String subject;
        String room = "";
        String startTime = ""; // Initialize
        String endTime = "";   // Initialize

        // Existing logic for timeRange from timeSlotMap (less relevant now if time is in subject)
        // However, it's good to keep this for robustness if Excel structure changes.
        // The immediate fix focuses on extracting from subject.
        String timeRangeFromMap = timeSlotMap.get(timeSlotId);
        if (timeRangeFromMap != null && !timeRangeFromMap.isEmpty()) {
            String[] times = timeRangeFromMap.split("-");
            if (times.length >= 2) {
                startTime = times[0].trim();
                endTime = times[1].trim();
            }
        }


        // Extract subject and room (current logic)
        if (validLines.size() == 1) {
            subject = validLines.get(0);
        } else {
            subject = validLines.get(0);
            room = validLines.get(validLines.size() - 1);

            if (validLines.size() > 2) {
                StringBuilder subjectBuilder = new StringBuilder(subject);
                for (int i = 1; i < validLines.size() - 1; i++) {
                    subjectBuilder.append(" ").append(validLines.get(i));
                }
                subject = subjectBuilder.toString();
            }
        }

        // --- NEW LOGIC TO EXTRACT TIME FROM SUBJECT IF PRESENT ---
        // Look for time patterns like "HH:mm - HH:mm" within the subject string
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("(\\d{1,2}:\\d{2})\\s*-\\s*(\\d{1,2}:\\d{2})");
        java.util.regex.Matcher matcher = pattern.matcher(subject);

        if (matcher.find()) {
            // If a time range is found in the subject, override startTime and endTime
            startTime = matcher.group(1);
            endTime = matcher.group(2);
            // Optionally, remove the time part from the subject if you want a cleaner subject
            subject = subject.replace(Objects.requireNonNull(matcher.group(0)), "").trim();
            Log.d(TAG, "Extracted time from subject: " + startTime + " - " + endTime);
            Log.d(TAG, "Cleaned subject: " + subject);
        }
        // --- END NEW LOGIC ---

        // Clean up extracted data
        subject = subject.replaceAll("\\s+", " ").trim();
        room = room.replaceAll("\\s+", " ").trim();

        // The instructor is still an empty string in your Firestore data,
        // so it will remain empty unless you add logic to parse it from the Excel cell.
        return new ScheduleEntry(subject, startTime, endTime, dayName, room, "");
    }

    private String getCellValueAsString(Cell cell) {
        if (cell == null) return null;
        DataFormatter dataFormatter = new DataFormatter();
        return dataFormatter.formatCellValue(cell).trim();
    }

    private boolean isDayName(String text) {
        if (text == null) return false;

        String lowerText = text.toLowerCase().trim();

        // Full day names in French
        String[] frenchDays = {"lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche"};
        // Abbreviated day names
        String[] abbreviatedDays = {"lun", "mar", "mer", "jeu", "ven", "sam", "dim"};
        // English day names (just in case)
        String[] englishDays = {"monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"};

        // Check all variations
        for (String day : frenchDays) {
            if (lowerText.equals(day) || lowerText.startsWith(day)) {
                return true;
            }
        }

        for (String day : abbreviatedDays) {
            if (lowerText.equals(day) || lowerText.startsWith(day)) {
                return true;
            }
        }

        for (String day : englishDays) {
            if (lowerText.equals(day) || lowerText.startsWith(day)) {
                return true;
            }
        }

        return false;
    }

    private void updateGroupSpinner() {
        List<String> groupNames = new ArrayList<>();
        groupNames.add("Sélectionner un groupe...");
        for (ScheduleGroup group : scheduleGroups) {
            groupNames.add(group.getName());
        }
        groupAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, groupNames);
        groupAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerGroups.setAdapter(groupAdapter);
    }

    private void displaySchedule(ScheduleGroup group) {
        scheduleContainer.removeAllViews();

        // NEW STEP: Rebuild timeSlotMap based on the entries of the selected group
        // This is crucial when loading schedules from Firebase where timeSlotMap isn't populated during parsing
        rebuildTimeSlotMapFromEntries(group);

        // Add debug logging
        debugScheduleData(group);

        if (group.getEntries().isEmpty() || timeSlotMap.isEmpty()) { // Also check if timeSlotMap is empty
            // Show a message if no entries found or no time slots could be derived
            TextView noDataText = new TextView(this);
            noDataText.setText("No schedule data or time slot information found for this group");
            noDataText.setGravity(Gravity.CENTER);
            noDataText.setPadding(16, 32, 16, 32);
            noDataText.setTextSize(16);
            scheduleContainer.addView(noDataText);
            return;
        }

        TableLayout table = createScheduleTable(group);
        scheduleContainer.addView(table);
    }

    // NEW METHOD: Rebuild timeSlotMap from loaded entries
    private void rebuildTimeSlotMapFromEntries(ScheduleGroup group) {
        timeSlotMap.clear();
        Set<String> uniqueTimeRanges = new HashSet<>();

        // Collect all unique time ranges from entries
        for (ScheduleEntry entry : group.getEntries()) {
            String startTime = entry.getStartTime();
            String endTime = entry.getEndTime();

            if (startTime != null && !startTime.isEmpty() && endTime != null && !endTime.isEmpty()) {
                String timeRange = startTime + " - " + endTime;
                uniqueTimeRanges.add(timeRange);
            }
        }

        // Create slot IDs for each unique time range
        List<String> sortedTimeRanges = new ArrayList<>(uniqueTimeRanges);
        sortedTimeRanges.sort((a, b) -> {
            // Sort by start time
            String startA = a.split(" - ")[0];
            String startB = b.split(" - ")[0];
            return startA.compareTo(startB);
        });

        for (int i = 0; i < sortedTimeRanges.size(); i++) {
            String slotId = "S" + (i + 1); // Simple slot ID, e.g., S1, S2
            timeSlotMap.put(slotId, sortedTimeRanges.get(i));
            Log.d(TAG, "Rebuilt time slot: " + slotId + " = " + sortedTimeRanges.get(i));
        }
    }

    private TableLayout createScheduleTable(ScheduleGroup group) {
        TableLayout table = new TableLayout(this);
        table.setPadding(0, 0, 0, 0); // Remove padding for better borders
        table.setBackgroundColor(Color.parseColor("#E5E7EB")); // Gray background for borders

        // Set minimum width for horizontal scrolling
        table.setMinimumWidth(dpToPx(800));

        // Calculate required widths for each column
        Map<String, Integer> columnWidths = calculateColumnWidths(group);

        table.addView(createTableHeader(columnWidths));

        for (String day : days) {
            TableRow dayRow = createDayRow(day, group, columnWidths);
            if (dayRow.getChildCount() > 1) {
                table.addView(dayRow);
            }
        }

        return table;
    }

    private Map<String, Integer> calculateColumnWidths(ScheduleGroup group) {
        Map<String, Integer> columnWidths = new LinkedHashMap<>();

        // Set minimum width for day column
        columnWidths.put("DAY", dpToPx(100));

        // Calculate width needed for each time slot column
        for (String timeSlotId : timeSlotMap.keySet()) {
            int maxWidth = dpToPx(150); // Minimum width

            // Check all entries for this time slot to find the longest content
            for (ScheduleEntry entry : group.getEntries()) {
                String entryTimeRange = entry.getStartTime() + " - " + entry.getEndTime();
                String expectedTimeRange = timeSlotMap.get(timeSlotId);

                if (expectedTimeRange != null && expectedTimeRange.equals(entryTimeRange)) {
                    // Calculate width needed for subject + room text
                    String fullText = entry.getSubject();
                    if (entry.getRoom() != null && !entry.getRoom().isEmpty()) {
                        fullText += "\n" + entry.getRoom();
                    }

                    int requiredWidth = calculateTextWidth(fullText);
                    maxWidth = Math.max(maxWidth, requiredWidth + dpToPx(20)); // Add padding
                }
            }

            columnWidths.put(timeSlotId, maxWidth);
        }

        return columnWidths;
    }

    private int calculateTextWidth(String text) {
        // Create a temporary TextView to measure text width
        TextView tempTextView = new TextView(this);
        tempTextView.setTextSize(12);
        tempTextView.setText(text);
        tempTextView.setTypeface(null, Typeface.BOLD);

        // Set layout parameters to allow proper measurement
        tempTextView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        // Measure the text with unspecified constraints to get actual size
        tempTextView.measure(
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        );

        // Return the measured width
        return tempTextView.getMeasuredWidth();
    }

    private void debugScheduleData(ScheduleGroup group) {
        Log.d(TAG, "=== DEBUG: Schedule Group ===");
        Log.d(TAG, "Group name: " + group.getName());
        Log.d(TAG, "Total entries: " + group.getEntries().size());

        for (ScheduleEntry entry : group.getEntries()) {
            Log.d(TAG, "Entry: " + entry.getDay() + " | " +
                    entry.getStartTime() + "-" + entry.getEndTime() + " | " +
                    entry.getSubject() + " | " + entry.getRoom());
        }

        Log.d(TAG, "=== Time Slot Map ===");
        for (Map.Entry<String, String> slot : timeSlotMap.entrySet()) {
            Log.d(TAG, "Slot: " + slot.getKey() + " -> " + slot.getValue());
        }
    }

    private TableRow createTableHeader(Map<String, Integer> columnWidths) {
        TableRow headerRow = new TableRow(this);
        headerRow.setPadding(0, 0, 0, 0);
        headerRow.setBackgroundColor(Color.parseColor("#059669")); // Ensure entire row is green

        // Day column header - make sure it gets the green background
        TextView dayHeader = createModernHeaderCell("Jour");
        dayHeader.setBackgroundResource(R.drawable.schedule_header_background);
        TableRow.LayoutParams dayParams = new TableRow.LayoutParams(
                columnWidths.get("DAY"), TableRow.LayoutParams.MATCH_PARENT); // Use MATCH_PARENT for height
        dayParams.setMargins(0, 0, 0, 0); // Remove margins that might cause gaps
        dayHeader.setLayoutParams(dayParams);
        headerRow.addView(dayHeader);

        // Time slot headers
        for (Map.Entry<String, String> entry : timeSlotMap.entrySet()) {
            View timeSlotHeader = createModernTimeSlotHeaderCell(entry.getKey(), entry.getValue());
            timeSlotHeader.setBackgroundResource(R.drawable.schedule_header_background);
            TableRow.LayoutParams timeParams = new TableRow.LayoutParams(
                    columnWidths.get(entry.getKey()), TableRow.LayoutParams.MATCH_PARENT);
            timeParams.setMargins(0, 0, 0, 0); // Remove margins
            timeSlotHeader.setLayoutParams(timeParams);
            headerRow.addView(timeSlotHeader);
        }
        return headerRow;
    }

    private TextView createModernHeaderCell(String text) {
        TextView cell = new TextView(this);
        cell.setText(text);
        cell.setGravity(Gravity.CENTER);
        cell.setPadding(12, 16, 12, 16);
        cell.setTextColor(Color.WHITE);
        cell.setTextSize(14);
        cell.setTypeface(null, Typeface.BOLD);
        // Background will be set in createTableHeader method
        return cell;
    }

    private View createModernTimeSlotHeaderCell(String slotId, String time) {
        LinearLayout headerLayout = new LinearLayout(this);
        headerLayout.setOrientation(LinearLayout.VERTICAL);
        headerLayout.setGravity(Gravity.CENTER);
        headerLayout.setPadding(8, 12, 8, 12);

        TextView slotText = new TextView(this);
        slotText.setText(slotId);
        slotText.setGravity(Gravity.CENTER);
        slotText.setTextColor(Color.WHITE);
        slotText.setTextSize(13);
        slotText.setTypeface(null, Typeface.BOLD);
        slotText.setPadding(4, 4, 4, 2);

        TextView timeText = new TextView(this);
        timeText.setText(time);
        timeText.setGravity(Gravity.CENTER);
        timeText.setTextColor(Color.WHITE);
        timeText.setTextSize(11);
        timeText.setTypeface(null, Typeface.NORMAL);
        timeText.setPadding(4, 2, 4, 4);

        headerLayout.addView(slotText);
        headerLayout.addView(timeText);
        return headerLayout;
    }

    private TableRow createDayRow(String dayName, ScheduleGroup group, Map<String, Integer> columnWidths) {
        TableRow row = new TableRow(this);
        List<ScheduleEntry> entriesForDay = group.getEntries().stream()
                .filter(entry -> entry.getDay().equalsIgnoreCase(dayName))
                .collect(Collectors.toList());

        if (entriesForDay.isEmpty()) {
            return row;
        }

        // Day name cell with proper borders
        TextView dayCell = createModernDayNameCell(dayName);
        TableRow.LayoutParams dayParams = new TableRow.LayoutParams(
                columnWidths.get("DAY"), TableRow.LayoutParams.MATCH_PARENT);
        dayParams.setMargins(0, 1, 1, 1); // Top, right, bottom margins
        dayCell.setLayoutParams(dayParams);
        row.addView(dayCell);

        // Time slot cells with proper borders
        for (String timeSlotId : timeSlotMap.keySet()) {
            List<ScheduleEntry> slotEntries = findEntriesForDayAndSlot(entriesForDay, timeSlotId);

            LinearLayout slotCellLayout = slotEntries.isEmpty() ?
                    createModernSlotCellLayout() : createFilledSlotCellLayout();

            TableRow.LayoutParams slotParams = new TableRow.LayoutParams(
                    columnWidths.get(timeSlotId), TableRow.LayoutParams.MATCH_PARENT);
            slotParams.setMargins(1, 1, 1, 1); // All margins for proper separation
            slotCellLayout.setLayoutParams(slotParams);

            if (!slotEntries.isEmpty()) {
                for (ScheduleEntry entry : slotEntries) {
                    View courseView = createWhiteCourseView(entry); // New white course view
                    courseView.setLayoutParams(new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT));
                    slotCellLayout.addView(courseView);
                }
            }
            row.addView(slotCellLayout);
        }
        return row;
    }

    private View createWhiteCourseView(ScheduleEntry entry) {
        LinearLayout courseLayout = new LinearLayout(this);
        courseLayout.setOrientation(LinearLayout.VERTICAL);
        courseLayout.setPadding(12, 10, 12, 10);
        courseLayout.setBackgroundResource(R.drawable.course_background_modern); // White background

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(4, 6, 4, 6);
        courseLayout.setLayoutParams(params);

        // Subject text - now with dark color for white background
        TextView subjectText = new TextView(this);
        subjectText.setText(entry.getSubject());
        subjectText.setTextSize(13);
        subjectText.setTypeface(null, Typeface.BOLD);
        subjectText.setTextColor(Color.parseColor("#1F2937")); // Dark text on white
        subjectText.setGravity(Gravity.CENTER_HORIZONTAL);
        subjectText.setSingleLine(false);
        courseLayout.addView(subjectText);

        // Time text
        if (!entry.getStartTime().isEmpty() && !entry.getEndTime().isEmpty()) {
            TextView timeText = new TextView(this);
            timeText.setText(entry.getStartTime() + " - " + entry.getEndTime());
            timeText.setTextSize(11);
            timeText.setTextColor(Color.parseColor("#059669")); // Green accent
            timeText.setGravity(Gravity.CENTER_HORIZONTAL);
            timeText.setTypeface(null, Typeface.BOLD);
            LinearLayout.LayoutParams timeParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            timeParams.setMargins(0, 4, 0, 0);
            timeText.setLayoutParams(timeParams);
            courseLayout.addView(timeText);
        }

        // Room text
        if (entry.getRoom() != null && !entry.getRoom().isEmpty()) {
            TextView roomText = new TextView(this);
            roomText.setText("📍 " + entry.getRoom());
            roomText.setTextSize(11);
            roomText.setTextColor(Color.parseColor("#6B7280")); // Gray text
            roomText.setGravity(Gravity.CENTER_HORIZONTAL);
            roomText.setSingleLine(false);
            LinearLayout.LayoutParams roomParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            roomParams.setMargins(0, 4, 0, 0);
            roomText.setLayoutParams(roomParams);
            courseLayout.addView(roomText);
        }

        // Instructor text
        if (entry.getInstructor() != null && !entry.getInstructor().isEmpty()) {
            TextView instructorText = new TextView(this);
            instructorText.setText("👨‍🏫 " + entry.getInstructor());
            instructorText.setTextSize(10);
            instructorText.setTextColor(Color.parseColor("#6B7280"));
            instructorText.setGravity(Gravity.CENTER_HORIZONTAL);
            instructorText.setTypeface(null, Typeface.ITALIC);
            LinearLayout.LayoutParams instructorParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            instructorParams.setMargins(0, 2, 0, 0);
            instructorText.setLayoutParams(instructorParams);
            courseLayout.addView(instructorText);
        }

        return courseLayout;
    }

    private List<ScheduleEntry> findEntriesForDayAndSlot(List<ScheduleEntry> dayEntries, String timeSlotId) {
        List<ScheduleEntry> matchingEntries = new ArrayList<>();
        String expectedTimeRange = timeSlotMap.get(timeSlotId);

        if (expectedTimeRange == null || expectedTimeRange.isEmpty()) {
            return matchingEntries;
        }

        // Split the time range into start and end times
        String[] times = expectedTimeRange.split("-");
        if (times.length < 2) return matchingEntries;

        String expectedStart = times[0].trim();
        String expectedEnd = times[1].trim();

        for (ScheduleEntry entry : dayEntries) {
            if (entry.getStartTime().equals(expectedStart) &&
                    entry.getEndTime().equals(expectedEnd)) {
                matchingEntries.add(entry);
            }
        }

        return matchingEntries;
    }

    private TextView createModernDayNameCell(String text) {
        TextView cell = new TextView(this);
        cell.setText(text);
        cell.setGravity(Gravity.CENTER);
        cell.setPadding(12, 20, 12, 20);
        cell.setTextSize(14);
        cell.setTypeface(null, Typeface.BOLD);
        cell.setTextColor(Color.parseColor("#1F2937"));
        cell.setBackgroundResource(R.drawable.schedule_day_background);

        // Add some elevation for modern look
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            cell.setElevation(2f);
        }

        return cell;
    }

    private LinearLayout createModernSlotCellLayout() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(8, 12, 8, 12);
        layout.setGravity(Gravity.CENTER_VERTICAL | Gravity.CENTER_HORIZONTAL);
        layout.setMinimumHeight(120);
        layout.setBackgroundResource(R.drawable.schedule_empty_cell); // Use empty cell background
        return layout;
    }

    private LinearLayout createFilledSlotCellLayout() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(8, 12, 8, 12);
        layout.setGravity(Gravity.CENTER_VERTICAL | Gravity.CENTER_HORIZONTAL);
        layout.setMinimumHeight(120);
        layout.setBackgroundResource(R.drawable.schedule_cell_background); // Use filled cell background
        return layout;
    }

    private TextView createHeaderCell(String text) {
        TextView cell = new TextView(this);
        cell.setText(text);
        cell.setGravity(Gravity.CENTER);
        cell.setPadding(8, 12, 8, 12);
        cell.setTextColor(Color.WHITE);
        cell.setTextSize(14);
        cell.setTypeface(null, Typeface.BOLD);
        return cell;
    }

    private View createTimeSlotHeaderCell(String slotId, String time) {
        LinearLayout headerLayout = new LinearLayout(this);
        headerLayout.setOrientation(LinearLayout.VERTICAL);
        headerLayout.setGravity(Gravity.CENTER);
        headerLayout.setPadding(4, 8, 4, 8);

        TextView slotText = createHeaderCell(slotId);
        slotText.setTextSize(12);

        TextView timeText = createHeaderCell(time);
        timeText.setTextSize(10);
        timeText.setTypeface(null, Typeface.NORMAL);

        headerLayout.addView(slotText);
        headerLayout.addView(timeText);
        return headerLayout;
    }

    private View createCourseView(ScheduleEntry entry) {
        LinearLayout courseLayout = new LinearLayout(this);
        courseLayout.setOrientation(LinearLayout.VERTICAL);
        courseLayout.setPadding(8, 8, 8, 8);
        courseLayout.setBackgroundResource(R.drawable.course_background);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(2, 4, 2, 4);
        courseLayout.setLayoutParams(params);

        // Subject text
        TextView subjectText = new TextView(this);
        subjectText.setText(entry.getSubject());
        subjectText.setTextSize(12);
        subjectText.setTypeface(null, Typeface.BOLD);
        subjectText.setTextColor(Color.parseColor("#0D47A1"));
        subjectText.setGravity(Gravity.CENTER_HORIZONTAL);
        subjectText.setSingleLine(false);
        courseLayout.addView(subjectText);

        // Time text (if available)
        if (!entry.getStartTime().isEmpty() && !entry.getEndTime().isEmpty()) {
            TextView timeText = new TextView(this);
            timeText.setText(entry.getStartTime() + "-" + entry.getEndTime());
            timeText.setTextSize(10);
            timeText.setTextColor(Color.parseColor("#666666"));
            timeText.setGravity(Gravity.CENTER_HORIZONTAL);
            courseLayout.addView(timeText);
        }

        // Room text
        if (entry.getRoom() != null && !entry.getRoom().isEmpty()) {
            TextView roomText = new TextView(this);
            roomText.setText(entry.getRoom());
            roomText.setTextSize(11);
            roomText.setTextColor(Color.parseColor("#555555"));
            roomText.setGravity(Gravity.CENTER_HORIZONTAL);
            roomText.setSingleLine(false);
            courseLayout.addView(roomText);
        }

        // Instructor text (if available)
        if (entry.getInstructor() != null && !entry.getInstructor().isEmpty()) {
            TextView instructorText = new TextView(this);
            instructorText.setText(entry.getInstructor());
            instructorText.setTextSize(10);
            instructorText.setTextColor(Color.parseColor("#777777"));
            instructorText.setGravity(Gravity.CENTER_HORIZONTAL);
            instructorText.setTypeface(null, Typeface.ITALIC);
            courseLayout.addView(instructorText);
        }

        return courseLayout;
    }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round((float) dp * density);
    }

    // Inner Classes
    public class ScheduleEntry {
        private String subject;
        private String startTime;
        private String endTime;
        private String day;
        private String room;
        private String instructor;

        public ScheduleEntry(String subject, String startTime, String endTime, String day, String room, String instructor) {
            this.subject = subject != null ? subject : "";
            this.startTime = startTime != null ? startTime : "";
            this.endTime = endTime != null ? endTime : "";
            this.day = day != null ? day : "";
            this.room = room != null ? room : "";
            this.instructor = instructor != null ? instructor : "";
        }

        // Getters
        public String getSubject() {
            return subject;
        }

        public String getStartTime() {
            return startTime;
        }

        public String getEndTime() {
            return endTime;
        }

        public String getDay() {
            return day;
        }

        public String getRoom() {
            return room;
        }

        public String getInstructor() {
            return instructor;
        }

        // Setters (in case you need them)
        public void setSubject(String subject) {
            this.subject = subject != null ? subject : "";
        }

        public void setStartTime(String startTime) {
            this.startTime = startTime != null ? startTime : "";
        }

        public void setEndTime(String endTime) {
            this.endTime = endTime != null ? endTime : "";
        }

        public void setDay(String day) {
            this.day = day != null ? day : "";
        }

        public void setRoom(String room) {
            this.room = room != null ? room : "";
        }

        public void setInstructor(String instructor) {
            this.instructor = instructor != null ? instructor : "";
        }

        @NonNull
        @Override
        public String toString() {
            return "ScheduleEntry{" +
                    "subject='" + subject + '\'' +
                    ", startTime='" + startTime + '\'' +
                    ", endTime='" + endTime + '\'' +
                    ", day='" + day + '\'' +
                    ", room='" + room + '\'' +
                    ", instructor='" + instructor + '\'' +
                    '}';
        }
    }

    public class ScheduleGroup {
        private String name;
        private List<ScheduleEntry> entries;

        public ScheduleGroup(String name) {
            this.name = name != null ? name : "";
            this.entries = new ArrayList<>();
        }

        public String getName() {
            return name;
        }

        public List<ScheduleEntry> getEntries() {
            return entries;
        }

        public void addEntry(ScheduleEntry entry) {
            if (entry != null) {
                entries.add(entry);
            }
        }

        public void removeEntry(ScheduleEntry entry) {
            entries.remove(entry);
        }

        public void clearEntries() {
            entries.clear();
        }

        public int getEntryCount() {
            return entries.size();
        }

        public void setName(String name) {
            this.name = name != null ? name : "";
        }

        @NonNull
        @Override
        public String toString() {
            return "ScheduleGroup{" +
                    "name='" + name + '\'' +
                    ", entryCount=" + entries.size() +
                    '}';
        }
    }

    // Utility methods for external access
    public void refreshScheduleDisplay() {
        if (spinnerGroups.getSelectedItemPosition() > 0 &&
                scheduleGroups.size() >= spinnerGroups.getSelectedItemPosition()) {
            displaySchedule(scheduleGroups.get(spinnerGroups.getSelectedItemPosition() - 1));
        }
    }

    public List<ScheduleGroup> getScheduleGroups() {
        return new ArrayList<>(scheduleGroups);
    }

    public void addScheduleGroup(ScheduleGroup group) {
        if (group != null) {
            scheduleGroups.add(group);
            updateGroupSpinner();
        }
    }

    public void removeScheduleGroup(ScheduleGroup group) {
        scheduleGroups.remove(group);
        updateGroupSpinner();
        scheduleContainer.removeAllViews();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (progressDialog != null && progressDialog.isShowing()) {
            progressDialog.dismiss();
        }
    }
}