package com.example.emsismartpresence;

import android.content.Context;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.BackgroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class DocumentAdapter extends RecyclerView.Adapter<DocumentAdapter.DocumentViewHolder> {

    private final List<Document> documents;
    private final List<Document> originalDocuments; // Keep original list for filtering
    private final OnDocumentClickListener listener;
    private String searchQuery = "";

    public interface OnDocumentClickListener {
        void onDocumentClick(Document document);

        void onDocumentLongClick(Document document);

        void onMoreOptionsClick(Document document, View view);

    }

    public DocumentAdapter(List<Document> documents, OnDocumentClickListener listener) {
        this.documents = new ArrayList<>(documents);
        this.originalDocuments = new ArrayList<>(documents);
        this.listener = listener;
    }

    // Method to update the entire document list
    public void setDocuments(List<Document> newDocuments) {
        List<Document> oldList = new ArrayList<>(this.documents);

        this.documents.clear();
        this.originalDocuments.clear();

        this.documents.addAll(newDocuments);
        this.originalDocuments.addAll(newDocuments);

        // Use DiffUtil for better performance
        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DocumentDiffCallback(oldList, this.documents));
        diffResult.dispatchUpdatesTo(this);
    }

    // Method to add a single document
    public void addDocument(Document document) {
        this.documents.add(0, document); // Add to beginning
        this.originalDocuments.add(0, document);
        notifyItemInserted(0);
    }

    // Method to remove a document
    public void removeDocument(Document document) {
        int position = documents.indexOf(document);
        if (position != -1) {
            documents.remove(position);
            originalDocuments.remove(document);
            notifyItemRemoved(position);
        }
    }

    // Method to update a specific document
    public void updateDocument(Document updatedDocument) {
        for (int i = 0; i < documents.size(); i++) {
            if (documents.get(i).getId().equals(updatedDocument.getId())) {
                documents.set(i, updatedDocument);
                notifyItemChanged(i);
                break;
            }
        }

        // Also update in original list
        for (int i = 0; i < originalDocuments.size(); i++) {
            if (originalDocuments.get(i).getId().equals(updatedDocument.getId())) {
                originalDocuments.set(i, updatedDocument);
                break;
            }
        }
    }

    // Method to filter documents
    public void filter(String query) {
        this.searchQuery = query.toLowerCase().trim();
        documents.clear();

        if (searchQuery.isEmpty()) {
            documents.addAll(originalDocuments);
        } else {
            for (Document document : originalDocuments) {
                if (matchesSearchQuery(document, searchQuery)) {
                    documents.add(document);
                }
            }
        }
        notifyDataSetChanged();
    }

    private boolean matchesSearchQuery(Document document, String query) {
        return document.getName().toLowerCase().contains(query) ||
                document.getDisplayType().toLowerCase().contains(query) ||
                (document.getDescription() != null && document.getDescription().toLowerCase().contains(query)) ||
                (document.getOriginalFileName() != null && document.getOriginalFileName().toLowerCase().contains(query)) ||
                document.getFileExtension().toLowerCase().contains(query);
    }

    // Method to clear filter
    public void clearFilter() {
        this.searchQuery = "";
        documents.clear();
        documents.addAll(originalDocuments);
        notifyDataSetChanged();
    }

    // Method to sort documents
    public void sortDocuments(SortType sortType) {
        switch (sortType) {
            case NAME_ASC:
                documents.sort((d1, d2) -> d1.getName().compareToIgnoreCase(d2.getName()));
                break;
            case NAME_DESC:
                documents.sort((d1, d2) -> d2.getName().compareToIgnoreCase(d1.getName()));
                break;
            case DATE_ASC:
                documents.sort((d1, d2) -> d1.getUploadDate().compareTo(d2.getUploadDate()));
                break;
            case DATE_DESC:
                documents.sort((d1, d2) -> d2.getUploadDate().compareTo(d1.getUploadDate()));
                break;
            case SIZE_ASC:
                documents.sort((d1, d2) -> Long.compare(d1.getFileSize(), d2.getFileSize()));
                break;
            case SIZE_DESC:
                documents.sort((d1, d2) -> Long.compare(d2.getFileSize(), d1.getFileSize()));
                break;
            case TYPE:
                documents.sort((d1, d2) -> d1.getType().compareToIgnoreCase(d2.getType()));
                break;
        }
        notifyDataSetChanged();
    }

    public enum SortType {
        NAME_ASC, NAME_DESC, DATE_ASC, DATE_DESC, SIZE_ASC, SIZE_DESC, TYPE
    }

    // Method to check if list is empty
    public boolean isEmpty() {
        return documents.isEmpty();
    }

    // Method to get document count
    public int getDocumentCount() {
        return documents.size();
    }

    @NonNull
    @Override
    public DocumentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        Context context = parent.getContext();
        View view = LayoutInflater.from(context).inflate(R.layout.item_document, parent, false);

        return new DocumentViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull DocumentViewHolder holder, int position) {
        Document document = documents.get(position);
        holder.bind(document);
    }

    @Override
    public void onBindViewHolder(@NonNull DocumentViewHolder holder, int position, @NonNull List<Object> payloads) {
        if (payloads.isEmpty()) {
            super.onBindViewHolder(holder, position, payloads);
        } else {
            for (Object payload : payloads) {
                if (payload instanceof ProgressPayload) {
                    holder.updateProgress((ProgressPayload) payload);
                }
            }
        }
    }

    @Override
    public int getItemCount() {
        return documents.size();
    }

    // ViewHolder class
    class DocumentViewHolder extends RecyclerView.ViewHolder {
        private TextView tvDocumentName;
        private TextView tvDocumentType;
        private TextView tvUploadDate;
        private TextView tvFileSize;
        private TextView tvDescription;
        private TextView tvRecentBadge;
        private TextView tvDownloadCount;
        private TextView tvStatus;
        private ImageView ivDocumentIcon;
        private ImageView ivDownloadIcon;
        private ImageView ivMoreOptions;
        private ProgressBar progressBar;
        private View separatorDownloads;
        private final View itemView;

        public DocumentViewHolder(@NonNull View itemView) {
            super(itemView);
            this.itemView = itemView;
            initViews();
            setupClickListeners();
        }

        private void initViews() {
            tvDocumentName = itemView.findViewById(R.id.tv_document_name);
            tvDocumentType = itemView.findViewById(R.id.tv_document_type);
            tvUploadDate = itemView.findViewById(R.id.tv_upload_date);
            tvFileSize = itemView.findViewById(R.id.tv_file_size);
            tvDescription = itemView.findViewById(R.id.tv_description);
            tvRecentBadge = itemView.findViewById(R.id.tv_recent_badge);
            tvDownloadCount = itemView.findViewById(R.id.tv_download_count);
            tvStatus = itemView.findViewById(R.id.tv_status);
            ivDocumentIcon = itemView.findViewById(R.id.iv_document_icon);
            ivDownloadIcon = itemView.findViewById(R.id.iv_download_icon);
            ivMoreOptions = itemView.findViewById(R.id.iv_more_options);
            progressBar = itemView.findViewById(R.id.progress_bar);
            separatorDownloads = itemView.findViewById(R.id.separator_downloads);
        }

        private void setupClickListeners() {
            itemView.setOnClickListener(v -> {
                int position = getAdapterPosition();
                if (position != RecyclerView.NO_POSITION && listener != null) {
                    listener.onDocumentClick(documents.get(position));
                }
            });

            itemView.setOnLongClickListener(v -> {
                int position = getAdapterPosition();
                if (position != RecyclerView.NO_POSITION && listener != null) {
                    listener.onDocumentLongClick(documents.get(position));
                    return true;
                }
                return false;
            });

            ivMoreOptions.setOnClickListener(v -> {
                int position = getAdapterPosition();
                if (position != RecyclerView.NO_POSITION && listener != null) {
                    listener.onMoreOptionsClick(documents.get(position), v);
                }
            });
        }

        public void bind(Document document) {
            // Document name with search highlighting
            if (!searchQuery.isEmpty()) {
                tvDocumentName.setText(highlightSearchTerm(document.getName(), searchQuery));
            } else {
                tvDocumentName.setText(document.getName());
            }

            // Document type
            tvDocumentType.setText(document.getDisplayType());

            // Upload date
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            if (document.getUploadDate() != null) {
                tvUploadDate.setText(sdf.format(document.getUploadDate().toDate()));
            } else {
                tvUploadDate.setText("Date inconnue");
            }

            // File size
            tvFileSize.setText(document.getFormattedFileSize());

            // Description (show if available)
            if (document.getDescription() != null && !document.getDescription().trim().isEmpty()) {
                tvDescription.setText(document.getDescription());
                tvDescription.setVisibility(View.VISIBLE);
            } else {
                tvDescription.setVisibility(View.GONE);
            }

            // Recent badge
            if (document.isRecentlyUploaded()) {
                tvRecentBadge.setVisibility(View.VISIBLE);
            } else {
                tvRecentBadge.setVisibility(View.GONE);
            }

            // Download count (show if > 0)
            if (document.getDownloadCount() > 0) {
                tvDownloadCount.setText(document.getDownloadCount() + " téléchargements");
                tvDownloadCount.setVisibility(View.VISIBLE);
                ivDownloadIcon.setVisibility(View.VISIBLE);
                separatorDownloads.setVisibility(View.VISIBLE);
            } else {
                tvDownloadCount.setVisibility(View.GONE);
                ivDownloadIcon.setVisibility(View.GONE);
                separatorDownloads.setVisibility(View.GONE);
            }

            // Set document icon
            setDocumentIcon(document);

            // Handle progress and status - ONLY show if progress > 0 or there's an error
            if (document.getProgress() > 0) {
                progressBar.setVisibility(View.VISIBLE);
                progressBar.setProgress(document.getProgress());
                tvStatus.setVisibility(View.VISIBLE);
                tvStatus.setText(document.getStatus());
            } else if (document.getProgress() == 0 && document.getStatus() != null && !document.getStatus().isEmpty()) {
                // Show error state
                progressBar.setVisibility(View.VISIBLE);
                progressBar.setProgress(0);
                tvStatus.setVisibility(View.VISIBLE);
                tvStatus.setText(document.getStatus());
            } else {
                // Hide progress completely (progress == -1 or no status)
                progressBar.setVisibility(View.GONE);
                tvStatus.setVisibility(View.GONE);
            }

            // Set content description for accessibility
            itemView.setContentDescription(
                    String.format("Document %s, type %s, taille %s, uploadé le %s",
                            document.getName(),
                            document.getDisplayType(),
                            document.getFormattedFileSize(),
                            tvUploadDate.getText()
                    )
            );
        }

        // In DocumentAdapter.DocumentViewHolder
        // In DocumentAdapter.DocumentViewHolder
        public void updateProgress(ProgressPayload payload) {
            if (payload.progress > 0) {
                // Show progress bar and status
                progressBar.setVisibility(View.VISIBLE);
                progressBar.setProgress(payload.progress);
                tvStatus.setVisibility(View.VISIBLE);
                tvStatus.setText(payload.status);
            } else if (payload.progress == 0 && !payload.status.isEmpty()) {
                // Show error state (progress = 0 with error message)
                progressBar.setVisibility(View.VISIBLE);
                progressBar.setProgress(0);
                tvStatus.setVisibility(View.VISIBLE);
                tvStatus.setText(payload.status);
            } else {
                // Hide progress bar and status (progress = -1 or 0 with empty status)
                progressBar.setVisibility(View.GONE);
                tvStatus.setVisibility(View.GONE);
            }
        }

        private SpannableString highlightSearchTerm(String text, String searchTerm) {
            SpannableString spannable = new SpannableString(text);
            String lowerText = text.toLowerCase();
            String lowerSearchTerm = searchTerm.toLowerCase();

            int startIndex = lowerText.indexOf(lowerSearchTerm);
            while (startIndex >= 0) {
                int endIndex = startIndex + searchTerm.length();
                spannable.setSpan(
                        new BackgroundColorSpan(0xFFFFEB3B), // Yellow highlight
                        startIndex,
                        endIndex,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                );
                startIndex = lowerText.indexOf(lowerSearchTerm, endIndex);
            }

            return spannable;
        }

        private void setDocumentIcon(Document document) {
            int iconRes;


            if (document.isPdf()) {
                iconRes = R.drawable.ic_pdf;

            } else if (document.isImage()) {
                iconRes = R.drawable.image;

            } else if (document.isWord()) {
                iconRes = R.drawable.ic_word;

            } else if (document.isExcel()) {
                iconRes = R.drawable.ic_excel;

            } else if (document.isText()) {
                iconRes = R.drawable.text;

            } else {
                iconRes = R.drawable.ic_document;

            }

            ivDocumentIcon.setImageResource(iconRes);
        }
    }

    // DiffUtil callback for better performance
    private static class DocumentDiffCallback extends DiffUtil.Callback {
        private final List<Document> oldList;
        private final List<Document> newList;

        public DocumentDiffCallback(List<Document> oldList, List<Document> newList) {
            this.oldList = oldList;
            this.newList = newList;
        }

        @Override
        public int getOldListSize() {
            return oldList.size();
        }

        @Override
        public int getNewListSize() {
            return newList.size();
        }

        @Override
        public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
            return oldList.get(oldItemPosition).getId().equals(newList.get(newItemPosition).getId());
        }

        @Override
        public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
            Document oldDoc = oldList.get(oldItemPosition);
            Document newDoc = newList.get(newItemPosition);

            return oldDoc.getName().equals(newDoc.getName()) &&
                    oldDoc.getType().equals(newDoc.getType()) &&
                    oldDoc.getFileSize() == newDoc.getFileSize() &&
                    oldDoc.getDownloadCount() == newDoc.getDownloadCount();
        }
    }

    // Progress payload for partial updates
    public static class ProgressPayload {
        public final int progress;
        public final String status;

        public ProgressPayload(int progress, String status) {
            this.progress = progress;
            this.status = status != null ? status : "";
        }
    }

    // Utility methods for external use
    // In DocumentAdapter.java
    public void showProgress(String documentId, int progress, String status) {
        for (int i = 0; i < documents.size(); i++) {
            Document doc = documents.get(i);
            if (doc.getId().equals(documentId)) {
                // State management logic
                if (progress <= 0) {
                    // Use -1 for hidden state, 0 for errors
                    doc.setProgress(status.isEmpty() ? -1 : 0);
                } else {
                    doc.setProgress(Math.min(progress, 100));
                }

                doc.setStatus(status);

                // Also update in originalDocuments to persist the change
                for (Document originalDoc : originalDocuments) {
                    if (originalDoc.getId().equals(documentId)) {
                        originalDoc.setProgress(doc.getProgress());
                        originalDoc.setStatus(status);
                        break;
                    }
                }

                // Partial update with payload
                notifyItemChanged(i, new ProgressPayload(doc.getProgress(), status));
                break;
            }
        }
    }

    public void hideProgress(String documentId) {
        for (int i = 0; i < documents.size(); i++) {
            Document doc = documents.get(i);
            if (doc.getId().equals(documentId)) {
                // Clear the progress and status from the document object
                doc.setProgress(-1);
                doc.setStatus("");

                // Also update in originalDocuments to persist the change
                for (Document originalDoc : originalDocuments) {
                    if (originalDoc.getId().equals(documentId)) {
                        originalDoc.setProgress(-1);
                        originalDoc.setStatus("");
                        break;
                    }
                }

                // Partial update with payload
                notifyItemChanged(i, new ProgressPayload(-1, ""));
                break;
            }
        }
    }

    // Method to get filtered documents count
    public int getFilteredCount() {
        return documents.size();
    }

    public int getTotalCount() {
        return originalDocuments.size();
    }

}