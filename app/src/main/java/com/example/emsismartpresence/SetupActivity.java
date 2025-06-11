package com.example.emsismartpresence;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.Objects;

public class SetupActivity extends AppCompatActivity {

    private static final int PICK_EXCEL_FILE = 1001;

    private TextInputEditText editSiteName, editGroupName;
    private MaterialButton btnSelectFile;
    private MaterialButton btnImportData;
    private MaterialButton btnAddSampleData;

    private FirebaseHelper firebaseHelper;
    private Uri selectedExcelUri;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_setup);

        initializeViews();
        firebaseHelper = new FirebaseHelper();
    }

    private void initializeViews() {
        editSiteName = findViewById(R.id.edit_site_name);
        editGroupName = findViewById(R.id.edit_group_name);
        btnSelectFile = findViewById(R.id.btn_select_file);
        btnImportData = findViewById(R.id.btn_import_data);
        btnAddSampleData = findViewById(R.id.btn_add_sample_data);
        MaterialButton btnGoToMain = findViewById(R.id.btn_go_to_main);

        btnSelectFile.setOnClickListener(v -> selectExcelFile());
        btnImportData.setOnClickListener(v -> importData());
        btnAddSampleData.setOnClickListener(v -> addSampleData());
        btnGoToMain.setOnClickListener(v -> goToMainActivity());
    }

    private void selectExcelFile() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, PICK_EXCEL_FILE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == PICK_EXCEL_FILE && resultCode == RESULT_OK && data != null) {
            selectedExcelUri = data.getData();
            btnSelectFile.setText("Fichier sélectionné ✓");
            btnImportData.setEnabled(true);
        }
    }

    private void importData() {
        String siteName = Objects.requireNonNull(editSiteName.getText()).toString().trim();
        String groupName = Objects.requireNonNull(editGroupName.getText()).toString().trim();

        if (siteName.isEmpty() || groupName.isEmpty()) {
            Toast.makeText(this, "Veuillez saisir le nom du site et du groupe", Toast.LENGTH_SHORT).show();
            return;
        }

        if (selectedExcelUri == null) {
            Toast.makeText(this, "Veuillez sélectionner un fichier Excel", Toast.LENGTH_SHORT).show();
            return;
        }

        btnImportData.setEnabled(false);
        btnImportData.setText("Import en cours...");

        // First create site and group
        firebaseHelper.createSiteAndGroup(siteName, groupName, new FirebaseHelper.OnCreateCompleteListener() {
            @Override
            public void onCreateComplete(boolean success, String error) {
                if (success) {
                    // Then import students from Excel
                    firebaseHelper.importStudentsFromExcel(
                            SetupActivity.this,
                            selectedExcelUri,
                            siteName,
                            groupName,
                            new FirebaseHelper.OnImportCompleteListener() {
                                @Override
                                public void onImportComplete(int importedCount, String error) {
                                    runOnUiThread(() -> {
                                        btnImportData.setEnabled(true);
                                        btnImportData.setText("Importer les Données");

                                        if (error == null) {
                                            Toast.makeText(SetupActivity.this,
                                                    importedCount + " étudiants importés avec succès!",
                                                    Toast.LENGTH_LONG).show();

                                            // Clear form
                                            editSiteName.setText("");
                                            editGroupName.setText("");
                                            btnSelectFile.setText("Sélectionner Fichier Excel");
                                            selectedExcelUri = null;
                                            btnImportData.setEnabled(false);
                                        } else {
                                            Toast.makeText(SetupActivity.this,
                                                    "Erreur lors de l'import: " + error,
                                                    Toast.LENGTH_LONG).show();
                                        }
                                    });
                                }
                            }
                    );
                } else {
                    runOnUiThread(() -> {
                        btnImportData.setEnabled(true);
                        btnImportData.setText("Importer les Données");
                        Toast.makeText(SetupActivity.this,
                                "Erreur lors de la création: " + error,
                                Toast.LENGTH_LONG).show();
                    });
                }
            }
        });
    }

    private void addSampleData() {
        btnAddSampleData.setEnabled(false);
        btnAddSampleData.setText("Ajout en cours...");

        firebaseHelper.addSampleData();

        // Re-enable button after a short delay
        btnAddSampleData.postDelayed(() -> {
            btnAddSampleData.setEnabled(true);
            btnAddSampleData.setText("Ajouter Données d'Exemple");
            Toast.makeText(this, "Données d'exemple ajoutées!", Toast.LENGTH_SHORT).show();
        }, 2000);
    }

    private void goToMainActivity() {
        Intent intent = new Intent(this, AttendanceActivity.class);
        startActivity(intent);
        finish();
    }
}