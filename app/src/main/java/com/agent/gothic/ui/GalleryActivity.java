package com.agent.gothic.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Native Famm portrait/reference gallery.
 * Bundled items are read from assets/gallery/index.json.
 * Additional locally-held, cleared artwork can be added with Android's system document picker.
 * Creator and source metadata are stored with each imported item.
 */
public final class GalleryActivity extends Activity {
    private static final int REQUEST_IMAGES = 4207;
    private static final String PREFS = "famm_gallery";
    private static final String IMPORTS = "local_imports";

    private final int bg = Color.rgb(10, 5, 18);
    private final int panel = Color.rgb(29, 16, 43);
    private final int pink = Color.rgb(255, 139, 198);
    private final int pale = Color.rgb(248, 226, 244);
    private final int muted = Color.rgb(185, 157, 190);
    private int density;
    private LinearLayout cards;
    private final List<GalleryItem> items = new ArrayList<>();

    private static final class GalleryItem {
        String file;
        String uri;
        String title;
        String author;
        String source;
        String category;
        String note;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        density = Math.max(1, (int)getResources().getDisplayMetrics().density);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN |
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_FULLSCREEN |
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        loadCatalogue();
        buildScreen();
    }

    private int d(int v) { return v * density; }

    private void loadCatalogue() {
        items.clear();
        try (InputStream in = getAssets().open("gallery/index.json")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int n;
            while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
            JSONArray array = new JSONArray(out.toString("UTF-8"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o == null) continue;
                GalleryItem item = new GalleryItem();
                item.file = o.optString("file", "");
                item.title = o.optString("title", "Без названия");
                item.author = o.optString("author", "Автор не указан");
                item.source = o.optString("source", "Источник не указан");
                item.category = o.optString("category", "Портреты");
                item.note = o.optString("note", "");
                if (!item.file.isEmpty() && isSafeAssetName(item.file)) items.add(item);
            }
        } catch (Exception ignored) {
            // Keep the locally imported collection available even if the bundled index is absent.
        }

        try {
            JSONArray imported = new JSONArray(
                    getSharedPreferences(PREFS, MODE_PRIVATE).getString(IMPORTS, "[]"));
            for (int i = 0; i < imported.length(); i++) {
                JSONObject o = imported.optJSONObject(i);
                if (o == null) continue;
                GalleryItem item = new GalleryItem();
                item.file = "";
                item.uri = o.optString("uri", "");
                item.title = o.optString("title", "Без названия");
                item.author = o.optString("author", "Автор не указан");
                item.source = o.optString("source", "Добавлено с устройства");
                item.category = o.optString("category", "Пользовательские материалы");
                item.note = o.optString("note", "");
                if (!item.uri.isEmpty()) items.add(item);
            }
        } catch (Exception ignored) {
            // Corrupt local metadata must not prevent the gallery from opening.
        }
    }

    private boolean isSafeAssetName(String name) {
        return !name.contains("..") && !name.startsWith("/")
                && name.matches("[A-Za-z0-9_./-]+");
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(d(18), d(14), d(18), d(12));
        root.setBackgroundColor(bg);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView back = text("‹  НАЗАД", 12, pink, true);
        back.setPadding(d(10), d(9), d(12), d(9));
        back.setBackground(shape(panel, pink, 12));
        back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(-2, -2));

        TextView add = text("＋ ДОБАВИТЬ", 11, pale, true);
        add.setGravity(Gravity.CENTER);
        add.setPadding(d(10), d(9), d(10), d(9));
        add.setBackground(shape(0xFF482344, 0xFFE78FC5, 12));
        add.setOnClickListener(v -> importImages());
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(-2, -2);
        addLp.setMargins(d(7), 0, d(7), 0);
        top.addView(add, addLp);

        TextView count = text(items.size() + " ШТ.", 10, muted, true);
        count.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        top.addView(count, new LinearLayout.LayoutParams(0, -1, 1));
        root.addView(top, new LinearLayout.LayoutParams(-1, d(42)));

        TextView heading = text("ГАЛЕРЕЯ FAMM", 29, pink, true);
        heading.setTypeface(Typeface.create("serif", Typeface.BOLD));
        heading.setPadding(0, d(13), 0, 0);
        root.addView(heading);

        TextView sub = text("ПОРТРЕТЫ · ВЫРАЖЕНИЯ · ДЕТАЛИ КОСТЮМА", 10, muted, true);
        sub.setPadding(0, d(4), 0, d(5));
        root.addView(sub);

        TextView hint = text("Добавляй только подходящие изображения с разрешением автора. Долгое нажатие на карточку — сведения об авторе и источнике.", 10, muted, false);
        hint.setPadding(0, 0, 0, d(12));
        root.addView(hint);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        cards = new LinearLayout(this);
        cards.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(cards, new ScrollView.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        if (items.isEmpty()) {
            TextView empty = text("Пока нет изображений. Нажми «Добавить» и выбери несколько файлов из памяти устройства.", 14, pale, false);
            empty.setPadding(d(18), d(24), d(18), d(24));
            empty.setBackground(shape(panel, 0xFF65466C, 16));
            cards.addView(empty);
        } else {
            GridLayout grid = new GridLayout(this);
            grid.setColumnCount(2);
            grid.setUseDefaultMargins(false);
            int screenW = getResources().getDisplayMetrics().widthPixels;
            int cardW = Math.max(d(150), (screenW - d(62)) / 2);
            for (GalleryItem item : items) {
                grid.addView(makeCard(item, cardW), new GridLayout.LayoutParams());
            }
            cards.addView(grid, new LinearLayout.LayoutParams(-1, -2));
        }

        TextView footer = text("ФАН-ГАЛЕРЕЯ · НЕОФИЦИАЛЬНЫЙ ПРОЕКТ", 9, muted, true);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, d(10), 0, 0);
        root.addView(footer);
        setContentView(root);
    }

    private View makeCard(GalleryItem item, int width) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(d(8), d(8), d(8), d(10));
        card.setBackground(shape(panel, 0xFF67436D, 16));

        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = width - d(9);
        lp.height = -2;
        lp.setMargins(d(3), d(4), d(3), d(9));
        card.setLayoutParams(lp);

        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Bitmap bitmap = loadBitmap(item);
        if (bitmap != null) image.setImageBitmap(bitmap);
        image.setBackground(shape(Color.rgb(20, 12, 28), 0xFF8A5A87, 12));
        card.addView(image, new LinearLayout.LayoutParams(-1, d(190)));

        TextView title = text(item.title, 15, pale, true);
        title.setPadding(d(4), d(9), d(4), d(2));
        card.addView(title);

        TextView category = text(item.category.toUpperCase(), 9, pink, true);
        category.setPadding(d(4), d(1), d(4), d(1));
        card.addView(category);

        TextView author = text(item.author, 10, muted, false);
        author.setMaxLines(2);
        author.setPadding(d(4), d(4), d(4), 0);
        card.addView(author);

        card.setOnClickListener(v -> showViewer(item, bitmap));
        card.setOnLongClickListener(v -> {
            if (item.uri != null && !item.uri.isEmpty()) editMetadata(item);
            else Toast.makeText(this, "Встроенные карточки редактируются в каталоге проекта.", Toast.LENGTH_SHORT).show();
            return true;
        });
        return card;
    }

    private void importImages() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION |
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, REQUEST_IMAGES);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_IMAGES || resultCode != RESULT_OK || data == null) return;

        int added = 0;
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                Uri uri = data.getClipData().getItemAt(i).getUri();
                if (saveImportedUri(uri)) added++;
            }
        } else if (data.getData() != null) {
            if (saveImportedUri(data.getData())) added++;
        }

        if (added > 0) {
            Toast.makeText(this, "Добавлено изображений: " + added, Toast.LENGTH_SHORT).show();
            loadCatalogue();
            buildScreen();
        }
    }

    private boolean saveImportedUri(Uri uri) {
        if (uri == null) return false;
        String value = uri.toString();
        JSONArray array;
        try {
            array = new JSONArray(getSharedPreferences(PREFS, MODE_PRIVATE)
                    .getString(IMPORTS, "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject old = array.optJSONObject(i);
                if (old != null && value.equals(old.optString("uri"))) return false;
            }

            try {
                getContentResolver().takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (SecurityException ignored) {
                // Some document providers grant a transient URI; keep it for this session.
            }

            String name = queryDisplayName(uri);
            JSONObject item = new JSONObject();
            item.put("uri", value);
            item.put("title", stripExtension(name));
            item.put("author", "Автор не указан");
            item.put("source", "Добавлено с устройства");
            item.put("category", "Пользовательские материалы");
            item.put("note", "Долгое нажатие на карточку позволяет заполнить автора и источник.");
            array.put(item);
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putString(IMPORTS, array.toString()).apply();
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private String queryDisplayName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (column >= 0) return cursor.getString(column);
            }
        } catch (Exception ignored) {
        }
        return "Изображение";
    }

    private String stripExtension(String value) {
        if (value == null || value.trim().isEmpty()) return "Изображение Famm";
        int dot = value.lastIndexOf('.');
        return dot > 0 ? value.substring(0, dot) : value;
    }

    private void editMetadata(GalleryItem item) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(d(18), d(8), d(18), d(4));

        EditText title = field("Название", item.title);
        EditText author = field("Автор", item.author);
        EditText source = field("Источник / ссылка", item.source);
        EditText category = field("Категория", item.category);
        form.addView(title);
        form.addView(author);
        form.addView(source);
        form.addView(category);

        new AlertDialog.Builder(this)
                .setTitle("Сведения об изображении")
                .setView(form)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (dialog, which) -> {
                    updateImportedMetadata(item.uri, title.getText().toString(),
                            author.getText().toString(), source.getText().toString(),
                            category.getText().toString());
                    loadCatalogue();
                    buildScreen();
                })
                .show();
    }

    private EditText field(String hint, String value) {
        EditText edit = new EditText(this);
        edit.setSingleLine(true);
        edit.setTextSize(14);
        edit.setTextColor(pale);
        edit.setHintTextColor(muted);
        edit.setHint(hint);
        edit.setText(value);
        return edit;
    }

    private void updateImportedMetadata(String uri, String title, String author,
                                        String source, String category) {
        try {
            JSONArray array = new JSONArray(getSharedPreferences(PREFS, MODE_PRIVATE)
                    .getString(IMPORTS, "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o == null || !uri.equals(o.optString("uri"))) continue;
                o.put("title", nonEmpty(title, "Изображение Famm"));
                o.put("author", nonEmpty(author, "Автор не указан"));
                o.put("source", nonEmpty(source, "Источник не указан"));
                o.put("category", nonEmpty(category, "Пользовательские материалы"));
                break;
            }
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putString(IMPORTS, array.toString()).apply();
        } catch (Exception ignored) {
            Toast.makeText(this, "Не удалось сохранить сведения.", Toast.LENGTH_SHORT).show();
        }
    }

    private String nonEmpty(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }

    private Bitmap loadBitmap(GalleryItem item) {
        if (item.uri != null && !item.uri.isEmpty()) {
            try (InputStream in = getContentResolver().openInputStream(Uri.parse(item.uri))) {
                return decodeSampled(in);
            } catch (Exception ignored) {
                return null;
            }
        }
        try (InputStream in = getAssets().open("gallery/" + item.file)) {
            return decodeSampled(in);
        } catch (Exception ignored) {
            return null;
        }
    }

    private Bitmap decodeSampled(InputStream source) throws Exception {
        if (source == null) return null;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int n;
        while ((n = source.read(buffer)) > 0) bytes.write(buffer, 0, n);
        byte[] data = bytes.toByteArray();

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, bounds);
        int sample = 1;
        while (bounds.outWidth / sample > 2048 || bounds.outHeight / sample > 2048) {
            sample *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        options.inScaled = false;
        return BitmapFactory.decodeByteArray(data, 0, data.length, options);
    }

    private void showViewer(GalleryItem item, Bitmap bitmap) {
        if (bitmap == null) {
            Toast.makeText(this, "Не удалось открыть файл. Возможно, он был перемещён.", Toast.LENGTH_LONG).show();
            return;
        }

        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(d(14), d(14), d(14), d(14));
        content.setBackground(shape(bg, 0xFF8E5C8D, 18));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text(item.title, 18, pale, true);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView close = text("✕", 18, pink, true);
        close.setPadding(d(12), d(6), d(6), d(6));
        close.setOnClickListener(v -> dialog.dismiss());
        top.addView(close);
        content.addView(top);

        ImageView full = new ImageView(this);
        full.setImageBitmap(bitmap);
        full.setAdjustViewBounds(true);
        full.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams imageLp = new LinearLayout.LayoutParams(-1, 0, 1);
        imageLp.setMargins(0, d(10), 0, d(10));
        content.addView(full, imageLp);

        content.addView(text(item.author, 12, pale, true));
        TextView source = text(item.source, 10, muted, false);
        source.setPadding(0, d(4), 0, 0);
        content.addView(source);
        if (!item.note.isEmpty()) {
            TextView note = text(item.note, 10, muted, false);
            note.setPadding(0, d(4), 0, 0);
            content.addView(note);
        }

        dialog.setContentView(content);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        dialog.show();
        if (w != null) w.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }

    private GradientDrawable shape(int color, int stroke, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(d(radius));
        drawable.setStroke(d(1), stroke);
        return drawable;
    }
}
