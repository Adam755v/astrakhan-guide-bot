package com.agent.gothic.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Path;
import java.io.InputStream;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import com.agent.gothic.engine.GameInput;
import com.agent.gothic.engine.GameWorld;

public final class GameHudView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap fammDialoguePortrait;
    private final GameWorld world;
    private final GameInput input;
    private float density;
    private int width, height;
    private int joystickPointerId = -1;
    private int lookPointerId = -1;
    private int sprintPointerId = -1;
    private float lookLastX, lookLastY;
    private final RectF startRect = new RectF();
    private final RectF resetRect = new RectF();
    private final RectF galleryRect = new RectF();
    private final RectF tutorialRect = new RectF();
    private final RectF interactRect = new RectF();
    private final RectF sprintRect = new RectF();
    private final RectF continueRect = new RectF();
    private final RectF pauseRect = new RectF();
    private final RectF journalRect = new RectF();
    private final RectF journalCloseRect = new RectF();
    private final RectF returnMenuRect = new RectF();
    private final RectF settingsRect = new RectF();
    private final SharedPreferences gameSettings;
    private float cameraSensitivity = 1f;
    private final RectF[] runeRects = {new RectF(),new RectF(),new RectF()};

    public GameHudView(Context context, GameWorld world, GameInput input) {
        super(context);
        this.world = world;
        this.input = input;
        gameSettings = context.getSharedPreferences("famm_game_settings", Context.MODE_PRIVATE);
        cameraSensitivity = gameSettings.getFloat("camera_sensitivity", 1f);
        density = getResources().getDisplayMetrics().density;
        setLayerType(View.LAYER_TYPE_HARDWARE, null);
        setFocusable(true);
        loadFammDialoguePortrait(context);
    }

    private void loadFammDialoguePortrait(Context context) {
        try (InputStream stream = context.getAssets().open("famm_dialogue.webp")) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inScaled = false;
            fammDialoguePortrait = BitmapFactory.decodeStream(stream, null, options);
        } catch (Exception ignored) {
            fammDialoguePortrait = null;
        }
    }

    private void drawFammPortrait(Canvas canvas, float top, float bottom, boolean showName) {
        if (fammDialoguePortrait == null) return;
        float portraitHeight = Math.min(bottom - top, height * .70f);
        float aspect = (float) fammDialoguePortrait.getWidth()
                / Math.max(1, fammDialoguePortrait.getHeight());
        float portraitWidth = portraitHeight * aspect;
        float right = width - d(22);
        RectF frame = new RectF(right - portraitWidth, bottom - portraitHeight,
                right, bottom);

        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF160B20);
        canvas.drawRoundRect(frame, d(14), d(14), p);
        Path clip = new Path();
        clip.addRoundRect(frame, d(14), d(14), Path.Direction.CW);
        int save = canvas.save();
        canvas.clipPath(clip);
        p.setAlpha(255);
        canvas.drawBitmap(fammDialoguePortrait, null, frame, p);
        canvas.restoreToCount(save);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(d(2));
        p.setColor(0xFFFF9BD1);
        canvas.drawRoundRect(frame, d(14), d(14), p);
        p.setStyle(Paint.Style.FILL);

        if (showName) {
            RectF name = new RectF(frame.left + d(8), frame.top + d(8),
                    frame.left + d(78), frame.top + d(32));
            panel(canvas, name, 0xD9160E21, 0xCCF58FC8);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            p.setTextSize(d(9));
            p.setColor(0xFFFFD8EF);
            canvas.drawText("ФАММ", name.centerX(), name.centerY() + d(3), p);
        }
    }

    private float d(float value) { return value * density; }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        width = getWidth();
        height = getHeight();
        if (world.isMenu()) {
            drawMenu(canvas);
        } else {
            drawHud(canvas);
            if (world.isJournalOpen()) drawJournal(canvas);
            else if (world.hasDialogue()) drawDialogue(canvas);
            else if (world.isPuzzleOpen()) drawPuzzle(canvas);
            else if (world.isPaused()) drawPause(canvas);
        }
        postInvalidateOnAnimation();
    }

    private void drawMenu(Canvas c) {
        p.setColor(0xB9090412);
        c.drawRect(0, 0, width, height, p);
        drawFammPortrait(c, height * .12f, height * .90f, false);

        float centerX = width * .38f;
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(android.graphics.Typeface.create("serif", android.graphics.Typeface.BOLD));
        p.setTextSize(Math.min(d(36), height * .085f));
        p.setColor(0xFFFF76BD);
        c.drawText("PANDÆMONIUM", centerX, height * .25f, p);
        p.setTextSize(Math.min(d(22), height * .052f));
        p.setColor(0xFFF4D9EA);
        c.drawText("THE MIRROR OF LOST MEMORIES", centerX, height * .25f + d(32), p);
        p.setTextSize(d(11));
        p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        p.setColor(0xFFD7A2CF);
        c.drawText("STORY EXPLORATION · NATIVE 3D", centerX, height * .25f + d(65), p);

        boolean hasSave = world.hasSavedProgress();
        float buttonWidth = Math.min(width * .54f, d(284));
        float buttonHeight = height * (hasSave ? .084f : .095f);
        float gap = height * (hasSave ? .018f : .024f);
        int count = hasSave ? 4 : 3;
        float bottom = height * .95f;
        float top = bottom - count * buttonHeight - (count - 1) * gap;
        float left = centerX - buttonWidth * .5f;
        float right = centerX + buttonWidth * .5f;

        startRect.set(left, top, right, top + buttonHeight);
        panel(c, startRect, 0xF04C1E48, 0xFFFFA9D6);
        p.setColor(Color.WHITE);
        p.setTextSize(Math.min(d(15), buttonHeight * .38f));
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(hasSave ? "ПРОДОЛЖИТЬ ИСТОРИЮ" : "НАЧАТЬ ИСТОРИЮ",
                startRect.centerX(), startRect.centerY() + d(5), p);

        float nextTop = top + buttonHeight + gap;
        resetRect.setEmpty();
        if (hasSave) {
            resetRect.set(left, nextTop, right, nextTop + buttonHeight);
            panel(c, resetRect, 0xD92A1B3A, 0xFFB97CC8);
            p.setColor(0xFFFFE7F5);
            p.setTextSize(Math.min(d(13), buttonHeight * .34f));
            c.drawText("НАЧАТЬ ЗАНОВО", resetRect.centerX(), resetRect.centerY() + d(4), p);
            nextTop += buttonHeight + gap;
        }

        galleryRect.set(left, nextTop, right, nextTop + buttonHeight);
        panel(c, galleryRect, 0xD91B1230, 0xFFB97CC8);
        p.setColor(0xFFFFE7F5);
        p.setTextSize(Math.min(d(13), buttonHeight * .34f));
        c.drawText("ГАЛЕРЕЯ FAMM", galleryRect.centerX(), galleryRect.centerY() + d(4), p);

        nextTop += buttonHeight + gap;
        tutorialRect.set(left, nextTop, right, nextTop + buttonHeight);
        panel(c, tutorialRect, 0xD91B1230, 0xFF8F70AC);
        p.setColor(0xFFE9DDF3);
        p.setTextSize(Math.min(d(12), buttonHeight * .32f));
        c.drawText("КАК ИГРАТЬ", tutorialRect.centerX(), tutorialRect.centerY() + d(4), p);

        p.setColor(0xFFC9B5D0);
        p.setTextSize(d(9));
        c.drawText("NATIVE ANDROID · OPENGL ES 2.0", centerX, height * .985f, p);
    }

    private void drawHud(Canvas c) {
        RectF top = new RectF(d(14),d(12),width-d(14),d(58));
        panel(c,top,0xB9160E21,0x99D777B7);
        p.setTextAlign(Paint.Align.LEFT);p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        p.setTextSize(d(10));p.setColor(0xFFFF9BD1);
        c.drawText("PANDÆMONIUM  ·  FAMM SOULE",d(26),d(28),p);
        p.setTextSize(d(12));p.setColor(Color.WHITE);
        c.drawText(ellipsize(world.getObjective(), width - d(170)),d(26),d(47),p);
        journalRect.set(width-d(100),d(16),width-d(62),d(52));
        panel(c,journalRect,0xFF302044,0xFFB97CC8);
        p.setTextAlign(Paint.Align.CENTER);p.setTextSize(d(17));p.setColor(0xFFFFE7F5);
        c.drawText("☷",journalRect.centerX(),journalRect.centerY()+d(6),p);
        pauseRect.set(width-d(56),d(16),width-d(18),d(52));
        panel(c,pauseRect,0xFF482344,0xFFFFA9D6);
        p.setTextAlign(Paint.Align.CENTER);p.setTextSize(d(16));p.setColor(0xFFFFE7F5);
        c.drawText("Ⅱ",pauseRect.centerX(),pauseRect.centerY()+d(6),p);

        drawJoystick(c);
        drawLookPad(c);
        sprintRect.set(width-d(194),height-d(84),width-d(108),height-d(20));
        panel(c,sprintRect,0xB92D1939,0xFFBD81BE);
        p.setTextAlign(Paint.Align.CENTER);p.setTextSize(d(10));p.setColor(0xFFFFE7F5);
        c.drawText("БЕГ",sprintRect.centerX(),sprintRect.centerY()+d(4),p);
        interactRect.set(width-d(94),height-d(112),width-d(18),height-d(36));
        panel(c,interactRect,0xEA8B286B,0xFFFFB8DF);
        p.setTextSize(d(13));p.setColor(Color.WHITE);
        c.drawText("E",interactRect.centerX(),interactRect.centerY()-d(2),p);
        p.setTextSize(d(8));c.drawText("ДЕЙСТВИЕ",interactRect.centerX(),interactRect.centerY()+d(15),p);

        String prompt = world.getPrompt();
        if (!prompt.isEmpty() && !world.hasDialogue() && !world.isPuzzleOpen()) {
            RectF pr = new RectF(width*.28f,height-d(54),width*.72f,height-d(20));
            panel(c,pr,0xD91A0E24,0xFFE783C1);
            p.setColor(0xFFFFD8EF);p.setTextSize(d(10));p.setTextAlign(Paint.Align.CENTER);
            c.drawText(prompt,pr.centerX(),pr.centerY()+d(4),p);
        }
        drawMiniMap(c);
        if (!world.hasDialogue() && !world.isPuzzleOpen()
                && !world.isPaused() && !world.isJournalOpen()) {
            drawStatusBanner(c);
        }
    }

    private void drawStatusBanner(Canvas c) {
        String message = world.getStatus();
        if (message == null || message.isEmpty()) return;
        float right = Math.max(d(190), Math.min(width - d(140), width * .72f));
        RectF banner = new RectF(d(14), d(66), right, d(94));
        panel(c, banner, 0xD91B1028, 0xFFB88BCB);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTypeface(android.graphics.Typeface.DEFAULT);
        p.setTextSize(d(9));
        p.setColor(0xFFFFE6F5);
        c.drawText(ellipsize(message, banner.width() - d(18)),
                banner.left + d(9), banner.centerY() + d(3), p);
    }

    private String ellipsize(String value, float maxWidth) {
        if (value == null || maxWidth <= 0f) return "";
        if (p.measureText(value) <= maxWidth) return value;
        String suffix = "…";
        int end = value.length();
        while (end > 0 && p.measureText(value.substring(0, end) + suffix) > maxWidth) end--;
        return end > 0 ? value.substring(0, end) + suffix : suffix;
    }

    private void drawMiniMap(Canvas c) {
        RectF mini = new RectF(width-d(120),d(70),width-d(14),d(142));
        panel(c,mini,0xB9150D20,0x777B4C86);
        RectF map = new RectF(mini.left+d(10),mini.top+d(9),mini.right-d(10),mini.bottom-d(17));

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(d(1));
        p.setColor(0xFF9E7BA4);
        c.drawRect(map,p);
        p.setStyle(Paint.Style.FILL);

        float[][] seals = {{2.5f,8.4f},{11.2f,9.6f},{10.8f,3.0f}};
        for (int i=0;i<seals.length;i++) {
            if (world.isSigilCollected(i)) continue;
            float sx = map.left + (seals[i][0] / 18f) * map.width();
            float sy = map.bottom - (seals[i][1] / 14f) * map.height();
            p.setColor(0xFFFF8EC9);
            c.drawCircle(sx,sy,d(2.5f),p);
        }

        if (world.isMirrorOpened() || world.getSigilCount() == 3) {
            drawMapMarker(c, map, 12.4f, 2.1f, 0xFFB7A0FF);
        }

        if (world.isSecretOpen()) {
            if (!world.isPaintingFound()) {
                drawMapMarker(c, map, 16.2f, 4.3f, 0xFFFFB46B);
            }
            if (!world.isMemoryFound()) {
                drawMapMarker(c, map, 17.1f, 7.0f, 0xFF78C9FF);
            }
            if (!world.isSpiritFreed()) {
                drawMapMarker(c, map, 15.7f, 9.0f, 0xFF8EE6C4);
            }
            boolean memoriesFound = world.isPaintingFound()
                    && world.isMemoryFound() && world.isSpiritFreed();
            if (memoriesFound && !world.isRuneSolved()) {
                drawMapMarker(c, map, 17.0f, 4.3f, 0xFFFFD66E);
                if (!world.isBookInspected()) {
                    drawMapMarker(c, map, 2.4f, 10.2f, 0xFFFFD66E);
                }
            }
        }

        float px = map.left + (Math.max(0f,Math.min(18f,world.getPlayerX())) / 18f) * map.width();
        float py = map.bottom - (Math.max(0f,Math.min(14f,world.getPlayerZ())) / 14f) * map.height();
        float yaw = world.getYaw();
        float tipX = px + (float)Math.cos(yaw) * d(5);
        float tipY = py - (float)Math.sin(yaw) * d(5);
        float backX = px - (float)Math.cos(yaw) * d(3);
        float backY = py + (float)Math.sin(yaw) * d(3);
        float wingX = (float)Math.sin(yaw) * d(3.2f);
        float wingY = (float)Math.cos(yaw) * d(3.2f);
        Path arrow = new Path();
        arrow.moveTo(tipX,tipY);
        arrow.lineTo(backX-wingX,backY-wingY);
        arrow.lineTo(backX+wingX,backY+wingY);
        arrow.close();
        p.setColor(Color.WHITE);
        c.drawPath(arrow,p);

        p.setTextSize(d(8));
        p.setTextAlign(Paint.Align.LEFT);
        p.setColor(0xFFD7C1DF);
        c.drawText("ПЕЧАТИ "+world.getSigilCount()+"/3",mini.left+d(8),mini.bottom-d(4),p);
    }

    private void drawMapMarker(Canvas c, RectF map, float worldX, float worldZ, int color) {
        float x = map.left + (worldX / 18f) * map.width();
        float y = map.bottom - (worldZ / 14f) * map.height();
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawCircle(x, y, d(2.6f), p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(d(.8f));
        p.setColor(0xEFFFFFFF);
        c.drawCircle(x, y, d(3.4f), p);
        p.setStyle(Paint.Style.FILL);
    }

    private void drawJoystick(Canvas c) {
        float cx=d(84), cy=height-d(80), r=d(58);
        p.setStyle(Paint.Style.FILL);p.setColor(0x55281839);c.drawCircle(cx,cy,r,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d(2));p.setColor(0xA9E891CC);c.drawCircle(cx,cy,r,p);
        p.setColor(0xAAE7B5DA);c.drawCircle(cx,cy,d(22),p);
        p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(d(12));p.setColor(0xFFFFEAF7);
        c.drawText("✥",cx,cy+d(4),p);
    }

    private void drawLookPad(Canvas c) {
        float cx = width - d(306), cy = height - d(78), r = d(42);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x33281839);
        c.drawCircle(cx, cy, r, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(d(1.7f));
        p.setColor(0x668E6D9D);
        c.drawCircle(cx, cy, r, p);
        p.setColor(0x557A527F);
        c.drawCircle(cx, cy, d(25), p);
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(d(8));
        p.setColor(0xFFD8BBD9);
        c.drawText("ОБЗОР", cx, cy + d(3), p);
    }

    private void releaseGamePointers() {
        joystickPointerId = -1;
        lookPointerId = -1;
        sprintPointerId = -1;
        input.clearMovement();
    }

    private void drawDialogue(Canvas c) {
        RectF box = new RectF(d(16),height-d(145),width*.63f,height-d(18));
        panel(c,box,0xEC1C102A,0xFFE68AC0);
        RectF inner = new RectF(box.left+d(5),box.top+d(5),box.right-d(5),box.bottom-d(5));
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d(1));p.setColor(0x99894D83);c.drawRoundRect(inner,d(10),d(10),p);p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.LEFT);p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        p.setTextSize(d(10));p.setColor(0xFFFF9ED1);c.drawText("ФАММ СУЛЬ",box.left+d(14),box.top+d(24),p);
        p.setTypeface(android.graphics.Typeface.create("serif",android.graphics.Typeface.NORMAL));
        p.setTextSize(d(14));p.setColor(0xFFFFF0FA);
        drawWrapped(c,world.getDialogueLine(),box.left+d(14),box.top+d(48),box.width()-d(28),d(19));
        drawFammPortrait(c, height * .25f, height - d(18), true);
        p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);p.setTextSize(d(8));p.setTextAlign(Paint.Align.RIGHT);
        p.setColor(0xFFD2A9CC);c.drawText("НАЖМИ ДЛЯ ПРОДОЛЖЕНИЯ",box.right-d(12),box.bottom-d(10),p);
    }

    private void drawPuzzle(Canvas c) {
        p.setColor(0xE9090412);c.drawRect(0,0,width,height,p);
        RectF panel = new RectF(width*.25f,height*.2f,width*.75f,height*.8f);
        panel(c,panel,0xF31B0F2A,0xFFE68AC0);
        p.setTextAlign(Paint.Align.CENTER);p.setTextSize(d(19));p.setColor(0xFFFFA8D8);
        c.drawText("АЛТАРЬ ТРЁХ РУН",panel.centerX(),panel.top+d(45),p);
        p.setTextSize(d(11));p.setColor(0xFFE8D6EA);
        c.drawText(world.isBookInspected()
                ? "ПОДСКАЗКА СОХРАНЕНА В ЖУРНАЛЕ"
                : "НАЙДИ СТАРУЮ КНИГУ В ГЛАВНОМ ЗАЛЕ",
                panel.centerX(),panel.top+d(78),p);
        String[] glyph={"✦","⚿","☾"};
        String[] labels={"ЗВЕЗДА","КЛЮЧ","ЛУНА"};
        float cy=panel.centerY(), gap=d(74);
        for(int i=0;i<3;i++){
            float cx=panel.centerX()+(i-1)*gap;
            runeRects[i].set(cx-d(27),cy-d(27),cx+d(27),cy+d(27));
            panel(c,runeRects[i],0xFF48234F,0xFFFFB5E4);
            p.setColor(Color.WHITE);p.setTextSize(d(28));p.setTextAlign(Paint.Align.CENTER);
            c.drawText(glyph[i],cx,cy+d(8),p);
            p.setTextSize(d(7));p.setColor(0xFFE9C9E1);
            c.drawText(labels[i],cx,cy+d(42),p);
        }
        p.setTextSize(d(10));p.setColor(0xFFE9C9E1);
        c.drawText(world.getPuzzleHint(),panel.centerX(),panel.bottom-d(25),p);
    }

    private void drawPause(Canvas c) {
        p.setColor(0xD9090412);c.drawRect(0,0,width,height,p);
        p.setTextAlign(Paint.Align.CENTER);p.setTextSize(d(26));p.setColor(0xFFFF9BD1);
        c.drawText("ПАУЗА",width*.5f,height*.34f,p);
        p.setTextSize(d(10));p.setColor(0xFFD8BBD9);
        c.drawText("ПРОГРЕСС СОХРАНЁН",width*.5f,height*.41f,p);
        continueRect.set(width*.5f-d(130),height*.49f,width*.5f+d(130),height*.49f+d(48));
        panel(c,continueRect,0xFF4C214C,0xFFFFB1DA);
        p.setColor(Color.WHITE);p.setTextSize(d(13));
        c.drawText("ПРОДОЛЖИТЬ",continueRect.centerX(),continueRect.centerY()+d(4),p);
        settingsRect.set(width*.5f-d(130),height*.62f,width*.5f+d(130),height*.62f+d(42));
        panel(c,settingsRect,0xFF302044,0xFFB97CC8);
        p.setColor(0xFFFFE7F5);p.setTextSize(d(11));
        c.drawText("НАСТРОЙКИ УПРАВЛЕНИЯ",settingsRect.centerX(),settingsRect.centerY()+d(4),p);
        returnMenuRect.set(width*.5f-d(130),height*.76f,width*.5f+d(130),height*.76f+d(42));
        panel(c,returnMenuRect,0xFF2A1A38,0xFFB97CC8);
        p.setColor(0xFFFFE7F5);p.setTextSize(d(11));
        c.drawText("СОХРАНИТЬ И В МЕНЮ",returnMenuRect.centerX(),returnMenuRect.centerY()+d(4),p);
    }

    private void confirmResetStory() {
        new AlertDialog.Builder(getContext())
                .setTitle("Начать новую историю?")
                .setMessage("Текущий игровой прогресс будет удалён. Галерея, импортированные изображения и настройки управления сохранятся.")
                .setNegativeButton("ОСТАВИТЬ СОХРАНЕНИЕ", null)
                .setPositiveButton("НАЧАТЬ ЗАНОВО", (dialog, which) -> {
                    world.resetStory();
                    invalidate();
                })
                .show();
    }

    private void showTutorialDialog() {
        new AlertDialog.Builder(getContext())
                .setTitle("Как играть")
                .setMessage(
                        "• Левый круг — движение.\n" +
                        "• Проводи пальцем по правой части экрана, чтобы осмотреться.\n" +
                        "• Кнопка «БЕГ» ускоряет движение.\n" +
                        "• Кнопка «E» разговаривает с Фамм и исследует предметы.\n" +
                        "• Значок книги сверху открывает журнал и карту.\n" +
                        "• Старая книга в главном зале содержит подсказку к рунам; запись появится в журнале.\n\n" +
                        "Собери три печати, активируй зеркало, найди три воспоминания " +
                        "в тайной комнате и вернись к алтарю."
                )
                .setPositiveButton("Понятно", null)
                .show();
    }

    private void showSettingsDialog() {
        String[] levels = {"Низкая", "Обычная", "Высокая"};
        int selected = cameraSensitivity < .85f ? 0 : (cameraSensitivity > 1.15f ? 2 : 1);
        new AlertDialog.Builder(getContext())
                .setTitle("Чувствительность обзора")
                .setSingleChoiceItems(levels, selected, (dialog, which) -> {
                    cameraSensitivity = new float[]{.75f, 1f, 1.35f}[which];
                    gameSettings.edit().putFloat("camera_sensitivity", cameraSensitivity).apply();
                    dialog.dismiss();
                })
                .setNegativeButton("Закрыть", null)
                .show();
    }

    private void drawJournal(Canvas c) {
        p.setColor(0xE9090412);
        c.drawRect(0,0,width,height,p);
        RectF card = new RectF(width*.18f,height*.10f,width*.82f,height*.90f);
        panel(c,card,0xF31B0F2A,0xFFE68AC0);

        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(android.graphics.Typeface.create("serif",android.graphics.Typeface.BOLD));
        p.setTextSize(d(23));p.setColor(0xFFFFA8D8);
        c.drawText("ЖУРНАЛ ПАНДÆМОНИУМА",card.centerX(),card.top+d(38),p);

        p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(d(11));p.setColor(0xFFFF9BD1);
        c.drawText("ТЕКУЩАЯ ЦЕЛЬ",card.left+d(24),card.top+d(76),p);
        p.setTypeface(android.graphics.Typeface.DEFAULT);
        p.setTextSize(d(13));p.setColor(0xFFFFF0FA);
        drawWrapped(c,world.getObjective(),card.left+d(24),card.top+d(100),card.width()-d(48),d(18));

        p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        p.setTextSize(d(11));p.setColor(0xFFFF9BD1);
        c.drawText("СОБРАННЫЕ ПЕЧАТИ",card.left+d(24),card.top+d(145),p);
        String[] sealNames = {"Искра","Сумрак","Отражение"};
        for (int i=0;i<3;i++) {
            boolean found = world.isSigilCollected(i);
            p.setTextSize(d(12));p.setColor(found ? 0xFFFFD8EF : 0xFF8F7B98);
            c.drawText((found ? "✓  " : "○  ") + sealNames[i],
                    card.left+d(30),card.top+d(172+i*22),p);
        }

        p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        p.setTextSize(d(11));p.setColor(0xFFFF9BD1);
        c.drawText("ВОСПОМИНАНИЯ ТАЙНОЙ КОМНАТЫ",
                card.left+d(250),card.top+d(145),p);
        String[] memories = {"Старый портрет","Осколок памяти","Освобождённый светляк"};
        boolean[] found = {world.isPaintingFound(),world.isMemoryFound(),world.isSpiritFreed()};
        for (int i=0;i<memories.length;i++) {
            p.setTextSize(d(11));p.setColor(found[i] ? 0xFFFFD8EF : 0xFF8F7B98);
            c.drawText((found[i] ? "✓  " : "○  ") + memories[i],
                    card.left+d(256),card.top+d(172+i*22),p);
        }

        if (world.isBookInspected()) {
            p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            p.setTextSize(d(9));p.setColor(0xFFFFB8DF);
            c.drawText("ЗАПИСЬ ИЗ СТАРОЙ КНИГИ",card.left+d(24),card.bottom-d(91),p);
            p.setTypeface(android.graphics.Typeface.DEFAULT);
            p.setTextSize(d(10));p.setColor(0xFFFFE6F5);
            c.drawText("Луна  →  Звезда  →  Ключ",card.left+d(24),card.bottom-d(75),p);
        }

        p.setTypeface(android.graphics.Typeface.DEFAULT);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(d(10));p.setColor(0xFFD8BBD9);
        String state = world.isRuneSolved() ? "Финальная загадка решена."
                : world.isSecretOpen() ? "Зеркало открыто. Исследуй скрытую комнату."
                : "Собери три печати, чтобы открыть зеркало.";
        c.drawText(state,card.left+d(24),card.bottom-d(55),p);

        journalCloseRect.set(card.centerX()-d(90),card.bottom-d(42),
                card.centerX()+d(90),card.bottom-d(8));
        panel(c,journalCloseRect,0xFF482344,0xFFFFB1DA);
        p.setTextAlign(Paint.Align.CENTER);p.setTextSize(d(11));p.setColor(Color.WHITE);
        c.drawText("ЗАКРЫТЬ",journalCloseRect.centerX(),journalCloseRect.centerY()+d(4),p);
    }

    private void drawWrapped(Canvas c,String text,float x,float y,float maxWidth,float lineHeight) {
        if(text==null)return;
        StringBuilder line=new StringBuilder();String[] words=text.split(" ");int rows=0;
        for(String word:words){
            String candidate=line.length()==0?word:line+" "+word;
            if(p.measureText(candidate)>maxWidth&&line.length()>0){
                c.drawText(line.toString(),x,y+rows*lineHeight,p);line.setLength(0);line.append(word);rows++;
                if(rows>=3)break;
            }else{if(line.length()>0)line.append(' ');line.append(word);}
        }
        if(rows<3&&line.length()>0)c.drawText(line.toString(),x,y+rows*lineHeight,p);
    }

    private void panel(Canvas c,RectF rect,int fill,int stroke) {
        p.setStyle(Paint.Style.FILL);p.setColor(fill);c.drawRoundRect(rect,d(12),d(12),p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d(1.3f));p.setColor(stroke);c.drawRoundRect(rect,d(12),d(12),p);
        p.setStyle(Paint.Style.FILL);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        final int action = event.getActionMasked();
        final int actionIndex = event.getActionIndex();

        if (world.isMenu()) {
            releaseGamePointers();
            if (action == MotionEvent.ACTION_UP) {
                if (startRect.contains(event.getX(), event.getY())) {
                    world.startGame();
                } else if (resetRect.contains(event.getX(), event.getY())) {
                    confirmResetStory();
                } else if (galleryRect.contains(event.getX(), event.getY())) {
                    getContext().startActivity(new Intent(getContext(), com.agent.gothic.ui.GalleryActivity.class));
                } else if (tutorialRect.contains(event.getX(), event.getY())) {
                    showTutorialDialog();
                }
            }
            invalidate();
            return true;
        }
        if (world.isJournalOpen()) {
            releaseGamePointers();
            if (action == MotionEvent.ACTION_UP
                    && journalCloseRect.contains(event.getX(), event.getY())) {
                world.closeJournal();
            }
            invalidate();
            return true;
        }
        if (world.isPaused()) {
            releaseGamePointers();
            if (action == MotionEvent.ACTION_UP) {
                if (continueRect.contains(event.getX(), event.getY())) world.resumeGame();
                else if (settingsRect.contains(event.getX(), event.getY())) showSettingsDialog();
                else if (returnMenuRect.contains(event.getX(), event.getY())) world.returnToMenu();
            }
            invalidate();
            return true;
        }
        if (world.isPuzzleOpen()) {
            releaseGamePointers();
            if (action == MotionEvent.ACTION_UP) {
                float x = event.getX(), y = event.getY();
                for (int i = 0; i < 3; i++) if (runeRects[i].contains(x, y)) world.chooseRune(i);
            }
            invalidate();
            return true;
        }
        if (world.hasDialogue()) {
            releaseGamePointers();
            if (action == MotionEvent.ACTION_UP) world.advanceDialogue();
            invalidate();
            return true;
        }

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            final int pointerId = event.getPointerId(actionIndex);
            final float x = event.getX(actionIndex);
            final float y = event.getY(actionIndex);

            if (action == MotionEvent.ACTION_DOWN && journalRect.contains(x, y)) {
                world.openJournal();
                releaseGamePointers();
                invalidate();
                return true;
            }
            if (action == MotionEvent.ACTION_DOWN && pauseRect.contains(x, y)) {
                world.openPauseMenu();
                releaseGamePointers();
                invalidate();
                return true;
            }
            if (interactRect.contains(x, y)) {
                world.interact();
                if (world.hasDialogue() || world.isPuzzleOpen() || world.isPaused()) releaseGamePointers();
                invalidate();
                return true;
            }
            if (sprintRect.contains(x, y)) {
                sprintPointerId = pointerId;
                input.sprint = true;
                return true;
            }
            if (joystickPointerId == -1 && x < d(190) && y > height - d(180)) {
                joystickPointerId = pointerId;
                updateJoystick(x, y);
                return true;
            }
            // Any independent finger on the right half controls the camera,
            // while the left thumb can keep steering the virtual stick.
            if (lookPointerId == -1 && x >= width * .30f) {
                lookPointerId = pointerId;
                lookLastX = x;
                lookLastY = y;
                return true;
            }
        }

        if (action == MotionEvent.ACTION_MOVE) {
            if (joystickPointerId != -1) {
                int index = event.findPointerIndex(joystickPointerId);
                if (index >= 0) updateJoystick(event.getX(index), event.getY(index));
            }
            if (lookPointerId != -1) {
                int index = event.findPointerIndex(lookPointerId);
                if (index >= 0) {
                    float x = event.getX(index);
                    float y = event.getY(index);
                    input.addTurn((x - lookLastX) * .0065f * cameraSensitivity);
                    input.addPitch(-(y - lookLastY) * .0052f * cameraSensitivity);
                    lookLastX = x;
                    lookLastY = y;
                }
            }
            invalidate();
            return true;
        }

        if (action == MotionEvent.ACTION_POINTER_UP || action == MotionEvent.ACTION_UP) {
            int pointerId = event.getPointerId(actionIndex);
            if (pointerId == joystickPointerId) {
                joystickPointerId = -1;
                input.forward = 0f;
                input.strafe = 0f;
            }
            if (pointerId == lookPointerId) lookPointerId = -1;
            if (pointerId == sprintPointerId) {
                sprintPointerId = -1;
                input.sprint = false;
            }
            if (action == MotionEvent.ACTION_UP) {
                joystickPointerId = -1;
                lookPointerId = -1;
                sprintPointerId = -1;
                input.clearMovement();
            }
            invalidate();
            return true;
        }

        if (action == MotionEvent.ACTION_CANCEL) {
            releaseGamePointers();
            invalidate();
            return true;
        }
        return true;
    }

    private void updateJoystick(float x,float y) {
        float cx=d(84),cy=height-d(80),r=d(58);
        float dx=Math.max(-1f,Math.min(1f,(x-cx)/r));
        float dy=Math.max(-1f,Math.min(1f,(cy-y)/r));
        input.strafe=dx;input.forward=dy;
    }
}
