package net.kdt.pojavlaunch;

import static net.kdt.pojavlaunch.PisanKusSkinLayout.BACK;
import static net.kdt.pojavlaunch.PisanKusSkinLayout.BASE;
import static net.kdt.pojavlaunch.PisanKusSkinLayout.BODY;
import static net.kdt.pojavlaunch.PisanKusSkinLayout.FACE_COUNT;
import static net.kdt.pojavlaunch.PisanKusSkinLayout.FRONT;
import static net.kdt.pojavlaunch.PisanKusSkinLayout.HEAD;
import static net.kdt.pojavlaunch.PisanKusSkinLayout.LEFT_ARM;
import static net.kdt.pojavlaunch.PisanKusSkinLayout.LEFT_LEG;
import static net.kdt.pojavlaunch.PisanKusSkinLayout.OVERLAY;
import static net.kdt.pojavlaunch.PisanKusSkinLayout.PART_COUNT;
import static net.kdt.pojavlaunch.PisanKusSkinLayout.RIGHT_ARM;
import static net.kdt.pojavlaunch.PisanKusSkinLayout.RIGHT_LEG;
import static net.kdt.pojavlaunch.PisanKusSkinLayout.SIZE;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

import androidx.annotation.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * The canvas of the skin editor.
 *
 * The desktop editor paints on a 3D model; a finger on a phone needs bigger
 * targets than a rotating model gives, so this shows the character flat from
 * the front and from the back side by side, both layers composed the way the
 * game composes them, and the whole 64×64 sheet as a second mode for the
 * sides, tops and bottoms. One finger paints, two fingers zoom and move.
 */
public class PisanKusSkinEditorView extends View {
    public static final int TOOL_PENCIL = 0, TOOL_ERASER = 1, TOOL_PICKER = 2, TOOL_FILL = 3,
            TOOL_NOISE = 4, TOOL_SHADE = 5;
    public static final int TARGET_BOTH = -1;
    public static final int MODE_MODEL = 0, MODE_SHEET = 1;

    private static final int HISTORY_LIMIT = 60;
    /** Model view: two 16×32 figures with a gap between them. */
    private static final int FIGURE_W = 16, FIGURE_H = 32, GAP = 4;

    public interface Listener {
        void onEdited();
        void onColorPicked(int color);
        void onHistoryChanged(boolean canUndo, boolean canRedo);
    }

    private int[] mPixels = PisanKusSkinLayout.template(false);
    private final Bitmap mBitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
    private final ArrayDeque<int[]> mUndo = new ArrayDeque<>();
    private final ArrayDeque<int[]> mRedo = new ArrayDeque<>();

    private boolean mSlim;
    private final boolean[][] mHidden = new boolean[2][PART_COUNT];
    private int mTarget = TARGET_BOTH;
    private int mMode = MODE_MODEL;
    private int mTool = TOOL_PENCIL;
    private int mColor = 0xFF14B8B8;
    private int mBrush = 1;
    private boolean mMirror;
    private boolean mLighten;
    @Nullable private Listener mListener;

    // View transform: a fitted cell size, multiplied by a pinch zoom, plus a pan.
    private float mZoom = 1f;
    private float mPanX, mPanY;
    private final ScaleGestureDetector mScale;
    private float mLastFocusX, mLastFocusY;
    private boolean mGesture;

    // The stroke in progress.
    private boolean mStroking;
    private boolean mStrokeChanged;
    private int[] mStrokeLast;
    private final Set<Integer> mTouched = new HashSet<>();
    private final Random mRandom = new Random();

    private final Paint mPixelPaint = new Paint();
    private final Paint mFill = new Paint();
    private final Paint mLine = new Paint();
    private final Rect mSrc = new Rect();
    private final RectF mDst = new RectF();

    public PisanKusSkinEditorView(Context context) {
        this(context, null);
    }

    public PisanKusSkinEditorView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mPixelPaint.setFilterBitmap(false);
        mPixelPaint.setAntiAlias(false);
        mLine.setStyle(Paint.Style.STROKE);
        mLine.setStrokeWidth(1f);
        mScale = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                mZoom = Math.max(0.6f, Math.min(8f, mZoom * detector.getScaleFactor()));
                invalidate();
                return true;
            }
        });
        refreshBitmap();
    }

    // ------------------------------------------------------------ state

    public void setListener(@Nullable Listener listener) {
        mListener = listener;
    }

    /** Loads a skin, upgrading an old 64×32 one. Clears the undo history. */
    public void load(Bitmap skin) {
        int[] pixels = new int[SIZE * SIZE];
        int height = Math.min(skin.getHeight(), SIZE);
        skin.getPixels(pixels, 0, SIZE, 0, 0, Math.min(skin.getWidth(), SIZE), height);
        if (height < SIZE) PisanKusSkinLayout.upgradeLegacy(pixels);
        mPixels = pixels;
        mUndo.clear();
        mRedo.clear();
        refreshBitmap();
        notifyHistory();
    }

    /** Replaces the picture as an edit that can be undone. */
    public void replace(int[] pixels) {
        snapshot();
        mPixels = pixels;
        edited();
    }

    public Bitmap export() {
        return Bitmap.createBitmap(mPixels, SIZE, SIZE, Bitmap.Config.ARGB_8888);
    }

    public void setSlim(boolean slim) { mSlim = slim; invalidate(); }
    public boolean isSlim() { return mSlim; }
    public void setTool(int tool) { mTool = tool; }
    public int getTool() { return mTool; }
    public void setColor(int color) { mColor = color | 0xFF000000; }
    public int getColor() { return mColor; }
    public void setBrush(int size) { mBrush = size; }
    public void setMirror(boolean mirror) { mMirror = mirror; }
    public void setLighten(boolean lighten) { mLighten = lighten; }
    public void setTarget(int target) { mTarget = target; invalidate(); }
    public void setMode(int mode) { mMode = mode; mZoom = 1f; mPanX = 0; mPanY = 0; invalidate(); }
    public int getMode() { return mMode; }

    public void setHidden(int layer, int part, boolean hidden) {
        mHidden[layer][part] = hidden;
        invalidate();
    }

    public boolean isHidden(int layer, int part) {
        return mHidden[layer][part];
    }

    public void clearLayer(int layer) {
        snapshot();
        for (int part = 0; part < PART_COUNT; part++) {
            PisanKusSkinLayout.Box box = PisanKusSkinLayout.box(part, layer, mSlim);
            for (int f = 0; f < FACE_COUNT; f++) {
                PisanKusSkinLayout.Rect r = PisanKusSkinLayout.face(box, f);
                for (int y = r.v; y < r.v + r.h; y++)
                    for (int x = r.u; x < r.u + r.w; x++) PisanKusSkinLayout.set(mPixels, x, y, 0);
            }
        }
        edited();
    }

    public void undo() {
        if (mUndo.isEmpty()) return;
        mRedo.push(mPixels);
        mPixels = mUndo.pop();
        edited();
    }

    public void redo() {
        if (mRedo.isEmpty()) return;
        mUndo.push(mPixels);
        mPixels = mRedo.pop();
        edited();
    }

    private void snapshot() {
        mUndo.push(mPixels.clone());
        while (mUndo.size() > HISTORY_LIMIT) mUndo.removeLast();
        mRedo.clear();
    }

    private void edited() {
        refreshBitmap();
        notifyHistory();
        if (mListener != null) mListener.onEdited();
    }

    private void notifyHistory() {
        if (mListener != null) mListener.onHistoryChanged(!mUndo.isEmpty(), !mRedo.isEmpty());
    }

    private void refreshBitmap() {
        mBitmap.setPixels(mPixels, 0, SIZE, 0, 0, SIZE, SIZE);
        invalidate();
    }

    private boolean editable(PisanKusSkinLayout.Box box) {
        return !mHidden[box.layer][box.part] && (mTarget == TARGET_BOTH || mTarget == box.layer);
    }

    // ------------------------------------------------------------ layout

    /** Where each part's front face sits in a figure, as {x, y} in skin pixels. */
    private int[] place(int part, boolean back) {
        int arm = mSlim ? 3 : 4;
        // Seen from behind, the character's left side is on the viewer's left.
        switch (part) {
            case HEAD: return new int[]{4, 0};
            case BODY: return new int[]{4, 8};
            case RIGHT_ARM: return new int[]{back ? 12 : 4 - arm, 8};
            case LEFT_ARM: return new int[]{back ? 4 - arm : 12, 8};
            case RIGHT_LEG: return new int[]{back ? 8 : 4, 20};
            default: return new int[]{back ? 4 : 8, 20};
        }
    }

    private float contentW() { return mMode == MODE_MODEL ? FIGURE_W * 2 + GAP : SIZE; }
    private float contentH() { return mMode == MODE_MODEL ? FIGURE_H : SIZE; }

    private float cell() {
        float fit = Math.min(getWidth() / contentW(), getHeight() / contentH()) * 0.94f;
        return fit * mZoom;
    }

    private float originX() { return (getWidth() - contentW() * cell()) / 2f + mPanX; }
    private float originY() { return (getHeight() - contentH() * cell()) / 2f + mPanY; }

    // ------------------------------------------------------------ drawing

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cell = cell();
        float ox = originX(), oy = originY();
        if (mMode == MODE_MODEL) {
            drawFigure(canvas, ox, oy, cell, false);
            drawFigure(canvas, ox + (FIGURE_W + GAP) * cell, oy, cell, true);
        } else {
            drawSheet(canvas, ox, oy, cell);
        }
    }

    private void checker(Canvas canvas, float x, float y, int w, int h, float cell) {
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                mFill.setColor(((i + j) & 1) == 0 ? 0x22808080 : 0x10808080);
                canvas.drawRect(x + i * cell, y + j * cell, x + (i + 1) * cell, y + (j + 1) * cell, mFill);
            }
        }
    }

    private void drawFigure(Canvas canvas, float ox, float oy, float cell, boolean back) {
        int face = back ? BACK : FRONT;
        for (int layer = BASE; layer <= OVERLAY; layer++) {
            for (int part = 0; part < PART_COUNT; part++) {
                if (mHidden[layer][part]) continue;
                PisanKusSkinLayout.Box box = PisanKusSkinLayout.box(part, layer, mSlim);
                PisanKusSkinLayout.Rect r = PisanKusSkinLayout.face(box, face);
                int[] at = place(part, back);
                float x = ox + at[0] * cell, y = oy + at[1] * cell;
                if (layer == BASE) checker(canvas, x, y, r.w, r.h, cell);
                mSrc.set(r.u, r.v, r.u + r.w, r.v + r.h);
                mDst.set(x, y, x + r.w * cell, y + r.h * cell);
                // A layer that is not being painted is shown faded, so it is
                // clear which one a touch will reach.
                mPixelPaint.setAlpha(mTarget == TARGET_BOTH || mTarget == layer ? 255 : 90);
                canvas.drawBitmap(mBitmap, mSrc, mDst, mPixelPaint);
            }
        }
        mPixelPaint.setAlpha(255);
    }

    private void drawSheet(Canvas canvas, float ox, float oy, float cell) {
        checker(canvas, ox, oy, SIZE, SIZE, cell);
        mSrc.set(0, 0, SIZE, SIZE);
        mDst.set(ox, oy, ox + SIZE * cell, oy + SIZE * cell);
        canvas.drawBitmap(mBitmap, mSrc, mDst, mPixelPaint);

        // Unused and locked texels are dimmed.
        boolean[] usable = new boolean[SIZE * SIZE];
        for (int layer = BASE; layer <= OVERLAY; layer++) {
            for (int part = 0; part < PART_COUNT; part++) {
                PisanKusSkinLayout.Box box = PisanKusSkinLayout.box(part, layer, mSlim);
                if (!editable(box)) continue;
                for (int f = 0; f < FACE_COUNT; f++) {
                    PisanKusSkinLayout.Rect r = PisanKusSkinLayout.face(box, f);
                    for (int y = r.v; y < r.v + r.h; y++)
                        for (int x = r.u; x < r.u + r.w; x++) usable[y * SIZE + x] = true;
                }
            }
        }
        mFill.setColor(0x8C000000);
        for (int i = 0; i < usable.length; i++) {
            if (usable[i]) continue;
            float x = ox + (i % SIZE) * cell, y = oy + (i / SIZE) * cell;
            canvas.drawRect(x, y, x + cell, y + cell, mFill);
        }

        if (cell >= 6) {
            mLine.setColor(0x14FFFFFF);
            for (int i = 0; i <= SIZE; i++) {
                canvas.drawLine(ox + i * cell, oy, ox + i * cell, oy + SIZE * cell, mLine);
                canvas.drawLine(ox, oy + i * cell, ox + SIZE * cell, oy + i * cell, mLine);
            }
        }
        mLine.setColor(0x8C14B8B8);
        for (int layer = BASE; layer <= OVERLAY; layer++) {
            for (int part = 0; part < PART_COUNT; part++) {
                PisanKusSkinLayout.Box box = PisanKusSkinLayout.box(part, layer, mSlim);
                for (int f = 0; f < FACE_COUNT; f++) {
                    PisanKusSkinLayout.Rect r = PisanKusSkinLayout.face(box, f);
                    canvas.drawRect(ox + r.u * cell, oy + r.v * cell, ox + (r.u + r.w) * cell, oy + (r.v + r.h) * cell, mLine);
                }
            }
        }
    }

    // ------------------------------------------------------------ touch

    /**
     * The texel under a point, with a key naming the face it is on, or null.
     * In the model view the outer layer is reached first when it is shown and
     * may be painted, as on the desktop editor.
     */
    @Nullable
    private int[] texelAt(float px, float py) {
        float cell = cell();
        float fx = (px - originX()) / cell, fy = (py - originY()) / cell;
        if (fx < 0 || fy < 0) return null;
        if (mMode == MODE_SHEET) {
            int x = (int) fx, y = (int) fy;
            if (x >= SIZE || y >= SIZE) return null;
            return new int[]{x, y, -1};
        }
        boolean back;
        if (fx < FIGURE_W) back = false;
        else if (fx >= FIGURE_W + GAP && fx < FIGURE_W * 2 + GAP) { back = true; fx -= FIGURE_W + GAP; }
        else return null;
        int face = back ? BACK : FRONT;
        for (int layer = OVERLAY; layer >= BASE; layer--) {
            for (int part = 0; part < PART_COUNT; part++) {
                PisanKusSkinLayout.Box box = PisanKusSkinLayout.box(part, layer, mSlim);
                if (!editable(box)) continue;
                PisanKusSkinLayout.Rect r = PisanKusSkinLayout.face(box, face);
                int[] at = place(part, back);
                int lx = (int) Math.floor(fx - at[0]), ly = (int) Math.floor(fy - at[1]);
                if (lx >= 0 && ly >= 0 && lx < r.w && ly < r.h) {
                    return new int[]{r.u + lx, r.v + ly, (layer * PART_COUNT + part) * FACE_COUNT + face};
                }
            }
        }
        return null;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        mScale.onTouchEvent(event);
        int action = event.getActionMasked();

        if (event.getPointerCount() > 1) {
            // A second finger means zoom and move, never paint: whatever the
            // first finger began is taken back.
            if (mStroking) {
                mStroking = false;
                if (!mUndo.isEmpty()) {
                    mPixels = mUndo.pop();
                    refreshBitmap();
                    notifyHistory();
                }
            }
            float focusX = (event.getX(0) + event.getX(1)) / 2f, focusY = (event.getY(0) + event.getY(1)) / 2f;
            if (mGesture && action == MotionEvent.ACTION_MOVE) {
                mPanX += focusX - mLastFocusX;
                mPanY += focusY - mLastFocusY;
                invalidate();
            }
            mLastFocusX = focusX;
            mLastFocusY = focusY;
            mGesture = true;
            return true;
        }

        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                mGesture = false;
                int[] texel = texelAt(event.getX(), event.getY());
                if (texel != null) begin(texel);
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (!mStroking || mGesture) return true;
                int[] texel = texelAt(event.getX(), event.getY());
                if (texel != null) extend(texel);
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                end();
                if (action == MotionEvent.ACTION_UP) performClick();
                return true;
        }
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void begin(int[] texel) {
        PisanKusSkinLayout.Region region = PisanKusSkinLayout.regionAt(texel[0], texel[1], mSlim);
        if (region == null || !editable(region.box)) return;

        if (mTool == TOOL_PICKER) {
            int picked = PisanKusSkinLayout.get(mPixels, texel[0], texel[1]);
            if ((picked >>> 24) != 0) {
                mColor = picked | 0xFF000000;
                if (mListener != null) mListener.onColorPicked(mColor);
            }
            return;
        }

        snapshot();
        if (mTool == TOOL_FILL) {
            boolean changed = PisanKusSkinLayout.floodFill(mPixels, texel[0], texel[1], mColor, region.rect) > 0;
            if (mMirror) {
                int[] m = PisanKusSkinLayout.mirror(texel[0], texel[1], mSlim);
                PisanKusSkinLayout.Region mr = m == null ? null : PisanKusSkinLayout.regionAt(m[0], m[1], mSlim);
                if (mr != null && !mHidden[mr.box.layer][mr.box.part]) {
                    changed |= PisanKusSkinLayout.floodFill(mPixels, m[0], m[1], mColor, mr.rect) > 0;
                }
            }
            if (changed) edited();
            else {
                mUndo.pop();
                notifyHistory();
            }
            return;
        }

        mStroking = true;
        mStrokeChanged = false;
        mTouched.clear();
        mStrokeLast = texel;
        paint(texel[0], texel[1]);
        refreshBitmap();
    }

    private void extend(int[] texel) {
        // Interpolated only on the same face: a line between two faces would
        // cut across texels nowhere near the finger.
        if (mStrokeLast != null && mStrokeLast[2] == texel[2]) {
            int x0 = mStrokeLast[0], y0 = mStrokeLast[1], x1 = texel[0], y1 = texel[1];
            int dx = Math.abs(x1 - x0), dy = -Math.abs(y1 - y0);
            int sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1, err = dx + dy;
            while (true) {
                paint(x0, y0);
                if (x0 == x1 && y0 == y1) break;
                int e2 = 2 * err;
                if (e2 >= dy) { err += dy; x0 += sx; }
                if (e2 <= dx) { err += dx; y0 += sy; }
            }
        } else {
            paint(texel[0], texel[1]);
        }
        mStrokeLast = texel;
        refreshBitmap();
    }

    private void end() {
        if (!mStroking) return;
        mStroking = false;
        if (mStrokeChanged) edited();
        else {
            if (!mUndo.isEmpty()) mUndo.pop();
            notifyHistory();
        }
    }

    /** Applies the current tool to one texel and its brush, plus the mirror. */
    private void paint(int x, int y) {
        PisanKusSkinLayout.Region region = PisanKusSkinLayout.regionAt(x, y, mSlim);
        if (region == null || !editable(region.box)) return;

        List<int[]> spots = new ArrayList<>();
        int half = (mBrush - 1) / 2;
        for (int dy = -half; dy < mBrush - half; dy++) {
            for (int dx = -half; dx < mBrush - half; dx++) {
                if (region.rect.contains(x + dx, y + dy)) spots.add(new int[]{x + dx, y + dy});
            }
        }
        if (mMirror) {
            for (int[] spot : new ArrayList<>(spots)) {
                int[] m = PisanKusSkinLayout.mirror(spot[0], spot[1], mSlim);
                PisanKusSkinLayout.Region mr = m == null ? null : PisanKusSkinLayout.regionAt(m[0], m[1], mSlim);
                if (mr != null && !mHidden[mr.box.layer][mr.box.part]) spots.add(m);
            }
        }

        for (int[] spot : spots) {
            int before = PisanKusSkinLayout.get(mPixels, spot[0], spot[1]);
            int after;
            switch (mTool) {
                case TOOL_ERASER: after = 0; break;
                case TOOL_NOISE: after = PisanKusSkinLayout.shade(mColor, (mRandom.nextFloat() - 0.5f) * 0.24f); break;
                case TOOL_SHADE: {
                    // Once per texel per stroke, or a scrub would burn it black.
                    int key = spot[1] * SIZE + spot[0];
                    if (mTouched.contains(key) || (before >>> 24) == 0) continue;
                    mTouched.add(key);
                    after = PisanKusSkinLayout.shade(before, mLighten ? 0.12f : -0.12f);
                    break;
                }
                default: after = mColor;
            }
            if (after == before) continue;
            PisanKusSkinLayout.set(mPixels, spot[0], spot[1], after);
            mStrokeChanged = true;
        }
    }

    /** Readable label colour for a swatch, so a white swatch still shows its tick. */
    public static int onColor(int color) {
        int r = Color.red(color), g = Color.green(color), b = Color.blue(color);
        return (r * 299 + g * 587 + b * 114) / 1000 > 150 ? Color.BLACK : Color.WHITE;
    }
}
