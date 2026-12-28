package pt.alexmol.fluencezespy;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The choice between synthetic data and a recorded drive in the settings, below the checkbox of the
 * simulation. Only used if ElmSimulation.AVAILABLE.
 */
class ReplaySelection {

    private static final String TAG = "ReplaySelection";
    private static final String STATE_FILE = "replayFile";
    private static final String STATE_REPLAY = "replay";
    //for files from elsewhere. They contain data of a car, so they are not part of a backup.
    private static final String DIRECTORY = "replay";

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();

    private static class Item {
        File file;
        String text;
        DriveTimeline timeline;
    }

    private final AppCompatActivity activity;
    private final int requestCode;
    private final View area;
    private final RadioButton synthetic;
    private final RadioButton recorded;
    //null if none was chosen yet
    private File file;
    private String details = null;
    private boolean replay = false;

    //requestCode: for the result of the choice of another file
    ReplaySelection(AppCompatActivity activity, int requestCode, Bundle savedState) {
        this.activity = activity;
        this.requestCode = requestCode;
        area = activity.findViewById(R.id.simulationSource);
        synthetic = activity.findViewById(R.id.simulationSynthetic);
        recorded = activity.findViewById(R.id.simulationRecorded);

        String path = savedState != null ? savedState.getString(STATE_FILE)
                : activity.getSharedPreferences("pt.alexmol.fluencezespy.settings", 0)
                .getString(ElmSimulation.SETTING_FILE, null);
        file = path == null ? null : new File(path);
        //the views must not restore this themselves, the file belongs to it
        recorded.setSaveEnabled(false);
        synthetic.setSaveEnabled(false);
        select(savedState != null ? savedState.getBoolean(STATE_REPLAY) : file != null);

        synthetic.setOnClickListener(view -> select(false));
        View.OnClickListener choose = view -> {
            //stays as it was until a drive is chosen
            select(replay);
            showDialog();
        };
        recorded.setOnClickListener(choose);
        activity.findViewById(R.id.simulationDrive).setOnClickListener(choose);
        readDetails();
    }

    void setVisible(boolean visible) {
        area.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    void saveState(Bundle state) {
        state.putString(STATE_FILE, file == null ? null : file.getPath());
        state.putBoolean(STATE_REPLAY, replay);
    }

    void store(SharedPreferences.Editor editor) {
        if (replay && file != null) editor.putString(ElmSimulation.SETTING_FILE, file.getPath());
        else editor.remove(ElmSimulation.SETTING_FILE);
        ElmSimulation.unload();
    }

    private void select(boolean replay) {
        this.replay = replay;
        synthetic.setChecked(!replay);
        recorded.setChecked(replay);
        TextView summary = activity.findViewById(R.id.simulationDriveSummary);
        summary.setText(file == null ? activity.getString(R.string.replay_choose)
                : DiagnosticFiles.name(file) + (details == null ? "" : ", " + details));
    }

    private void choose(Item item) {
        file = item.file;
        details = item.text;
        select(true);
    }

    //of the drive that is already chosen
    private void readDetails() {
        final File wanted = file;
        if (wanted == null) return;
        WORKER.execute(() -> {
            final Item item = read(wanted);
            activity.runOnUiThread(() -> {
                if (!wanted.equals(file)) return;
                details = item == null ? activity.getString(R.string.replay_unreadable) : item.text;
                select(replay);
            });
        });
    }

    //null if there is no recorded drive in the file
    private Item read(File file) {
        try {
            RecordedDrive drive = ElmSimulation.read(file);
            Item item = new Item();
            item.file = file;
            item.text = activity.getString(R.string.replay_minutes, ReplayBar.minutes(drive.durationMillis()));
            item.timeline = drive.timeline();
            return item;
        }
        catch (IOException | RuntimeException e) {
            Log.i(TAG, "Not a drive: " + file.getName() + ", " + e);
            return null;
        }
    }

    private File importDirectory() {
        return new File(activity.getNoBackupFilesDir(), DIRECTORY);
    }

    private void showDialog() {
        final List<Item> items = new ArrayList<>();
        final ArrayAdapter<Item> adapter = new ArrayAdapter<Item>(activity, R.layout.replay_file, items) {
            @Override
            public View getView(int position, View old, ViewGroup parent) {
                TimelineItemView view = (TimelineItemView) (old != null ? old
                        : activity.getLayoutInflater().inflate(R.layout.replay_file, parent, false));
                Item item = getItem(position);
                view.setText(DiagnosticFiles.name(item.file) + "\n" + item.text);
                view.setTimeline(item.timeline);
                return view;
            }
        };

        //not the list of the dialog, which would push a view below it and the buttons off the screen
        View content = activity.getLayoutInflater().inflate(R.layout.replay_files, null);
        ((TextView) content.findViewById(R.id.replayLegend)).setText(TimelinePainter.legend(activity));
        final ListView list = content.findViewById(R.id.replayFiles);
        list.setAdapter(adapter);
        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.replay_drive)
                .setView(content)
                //the neutral button is the one on the left
                .setNeutralButton(R.string.replay_other_file, (d, which) -> chooseOtherFile())
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.ok, (d, which) -> {
                    int position = list.getCheckedItemPosition();
                    if (position >= 0 && position < items.size()) choose(items.get(position));
                })
                .show();

        //newest first, they appear one after the other
        final List<File> files = DiagnosticFiles.in(activity.getExternalFilesDir(ElmTrafficLog.DIRECTORY)).newestFirst();
        File[] imported = importDirectory().listFiles();
        if (imported != null) for (File other : imported) files.add(other);
        WORKER.execute(() -> {
            for (File next : files) {
                if (!dialog.isShowing()) return;
                final Item item = read(next);
                if (item == null) continue;
                activity.runOnUiThread(() -> {
                    adapter.add(item);
                    if (next.equals(file)) list.setItemChecked(adapter.getCount() - 1, true);
                });
            }
            activity.runOnUiThread(() -> {
                if (dialog.isShowing() && items.isEmpty()) toast(R.string.replay_none);
            });
        });
    }

    private void chooseOtherFile() {
        //the type of a text file depends on the app that has saved it
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        try {
            activity.startActivityForResult(intent, requestCode);
        }
        catch (ActivityNotFoundException e) {
            Log.w(TAG, "No file dialog", e);
            toast(R.string.replay_unreadable);
        }
    }

    //copies the file, because the permission to read it ends with this activity
    void useOtherFile(Uri document) {
        final Context context = activity.getApplicationContext();
        WORKER.execute(() -> {
            Item item = null;
            File copy = new File(importDirectory(), displayName(context, document));
            File part = new File(activity.getCacheDir(), "replay.part");
            try (InputStream input = context.getContentResolver().openInputStream(document);
                 OutputStream output = new FileOutputStream(part)) {
                if (input == null) throw new IOException("No input");
                byte[] buffer = new byte[16384];
                for (int count = input.read(buffer); count >= 0; count = input.read(buffer)) output.write(buffer, 0, count);
            }
            catch (IOException | RuntimeException e) {
                Log.w(TAG, "Not copied", e);
            }
            if (read(part) != null) {
                importDirectory().mkdirs();
                if (part.renameTo(copy)) item = read(copy);
            }
            part.delete();
            final Item result = item;
            activity.runOnUiThread(() -> {
                if (result == null) toast(R.string.replay_unreadable);
                else choose(result);
            });
        });
    }

    //only characters that are safe in a file name
    private static String displayName(Context context, Uri document) {
        String name = null;
        try (Cursor cursor = context.getContentResolver().query(document,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) name = cursor.getString(0);
        }
        catch (RuntimeException e) {
            Log.w(TAG, "No name", e);
        }
        name = name == null ? "" : name.replaceAll("[^A-Za-z0-9 ()_.-]", "_").replaceAll("^\\.+", "");
        return name.isEmpty() ? "drive.txt" : name;
    }

    private void toast(int text) {
        Toast.makeText(activity, text, Toast.LENGTH_LONG).show();
    }
}
