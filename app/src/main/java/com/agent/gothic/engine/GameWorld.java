package com.agent.gothic.engine;

import android.content.Context;
import android.content.SharedPreferences;

public final class GameWorld {
    private static final String PREFS = "pgst_native_engine";
    private final SharedPreferences prefs;
    private final CharacterAnimator animator = new CharacterAnimator();

    private float playerX = 7f;
    private float playerZ = 8.6f;
    private float yaw = -(float)Math.PI / 2f;
    private float pitch;
    private boolean menu = true;
    private boolean paused;
    private boolean journalOpen;
    private boolean dialogueOpen;
    private String[] dialogue = new String[0];
    private int dialogueIndex;
    private String status = "Пандемониум хранит больше тайн, чем кажется.";
    private float statusTimer;
    private String objective = "Найди три древние печати и открой зеркало.";
    private int sigilMask;
    private boolean mirrorOpened;
    private boolean secretOpen;
    private boolean paintingFound;
    private boolean memoryFound;
    private boolean spiritFreed;
    private boolean runeSolved;
    private boolean endingSeen;
    private boolean bookInspected;
    private boolean hasProgress;
    private float autosaveElapsed;
    private float lastSavedX = 7f;
    private float lastSavedZ = 8.6f;
    private float lastSavedYaw = -(float)Math.PI / 2f;
    private float lastSavedPitch;
    private int puzzleIndex;
    private boolean puzzleOpen;
    private String puzzleHint = "";

    public GameWorld(Context context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        load();
    }

    public synchronized void startGame() {
        boolean resuming = hasProgress;
        menu = false;
        paused = false;
        hasProgress = true;

        if (resuming) {
            refreshObjective();
            String[] lines;
            if (runeSolved) {
                lines = new String[]{
                        "«С возвращением. Пандемониум помнит, что ты для него сделал.»",
                        "«История уже завершена. Можешь осмотреть зал и поговорить со мной.»"
                };
            } else if (secretOpen) {
                lines = new String[]{
                        "«С возвращением в тайную комнату.»",
                        "«Текущая цель: " + objective + "»"
                };
            } else {
                lines = new String[]{
                        "«С возвращением. Я сохранила твой прогресс.»",
                        "«Печати найдены: " + getSigilCount() + " из 3.»",
                        "«Текущая цель: " + objective + "»"
                };
            }
            showDialogue(lines, CharacterAnimator.Clip.LISTEN);
        } else {
            showDialogue(new String[]{
                    "«Ну здравствуй, Darling. Добро пожаловать в Пандемониум.»",
                    "«Не стой у входа. Здесь даже стены умеют хранить секреты.»",
                    "«Осмотрись. Найди три печати света — они откроют путь к зеркалу.»"
            }, CharacterAnimator.Clip.GREET);
        }
        save();
    }

    public synchronized void openPauseMenu() {
        if (dialogueOpen || puzzleOpen || journalOpen || menu) return;
        paused = true;
        save();
        status = "Пауза. Прогресс сохранён.";
        statusTimer = 0f;
    }

    public synchronized void resumeGame() {
        paused = false;
    }

    public synchronized void returnToMenu() {
        save();
        menu = true;
        paused = false;
        journalOpen = false;
        puzzleOpen = false;
        dialogueOpen = false;
        dialogue = new String[0];
        animator.play(CharacterAnimator.Clip.IDLE);
    }

    public synchronized void openJournal() {
        if (menu || paused || dialogueOpen || puzzleOpen || journalOpen) return;
        journalOpen = true;
    }

    public synchronized void closeJournal() {
        journalOpen = false;
    }

    /** Reset only story progress; control preferences and gallery imports live elsewhere. */
    public synchronized void resetStory() {
        prefs.edit().clear().putBoolean("native_spawn_close_v1", true).apply();

        playerX = 7f;
        playerZ = 8.6f;
        yaw = -(float)Math.PI / 2f;
        pitch = 0f;
        menu = true;
        paused = false;
        journalOpen = false;
        dialogueOpen = false;
        dialogue = new String[0];
        dialogueIndex = 0;
        status = "Новая история готова. Пандемониум ждёт.";
        statusTimer = 0f;
        objective = "Найди три древние печати и открой зеркало.";
        sigilMask = 0;
        mirrorOpened = false;
        secretOpen = false;
        paintingFound = false;
        memoryFound = false;
        spiritFreed = false;
        runeSolved = false;
        endingSeen = false;
        bookInspected = false;
        hasProgress = false;
        puzzleIndex = 0;
        puzzleOpen = false;
        puzzleHint = "";
        autosaveElapsed = 0f;
        lastSavedX = playerX;
        lastSavedZ = playerZ;
        lastSavedYaw = yaw;
        lastSavedPitch = pitch;
        animator.play(CharacterAnimator.Clip.IDLE);
    }

    public synchronized boolean hasSavedProgress() { return hasProgress; }
    public synchronized boolean isMenu() { return menu; }
    public synchronized boolean isPaused() { return paused; }
    public synchronized boolean isJournalOpen() { return journalOpen; }
    public synchronized boolean hasDialogue() { return dialogueOpen; }
    public synchronized String getDialogueLine() {
        if (!dialogueOpen || dialogue.length == 0) return "";
        return dialogue[Math.min(dialogueIndex, dialogue.length - 1)];
    }
    public synchronized String getStatus() { return statusTimer > 0f ? status : ""; }

    private void announceStatus(String message) {
        status = message == null ? "" : message;
        statusTimer = status.isEmpty() ? 0f : 3.4f;
    }
    public synchronized String getObjective() { return objective; }
    public synchronized int getSigilCount() { return Integer.bitCount(sigilMask); }
    public synchronized boolean isSigilCollected(int index) { return (sigilMask & (1 << index)) != 0; }
    public synchronized boolean isMirrorOpened() { return mirrorOpened; }
    public synchronized boolean isSecretOpen() { return secretOpen; }
    public synchronized boolean isPaintingFound() { return paintingFound; }
    public synchronized boolean isMemoryFound() { return memoryFound; }
    public synchronized boolean isSpiritFreed() { return spiritFreed; }
    public synchronized boolean isRuneSolved() { return runeSolved; }
    public synchronized boolean isBookInspected() { return bookInspected; }
    public synchronized boolean isPuzzleOpen() { return puzzleOpen; }
    public synchronized String getPuzzleHint() { return puzzleHint; }
    public synchronized float getPlayerX() { return playerX; }
    public synchronized float getPlayerZ() { return playerZ; }
    public synchronized float getYaw() { return yaw; }
    public synchronized float getPitch() { return pitch; }
    public synchronized CharacterAnimator getAnimator() { return animator; }

    public synchronized boolean isFammNear() {
        return distance(playerX, playerZ, 7f, 2.70f) < 5.7f;
    }

    public synchronized void update(GameInput input, float dt) {
        float frameDt = Math.max(0f, Math.min(dt, .05f));
        boolean modalOpen = menu || paused || journalOpen || dialogueOpen || puzzleOpen;
        if (!modalOpen && statusTimer > 0f) {
            statusTimer = Math.max(0f, statusTimer - frameDt);
        }
        if (modalOpen) return;
        float turn = input.consumeTurn();
        yaw += turn;
        pitch = Math.max(-.48f, Math.min(.48f, pitch + input.consumePitch()));
        float speed = (input.sprint ? 4.0f : 2.45f) * frameDt;
        float forward = input.forward;
        float side = input.strafe;
        float magnitude = (float)Math.hypot(forward, side);
        if (magnitude > 1f) { forward /= magnitude; side /= magnitude; }
        float fx = (float)Math.cos(yaw);
        float fz = (float)Math.sin(yaw);
        float sx = -fz;
        float sz = fx;
        float dx = (fx * forward + sx * side) * speed;
        float dz = (fz * forward + sz * side) * speed;
        tryMove(dx, dz);

        // Famm notices the player approaching the counter and returns to idle when they leave.
        boolean nearFamm = distance(playerX, playerZ, 7f, 2.70f) < 5.7f;
        if (nearFamm && animator.getClip() == CharacterAnimator.Clip.IDLE) {
            animator.play(CharacterAnimator.Clip.LISTEN);
        } else if (!nearFamm && animator.getClip() == CharacterAnimator.Clip.LISTEN) {
            animator.play(CharacterAnimator.Clip.IDLE);
        }
        if (input.consumeInteract()) interact();

        autosaveElapsed += frameDt;
        if (autosaveElapsed >= 4f) {
            autosaveElapsed = 0f;
            boolean positionChanged = distance(playerX, playerZ, lastSavedX, lastSavedZ) >= .35f;
            boolean viewChanged = Math.abs(yaw - lastSavedYaw) >= .18f
                    || Math.abs(pitch - lastSavedPitch) >= .10f;
            if (positionChanged || viewChanged) save();
        }
    }

    private void tryMove(float dx, float dz) {
        float nx = playerX + dx;
        if (!blocked(nx, playerZ)) playerX = nx;
        float nz = playerZ + dz;
        if (!blocked(playerX, nz)) playerZ = nz;
    }

    private boolean blocked(float x, float z) {
        return WorldCollision.isBlocked(x, z, secretOpen);
    }

    public synchronized void interact() {
        if (menu) { startGame(); return; }
        if (paused) { resumeGame(); return; }
        if (journalOpen) { closeJournal(); return; }
        if (dialogueOpen) { advanceDialogue(); return; }
        if (puzzleOpen) return;

        if (near(7f, 2.70f, 2.0f)) {
            if (endingSeen) {
                showDialogue(new String[]{
                        "«Ты вернул Пандемониуму его воспоминания.»",
                        "«Теперь здесь снова не так тихо. Мне это нравится.»",
                        "«Ну что, Darling, посмотрим, какие ещё тайны спрятаны за дверями?»"
                }, CharacterAnimator.Clip.CELEBRATE);
            } else {
                showDialogue(new String[]{
                        "«Хм? Новое лицо. Что ж, проходи.»",
                        "«Я Фамм. И не смотри на меня так — лучше осмотрись вокруг.»",
                        "«Найди три древние печати. Они удерживают память этого места.»"
                }, CharacterAnimator.Clip.GREET);
            }
            return;
        }

        int sigil = nearestSigil();
        if (sigil >= 0) {
            sigilMask |= (1 << sigil);
            animator.play(CharacterAnimator.Clip.SURPRISE);
            announceStatus(new String[]{"Найдена печать искры.", "Найдена печать сумрака.", "Найдена печать отражения."}[sigil]);
            objective = "Печати: " + getSigilCount() + " / 3. Найди старое зеркало.";
            if (getSigilCount() == 3) {
                objective = "Все три печати собраны. Активируй зеркало.";
                showDialogue(new String[]{"«Ого. Все три? Ладно, признаю — ты внимательный.»",
                        "«Теперь попробуй зеркало у дальней стены.»"}, CharacterAnimator.Clip.CELEBRATE);
            }
            save();
            return;
        }

        if (near(12.4f, 2.35f, 1.9f)) {
            if (getSigilCount() < 3) {
                showDialogue(new String[]{"«Зеркало пока молчит.»",
                        "«Нужны три древние печати. Поищи их в главном зале.»"}, CharacterAnimator.Clip.ANNOYED);
            } else {
                mirrorOpened = true;
                secretOpen = true;
                refreshSecretObjective();
                announceStatus("Зеркало вспыхнуло и открыло скрытый проход.");
                animator.play(CharacterAnimator.Clip.SURPRISE);
                showDialogue(new String[]{"Серебряная поверхность зеркала покрывается розово-фиолетовыми рунами.",
                        "«Ха! Значит, проход всё это время был здесь.»",
                        "«Только не удивляйся тому, что найдёшь за дверью.»"}, CharacterAnimator.Clip.SURPRISE);
                save();
            }
            return;
        }

        if (near(3.2f, 5.7f, 1.7f)) {
            showDialogue(new String[]{"Музыкальная шкатулка играет короткую незнакомую мелодию.",
                    "«О! Эту мелодию я давно не слышала.»"}, CharacterAnimator.Clip.LAUGH);
            return;
        }
        if (near(2.4f, 10.2f, 1.7f)) {
            bookInspected = true;
            announceStatus("Подсказка к алтарю записана в журнале.");
            refreshSecretObjective();
            showDialogue(new String[]{
                    "На полях книги написано: «Память не исчезает — она прячется».",
                    "На следующей странице выведена последовательность: «Луна → Звезда → Ключ».",
                    "«Кажется, это поможет разгадать символы на алтаре.»"
            }, CharacterAnimator.Clip.THINK);
            save();
            return;
        }
        if (secretOpen && near(16.2f, 4.3f, 1.8f) && !paintingFound) {
            paintingFound = true;
            announceStatus("Найден старый портрет.");
            refreshSecretObjective();
            showDialogue(new String[]{"На картине изображена прежняя хозяйка Пандемониума.",
                    "«Странно. Я помню эту раму, но не помню, кто на портрете.»"}, CharacterAnimator.Clip.WORRIED);
            save();
            return;
        }
        if (secretOpen && near(17.1f, 7.0f, 1.7f) && !memoryFound) {
            memoryFound = true;
            announceStatus("Осколок памяти добавлен в журнал.");
            refreshSecretObjective();
            showDialogue(new String[]{"Осколок памяти вспыхивает мягким голубым светом.",
                    "«Вот оно… Теперь я понимаю, почему эта комната была запечатана.»"}, CharacterAnimator.Clip.SURPRISE);
            save();
            return;
        }
        if (secretOpen && near(15.7f, 9.0f, 1.7f) && !spiritFreed) {
            spiritFreed = true;
            announceStatus("Светляк освобождён.");
            refreshSecretObjective();
            showDialogue(new String[]{"Маленький светляк взлетает над алтарём и растворяется в воздухе.",
                    "«Он был здесь так долго. Хорошо, что ты его заметил.»"}, CharacterAnimator.Clip.CELEBRATE);
            save();
            return;
        }
        if (secretOpen && near(17.0f, 4.3f, 1.6f)) {
            if (!paintingFound || !memoryFound || !spiritFreed) {
                showDialogue(new String[]{
                        "На алтаре видны три пустые выемки. Руны пока не откликаются.",
                        "«Сначала собери три воспоминания в этой комнате. Тогда алтарь откроется.»"
                }, CharacterAnimator.Clip.THINK);
            } else {
                puzzleOpen = true;
                puzzleIndex = RunePuzzle.clampProgress(puzzleIndex);
                refreshPuzzleHint();
                save();
                animator.play(CharacterAnimator.Clip.INSPECT);
            }
            return;
        }

        announceStatus("Рядом пока нет ничего интересного.");
        animator.play(CharacterAnimator.Clip.SHRUG);
    }

    private int nearestSigil() {
        float[][] positions = {{2.5f, 8.4f}, {11.2f, 9.6f}, {10.8f, 3.0f}};
        for (int i = 0; i < positions.length; i++) {
            if (!isSigilCollected(i) && near(positions[i][0], positions[i][1], 1.3f)) return i;
        }
        return -1;
    }

    private void refreshSecretObjective() {
        if (runeSolved) {
            objective = "История завершена. Вернись к Фамм.";
            return;
        }
        if (!secretOpen) return;
        int found = (paintingFound ? 1 : 0) + (memoryFound ? 1 : 0) + (spiritFreed ? 1 : 0);
        objective = found == 3
                ? (bookInspected
                    ? "Все воспоминания найдены. Реши загадку на алтаре."
                    : "Все воспоминания найдены. Прочти старую книгу в главном зале.")
                : "Воспоминания тайной комнаты: " + found + " / 3.";
    }

    public synchronized void chooseRune(int rune) {
        if (!puzzleOpen) return;
        int nextProgress = RunePuzzle.advance(puzzleIndex, rune);
        if (nextProgress < 0) {
            puzzleIndex = 0;
            refreshPuzzleHint();
            animator.play(CharacterAnimator.Clip.THINK);
            save();
            return;
        }

        puzzleIndex = nextProgress;
        if (RunePuzzle.isComplete(puzzleIndex)) {
            puzzleOpen = false;
            puzzleIndex = 0;
            runeSolved = true;
            endingSeen = true;
            objective = "История завершена. Вернись к Фамм.";
            announceStatus("Память Пандемониума восстановлена.");
            showDialogue(new String[]{"Руны вспыхивают одна за другой. Алтарь открывает скрытое воспоминание.",
                    "«Ты смог услышать то, что Пандемониум пытался забыть. Спасибо, Darling.»"}, CharacterAnimator.Clip.CELEBRATE);
            save();
        } else {
            refreshPuzzleHint();
            save();
        }
    }

    private void refreshPuzzleHint() {
        if (!bookInspected) {
            puzzleHint = puzzleIndex == 0
                    ? "Подсказка спрятана в старой книге главного зала."
                    : "Шаг " + puzzleIndex + " из 3. Подсказка находится в старой книге.";
        } else if (puzzleIndex == 0) {
            puzzleHint = "Запись из книги сохранена в журнале.";
        } else {
            puzzleHint = "Верно. Осталось символов: " + (3 - puzzleIndex) + ". Запись есть в журнале.";
        }
    }

    public synchronized void closePuzzle() {
        puzzleOpen = false;
        save();
    }

    private boolean near(float x, float z, float range) {
        return distance(playerX, playerZ, x, z) <= range;
    }

    private static float distance(float x1, float z1, float x2, float z2) {
        return (float)Math.hypot(x1 - x2, z1 - z2);
    }

    private void showDialogue(String[] lines, CharacterAnimator.Clip clip) {
        dialogue = lines;
        dialogueIndex = 0;
        dialogueOpen = true;
        animator.play(clip);
    }

    public synchronized void advanceDialogue() {
        if (!dialogueOpen) return;
        dialogueIndex++;
        if (dialogueIndex >= dialogue.length) {
            dialogueOpen = false;
            dialogue = new String[0];
            animator.play(CharacterAnimator.Clip.IDLE);
        } else {
            animator.play(CharacterAnimator.Clip.TALK);
        }
    }

    public synchronized void closeDialogue() {
        dialogueOpen = false;
        dialogue = new String[0];
        animator.play(CharacterAnimator.Clip.IDLE);
    }

    public synchronized void save() {
        autosaveElapsed = 0f;
        lastSavedX = playerX;
        lastSavedZ = playerZ;
        lastSavedYaw = yaw;
        lastSavedPitch = pitch;
        prefs.edit()
                .putFloat("x", playerX).putFloat("z", playerZ).putFloat("yaw", yaw).putFloat("pitch", pitch)
                .putInt("sigils", sigilMask)
                .putBoolean("mirror", mirrorOpened)
                .putBoolean("secret", secretOpen)
                .putBoolean("painting", paintingFound)
                .putBoolean("memory", memoryFound)
                .putBoolean("spirit", spiritFreed)
                .putBoolean("runes", runeSolved)
                .putBoolean("ending", endingSeen)
                .putBoolean("book_inspected", bookInspected)
                .putInt("puzzle_index", puzzleIndex)
                .putBoolean("has_progress", hasProgress)
                .apply();
    }

    private void load() {
        playerX = prefs.getFloat("x", playerX);
        playerZ = prefs.getFloat("z", playerZ);
        yaw = prefs.getFloat("yaw", yaw);
        pitch = prefs.getFloat("pitch", pitch);

        if (!Float.isFinite(playerX) || !Float.isFinite(playerZ)
                || playerX < .55f || playerX > 18.1f || playerZ < .55f || playerZ > 13.2f) {
            playerX = 7f;
            playerZ = 8.6f;
        }
        if (!Float.isFinite(yaw)) yaw = -(float) Math.PI / 2f;
        if (!Float.isFinite(pitch)) pitch = 0f;
        pitch = Math.max(-.48f, Math.min(.48f, pitch));

        if (!prefs.getBoolean("native_spawn_close_v1", false)) {
            playerX = 7f;
            playerZ = 8.6f;
            prefs.edit().putBoolean("native_spawn_close_v1", true).apply();
        }

        sigilMask = prefs.getInt("sigils", prefs.getInt("elixirs", 0)) & 0x7;
        mirrorOpened = prefs.getBoolean("mirror", false);
        secretOpen = prefs.getBoolean("secret", mirrorOpened);
        mirrorOpened = mirrorOpened || secretOpen;
        paintingFound = prefs.getBoolean("painting", false);
        memoryFound = prefs.getBoolean("memory", false);
        spiritFreed = prefs.getBoolean("spirit", false);
        runeSolved = prefs.getBoolean("runes", false);
        endingSeen = prefs.getBoolean("ending", false);
        bookInspected = prefs.getBoolean("book_inspected", false);
        puzzleIndex = RunePuzzle.clampProgress(prefs.getInt("puzzle_index", 0));

        if (runeSolved) {
            puzzleIndex = 0;
            mirrorOpened = true;
            secretOpen = true;
            paintingFound = true;
            memoryFound = true;
            spiritFreed = true;
            endingSeen = true;
        }

        // Older app versions did not store an explicit story-progress marker.
        boolean legacyProgress = sigilMask != 0 || mirrorOpened || secretOpen
                || paintingFound || memoryFound || spiritFreed || runeSolved || endingSeen
                || distance(playerX, playerZ, 7f, 8.6f) > .3f;
        hasProgress = prefs.getBoolean("has_progress", legacyProgress);
        lastSavedX = playerX;
        lastSavedZ = playerZ;
        lastSavedYaw = yaw;
        lastSavedPitch = pitch;
        refreshObjective();
    }

    private void refreshObjective() {
        if (runeSolved) {
            objective = "История завершена. Вернись к Фамм.";
        } else if (secretOpen) {
            refreshSecretObjective();
        } else if (getSigilCount() == 3) {
            objective = "Все три печати собраны. Активируй зеркало.";
        } else if (getSigilCount() > 0) {
            objective = "Печати: " + getSigilCount() + " / 3. Найди старое зеркало.";
        } else {
            objective = "Найди три древние печати и открой зеркало.";
        }
    }

    public synchronized String getPrompt() {
        if (menu) return "";
        if (dialogueOpen) return "НАЖМИ, ЧТОБЫ ПРОДОЛЖИТЬ";
        if (puzzleOpen) return "ВЫБЕРИ РУНУ";
        if (near(7f, 2.70f, 2f)) return "E · ПОГОВОРИТЬ С ФАММ";
        if (nearestSigil() >= 0) return "E · НАЙТИ ПЕЧАТЬ";
        if (near(12.4f, 2.35f, 1.9f)) return "E · ОСМОТРЕТЬ ЗЕРКАЛО";
        if (secretOpen && near(17f, 4.3f, 1.6f)) {
            boolean memoriesReady = paintingFound && memoryFound && spiritFreed;
            return memoriesReady ? "E · РЕШИТЬ ЗАГАДКУ" : "E · ОСМОТРЕТЬ АЛТАРЬ";
        }
        if (secretOpen && (near(16.2f, 4.3f, 1.8f) || near(17.1f, 7f, 1.7f) || near(15.7f, 9f, 1.7f))) return "E · ОСМОТРЕТЬ";
        if (near(2.4f, 10.2f, 1.7f)) {
            return bookInspected ? "E · ПЕРЕЧИТАТЬ КНИГУ" : "E · ПРОЧИТАТЬ КНИГУ";
        }
        if (near(3.2f, 5.7f, 1.7f)) return "E · ОСМОТРЕТЬ";
        return "";
    }
}
