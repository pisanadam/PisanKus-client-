package net.kdt.pojavlaunch.fragments;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import net.kdt.pojavlaunch.PisanKusSkinHistory;
import net.kdt.pojavlaunch.PisanKusSkinLibrary;
import net.kdt.pojavlaunch.PisanKusSkinPreview;
import net.kdt.pojavlaunch.PisanKusSkins;
import net.kdt.pojavlaunch.PisanKusText;
import net.kdt.pojavlaunch.PojavApplication;
import net.kdt.pojavlaunch.PojavProfile;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.contracts.OpenDocumentWithExtension;
import net.kdt.pojavlaunch.value.MinecraftAccount;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Skin changing, with the same pieces the desktop launcher's skin page has: the
 * account's current skin, a library of the player's own, and their capes.
 *
 * The skin belongs to the Microsoft account, not to this device: it is read
 * from and written to Mojang's profile service, so it is the same skin the
 * desktop launcher shows and the same one other players see. Only the library
 * is local, and it holds copies of the files rather than links to them — a
 * picture picked from the gallery can be moved or deleted by the phone at any
 * time.
 */
public class SkinFragment extends Fragment {
    public static final String TAG = "SkinFragment";
    /** Enough to fill the preview on a phone without blurring the pixels. */
    private static final int PREVIEW_SCALE = 8;
    private static final int THUMB_SCALE = 3;

    private ImageView mPreview;
    private TextView mStatus;
    private TextView mUsername;
    private TextView mLibraryHint;
    private TextView mCapesHint;
    private RadioGroup mVariantGroup;
    private Button mApplyButton;
    private Button mPickButton;
    private Button mResetButton;
    private Button mSaveButton;
    private RecyclerView mLibraryList;
    private RecyclerView mCapesList;
    private TextView mHistoryHint;
    private Button mHistoryClear;
    private View mCapesSection;

    private ActivityResultLauncher<Object> mPicker;
    private ActivityResultLauncher<String> mExporter;
    /** The bytes waiting for the save dialog to say where they go. */
    private byte[] mExportPending;
    /**
     * A context that outlives the screen.
     *
     * Every piece of work here — reading the account's skin, saving to the
     * library, rendering a thumbnail — runs off the main thread and can finish
     * after the player has left. Reaching for the fragment's own context at
     * that point throws "not attached to a context", so the background paths
     * use this instead and only the UI updates check that the screen is still
     * there.
     */
    private Context mContext;
    private MinecraftAccount mAccount;
    /** The picked or selected file, held until the player presses apply. */
    private byte[] mPending;
    private String mPendingName;
    /** Where the pending skin came from, for its line in the history. */
    private String mPendingSource = PisanKusSkinHistory.SOURCE_FILE;
    /** The account's current skin bytes, so it can be saved into the library. */
    private byte[] mCurrent;

    private final LibraryAdapter mLibraryAdapter = new LibraryAdapter();
    private final CapeAdapter mCapeAdapter = new CapeAdapter();
    private final HistoryAdapter mHistoryAdapter = new HistoryAdapter();
    /** False for offline accounts: the library and the editor work, Mojang does not. */
    private boolean mOnline;

    public SkinFragment() {
        super(R.layout.fragment_pisan_skin);
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mPicker = registerForActivityResult(new OpenDocumentWithExtension("png"), this::onPicked);
        mExporter = registerForActivityResult(new ActivityResultContracts.CreateDocument(), this::onExported);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        mContext = requireContext().getApplicationContext();
        mPreview = view.findViewById(R.id.pisan_skin_preview);
        mStatus = view.findViewById(R.id.pisan_skin_status);
        mUsername = view.findViewById(R.id.pisan_skin_username);
        mLibraryHint = view.findViewById(R.id.pisan_skin_library_hint);
        mCapesHint = view.findViewById(R.id.pisan_skin_capes_hint);
        mVariantGroup = view.findViewById(R.id.pisan_skin_variant);
        mApplyButton = view.findViewById(R.id.pisan_skin_apply);
        mPickButton = view.findViewById(R.id.pisan_skin_pick);
        mResetButton = view.findViewById(R.id.pisan_skin_reset);
        mSaveButton = view.findViewById(R.id.pisan_skin_save);

        mLibraryList = view.findViewById(R.id.pisan_skin_library_list);
        mLibraryList.setLayoutManager(new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false));
        mLibraryList.setAdapter(mLibraryAdapter);
        mCapesList = view.findViewById(R.id.pisan_skin_capes_list);
        mCapesList.setLayoutManager(new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false));
        mCapesList.setAdapter(mCapeAdapter);
        mCapesSection = view.findViewById(R.id.pisan_skin_capes_section);
        mHistoryHint = view.findViewById(R.id.pisan_skin_history_hint);
        mHistoryClear = view.findViewById(R.id.pisan_skin_history_clear);
        RecyclerView historyList = view.findViewById(R.id.pisan_skin_history_list);
        historyList.setLayoutManager(new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false));
        historyList.setAdapter(mHistoryAdapter);
        mHistoryClear.setOnClickListener(v -> confirmClearHistory());
        view.findViewById(R.id.pisan_skin_editor).setOnClickListener(v -> openEditor());

        mPickButton.setOnClickListener(v -> mPicker.launch(null));
        mApplyButton.setOnClickListener(v -> apply());
        mResetButton.setOnClickListener(v -> reset());
        mSaveButton.setOnClickListener(v -> saveToLibrary());
        mApplyButton.setEnabled(false);
        mSaveButton.setEnabled(false);

        mAccount = PojavProfile.getCurrentProfileContent(requireContext(), null);
        if (mAccount == null || mAccount.isDemo()) {
            Tools.hasNoOnlineProfileDialog(requireActivity());
            return;
        }
        mOnline = !mAccount.isLocal();
        mUsername.setText(mAccount.username);
        reloadLibrary();
        reloadHistory();
        if (mOnline) {
            loadCurrent();
        } else {
            // An offline account has no Mojang profile to put a skin on. The
            // editor and the library still work, as on the desktop launcher.
            mStatus.setText(R.string.pisan_skin_offline);
            mApplyButton.setVisibility(View.GONE);
            mResetButton.setVisibility(View.GONE);
            mSaveButton.setVisibility(View.GONE);
            mCapesSection.setVisibility(View.GONE);
        }
    }

    /** Reads the account's active skin and capes, and shows them. */
    private void loadCurrent() {
        mStatus.setText(R.string.pisan_skin_loading);
        PojavApplication.sExecutorService.execute(() -> {
            try {
                PisanKusSkins.SkinInfo info = PisanKusSkins.current(mAccount.accessToken);
                final byte[] skin = info.skinUrl == null ? null : PisanKusSkins.download(info.skinUrl);
                final Bitmap preview = skin == null
                        ? null
                        : render(skin, PisanKusSkins.SLIM.equals(info.variant));
                final List<CapeItem> capes = loadCapes(info);
                Tools.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    mCurrent = skin;
                    mSaveButton.setEnabled(skin != null);
                    mVariantGroup.check(PisanKusSkins.SLIM.equals(info.variant)
                            ? R.id.pisan_skin_variant_slim
                            : R.id.pisan_skin_variant_classic);
                    if (preview != null) mPreview.setImageBitmap(preview);
                    mStatus.setText(info.skinUrl == null
                            ? getString(R.string.pisan_skin_none)
                            : getString(R.string.pisan_skin_current));
                    mCapeAdapter.replace(capes);
                    mCapesHint.setText(info.capes.isEmpty()
                            ? getString(R.string.pisan_skin_capes_empty)
                            : getString(R.string.pisan_skin_capes_hint));
                });
            } catch (Exception e) {
                showError(e);
            }
        });
    }

    /**
     * Capes come with their own textures, fetched here so the list shows the
     * cape rather than its name. A cape whose image will not load still gets a
     * row — the player can put it on regardless.
     */
    private List<CapeItem> loadCapes(PisanKusSkins.SkinInfo info) {
        List<CapeItem> items = new ArrayList<>();
        items.add(new CapeItem(null, mContext.getString(R.string.pisan_skin_cape_none), null,
                info.capes.stream().noneMatch(cape -> cape.active)));
        for (PisanKusSkins.Cape cape : info.capes) {
            Bitmap image = null;
            try {
                byte[] data = PisanKusSkins.download(cape.url);
                Bitmap texture = BitmapFactory.decodeByteArray(data, 0, data.length);
                if (texture != null) {
                    image = PisanKusSkinPreview.cape(texture, THUMB_SCALE);
                    texture.recycle();
                }
            } catch (Exception ignored) {
                // An image that will not load is not worth an error screen.
            }
            items.add(new CapeItem(cape.id, cape.name, image, cape.active));
        }
        return items;
    }

    private void reloadLibrary() {
        List<PisanKusSkinLibrary.Entry> entries = PisanKusSkinLibrary.list(requireContext());
        mLibraryAdapter.replace(entries);
        mLibraryHint.setText(entries.isEmpty()
                ? getString(R.string.pisan_skin_library_empty)
                : getString(R.string.pisan_skin_library_hint));
    }

    private void onPicked(@Nullable Uri uri) {
        if (uri == null) return;
        PojavApplication.sExecutorService.execute(() -> {
            try {
                byte[] png = readAll(uri);
                // Checked here rather than on send: the service answers a bare
                // 400 for a wrong-sized image, which explains nothing.
                PisanKusSkins.assertValidSkin(png);
                final Bitmap preview = render(png, isSlimSelected());
                // A picked skin goes into the library straight away: a player
                // who found a skin once should not have to find the file again.
                PisanKusSkinLibrary.add(mContext, png,
                        Tools.getFileName(mContext, uri),
                        isSlimSelected() ? PisanKusSkins.SLIM : PisanKusSkins.CLASSIC);
                Tools.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    mPending = png;
                    mPendingName = uri.getLastPathSegment();
                    mPendingSource = PisanKusSkinHistory.SOURCE_FILE;
                    if (preview != null) mPreview.setImageBitmap(preview);
                    mApplyButton.setEnabled(mOnline);
                    mStatus.setText(mOnline ? R.string.pisan_skin_picked : R.string.pisan_skin_offline);
                    reloadLibrary();
                });
            } catch (Exception e) {
                showError(e);
            }
        });
    }

    private void select(PisanKusSkinLibrary.Entry entry) {
        PojavApplication.sExecutorService.execute(() -> {
            try {
                byte[] png = PisanKusSkinLibrary.bytes(mContext, entry);
                final Bitmap preview = render(png, PisanKusSkins.SLIM.equals(entry.variant));
                Tools.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    mPending = png;
                    mPendingName = entry.name + ".png";
                    mPendingSource = PisanKusSkinHistory.SOURCE_LIBRARY;
                    mVariantGroup.check(PisanKusSkins.SLIM.equals(entry.variant)
                            ? R.id.pisan_skin_variant_slim
                            : R.id.pisan_skin_variant_classic);
                    if (preview != null) mPreview.setImageBitmap(preview);
                    mApplyButton.setEnabled(mOnline);
                    mStatus.setText(mOnline ? R.string.pisan_skin_picked : R.string.pisan_skin_offline);
                });
            } catch (Exception e) {
                showError(e);
            }
        });
    }

    /** What a held library skin can do: the desktop shelf's hover buttons. */
    private void libraryActions(PisanKusSkinLibrary.Entry entry) {
        String[] actions = {
                getString(R.string.pisan_editor_edit),
                getString(R.string.pisan_editor_download),
                getString(R.string.pisan_skin_delete_title)
        };
        new AlertDialog.Builder(requireContext())
                .setTitle(entry.name)
                .setItems(actions, (d, which) -> {
                    try {
                        if (which == 0) {
                            edit(PisanKusSkinLibrary.bytes(mContext, entry), PisanKusSkins.SLIM.equals(entry.variant), entry.name);
                        } else if (which == 1) {
                            export(PisanKusSkinLibrary.bytes(mContext, entry), entry.name);
                        } else {
                            confirmDelete(entry);
                        }
                    } catch (Exception e) {
                        showError(e);
                    }
                })
                .show();
    }

    private void openEditor() {
        if (mPending != null) {
            edit(mPending, isSlimSelected(), mPendingName == null ? null : mPendingName.replaceAll("(?i)\\.png$", ""));
        } else {
            edit(mCurrent, isSlimSelected(), mCurrent == null ? null : mAccount.username);
        }
    }

    private void edit(@Nullable byte[] png, boolean slim, @Nullable String name) {
        Bundle args = new Bundle();
        if (png != null) args.putByteArray(SkinEditorFragment.ARG_PNG, png);
        args.putBoolean(SkinEditorFragment.ARG_SLIM, slim);
        if (name != null) args.putString(SkinEditorFragment.ARG_NAME, name);
        Tools.swapFragment(requireActivity(), SkinEditorFragment.class, SkinEditorFragment.TAG, args);
    }

    private void export(byte[] png, String name) {
        mExportPending = png;
        mExporter.launch(name.replaceAll("[\\\\/:*?\"<>|]+", "_") + ".png");
    }

    private void onExported(@Nullable Uri uri) {
        byte[] png = mExportPending;
        mExportPending = null;
        if (uri == null || png == null) return;
        try (OutputStream out = mContext.getContentResolver().openOutputStream(uri)) {
            if (out == null) throw new Exception(getString(R.string.pisan_skin_file_open_failed));
            out.write(png);
            mStatus.setText(R.string.pisan_editor_downloaded);
        } catch (Exception e) {
            showError(e);
        }
    }

    // ---------------------------------------------------------- history

    private void reloadHistory() {
        List<PisanKusSkinHistory.Entry> entries = PisanKusSkinHistory.list(mContext);
        mHistoryAdapter.replace(entries);
        mHistoryHint.setText(entries.isEmpty() ? R.string.pisan_history_empty : R.string.pisan_history_hint);
        mHistoryClear.setEnabled(!entries.isEmpty());
        mHistoryClear.setAlpha(entries.isEmpty() ? 0.4f : 1f);
    }

    private void historyActions(PisanKusSkinHistory.Entry entry) {
        List<String> actions = new ArrayList<>();
        List<Integer> ids = new ArrayList<>();
        if (mOnline) {
            actions.add(getString(R.string.pisan_history_restore));
            ids.add(0);
        }
        actions.add(getString(R.string.pisan_editor_edit)); ids.add(1);
        actions.add(getString(R.string.pisan_editor_save)); ids.add(2);
        actions.add(getString(R.string.pisan_editor_download)); ids.add(3);
        actions.add(getString(R.string.pisan_history_remove)); ids.add(4);
        new AlertDialog.Builder(requireContext())
                .setTitle(sourceLabel(entry.source))
                .setItems(actions.toArray(new String[0]), (d, which) -> {
                    try {
                        byte[] png = PisanKusSkinHistory.bytes(mContext, entry);
                        boolean slim = PisanKusSkins.SLIM.equals(entry.variant);
                        switch (ids.get(which)) {
                            case 0:
                                mPending = png;
                                mPendingName = "skin.png";
                                mPendingSource = PisanKusSkinHistory.SOURCE_HISTORY;
                                mVariantGroup.check(slim ? R.id.pisan_skin_variant_slim : R.id.pisan_skin_variant_classic);
                                apply();
                                break;
                            case 1:
                                edit(png, slim, entry.accountName);
                                break;
                            case 2:
                                PisanKusSkinLibrary.add(mContext, png, entry.accountName, entry.variant);
                                reloadLibrary();
                                mStatus.setText(R.string.pisan_editor_saved);
                                break;
                            case 3:
                                export(png, "skin-" + entry.accountName);
                                break;
                            default:
                                PisanKusSkinHistory.remove(mContext, entry);
                                reloadHistory();
                        }
                    } catch (Exception e) {
                        showError(e);
                    }
                })
                .show();
    }

    private void confirmClearHistory() {
        int count = mHistoryAdapter.getItemCount();
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.pisan_history_clear)
                .setMessage(getResources().getQuantityString(R.plurals.pisan_history_clear_message, count, count))
                .setPositiveButton(R.string.pisan_history_clear_confirm, (d, w) -> {
                    PisanKusSkinHistory.clear(mContext);
                    reloadHistory();
                    mStatus.setText(R.string.pisan_history_cleared);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private String sourceLabel(String source) {
        switch (source) {
            case PisanKusSkinHistory.SOURCE_LIBRARY: return getString(R.string.pisan_history_source_library);
            case PisanKusSkinHistory.SOURCE_EDITOR: return getString(R.string.pisan_history_source_editor);
            case PisanKusSkinHistory.SOURCE_HISTORY: return getString(R.string.pisan_history_source_history);
            case PisanKusSkinHistory.SOURCE_RESET: return getString(R.string.pisan_history_source_reset);
            default: return getString(R.string.pisan_history_source_file);
        }
    }

    private class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.Holder> {
        private final List<PisanKusSkinHistory.Entry> mItems = new ArrayList<>();

        void replace(List<PisanKusSkinHistory.Entry> items) {
            mItems.clear();
            mItems.addAll(items);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.pk_skin_item, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            holder.bind(mItems.get(position));
        }

        @Override
        public int getItemCount() {
            return mItems.size();
        }

        class Holder extends RecyclerView.ViewHolder {
            private final ImageView mImage;
            private final TextView mName;

            Holder(@NonNull View itemView) {
                super(itemView);
                mImage = itemView.findViewById(R.id.pk_skin_item_image);
                mName = itemView.findViewById(R.id.pk_skin_item_name);
            }

            void bind(PisanKusSkinHistory.Entry entry) {
                mName.setText(android.text.format.DateUtils.getRelativeTimeSpanString(entry.appliedAt));
                mImage.setImageDrawable(null);
                itemView.setOnClickListener(v -> historyActions(entry));
                PojavApplication.sExecutorService.execute(() -> {
                    try {
                        byte[] png = PisanKusSkinHistory.bytes(mContext, entry);
                        final Bitmap thumb = render(png, PisanKusSkins.SLIM.equals(entry.variant), THUMB_SCALE);
                        if (thumb == null) return;
                        Tools.runOnUiThread(() -> {
                            int position = getBindingAdapterPosition();
                            if (position >= 0 && position < mItems.size()
                                    && mItems.get(position).id.equals(entry.id)) {
                                mImage.setImageBitmap(thumb);
                            }
                        });
                    } catch (Exception ignored) {
                        // A thumbnail that will not render is not worth reporting.
                    }
                });
            }
        }
    }

    private void confirmDelete(PisanKusSkinLibrary.Entry entry) {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.pisan_skin_delete_title)
                .setMessage(getString(R.string.pisan_skin_delete_message, entry.name))
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    PisanKusSkinLibrary.remove(requireContext(), entry);
                    reloadLibrary();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** Keeps the skin the account is wearing, so it can be returned to later. */
    private void saveToLibrary() {
        if (mCurrent == null) return;
        try {
            PisanKusSkinLibrary.add(requireContext(), mCurrent, mAccount.username,
                    isSlimSelected() ? PisanKusSkins.SLIM : PisanKusSkins.CLASSIC);
            reloadLibrary();
            mStatus.setText(R.string.pisan_skin_saved);
        } catch (Exception e) {
            showError(e);
        }
    }

    private void apply() {
        if (mPending == null) return;
        final byte[] png = mPending;
        final String name = mPendingName;
        final String variant = isSlimSelected() ? PisanKusSkins.SLIM : PisanKusSkins.CLASSIC;
        setBusy(true);
        mStatus.setText(R.string.pisan_skin_uploading);
        PojavApplication.sExecutorService.execute(() -> {
            try {
                PisanKusSkins.upload(mAccount.accessToken, png, name, variant);
                // The head shown next to the account is drawn from the old skin
                // until it is fetched again.
                mAccount.updateSkinFace();
                PisanKusSkinHistory.record(mContext, mAccount.accessToken, mAccount.username, mPendingSource);
                Tools.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    mPending = null;
                    setBusy(false);
                    mApplyButton.setEnabled(false);
                    mStatus.setText(R.string.pisan_skin_applied);
                    reloadHistory();
                });
            } catch (Exception e) {
                Tools.runOnUiThread(() -> setBusy(false));
                showError(e);
            }
        });
    }

    private void applyCape(CapeItem item) {
        setBusy(true);
        mStatus.setText(R.string.pisan_skin_uploading);
        PojavApplication.sExecutorService.execute(() -> {
            try {
                PisanKusSkins.setCape(mAccount.accessToken, item.id);
                Tools.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    setBusy(false);
                    mStatus.setText(R.string.pisan_skin_cape_applied);
                    loadCurrent();
                });
            } catch (Exception e) {
                Tools.runOnUiThread(() -> setBusy(false));
                showError(e);
            }
        });
    }

    private void reset() {
        setBusy(true);
        mStatus.setText(R.string.pisan_skin_uploading);
        PojavApplication.sExecutorService.execute(() -> {
            try {
                PisanKusSkins.reset(mAccount.accessToken);
                mAccount.updateSkinFace();
                PisanKusSkinHistory.record(mContext, mAccount.accessToken, mAccount.username, PisanKusSkinHistory.SOURCE_RESET);
                Tools.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    setBusy(false);
                    mPending = null;
                    mApplyButton.setEnabled(false);
                    loadCurrent();
                    reloadHistory();
                });
            } catch (Exception e) {
                Tools.runOnUiThread(() -> setBusy(false));
                showError(e);
            }
        });
    }

    private boolean isSlimSelected() {
        return mVariantGroup.getCheckedRadioButtonId() == R.id.pisan_skin_variant_slim;
    }

    private void setBusy(boolean busy) {
        mPickButton.setEnabled(!busy);
        mResetButton.setEnabled(!busy);
        mSaveButton.setEnabled(!busy && mCurrent != null);
        mApplyButton.setEnabled(!busy && mPending != null);
    }

    private void showError(Exception e) {
        final String message = e.getMessage() == null ? e.toString() : e.getMessage();
        Tools.runOnUiThread(() -> {
            if (isAdded()) mStatus.setText(message);
        });
    }

    private Bitmap render(byte[] png, boolean slim) {
        return render(png, slim, PREVIEW_SCALE);
    }

    private Bitmap render(byte[] png, boolean slim, int scale) {
        Bitmap skin = BitmapFactory.decodeByteArray(png, 0, png.length);
        if (skin == null) return null;
        Bitmap preview = PisanKusSkinPreview.front(skin, slim, scale);
        skin.recycle();
        return preview;
    }

    private byte[] readAll(Uri uri) throws Exception {
        try (InputStream in = mContext.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new Exception(PisanKusText.get(R.string.pisan_skin_file_open_failed));
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int count;
            while ((count = in.read(chunk)) != -1) buffer.write(chunk, 0, count);
            return buffer.toByteArray();
        }
    }

    private class LibraryAdapter extends RecyclerView.Adapter<LibraryAdapter.Holder> {
        private final List<PisanKusSkinLibrary.Entry> mItems = new ArrayList<>();

        void replace(List<PisanKusSkinLibrary.Entry> items) {
            mItems.clear();
            mItems.addAll(items);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.pk_skin_item, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            holder.bind(mItems.get(position));
        }

        @Override
        public int getItemCount() {
            return mItems.size();
        }

        class Holder extends RecyclerView.ViewHolder {
            private final ImageView mImage;
            private final TextView mName;

            Holder(@NonNull View itemView) {
                super(itemView);
                mImage = itemView.findViewById(R.id.pk_skin_item_image);
                mName = itemView.findViewById(R.id.pk_skin_item_name);
            }

            void bind(PisanKusSkinLibrary.Entry entry) {
                mName.setText(entry.name);
                mImage.setImageDrawable(null);
                itemView.setOnClickListener(v -> select(entry));
                itemView.setOnLongClickListener(v -> {
                    libraryActions(entry);
                    return true;
                });
                PojavApplication.sExecutorService.execute(() -> {
                    try {
                        byte[] png = PisanKusSkinLibrary.bytes(mContext, entry);
                        final Bitmap thumb = render(png, PisanKusSkins.SLIM.equals(entry.variant), THUMB_SCALE);
                        if (thumb == null) return;
                        Tools.runOnUiThread(() -> {
                            // The row may have been recycled onto another skin
                            // while the file was being read.
                            int position = getBindingAdapterPosition();
                            if (position >= 0 && position < mItems.size()
                                    && mItems.get(position).id.equals(entry.id)) {
                                mImage.setImageBitmap(thumb);
                            }
                        });
                    } catch (Exception ignored) {
                        // A thumbnail that will not render is not worth reporting.
                    }
                });
            }
        }
    }

    private static class CapeItem {
        /** Null means "no cape", which is a choice the player can make. */
        final String id;
        final String name;
        final Bitmap image;
        final boolean active;

        CapeItem(String id, String name, Bitmap image, boolean active) {
            this.id = id;
            this.name = name;
            this.image = image;
            this.active = active;
        }
    }

    private class CapeAdapter extends RecyclerView.Adapter<CapeAdapter.Holder> {
        private final List<CapeItem> mItems = new ArrayList<>();

        void replace(List<CapeItem> items) {
            mItems.clear();
            mItems.addAll(items);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.pk_cape_item, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            holder.bind(mItems.get(position));
        }

        @Override
        public int getItemCount() {
            return mItems.size();
        }

        class Holder extends RecyclerView.ViewHolder {
            private final ImageView mImage;
            private final TextView mName;

            Holder(@NonNull View itemView) {
                super(itemView);
                mImage = itemView.findViewById(R.id.pk_cape_item_image);
                mName = itemView.findViewById(R.id.pk_cape_item_name);
            }

            void bind(CapeItem item) {
                // The one in use is named as such, since nothing else on a small
                // row shows which is selected.
                mName.setText(item.active ? "✓ " + item.name : item.name);
                mImage.setImageBitmap(item.image);
                itemView.setOnClickListener(v -> {
                    if (!item.active) applyCape(item);
                });
            }
        }
    }
}
