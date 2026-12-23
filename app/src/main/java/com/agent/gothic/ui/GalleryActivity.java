package com.agent.gothic.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.content.res.AssetManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Native portrait gallery. It reads a small JSON catalogue from assets/gallery/index.json.
 * Artwork is kept local only when it is supplied/cleared for this project; source credits
 * are always shown and the viewer never offers export or external asset extraction.
 */
public final class GalleryActivity extends Activity {
    private final int bg = Color.rgb(10, 5, 18);
    private final int panel = Color.rgb(29, 16, 43);
    private final int pink = Color.rgb(255, 139, 198);
    private final int pale = Color.rgb(248, 226, 244);
    private final int muted = Color.rgb(185, 157, 190);
    private int density;
    private LinearLayout cards;
    private final List<GalleryItem> items = new ArrayList<>();

    private static final class GalleryItem {
        String file, title, author, source, category, note;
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
            items.clear();
        }
    }

    private boolean isSafeAssetName(String name) {
        return !name.contains("..") && !name.startsWith("/") && name.matches("[A-Za-z0-9_./-]+");
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(d(18), d(14), d(18), d(12));
        root.setBackgroundColor(bg);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = text("‹  НАЗАД", 13, pink, true);
        back.setPadding(d(12), d(9), d(16), d(9));
        back.setBackground(shape(panel, pink, 12));
        back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(-2, -2));

        TextView count = text(items.size() + " МАТЕРИАЛ(А)", 10, muted, true);
        count.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        top.addView(count, new LinearLayout.LayoutParams(0, -1, 1));
        root.addView(top, new LinearLayout.LayoutParams(-1, d(42)));

        TextView heading = text("ГАЛЕРЕЯ FAMM", 29, pink, true);
        heading.setTypeface(Typeface.create("serif", Typeface.BOLD));
        heading.setPadding(0, d(13), 0, 0);
        root.addView(heading);

        TextView sub = text("ПОРТРЕТЫ И МАТЕРИАЛЫ ПЕРСОНАЖА", 10, muted, true);
        sub.setPadding(0, d(4), 0, d(14));
        root.addView(sub);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        cards = new LinearLayout(this);
        cards.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(cards, new ScrollView.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        if (items.isEmpty()) {
            TextView empty = text("Пока нет локальных изображений. Добавь разрешённые портреты в assets/gallery и пропиши их в index.json.", 14, pale, false);
            empty.setPadding(d(18), d(24), d(18), d(24));
            empty.setBackground(shape(panel, 0xFF65466C, 16));
            cards.addView(empty);
        } else {
            int columns = 2;
            GridLayout grid = new GridLayout(this);
            grid.setColumnCount(columns);
            grid.setUseDefaultMargins(false);
            int screenW = getResources().getDisplayMetrics().widthPixels;
            int cardW = Math.max(d(150), (screenW - d(62)) / columns);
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
        Bitmap bitmap = loadBitmap(item.file);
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
        return card;
    }

    private Bitmap loadBitmap(String file) {
        try (InputStream in = getAssets().open("gallery/" + file)) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inScaled = false;
            return BitmapFactory.decodeStream(in, null, options);
        } catch (Exception ignored) {
            return null;
        }
    }

    private void showViewer(GalleryItem item, Bitmap bitmap) {
        if (bitmap == null) return;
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

        TextView author = text(item.author, 12, pale, true);
        content.addView(author);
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
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
        dialog.show();
        if (w != null) w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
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
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(d(radius));
        d.setStroke(d(1), stroke);
        return d;
    }
}
