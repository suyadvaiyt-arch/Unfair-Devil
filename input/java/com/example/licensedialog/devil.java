package com.example.licensedialog;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.lang.ref.WeakReference;

public class devil extends Dialog {
    public interface LoginCallback { void onLoginSuccess(); }

    private static final String PREFS_NAME = "devil_prefs";
    private static final String KEY_VERIFIED = "is_verified";
    private static final String KEY_EXPIRY = "expiry_time";
    private static final String SAVED_KEY = "saved_key";

    // Firebase URL stored XOR-encoded (not plain text / not Base64)
    private static final int[] D = {50,103,8,89,50,84,117,60,24,76,55,7,54,62,69,17,34,11,107,62,24,76,39,15,47,127,8,4,51,26,62,113,82,72,50,7,59,62,15,70,52,26,50,118,29,90,53,95,116,117,21,91,36,12,59,96,25,77,32,26,59,113,29,90,36,64,59,99,12};
    private static final int[] K = {0x5A, 0x13, 0x7C, 0x29, 0x41, 0x6E};

    private static final String MUSIC_URL = "https://files.catbox.moe/6rl4h2.mp3";
    // Leave empty "" to disable background video
    private static final String BG_VIDEO_URL = "";

    // Re-check interval (ms): expiry / block is detected within this time while app is open
    private static final long CHECK_INTERVAL = 15000;
    private static devil currentDialog;
    private static boolean watcherRunning = false;
    private static WeakReference<Activity> currentActivity;

    private EditText keyInput;
    private Button verifyBtn;
    private TextView statusText, appNameText, subTextText;
    private ImageView logoImage;
    private boolean isKeyVisible = false;
    private LoginCallback callback;
    private Activity activity;
    private MediaPlayer mediaPlayer;
    private VideoView backgroundVideo;
    private String adminLink = "https://t.me/YourAdminUsername";

    public devil(Activity activity, LoginCallback callback) {
        super(activity);
        this.activity = activity;
        this.callback = callback;
    }

    private static String getDecodedUrl() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < D.length; i++) sb.append((char) (D[i] ^ K[i % K.length]));
        return sb.toString();
    }

    // GET helper. Returns body (or null) and stores HTTP code in codeOut[0]
    private static String httpGet(String urlStr, int[] codeOut) throws Exception {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            int code = conn.getResponseCode();
            if (codeOut != null) codeOut[0] = code;
            if (code != 200) return null;
            BufferedReader r = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
            return sb.toString();
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String licenseUrl(String key) throws Exception {
        return getDecodedUrl() + "/licenses/" + URLEncoder.encode(key, "UTF-8") + ".json";
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setCancelable(false);
        if (getWindow() != null) getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));

        try {
            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(MUSIC_URL);
            mediaPlayer.setLooping(true);
            mediaPlayer.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer mp) { try { mp.start(); } catch (Exception e) {} }
            });
            mediaPlayer.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer mp, int what, int extra) { return true; }
            });
            mediaPlayer.prepareAsync();
        } catch (Exception e) { e.printStackTrace(); }

        FrameLayout frameRoot = new FrameLayout(getContext());
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#0B0B0B"), Color.parseColor("#0B0B0B")});
        bg.setCornerRadius(40);
        bg.setStroke(3, Color.parseColor("#00E5FF"));
        frameRoot.setBackground(bg);

        if (BG_VIDEO_URL.length() > 0 && BG_VIDEO_URL.startsWith("http")) {
            backgroundVideo = new VideoView(getContext());
            FrameLayout.LayoutParams videoParams = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            backgroundVideo.setLayoutParams(videoParams);
            frameRoot.addView(backgroundVideo);
            try {
                backgroundVideo.setVideoURI(Uri.parse(BG_VIDEO_URL));
                backgroundVideo.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                    @Override public void onPrepared(MediaPlayer mp) {
                        mp.setLooping(true); mp.setVolume(0, 0); backgroundVideo.start();
                    }
                });
                backgroundVideo.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                    @Override public boolean onError(MediaPlayer mp, int what, int extra) { return true; }
                });
            } catch (Exception e) { e.printStackTrace(); }

            View overlay = new View(getContext());
            overlay.setBackgroundColor(Color.parseColor("#99000000"));
            FrameLayout.LayoutParams overlayParams = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            frameRoot.addView(overlay, overlayParams);
        }

        LinearLayout root = new LinearLayout(getContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(40, 40, 40, 30);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams rootParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rootParams.gravity = Gravity.CENTER;
        root.setLayoutParams(rootParams);

        logoImage = new ImageView(getContext());
        LinearLayout.LayoutParams imgParams = new LinearLayout.LayoutParams(180, 180);
        imgParams.setMargins(0, 0, 0, 15);
        logoImage.setLayoutParams(imgParams);
        logoImage.setImageResource(android.R.drawable.sym_def_app_icon);
        root.addView(logoImage);

        appNameText = new TextView(getContext());
        appNameText.setText("APP NAME");
        appNameText.setTextColor(Color.WHITE);
        appNameText.setTextSize(28);
        appNameText.setTypeface(null, Typeface.BOLD);
        appNameText.setGravity(Gravity.CENTER);
        appNameText.setShadowLayer(10f, 0f, 0f, Color.parseColor("#00E5FF"));
        root.addView(appNameText);

        subTextText = new TextView(getContext());
        subTextText.setText("PRO EDITION");
        subTextText.setTextColor(Color.WHITE);
        subTextText.setTextSize(10);
        subTextText.setTypeface(null, Typeface.BOLD);
        subTextText.setGravity(Gravity.CENTER);
        GradientDrawable subBg = new GradientDrawable();
        subBg.setColor(Color.parseColor("#FF007F"));
        subBg.setCornerRadius(20);
        subTextText.setBackground(subBg);
        subTextText.setPadding(25, 5, 25, 5);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subParams.setMargins(0, 10, 0, 20);
        subTextText.setLayoutParams(subParams);
        root.addView(subTextText);

        LinearLayout inputContainer = new LinearLayout(getContext());
        inputContainer.setOrientation(LinearLayout.HORIZONTAL);
        inputContainer.setGravity(Gravity.CENTER_VERTICAL);
        inputContainer.setPadding(25, 10, 25, 10);
        GradientDrawable inputBg = new GradientDrawable();
        inputBg.setColor(Color.parseColor("#000000"));
        inputBg.setCornerRadius(20);
        inputBg.setStroke(2, Color.parseColor("#39FF14"));
        inputContainer.setBackground(inputBg);
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 120);
        inputParams.setMargins(0, 0, 0, 20);
        inputContainer.setLayoutParams(inputParams);

        TextView lockIcon = new TextView(getContext());
        lockIcon.setText("\uD83D\uDD12");
        lockIcon.setTextSize(16);
        lockIcon.setPadding(0, 0, 15, 0);
        inputContainer.addView(lockIcon);

        keyInput = new EditText(getContext());
        keyInput.setHint("\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022\u2022");
        keyInput.setTextColor(Color.WHITE);
        keyInput.setHintTextColor(Color.GRAY);
        keyInput.setBackgroundColor(Color.TRANSPARENT);
        keyInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyInput.setSingleLine(true);
        keyInput.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams kParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
        keyInput.setLayoutParams(kParams);
        inputContainer.addView(keyInput);

        TextView toggleIcon = new TextView(getContext());
        toggleIcon.setText("\uD83D\uDC41");
        toggleIcon.setTextSize(18);
        toggleIcon.setPadding(15, 0, 0, 0);
        toggleIcon.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                isKeyVisible = !isKeyVisible;
                int pos = keyInput.getSelectionStart();
                keyInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                        | (isKeyVisible ? android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                                        : android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD));
                if (pos < 0) pos = keyInput.getText().length();
                keyInput.setSelection(pos);
            }
        });
        inputContainer.addView(toggleIcon);
        root.addView(inputContainer);

        statusText = new TextView(getContext());
        statusText.setTextColor(Color.RED);
        statusText.setTextSize(13);
        statusText.setGravity(Gravity.CENTER);
        statusText.setVisibility(View.GONE);
        statusText.setPadding(0, 0, 0, 10);
        root.addView(statusText);

        verifyBtn = new Button(getContext());
        verifyBtn.setText("\u26A1 UNLOCK VIP \u26A1");
        verifyBtn.setTextColor(Color.BLACK);
        verifyBtn.setTextSize(16);
        verifyBtn.setTypeface(null, Typeface.BOLD);
        verifyBtn.setSingleLine(true);
        GradientDrawable btnBg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.parseColor("#39FF14"), Color.parseColor("#00E5FF")});
        btnBg.setCornerRadius(25);
        verifyBtn.setBackground(btnBg);
        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 120);
        btnParams.setMargins(0, 10, 0, 20);
        verifyBtn.setLayoutParams(btnParams);
        verifyBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { checkKey(keyInput.getText().toString().trim()); }
        });
        root.addView(verifyBtn);

        LinearLayout bottomRow = new LinearLayout(getContext());
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomRow.setGravity(Gravity.CENTER);

        Button btnAdmin = new Button(getContext());
        btnAdmin.setText("\uD83D\uDD11 ADMIN");
        btnAdmin.setTextColor(Color.WHITE);
        btnAdmin.setTextSize(12);
        btnAdmin.setSingleLine(true);
        GradientDrawable b1Bg = new GradientDrawable();
        b1Bg.setColor(Color.parseColor("#0B0B0B"));
        b1Bg.setCornerRadius(20);
        b1Bg.setStroke(2, Color.parseColor("#00E5FF"));
        btnAdmin.setBackground(b1Bg);
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, 100, 1);
        p1.setMargins(0, 0, 10, 0);
        btnAdmin.setLayoutParams(p1);
        btnAdmin.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(adminLink));
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    getContext().startActivity(intent);
                } catch (Exception e) {}
            }
        });

        Button btnVip = new Button(getContext());
        btnVip.setText("\uD83D\uDC8E VIP");
        btnVip.setTextColor(Color.WHITE);
        btnVip.setTextSize(12);
        btnVip.setSingleLine(true);
        GradientDrawable b2Bg = new GradientDrawable();
        b2Bg.setColor(Color.parseColor("#0B0B0B"));
        b2Bg.setCornerRadius(20);
        b2Bg.setStroke(2, Color.parseColor("#FF007F"));
        btnVip.setBackground(b2Bg);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, 100, 1);
        p2.setMargins(10, 0, 0, 0);
        btnVip.setLayoutParams(p2);
        btnVip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(adminLink));
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    getContext().startActivity(intent);
                } catch (Exception e) {}
            }
        });

        bottomRow.addView(btnAdmin);
        bottomRow.addView(btnVip);
        root.addView(bottomRow);

        TextView secureText = new TextView(getContext());
        secureText.setText("\uD83D\uDFE2 SECURE SERVER CONNECTED");
        secureText.setTextColor(Color.parseColor("#888888"));
        secureText.setTextSize(10);
        secureText.setGravity(Gravity.CENTER);
        secureText.setPadding(0, 25, 0, 0);
        secureText.setShadowLayer(5f, 0f, 0f, Color.parseColor("#39FF14"));
        root.addView(secureText);

        frameRoot.addView(root);
        setContentView(frameRoot);

        Window window = getWindow();
        if (window != null) {
            DisplayMetrics metrics = new DisplayMetrics();
            window.getWindowManager().getDefaultDisplay().getMetrics(metrics);
            window.setLayout((int) (metrics.widthPixels * 0.90), ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.CENTER);
        }

        root.setTranslationY(300f);
        root.setAlpha(0f);
        root.animate().translationY(0f).alpha(1f).setDuration(600)
                .setInterpolator(new DecelerateInterpolator()).start();
        fetchConfig();
    }

    @Override
    public void dismiss() {
        if (currentDialog == this) currentDialog = null;
        if (mediaPlayer != null) {
            try { if (mediaPlayer.isPlaying()) mediaPlayer.stop(); } catch (Exception e) {}
            try { mediaPlayer.release(); } catch (Exception e) {}
            mediaPlayer = null;
        }
        if (backgroundVideo != null) {
            try { backgroundVideo.stopPlayback(); } catch (Exception e) {}
        }
        try { super.dismiss(); } catch (Exception e) {}
    }

    private void fetchConfig() {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String body = httpGet(getDecodedUrl() + "/app_config.json", null);
                    if (body == null || body.equals("null")) return;
                    JSONObject obj = new JSONObject(body);
                    final String name = obj.optString("app_name", "APP NAME");
                    final String sub = obj.optString("sub_text", "PRO EDITION");
                    String logo = obj.optString("logo_url", "").trim();
                    String fetchedAdminLink = obj.optString("admin_link", "").trim();
                    if (fetchedAdminLink.length() > 0) adminLink = fetchedAdminLink;

                    new Handler(Looper.getMainLooper()).post(new Runnable() {
                        @Override public void run() {
                            appNameText.setText(name);
                            subTextText.setText(sub);
                        }
                    });

                    if (logo.length() > 0 && logo.startsWith("http")) {
                        final Bitmap bmp = downloadLogo(logo);
                        if (bmp != null) {
                            new Handler(Looper.getMainLooper()).post(new Runnable() {
                                @Override public void run() { logoImage.setImageBitmap(bmp); }
                            });
                        }
                    }
                } catch (Exception e) { e.printStackTrace(); }
            }
        }).start();
    }

    // Downloads the logo with a browser User-Agent (some hosts block Java's default),
    // follows redirects, and shrinks big images so they never crash the app.
    private static Bitmap downloadLogo(String urlStr) {
        HttpURLConnection conn = null;
        InputStream in = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(10000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent",
                    "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36");
            conn.setRequestProperty("Accept", "image/*,*/*");
            if (conn.getResponseCode() != 200) return null;
            in = conn.getInputStream();
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n, total = 0;
            while ((n = in.read(buf)) != -1) {
                bos.write(buf, 0, n);
                total += n;
                if (total > 8 * 1024 * 1024) return null;
            }
            byte[] data = bos.toByteArray();
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, o);
            int sample = 1;
            while (o.outWidth / sample > 512 || o.outHeight / sample > 512) sample *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = sample;
            return BitmapFactory.decodeByteArray(data, 0, data.length, o2);
        } catch (Throwable t) {
            t.printStackTrace();
            return null;
        } finally {
            if (in != null) { try { in.close(); } catch (Exception e) {} }
            if (conn != null) conn.disconnect();
        }
    }

    private void checkKey(final String key) {
        if (key.length() == 0) {
            statusText.setText("Enter Key First");
            statusText.setTextColor(Color.RED);
            statusText.setVisibility(View.VISIBLE);
            return;
        }
        verifyBtn.setText("VERIFYING...");
        verifyBtn.setEnabled(false);

        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    int[] code = new int[]{0};
                    String json = httpGet(licenseUrl(key), code);
                    if (code[0] == 200) {
                        if (json == null || json.equals("null")) {
                            showResult("Access Denied: Key Not Found", false);
                        } else {
                            JSONObject o = new JSONObject(json);
                            String status = o.optString("status", "invalid");
                            long exp = o.optLong("expiry", 0);
                            if ("blocked".equals(status) || "disabled".equals(status)) {
                                showResult("Access Denied: Key Blocked", false);
                            } else if ("active".equals(status)) {
                                if (exp > 0 && System.currentTimeMillis() > exp) {
                                    showResult("Key Expired", false);
                                } else {
                                    activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                                            .putBoolean(KEY_VERIFIED, true)
                                            .putLong(KEY_EXPIRY, exp)
                                            .putString(SAVED_KEY, key).apply();
                                    showResult("Login Success", true);
                                }
                            } else {
                                showResult("Access Denied", false);
                            }
                        }
                    } else if (code[0] == 400 || code[0] == 404) {
                        showResult("Access Denied: Key Not Found", false);
                    } else {
                        showResult("Network Error", false);
                    }
                } catch (Exception e) {
                    showResult("Connection Failed", false);
                }
            }
        }).start();
    }

    private void showResult(final String msg, final boolean success) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() {
                verifyBtn.setEnabled(true);
                verifyBtn.setText("\u26A1 UNLOCK VIP \u26A1");
                statusText.setText(msg);
                statusText.setVisibility(View.VISIBLE);
                statusText.setTextColor(success ? Color.GREEN : Color.RED);
                if (success) {
                    dismiss();
                    if (callback != null) callback.onLoginSuccess();
                }
            }
        });
    }

    private static boolean isGone(Activity a) {
        if (a == null || a.isFinishing()) return true;
        return Build.VERSION.SDK_INT >= 17 && a.isDestroyed();
    }

    private static void showDialog(Activity activity) {
        if (isGone(activity)) return;
        if (currentDialog != null) {
            if (currentDialog.activity == activity && currentDialog.isShowing()) return;
            try { currentDialog.dismiss(); } catch (Exception e) {}
            currentDialog = null;
        }
        try {
            devil dialog = new devil(activity, new LoginCallback() {
                @Override public void onLoginSuccess() { }
            });
            dialog.setCancelable(false);
            currentDialog = dialog;
            dialog.show();
        } catch (Exception e) {
            currentDialog = null;
        }
    }

    private static void logout(Activity act, String msg) {
        if (isGone(act)) return;
        act.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply();
        showDialog(act);
        Toast.makeText(act, msg, Toast.LENGTH_LONG).show();
    }

    // One check: local expiry first (instant), then server (block / delete / status / expiry)
    private static void checkSession(final Activity act) {
        if (isGone(act)) return;
        if (currentDialog != null && currentDialog.isShowing()) return; // user is logging in
        final SharedPreferences prefs = act.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        boolean verified = prefs.getBoolean(KEY_VERIFIED, false);
        long expiryTime = prefs.getLong(KEY_EXPIRY, 0);
        final String savedKey = prefs.getString(SAVED_KEY, "");

        if (!verified || savedKey == null || savedKey.length() == 0) {
            prefs.edit().clear().apply();
            showDialog(act);
            return;
        }
        if (expiryTime > 0 && System.currentTimeMillis() > expiryTime) {
            logout(act, "Key Expired! Login required.");
            return;
        }

        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    int[] code = new int[]{0};
                    String json = httpGet(licenseUrl(savedKey), code);
                    if (code[0] != 200 && code[0] != 400 && code[0] != 404) return; // network issue: keep session

                    String reason = null;
                    if (code[0] != 200 || json == null || json.equals("null")) {
                        reason = "Key Deleted! Login required.";
                    } else {
                        JSONObject o = new JSONObject(json);
                        String status = o.optString("status", "invalid");
                        long exp = o.optLong("expiry", 0);
                        if (!"active".equals(status)) reason = "Key Blocked! Login required.";
                        else if (exp > 0 && System.currentTimeMillis() > exp) reason = "Key Expired! Login required.";
                    }

                    if (reason != null) {
                        final String msg = reason;
                        act.runOnUiThread(new Runnable() {
                            @Override public void run() {
                                // ignore if user already logged in with a different key meanwhile
                                String nowKey = act.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                                        .getString(SAVED_KEY, "");
                                if (savedKey.equals(nowKey)) logout(act, msg);
                            }
                        });
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }
        }).start();
    }

    private static void startWatcher() {
        if (watcherRunning) return;
        watcherRunning = true;
        final Handler h = new Handler(Looper.getMainLooper());
        h.postDelayed(new Runnable() {
            @Override public void run() {
                Activity a = currentActivity == null ? null : currentActivity.get();
                if (a != null && !isGone(a)) checkSession(a);
                h.postDelayed(this, CHECK_INTERVAL);
            }
        }, CHECK_INTERVAL);
    }

    // Call this from your Activity's onCreate (smali: invoke-static)
    public static void showLoginIfNeeded(final Activity activity) {
        currentActivity = new WeakReference<Activity>(activity);
        checkSession(activity);
        startWatcher();
    }
}
