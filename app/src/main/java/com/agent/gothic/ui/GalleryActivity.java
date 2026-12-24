package com.agent.gothic.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Movie;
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
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Native Famm art gallery with multi-select import and persistent attribution metadata. */
public final class GalleryActivity extends Activity {
    private static final int REQUEST_IMAGES = 4207;
    private static final int REQUEST_ANIMATIONS = 4208;
    private static final int REQUEST_RIG = 4209;
    private static final long MAX_GIF_BYTES = 64L * 1024L * 1024L;
    private static final long MAX_RIG_ZIP_BYTES = 32L * 1024L * 1024L;
    private static final long MAX_RIG_ATLAS_BYTES = 20L * 1024L * 1024L;
    private static final long MAX_RIG_MANIFEST_BYTES = 1024L * 1024L;
    private static final int MAX_RIG_ATLAS_SIDE = 4096;
    private static final long MAX_RIG_ATLAS_PIXELS = 16L * 1024L * 1024L;
    private static final int MAX_RIG_LAYERS = 32;
    private static final int MAX_RIG_FRAMES = 2000;
    private static final int MAX_GIF_SIDE = 4096;
    private static final long MAX_GIF_PIXELS = 16L * 1024L * 1024L;
    private static final Set<String> ANIMATION_CLIPS = new LinkedHashSet<>(Arrays.asList(
            "IDLE", "LISTEN", "TALK", "GREET", "WAVE", "THINK", "LAUGH", "POINT",
            "NOD", "SHRUG", "SURPRISE", "ANNOYED", "WORRIED", "CELEBRATE", "SHY", "INSPECT"
    ));
    private static final String PREFS = "famm_gallery";
    private static final String IMPORTS = "local_imports";
    private static final String ALL = "Все материалы";

    private final int bg = Color.rgb(10, 5, 18);
    private final int panel = Color.rgb(29, 16, 43);
    private final int pink = Color.rgb(255, 139, 198);
    private final int pale = Color.rgb(248, 226, 244);
    private final int muted = Color.rgb(185, 157, 190);
    private int density;
    private LinearLayout content;
    private String selectedCategory = ALL;
    private final List<GalleryItem> items = new ArrayList<>();

    private static final class GalleryItem {
        String file;
        String uri;
        String title;
        String author;
        String source;
        String category;
        String permissionNote;
        String note;
        boolean imported;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        density = Math.max(1, (int) getResources().getDisplayMetrics().density);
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

    private int d(int value) { return value * density; }

    private void loadCatalogue() {
        items.clear();
        try (InputStream in = getAssets().open("gallery/index.json")) {
            JSONArray array = new JSONArray(readText(in));
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o == null) continue;
                GalleryItem item = new GalleryItem();
                item.file = o.optString("file", "");
                item.title = o.optString("title", "Без названия");
                item.author = o.optString("author", "Автор не указан");
                item.source = o.optString("source", "Источник не указан");
                item.category = o.optString("category", "Портреты");
                item.permissionNote = o.optString("permission", "");
                item.note = o.optString("note", "");
                item.imported = false;
                if (!item.file.isEmpty() && isSafeAssetName(item.file)) items.add(item);
            }
        } catch (Exception ignored) {
            // Locally imported materials remain available if the bundled catalogue is missing.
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
                item.permissionNote = o.optString("permission", "");
                item.note = o.optString("note", "");
                item.imported = true;
                if (!item.uri.isEmpty()) items.add(item);
            }
        } catch (Exception ignored) {
            // Invalid local metadata must not prevent the gallery from opening.
        }
    }

    private String readText(InputStream in) throws Exception {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int n;
        while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
        return out.toString("UTF-8");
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
        add.setPadding(d(12), d(9), d(12), d(9));
        add.setBackground(shape(0xFF482344, 0xFFE78FC5, 12));
        add.setOnClickListener(v -> importImages());
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(-2, -2);
        addLp.setMargins(d(7), 0, d(5), 0);
        top.addView(add, addLp);

        TextView addGif = text("＋ GIF", 11, pale, true);
        addGif.setGravity(Gravity.CENTER);
        addGif.setPadding(d(10), d(9), d(10), d(9));
        addGif.setBackground(shape(0xFF302044, 0xFFB97CC8, 12));
        addGif.setOnClickListener(v -> importAnimations());
        LinearLayout.LayoutParams gifLp = new LinearLayout.LayoutParams(-2, -2);
        gifLp.setMargins(d(2), 0, d(4), 0);
        top.addView(addGif, gifLp);

        boolean rigInstalled = hasInstalledRig();
        TextView addRig = text(rigInstalled ? "RIG ✓" : "＋ RIG", 10, pale, true);
        addRig.setGravity(Gravity.CENTER);
        addRig.setPadding(d(9), d(9), d(9), d(9));
        addRig.setBackground(shape(0xFF39264B, 0xFF9C82C9, 12));
        addRig.setOnClickListener(v -> {
            if (hasInstalledRig()) showRigOptions();
            else importLayeredRig();
        });
        LinearLayout.LayoutParams rigLp = new LinearLayout.LayoutParams(-2, -2);
        rigLp.setMargins(d(2), 0, d(5), 0);
        top.addView(addRig, rigLp);

        TextView count = text(items.size() + " АРТОВ · " + countAvailableAnimations() + "/16 GIF", 8, muted, true);
        count.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        count.setOnClickListener(v -> manageAnimations());
        count.setContentDescription("Управление пользовательскими GIF-анимациями");
        top.addView(count, new LinearLayout.LayoutParams(0, -1, 1));
        root.addView(top, new LinearLayout.LayoutParams(-1, d(42)));

        TextView heading = text("ГАЛЕРЕЯ FAMM", 29, pink, true);
        heading.setTypeface(Typeface.create("serif", Typeface.BOLD));
        heading.setPadding(0, d(13), 0, 0);
        root.addView(heading);

        TextView sub = text("ПОРТРЕТЫ  ·  ВЫРАЖЕНИЯ  ·  ПОЗЫ  ·  ИЛЛЮСТРАЦИИ", 10, muted, true);
        sub.setPadding(0, d(4), 0, d(5));
        root.addView(sub);

        TextView hint = text(
                "Встроенные GIF-клипы уже доступны. «＋ GIF» заменяет выбранные реакции пользовательскими файлами; «＋ RIG» устанавливает пакет famm_rig.zip из famm_rig.json и famm_layers_atlas.webp.",
                10, muted, false);
        hint.setPadding(0, 0, 0, d(10));
        root.addView(hint);

        HorizontalScrollView filtersScroll = new HorizontalScrollView(this);
        filtersScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout filters = new LinearLayout(this);
        filters.setOrientation(LinearLayout.HORIZONTAL);
        Set<String> categories = new LinkedHashSet<>();
        categories.add(ALL);
        for (GalleryItem item : items) categories.add(item.category);
        if (!categories.contains(selectedCategory)) selectedCategory = ALL;
        for (String category : categories) {
            TextView chip = text(category, 10,
                    selectedCategory.equals(category) ? bg : pale, true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(d(13), d(8), d(13), d(8));
            chip.setBackground(shape(selectedCategory.equals(category) ? pink : panel,
                    selectedCategory.equals(category) ? pink : 0xFF65466C, 18));
            LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(-2, -2);
            chipLp.setMargins(0, 0, d(7), d(10));
            filters.addView(chip, chipLp);
            chip.setOnClickListener(v -> {
                selectedCategory = category;
                buildScreen();
            });
        }
        filtersScroll.addView(filters);
        root.addView(filtersScroll, new LinearLayout.LayoutParams(-1, -2));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        List<GalleryItem> visible = new ArrayList<>();
        for (GalleryItem item : items) {
            if (ALL.equals(selectedCategory) || selectedCategory.equals(item.category)) {
                visible.add(item);
            }
        }
        if (visible.isEmpty()) {
            String message = items.isEmpty()
                    ? "Галерея пока пуста. Нажми «Добавить», чтобы выбрать несколько изображений с устройства."
                    : "В этой категории пока нет изображений.";
            TextView empty = text(message, 14, pale, false);
            empty.setPadding(d(18), d(24), d(18), d(24));
            empty.setBackground(shape(panel, 0xFF65466C, 16));
            content.addView(empty);
        } else {
            GridLayout grid = new GridLayout(this);
            grid.setColumnCount(2);
            grid.setUseDefaultMargins(false);
            int screenW = getResources().getDisplayMetrics().widthPixels;
            int cardW = Math.max(d(132), (screenW - d(62)) / 2);
            for (GalleryItem item : visible) {
                View card = makeCard(item);
                GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
                lp.width = cardW;
                lp.height = GridLayout.LayoutParams.WRAP_CONTENT;
                lp.setMargins(d(3), d(4), d(3), d(9));
                grid.addView(card, lp);
            }
            content.addView(grid, new LinearLayout.LayoutParams(-1, -2));
        }

        TextView footer = text("ФАН-ГАЛЕРЕЯ  ·  НЕОФИЦИАЛЬНЫЙ ПРОЕКТ", 9, muted, true);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, d(10), 0, 0);
        root.addView(footer);
        setContentView(root);
    }

    private View makeCard(GalleryItem item) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(d(8), d(8), d(8), d(10));
        card.setBackground(shape(panel, 0xFF67436D, 16));

        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Bitmap preview = loadBitmap(item, 640);
        if (preview != null) image.setImageBitmap(preview);
        image.setContentDescription(item.title);
        image.setBackground(shape(Color.rgb(20, 12, 28), 0xFF8A5A87, 12));
        card.addView(image, new LinearLayout.LayoutParams(-1, d(190)));

        TextView title = text(item.title, 15, pale, true);
        title.setMaxLines(2);
        title.setPadding(d(4), d(9), d(4), d(2));
        card.addView(title);

        TextView category = text(item.category.toUpperCase(), 9, pink, true);
        category.setMaxLines(1);
        category.setPadding(d(4), d(1), d(4), d(1));
        card.addView(category);

        TextView author = text(item.author, 10, muted, false);
        author.setMaxLines(2);
        author.setPadding(d(4), d(4), d(4), 0);
        card.addView(author);

        card.setOnClickListener(v -> showViewer(item));
        card.setOnLongClickListener(v -> {
            showCardOptions(item);
            return true;
        });
        return card;
    }

    private void showCardOptions(GalleryItem item) {
        if (!item.imported) {
            new AlertDialog.Builder(this)
                    .setTitle(item.title)
                    .setItems(new String[]{"Просмотреть", "Сведения об источнике"}, (dialog, which) -> {
                        if (which == 0) showViewer(item);
                        else showDetails(item);
                    }).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(item.title)
                .setItems(new String[]{"Просмотреть", "Изменить сведения", "Убрать из галереи"},
                        (dialog, which) -> {
                            if (which == 0) showViewer(item);
                            else if (which == 1) editMetadata(item);
                            else if (which == 2) confirmRemove(item);
                        }).show();
    }

    private void showRigOptions() {
        new AlertDialog.Builder(this)
                .setTitle("Пользовательский риг Famm")
                .setItems(new String[]{"Состав layered rig", "Заменить layered rig", "Удалить layered rig"}, (dialog, which) -> {
                    if (which == 0) showRigInfo();
                    else if (which == 1) importLayeredRig();
                    else if (which == 2) confirmRemoveRig();
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void showRigInfo() {
        File directory = new File(getFilesDir(), "famm_rig");
        File manifestFile = new File(directory, "famm_rig.json");
        File atlasFile = new File(directory, "famm_layers_atlas.webp");
        try (InputStream input = new FileInputStream(manifestFile)) {
            JSONObject manifest = new JSONObject(readText(input));
            StringBuilder details = new StringBuilder();
            details.append("Canvas aspect: ")
                    .append(String.format(Locale.ROOT, "%.3f", manifest.optDouble("canvasAspect", 0)))
                    .append("\n");

            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream atlasInput = new FileInputStream(atlasFile)) {
                BitmapFactory.decodeStream(atlasInput, null, bounds);
            }
            details.append("Атлас: ").append(bounds.outWidth).append(" × ").append(bounds.outHeight)
                    .append(" px · ")
                    .append(String.format(Locale.ROOT, "%.2f MiB", atlasFile.length() / (1024.0 * 1024.0)))
                    .append("\n\n");

            JSONArray layers = manifest.optJSONArray("layers");
            details.append("СЛОИ · ").append(layers == null ? 0 : layers.length()).append("\n");
            if (layers != null) {
                for (int i = 0; i < layers.length(); i++) {
                    JSONObject layer = layers.optJSONObject(i);
                    if (layer == null) continue;
                    details.append("• ").append(layer.optString("id", "?"))
                            .append(" · z=").append(layer.optDouble("z", 0)).append("\n");
                }
            }

            JSONObject animations = manifest.optJSONObject("animations");
            details.append("\nКЛИПЫ\n");
            if (animations == null || animations.length() == 0) {
                details.append("Нет анимаций.\n");
            } else {
                Iterator<String> clips = animations.keys();
                while (clips.hasNext()) {
                    String name = clips.next();
                    JSONObject animation = animations.optJSONObject(name);
                    if (animation == null) continue;
                    JSONArray frames = animation.optJSONArray("frames");
                    details.append("• ").append(name)
                            .append(" · ").append(animation.optInt("durationMs", 0)).append(" ms")
                            .append(" · ").append(frames == null ? 0 : frames.length()).append(" кадров")
                            .append(animation.optBoolean("loop", false) ? " · loop" : "")
                            .append("\n");
                }
            }

            JSONObject expressions = manifest.optJSONObject("expressions");
            details.append("\nВЫРАЖЕНИЯ\n");
            if (expressions == null || expressions.length() == 0) {
                details.append("Нет отдельных выражений.\n");
            } else {
                Iterator<String> names = expressions.keys();
                while (names.hasNext()) details.append("• ").append(names.next()).append("\n");
            }

            new AlertDialog.Builder(this)
                    .setTitle("Состав layered rig")
                    .setMessage(details.toString())
                    .setPositiveButton("Закрыть", null)
                    .setNeutralButton("Заменить", (dialog, which) -> importLayeredRig())
                    .show();
        } catch (Exception error) {
            Toast.makeText(this, "Не удалось прочитать manifest рига.", Toast.LENGTH_LONG).show();
        }
    }

    private void confirmRemoveRig() {
        new AlertDialog.Builder(this)
                .setTitle("Удалить пользовательский риг?")
                .setMessage("Персонаж вернётся к стандартному портрету и доступным GIF-клипам. Галерея изображений и сохранение истории не изменятся.")
                .setNegativeButton("Оставить риг", null)
                .setPositiveButton("Удалить риг", (dialog, which) -> {
                    File directory = new File(getFilesDir(), "famm_rig");
                    deleteTree(directory);
                    boolean removed = !directory.exists();
                    Toast.makeText(this,
                            removed ? "Пользовательский риг удалён."
                                    : "Не удалось удалить риг.",
                            Toast.LENGTH_LONG).show();
                    buildScreen();
                })
                .show();
    }

    private void importLayeredRig() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/zip");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(intent, REQUEST_RIG);
    }

    private boolean hasInstalledRig() {
        File directory = new File(getFilesDir(), "famm_rig");
        return new File(directory, "famm_rig.json").isFile()
                && new File(directory, "famm_layers_atlas.webp").isFile();
    }

    private void importAnimations() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/gif");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivityForResult(intent, REQUEST_ANIMATIONS);
    }

    private void manageAnimations() {
        File directory = new File(getFilesDir(), "animations");
        List<File> installed = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (String clip : ANIMATION_CLIPS) {
            File file = new File(directory, clip + ".gif");
            if (!file.isFile()) continue;
            installed.add(file);
            labels.add(clip + " · " + String.format(Locale.ROOT, "%.1f KiB",
                    file.length() / 1024.0));
        }

        AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                .setTitle("Пользовательские GIF · " + installed.size() + "/16");
        if (installed.isEmpty()) {
            dialog.setMessage("Встроенные анимации доступны: 16/16. Пользовательские замены пока не установлены. Импортируй GIF с именами IDLE.gif, TALK.gif, WAVE.gif и т. д., чтобы заменить отдельные клипы.");
        } else {
            dialog.setItems(labels.toArray(new String[0]),
                    (window, which) -> confirmRemoveAnimation(installed.get(which)));
        }
        dialog.setPositiveButton("Импортировать GIF", (window, which) -> importAnimations())
                .setNegativeButton("Закрыть", null)
                .show();
    }

    private void confirmRemoveAnimation(File animation) {
        File directory = new File(getFilesDir(), "animations");
        String name = animation == null ? "" : animation.getName();
        String clip = name.toLowerCase(Locale.ROOT).endsWith(".gif")
                ? name.substring(0, name.length() - 4).toUpperCase(Locale.ROOT) : "";
        if (!ANIMATION_CLIPS.contains(clip)
                || animation.getParentFile() == null
                || !directory.equals(animation.getParentFile())) {
            Toast.makeText(this, "Недопустимый GIF-клип.", Toast.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Удалить " + clip + ".gif?")
                .setMessage("Клип будет удалён из приложения. Если он сейчас воспроизводится, движок переключится на доступный риг, GIF из APK или портрет.")
                .setNegativeButton("Оставить", null)
                .setPositiveButton("Удалить", (dialog, which) -> {
                    boolean removed = animation.delete() || !animation.exists();
                    Toast.makeText(this,
                            removed ? "Клип удалён: " + clip
                                    : "Не удалось удалить GIF-клип.",
                            Toast.LENGTH_LONG).show();
                    buildScreen();
                })
                .show();
    }

    private int countAvailableAnimations() {
        File directory = new File(getFilesDir(), "animations");
        int count = 0;
        for (String clip : ANIMATION_CLIPS) {
            if (new File(directory, clip + ".gif").isFile()) {
                count++;
                continue;
            }
            try (InputStream ignored = getAssets().open("animations/" + clip + ".gif")) {
                count++;
            } catch (IOException ignored) {
                // A missing bundled clip is reflected in the gallery counter.
            }
        }
        return count;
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
        if (requestCode == REQUEST_RIG) {
            if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
            Uri selected = data.getData();
            String displayName = queryDisplayName(selected);
            if (displayName == null || !displayName.toLowerCase(Locale.ROOT).endsWith(".zip")) {
                Toast.makeText(this, "Выбери ZIP-пакет рига Famm.", Toast.LENGTH_LONG).show();
                return;
            }
            Toast.makeText(this, "Проверяю пакет рига…", Toast.LENGTH_SHORT).show();
            new Thread(() -> {
                boolean installed = importLayeredRigBundle(selected);
                runOnUiThread(() -> {
                    if (isFinishing()) return;
                    Toast.makeText(this,
                            installed ? "Риг установлен. Персонаж обновится автоматически."
                                    : "Пакет отклонён. Проверь состав и формат ZIP.",
                            Toast.LENGTH_LONG).show();
                    buildScreen();
                });
            }, "famm-rig-import").start();
            return;
        }
        if (requestCode == REQUEST_ANIMATIONS) {
            if (resultCode != RESULT_OK || data == null) return;
            int added = 0;
            int rejected = 0;
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                    if (saveAnimation(data.getClipData().getItemAt(i).getUri())) added++;
                    else rejected++;
                }
            } else if (data.getData() != null) {
                if (saveAnimation(data.getData())) added++;
                else rejected++;
            }
            String message = "Добавлено GIF: " + added;
            if (rejected > 0) message += " · пропущено: " + rejected;
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            buildScreen();
            return;
        }
        if (requestCode != REQUEST_IMAGES || resultCode != RESULT_OK || data == null) return;

        int added = 0;
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                Uri uri = data.getClipData().getItemAt(i).getUri();
                if (saveImportedUri(uri)) added++;
            }
        } else if (data.getData() != null && saveImportedUri(data.getData())) {
            added++;
        }

        if (added > 0) {
            Toast.makeText(this, "Добавлено изображений: " + added, Toast.LENGTH_SHORT).show();
            loadCatalogue();
            buildScreen();
        } else {
            Toast.makeText(this, "Новые изображения не добавлены.", Toast.LENGTH_SHORT).show();
        }
    }

    private boolean importLayeredRigBundle(Uri uri) {
        File zipFile = new File(getFilesDir(), "famm_rig_import.zip.tmp");
        File staging = new File(getFilesDir(), "famm_rig_staging");
        File installed = new File(getFilesDir(), "famm_rig");
        File backup = new File(getFilesDir(), "famm_rig_backup");
        try {
            if (zipFile.exists() && !zipFile.delete()) return false;
            deleteTree(staging);
            if (!staging.mkdirs()) return false;

            try (InputStream input = getContentResolver().openInputStream(uri);
                 FileOutputStream output = new FileOutputStream(zipFile)) {
                if (input == null || !copyBounded(input, output, MAX_RIG_ZIP_BYTES)) return false;
                output.flush();
            }

            HashSet<String> seen = new HashSet<>();
            long[] total = {0L};
            try (ZipInputStream zip = new ZipInputStream(new FileInputStream(zipFile))) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    String name = entry.getName();
                    if (entry.isDirectory()
                            || !("famm_rig.json".equals(name) || "famm_layers_atlas.webp".equals(name))
                            || !seen.add(name)) return false;
                    long limit = "famm_rig.json".equals(name)
                            ? MAX_RIG_MANIFEST_BYTES : MAX_RIG_ATLAS_BYTES;
                    if (entry.getSize() > limit) return false;
                    File destination = new File(staging, name);
                    try (FileOutputStream output = new FileOutputStream(destination)) {
                        if (!copyZipEntryBounded(zip, output, limit, total)) return false;
                        output.flush();
                    }
                    zip.closeEntry();
                }
            }

            if (seen.size() != 2) return false;
            File manifest = new File(staging, "famm_rig.json");
            File atlas = new File(staging, "famm_layers_atlas.webp");
            if (!validateRigBundle(manifest, atlas)) return false;

            File revision = new File(staging, ".rig_version");
            try (FileOutputStream marker = new FileOutputStream(revision)) {
                marker.write(Long.toString(System.nanoTime()).getBytes("UTF-8"));
                marker.flush();
            }
            if (revision.length() == 0L) return false;

            deleteTree(backup);
            boolean movedOld = false;
            if (installed.exists()) {
                movedOld = installed.renameTo(backup);
                if (!movedOld) return false;
            }
            if (!staging.renameTo(installed)) {
                if (movedOld) backup.renameTo(installed);
                return false;
            }
            deleteTree(backup);
            return true;
        } catch (OutOfMemoryError | Exception ignored) {
            return false;
        } finally {
            if (zipFile.exists()) zipFile.delete();
            if (staging.exists()) deleteTree(staging);
        }
    }

    private boolean copyBounded(InputStream input, FileOutputStream output, long limit)
            throws IOException {
        byte[] buffer = new byte[8192];
        long total = 0L;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > limit) return false;
            output.write(buffer, 0, read);
        }
        return total > 0L;
    }

    private boolean copyZipEntryBounded(InputStream input, FileOutputStream output,
                                        long entryLimit, long[] total) throws IOException {
        byte[] buffer = new byte[8192];
        long entryBytes = 0L;
        int read;
        while ((read = input.read(buffer)) != -1) {
            entryBytes += read;
            total[0] += read;
            if (entryBytes > entryLimit
                    || total[0] > MAX_RIG_MANIFEST_BYTES + MAX_RIG_ATLAS_BYTES) return false;
            output.write(buffer, 0, read);
        }
        return entryBytes > 0L;
    }

    private boolean validateRigBundle(File manifest, File atlas) {
        if (!manifest.isFile() || !atlas.isFile()
                || manifest.length() <= 0 || manifest.length() > MAX_RIG_MANIFEST_BYTES
                || atlas.length() <= 0 || atlas.length() > MAX_RIG_ATLAS_BYTES) return false;

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = new FileInputStream(atlas)) {
            BitmapFactory.decodeStream(input, null, bounds);
        } catch (Exception error) {
            return false;
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0
                || bounds.outWidth > MAX_RIG_ATLAS_SIDE || bounds.outHeight > MAX_RIG_ATLAS_SIDE
                || (long) bounds.outWidth * bounds.outHeight > MAX_RIG_ATLAS_PIXELS
                || bounds.outMimeType == null
                || !bounds.outMimeType.toLowerCase(Locale.ROOT).contains("webp")) return false;

        try (InputStream input = new FileInputStream(manifest)) {
            JSONObject root = new JSONObject(readText(input));
            if (!"famm_layers_atlas.webp".equals(root.optString("atlas", ""))) return false;
            double aspect = root.optDouble("canvasAspect", Double.NaN);
            if (!isFinite(aspect) || aspect < .1 || aspect > 4.0) return false;

            JSONArray layerArray = root.optJSONArray("layers");
            if (layerArray == null || layerArray.length() < 1
                    || layerArray.length() > MAX_RIG_LAYERS) return false;
            HashSet<String> layerIds = new HashSet<>();
            for (int i = 0; i < layerArray.length(); i++) {
                JSONObject layer = layerArray.optJSONObject(i);
                if (layer == null) return false;
                String id = layer.optString("id", "");
                if (!id.matches("[A-Za-z0-9_-]{1,48}") || !layerIds.add(id)
                        || !validRigState(layer, null, bounds.outWidth, bounds.outHeight)) return false;
            }

            JSONObject animations = root.optJSONObject("animations");
            if (animations != null) {
                Iterator<String> clips = animations.keys();
                while (clips.hasNext()) {
                    String clip = clips.next();
                    if (!ANIMATION_CLIPS.contains(clip.toUpperCase(Locale.ROOT))) return false;
                    JSONObject animation = animations.optJSONObject(clip);
                    if (animation == null) return false;
                    JSONArray frames = animation.optJSONArray("frames");
                    if (frames == null || frames.length() < 1
                            || frames.length() > MAX_RIG_FRAMES) return false;
                    int previousTime = -1;
                    for (int i = 0; i < frames.length(); i++) {
                        JSONObject frame = frames.optJSONObject(i);
                        if (frame == null) return false;
                        int at = frame.optInt("atMs", i * 100);
                        if (at < 0 || at > 600000 || at < previousTime) return false;
                        previousTime = at;
                        JSONObject states = frame.optJSONObject("layers");
                        if (states == null) return false;
                        Iterator<String> ids = states.keys();
                        while (ids.hasNext()) {
                            String id = ids.next();
                            JSONObject override = states.optJSONObject(id);
                            JSONObject base = findRigLayer(layerArray, id);
                            if (base == null || override == null
                                    || !validRigState(override, base, bounds.outWidth, bounds.outHeight)) return false;
                        }
                    }
                    int duration = animation.optInt("durationMs", previousTime + 100);
                    if (duration < 1 || duration > 600000 || duration <= previousTime) return false;
                }
            }

            JSONObject expressions = root.optJSONObject("expressions");
            if (expressions != null) {
                HashSet<String> allowed = new HashSet<>(Arrays.asList(
                        "NEUTRAL", "SMILE", "HAPPY", "TALKING", "THINKING", "LAUGHING",
                        "SURPRISED", "ANNOYED", "WORRIED", "SHY", "CONFUSED"));
                Iterator<String> names = expressions.keys();
                while (names.hasNext()) {
                    String name = names.next();
                    if (!allowed.contains(name.toUpperCase(Locale.ROOT))) return false;
                    JSONObject states = expressions.optJSONObject(name);
                    if (states == null) return false;
                    Iterator<String> ids = states.keys();
                    while (ids.hasNext()) {
                        String id = ids.next();
                        JSONObject override = states.optJSONObject(id);
                        JSONObject base = findRigLayer(layerArray, id);
                        if (base == null || override == null
                                || !validRigState(override, base, bounds.outWidth, bounds.outHeight)) return false;
                    }
                }
            }
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private JSONObject findRigLayer(JSONArray layers, String id) {
        for (int i = 0; i < layers.length(); i++) {
            JSONObject layer = layers.optJSONObject(i);
            if (layer != null && id.equals(layer.optString("id"))) return layer;
        }
        return null;
    }

    private boolean validRigState(JSONObject state, JSONObject base, int atlasWidth, int atlasHeight) {
        double sx = rigValue(state, base, "srcX", Double.NaN);
        double sy = rigValue(state, base, "srcY", Double.NaN);
        double sw = rigValue(state, base, "srcW", Double.NaN);
        double sh = rigValue(state, base, "srcH", Double.NaN);
        double x = rigValue(state, base, "x", Double.NaN);
        double y = rigValue(state, base, "y", Double.NaN);
        double w = rigValue(state, base, "w", Double.NaN);
        double h = rigValue(state, base, "h", Double.NaN);
        double px = rigValue(state, base, "pivotX", .5);
        double py = rigValue(state, base, "pivotY", .5);
        double ox = rigValue(state, base, "offsetX", 0);
        double oy = rigValue(state, base, "offsetY", 0);
        double scaleX = rigValue(state, base, "scaleX", 1);
        double scaleY = rigValue(state, base, "scaleY", 1);
        double rotation = rigValue(state, base, "rotation", 0);
        double alpha = rigValue(state, base, "alpha", 1);
        return isInteger(sx) && isInteger(sy) && isInteger(sw) && isInteger(sh)
                && sx >= 0 && sy >= 0 && sw >= 1 && sh >= 1
                && sx + sw <= atlasWidth && sy + sh <= atlasHeight
                && isFinite(x) && isFinite(y) && isFinite(w) && isFinite(h)
                && x >= -2 && x <= 2 && y >= -2 && y <= 2
                && w > 0 && w <= 4 && h > 0 && h <= 4
                && isFinite(px) && isFinite(py) && px >= -4 && px <= 4 && py >= -4 && py <= 4
                && isFinite(ox) && isFinite(oy) && Math.abs(ox) <= 4 && Math.abs(oy) <= 4
                && isFinite(scaleX) && isFinite(scaleY) && scaleX > 0 && scaleX < 5
                && scaleY > 0 && scaleY < 5 && isFinite(rotation) && Math.abs(rotation) <= 3600
                && isFinite(alpha) && alpha >= 0 && alpha <= 1;
    }

    private double rigValue(JSONObject primary, JSONObject fallback, String key, double defaultValue) {
        if (primary != null && primary.has(key)) return primary.optDouble(key, Double.NaN);
        if (fallback != null && fallback.has(key)) return fallback.optDouble(key, Double.NaN);
        return defaultValue;
    }

    private boolean isFinite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    private boolean isInteger(double value) {
        return isFinite(value) && Math.rint(value) == value;
    }

    private void deleteTree(File path) {
        if (path == null || !path.exists()) return;
        if (path.isDirectory()) {
            File[] children = path.listFiles();
            if (children != null) for (File child : children) deleteTree(child);
        }
        path.delete();
    }

    private boolean saveAnimation(Uri uri) {
        if (uri == null) return false;
        String displayName = queryDisplayName(uri);
        if (displayName == null || !displayName.toLowerCase(Locale.ROOT).endsWith(".gif")) return false;
        int dot = displayName.lastIndexOf('.');
        String clipName = displayName.substring(0, dot).trim().toUpperCase(Locale.ROOT);
        if (!ANIMATION_CLIPS.contains(clipName)) return false;

        File directory = new File(getFilesDir(), "animations");
        if (!directory.exists() && !directory.mkdirs()) return false;
        File temporary = null;
        File staged = null;
        File target = new File(directory, clipName + ".gif");
        File backup = new File(directory, clipName + ".gif.bak");
        boolean movedOld = false;

        try {
            temporary = File.createTempFile(clipName + "_", ".tmp", directory);
            long total = 0L;
            try (InputStream input = getContentResolver().openInputStream(uri);
                 FileOutputStream output = new FileOutputStream(temporary)) {
                if (input == null) return false;
                byte[] buffer = new byte[8192];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    total += read;
                    if (total > MAX_GIF_BYTES) throw new IOException("GIF exceeds size limit");
                    output.write(buffer, 0, read);
                }
                output.flush();
            }

            if (temporary.length() < 14 || !hasSafeGifHeader(temporary)) return false;
            Movie movie;
            try (InputStream input = new FileInputStream(temporary)) {
                movie = Movie.decodeStream(input);
            }
            if (movie == null || movie.width() <= 0 || movie.height() <= 0
                    || movie.duration() <= 0) return false;

            staged = new File(directory, clipName + ".gif.new");
            try (InputStream input = new FileInputStream(temporary);
                 FileOutputStream output = new FileOutputStream(staged)) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
                output.flush();
            }

            if (backup.exists() && !backup.delete()) return false;
            if (target.exists()) {
                movedOld = target.renameTo(backup);
                if (!movedOld) return false;
            }
            if (!staged.renameTo(target)) {
                if (movedOld) backup.renameTo(target);
                return false;
            }
            if (movedOld) backup.delete();
            return true;
        } catch (OutOfMemoryError | Exception ignored) {
            if (movedOld && !target.exists() && backup.exists()) backup.renameTo(target);
            return false;
        } finally {
            if (temporary != null && temporary.exists()) temporary.delete();
            if (staged != null && staged.exists()) staged.delete();
        }
    }

    private boolean hasSafeGifHeader(File file) {
        byte[] header = new byte[10];
        try (InputStream input = new FileInputStream(file)) {
            int offset = 0;
            while (offset < header.length) {
                int read = input.read(header, offset, header.length - offset);
                if (read < 0) return false;
                offset += read;
            }
            boolean signature = header[0] == 'G' && header[1] == 'I' && header[2] == 'F'
                    && ((header[3] == '8' && header[4] == '7' && header[5] == 'a')
                    || (header[3] == '8' && header[4] == '9' && header[5] == 'a'));
            if (!signature) return false;
            int width = (header[6] & 0xFF) | ((header[7] & 0xFF) << 8);
            int height = (header[8] & 0xFF) | ((header[9] & 0xFF) << 8);
            return width > 0 && height > 0 && width <= MAX_GIF_SIDE && height <= MAX_GIF_SIDE
                    && (long) width * height <= MAX_GIF_PIXELS;
        } catch (Exception ignored) {
            return false;
        }
    }

    private boolean saveImportedUri(Uri uri) {
        if (uri == null) return false;
        String value = uri.toString();
        try {
            JSONArray array = new JSONArray(getSharedPreferences(PREFS, MODE_PRIVATE)
                    .getString(IMPORTS, "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject old = array.optJSONObject(i);
                if (old != null && value.equals(old.optString("uri"))) return false;
            }

            try {
                getContentResolver().takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (SecurityException ignored) {
                // Some document providers grant only a temporary read permission.
            }

            JSONObject item = new JSONObject();
            item.put("uri", value);
            item.put("title", stripExtension(queryDisplayName(uri)));
            item.put("author", "Автор не указан");
            item.put("source", "Добавлено с устройства");
            item.put("category", "Пользовательские материалы");
            item.put("permission", "");
            item.put("note", "");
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
        } catch (Exception ignored) { }
        return "Изображение Famm";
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
        EditText author = field("Автор / художник", item.author);
        EditText source = field("Источник / ссылка", item.source);
        EditText category = field("Категория", item.category);
        EditText permission = field("Разрешение / примечание", item.permissionNote);
        form.addView(title);
        form.addView(author);
        form.addView(source);
        form.addView(category);
        form.addView(permission);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(form);
        new AlertDialog.Builder(this)
                .setTitle("Сведения об изображении")
                .setView(scroll)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (dialog, which) -> {
                    updateImportedMetadata(item.uri, title.getText().toString(),
                            author.getText().toString(), source.getText().toString(),
                            category.getText().toString(), permission.getText().toString());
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
                                        String source, String category, String permission) {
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
                o.put("permission", permission == null ? "" : permission.trim());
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

    private void confirmRemove(GalleryItem item) {
        new AlertDialog.Builder(this)
                .setTitle("Убрать изображение?")
                .setMessage("Карточка будет удалена из галереи. Оригинальный файл на устройстве останется.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Убрать", (dialog, which) -> {
                    removeImportedUri(item.uri);
                    loadCatalogue();
                    buildScreen();
                })
                .show();
    }

    private void removeImportedUri(String uri) {
        try {
            JSONArray old = new JSONArray(getSharedPreferences(PREFS, MODE_PRIVATE)
                    .getString(IMPORTS, "[]"));
            JSONArray next = new JSONArray();
            for (int i = 0; i < old.length(); i++) {
                JSONObject o = old.optJSONObject(i);
                if (o == null) continue;
                if (uri.equals(o.optString("uri"))) {
                    try {
                        getContentResolver().releasePersistableUriPermission(
                                Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    } catch (Exception ignored) { }
                } else {
                    next.put(o);
                }
            }
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putString(IMPORTS, next.toString()).apply();
        } catch (Exception ignored) {
            Toast.makeText(this, "Не удалось убрать изображение.", Toast.LENGTH_SHORT).show();
        }
    }

    private InputStream openImageStream(GalleryItem item) throws Exception {
        if (item.imported) return getContentResolver().openInputStream(Uri.parse(item.uri));
        return getAssets().open("gallery/" + item.file);
    }

    /** Decode in two passes and cap the longest side to avoid loading full-size originals into each card. */
    private Bitmap loadBitmap(GalleryItem item, int maxSide) {
        try (InputStream boundsStream = openImageStream(item)) {
            if (boundsStream == null) return null;
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(boundsStream, null, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

            int sample = 1;
            while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) {
                sample *= 2;
            }
            try (InputStream imageStream = openImageStream(item)) {
                if (imageStream == null) return null;
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inSampleSize = sample;
                options.inPreferredConfig = Bitmap.Config.RGB_565;
                return BitmapFactory.decodeStream(imageStream, null, options);
            }
        } catch (Exception ignored) {
            return null;
        }
    }

    private void showViewer(GalleryItem item) {
        Bitmap bitmap = loadBitmap(item, 2048);
        if (bitmap == null) {
            Toast.makeText(this, "Не удалось открыть файл. Возможно, он был перемещён.", Toast.LENGTH_LONG).show();
            return;
        }

        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout contentView = new LinearLayout(this);
        contentView.setOrientation(LinearLayout.VERTICAL);
        contentView.setPadding(d(14), d(14), d(14), d(14));
        contentView.setBackground(shape(bg, 0xFF8E5C8D, 18));

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text(item.title, 18, pale, true);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView close = text("✕", 18, pink, true);
        close.setPadding(d(12), d(6), d(6), d(6));
        close.setOnClickListener(v -> dialog.dismiss());
        top.addView(close);
        contentView.addView(top);

        ImageView full = new ImageView(this);
        full.setImageBitmap(bitmap);
        full.setAdjustViewBounds(true);
        full.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams imageLp = new LinearLayout.LayoutParams(-1, 0, 1);
        imageLp.setMargins(0, d(10), 0, d(10));
        contentView.addView(full, imageLp);

        contentView.addView(text(item.author, 12, pale, true));
        TextView category = text(item.category, 10, pink, true);
        category.setPadding(0, d(3), 0, 0);
        contentView.addView(category);
        TextView source = text(item.source, 10, muted, false);
        source.setPadding(0, d(4), 0, 0);
        contentView.addView(source);

        if (item.permissionNote != null && !item.permissionNote.isEmpty()) {
            TextView permission = text("Разрешение: " + item.permissionNote, 10, muted, false);
            permission.setPadding(0, d(4), 0, 0);
            contentView.addView(permission);
        }
        if (item.note != null && !item.note.isEmpty()) {
            TextView note = text(item.note, 10, muted, false);
            note.setPadding(0, d(4), 0, 0);
            contentView.addView(note);
        }
        if (isWebUrl(item.source)) {
            TextView open = text("ОТКРЫТЬ ИСТОЧНИК ↗", 10, pink, true);
            open.setPadding(0, d(8), 0, 0);
            open.setOnClickListener(v -> openSource(item.source));
            contentView.addView(open);
        }

        dialog.setContentView(contentView);
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT);
        }
    }

    private void showDetails(GalleryItem item) {
        StringBuilder details = new StringBuilder();
        details.append("Автор: ").append(item.author);
        details.append("\nИсточник: ").append(item.source);
        if (item.permissionNote != null && !item.permissionNote.isEmpty()) {
            details.append("\nРазрешение: ").append(item.permissionNote);
        }
        new AlertDialog.Builder(this).setTitle(item.title)
                .setMessage(details.toString()).setPositiveButton("Закрыть", null).show();
    }

    private boolean isWebUrl(String value) {
        if (value == null) return false;
        String lower = value.trim().toLowerCase(java.util.Locale.ROOT);
        return lower.startsWith("https://") || lower.startsWith("http://");
    }

    private void openSource(String value) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(value.trim()));
            startActivity(intent);
        } catch (Exception ignored) {
            Toast.makeText(this, "Не удалось открыть источник.", Toast.LENGTH_SHORT).show();
        }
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
