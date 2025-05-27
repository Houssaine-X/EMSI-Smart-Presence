package com.example.emsismartpresence;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class SignIn extends AppCompatActivity {

    private EditText etEmail, etPassword;
    private FirebaseAuth mAuth;
    private final String validEMail = "user@example.com";
    private final String validPassword = "123456";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_signin);

        // Récupération des éléments UI
        mAuth = FirebaseAuth.getInstance();
        etEmail = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        Button btnLogin = findViewById(R.id.btn_login);
        TextView tvSignupLink = findViewById(R.id.tv_signup_link);

        // Set up the button click listener here, in onCreate
        btnLogin.setOnClickListener(v -> authenticateUser());

        // Optional: Set up the signup link if needed
        tvSignupLink.setOnClickListener(v -> {
            // Navigate to signup activity if needed
            Intent intent = new Intent(SignIn.this, SignUp.class);
            startActivity(intent);
        });
    }

    // Then leave this method as is
    private void authenticateUser() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        // Vérification des champs vides
        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(SignIn.this, "Veuillez remplir tous les champs", Toast.LENGTH_SHORT).show();
            return;
        }
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            String uid = currentUser.getUid();
            // Now you have the UID
        }

        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser firebaseUser = mAuth.getCurrentUser();

                        if (firebaseUser != null && firebaseUser.isEmailVerified()) {
                            // Proceed to fetch UID, Firestore data, etc.
                            String uid = firebaseUser.getUid();
                            FirebaseFirestore db = FirebaseFirestore.getInstance();

                            db.collection("users").document(uid).get()
                                    .addOnSuccessListener(documentSnapshot -> {
                                        String fullName = documentSnapshot.getString("name");
                                        Toast.makeText(SignIn.this, "Bienvenue " + fullName, Toast.LENGTH_SHORT).show();

                                        Intent intent = new Intent(SignIn.this, Home.class);
                                        intent.putExtra("fullName", fullName);
                                        startActivity(intent);
                                        finish();
                                    });
                        } else {
                            Toast.makeText(SignIn.this, "Veuillez vérifier votre email avant de vous connecter.", Toast.LENGTH_LONG).show();
                            mAuth.signOut(); // sign out if email is not verified
                        }
                    } else {
                        Toast.makeText(SignIn.this, "Email ou mot de passe incorrect", Toast.LENGTH_SHORT).show();
                    }
                });

    }

}


