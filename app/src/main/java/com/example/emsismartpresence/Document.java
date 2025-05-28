package com.example.emsismartpresence;

import android.annotation.SuppressLint;

import androidx.annotation.NonNull;

import com.google.firebase.Timestamp;

import java.io.Serializable;
import java.util.Objects;

public class Document implements Serializable {

    // Document type constants
    private String filePath;
    public static final String TYPE_TEACHING_STATE = "teaching_state";
    public static final String TYPE_COURSE_MATERIAL = "course_material";
    public static final String TYPE_OTHER = "other";

    // File type constants
    public static final String FILE_TYPE_PDF = "application/pdf";
    public static final String FILE_TYPE_TEXT = "text/plain";

    // Fields
    private String id;
    private String name;
    private String type;
    private String url;
    private String uploadedBy;
    private Timestamp uploadDate;
    private String fileType;
    private long fileSize;
    private String description;
    private boolean isPublic;
    private int downloadCount;
    private Timestamp lastModified;
    private String thumbnailUrl;
    private String originalFileName;
    private long downloadId; // Track the download ID at class level
    private String status = ""; // Add this field
    private int progress = 0;

    // Required empty constructor for Firestore
    public Document() {
        this.downloadCount = 0;
        this.isPublic = false;
        this.uploadDate = Timestamp.now();
        this.lastModified = Timestamp.now();
    }

    // Full constructor
    public Document(String id, String name, String type, String url, String uploadedBy,
                    Timestamp uploadDate, String fileType, long fileSize) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.url = url;
        this.uploadedBy = uploadedBy;
        this.uploadDate = uploadDate;
        this.fileType = fileType;
        this.fileSize = fileSize;
        this.downloadCount = 0;
        this.isPublic = false;
        this.lastModified = uploadDate;
    }

    // Builder pattern constructor
    public Document(Builder builder) {
        this.id = builder.id;
        this.filePath = builder.filePath; // <-- Add this

        this.name = builder.name;
        this.type = builder.type;
        this.url = builder.url;
        this.uploadedBy = builder.uploadedBy;
        this.uploadDate = builder.uploadDate;
        this.fileType = builder.fileType;
        this.fileSize = builder.fileSize;
        this.description = builder.description;
        this.isPublic = builder.isPublic;
        this.downloadCount = builder.downloadCount;
        this.lastModified = builder.lastModified;
        this.thumbnailUrl = builder.thumbnailUrl;
        this.originalFileName = builder.originalFileName;
    }

    public int getProgress() {
        return progress;
    }

    public void setProgress(int progress) {
        this.progress = progress;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    // Getters and Setters
    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
        this.lastModified = Timestamp.now();
    }

    public String getType() {
        return type;
    }

    public String getUrl() {
        return url;
    }

    public Timestamp getUploadDate() {
        return uploadDate;
    }

    public String getFileType() {
        return fileType;
    }

    public long getFileSize() {
        return fileSize;
    }

    public String getDescription() {
        return description;
    }

    public int getDownloadCount() {
        return downloadCount;
    }

    public String getOriginalFileName() {
        return originalFileName;
    }

    // Utility methods
    @SuppressLint("DefaultLocale")
    public String getFormattedFileSize() {
        if (fileSize < 1024) {
            return fileSize + " B";
        } else if (fileSize < 1024 * 1024) {
            return String.format("%.1f KB", fileSize / 1024.0);
        } else if (fileSize < 1024 * 1024 * 1024) {
            return String.format("%.1f MB", fileSize / (1024.0 * 1024.0));
        } else {
            return String.format("%.1f GB", fileSize / (1024.0 * 1024.0 * 1024.0));
        }
    }

    public String getFileExtension() {
        if (originalFileName != null && originalFileName.contains(".")) {
            return originalFileName.substring(originalFileName.lastIndexOf(".") + 1).toLowerCase();
        } else if (name != null && name.contains(".")) {
            return name.substring(name.lastIndexOf(".") + 1).toLowerCase();
        }
        return "";
    }

    public boolean isPdf() {
        return FILE_TYPE_PDF.equals(fileType);
    }

    public boolean isImage() {
        return fileType != null && fileType.startsWith("image/");
    }

    public boolean isWord() {
        return fileType != null && (fileType.contains("word") || fileType.contains("document"));
    }

    public boolean isExcel() {
        return fileType != null && (fileType.contains("excel") || fileType.contains("spreadsheet"));
    }

    public boolean isText() {
        return FILE_TYPE_TEXT.equals(fileType);
    }

    public String getDisplayType() {
        switch (type) {
            case TYPE_TEACHING_STATE:
                return "État d'enseignement";
            case TYPE_COURSE_MATERIAL:
                return "Support de cours";
            case TYPE_OTHER:
                return "Autre";
            default:
                return "Document";
        }
    }

    public void incrementDownloadCount() {
        this.downloadCount++;
        this.lastModified = Timestamp.now();
    }

    public boolean isRecentlyUploaded() {
        if (uploadDate == null) return false;

        long currentTime = System.currentTimeMillis();
        long uploadTime = uploadDate.toDate().getTime();
        long dayInMillis = 24 * 60 * 60 * 1000; // 24 hours

        return (currentTime - uploadTime) < dayInMillis;
    }

    // Builder pattern
    public static class Builder {
        private String id;
        private String name;
        private String type;
        private String url;
        private String uploadedBy;
        private Timestamp uploadDate;
        private String fileType;
        private long fileSize;
        private String description;
        private boolean isPublic = false;
        private int downloadCount = 0;
        private Timestamp lastModified;
        private String thumbnailUrl;
        private String originalFileName;
        private String filePath;

        public Builder setName(String name) {
            this.name = name;
            return this;
        }

        public Builder setType(String type) {
            this.type = type;
            return this;
        }

        public Builder setUrl(String url) {
            this.url = url;
            return this;
        }

        public Builder setUploadedBy(String uploadedBy) {
            this.uploadedBy = uploadedBy;
            return this;
        }

        public Builder setFileType(String fileType) {
            this.fileType = fileType;
            return this;
        }

        public Builder setFileSize(long fileSize) {
            this.fileSize = fileSize;
            return this;
        }

        public Document build() {
            if (uploadDate == null) {
                uploadDate = Timestamp.now();
            }
            if (lastModified == null) {
                lastModified = uploadDate;
            }
            Document document = new Document(this);
            document.setFilePath(this.filePath); // <-- Set filePath
            return document;
        }
    }

    // Equals and HashCode
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Document document = (Document) o;
        return Objects.equals(id, document.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    // ToString
    @NonNull
    @Override
    public String toString() {
        return "Document{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", type='" + type + '\'' +
                ", fileType='" + fileType + '\'' +
                ", fileSize=" + fileSize +
                ", uploadDate=" + uploadDate +
                '}';
    }

}