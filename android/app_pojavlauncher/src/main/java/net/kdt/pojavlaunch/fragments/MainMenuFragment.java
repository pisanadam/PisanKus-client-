package net.kdt.pojavlaunch.fragments;

import android.content.SharedPreferences;
import net.kdt.pojavlaunch.PisanKusPackUpdates;
import net.kdt.pojavlaunch.PisanKusPacks;
import net.kdt.pojavlaunch.PisanKusProfileTarget;
import net.kdt.pojavlaunch.modloaders.ModloaderDownloadListener;
import net.kdt.pojavlaunch.modloaders.PisanKusPackDownloadTask;
import static net.kdt.pojavlaunch.Tools.dialogOnUiThread;
import static net.kdt.pojavlaunch.Tools.hasMods;
import static net.kdt.pojavlaunch.Tools.hasNoOnlineProfileDialog;
import static net.kdt.pojavlaunch.Tools.hasOnlineProfile;
import static net.kdt.pojavlaunch.Tools.openPath;
import static net.kdt.pojavlaunch.Tools.runOnUiThread;
import static net.kdt.pojavlaunch.Tools.shareLog;

import android.app.Dialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.kdt.mcgui.mcVersionSpinner;

import net.kdt.pojavlaunch.CustomControlsActivity;
import net.kdt.pojavlaunch.PisanKusServers;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.extra.ExtraConstants;
import net.kdt.pojavlaunch.extra.ExtraCore;
import net.kdt.pojavlaunch.modloaders.LWJGL3ifyUtils;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.progresskeeper.ProgressKeeper;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import java.io.File;
import java.util.List;

public class MainMenuFragment extends Fragment {
    public static final String TAG = "MainMenuFragment";

    private mcVersionSpinner mVersionSpinner;
    private Button mPackUpdateButton;
    /** Kept in a field: the preferences hold their listeners weakly. */
    private final SharedPreferences.OnSharedPreferenceChangeListener mProfileListener = (preferences, key) -> {
        if (LauncherPreferences.PREF_KEY_CURRENT_PROFILE.equals(key)) checkPack();
    };

    public MainMenuFragment(){
        super(R.layout.fragment_launcher);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        Button mNewsButton = view.findViewById(R.id.news_button);
        Button mDiscordButton = view.findViewById(R.id.discord_button);
        Button mCustomControlButton = view.findViewById(R.id.custom_control_button);
        Button mInstallJarButton = view.findViewById(R.id.install_jar_button);
        Button mShareLogsButton = view.findViewById(R.id.share_logs_button);
        Button mOpenDirectoryButton = view.findViewById(R.id.open_files_button);

        ImageButton mEditProfileButton = view.findViewById(R.id.edit_profile_button);
        Button mPlayButton = view.findViewById(R.id.play_button);
        mVersionSpinner = view.findViewById(R.id.mc_version_spinner);
        mPackUpdateButton = view.findViewById(R.id.pack_update_button);
        mPackUpdateButton.setOnClickListener(v -> updatePack());

        mNewsButton.setOnClickListener(v -> Tools.openURL(requireActivity(), Tools.URL_HOME));
        // PisanKus has no community server of its own, and the invite this was
        // wired to belongs to the project this launcher was forked from. Sending
        // our players there would misrepresent both sides, so the button goes.
        mDiscordButton.setVisibility(View.GONE);
        view.findViewById(R.id.mods_button).setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), PisanModsFragment.class, PisanModsFragment.TAG, null));
        view.findViewById(R.id.servers_button).setOnClickListener(v -> showRecommendedServers());
        view.findViewById(R.id.skin_button).setOnClickListener(v -> {
            if (hasOnlineProfile()) {
                Tools.swapFragment(requireActivity(), SkinFragment.class, SkinFragment.TAG, null);
            } else hasNoOnlineProfileDialog(requireActivity());
        });
        mCustomControlButton.setOnClickListener(v -> startActivity(new Intent(requireContext(), CustomControlsActivity.class)));
        if (hasOnlineProfile()) {
            mInstallJarButton.setOnClickListener(v -> runInstallerWithConfirmation(false));
            mInstallJarButton.setOnLongClickListener(v -> {
                runInstallerWithConfirmation(true);
                return true;
            });
        } else mInstallJarButton.setOnClickListener(v -> hasNoOnlineProfileDialog(requireActivity()));
        mEditProfileButton.setOnClickListener(v -> mVersionSpinner.openProfileEditor(requireActivity()));

        mPlayButton.setOnClickListener(v -> {
            if (Tools.hasMods("sodium") && !(LauncherPreferences.DEFAULT_PREF.getBoolean("sodium_override", false))) {
                AlertDialog sodiumWarningDialog = new AlertDialog.Builder(requireContext())
                        .setTitle(R.string.sodium_warning_title)
                        .setMessage(R.string.sodium_warning_message)
                        .setNeutralButton(R.string.delete_sodium, (d,w)-> {
                            Tools.deleteSodiumMods();
                            ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true);
                        })
                        .create();
                sodiumWarningDialog.show();
            } else ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true);
        });

        mShareLogsButton.setOnClickListener((v) -> shareLog(requireContext()));

        mOpenDirectoryButton.setOnClickListener((v)-> {
            if (Tools.isDemoProfile(v.getContext())){ // Say a different message when on demo profile since they might see the hidden demo folder
                hasNoOnlineProfileDialog(getActivity(), getString(R.string.demo_unsupported), getString(R.string.change_account));
            } else if (!hasOnlineProfile()) { // Otherwise display the generic pop-up to log in
                hasNoOnlineProfileDialog(requireActivity());
            } else openPath(v.getContext(), getCurrentProfileDirectory(), false);

        });


        mNewsButton.setOnLongClickListener((v)->{
            Tools.swapFragment(requireActivity(), GamepadMapperFragment.class, GamepadMapperFragment.TAG, null);
            return true;
        });
    }

    /**
     * The desktop launcher's recommended servers, for the selected profile. A
     * server already on the profile's list is shown ticked and cannot be added
     * twice; nothing is written until the player presses add.
     */
    private void showRecommendedServers() {
        File gameDir = getCurrentProfileDirectory();
        PisanKusServers.Server[] servers = PisanKusServers.RECOMMENDED;
        String[] labels = new String[servers.length];
        boolean[] present = new boolean[servers.length];
        try {
            List<String> existing = PisanKusServers.addresses(gameDir);
            for (int i = 0; i < servers.length; i++) {
                for (String address : existing) present[i] |= PisanKusServers.sameAddress(address, servers[i].address);
            }
        } catch (Exception e) {
            Tools.showError(requireContext(), e);
            return;
        }
        boolean[] chosen = new boolean[servers.length];
        for (int i = 0; i < servers.length; i++) {
            labels[i] = servers[i].name + "\n" + servers[i].address
                    + (present[i] ? "  ✓ " + getString(R.string.pisan_servers_present) : "");
            chosen[i] = !present[i];
        }
        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.pisan_servers_title)
                .setMultiChoiceItems(labels, chosen, (d, which, checked) -> {
                    // A server already on the list stays as it is.
                    if (present[which]) ((AlertDialog) d).getListView().setItemChecked(which, true);
                    chosen[which] = checked || present[which];
                })
                .setPositiveButton(R.string.pisan_servers_add, (d, w) -> {
                    int added = 0;
                    try {
                        for (int i = 0; i < servers.length; i++) {
                            if (chosen[i] && !present[i] && PisanKusServers.add(gameDir, servers[i])) added++;
                        }
                        Toast.makeText(requireContext(), added == 0
                                ? getString(R.string.pisan_servers_nothing)
                                : getResources().getQuantityString(R.plurals.pisan_servers_added, added, added),
                                Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Tools.showError(requireContext(), e);
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        dialog.show();
    }

    private File getCurrentProfileDirectory() {
        String currentProfile = LauncherPreferences.DEFAULT_PREF.getString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, null);
        if(!Tools.isValidString(currentProfile)) return new File(Tools.DIR_GAME_NEW);
        LauncherProfiles.load();
        MinecraftProfile profileObject = LauncherProfiles.mainProfileJson.profiles.get(currentProfile);
        if(profileObject == null) return new File(Tools.DIR_GAME_NEW);
        return Tools.getGameDirPath(profileObject);
    }

    @Override
    public void onResume() {
        super.onResume();
        mVersionSpinner.reloadProfiles();
        LauncherPreferences.DEFAULT_PREF.registerOnSharedPreferenceChangeListener(mProfileListener);
        checkPack();
    }

    @Override
    public void onPause() {
        LauncherPreferences.DEFAULT_PREF.unregisterOnSharedPreferenceChangeListener(mProfileListener);
        super.onPause();
    }

    /** Shows the update button when the selected profile's pack has moved on. */
    private void checkPack() {
        mPackUpdateButton.setVisibility(View.GONE);
        PisanKusPackUpdates.check(PisanKusProfileTarget.current(), requireContext().getApplicationContext().getAssets(),
                (profileKey, changes) -> {
                    if (!isAdded() || getView() == null || changes == 0) return;
                    // Another profile may have been chosen while Modrinth was answering.
                    if (!profileKey.equals(LauncherPreferences.DEFAULT_PREF.getString(
                            LauncherPreferences.PREF_KEY_CURRENT_PROFILE, ""))) return;
                    mPackUpdateButton.setText(getString(R.string.pisan_pack_update_title)
                            + "\n" + getString(R.string.pisan_pack_update_button));
                    mPackUpdateButton.setVisibility(View.VISIBLE);
                });
    }

    private void updatePack() {
        if (ProgressKeeper.hasOngoingTasks()) {
            Toast.makeText(requireContext(), R.string.tasks_ongoing, Toast.LENGTH_LONG).show();
            return;
        }
        PisanKusProfileTarget profile = PisanKusProfileTarget.current();
        PisanKusPacks.Pack pack = PisanKusPackUpdates.packOf(profile);
        if (pack == null) return;
        mPackUpdateButton.setVisibility(View.GONE);
        new Thread(new PisanKusPackDownloadTask(new ModloaderDownloadListener() {
            @Override
            public void onDownloadFinished(File downloadedFile) {
                finish(() -> Toast.makeText(requireContext(), R.string.pisan_pack_update_done, Toast.LENGTH_LONG).show());
            }

            @Override
            public void onDataNotAvailable() {
                finish(() -> Tools.dialog(requireContext(), getString(R.string.global_error),
                        getString(R.string.pisan_optimized_no_loader, profile.gameVersion)));
            }

            @Override
            public void onDownloadError(Exception e) {
                finish(() -> Tools.showError(requireContext(), e));
            }

            private void finish(Runnable message) {
                Tools.runOnUiThread(() -> {
                    if (!isAdded() || getView() == null) return;
                    mVersionSpinner.reloadProfiles();
                    checkPack();
                    message.run();
                });
            }
        }, pack, profile.gameVersion, requireContext().getApplicationContext().getAssets()).updating(profile)).start();
    }

    private void runInstallerWithConfirmation(boolean isCustomArgs) {
        if (ProgressKeeper.getTaskCount() == 0)
            Tools.installMod(requireActivity(), isCustomArgs);
        else
            Toast.makeText(requireContext(), R.string.tasks_ongoing, Toast.LENGTH_LONG).show();
    }
}
