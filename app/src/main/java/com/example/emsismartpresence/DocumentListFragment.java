package com.example.emsismartpresence;

import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.PopupMenu;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class DocumentListFragment extends Fragment implements DocumentAdapter.OnDocumentClickListener {

    private static final String ARG_DOCUMENT_TYPE = "document_type";
    private DownloadManager downloadManager;

    private String documentType;
    private RecyclerView recyclerView;
    private TextView tvEmptyState;
    private DocumentAdapter adapter;
    private final List<Document> allDocuments = new ArrayList<>();
    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private String currentSearchQuery = "";

    private final Handler progressHandler = new Handler(Looper.getMainLooper());
    private Runnable progressRunnable;
    private boolean isDownloadActive = false;
    private String currentDownloadDocumentId = null;

    public static DocumentListFragment newInstance(String documentType) {
        DocumentListFragment fragment = new DocumentListFragment();
        Bundle args = new Bundle();
        args.putString(ARG_DOCUMENT_TYPE, documentType);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            documentType = getArguments().getString(ARG_DOCUMENT_TYPE);
        }
        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_document_list, container, false);

        recyclerView = view.findViewById(R.id.recycler_view_documents);
        tvEmptyState = view.findViewById(R.id.tv_empty_state);

        setupRecyclerView();
        loadDocuments();

        return view;
    }

    private void setupRecyclerView() {
        adapter = new DocumentAdapter(new ArrayList<>(), this);
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerView.setAdapter(adapter);
    }

    private void loadDocuments() {
        if (auth.getCurrentUser() == null) return;

        String userId = auth.getCurrentUser().getUid();

        db.collection("documents")
                .whereEqualTo("uploadedBy", userId)
                .whereEqualTo("type", documentType)
                .orderBy("uploadDate", Query.Direction.DESCENDING)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        showEmptyState("Erreur lors du chargement");
                        return;
                    }

                    allDocuments.clear();
                    if (value != null) {
                        for (QueryDocumentSnapshot doc : value) {
                            Document document = doc.toObject(Document.class);
                            allDocuments.add(document);
                        }
                    }

                    adapter.setDocuments(allDocuments);

                    if (!currentSearchQuery.isEmpty()) {
                        adapter.filter(currentSearchQuery);
                    }

                    updateUI();
                });
    }

    public void filterDocuments(String query) {
        currentSearchQuery = query.toLowerCase().trim();
        adapter.filter(currentSearchQuery);
        updateUI();
    }

    public void clearFilter() {
        currentSearchQuery = "";
        adapter.clearFilter();
        updateUI();
    }

    public void refreshDocuments() {
        loadDocuments();
    }

    private void updateUI() {
        if (adapter.isEmpty()) {
            if (currentSearchQuery.isEmpty()) {
                showEmptyState("Aucun document disponible");
            } else {
                showEmptyState("Aucun résultat pour \"" + currentSearchQuery + "\"");
            }
        } else {
            hideEmptyState();
        }
    }

    private void showEmptyState(String message) {
        tvEmptyState.setText(message);
        tvEmptyState.setVisibility(View.VISIBLE);
        recyclerView.setVisibility(View.GONE);
    }

    private void hideEmptyState() {
        tvEmptyState.setVisibility(View.GONE);
        recyclerView.setVisibility(View.VISIBLE);
    }

    @Override
    public void onDocumentClick(Document document) {
        openDocument(document);
    }

    @Override
    public void onDocumentLongClick(Document document) {
        showQuickActions(document);
    }

    @Override
    public void onMoreOptionsClick(Document document, View view) {
        showMoreOptionsMenu(document, view);
    }

    private void openDocument(Document document) {
        // Check if the document has a local file path and if the file exists
        if (document.getFilePath() != null && new File(document.getFilePath()).exists()) {
            File file = new File(document.getFilePath());
            Uri fileUri = FileProvider.getUriForFile(requireContext(),
                    requireContext().getPackageName() + ".fileprovider",
                    file);

            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(fileUri, document.getFileType()); // Set data (URI) and MIME type
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); // Grant read permissions to the opening app

            try {
                startActivity(intent);
            } catch (Exception e) {
                // Handle cases where no app can open the file type
                Toast.makeText(getContext(), "No application available to open this file type.", Toast.LENGTH_LONG).show();
                Log.e("DocumentListFragment", "Error opening document", e);
            }
        } else {
            // If the file is not downloaded, prompt the user to download it first
            Toast.makeText(getContext(), "Document not downloaded. Please download it first.", Toast.LENGTH_SHORT).show();
            // Optionally, you could automatically trigger a download here
            // downloadDocument(document);
        }
    }

    private void showQuickActions(Document document) {
        // TODO: Implement bottom sheet or dialog for quick actions (delete, rename, etc.)
    }

    private void showMoreOptionsMenu(Document document, View anchorView) {
        PopupMenu popup = new PopupMenu(getContext(), anchorView);
        popup.getMenuInflater().inflate(R.menu.document_options_menu, popup.getMenu());

        popup.setOnMenuItemClickListener(item -> {
            int itemId = item.getItemId();

            if (itemId == R.id.action_download) {
                downloadDocument(document);
                return true;

            } else if (itemId == R.id.action_share) {
                // Check if file is already downloaded
                if (document.getFilePath() != null && new File(document.getFilePath()).exists()) {
                    shareDocument(getContext(), document);
                } else {
                    // Download first, then share (you might want a callback here)
                    downloadDocument(document);
                    Toast.makeText(getContext(), "Downloading first...", Toast.LENGTH_SHORT).show();
                }
                return true;

            } else if (itemId == R.id.action_delete) {
                showModernDeleteDialog(document);
                return true;
            } else if (itemId == R.id.action_rename) {
                showModernRenameDialog(document);
                return true;
            }

            return false;
        });

        popup.show();
    }

    private void showModernDeleteDialog(Document document) {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_modern_delete, null);

        TextView documentName = dialogView.findViewById(R.id.tv_document_name);
        Button btnCancel = dialogView.findViewById(R.id.btn_cancel);
        Button btnDelete = dialogView.findViewById(R.id.btn_delete);

        documentName.setText(document.getName());

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .setCancelable(true)
                .create();

        // Make dialog background transparent
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.getWindow().setDimAmount(0.7f);
        }

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnDelete.setOnClickListener(v -> {
            deleteDocument(document);
            dialog.dismiss();
        });

        dialog.show();
    }


    private void showModernRenameDialog(Document document) {
        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_modern_rename, null);

        TextView currentName = dialogView.findViewById(R.id.tv_current_name);
        EditText inputNewName = dialogView.findViewById(R.id.et_new_name);
        Button btnCancel = dialogView.findViewById(R.id.btn_cancel);
        Button btnRename = dialogView.findViewById(R.id.btn_rename);

        // Set current document name
        currentName.setText(document.getName());
        inputNewName.setText(document.getName());
        inputNewName.selectAll(); // Select all text for easy editing

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .setCancelable(true)
                .create();

        // Make dialog background transparent
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.getWindow().setDimAmount(0.7f);
            // Show keyboard automatically
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnRename.setOnClickListener(v -> {
            String newName = inputNewName.getText().toString().trim();
            if (!newName.isEmpty()) {
                renameDocument(document, newName);
                dialog.dismiss();
            } else {
                // Show error for empty name
                inputNewName.setError("Le nom ne peut pas être vide");
                inputNewName.requestFocus();
            }
        });

        // Handle Enter key press
        inputNewName.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                btnRename.performClick();
                return true;
            }
            return false;
        });

        dialog.show();

        // Focus on input and show keyboard
        inputNewName.requestFocus();
    }

    private void showDeleteConfirmation(Document document) {
        new AlertDialog.Builder(requireContext())
                .setTitle("Confirmer la suppression")
                .setMessage("Ce document sera définitivement supprimé")
                .setPositiveButton("Supprimer", (d, w) -> deleteDocument(document))
                .setNegativeButton("Annuler", null)
                .show();
    }


    private void downloadDocument(Document document) {
        // Show initial progress
        adapter.showProgress(document.getId(), 1, "Initializing download...");

        File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        String fileName = document.getName() + "." + document.getFileExtension();
        File destinationFile = new File(downloadsDir, fileName);
        document.setFilePath(destinationFile.getAbsolutePath());

        DownloadManager.Request request = new DownloadManager.Request(Uri.parse(document.getUrl()))
                .setTitle(document.getName())
                .setDestinationUri(Uri.fromFile(destinationFile))
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);

        downloadManager = (DownloadManager) requireContext().getSystemService(Context.DOWNLOAD_SERVICE);

        if (downloadManager != null) {
            // Add this class-level field
            long currentDownloadId = downloadManager.enqueue(request);
            currentDownloadDocumentId = document.getId();

            // Start progress monitoring
            startProgressMonitoring(document.getId(), currentDownloadId);

            // Register completion receiver
            registerDownloadReceiver(document.getId(), currentDownloadId);
        }
    }

    private void startProgressMonitoring(String documentId, long downloadId) {
        isDownloadActive = true;

        progressRunnable = new Runnable() {
            @Override
            public void run() {
                if (!isDownloadActive || downloadManager == null) {
                    return;
                }

                DownloadManager.Query query = new DownloadManager.Query();
                query.setFilterById(downloadId);

                try (Cursor cursor = downloadManager.query(query)) {
                    if (cursor != null && cursor.moveToFirst()) {
                        int bytesDownloadedIndex = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR);
                        int bytesTotalIndex = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES);
                        int statusIndex = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);

                        if (bytesDownloadedIndex != -1 && bytesTotalIndex != -1 && statusIndex != -1) {
                            long bytesDownloaded = cursor.getLong(bytesDownloadedIndex);
                            long bytesTotal = cursor.getLong(bytesTotalIndex);
                            int status = cursor.getInt(statusIndex);

                            // Calculate progress
                            int progress; // Minimum 1% to show progress bar
                            String statusText;

                            if (bytesTotal > 0) {
                                progress = Math.max(1, (int) ((bytesDownloaded * 100L) / bytesTotal));
                                statusText = String.format(Locale.getDefault(), "Downloaded %d%%", progress);
                            } else {
                                statusText = "Downloading...";
                                progress = 1;
                            }

                            // Update progress on UI thread
                            requireActivity().runOnUiThread(() -> {
                                if (adapter != null) {
                                    adapter.showProgress(documentId, progress, statusText);
                                }
                            });

                            // Check if download is still active
                            if (status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PENDING) {
                                // Schedule next update
                                progressHandler.postDelayed(this, 500); // Update every 500ms
                            } else {
                                // Download completed or failed, stop monitoring
                                isDownloadActive = false;
                            }
                        } else {
                            // Column indices not found, stop monitoring
                            isDownloadActive = false;
                        }
                    } else {
                        // Cursor is null or empty, stop monitoring
                        isDownloadActive = false;
                    }
                } catch (Exception e) {
                    // Handle query errors
                    Log.e("DownloadProgress", "Error querying download progress", e);
                    isDownloadActive = false;
                    requireActivity().runOnUiThread(() -> {
                        if (adapter != null) {
                            adapter.showProgress(documentId, 0, "Download error");
                        }
                    });
                }
            }
        };

        // Start monitoring with a small delay to let the download start
        progressHandler.postDelayed(progressRunnable, 1000);
    }

    private void registerDownloadReceiver(String documentId, long downloadId) {
        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                long receivedId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
                if (receivedId != downloadId) return;

                // Stop progress monitoring
                isDownloadActive = false;
                if (progressRunnable != null) {
                    progressHandler.removeCallbacks(progressRunnable);
                }

                DownloadManager.Query query = new DownloadManager.Query();
                query.setFilterById(downloadId);

                try (Cursor cursor = downloadManager.query(query)) {
                    if (cursor != null && cursor.moveToFirst()) {
                        int statusIndex = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
                        if (statusIndex == -1) return;

                        int status = cursor.getInt(statusIndex);

                        // Handle completion on UI thread
                        requireActivity().runOnUiThread(() -> {
                            if (adapter != null) {
                                if (status == DownloadManager.STATUS_SUCCESSFUL) {
                                    adapter.showProgress(documentId, 100, "Download complete");

                                    // Hide progress after 3 seconds
                                    progressHandler.postDelayed(() -> {
                                        adapter.hideProgress(documentId);
                                    }, 2000); // 2 seconds
                                } else {
                                    // Get failure reason
                                    int reasonIndex = cursor.getColumnIndex(DownloadManager.COLUMN_REASON);
                                    String error = "Download failed";
                                    if (reasonIndex != -1) {
                                        int reason = cursor.getInt(reasonIndex);
                                        error = getDownloadErrorMessage(reason);
                                    }
                                    adapter.showProgress(documentId, 0, error);

                                    // Hide error after 5 seconds
                                    progressHandler.postDelayed(() -> {
                                        if (adapter != null) {
                                            adapter.hideProgress(documentId);
                                        }
                                    }, 5000);
                                }
                            }
                        });
                    }
                } catch (Exception e) {
                    Log.e("DownloadReceiver", "Error handling download completion", e);
                    // Handle errors
                    requireActivity().runOnUiThread(() -> {
                        if (adapter != null) {
                            adapter.showProgress(documentId, 0, "Download failed");
                        }
                    });
                }

                // Unregister receiver
                try {
                    context.unregisterReceiver(this);
                } catch (IllegalArgumentException e) {
                    // Already unregistered
                    Log.w("DownloadReceiver", "Receiver already unregistered");
                }
            }
        };

        // Register receiver
        ContextCompat.registerReceiver(
                requireContext(),
                receiver,
                new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
                ContextCompat.RECEIVER_NOT_EXPORTED
        );
    }

    private String getDownloadErrorMessage(int reason) {
        switch (reason) {
            case DownloadManager.ERROR_CANNOT_RESUME:
                return "Cannot resume download";
            case DownloadManager.ERROR_DEVICE_NOT_FOUND:
                return "Storage not found";
            case DownloadManager.ERROR_FILE_ALREADY_EXISTS:
                return "File already exists";
            case DownloadManager.ERROR_FILE_ERROR:
                return "File error";
            case DownloadManager.ERROR_HTTP_DATA_ERROR:
                return "Network error";
            case DownloadManager.ERROR_INSUFFICIENT_SPACE:
                return "Insufficient storage";
            case DownloadManager.ERROR_TOO_MANY_REDIRECTS:
                return "Too many redirects";
            case DownloadManager.ERROR_UNHANDLED_HTTP_CODE:
                return "Server error";
            case DownloadManager.ERROR_UNKNOWN:
            default:
                return "Download failed";
        }
    }

    // Add this method to your DocumentAdapter

    // Clean up in onDestroy
    @Override
    public void onDestroy() {
        super.onDestroy();
        isDownloadActive = false;
        if (progressHandler != null && progressRunnable != null) {
            progressHandler.removeCallbacks(progressRunnable);
        }
    }

    // Also clean up when fragment is paused/stopped
    @Override
    public void onPause() {
        super.onPause();
        // Don't stop monitoring completely, but reduce frequency
        // The download should continue in background
    }


    private void shareDocument(Context context, Document document) {
        File file = new File(document.getFilePath());
        if (!file.exists()) {
            Toast.makeText(context, "File not downloaded yet", Toast.LENGTH_SHORT).show();
            return;
        }

        Uri fileUri = FileProvider.getUriForFile(context,
                context.getPackageName() + ".fileprovider",
                file
        );

        Intent shareIntent = new Intent(Intent.ACTION_SEND)
                .setType(document.getFileType())
                .putExtra(Intent.EXTRA_STREAM, fileUri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

        context.startActivity(Intent.createChooser(shareIntent, "Share via"));
    }


    private void deleteDocument(Document document) {
        // 1. First delete from Firestore
        db.collection("documents").document(document.getId())
                .delete()
                .addOnSuccessListener(aVoid -> {
                    // 2. Then delete the actual file from Storage if URL exists
                    if (document.getUrl() != null && !document.getUrl().isEmpty()) {
                        StorageReference fileRef = FirebaseStorage.getInstance().getReferenceFromUrl(document.getUrl());
                        fileRef.delete()
                                .addOnSuccessListener(storageSuccess -> {
                                    handleDeleteSuccess(document);
                                })
                                .addOnFailureListener(storageError -> {
                                    // File deletion failed, but document is already removed from Firestore
                                    Log.w("DELETE", "File deletion failed, but document removed");
                                    handleDeleteSuccess(document);
                                });
                    } else {
                        handleDeleteSuccess(document);
                    }
                })
                .addOnFailureListener(firestoreError -> {
                    Toast.makeText(getContext(),
                            "Échec de la suppression: " + firestoreError.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void handleDeleteSuccess(Document document) {
        // Update UI on main thread
        requireActivity().runOnUiThread(() -> {
            adapter.removeDocument(document);
            allDocuments.remove(document);
            updateUI();
            Toast.makeText(getContext(),
                    "Document supprimé avec succès",
                    Toast.LENGTH_SHORT).show();
        });
    }

    private void renameDocument(Document document, String newName) {
        // Update the document name in Firestore
        db.collection("documents").document(document.getId())
                .update("name", newName)
                .addOnSuccessListener(aVoid -> {
                    // Update successful
                    Toast.makeText(getContext(), "Document renommé avec succès", Toast.LENGTH_SHORT).show();

                    // Update the local document object
                    document.setName(newName);

                    // Refresh the UI to reflect the change (if you have an adapter)
                    if (adapter != null) {
                        adapter.notifyDataSetChanged();
                    }
                    // Alternative: if you know the position, you can use notifyItemChanged(position)
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(getContext(),
                            "Échec du renommage: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                    Log.e("RENAME", "Error renaming document", e);
                });
    }

    public void addDocument(Document document) {
        allDocuments.add(0, document);
        adapter.addDocument(document);
        updateUI();
    }

    public void removeDocument(Document document) {
        allDocuments.remove(document);
        adapter.removeDocument(document);
        updateUI();
    }

    public void updateDocument(Document document) {
        for (int i = 0; i < allDocuments.size(); i++) {
            if (allDocuments.get(i).getId().equals(document.getId())) {
                allDocuments.set(i, document);
                break;
            }
        }
        adapter.updateDocument(document);
        updateUI();
    }

    public void sortDocuments(DocumentAdapter.SortType sortType) {
        adapter.sortDocuments(sortType);
    }

    public int getDocumentCount() {
        return adapter.getDocumentCount();
    }

    public int getFilteredCount() {
        return adapter.getFilteredCount();
    }

    public int getTotalCount() {
        return adapter.getTotalCount();
    }


}
