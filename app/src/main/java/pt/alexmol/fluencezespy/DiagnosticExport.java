package pt.alexmol.fluencezespy;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The row "Save or share diagnostic files" of the settings. The files are written to one ZIP file, either where
 * the user chooses or for the app that the user chooses. Neither needs a permission.
 */
final class DiagnosticExport {

    private static final String TAG = "DiagnosticExport";
    private static final String MIME_TYPE = "application/zip";
    //in the cache, see res/xml/shared_files.xml
    private static final String SHARED_DIRECTORY = "shared";

    //one after the other
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private enum State { IDLE, SAVING, SAVED, FAILED }

    //Saving goes on while the settings are closed or created again. Only used on the main thread.
    private static State state = State.IDLE;
    private static int percent;
    private static String savedName;
    //null while the settings are not visible
    private static DiagnosticExport visible;

    private final AppCompatActivity activity;
    private final int requestCode;
    //what is being saved, while the user chooses the place
    private boolean all;

    //requestCode: for the result of the choice of the place
    //newlyOpened: the result of the last time is no longer shown
    DiagnosticExport(AppCompatActivity activity, int requestCode, boolean all, boolean newlyOpened) {
        if (newlyOpened && state != State.SAVING) state = State.IDLE;
        this.activity = activity;
        this.requestCode = requestCode;
        this.all = all;
        activity.findViewById(R.id.diagnosticFiles).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (state != State.SAVING) showDialog();
            }
        });
    }

    void onResume() {
        visible = this;
        showState();
    }

    void onPause() {
        if (visible == this) visible = null;
    }

    void onNewFile() {
        if (visible == this) showState();
    }

    boolean isAll() {
        return all;
    }

    private void showState() {
        int icon = R.drawable.ic_download;
        int colour = 0xFF444444;
        String summary;
        switch (state) {
            case SAVING:
                summary = activity.getString(R.string.diagnostic_files_progress, percent);
                break;
            case SAVED:
                icon = R.drawable.ic_check;
                colour = 0xFF1B5E20;
                summary = activity.getString(R.string.diagnostic_files_saved_as, savedName);
                break;
            case FAILED:
                icon = R.drawable.ic_warning;
                colour = 0xFFB71C1C;
                summary = activity.getString(R.string.diagnostic_files_not_saved);
                break;
            default:
                DiagnosticFiles files = files(true);
                summary = files.isEmpty() ? activity.getString(R.string.diagnostic_files_none)
                        : files.summary() + ", latest " + files.latestTime();
        }
        boolean saving = state == State.SAVING;
        ((ImageView) activity.findViewById(R.id.diagnosticFilesIcon)).setImageResource(icon);
        ((TextView) activity.findViewById(R.id.diagnosticFilesTitle)).setText(saving
                ? R.string.diagnostic_files_saving : R.string.diagnostic_files_setting);
        TextView summaryView = activity.findViewById(R.id.diagnosticFilesSummary);
        summaryView.setText(summary);
        summaryView.setTextColor(colour);
        ProgressBar bar = activity.findViewById(R.id.diagnosticFilesProgress);
        bar.setVisibility(saving ? View.VISIBLE : View.GONE);
        bar.setProgress(percent);
        activity.findViewById(R.id.diagnosticFilesArrow).setVisibility(saving ? View.INVISIBLE : View.VISIBLE);
    }

    //on the main thread
    private static void setState(State newState) {
        state = newState;
        if (visible != null) visible.showState();
    }

    //the settings show the result, otherwise a message does
    private static void finished(Context context, State result, String name) {
        MAIN.post(() -> {
            savedName = name;
            setState(result);
            if (visible == null) {
                toast(context, result == State.SAVED ? R.string.diagnostic_files_saved : R.string.diagnostic_files_failed);
            }
        });
    }

    private DiagnosticFiles files(boolean all) {
        DiagnosticFiles files = DiagnosticFiles.in(activity.getExternalFilesDir(ElmTrafficLog.DIRECTORY));
        return all || files.isEmpty() ? files : files.latestDay();
    }

    private void showDialog() {
        DiagnosticFiles latest = files(false);
        if (latest.isEmpty()) {
            toast(activity, R.string.diagnostic_files_none);
            return;
        }
        View content = activity.getLayoutInflater().inflate(R.layout.dialog_diagnostic_files, null);
        ((TextView) content.findViewById(R.id.latestDaySummary)).setText(latest.latestDate() + ": " + latest.summary());
        ((TextView) content.findViewById(R.id.allFilesSummary)).setText(files(true).summary());
        final RadioButton allFiles = content.findViewById(R.id.allFiles);

        //the neutral button is the one on the left
        new AlertDialog.Builder(activity)
                .setTitle(R.string.diagnostic_files_title)
                .setView(content)
                .setNeutralButton(R.string.cancel, null)
                .setNegativeButton(R.string.diagnostic_files_share, (dialog, which) -> share(allFiles.isChecked()))
                .setPositiveButton(R.string.diagnostic_files_save, (dialog, which) -> choosePlace(allFiles.isChecked()))
                .show();
    }

    private void choosePlace(boolean all) {
        this.all = all;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType(MIME_TYPE)
                .putExtra(Intent.EXTRA_TITLE, files(all).zipName());
        try {
            activity.startActivityForResult(intent, requestCode);
        }
        catch (ActivityNotFoundException e) {
            Log.w(TAG, "No file dialog", e);
            toast(activity, R.string.diagnostic_files_failed);
        }
    }

    //the user has chosen the place
    void save(final Uri place) {
        final Context context = activity.getApplicationContext();
        final DiagnosticFiles files = files(all);
        percent = 0;
        setState(State.SAVING);
        WORKER.execute(() -> {
            try {
                //truncates an existing file
                try (OutputStream output = context.getContentResolver().openOutputStream(place, "wt")) {
                    if (output == null) throw new IOException("No output");
                    files.writeZip(output, info(context), now -> MAIN.post(() -> {
                        percent = now;
                        if (visible != null) visible.showState();
                    }));
                }
                finished(context, State.SAVED, name(context, place));
            }
            catch (IOException | RuntimeException e) {
                Log.w(TAG, "Not saved", e);
                //an incomplete file would look like a good one
                try {
                    DocumentsContract.deleteDocument(context.getContentResolver(), place);
                }
                catch (Exception e2) {
                    Log.w(TAG, "Not deleted", e2);
                }
                finished(context, State.FAILED, null);
            }
        });
    }

    //the user may have changed it
    private static String name(Context context, Uri document) {
        try (Cursor cursor = context.getContentResolver().query(document,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst() && !cursor.isNull(0)) return cursor.getString(0);
        }
        catch (RuntimeException e) {
            Log.w(TAG, "No name", e);
        }
        return "ZIP";
    }

    private void share(boolean all) {
        final Context context = activity.getApplicationContext();
        final DiagnosticFiles files = files(all);
        WORKER.execute(() -> {
            try {
                File directory = new File(context.getCacheDir(), SHARED_DIRECTORY);
                if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("No directory " + directory);
                File[] old = directory.listFiles();
                if (old != null) for (File file : old) file.delete();
                File zip = new File(directory, files.zipName());
                try (OutputStream output = new FileOutputStream(zip)) {
                    files.writeZip(output, info(context), now -> { });
                }
                Uri uri = FileProvider.getUriForFile(context, context.getPackageName() + ".files", zip);
                activity.runOnUiThread(() -> chooseApp(uri, zip.getName()));
            }
            catch (IOException | RuntimeException e) {
                Log.w(TAG, "Not shared", e);
                activity.runOnUiThread(() -> toast(context, R.string.diagnostic_files_failed));
            }
        });
    }

    private void chooseApp(Uri uri, String name) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        Intent intent = new Intent(Intent.ACTION_SEND)
                .setType(MIME_TYPE)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_SUBJECT, name)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.setClipData(ClipData.newRawUri(name, uri));
        activity.startActivity(Intent.createChooser(intent, null));
    }

    //context must be the application context
    private static String info(Context context) {
        return "Kangoo ZE Spy " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ", "
                + BuildConfig.BUILD_TYPE + ")\n"
                + Build.MANUFACTURER + " " + Build.MODEL + "\n"
                + "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")\n"
                + DisplayInfo.describe(context) + "\n";
    }

    private static void toast(Context context, int text) {
        Toast.makeText(context, text, Toast.LENGTH_LONG).show();
    }
}
