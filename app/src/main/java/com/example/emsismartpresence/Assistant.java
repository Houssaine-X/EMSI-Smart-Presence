package com.example.emsismartpresence;

import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.ai.client.generativeai.GenerativeModel;
import com.google.ai.client.generativeai.java.GenerativeModelFutures;
import com.google.ai.client.generativeai.type.Content;
import com.google.ai.client.generativeai.type.GenerateContentResponse;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class Assistant extends AppCompatActivity {

    private RecyclerView chatRecyclerView;
    private TextInputEditText inputEditText;
    private MaterialButton sendButton;

    private List<ChatMessage> messages;
    private ChatAdapter adapter;

    private GenerativeModelFutures model;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_assistant);

        // Initialize Gemini Flash (free tier)
        GenerativeModel generativeModel = new GenerativeModel(
                "gemini-1.5-flash",
                "AIzaSyDur9qEJLsktt86eTO4LyIxVeizPK-Z2n4"  // ← replace with your key
        );
        model = GenerativeModelFutures.from(generativeModel);

        chatRecyclerView = findViewById(R.id.chatRecyclerView);
        inputEditText = findViewById(R.id.inputEditText);
        sendButton = findViewById(R.id.sendButton);

        messages = new ArrayList<>();
        adapter = new ChatAdapter(messages);

        // RecyclerView setup
        chatRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        chatRecyclerView.setAdapter(adapter);

        // Optional: scroll when keyboard opens, but guard against invalid index
        chatRecyclerView.addOnLayoutChangeListener((
                v, left, top, right, bottom,
                oldLeft, oldTop, oldRight, oldBottom
        ) -> {
            if (bottom < oldBottom) {
                chatRecyclerView.postDelayed(() -> {
                    int last = adapter.getItemCount() - 1;
                    if (last >= 0) {
                        chatRecyclerView.smoothScrollToPosition(last);
                    }
                }, 100);
            }
        });

        sendButton.setOnClickListener(v -> {
            String userInput = Objects.requireNonNull(inputEditText.getText()).toString().trim();
            if (!userInput.isEmpty()) {
                addMessage(userInput, true);
                inputEditText.setText("");
                sendMessageToGemini(userInput);
            }
        });
    }

    private void addMessage(String message, boolean isUser) {
        runOnUiThread(() -> {
            messages.add(new ChatMessage(message, isUser));
            int newIndex = messages.size() - 1;
            adapter.notifyItemInserted(newIndex);

            // Scroll to bottom
            chatRecyclerView.postDelayed(() -> {
                if (newIndex < adapter.getItemCount()) {
                    chatRecyclerView.smoothScrollToPosition(adapter.getItemCount() - 1);
                }
            }, 100);
        });
    }

    private void sendMessageToGemini(String userMessage) {
        // Show typing indicator
        runOnUiThread(() -> {
            adapter.showTypingIndicator();
            chatRecyclerView.smoothScrollToPosition(adapter.getItemCount() - 1);
            sendButton.setEnabled(false); // Disable send button while processing
        });

        // Build the request using the nested Builder
        Content content = new Content.Builder()
                .addText(userMessage)
                .build();

        ListenableFuture<GenerateContentResponse> future = model.generateContent(content);

        Futures.addCallback(
                future,
                new FutureCallback<GenerateContentResponse>() {
                    @Override
                    public void onSuccess(GenerateContentResponse result) {
                        runOnUiThread(() -> {
                            // Hide typing indicator
                            adapter.hideTypingIndicator();
                            sendButton.setEnabled(true); // Re-enable send button

                            String reply = result.getText();
                            if (reply == null || reply.isEmpty()) {
                                reply = "No response from AI";
                            }
                            addMessage(reply, false);
                        });
                    }

                    @Override
                    public void onFailure(@NonNull Throwable t) {
                        runOnUiThread(() -> {
                            // Hide typing indicator
                            adapter.hideTypingIndicator();
                            sendButton.setEnabled(true); // Re-enable send button

                            Toast.makeText(Assistant.this,
                                    "Error: " + t.getMessage(),
                                    Toast.LENGTH_LONG).show();
                        });
                    }
                },
                getMainExecutor()
        );
    }
}