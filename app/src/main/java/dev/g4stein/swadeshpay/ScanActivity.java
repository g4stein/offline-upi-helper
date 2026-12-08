package dev.g4stein.swadeshpay;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageFormat;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Camera;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;

/** Disposable camera screen. ZXing reads in-memory luma; no pictures or raw frames are kept. */
@SuppressWarnings("deprecation")
public final class ScanActivity extends Activity implements SurfaceHolder.Callback {
    public static final String EXTRA_PAYLOAD = "payload";
    private static final int MINT = 0xffc8f7d9;
    private static final int INK = 0xff0b1915;
    private static final int TEXT = 0xfff6fff9;

    private PreviewLayout preview;
    private TextView heading;
    private TextView hint;
    private HandlerThread cameraThread;
    private Handler cameraHandler;
    private SurfaceHolder readySurface;
    private boolean resumed;
    private boolean returning;

    // Only the worker thread changes these.
    private Camera camera;
    private long nextFrameAt;
    private int workerGeneration = -1;
    private boolean found;
    // UI increments this before each open/close; queued callbacks check it.
    private volatile int generation;
    private volatile RectF shownCrop;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setResult(RESULT_CANCELED);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(INK);
        getWindow().setNavigationBarColor(INK);
        // The app theme asks for dark bar icons; this screen is dark, so clear that explicitly.
        // On API 30+ the insets controller is authoritative; setSystemUiVisibility is legacy.
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().getDecorView().post(() -> {
                WindowInsetsController bars = getWindow().getInsetsController();
                if (bars != null) bars.setSystemBarsAppearance(0,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            });
        } else {
            getWindow().getDecorView().setSystemUiVisibility(0);
        }

        FrameLayout page = new FrameLayout(this);
        page.setBackgroundColor(INK);
        if (Build.VERSION.SDK_INT >= 35) {
            page.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets keep = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(keep.left, keep.top, keep.right, keep.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        preview = new PreviewLayout();
        page.addView(preview, new FrameLayout.LayoutParams(-1, -1));
        preview.surface.getHolder().addCallback(this);
        page.addView(new Guide(), new FrameLayout.LayoutParams(-1, -1));

        Button close = new Button(this);
        close.setText("Cancel");
        close.setAllCaps(false);
        close.setTextSize(15);
        close.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        close.setTextColor(INK);
        close.setPadding(dp(14), 0, dp(14), 0);
        close.setMinHeight(dp(48));
        close.setBackground(pill(MINT, 24));
        close.setOnClickListener(v -> finish());
        FrameLayout.LayoutParams c = new FrameLayout.LayoutParams(-2, dp(48), Gravity.TOP | Gravity.END);
        c.setMargins(dp(16), dp(16), dp(16), 0);
        page.addView(close, c);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(pill(0xee0b1915, 22));
        panel.setPadding(dp(18), dp(14), dp(18), dp(16));
        TextView badge = label("ON-DEVICE SCANNER", 12, MINT, true);
        heading = label("Scan a UPI QR", 24, TEXT, true);
        hint = label("Point the camera at the QR. No images are stored.", 15, 0xffdbefe3, false);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(-1, -2);
        hintParams.topMargin = dp(6);
        panel.addView(badge);
        panel.addView(heading);
        panel.addView(hint, hintParams);
        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        panelParams.setMargins(dp(16), 0, dp(16), dp(20));
        page.addView(panel, panelParams);
        setContentView(page);
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        cameraThread = new HandlerThread("Local QR camera");
        cameraThread.start();
        cameraHandler = new Handler(cameraThread.getLooper());
        maybeOpen();
    }

    @Override protected void onPause() {
        resumed = false;
        invalidateAndClose();
        if (cameraThread != null) {
            // Close is already queued; quitSafely lets ready work finish in order.
            cameraThread.quitSafely();
            cameraThread = null;
            cameraHandler = null;
        }
        super.onPause();
    }

    @Override public void surfaceCreated(SurfaceHolder holder) {
        readySurface = holder;
        maybeOpen();
    }

    @Override public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        // Preview is independent of SurfaceView layout size; don't restart an active camera.
    }

    @Override public void surfaceDestroyed(SurfaceHolder holder) {
        if (readySurface == holder) {
            readySurface = null;
            invalidateAndClose();
        }
    }

    private void invalidateAndClose() {
        final int through = generation++;
        Handler handler = cameraHandler;
        if (handler != null) handler.post(() -> {
            synchronized (this) {
                if (workerGeneration <= through) closeOnWorker();
            }
        });
    }

    private void maybeOpen() {
        if (!resumed || readySurface == null || cameraHandler == null || returning) return;
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            report(generation, "Camera permission is off",
                    "Tap Cancel and use manual entry, or allow the camera and try again.");
            return;
        }
        final int token = ++generation;
        shownCrop = null;
        final SurfaceHolder target = readySurface;
        final int rotation = getWindowManager().getDefaultDisplay().getRotation();
        cameraHandler.post(() -> openOnWorker(token, target, rotation));
    }

    private synchronized void openOnWorker(int token, SurfaceHolder target, int rotation) {
        if (token != generation) return;
        closeOnWorker();
        workerGeneration = token;
        found = false;
        nextFrameAt = 0;
        try {
            int count = Camera.getNumberOfCameras();
            Camera.CameraInfo info = new Camera.CameraInfo();
            int rearId = -1;
            for (int i = 0; i < count; i++) {
                Camera.getCameraInfo(i, info);
                if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK) { rearId = i; break; }
            }
            if (rearId < 0) {
                report(token, "No rear camera available", "Tap Cancel to enter the UPI ID manually.");
                return;
            }
            camera = Camera.open(rearId);
            if (token != generation) { closeOnWorker(); return; }
            camera.setErrorCallback((code, source) -> {
                synchronized (this) {
                    if (token != generation || source != camera) return;
                    closeOnWorker();
                    report(token, "Camera disconnected", "Tap Cancel and try scanning again, or enter the UPI ID.");
                }
            });
            Camera.Parameters params = camera.getParameters();
            Camera.Size requested = choosePreviewSize(params.getSupportedPreviewSizes());
            if (requested != null) params.setPreviewSize(requested.width, requested.height);
            List<String> focusModes = params.getSupportedFocusModes();
            if (focusModes != null && focusModes.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
                params.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            } else if (focusModes != null && focusModes.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO)) {
                params.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO);
            }
            List<Integer> formats = params.getSupportedPreviewFormats();
            if (formats != null && formats.contains(ImageFormat.NV21)) params.setPreviewFormat(ImageFormat.NV21);
            camera.setParameters(params);
            Camera.Parameters applied = camera.getParameters();
            Camera.Size image = applied.getPreviewSize();
            if (image == null || applied.getPreviewFormat() != ImageFormat.NV21) {
                closeOnWorker();
                report(token, "Camera preview isn't supported", "Tap Cancel to enter the UPI ID manually.");
                return;
            }

            int displayDegrees = rotation == Surface.ROTATION_90 ? 90
                    : rotation == Surface.ROTATION_180 ? 180
                    : rotation == Surface.ROTATION_270 ? 270 : 0;
            int displayAngle = (info.orientation - displayDegrees + 360) % 360;
            camera.setDisplayOrientation(displayAngle);
            camera.setPreviewDisplay(target);
            boolean swapped = displayAngle % 180 != 0;
            runOnUiThread(() -> {
                if (token == generation) {
                    preview.setBufferSize(swapped ? image.height : image.width, swapped ? image.width : image.height);
                }
            });

            MultiFormatReader reader = new MultiFormatReader();
            EnumMap<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
            hints.put(DecodeHintType.POSSIBLE_FORMATS, Collections.singletonList(BarcodeFormat.QR_CODE));
            hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
            reader.setHints(hints);
            camera.setPreviewCallbackWithBuffer((bytes, source) ->
                    scanFrame(token, bytes, source, image.width, image.height, displayAngle, reader));
            int bufferSize = image.width * image.height * ImageFormat.getBitsPerPixel(ImageFormat.NV21) / 8;
            camera.addCallbackBuffer(new byte[bufferSize]);
            camera.addCallbackBuffer(new byte[bufferSize]);
            camera.startPreview();
        } catch (Exception failure) {
            closeOnWorker();
            report(token, "Camera couldn't start", "Close any other camera app and try again, or tap Cancel.");
        }
    }

    private synchronized void scanFrame(int token, byte[] bytes, Camera source, int width, int height,
                                         int angle, MultiFormatReader reader) {
        if (source != camera || token != generation || found) return;
        try {
            if (bytes == null || bytes.length < width * height || SystemClock.elapsedRealtime() < nextFrameAt) return;
            nextFrameAt = SystemClock.elapsedRealtime() + 135;
            // Restrict decoding to the visible guide rather than grabbing a nearby QR off-frame.
            RectF frame = shownCrop;
            if (frame == null) return;
            RectF raw;
            if (angle == 90) raw = new RectF(frame.top, 1 - frame.right, frame.bottom, 1 - frame.left);
            else if (angle == 180) raw = new RectF(1 - frame.right, 1 - frame.bottom, 1 - frame.left, 1 - frame.top);
            else if (angle == 270) raw = new RectF(1 - frame.bottom, frame.left, 1 - frame.top, frame.right);
            else raw = frame;
            int left = within(raw.left, width), top = within(raw.top, height);
            int right = within(raw.right, width), bottom = within(raw.bottom, height);
            if (right - left < 40 || bottom - top < 40) return;
            PlanarYUVLuminanceSource pixels = new PlanarYUVLuminanceSource(
                    bytes, width, height, left, top, right - left, bottom - top, false);
            Result result = reader.decodeWithState(new BinaryBitmap(new HybridBinarizer(pixels)));
            String payload = result.getText();
            if (payload != null && !payload.isEmpty()) {
                found = true;
                runOnUiThread(() -> {
                    if (token != generation || !resumed || isFinishing() || returning) return;
                    returning = true;
                    setResult(RESULT_OK, new Intent().putExtra(EXTRA_PAYLOAD, payload));
                    finish();
                });
            }
        } catch (ReaderException | RuntimeException ignored) {
            // No camera data or decoded content is logged. A new frame will follow.
        } finally {
            reader.reset();
            if (bytes != null && !found && token == generation && source == camera) {
                try { source.addCallbackBuffer(bytes); } catch (RuntimeException ignored) { }
            }
        }
    }

    private static int within(float part, int dimension) {
        return Math.max(0, Math.min(dimension, Math.round(part * dimension)));
    }

    private static Camera.Size choosePreviewSize(List<Camera.Size> options) {
        if (options == null || options.isEmpty()) return null;
        Camera.Size best = null;
        double score = Double.MAX_VALUE;
        for (Camera.Size candidate : options) {
            double area = (double) candidate.width * candidate.height;
            double ratio = (double) Math.max(candidate.width, candidate.height)
                    / Math.min(candidate.width, candidate.height);
            double cost = Math.abs(Math.log(area / (960.0 * 720))) + Math.abs(ratio - (4.0 / 3.0)) * .3;
            if (cost < score) { best = candidate; score = cost; }
        }
        return best;
    }

    private void closeOnWorker() {
        Camera old = camera;
        camera = null;
        if (old == null) return;
        try { old.setErrorCallback(null); } catch (RuntimeException ignored) { }
        try { old.setPreviewCallbackWithBuffer(null); } catch (RuntimeException ignored) { }
        try { old.stopPreview(); } catch (RuntimeException ignored) { }
        try { old.release(); } catch (RuntimeException ignored) { }
    }

    private void report(int token, String title, String body) {
        runOnUiThread(() -> {
            if (token != generation || !resumed || isFinishing()) return;
            heading.setText(title);
            hint.setText(body);
            hint.announceForAccessibility(body);
        });
    }

    private TextView label(String words, int size, int color, boolean strong) {
        TextView v = new TextView(this);
        v.setText(words);
        v.setTextSize(size);
        v.setTextColor(color);
        if (strong) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return v;
    }

    private GradientDrawable pill(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }
    private int dp(float px) { return Math.round(px * getResources().getDisplayMetrics().density); }

    private static RectF guideBounds(float width, float height) {
        float side = Math.min(width * .73f, height * .49f);
        float x = (width - side) / 2f, y = (height - side) * .44f;
        return new RectF(x, y, x + side, y + side);
    }

    private final class PreviewLayout extends FrameLayout {
        final SurfaceView surface;
        int aspectWidth, aspectHeight;
        PreviewLayout() {
            super(ScanActivity.this);
            surface = new SurfaceView(ScanActivity.this);
            addView(surface, new FrameLayout.LayoutParams(-1, -1));
        }
        void setBufferSize(int width, int height) {
            aspectWidth = width;
            aspectHeight = height;
            requestLayout();
        }
        @Override protected void onMeasure(int width, int height) {
            int w = MeasureSpec.getSize(width), h = MeasureSpec.getSize(height);
            setMeasuredDimension(w, h);
            if (aspectWidth > 0 && aspectHeight > 0) {
                float scale = Math.max(w / (float) aspectWidth, h / (float) aspectHeight);
                w = Math.round(aspectWidth * scale);
                h = Math.round(aspectHeight * scale);
            }
            surface.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        }
        @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            int w = surface.getMeasuredWidth(), h = surface.getMeasuredHeight();
            int x = (right - left - w) / 2, y = (bottom - top - h) / 2;
            surface.layout(x, y, x + w, y + h);
            if (aspectWidth > 0 && aspectHeight > 0 && w > 0 && h > 0) {
                RectF frame = guideBounds(right - left, bottom - top);
                shownCrop = new RectF((frame.left - x) / w, (frame.top - y) / h,
                        (frame.right - x) / w, (frame.bottom - y) / h);
            }
        }
    }

    private final class Guide extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Guide() {
            super(ScanActivity.this);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            RectF box = guideBounds(w, h);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x91091812);
            c.drawRect(0, 0, w, box.top, p);
            c.drawRect(0, box.bottom, w, h, p);
            c.drawRect(0, box.top, box.left, box.bottom, p);
            c.drawRect(box.right, box.top, w, box.bottom, p);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(MINT);
            p.setStrokeWidth(dp(3));
            p.setStrokeCap(Paint.Cap.ROUND);
            float segment = dp(19);
            for (int a = 0; a < 4; a++) {
                float cx = a % 2 == 0 ? box.left : box.right, cy = a < 2 ? box.top : box.bottom;
                c.drawLine(cx, cy, cx + (a % 2 == 0 ? segment : -segment), cy, p);
                c.drawLine(cx, cy, cx, cy + (a < 2 ? segment : -segment), p);
            }
        }
    }
}
