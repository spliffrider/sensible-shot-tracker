package be.sensible.scorebook;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.ImageFormat;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Size;
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.function.Consumer;

/** Single rear-camera stream. The displayed square is exactly the image used for darts. */
final class DartCamera implements AutoCloseable {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Handler worker;
    private final Consumer<int[]> onFrame;
    private final Runnable error;
    private final int[] square = new int[PracticeBoard.SIZE * PracticeBoard.SIZE];
    private CameraDevice device;
    private ImageReader stream;
    private volatile boolean closed;
    private volatile boolean started;
    private long last;

    DartCamera(Handler worker, Consumer<int[]> onFrame, Runnable error) {
        this.worker = worker;
        this.onFrame = onFrame;
        this.error = error;
    }

    void open(Context context, int displayDegrees) {
        // A slow camera driver must never prevent navigation or the timeout UI.
        main.postDelayed(() -> { if (!started) fail(); }, 9500);
        Context app = context.getApplicationContext();
        worker.post(() -> openOnWorker(app, displayDegrees));
    }

    @SuppressLint("MissingPermission") // DartsActivity checks permission immediately before opening.
    private void openOnWorker(Context context, int displayDegrees) {
        if (closed) return;
        CameraManager service = context.getSystemService(CameraManager.class);
        try {
            for (String id : service.getCameraIdList()) {
                CameraCharacteristics info = service.getCameraCharacteristics(id);
                if (!Integer.valueOf(CameraCharacteristics.LENS_FACING_BACK)
                        .equals(info.get(CameraCharacteristics.LENS_FACING))) continue;
                StreamConfigurationMap formats = info.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
                if (formats == null) continue;
                Size[] options = formats.getOutputSizes(ImageFormat.YUV_420_888);
                if (options == null) continue;
                Size best = null;
                long min = Long.MAX_VALUE;
                for (Size s : options) {
                    int shorter = Math.min(s.getWidth(), s.getHeight());
                    if (shorter < 360) continue;
                    long cost = Math.abs(shorter - PracticeBoard.SIZE) * 100000L
                            + s.getWidth() * (long)s.getHeight() + (shorter < 700 ? 20000000 : 0);
                    if (cost < min) { min = cost; best = s; }
                }
                if (best == null) continue;
                int angle = (info.get(CameraCharacteristics.SENSOR_ORIENTATION) - displayDegrees + 360) % 360;
                stream = ImageReader.newInstance(best.getWidth(), best.getHeight(), ImageFormat.YUV_420_888, 3);
                stream.setOnImageAvailableListener(r -> receive(r, angle), worker);
                service.openCamera(id, new CameraDevice.StateCallback() {
                    @Override public void onOpened(CameraDevice camera) {
                        if (closed || !worker.post(() -> {
                            if (closed) { camera.close(); return; }
                            device = camera;
                            connect();
                        })) camera.close();
                    }
                    @Override public void onDisconnected(CameraDevice camera) { camera.close(); fail(); }
                    @Override public void onError(CameraDevice camera, int code) { camera.close(); fail(); }
                }, main);
                return;
            }
        } catch (CameraAccessException | RuntimeException ignored) {
            // The camera may be in use or disabled by system privacy controls.
        }
        fail();
    }

    private void connect() {
        try {
            device.createCaptureSession(Collections.singletonList(stream.getSurface()),
                    new CameraCaptureSession.StateCallback() {
                @Override public void onConfigured(CameraCaptureSession session) {
                    if (closed) { session.close(); return; }
                    try {
                        CaptureRequest.Builder request = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                        request.addTarget(stream.getSurface());
                        session.setRepeatingRequest(request.build(), null, worker);
                    } catch (CameraAccessException | RuntimeException ex) { fail(); }
                }
                @Override public void onConfigureFailed(CameraCaptureSession session) { fail(); }
            }, worker);
        } catch (CameraAccessException | RuntimeException ex) { fail(); }
    }

    private void receive(ImageReader reader, int angle) {
        if (closed) return;
        try (Image image = reader.acquireLatestImage()) {
            long time = SystemClock.elapsedRealtime();
            if (image == null || time - last < 95) return;
            last = time;
            convert(image, angle);
            started = true;
            if (!closed) onFrame.accept(square);
        } catch (RuntimeException ex) {
            main.post(this::fail);
        }
    }

    private void convert(Image image, int angle) {
        Image.Plane[] p = image.getPlanes();
        ByteBuffer y = p[0].getBuffer(), cb = p[1].getBuffer(), cr = p[2].getBuffer();
        int yStride = p[0].getRowStride();
        int uStride = p[1].getRowStride(), uStep = p[1].getPixelStride();
        int vStride = p[2].getRowStride(), vStep = p[2].getPixelStride();
        int side = Math.min(image.getWidth(), image.getHeight());
        int top = (image.getHeight() - side)/2, left = (image.getWidth() - side)/2;
        int n = PracticeBoard.SIZE;
        for (int j = 0; j < n; j++) {
            int row = top + j*side/n, chroma = row/2;
            int dest = angle == 90 ? n-1-j : angle == 180 ? n*n-1-j*n : angle == 270 ? n*(n-1)+j : j*n;
            int inc = angle == 90 ? n : angle == 180 ? -1 : angle == 270 ? -n : 1;
            for (int i = 0; i < n; i++, dest += inc) {
                int col = left + i*side/n;
                int light = 298*((y.get(row*yStride + col) & 255)-16) + 128;
                int u = (cb.get(chroma*uStride + col/2*uStep) & 255)-128;
                int v = (cr.get(chroma*vStride + col/2*vStep) & 255)-128;
                square[dest] = 0xff000000 | clip((light+409*v)>>8)<<16
                        | clip((light-100*u-208*v)>>8)<<8 | clip((light+516*u)>>8);
            }
        }
    }

    private static int clip(int v) { return Math.min(255, Math.max(0, v)); }

    private void fail() {
        if (Looper.myLooper()!=Looper.getMainLooper()) {
            main.post(this::fail);
            return;
        }
        if (!closed) { close(); error.run(); }
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        worker.post(() -> {
            if (device != null) device.close();
            if (stream != null) stream.close();
        });
    }
}
