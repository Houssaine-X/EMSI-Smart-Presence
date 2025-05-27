package com.example.emsismartpresence;

import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class ChatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_MESSAGE = 0;
    private static final int TYPE_TYPING = 1;

    private final List<ChatMessage> messages;
    private boolean showTyping = false;

    public ChatAdapter(List<ChatMessage> messages) {
        this.messages = messages;
    }

    public void showTypingIndicator() {
        if (!showTyping) {
            showTyping = true;
            notifyItemInserted(messages.size());
        }
    }

    public void hideTypingIndicator() {
        if (showTyping) {
            showTyping = false;
            notifyItemRemoved(messages.size());
        }
    }

    @Override
    public int getItemViewType(int position) {  // Fixed method name
        if (showTyping && position == messages.size()) {
            return TYPE_TYPING;
        }
        return TYPE_MESSAGE;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == TYPE_TYPING) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_typing_indicator, parent, false);
            return new TypingViewHolder(view);
        } else {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_chat_message, parent, false);
            return new ChatViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (holder instanceof ChatViewHolder) {
            ChatMessage msg = messages.get(position);
            ChatViewHolder chatHolder = (ChatViewHolder) holder;
            chatHolder.messageText.setText(msg.message);

            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) chatHolder.messageText.getLayoutParams();

            if (msg.isUser) {
                // User message styling
                chatHolder.messageText.setBackgroundResource(R.drawable.bg_user_message);
                chatHolder.messageText.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), android.R.color.white));
                lp.gravity = Gravity.END;
                lp.setMarginEnd(0);
                lp.setMarginStart(48);
            } else {
                // AI message styling
                chatHolder.messageText.setBackgroundResource(R.drawable.bg_ai_message);
                chatHolder.messageText.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), android.R.color.black));
                lp.gravity = Gravity.START;
                lp.setMarginStart(0);
                lp.setMarginEnd(48);
            }

            chatHolder.messageText.setLayoutParams(lp);
        } else if (holder instanceof TypingViewHolder) {
            TypingViewHolder typingHolder = (TypingViewHolder) holder;
            typingHolder.startAnimation();
        }
    }

    @Override
    public int getItemCount() {
        return messages.size() + (showTyping ? 1 : 0);
    }

    static class ChatViewHolder extends RecyclerView.ViewHolder {
        final TextView messageText;

        ChatViewHolder(View itemView) {
            super(itemView);
            messageText = itemView.findViewById(R.id.messageText);

            if (messageText.getLayoutParams() == null) {
                messageText.setLayoutParams(new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT
                ));
            }
        }
    }

    static class TypingViewHolder extends RecyclerView.ViewHolder {
        final TextView dot1, dot2, dot3;

        TypingViewHolder(View itemView) {
            super(itemView);
            dot1 = itemView.findViewById(R.id.dot1);
            dot2 = itemView.findViewById(R.id.dot2);
            dot3 = itemView.findViewById(R.id.dot3);
        }

        void startAnimation() {
            Animation animation1 = AnimationUtils.loadAnimation(itemView.getContext(), R.anim.typing_animation);
            Animation animation2 = AnimationUtils.loadAnimation(itemView.getContext(), R.anim.typing_animation);
            Animation animation3 = AnimationUtils.loadAnimation(itemView.getContext(), R.anim.typing_animation);

            animation2.setStartOffset(200);
            animation3.setStartOffset(400);

            dot1.startAnimation(animation1);
            dot2.startAnimation(animation2);
            dot3.startAnimation(animation3);
        }
    }
}