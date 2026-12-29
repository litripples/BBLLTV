package com.xx.blbl.ui.comments;

import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.text.Spannable;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ImageSpan;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.xx.blbl.R;
import com.xx.blbl.model.video.VideoComment;
import com.xx.blbl.platform.DisplayFormat;
import com.xx.blbl.platform.ImageLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Shared presentation for a preview, a main comment and a complete thread entry. */
final class CommentCard extends RecyclerView.ViewHolder {
    private final ImageView avatar;
    private final TextView name, time, badge, message, info;
    private final GridLayout images;
    private final List<CustomTarget<Bitmap>> emotes = new ArrayList<>();
    private final boolean preview, thread;

    CommentCard(ViewGroup parent, boolean preview, boolean thread) {
        super(LayoutInflater.from(parent.getContext()).inflate(R.layout.cell_video_comment, parent, false));
        this.preview = preview;
        this.thread = thread;
        avatar = itemView.findViewById(R.id.image_avatar);
        name = itemView.findViewById(R.id.text_name);
        time = itemView.findViewById(R.id.comment_time);
        badge = itemView.findViewById(R.id.comment_badge);
        message = itemView.findViewById(R.id.comment_text);
        info = itemView.findViewById(R.id.comment_info);
        images = itemView.findViewById(R.id.comment_images);
        if (preview) {
            itemView.getLayoutParams().width = px(R.dimen.px560);
        }
        if (thread) {
            message.setEllipsize(null);
            itemView.setOnKeyListener(this::scrollLongComment);
        } else {
            itemView.getLayoutParams().height = px(R.dimen.comment_card_height);
        }
    }

    private int px(int id) {
        return itemView.getResources().getDimensionPixelSize(id);
    }

    void bind(VideoComment comment, boolean pinned, boolean reply,
            List<String> pictures, View.OnClickListener click) {
        clear();
        itemView.setOnClickListener(click);
        itemView.setClickable(!thread || !pictures.isEmpty());
        if (thread) {
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) itemView.getLayoutParams();
            params.setMarginStart(px(reply ? R.dimen.px50 : R.dimen.px10));
            itemView.setLayoutParams(params);
        }
        VideoComment.Member author = comment.member;
        if (author == null || TextUtils.isEmpty(author.uname)) name.setText(R.string.comments_author_fallback);
        else name.setText(author.uname);
        String face = author == null ? null : VideoComment.imageUrl(author.avatar);
        if (face == null) ImageLoader.loadDefaultAvatar(avatar);
        else ImageLoader.loadAvatar(face, avatar, true);
        time.setText(comment.ctime > 0 ? DisplayFormat.g(comment.ctime) : "");
        badge.setVisibility(pinned ? View.VISIBLE : View.GONE);

        // Reserve one thumbnail row on cards. The drawer always renders the full thread.
        if (!thread) message.setMaxLines(pictures.isEmpty() ? 4 : 2);
        String text = comment.content == null ? null : comment.content.message;
        if (TextUtils.isEmpty(text)) {
            message.setText(pictures.isEmpty() ? itemView.getResources().getString(R.string.comments_removed)
                    : "");
        } else {
            message.setText(text, TextView.BufferType.SPANNABLE);
            renderEmotes((Spannable) message.getText(), comment.content.emote);
        }
        message.setVisibility(message.length() == 0 ? View.GONE : View.VISIBLE);
        List<String> meta = new ArrayList<>();
        meta.add(itemView.getResources().getString(R.string.comments_likes, DisplayFormat.f(comment.like)));
        if (!reply) {
            meta.add(itemView.getResources().getString(R.string.comments_replies,
                    DisplayFormat.f(comment.replyCount())));
        }
        if (!pictures.isEmpty()) {
            // Horizontal previews stay compact. All photos remain accessible in the thread.
            int count = preview ? Math.min(3, pictures.size()) : pictures.size();
            int columns = thread ? Math.min(3, count) : count;
            images.setColumnCount(columns);
            int width = itemView.getResources().getDisplayMetrics().widthPixels;
            int gap = px(R.dimen.px10);
            int padding = itemView.getPaddingLeft() + itemView.getPaddingRight();
            int available;
            if (preview) available = itemView.getLayoutParams().width - padding;
            else if (thread) available = width / 2 - px(R.dimen.px160);
            else available = width - 2 * (px(R.dimen.px122) + 2 * gap) - padding;
            int maxSide = thread ? px(count == 1 ? R.dimen.px320 : R.dimen.px190)
                    : px(R.dimen.px100);
            int side = Math.min(maxSide, Math.max(1, (available - (columns - 1) * gap) / columns));
            images.setVisibility(View.VISIBLE);
            for (int i = 0; i < count; i++) {
                ImageView image = new ImageView(itemView.getContext());
                image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                GridLayout.LayoutParams params = new GridLayout.LayoutParams();
                params.width = params.height = side;
                params.setMargins(i % columns == 0 ? 0 : gap, gap, 0, 0);
                images.addView(image, params);
                loadPicture(pictures.get(i), image);
            }
            if (thread) meta.add(itemView.getResources().getString(R.string.comments_view_pictures));
            else if (pictures.size() > 1) meta.add(itemView.getResources().getString(
                    R.string.comments_pictures, pictures.size()));
        }
        info.setText(TextUtils.join("　·　", meta));
    }

    private void loadPicture(String url, ImageView image) {
        Glide.with(image).load(ImageLoader.commentRequest(url))
                .placeholder(R.mipmap.default_video).error(R.mipmap.net_error).centerCrop().into(image);
    }

    // Keep text tokens intact if an emote is absent or fails to download.
    private void renderEmotes(Spannable text, Map<String, VideoComment.Emote> definitions) {
        if (definitions == null) return;
        int size = Math.round(message.getTextSize() * 1.12f);
        String raw = text.toString();
        for (Map.Entry<String, VideoComment.Emote> entry : definitions.entrySet()) {
            String token = entry.getKey();
            if (TextUtils.isEmpty(token) || !raw.contains(token) || entry.getValue() == null) continue;
            String url = VideoComment.imageUrl(entry.getValue().url);
            if (url == null) continue;
            CustomTarget<Bitmap> target = new CustomTarget<Bitmap>(size, size) {
                @Override public void onResourceReady(Bitmap bitmap, Transition<? super Bitmap> transition) {
                    if (message.getText() != text) return;
                    for (int start = raw.indexOf(token); start >= 0;
                            start = raw.indexOf(token, start + token.length())) {
                        Drawable icon = new BitmapDrawable(message.getResources(), bitmap);
                        icon.setBounds(0, 0, size, size);
                        text.setSpan(new ImageSpan(icon, ImageSpan.ALIGN_BASELINE), start,
                                start + token.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                }
                @Override public void onLoadCleared(Drawable placeholder) {
                    if (message.getText() == text) message.setText(raw);
                }
            };
            emotes.add(target);
            Glide.with(message).asBitmap().load(ImageLoader.commentRequest(url)).into(target);
        }
    }

    void clear() {
        message.setText(null);
        for (CustomTarget<Bitmap> target : emotes) Glide.with(message).clear(target);
        emotes.clear();
        Glide.with(avatar).clear(avatar);
        for (int i = 0; i < images.getChildCount(); i++) {
            Glide.with(images).clear((ImageView) images.getChildAt(i));
        }
        images.removeAllViews();
        images.setVisibility(View.GONE);
    }

    // A long reply can be taller than the drawer. Read it before moving to the next row.
    private boolean scrollLongComment(View view, int key, KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN || !(view.getParent() instanceof RecyclerView))
            return false;
        RecyclerView list = (RecyclerView) view.getParent();
        int step = list.getHeight() / 2;
        if (key == KeyEvent.KEYCODE_DPAD_DOWN && view.getBottom() > list.getHeight()) {
            list.scrollBy(0, Math.min(step, view.getBottom() - list.getHeight()));
            return true;
        }
        if (key == KeyEvent.KEYCODE_DPAD_UP && view.getTop() < 0) {
            list.scrollBy(0, Math.max(-step, view.getTop()));
            return true;
        }
        return false;
    }
}
