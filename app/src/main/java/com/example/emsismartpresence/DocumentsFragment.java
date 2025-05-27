package com.example.emsismartpresence;

import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.tabs.TabLayoutMediator;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public class DocumentsFragment extends Fragment {

    private TabLayout tabLayout;
    private ViewPager2 viewPager;
    private FloatingActionButton fabUploadDocument;
    private FirebaseFirestore db;
    private FirebaseStorage storage;
    private FirebaseAuth auth;
    private String currentTabType;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        db = FirebaseFirestore.getInstance();
        storage = FirebaseStorage.getInstance();
        auth = FirebaseAuth.getInstance();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.layout_documents, container, false);

        tabLayout = view.findViewById(R.id.tab_layout);
        viewPager = view.findViewById(R.id.view_pager);
        fabUploadDocument = view.findViewById(R.id.fab_upload_document);

        setupViewPager();
        setupFab();

        return view;
    }

    private void setupViewPager() {
        DocumentPagerAdapter adapter = new DocumentPagerAdapter(requireActivity());
        viewPager.setAdapter(adapter);

        // Connect TabLayout with ViewPager2
        new TabLayoutMediator(tabLayout, viewPager, (tab, position) -> {
            switch (position) {
                case 0:
                    tab.setText("États d'enseignement");
                    currentTabType = Document.TYPE_TEACHING_STATE;
                    break;
                case 1:
                    tab.setText("Supports de cours");
                    currentTabType = Document.TYPE_COURSE_MATERIAL;
                    break;
                case 2:
                    tab.setText("Autres");
                    currentTabType = Document.TYPE_OTHER;
                    break;
            }
        }).attach();

        // Set tab change listener to update currentTabType
        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                int position = tab.getPosition();
                switch (position) {
                    case 0:
                        currentTabType = Document.TYPE_TEACHING_STATE;
                        break;
                    case 1:
                        currentTabType = Document.TYPE_COURSE_MATERIAL;
                        break;
                    case 2:
                        currentTabType = Document.TYPE_OTHER;
                        break;
                }
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
    }

    private void setupFab() {
        fabUploadDocument.setOnClickListener(v -> showAddDocumentBottomSheet());
    }

    // REPLACE the old showUploadDialog() with this new method
    private void showAddDocumentBottomSheet() {
        AddDocumentBottomSheet bottomSheet = new AddDocumentBottomSheet();

        // Set the current tab type as default
        bottomSheet.setDefaultDocumentType(currentTabType);

        // Set listener to handle the result
        bottomSheet.setOnDocumentAddedListener(new AddDocumentBottomSheet.OnDocumentAddedListener() {
            @Override
            public void onDocumentAdded(String name, String type, Uri fileUri) {
                uploadDocumentToFirebase(name, type, fileUri);
            }
        });

        bottomSheet.show(getParentFragmentManager(), "add_document");
    }

    // REPLACE the old uploadFile() method with this
    private void uploadDocumentToFirebase(String documentName, String documentType, Uri fileUri) {
        // Show loading toast
        Toast.makeText(requireContext(), "Téléchargement en cours...", Toast.LENGTH_SHORT).show();

        // Upload file to Firebase Storage
        String userId = Objects.requireNonNull(auth.getCurrentUser()).getUid();
        String fileName = UUID.randomUUID().toString();

        // Create storage reference
        StorageReference storageRef = storage.getReference().child("documents")
                .child(userId)
                .child(fileName);

        // Upload file
        storageRef.putFile(fileUri)
                .addOnSuccessListener(taskSnapshot -> {
                    // Get download URL
                    storageRef.getDownloadUrl().addOnSuccessListener(uri -> {
                        // Create document in Firestore
                        String documentId = db.collection("documents").document().getId();

                        Map<String, Object> documentData = new HashMap<>();
                        documentData.put("id", documentId);
                        documentData.put("name", documentName);
                        documentData.put("type", convertTypeToFirebaseType(documentType));
                        documentData.put("url", uri.toString());
                        documentData.put("uploadedBy", userId);
                        documentData.put("uploadDate", Timestamp.now());
                        documentData.put("fileType", requireActivity().getContentResolver().getType(fileUri));
                        documentData.put("fileSize", getFileSizeFromUri(fileUri));

                        db.collection("documents").document(documentId)
                                .set(documentData)
                                .addOnSuccessListener(aVoid -> {
                                    Toast.makeText(requireContext(), "Document téléchargé avec succès", Toast.LENGTH_SHORT).show();

                                    // Refresh the current tab
                                    refreshCurrentTab();
                                })
                                .addOnFailureListener(e -> {
                                    Toast.makeText(requireContext(), "Erreur lors de l'enregistrement: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                });
                    });
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(requireContext(), "Erreur lors du téléchargement: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    // Helper method to convert spinner selection to Firebase type
    private String convertTypeToFirebaseType(String spinnerType) {
        switch (spinnerType) {
            case "État d'enseignement": // Matches the spinner option EXACTLY
                return Document.TYPE_TEACHING_STATE; // Returns the constant for this category
            case "Support de cours": // Matches the spinner option EXACTLY
                return Document.TYPE_COURSE_MATERIAL; // Returns the constant for this category
            case "Autre": // Matches the spinner option EXACTLY
                return Document.TYPE_OTHER; // Returns the constant for the "Other" category
            default:
                // This default case should ideally not be hit if your spinner covers all types.
                // But as a fallback, it should correctly categorize to 'Other'.
                return Document.TYPE_OTHER;
        }
    }

    private void refreshCurrentTab() {
        // Refresh the current tab by setting it again
        int currentItem = viewPager.getCurrentItem();
        viewPager.setCurrentItem(currentItem, false);

        // Or trigger a refresh in your adapter if you have that method
        // ((DocumentPagerAdapter) viewPager.getAdapter()).refreshTab(currentItem);
    }

    // Keep your existing helper methods
    private long getFileSizeFromUri(Uri uri) {
        long size = 0;
        if (Objects.requireNonNull(uri.getScheme()).equals("content")) {
            try (Cursor cursor = requireActivity().getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE);
                    if (sizeIndex >= 0) {
                        size = cursor.getLong(sizeIndex);
                    }
                }
            }
        }
        return size;
    }

}