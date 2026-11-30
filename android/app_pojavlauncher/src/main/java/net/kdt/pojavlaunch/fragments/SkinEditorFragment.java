package net.kdt.pojavlaunch.fragments;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.TooltipCompat;
import androidx.fragment.app.Fragment;

import net.kdt.pojavlaunch.PisanKusSkinEditorView;
import net.kdt.pojavlaunch.PisanKusSkinHistory;
import net.kdt.pojavlaunch.PisanKusSkinLayout;
import net.kdt.pojavlaunch.PisanKusSkinLibrary;
import net.kdt.pojavlaunch.PisanKusSkins;
import net.kdt.pojavlaunch.PojavApplication;
import net.kdt.pojavlaunch.PojavProfile;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.colorselector.ColorSelector;
import net.kdt.pojavlaunch.contracts.OpenDocumentWithExtension;
import net.kdt.pojavlaunch.value.MinecraftAccount;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * The skin editor: the desktop launcher's editor (`SkinEditor.tsx`) for a
 * touch screen. Same tools, same layers, same mirror and fill rules; the
 * canvas is {@link PisanKusSkinEditorView}.
 */
public class SkinEditorFragment extends Fragment {
    public static final String TAG = "SkinEditorFragment";
    public static final String ARG_PNG = "png";
    public static final String ARG_SLIM = "slim";
    public static final String ARG_NAME = "name";

    private static final int[] PALETTE = {
            0xFF000000, 0xFF3F3F3F, 0xFF7F7F7F, 0xFFBFBFBF, 0xFFFFFFFF, 0xFFC8996F, 0xFF8D5A3B, 0xFF4A2F22,
            0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047, 0xFF14B8B8, 0xFF1E88E5, 0xFF3C3F9C, 0xFF8E24AA
    };
    private static final int[] PART_NAMES = {
            R.string.pisan_editor_part_head, R.string.pisan_editor_part_body,
            R.string.pisan_editor_part_right_arm, R.string.pisan_editor_part_left_arm,
            R.string.pisan_editor_part_right_leg, R.string.pisan_editor_part_left_leg
    };

    private PisanKusSkinEditorView mCanvas;
    private EditText mName;
    private View mColorSwatch;
    private ImageButton mUndo, mRedo;
    private TextView mShadeToggle;
    private final List<ImageButton> mToolButtons = new ArrayList<>();
    private final List<TextView> mBrushChips = new ArrayList<>();
    private final List<TextView> mTargetChips = new ArrayList<>();
    private final List<TextView> mModeChips = new ArrayList<>();
    private final List<TextView> mModelChips = new ArrayList<>();
    private final List<TextView> mPartChips = new ArrayList<>();
    private final List<Integer> mRecent = new ArrayList<>();
    private LinearLayout mPalette;
    private ColorSelector mColorSelector;
    private Context mContext;
    private boolean mDirty;
    private final OnBackPressedCallback mBack = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            confirmClose();
        }
    };

    private ActivityResultLauncher<Object> mImport;
    private ActivityResultLauncher<String> mExport;

    public SkinEditorFragment() {
        super(R.layout.fragment_pisan_skin_editor);
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mImport = registerForActivityResult(new OpenDocumentWithExtension("png"), this::onImported);
        mExport = registerForActivityResult(new ActivityResultContracts.CreateDocument(), this::onExported);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        mContext = requireContext().getApplicationContext();
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), mBack);

        mCanvas = view.findViewById(R.id.pk_editor_canvas);
        mName = view.findViewById(R.id.pk_editor_name);

        Bundle args = getArguments();
        boolean slim = args != null && args.getBoolean(ARG_SLIM);
        mCanvas.setSlim(slim);
        mName.setText(args != null && args.getString(ARG_NAME) != null
                ? args.getString(ARG_NAME) : getString(R.string.pisan_editor_new_skin));
        byte[] png = args == null ? null : args.getByteArray(ARG_PNG);
        if (png != null) {
            Bitmap skin = BitmapFactory.decodeByteArray(png, 0, png.length);
            if (skin != null) mCanvas.load(skin);
        }

        mCanvas.setListener(new PisanKusSkinEditorView.Listener() {
            @Override
            public void onEdited() {
                setDirty(true);
            }

            @Override
            public void onColorPicked(int color) {
                chooseColor(color);
                // The picker hands back to the tool that was in use.
                selectTool(PisanKusSkinEditorView.TOOL_PENCIL);
            }

            @Override
            public void onHistoryChanged(boolean canUndo, boolean canRedo) {
                if (mUndo != null) mUndo.setAlpha(canUndo ? 1f : 0.35f);
                if (mRedo != null) mRedo.setAlpha(canRedo ? 1f : 0.35f);
            }
        });

        view.findViewById(R.id.pk_editor_close).setOnClickListener(v -> confirmClose());
        view.findViewById(R.id.pk_editor_import).setOnClickListener(v -> mImport.launch(null));
        view.findViewById(R.id.pk_editor_export).setOnClickListener(v -> mExport.launch(fileName()));
        view.findViewById(R.id.pk_editor_save).setOnClickListener(v -> saveToLibrary());
        Button apply = view.findViewById(R.id.pk_editor_apply);
        MinecraftAccount account = PojavProfile.getCurrentProfileContent(requireContext(), null);
        boolean canApply = account != null && !account.isLocal() && !account.isDemo();
        apply.setEnabled(canApply);
        apply.setAlpha(canApply ? 1f : 0.4f);
        apply.setOnClickListener(v -> applyToAccount(account));

        buildTools(view.findViewById(R.id.pk_editor_tools));
        buildSettings(view.findViewById(R.id.pk_editor_settings));

        mColorSelector = new ColorSelector(requireContext(), view.findViewById(R.id.pk_editor_root), this::chooseColor);
        mColorSelector.setAlphaEnabled(false);
        mColorSelector.setEndButtonListener(android.R.string.ok, v -> {
            remember(mCanvas.getColor());
            mColorSelector.disappear(false);
        });
    }

    // --------------------------------------------------------------- UI

    private int dp(float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()));
    }

    private void buildTools(LinearLayout column) {
        addTool(column, PisanKusSkinEditorView.TOOL_PENCIL, R.drawable.pk_tool_pencil, R.string.pisan_editor_tool_pencil);
        addTool(column, PisanKusSkinEditorView.TOOL_ERASER, R.drawable.pk_tool_eraser, R.string.pisan_editor_tool_eraser);
        addTool(column, PisanKusSkinEditorView.TOOL_PICKER, R.drawable.pk_tool_picker, R.string.pisan_editor_tool_picker);
        addTool(column, PisanKusSkinEditorView.TOOL_FILL, R.drawable.pk_tool_bucket, R.string.pisan_editor_tool_fill);
        addTool(column, PisanKusSkinEditorView.TOOL_NOISE, R.drawable.pk_tool_noise, R.string.pisan_editor_tool_noise);
        addTool(column, PisanKusSkinEditorView.TOOL_SHADE, R.drawable.pk_tool_contrast, R.string.pisan_editor_tool_shade);
        mUndo = iconButton(column, R.drawable.pk_tool_undo, R.string.pisan_editor_undo);
        mUndo.setOnClickListener(v -> mCanvas.undo());
        mRedo = iconButton(column, R.drawable.pk_tool_redo, R.string.pisan_editor_redo);
        mRedo.setOnClickListener(v -> mCanvas.redo());
        mUndo.setAlpha(0.35f);
        mRedo.setAlpha(0.35f);
        selectTool(PisanKusSkinEditorView.TOOL_PENCIL);
    }

    private ImageButton iconButton(LinearLayout column, @DrawableRes int icon, @StringRes int label) {
        ImageButton button = new ImageButton(requireContext());
        button.setImageResource(icon);
        button.setImageTintList(ColorStateList.valueOf(getResources().getColor(R.color.primary_text)));
        button.setBackgroundResource(R.drawable.pk_chip);
        button.setContentDescription(getString(label));
        TooltipCompat.setTooltipText(button, getString(label));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(40), dp(40));
        params.bottomMargin = dp(5);
        column.addView(button, params);
        return button;
    }

    private void addTool(LinearLayout column, int tool, @DrawableRes int icon, @StringRes int label) {
        ImageButton button = iconButton(column, icon, label);
        button.setTag(tool);
        button.setOnClickListener(v -> selectTool(tool));
        mToolButtons.add(button);
    }

    private void selectTool(int tool) {
        mCanvas.setTool(tool);
        for (ImageButton button : mToolButtons) button.setSelected((int) button.getTag() == tool);
        if (mShadeToggle != null) mShadeToggle.setVisibility(tool == PisanKusSkinEditorView.TOOL_SHADE ? View.VISIBLE : View.GONE);
    }

    private TextView section(LinearLayout parent, @StringRes int title) {
        TextView view = new TextView(requireContext());
        view.setText(title);
        view.setTextColor(getResources().getColor(R.color.accent));
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(parent.getChildCount() == 0 ? 0 : 10);
        params.bottomMargin = dp(4);
        parent.addView(view, params);
        return view;
    }

    private LinearLayout row(LinearLayout parent) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private TextView chip(LinearLayout row, CharSequence text, View.OnClickListener listener) {
        TextView chip = new TextView(requireContext());
        chip.setText(text);
        chip.setTextColor(getResources().getColor(R.color.primary_text));
        chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        chip.setGravity(Gravity.CENTER);
        chip.setBackgroundResource(R.drawable.pk_chip);
        chip.setPadding(dp(10), dp(6), dp(10), dp(6));
        chip.setOnClickListener(listener);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMarginEnd(dp(5));
        params.bottomMargin = dp(5);
        row.addView(chip, params);
        return chip;
    }

    private static void selectOnly(List<TextView> chips, int index) {
        for (int i = 0; i < chips.size(); i++) chips.get(i).setSelected(i == index);
    }

    private void buildSettings(LinearLayout panel) {
        // Colour: the current one opens the picker; the swatches are recent
        // colours first, then a fixed palette.
        section(panel, R.string.pisan_editor_color);
        LinearLayout colorRow = row(panel);
        mColorSwatch = new View(requireContext());
        mColorSwatch.setContentDescription(getString(R.string.pisan_editor_color));
        mColorSwatch.setOnClickListener(v -> mColorSelector.show(true, mCanvas.getColor()));
        colorRow.addView(mColorSwatch, new LinearLayout.LayoutParams(dp(44), dp(32)));
        HorizontalScrollView scroller = new HorizontalScrollView(requireContext());
        scroller.setHorizontalScrollBarEnabled(false);
        mPalette = new LinearLayout(requireContext());
        scroller.addView(mPalette);
        LinearLayout.LayoutParams scrollerParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        scrollerParams.setMarginStart(dp(8));
        colorRow.addView(scroller, scrollerParams);
        chooseColor(mCanvas.getColor());

        section(panel, R.string.pisan_editor_brush);
        LinearLayout brushRow = row(panel);
        for (int size = 1; size <= 3; size++) {
            final int brush = size;
            mBrushChips.add(chip(brushRow, size + "×" + size, v -> {
                mCanvas.setBrush(brush);
                selectOnly(mBrushChips, brush - 1);
            }));
        }
        selectOnly(mBrushChips, 0);
        LinearLayout optionRow = row(panel);
        TextView mirror = chip(optionRow, getString(R.string.pisan_editor_mirror), null);
        mirror.setOnClickListener(v -> {
            mirror.setSelected(!mirror.isSelected());
            mCanvas.setMirror(mirror.isSelected());
        });
        mShadeToggle = chip(optionRow, getString(R.string.pisan_editor_darken), null);
        mShadeToggle.setOnClickListener(v -> {
            boolean lighten = !mShadeToggle.isSelected();
            mShadeToggle.setSelected(lighten);
            mShadeToggle.setText(lighten ? R.string.pisan_editor_lighten : R.string.pisan_editor_darken);
            mCanvas.setLighten(lighten);
        });
        mShadeToggle.setVisibility(View.GONE);

        section(panel, R.string.pisan_editor_view);
        LinearLayout modeRow = row(panel);
        mModeChips.add(chip(modeRow, getString(R.string.pisan_editor_view_model), v -> {
            mCanvas.setMode(PisanKusSkinEditorView.MODE_MODEL);
            selectOnly(mModeChips, 0);
        }));
        mModeChips.add(chip(modeRow, getString(R.string.pisan_editor_view_sheet), v -> {
            mCanvas.setMode(PisanKusSkinEditorView.MODE_SHEET);
            selectOnly(mModeChips, 1);
        }));
        selectOnly(mModeChips, 0);
        LinearLayout modelRow = row(panel);
        mModelChips.add(chip(modelRow, getString(R.string.pisan_skin_variant_classic), v -> {
            mCanvas.setSlim(false);
            selectOnly(mModelChips, 0);
        }));
        mModelChips.add(chip(modelRow, getString(R.string.pisan_skin_variant_slim), v -> {
            mCanvas.setSlim(true);
            selectOnly(mModelChips, 1);
        }));
        selectOnly(mModelChips, mCanvas.isSlim() ? 1 : 0);

        section(panel, R.string.pisan_editor_target);
        LinearLayout targetRow = row(panel);
        int[] targets = {PisanKusSkinEditorView.TARGET_BOTH, PisanKusSkinLayout.BASE, PisanKusSkinLayout.OVERLAY};
        int[] targetNames = {R.string.pisan_editor_target_all, R.string.pisan_editor_layer_inner, R.string.pisan_editor_layer_outer};
        for (int i = 0; i < targets.length; i++) {
            final int index = i;
            mTargetChips.add(chip(targetRow, getString(targetNames[i]), v -> {
                mCanvas.setTarget(targets[index]);
                selectOnly(mTargetChips, index);
            }));
        }
        selectOnly(mTargetChips, 0);
        TextView targetHint = new TextView(requireContext());
        targetHint.setText(R.string.pisan_editor_target_hint);
        targetHint.setTextColor(getResources().getColor(R.color.secondary_text));
        targetHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        panel.addView(targetHint);

        // Each part on each layer can be hidden on its own, as on the desktop
        // editor's figures. A hidden part cannot be painted either.
        section(panel, R.string.pisan_editor_parts);
        LinearLayout header = row(panel);
        TextView spacer = new TextView(requireContext());
        header.addView(spacer, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        chip(header, getString(R.string.pisan_editor_layer_inner), v -> toggleLayer(PisanKusSkinLayout.BASE));
        chip(header, getString(R.string.pisan_editor_layer_outer), v -> toggleLayer(PisanKusSkinLayout.OVERLAY));
        for (int part = 0; part < PisanKusSkinLayout.PART_COUNT; part++) {
            LinearLayout partRow = row(panel);
            TextView name = new TextView(requireContext());
            name.setText(PART_NAMES[part]);
            name.setTextColor(getResources().getColor(R.color.primary_text));
            partRow.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            for (int layer = PisanKusSkinLayout.BASE; layer <= PisanKusSkinLayout.OVERLAY; layer++) {
                final int l = layer, p = part;
                TextView toggle = chip(partRow, "●", null);
                toggle.setTag(new int[]{l, p});
                toggle.setSelected(true);
                toggle.setOnClickListener(v -> {
                    boolean visible = !toggle.isSelected();
                    toggle.setSelected(visible);
                    toggle.setText(visible ? "●" : "○");
                    mCanvas.setHidden(l, p, !visible);
                });
                mPartChips.add(toggle);
            }
        }

        LinearLayout clearRow = row(panel);
        chip(clearRow, getString(R.string.pisan_editor_clear_outer), v -> mCanvas.clearLayer(PisanKusSkinLayout.OVERLAY));
        chip(clearRow, getString(R.string.pisan_editor_start_over), v ->
                mCanvas.replace(PisanKusSkinLayout.template(mCanvas.isSlim())));
    }

    /** Hides the whole layer, or shows it again when all of it is hidden. */
    private void toggleLayer(int layer) {
        boolean allHidden = true;
        for (int part = 0; part < PisanKusSkinLayout.PART_COUNT; part++) allHidden &= mCanvas.isHidden(layer, part);
        for (TextView toggle : mPartChips) {
            int[] tag = (int[]) toggle.getTag();
            if (tag[0] != layer) continue;
            toggle.setSelected(allHidden);
            toggle.setText(allHidden ? "●" : "○");
            mCanvas.setHidden(layer, tag[1], !allHidden);
        }
    }

    private void chooseColor(int color) {
        mCanvas.setColor(color);
        GradientDrawable swatch = new GradientDrawable();
        swatch.setColor(color | 0xFF000000);
        swatch.setCornerRadius(dp(6));
        swatch.setStroke(dp(1), getResources().getColor(R.color.border_soft));
        mColorSwatch.setBackground(swatch);
        renderPalette();
    }

    private void remember(int color) {
        mRecent.remove((Integer) color);
        mRecent.add(0, color);
        while (mRecent.size() > 8) mRecent.remove(mRecent.size() - 1);
        renderPalette();
    }

    private void renderPalette() {
        if (mPalette == null) return;
        mPalette.removeAllViews();
        List<Integer> colors = new ArrayList<>(mRecent);
        for (int color : PALETTE) if (!colors.contains(color)) colors.add(color);
        for (int color : colors) {
            TextView swatch = new TextView(requireContext());
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(color);
            shape.setCornerRadius(dp(5));
            boolean current = color == mCanvas.getColor();
            shape.setStroke(dp(current ? 2 : 1), current ? getResources().getColor(R.color.accent) : 0x33FFFFFF);
            swatch.setBackground(shape);
            swatch.setOnClickListener(v -> {
                chooseColor(color);
                int tool = mCanvas.getTool();
                if (tool == PisanKusSkinEditorView.TOOL_ERASER || tool == PisanKusSkinEditorView.TOOL_PICKER) {
                    selectTool(PisanKusSkinEditorView.TOOL_PENCIL);
                }
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(26), dp(26));
            params.setMarginEnd(dp(4));
            mPalette.addView(swatch, params);
        }
    }

    private void setDirty(boolean dirty) {
        mDirty = dirty;
        mBack.setEnabled(dirty);
    }

    // ---------------------------------------------------------- actions

    private String fileName() {
        String name = mName.getText().toString().trim().replaceAll("[\\\\/:*?\"<>|]+", "_");
        return (name.isEmpty() ? "skin" : name) + ".png";
    }

    private byte[] encode() {
        Bitmap bitmap = mCanvas.export();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        bitmap.recycle();
        return out.toByteArray();
    }

    private String variant() {
        return mCanvas.isSlim() ? PisanKusSkins.SLIM : PisanKusSkins.CLASSIC;
    }

    private void toast(@StringRes int message) {
        Toast.makeText(mContext, message, Toast.LENGTH_SHORT).show();
    }

    private void toast(Exception e) {
        Toast.makeText(mContext, e.getMessage() == null ? e.toString() : e.getMessage(), Toast.LENGTH_LONG).show();
    }

    private void saveToLibrary() {
        try {
            PisanKusSkinLibrary.add(mContext, encode(), mName.getText().toString(), variant());
            setDirty(false);
            toast(R.string.pisan_editor_saved);
        } catch (Exception e) {
            toast(e);
        }
    }

    private void onExported(@Nullable Uri uri) {
        if (uri == null) return;
        try (OutputStream out = mContext.getContentResolver().openOutputStream(uri)) {
            if (out == null) throw new Exception(getString(R.string.pisan_skin_file_open_failed));
            out.write(encode());
            toast(R.string.pisan_editor_downloaded);
        } catch (Exception e) {
            toast(e);
        }
    }

    private void onImported(@Nullable Uri uri) {
        if (uri == null) return;
        try (InputStream in = mContext.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new Exception(getString(R.string.pisan_skin_file_open_failed));
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int count;
            while ((count = in.read(chunk)) != -1) buffer.write(chunk, 0, count);
            byte[] png = buffer.toByteArray();
            PisanKusSkins.assertValidSkin(png);
            Bitmap skin = BitmapFactory.decodeByteArray(png, 0, png.length);
            if (skin == null) throw new Exception(getString(R.string.pisan_skin_not_png));
            int[] pixels = new int[PisanKusSkinLayout.SIZE * PisanKusSkinLayout.SIZE];
            skin.getPixels(pixels, 0, PisanKusSkinLayout.SIZE, 0, 0, PisanKusSkinLayout.SIZE, skin.getHeight());
            if (skin.getHeight() < PisanKusSkinLayout.SIZE) PisanKusSkinLayout.upgradeLegacy(pixels);
            skin.recycle();
            mCanvas.replace(pixels);
            String name = Tools.getFileName(mContext, uri);
            if (name != null) mName.setText(name.replaceAll("(?i)\\.png$", ""));
        } catch (Exception e) {
            toast(e);
        }
    }

    private void applyToAccount(@Nullable MinecraftAccount account) {
        if (account == null || account.isLocal()) return;
        final byte[] png = encode();
        final String variant = variant();
        final String name = fileName();
        Toast.makeText(mContext, R.string.pisan_skin_uploading, Toast.LENGTH_SHORT).show();
        PojavApplication.sExecutorService.execute(() -> {
            try {
                PisanKusSkins.upload(account.accessToken, png, name, variant);
                account.updateSkinFace();
                PisanKusSkinHistory.record(mContext, account.accessToken, account.username, PisanKusSkinHistory.SOURCE_EDITOR);
                Tools.runOnUiThread(() -> {
                    if (isAdded()) setDirty(false);
                    toast(R.string.pisan_skin_applied);
                });
            } catch (Exception e) {
                Tools.runOnUiThread(() -> toast(e));
            }
        });
    }

    private void confirmClose() {
        if (!mDirty) {
            close();
            return;
        }
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.pisan_editor_close)
                .setMessage(R.string.pisan_editor_unsaved)
                .setPositiveButton(R.string.pisan_editor_close_without_saving, (d, w) -> close())
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void close() {
        mBack.setEnabled(false);
        requireActivity().getSupportFragmentManager().popBackStack();
    }

}
