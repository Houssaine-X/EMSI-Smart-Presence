package com.example.emsismartpresence;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

public class AddDocumentBottomSheet extends BottomSheetDialogFragment {

    private static final int FILE_PICKER_REQUEST = 100;

    private TextInputEditText etDocumentName;
    private Spinner spinnerDocumentType;
    private MaterialButton btnSelectFile;
    private TextView tvSelectedFile;
    private MaterialButton btnCancel;
    private MaterialButton btnUpload;
    private ImageView btnClose;

    private Uri selectedFileUri;
    private OnDocumentAddedListener listener;
    private String defaultDocumentType;

    public interface OnDocumentAddedListener {
        void onDocumentAdded(String name, String type, Uri fileUri);
    }

    public void setOnDocumentAddedListener(OnDocumentAddedListener listener) {
        this.listener = listener;
    }

    public void setDefaultDocumentType(String documentType) {
        this.defaultDocumentType = documentType;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.bottom_sheet_add_document, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        initViews(view);
        setupSpinner();
        setupClickListeners();
    }

    @Override
    public void onStart() {
        super.onStart();

        // Make bottom sheet full height
        BottomSheetDialog dialog = (BottomSheetDialog) getDialog();
        if (dialog != null) {
            FrameLayout bottomSheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);

                // Set height to 90% of screen
                ViewGroup.LayoutParams layoutParams = bottomSheet.getLayoutParams();
                layoutParams.height = (int) (getResources().getDisplayMetrics().heightPixels * 0.9);
                bottomSheet.setLayoutParams(layoutParams);
            }
        }
    }

    private void initViews(View view) {
        etDocumentName = view.findViewById(R.id.et_document_name);
        spinnerDocumentType = view.findViewById(R.id.spinner_document_type);
        btnSelectFile = view.findViewById(R.id.btn_select_file);
        tvSelectedFile = view.findViewById(R.id.tv_selected_file);
        btnCancel = view.findViewById(R.id.btn_cancel);
        btnUpload = view.findViewById(R.id.btn_upload);
        btnClose = view.findViewById(R.id.btn_close);
    }

    private void setupSpinner() {
        String[] documentTypes = {
                "Sélectionner un type",
                "État d'enseignement",
                "Support de cours",
                "Autre"
        };

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_item,
                documentTypes
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerDocumentType.setAdapter(adapter);

        // Set default selection based on current tab
        if (defaultDocumentType != null) {
            switch (defaultDocumentType) {
                case Document.TYPE_TEACHING_STATE:
                    spinnerDocumentType.setSelection(1); // État d'enseignement
                    break;
                case Document.TYPE_COURSE_MATERIAL:
                    spinnerDocumentType.setSelection(2); // Support de cours
                    break;
                case Document.TYPE_OTHER:
                    spinnerDocumentType.setSelection(3); // Autre
                    break;
            }
        }
    }

    private void setupClickListeners() {
        // Close button
        btnClose.setOnClickListener(v -> dismiss());

        // Cancel button
        btnCancel.setOnClickListener(v -> dismiss());

        // Select file button
        btnSelectFile.setOnClickListener(v -> openFilePicker());

        // Upload button
        btnUpload.setOnClickListener(v -> uploadDocument());
    }

    private void openFilePicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);

        // Allow specific file types
        String[] mimeTypes = {
                "application/pdf",
                "image/*",
                "application/msword",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.ms-excel",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "text/plain"
        };
        intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes);

        startActivityForResult(Intent.createChooser(intent, "Sélectionner un fichier"), FILE_PICKER_REQUEST);
    }

    private void uploadDocument() {
        String documentName = etDocumentName.getText() != null ? etDocumentName.getText().toString().trim() : "";
        String documentType = spinnerDocumentType.getSelectedItem().toString();

        // Validation
        if (documentName.isEmpty()) {
            etDocumentName.setError("Nom du document requis");
            etDocumentName.requestFocus();
            return;
        }

        if (spinnerDocumentType.getSelectedItemPosition() == 0) {
            // You can show an error message for spinner
            tvSelectedFile.setText("Veuillez sélectionner un type de document");
            tvSelectedFile.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
            return;
        }

        if (selectedFileUri == null) {
            tvSelectedFile.setText("Veuillez sélectionner un fichier");
            tvSelectedFile.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
            return;
        }

        // Disable upload button to prevent double submission
        btnUpload.setEnabled(false);
        btnUpload.setText("Téléchargement...");

        // Call listener
        if (listener != null) {
            listener.onDocumentAdded(documentName, documentType, selectedFileUri);
        }

        dismiss();
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == FILE_PICKER_REQUEST && resultCode == Activity.RESULT_OK && data != null) {
            selectedFileUri = data.getData();
            if (selectedFileUri != null) {
                String fileName = getFileName(selectedFileUri);
                tvSelectedFile.setText(fileName);
                tvSelectedFile.setTextColor(getResources().getColor(R.color.green_primary));

                // Auto-fill document name if empty
                if (etDocumentName.getText() == null || etDocumentName.getText().toString().trim().isEmpty()) {
                    String nameWithoutExtension = removeFileExtension(fileName);
                    etDocumentName.setText(nameWithoutExtension);
                }
            }
        }
    }

    private String getFileName(Uri uri) {
        String path = uri.getPath();
        if (path != null) {
            return path.substring(path.lastIndexOf('/') + 1);
        }
        return "Fichier sélectionné";
    }

    private String removeFileExtension(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex > 0) {
            return fileName.substring(0, dotIndex);
        }
        return fileName;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        // Reset upload button state if dialog is destroyed
        if (btnUpload != null) {
            btnUpload.setEnabled(true);
            btnUpload.setText("Télécharger");
        }
    }
}