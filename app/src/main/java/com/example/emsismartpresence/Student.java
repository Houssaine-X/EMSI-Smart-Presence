package com.example.emsismartpresence;

import androidx.annotation.NonNull;

public class Student {
    private String id;
    private String name;
    private String email;
    private String studentNumber;
    private boolean present;

    public Student() {
        // Default constructor required for Firestore
    }

    public Student(String id, String name, String email, String studentNumber) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.studentNumber = studentNumber;
        this.present = false;
    }

    // Getters and Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getStudentNumber() {
        return studentNumber;
    }

    public void setStudentNumber(String studentNumber) {
        this.studentNumber = studentNumber;
    }

    public boolean isPresent() {
        return present;
    }

    public void setPresent(boolean present) {
        this.present = present;
    }

    @NonNull
    @Override
    public String toString() {
        return "Student{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", email='" + email + '\'' +
                ", studentNumber='" + studentNumber + '\'' +
                ", present=" + present +
                '}';
    }
}