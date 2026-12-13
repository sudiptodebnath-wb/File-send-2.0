package com.filesend.twopointzero;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public class MainActivity extends Activity {
    private static final int PICK_FILES = 1;
    private static final int PICK_IMAGES = 2;
    private static final int PICK_VIDEOS = 3;
    private static final int SAVE_ARCHIVE = 4;
    private static final int PICK_ARCHIVE = 5;
    private static final int PICK_DESTINATION = 6;

    private static final int BG = Color.rgb(8, 9, 11);
    private static final int SURFACE = Color.rgb(18, 19, 22);
    private static final int SURFACE_ALT = Color.rgb(27, 29, 33);
    private static final int BORDER = Color.rgb(47, 49, 54);
    private static final int WHITE = Color.rgb(246, 247, 249);
    private static final int MUTED = Color.rgb(155, 160, 170);
    private static final int ACCENT = Color.rgb(39, 133, 139);

    private final ArrayList<Uri> selectedFiles = new ArrayList<>();
    private ArrayList<Uri> pendingArchiveFiles = new ArrayList<>();
    private Uri pendingZip;
    private LinearLayout content;
    private LinearLayout root;
    private String currentTab = "Home";
    private boolean working;
    private String workingLabel = "";

    private interface FileTask {
        void run() throws IOException;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        showScreen();
        handleIncoming(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncoming(intent);
    }

    private void handleIncoming(Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_SEND.equals(action)) {
            Uri uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (uri != null && !selectedFiles.contains(uri)) selectedFiles.add(uri);
            if (uri != null) notifyUser("File received from share menu");
        } else if (Intent.ACTION_SEND_MULTIPLE.equals(action)) {
            ArrayList<Uri> uris = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
            if (uris != null) {
                for (Uri uri : uris) if (!selectedFiles.contains(uri)) selectedFiles.add(uri);
                notifyUser(uris.size() + " shared files added");
            }
        }
        if (content != null) showScreen();
    }

    private void showScreen() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom());
            return insets;
        });

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(18), dp(20), dp(24));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        if ("Files".equals(currentTab)) drawFiles();
        else if ("Nearby".equals(currentTab)) drawNearby();
        else drawHome();

        if (working) {
            ProgressBar progress = new ProgressBar(this);
            progress.setIndeterminate(true);
            LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(dp(32), dp(32));
            progressParams.gravity = Gravity.CENTER_HORIZONTAL;
            progressParams.bottomMargin = dp(8);
            content.addView(progress, progressParams);
            addText(content, workingLabel, 13, MUTED, false, 0, 8);
        }

        LinearLayout navigation = new LinearLayout(this);
        navigation.setBackgroundColor(SURFACE);
        navigation.setPadding(dp(8), dp(8), dp(8), dp(8));
        addNavigationButton(navigation, "Home", "⌂");
        addNavigationButton(navigation, "Files", "▤");
        addNavigationButton(navigation, "Nearby", "➤");
        root.addView(navigation, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(58)));
        setContentView(root);
    }

    private void drawHome() {
        addText(content, "FILE SEND 2.0", 11, MUTED, true, 0, 8);
        addText(content, "Send files.\nKeep it simple.", 29, WHITE, true, 0, 18);

        LinearLayout storage = card(content);
        addText(storage, "Your files, on your terms", 17, WHITE, true, 0, 7);
        addText(storage, "Choose photos, videos, documents, or folders with Android's secure picker.", 13, MUTED, false, 0, 14);
        Button open = button("Browse files");
        open.setOnClickListener(v -> pickFiles());
        storage.addView(open);

        addText(content, "CATEGORIES", 12, MUTED, true, 4, 8);
        addCategory("Photos", "Choose images from your device", () -> pickImages());
        addCategory("Videos", "Choose videos from your device", () -> pickVideos());
        addCategory("All files", "Browse documents and other file types", () -> pickFiles());

        addText(content, "RECENT SELECTION", 12, MUTED, true, 8, 8);
        if (selectedFiles.isEmpty()) {
            addText(content, "No files selected yet", 14, MUTED, false, 0, 8);
        } else {
            for (Uri uri : selectedFiles) addFileRow(uri);
        }
        addText(content, "Permissions are requested by Android only when you choose files.", 12, MUTED, false, 10, 0);
    }

    private void drawFiles() {
        addText(content, "Files", 26, WHITE, true, 0, 4);
        addText(content, selectedFiles.size() + " selected", 13, MUTED, false, 0, 16);

        LinearLayout actions = card(content);
        addText(actions, "Add to selection", 16, WHITE, true, 0, 8);
        addActionButton(actions, "Choose files", () -> pickFiles());
        addActionButton(actions, "Choose photos", () -> pickImages());
        addActionButton(actions, "Choose videos", () -> pickVideos());

        addText(content, "SELECTED", 12, MUTED, true, 4, 8);
        if (selectedFiles.isEmpty()) {
            addText(content, "Pick files to create an archive or share them.", 14, MUTED, false, 0, 12);
        } else {
            for (Uri uri : new ArrayList<>(selectedFiles)) addFileRow(uri);
            LinearLayout actionsPanel = card(content);
            addActionButton(actionsPanel, "Share with a nearby device", () -> shareSelected());
            addActionButton(actionsPanel, "Create ZIP archive", () -> createArchive());
            addActionButton(actionsPanel, "Clear selection", () -> {
                selectedFiles.clear();
                showScreen();
            });
        }
        LinearLayout archivePanel = card(content);
        addText(archivePanel, "ZIP tools", 16, WHITE, true, 0, 8);
        addText(archivePanel, "Extract an existing ZIP archive into a folder you choose.", 13, MUTED, false, 0, 10);
        addActionButton(archivePanel, "Choose ZIP to extract", () -> pickZip());
    }

    private void drawNearby() {
        addText(content, "Nearby sharing", 26, WHITE, true, 0, 6);
        LinearLayout panel = card(content);
        addText(panel, "Send over Android share", 18, WHITE, true, 0, 8);
        addText(panel, "Choose files, then select a nearby device from Android's share sheet. Nearby Share availability depends on your device.", 14, MUTED, false, 0, 14);
        Button share = button("Choose files to share");
        share.setOnClickListener(v -> {
            if (selectedFiles.isEmpty()) pickFiles();
            else shareSelected();
        });
        panel.addView(share);

        LinearLayout receive = card(content);
        addText(receive, "Receive a file", 18, WHITE, true, 0, 8);
        addText(receive, "Use Android's share menu in another app and choose File Send 2.0. Shared files appear in Files.", 14, MUTED, false, 0, 8);
    }

    private void addCategory(String title, String subtitle, Runnable action) {
        LinearLayout row = card(content);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TextView icon = text(title.substring(0, 1), 18, WHITE, true);
        icon.setGravity(Gravity.CENTER);
        icon.setBackgroundColor(ACCENT);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(42), dp(42));
        iconParams.rightMargin = dp(12);
        row.addView(icon, iconParams);
        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.addView(text(title, 15, WHITE, true));
        labels.addView(text(subtitle, 12, MUTED, false));
        row.addView(labels, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.setOnClickListener(v -> action.run());
    }

    private void addFileRow(Uri uri) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(roundRect(SURFACE, dp(12)));
        row.setPadding(dp(12), dp(11), dp(12), dp(11));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(8);
        content.addView(row, params);

        TextView glyph = text("▣", 18, ACCENT, true);
        row.addView(glyph, new LinearLayout.LayoutParams(dp(32), ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        String name = displayName(uri);
        labels.addView(text(name, 14, WHITE, false));
        labels.addView(text(formatSize(fileSize(uri)), 11, MUTED, false));
        row.addView(labels, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView remove = text("×", 22, MUTED, false);
        remove.setGravity(Gravity.CENTER);
        row.addView(remove, new LinearLayout.LayoutParams(dp(34), dp(36)));
        remove.setOnClickListener(v -> {
            selectedFiles.remove(uri);
            showScreen();
        });
    }

    private void addNavigationButton(LinearLayout navigation, String label, String glyph) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(glyph + "\n" + label);
        button.setTextSize(11);
        button.setTextColor(currentTab.equals(label) ? WHITE : MUTED);
        button.setBackgroundColor(Color.TRANSPARENT);
        button.setPadding(0, 0, 0, 0);
        button.setOnClickListener(v -> {
            currentTab = label;
            showScreen();
        });
        navigation.addView(button, new LinearLayout.LayoutParams(0, dp(48), 1));
    }

    private void addActionButton(LinearLayout parent, String label, Runnable action) {
        Button button = button(label);
        button.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(7);
        parent.addView(button, params);
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(label);
        button.setTextColor(WHITE);
        button.setTextSize(14);
        button.setBackground(roundRect(ACCENT, dp(10)));
        return button;
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(13), dp(14), dp(13));
        card.setBackground(roundRect(SURFACE, dp(14)));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(10);
        parent.addView(card, params);
        return card;
    }

    private void addText(LinearLayout parent, String value, int size, int color, boolean bold, int top, int bottom) {
        TextView view = text(value, size, color, bold);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(top);
        params.bottomMargin = dp(bottom);
        parent.addView(view, params);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL);
        view.setLineSpacing(dp(2), 1f);
        return view;
    }

    private android.graphics.drawable.GradientDrawable roundRect(int color, int radius) {
        android.graphics.drawable.GradientDrawable drawable = new android.graphics.drawable.GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        drawable.setStroke(dp(1), BORDER);
        return drawable;
    }

    private void pickFiles() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, PICK_FILES);
    }

    private void pickImages() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, PICK_IMAGES);
    }

    private void pickVideos() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("video/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, PICK_VIDEOS);
    }

    private void pickZip() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("application/zip");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, PICK_ARCHIVE);
    }

    private void createArchive() {
        if (selectedFiles.isEmpty()) {
            notifyUser("Choose files first");
            return;
        }
        pendingArchiveFiles = new ArrayList<>(selectedFiles);
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.setType("application/zip");
        intent.putExtra(Intent.EXTRA_TITLE, "FileSend-archive.zip");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(intent, SAVE_ARCHIVE);
    }

    private void shareSelected() {
        if (selectedFiles.isEmpty()) {
            notifyUser("Choose files first");
            return;
        }
        Intent share;
        if (selectedFiles.size() == 1) {
            share = new Intent(Intent.ACTION_SEND);
            share.setType(mimeType(selectedFiles.get(0)));
            share.putExtra(Intent.EXTRA_STREAM, selectedFiles.get(0));
        } else {
            share = new Intent(Intent.ACTION_SEND_MULTIPLE);
            share.setType("*/*");
            share.putParcelableArrayListExtra(Intent.EXTRA_STREAM, new ArrayList<>(selectedFiles));
        }
        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(share, "Share with a nearby device"));
    }

    private void extractArchive(Uri archive, Uri directory) throws IOException {
        ContentResolver resolver = getContentResolver();
        Uri rootDocument = DocumentsContract.buildDocumentUriUsingTree(
                directory, DocumentsContract.getTreeDocumentId(directory));
        InputStream raw = resolver.openInputStream(archive);
        if (raw == null) throw new IOException("Unable to open archive");
        try (InputStream source = raw;
             ZipInputStream zip = new ZipInputStream(new BufferedInputStream(source))) {
            ZipEntry entry;
            byte[] buffer = new byte[8192];
            while ((entry = zip.getNextEntry()) != null) {
                String safeName = safeEntryName(entry.getName());
                if (safeName == null) {
                    zip.closeEntry();
                    continue;
                }
                String[] parts = safeName.split("/");
                Uri parent = rootDocument;
                for (int i = 0; i < parts.length - 1; i++) {
                    parent = findOrCreate(parent, directory, "vnd.android.document/directory", parts[i]);
                }
                if (entry.isDirectory()) {
                    findOrCreate(parent, directory, "vnd.android.document/directory", parts[parts.length - 1]);
                } else {
                    Uri outputUri = createUniqueFile(
                            parent, directory, guessMime(parts[parts.length - 1]), parts[parts.length - 1]);
                    try (OutputStream out = resolver.openOutputStream(outputUri, "w")) {
                        if (out == null) throw new IOException("Unable to write extracted file");
                        int count;
                        while ((count = zip.read(buffer)) != -1) out.write(buffer, 0, count);
                    }
                }
                zip.closeEntry();
            }
        }
    }

    private Uri findOrCreate(Uri parent, Uri tree, String mime, String name) throws IOException {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(
                tree, DocumentsContract.getDocumentId(parent));
        try (Cursor cursor = getContentResolver().query(children,
                new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME},
                null, null, null)) {
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    if (name.equals(cursor.getString(1))) {
                        return DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0));
                    }
                }
            }
        }
        Uri created = DocumentsContract.createDocument(getContentResolver(), parent, mime, name);
        if (created == null) throw new IOException("Unable to create " + name);
        return created;
    }

    private Uri createUniqueFile(Uri parent, Uri tree, String mime, String name) throws IOException {
        String candidate = name;
        int suffix = 2;
        while (documentExists(parent, tree, candidate)) {
            int dot = name.lastIndexOf('.');
            candidate = dot > 0
                    ? name.substring(0, dot) + " (" + suffix + ")" + name.substring(dot)
                    : name + " (" + suffix + ")";
            suffix++;
        }
        Uri created = DocumentsContract.createDocument(getContentResolver(), parent, mime, candidate);
        if (created == null) throw new IOException("Unable to create " + candidate);
        return created;
    }

    private boolean documentExists(Uri parent, Uri tree, String name) {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(
                tree, DocumentsContract.getDocumentId(parent));
        try (Cursor cursor = getContentResolver().query(children,
                new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    if (name.equals(cursor.getString(0))) return true;
                }
            }
        }
        return false;
    }

    private String safeEntryName(String name) {
        if (name == null || name.isEmpty() || name.startsWith("/") || name.startsWith("\\") || name.contains("\\")) {
            return null;
        }
        String[] parts = name.split("/");
        for (String part : parts) {
            if ("..".equals(part) || ".".equals(part) || part.isEmpty()) return null;
        }
        return name;
    }

    private String mimeType(Uri uri) {
        String type = getContentResolver().getType(uri);
        return type == null ? "*/*" : type;
    }

    private String guessMime(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".gif")) return "image/gif";
        if (lower.endsWith(".mp4")) return "video/mp4";
        if (lower.endsWith(".pdf")) return "application/pdf";
        if (lower.endsWith(".txt")) return "text/plain";
        return "application/octet-stream";
    }

    private String displayName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) return cursor.getString(0);
        } catch (SecurityException | IllegalArgumentException ignored) {
            // Some providers do not expose metadata even while allowing file reads.
        }
        String segment = uri.getLastPathSegment();
        return segment == null ? "Selected file" : segment;
    }

    private long fileSize(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri,
                new String[]{OpenableColumns.SIZE}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst() && !cursor.isNull(0)) return cursor.getLong(0);
        } catch (SecurityException | IllegalArgumentException ignored) {
            return -1;
        }
        return -1;
    }

    private String formatSize(long bytes) {
        if (bytes < 0) return "Size not available";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(Locale.getDefault(), "%.1f KB", bytes / 1024.0);
        return String.format(Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private void notifyUser(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;

        if (requestCode == SAVE_ARCHIVE && data.getData() != null) {
            Uri destination = data.getData();
            ArrayList<Uri> files = new ArrayList<>(pendingArchiveFiles);
            pendingArchiveFiles.clear();
            runFileTask("Creating ZIP archive…", "ZIP archive created",
                    () -> writeArchive(destination, files));
            return;
        }
        if (requestCode == PICK_ARCHIVE && data.getData() != null) {
            pendingZip = data.getData();
            Intent folder = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            startActivityForResult(folder, PICK_DESTINATION);
            return;
        }
        if (requestCode == PICK_DESTINATION && data.getData() != null && pendingZip != null) {
            Uri destination = data.getData();
            Uri archive = pendingZip;
            pendingZip = null;
            runFileTask("Extracting archive…", "Archive extracted",
                    () -> extractArchive(archive, destination));
            return;
        }

        if (requestCode == PICK_FILES || requestCode == PICK_IMAGES || requestCode == PICK_VIDEOS) {
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                    addUri(data.getClipData().getItemAt(i).getUri(), data);
                }
            } else if (data.getData() != null) {
                addUri(data.getData(), data);
            }
            showScreen();
        }
    }

    private void addUri(Uri uri, Intent data) {
        if (!selectedFiles.contains(uri)) selectedFiles.add(uri);
        try {
            getContentResolver().takePersistableUriPermission(uri,
                    data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION));
        } catch (SecurityException ignored) {
            // Some document providers grant access only for the current process.
        }
    }

    private void writeArchive(Uri destination, List<Uri> files) throws IOException {
        OutputStream raw = getContentResolver().openOutputStream(destination);
        if (raw == null) throw new IOException("Unable to open destination");
        try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(raw))) {
            byte[] buffer = new byte[8192];
            ArrayList<String> names = new ArrayList<>();
            for (Uri uri : files) {
                String entryName = displayName(uri).replace("/", "_").replace("\\", "_");
                if (entryName.isEmpty() || ".".equals(entryName) || "..".equals(entryName)) {
                    entryName = "file";
                }
                String baseName = entryName;
                int suffix = 2;
                while (names.contains(entryName)) {
                    int dot = baseName.lastIndexOf('.');
                    entryName = dot > 0
                            ? baseName.substring(0, dot) + " (" + suffix + ")" + baseName.substring(dot)
                            : baseName + " (" + suffix + ")";
                    suffix++;
                }
                names.add(entryName);
                zip.putNextEntry(new ZipEntry(entryName));
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new IOException("Unable to read " + entryName);
                    int count;
                    while ((count = in.read(buffer)) != -1) zip.write(buffer, 0, count);
                }
                zip.closeEntry();
            }
        }

        private void runFileTask(String label, String successMessage, FileTask task) {
            working = true;
            workingLabel = label;
            showScreen();
            new Thread(() -> {
                String error = null;
                try {
                    task.run();
                } catch (IOException | SecurityException e) {
                    error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                }
                String result = error;
                runOnUiThread(() -> {
                    working = false;
                    workingLabel = "";
                    showScreen();
                    notifyUser(result == null ? successMessage : "File operation failed: " + result);
                });
            }, "file-send-archive").start();
        }
    }
}
