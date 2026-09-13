package com.example.chatviewer.ui;

import android.net.Uri;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.MediaController;
import android.widget.VideoView;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.example.chatviewer.R;

import java.io.File;

public class FullScreenMediaActivity extends AppCompatActivity {

    public static final String EXTRA_MEDIA_PATH = "extra_media_path";
    public static final String EXTRA_IS_VIDEO = "extra_is_video";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fullscreen_image);

        String path = getIntent().getStringExtra(EXTRA_MEDIA_PATH);
        boolean isVideo = getIntent().getBooleanExtra(EXTRA_IS_VIDEO, false);

        ImageView imageView = findViewById(R.id.fullImage);
        VideoView videoView = findViewById(R.id.fullVideo);

        if (isVideo) {
            videoView.setVisibility(android.view.View.VISIBLE);
            MediaController controller = new MediaController(this);
            controller.setAnchorView(videoView);
            videoView.setMediaController(controller);
            videoView.setVideoURI(Uri.fromFile(new File(path)));
            videoView.setOnPreparedListener(mp -> videoView.start());
        } else {
            imageView.setVisibility(android.view.View.VISIBLE);
            Glide.with(this).load(path).into(imageView);
        }
    }
}
