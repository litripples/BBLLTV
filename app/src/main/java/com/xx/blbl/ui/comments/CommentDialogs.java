package com.xx.blbl.ui.comments;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.xx.blbl.R;
import com.xx.blbl.model.video.VideoComment;
import com.xx.blbl.platform.ImageLoader;
import com.xx.blbl.ui.screen.BaseScreenFragment;

import java.util.List;

/** Each overlay owns its own focus and Back key, including the gallery over a thread. */
final class CommentDialogs {
    private final BaseScreenFragment owner;
    private final long aid;
    private Dialog current;

    CommentDialogs(BaseScreenFragment owner, long aid) {
        this.owner = owner;
        this.aid = aid;
    }

    void thread(VideoComment comment, View source) {
        if (current != null || !owner.isAdded()) return;
        Context context = owner.requireContext();
        Dialog dialog = new Dialog(context, android.R.style.Theme_Translucent_NoTitleBar);
        View panel = LayoutInflater.from(context).inflate(R.layout.dialog_comment_thread, null);
        dialog.setContentView(panel);
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setGravity(Gravity.END);
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setDimAmount(0.52f);
        window.setWindowAnimations(R.style.CommentDrawerAnimation);
        int width = context.getResources().getDisplayMetrics().widthPixels;
        window.setLayout(width / 2, WindowManager.LayoutParams.MATCH_PARENT);
        panel.findViewById(R.id.button_back).setOnClickListener(v -> dialog.dismiss());
        RecyclerView list = panel.findViewById(R.id.recyclerView);
        CommentFeed thread = new CommentFeed(owner, aid, null, comment);
        dialog.setOnDismissListener(d -> {
            thread.close();
            restore(source);
        });
        current = dialog;
        dialog.show();
        thread.attach(list);
    }

    void gallery(List<String> pictures, View source) {
        if (current != null || !owner.isAdded()) return;
        Context context = owner.requireContext();
        Dialog dialog = new Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout frame = new FrameLayout(context);
        ImageView image = new ImageView(context);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        frame.addView(image, -1, -1);
        TextView label = new TextView(context);
        label.setTextSize(TypedValue.COMPLEX_UNIT_PX, context.getResources().getDimension(R.dimen.px28));
        label.setGravity(Gravity.CENTER);
        label.setBackgroundColor(0x99000000);
        label.setTextColor(Color.WHITE);
        frame.addView(label, new FrameLayout.LayoutParams(-1,
                context.getResources().getDimensionPixelSize(R.dimen.px70), Gravity.BOTTOM));
        dialog.setContentView(frame);
        class Gallery {
            int index;
            void show(int next) {
                index = (next + pictures.size()) % pictures.size();
                Glide.with(image).load(ImageLoader.commentRequest(pictures.get(index)))
                        .fitCenter().error(R.mipmap.net_error).into(image);
                label.setText(pictures.size() == 1 ? context.getString(R.string.comments_single_image)
                        : context.getString(R.string.comments_gallery, index + 1, pictures.size()));
            }
        }
        Gallery gallery = new Gallery();
        dialog.setOnKeyListener((d, key, event) -> {
            if (key != KeyEvent.KEYCODE_DPAD_LEFT && key != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN)
                gallery.show(gallery.index + (key == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1));
            return true;
        });
        image.setOnClickListener(v -> {
            if (pictures.size() == 1) dialog.dismiss();
            else gallery.show(gallery.index + 1);
        });
        image.setFocusable(false);
        dialog.setOnDismissListener(d -> {
            Glide.with(context.getApplicationContext()).clear(image);
            restore(source);
        });
        current = dialog;
        dialog.show();
        gallery.show(0);
    }

    private void restore(View source) {
        current = null;
        if (source.isShown() && owner.isVisible()) source.requestFocus();
    }

    void close() {
        if (current != null) current.dismiss();
    }
}
