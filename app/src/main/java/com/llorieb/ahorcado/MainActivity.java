package com.llorieb.ahorcado;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;
import androidx.core.os.ConfigurationCompat;
import androidx.core.graphics.Insets;
import androidx.core.os.LocaleListCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.TextViewCompat;
import androidx.constraintlayout.widget.ConstraintLayout;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import com.llorieb.ahorcado.core.GameEngine;
import com.llorieb.ahorcado.data.WordEntry;
import com.llorieb.ahorcado.data.WordRepository;
import com.llorieb.ahorcado.ui.FlowLayout;

import java.io.IOException;
import java.util.HashMap;
import java.util.WeakHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

public class MainActivity extends AppCompatActivity {

    private static final int MAX_MISTAKES = 6;
    private static final int DEFAULT_TIME = 30;
    private static final String DEFAULT_CATEGORY = "countries";
    private static final String PREFS_NAME = "ahorcado_preferences";
    private static final String PREF_CATEGORY = "category";
    private static final String PREF_TIME = "time_seconds";
    private static final long WRONG_FEEDBACK_MS = 220L;

    private static final int MENU_HELP = 1001;
    private static final int MENU_ABOUT = 1002;
    private static final int MENU_EXIT = 1003;

    private static final String LANGUAGE_AUTO = "auto";
    private static final String LANGUAGE_ES = "es";
    private static final String LANGUAGE_EN = "en";

    // Height available to the actual game area (between header and action bar).
    // Shorter viewports use a compact presentation automatically.
    private static final int COMPACT_VIEWPORT_DP = 590;
    private static final int TABLET_VIEWPORT_DP = 560;

    /**
     * Word density affects only the answer cells. It never changes the size or
     * position of the top cards, keyboard or action bar.
     */
    private enum WordDensity {
        NORMAL,
        COMPACT,
        DENSE,
        ULTRA,
        MINI,
        MICRO
    }

    private static final String[] LETTERS_ES = {
            "A", "B", "C", "D", "E", "F", "G",
            "H", "I", "J", "K", "L", "M", "N",
            "Ñ", "O", "P", "Q", "R", "S", "T",
            "U", "V", "W", "X", "Y", "Z"
    };

    private static final String[] LETTERS_EN = {
            "A", "B", "C", "D", "E", "F", "G", "H",
            "I", "J", "K", "L", "M", "N", "O", "P",
            "Q", "R", "S", "T", "U", "V", "W", "X",
            "Y", "Z"
    };

    private static final int[] HANGMAN_IMAGES = {
            R.drawable.hangman_0, R.drawable.hangman_1, R.drawable.hangman_2,
            R.drawable.hangman_3, R.drawable.hangman_4, R.drawable.hangman_5,
            R.drawable.hangman_6
    };

    private static final int[] CLOCK_IMAGES = {
            R.drawable.clock_0, R.drawable.clock_1, R.drawable.clock_2,
            R.drawable.clock_3, R.drawable.clock_4, R.drawable.clock_5,
            R.drawable.clock_6, R.drawable.clock_7, R.drawable.clock_8,
            R.drawable.clock_9, R.drawable.clock_10, R.drawable.clock_11,
            R.drawable.clock_12
    };

    private final GameEngine engine = new GameEngine(MAX_MISTAKES);
    private final WordRepository wordRepository = new WordRepository();
    private final Random random = new Random();
    private final Map<Character, MaterialButton> keyboardButtons = new HashMap<>();
    // Store baseline dimensions so resizing never compounds on repeat passes.
    private final Map<TextView, Float> overlayBaseTextPx = new WeakHashMap<>();
    private final Map<View, Integer> overlayBaseHeightsPx = new WeakHashMap<>();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private SharedPreferences preferences;
    private WordEntry currentWord;
    private String lastWordId;
    private String selectedCategory;
    private int selectedTime;
    private int gameDuration;
    private int remainingSeconds;
    private boolean corpusLoaded;
    private boolean lifecyclePaused;
    private boolean guessOverlayVisible;
    private boolean guessTabletDialogMode;
    private boolean guessPausedTimer;
    private boolean overlayPaused;
    private boolean wordRevealed;
    private boolean compactHeightMode;
    private boolean tabletMode;
    // Sólo tablets verticales con altura suficiente: no afecta teléfonos,
    // tablets horizontales ni ventanas divididas compactas.
    private boolean spaciousTabletPortraitMode;
    // RC7.7: larger type and answer cells only on sufficiently tall portrait tablets.
    private boolean tabletPortraitTypographyMode;

    private CountDownTimer countDownTimer;

    private TextView titleView;
    private TextView timeLabel;
    private TextView categoryLabel;
    private TextView categoryValue;
    private TextView timeValue;
    private TextView readyMessage;
    private ImageView characterImage;
    private ImageView clockImage;
    private FlowLayout wordContainer;
    private View wordViewport;
    private GridLayout keyboardGrid;
    private MaterialButton startButton;
    private MaterialButton stopButton;
    private MaterialButton guessButton;
    private ImageButton preferencesButton;
    private ImageButton overflowButton;
    private FrameLayout overlayHost;
    private View activeOverlayCard;
    private MaterialCardView characterCard;
    private MaterialCardView clockCard;
    private MaterialCardView wordCard;
    private View characterPanel;
    private View clockContent;
    private View wordContent;
    private View gameScroll;
    private View screenContent;
    private LinearLayout topBar;
    private LinearLayout contentColumn;
    private LinearLayout actionBar;
    private View topFlexibleSpace;
    private View bottomFlexibleSpace;

    private View guessOverlay;
    private MaterialCardView guessOverlayCard;
    private TextInputEditText guessOverlayInput;
    private MaterialButton guessCancelButton;
    private MaterialButton guessConfirmButton;

    private View resultOverlay;
    private MaterialCardView resultCard;
    private LinearLayout resultCardContent;
    private ImageView resultImage;
    private TextView resultTitle;
    private TextView resultMessage;
    private TextView resultWord;
    private MaterialButton resultPlayAgainButton;
    private MaterialButton resultCloseButton;

    private SoundPool soundPool;
    private int soundWrong;
    private int soundDefeat;
    private int soundVictory;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(R.style.Theme_Ahorcado);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        bindViews();
        preferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        selectedCategory = preferences.getString(PREF_CATEGORY, DEFAULT_CATEGORY);
        selectedTime = preferences.getInt(PREF_TIME, DEFAULT_TIME);
        gameDuration = selectedTime;
        remainingSeconds = selectedTime;

        setupSounds();
        setupKeyboard();
        setupActions();
        loadCorpus();
        updatePreferenceLabels();
        setInitialState();
        requestAdaptiveVerticalLayout();

        // Re-evaluate the responsive mode when the usable game viewport changes
        // (rotation, split screen, resize, different system-bar dimensions).
        gameScroll.addOnLayoutChangeListener((v, left, top, right, bottom,
                                              oldLeft, oldTop, oldRight, oldBottom) -> {
            int newHeight = bottom - top;
            int oldHeight = oldBottom - oldTop;
            int newWidth = right - left;
            int oldWidth = oldRight - oldLeft;
            if (newHeight != oldHeight || newWidth != oldWidth) {
                requestAdaptiveVerticalLayout();
            }
        });

        // El tamaño final de la zona central cambia al redimensionar las
        // tarjetas. Recalcular sólo las celdas después del layout definitivo.
        wordViewport.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, orr, ob) -> {
            if ((r - l != orr - ol || b - t != ob - ot) && currentWord != null) {
                wordContainer.post(() -> renderWord(wordRevealed));
            }
        });

        setupBackNavigation();
    }

    private void bindViews() {
        titleView = findViewById(R.id.titleView);
        timeLabel = findViewById(R.id.timeLabel);
        categoryLabel = findViewById(R.id.categoryLabel);
        categoryValue = findViewById(R.id.categoryValue);
        timeValue = findViewById(R.id.timeValue);
        readyMessage = findViewById(R.id.readyMessage);
        characterImage = findViewById(R.id.characterImage);
        clockImage = findViewById(R.id.clockImage);
        wordContainer = findViewById(R.id.wordContainer);
        wordViewport = findViewById(R.id.wordViewport);
        keyboardGrid = findViewById(R.id.keyboardGrid);
        startButton = findViewById(R.id.startButton);
        stopButton = findViewById(R.id.stopButton);
        guessButton = findViewById(R.id.guessButton);
        preferencesButton = findViewById(R.id.preferencesButton);
        overflowButton = findViewById(R.id.overflowButton);
        overlayHost = findViewById(R.id.overlayHost);
        characterCard = findViewById(R.id.characterCard);
        clockCard = findViewById(R.id.clockCard);
        wordCard = findViewById(R.id.wordCard);
        characterPanel = findViewById(R.id.characterPanel);
        clockContent = findViewById(R.id.clockContent);
        wordContent = findViewById(R.id.wordContent);
        gameScroll = findViewById(R.id.gameScroll);
        screenContent = findViewById(R.id.screenContent);
        topBar = findViewById(R.id.topBar);
        contentColumn = findViewById(R.id.contentColumn);
        actionBar = findViewById(R.id.actionBar);
        topFlexibleSpace = findViewById(R.id.topFlexibleSpace);
        bottomFlexibleSpace = findViewById(R.id.bottomFlexibleSpace);

        guessOverlay = findViewById(R.id.guessOverlay);
        guessOverlayCard = findViewById(R.id.guessOverlayCard);
        guessOverlayInput = findViewById(R.id.guessOverlayInput);
        guessCancelButton = findViewById(R.id.guessCancelButton);
        guessConfirmButton = findViewById(R.id.guessConfirmButton);

        resultOverlay = findViewById(R.id.resultOverlay);
        resultCard = findViewById(R.id.resultCard);
        resultCardContent = findViewById(R.id.resultCardContent);
        resultImage = findViewById(R.id.resultImage);
        resultTitle = findViewById(R.id.resultTitle);
        resultMessage = findViewById(R.id.resultMessage);
        resultWord = findViewById(R.id.resultWord);
        resultPlayAgainButton = findViewById(R.id.resultPlayAgainButton);
        resultCloseButton = findViewById(R.id.resultCloseButton);
    }

    private void setupSounds() {
        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        soundPool = new SoundPool.Builder()
                .setMaxStreams(3)
                .setAudioAttributes(attributes)
                .build();

        soundWrong = soundPool.load(this, R.raw.wrong_letter_soft_bup, 1);
        soundDefeat = soundPool.load(this, R.raw.game_over_glass_descent, 1);
        soundVictory = soundPool.load(this, R.raw.victory_glass_ascent, 1);
    }

    private void setupKeyboard() {
        keyboardGrid.removeAllViews();
        keyboardButtons.clear();

        int margin = getKeyboardMargin();
        int buttonHeight = getKeyboardKeyHeight();

        String[] letters = getKeyboardLetters();
        int visualColumns = getKeyboardVisualColumns();
        keyboardGrid.setColumnCount(visualColumns * 2);

        for (int i = 0; i < letters.length; i++) {
            String value = letters[i];
            char letter = value.charAt(0);

            MaterialButton button = new MaterialButton(this);
            button.setText(value);
            button.setTextSize(getKeyboardTextSize());
            button.setAllCaps(false);
            button.setMinWidth(0);
            button.setMinimumWidth(0);
            button.setInsetTop(0);
            button.setInsetBottom(0);
            button.setPadding(0, 0, 0, 0);
            button.setCornerRadius(dp(7));
            button.setStrokeWidth(dp(1));
            button.setRippleColor(ColorStateList.valueOf(
                    ContextCompat.getColor(this, R.color.key_pressed)));
            styleKeyDefault(button);
            button.setOnClickListener(v -> onLetterPressed(letter, button));

            GridLayout.LayoutParams params = createKeyboardLayoutParams(
                    i, letters.length, visualColumns, buttonHeight, margin);
            keyboardGrid.addView(button, params);
            keyboardButtons.put(letter, button);
        }
    }

    private int getKeyboardVisualColumns() {
        // Igual que Desktop: nueve posiciones visuales por fila. Así ES (27)
        // ocupa exactamente tres filas y EN (26) centra la última fila.
        return 9;
    }

    private GridLayout.LayoutParams createKeyboardLayoutParams(
            int index,
            int totalKeys,
            int visualColumns,
            int buttonHeight,
            int margin) {
        int row = index / visualColumns;
        int indexInRow = index % visualColumns;
        int firstIndexInRow = row * visualColumns;
        int keysInRow = Math.min(visualColumns, totalKeys - firstIndexInRow);

        // The GridLayout uses two logical columns for each visible key. This
        // lets an incomplete final row be centered by half a key when needed
        // (e.g. 26 English letters in a 9-column compact keyboard).
        int logicalOffset = visualColumns - keysInRow;
        int logicalColumn = logicalOffset + (indexInRow * 2);

        GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                GridLayout.spec(row),
                GridLayout.spec(logicalColumn, 2, 1f));
        params.width = 0;
        params.height = buttonHeight;
        params.setMargins(margin, margin, margin, margin);
        return params;
    }

    private void setupActions() {
        startButton.setOnClickListener(v -> startGame());
        stopButton.setOnClickListener(v -> stopGame());
        guessButton.setOnClickListener(v -> showGuessOverlay());
        preferencesButton.setOnClickListener(v -> showPreferencesOverlay());
        overflowButton.setOnClickListener(v -> showOverflowMenu());

        guessCancelButton.setOnClickListener(v -> hideGuessOverlay(true));
        guessConfirmButton.setOnClickListener(v -> submitGuessFromOverlay());
        guessOverlayInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitGuessFromOverlay();
                return true;
            }
            return false;
        });

        resultPlayAgainButton.setOnClickListener(v -> {
            hideResultOverlayImmediate();
            startGame();
        });
        resultCloseButton.setOnClickListener(v -> hideResultOverlayImmediate());
    }

    private void loadCorpus() {
        try {
            wordRepository.load(getResources().openRawResource(R.raw.words));
            corpusLoaded = wordRepository.size() > 0;
        } catch (IOException | RuntimeException e) {
            corpusLoaded = false;
            Toast.makeText(this, R.string.corpus_error, Toast.LENGTH_LONG).show();
        }
    }

    private void setInitialState() {
        wordRevealed = false;
        characterImage.setImageResource(HANGMAN_IMAGES[0]);
        clockImage.setImageResource(CLOCK_IMAGES[0]);
        timeValue.setText(String.valueOf(selectedTime));
        categoryLabel.setText(R.string.category_card_title);
        readyMessage.setText(R.string.ready_message);
        readyMessage.setVisibility(View.VISIBLE);
        wordViewport.setVisibility(View.GONE);
        clearWordDisplay();
        setKeyboardEnabled(false);
        restoreCharacterPanel();
        hideGuessOverlay(false);
        hideResultOverlayImmediate();
        updateGameControls(false);
        requestAdaptiveVerticalLayout();
    }

    private void startGame() {
        if (!corpusLoaded) {
            Toast.makeText(this, R.string.corpus_error, Toast.LENGTH_LONG).show();
            return;
        }

        String requestedLocale = getEffectiveGameLocale();
        currentWord = wordRepository.randomWord(requestedLocale, selectedCategory, random, lastWordId);
        if (currentWord == null) {
            Toast.makeText(this, R.string.word_error, Toast.LENGTH_LONG).show();
            return;
        }

        lastWordId = currentWord.getId();
        wordRevealed = false;
        wordViewport.scrollTo(0, 0);
        engine.start(currentWord.getText(), currentWord.getAliases());
        gameDuration = selectedTime;
        remainingSeconds = gameDuration;
        lifecyclePaused = false;

        hideGuessOverlay(false);
        hideResultOverlayImmediate();
        restoreCharacterPanel();
        resetKeyboard();
        categoryLabel.setText(R.string.category_card_title);
        readyMessage.setVisibility(View.GONE);
        wordViewport.setVisibility(View.VISIBLE);
        characterImage.setImageResource(HANGMAN_IMAGES[0]);
        clockImage.setImageResource(CLOCK_IMAGES[0]);
        timeValue.setText(String.valueOf(remainingSeconds));
        renderWord(false);
        updateGameControls(true);
        requestAdaptiveVerticalLayout();
        startTimer(remainingSeconds);
    }

    private void stopGame() {
        if (!engine.isRunning()) {
            return;
        }
        cancelTimer();
        engine.stop();
        hideGuessOverlay(false);
        updateGameControls(false);
        setKeyboardEnabled(false);
        categoryLabel.setText(R.string.game_stopped);
        readyMessage.setVisibility(View.GONE);
        requestAdaptiveVerticalLayout();
    }

    private void onLetterPressed(char letter, MaterialButton button) {
        GameEngine.GuessResult result = engine.guessLetter(letter);

        if (result == GameEngine.GuessResult.NOT_RUNNING
                || result == GameEngine.GuessResult.ALREADY_GUESSED) {
            return;
        }

        button.setEnabled(false);

        if (result == GameEngine.GuessResult.CORRECT || result == GameEngine.GuessResult.WON) {
            styleKeyCorrect(button);
            renderWord(false);
        } else {
            styleKeyWrong(button);
            updateHangman();

            if (result == GameEngine.GuessResult.INCORRECT) {
                flashWrongAnswer();
                playSound(soundWrong, 1.00f);
            }
        }

        if (result == GameEngine.GuessResult.WON) {
            finishGame(ResultType.VICTORY);
        } else if (result == GameEngine.GuessResult.LOST) {
            finishGame(ResultType.DEFEAT);
        }
    }

    private void showGuessOverlay() {
        if (!engine.isRunning() || guessOverlayVisible) {
            return;
        }

        cancelTimer();
        guessPausedTimer = true;
        guessOverlayVisible = true;
        guessTabletDialogMode = isTabletPortraitOverlayMode();

        guessOverlayInput.setText("");
        guessOverlayInput.setError(null);

        applyTabletOverlaySizing();
        guessOverlay.setVisibility(View.VISIBLE);
        guessOverlay.bringToFront();
        guessOverlay.setAlpha(0f);
        guessOverlayCard.setScaleX(0.94f);
        guessOverlayCard.setScaleY(0.94f);

        guessOverlay.animate()
                .alpha(1f)
                .setDuration(180)
                .start();

        guessOverlayCard.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(180)
                .setInterpolator(new DecelerateInterpolator())
                .start();

        guessOverlayInput.postDelayed(() -> {
            guessOverlayInput.requestFocus();
            InputMethodManager keyboard =
                    (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (keyboard != null) {
                keyboard.showSoftInput(guessOverlayInput, InputMethodManager.SHOW_IMPLICIT);
            }
        }, 120);
    }

    private void submitGuessFromOverlay() {
        if (!guessOverlayVisible || !engine.isRunning()) {
            return;
        }

        String answer = guessOverlayInput.getText() == null
                ? ""
                : guessOverlayInput.getText().toString().trim();

        if (answer.isEmpty()) {
            guessOverlayInput.setError(getString(R.string.guess_hint));
            return;
        }

        GameEngine.GuessResult result = engine.guessWord(answer);
        hideGuessOverlay(false);

        if (result == GameEngine.GuessResult.WON) {
            finishGame(ResultType.VICTORY);
        } else if (result == GameEngine.GuessResult.LOST) {
            updateHangman();
            finishGame(ResultType.WRONG_GUESS);
        }
    }

    private void hideGuessOverlay(boolean resumeTimer) {
        if (guessOverlay == null) {
            return;
        }

        boolean wasVisible = guessOverlayVisible;
        guessOverlayVisible = false;

        guessOverlay.animate().cancel();
        if (guessOverlayCard != null) {
            guessOverlayCard.animate().cancel();
            guessOverlayCard.setScaleX(1f);
            guessOverlayCard.setScaleY(1f);
        }

        if (guessOverlayInput != null) {
            InputMethodManager keyboard =
                    (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (keyboard != null) {
                keyboard.hideSoftInputFromWindow(guessOverlayInput.getWindowToken(), 0);
            }
            guessOverlayInput.clearFocus();
        }

        guessOverlay.setAlpha(0f);
        guessOverlay.setVisibility(View.GONE);

        if (resumeTimer && wasVisible && guessPausedTimer
                && engine.isRunning() && remainingSeconds > 0) {
            startTimer(remainingSeconds);
        }
        guessPausedTimer = false;
    }

    private void finishGame(ResultType type) {
        cancelTimer();
        hideGuessOverlay(false);
        restoreCharacterPanel();
        engine.revealAll();
        wordRevealed = true;
        renderWord(true);
        updateHangman();
        updateGameControls(false);
        setKeyboardEnabled(false);
        requestAdaptiveVerticalLayout();

        int sound = type == ResultType.VICTORY ? soundVictory : soundDefeat;
        playSound(sound, type == ResultType.VICTORY ? 0.86f : 0.88f);
        showResultOverlay(type);
    }

    private void showResultOverlay(ResultType type) {
        int iconResource;
        int backgroundResource;
        int titleResource;
        int iconSize;
        int wordColor;

        if (type == ResultType.VICTORY) {
            iconResource = HANGMAN_IMAGES[0];
            backgroundResource = R.drawable.result_card_victory;
            titleResource = R.string.victory_overlay_title;
            iconSize = 125;
            wordColor = ContextCompat.getColor(this, R.color.result_word_victory);
        } else if (type == ResultType.TIMEOUT) {
            iconResource = CLOCK_IMAGES[CLOCK_IMAGES.length - 1];
            backgroundResource = R.drawable.result_card_timeout;
            titleResource = R.string.timeout_overlay_title;
            iconSize = 92;
            wordColor = ContextCompat.getColor(this, R.color.result_word_default);
        } else {
            iconResource = HANGMAN_IMAGES[MAX_MISTAKES];
            backgroundResource = R.drawable.result_card_defeat;
            titleResource = type == ResultType.WRONG_GUESS
                    ? R.string.wrong_guess_overlay_title
                    : R.string.defeat_overlay_title;
            iconSize = 125;
            wordColor = ContextCompat.getColor(this, R.color.result_word_default);
        }

        resultCardContent.setBackgroundResource(backgroundResource);
        resultImage.setImageResource(iconResource);
        ViewGroup.LayoutParams imageParams = resultImage.getLayoutParams();
        int resultIconSize = isTabletPortraitOverlayMode()
                ? Math.round(iconSize * 1.12f) : iconSize;
        imageParams.width = dp(resultIconSize);
        imageParams.height = dp(resultIconSize);
        resultImage.setLayoutParams(imageParams);

        resultTitle.setText(titleResource);
        resultMessage.setText(R.string.result_word_intro);
        resultWord.setText(engine.getSecretWord());
        resultWord.setTextColor(wordColor);

        applyTabletOverlaySizing();
        resultOverlay.setVisibility(View.VISIBLE);
        resultOverlay.bringToFront();
        resultOverlay.setAlpha(0f);
        resultCard.setScaleX(0.94f);
        resultCard.setScaleY(0.94f);

        resultOverlay.animate()
                .alpha(1f)
                .setDuration(180)
                .start();

        resultCard.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(180)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    private void hideResultOverlayImmediate() {
        if (resultOverlay == null) {
            return;
        }
        resultOverlay.animate().cancel();
        if (resultCard != null) {
            resultCard.animate().cancel();
            resultCard.setScaleX(1f);
            resultCard.setScaleY(1f);
        }
        resultOverlay.setAlpha(0f);
        resultOverlay.setVisibility(View.GONE);
    }

    private void timeoutGame() {
        if (!engine.isRunning()) {
            return;
        }
        remainingSeconds = 0;
        timeValue.setText("0");
        clockImage.setImageResource(CLOCK_IMAGES[CLOCK_IMAGES.length - 1]);
        engine.stop();
        finishGame(ResultType.TIMEOUT);
    }

    private void startTimer(int seconds) {
        cancelTimer();
        if (!engine.isRunning() || seconds <= 0) {
            return;
        }

        remainingSeconds = seconds;
        countDownTimer = new CountDownTimer(seconds * 1000L, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                int secondsLeft = (int) Math.ceil(millisUntilFinished / 1000.0);
                remainingSeconds = Math.min(gameDuration, Math.max(0, secondsLeft));
                timeValue.setText(String.valueOf(remainingSeconds));
                updateClock();
            }

            @Override
            public void onFinish() {
                timeoutGame();
            }
        }.start();
    }

    private void cancelTimer() {
        if (countDownTimer != null) {
            countDownTimer.cancel();
            countDownTimer = null;
        }
    }

    private void updateClock() {
        if (gameDuration <= 0) {
            return;
        }
        int elapsed = gameDuration - remainingSeconds;
        int last = CLOCK_IMAGES.length - 1;
        int index = (int) Math.floor((double) elapsed * last / gameDuration);
        index = Math.max(0, Math.min(last, index));
        clockImage.setImageResource(CLOCK_IMAGES[index]);
    }

    private void updateHangman() {
        int index = Math.max(0, Math.min(MAX_MISTAKES, engine.getMistakes()));
        characterImage.setImageResource(HANGMAN_IMAGES[index]);
    }

    private void renderWord(boolean revealAll) {
        wordContainer.removeAllViews();
        if (currentWord == null) {
            return;
        }

        String secret = engine.getSecretWord();
        char[] visible = revealAll ? secret.toCharArray() : engine.getVisibleCharacters();
        WordDensity density = chooseWordDensity(secret);

        wordContainer.setItemSpacing(
                dp(getWordHorizontalGap(density)),
                dp(getWordVerticalGap(density)));

        // RC7.4: una palabra es una unidad indivisible. Sólo los espacios
        // entre palabras pueden provocar un salto de renglón. El grupo se
        // adapta al ancho antes de agregarlo al FlowLayout.
        int availableWidth = getWordAvailableWidth();
        int wordStart = 0;
        for (int i = 0; i <= secret.length(); i++) {
            boolean end = i == secret.length();
            boolean space = !end && secret.charAt(i) == ' ';
            if (end || space) {
                if (i > wordStart) {
                    wordContainer.addView(createWordGroup(
                            secret, visible, wordStart, i, density, availableWidth));
                }
                wordStart = i + 1;
            }
        }
    }

    private int getWordAvailableWidth() {
        int width = wordViewport.getWidth() - wordViewport.getPaddingLeft()
                - wordViewport.getPaddingRight()
                - wordContainer.getPaddingLeft() - wordContainer.getPaddingRight();
        if (width <= 0) {
            width = contentColumn.getWidth() - wordContent.getPaddingLeft()
                    - wordContent.getPaddingRight();
        }
        return Math.max(dp(80), width);
    }

    /**
     * Elegir la mayor legibilidad que entra en el viewport; la zona central
     * mantiene su altura independientemente de la palabra. En el caso extremo
     * donde ni MICRO entra verticalmente, sólo scrollea el contenido central.
     */
    private WordDensity chooseWordDensity(String phrase) {
        int availableWidth = getWordAvailableWidth();
        int availableHeight = wordViewport.getHeight()
                - wordViewport.getPaddingTop() - wordViewport.getPaddingBottom()
                - wordContainer.getPaddingTop() - wordContainer.getPaddingBottom();
        if (availableHeight <= 0) {
            availableHeight = dp(compactHeightMode && !tabletMode ? 92 : 112);
        }
        // Escala progresiva por caracteres (sin contar espacios). Para tablet
        // se permite un escalón mayor, sujeto igualmente al ancho y alto real.
        int characters = 0;
        for (int i = 0; i < phrase.length(); i++) {
            if (!Character.isWhitespace(phrase.charAt(i))) {
                characters++;
            }
        }
        int firstDensity = characters <= 10 ? 0
                : characters <= 15 ? 1
                : characters <= 20 ? 2 : 3;
        if (tabletMode) {
            // RC7.6: en tablets verticales evaluar SIEMPRE primero NORMAL,
            // incluso para títulos largos. La altura y el ancho disponibles
            // deciden si entra; si no, se pasa a la siguiente escala.
            // Teléfonos y tablets horizontales conservan la selección RC7.4.
            if (gameScroll.getHeight() > gameScroll.getWidth()) {
                firstDensity = 0;
            } else {
                firstDensity = Math.max(0, firstDensity - 1);
            }
        }

        WordDensity[] densities = WordDensity.values();
        for (int i = firstDensity; i < densities.length; i++) {
            WordDensity density = densities[i];
            int lines = estimateWordLines(phrase, density, availableWidth);
            // MAX_VALUE significa que una palabra no entra completa en esa
            // escala: probar la siguiente en vez de partir la palabra.
            if (lines != Integer.MAX_VALUE) {
                int neededHeight = (tabletMode
                        && gameScroll.getHeight() > gameScroll.getWidth())
                        ? estimatePortraitWordHeight(phrase, density, availableWidth)
                        : estimateWordHeight(lines, density);
                if (neededHeight <= availableHeight) {
                    return density;
                }
            }
        }
        // Caso extremo: ni MICRO alcanza. Se conserva cada palabra entera;
        // createWordGroup ajusta puntualmente el tamaño de sus casilleros,
        // y sólo las filas (nunca las palabras) podrán desplazarse en vertical.
        return WordDensity.MICRO;
    }

    private int estimateWordLines(String phrase, WordDensity density, int availableWidth) {
        int lineWidth = 0;
        int lines = 1;
        int gap = dp(getWordHorizontalGap(density));

        for (String word : phrase.split(" ")) {
            if (word.isEmpty()) {
                continue;
            }
            WordCellMetrics metrics = getWordCellMetrics(word.length(), density);
            if (tabletPortraitTypographyMode) {
                metrics = fitWholeWord(word, metrics, availableWidth);
            }
            int groupWidth = estimateWordGroupWidth(word, metrics);
            if (groupWidth > availableWidth) {
                return Integer.MAX_VALUE;
            }
            if (lineWidth == 0) {
                lineWidth = groupWidth;
            } else if (lineWidth + gap + groupWidth <= availableWidth) {
                lineWidth += gap + groupWidth;
            } else {
                lines++;
                lineWidth = groupWidth;
            }
        }
        return lines;
    }

    private static final int PUNCTUATION_CELL_WIDTH_DP = 14;

    private int estimateWordGroupWidth(String word, WordDensity density) {
        return estimateWordGroupWidth(word, getWordCellMetrics(word.length(), density));
    }

    private int estimateWordGroupWidth(String word, WordCellMetrics metrics) {
        int width = 0;
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            width += Character.isLetterOrDigit(c)
                    ? dp(metrics.widthDp) : dp(PUNCTUATION_CELL_WIDTH_DP);
            // Redondear cada margen por separado, igual que en LayoutParams.
            width += 2 * dp(metrics.spacingDp);
        }
        return width;
    }

    /**
     * Último recurso para una palabra excepcionalmente larga. No crea nunca
     * segmentos de la misma palabra: reduce su tamaño hasta que entre entera.
     */
    private WordCellMetrics fitWholeWord(String word, WordCellMetrics initial,
            int availableWidth) {
        if (estimateWordGroupWidth(word, initial) <= availableWidth) {
            return initial;
        }
        int width = initial.widthDp;
        int gap = initial.spacingDp;
        while (gap > 0 && estimateWordGroupWidth(word,
                new WordCellMetrics(width, initial.heightDp, initial.textSp, gap))
                > availableWidth) {
            gap--;
        }
        while (width > 1 && estimateWordGroupWidth(word,
                new WordCellMetrics(width, initial.heightDp, initial.textSp, gap))
                > availableWidth) {
            width--;
        }
        float ratio = (float) width / Math.max(1, initial.widthDp);
        int height = Math.max(12, Math.round(initial.heightDp * ratio));
        int textSize = Math.max(7, Math.round(initial.textSp * ratio));
        return new WordCellMetrics(width, height, textSize, gap);
    }

    /**
     * Altura más precisa para tablets verticales: cada fila se mide usando
     * el casillero más alto de las palabras que efectivamente entran en ella.
     * La estimación anterior usaba la altura máxima de la escala incluso para
     * palabras largas, y podía reducirlas innecesariamente.
     */
    private int estimatePortraitWordHeight(String phrase, WordDensity density,
            int availableWidth) {
        int rowWidth = 0;
        int rowHeight = 0;
        int totalHeight = 0;
        int rows = 0;
        int gap = dp(getWordHorizontalGap(density));

        for (String word : phrase.split(" ")) {
            if (word.isEmpty()) {
                continue;
            }
            WordCellMetrics metrics = getWordCellMetrics(word.length(), density);
            if (tabletPortraitTypographyMode) {
                metrics = fitWholeWord(word, metrics, availableWidth);
            }
            int width = estimateWordGroupWidth(word, metrics);
            if (width > availableWidth) {
                return Integer.MAX_VALUE;
            }
            int height = dp(metrics.heightDp);
            if (rowWidth > 0 && rowWidth + gap + width > availableWidth) {
                totalHeight += rowHeight;
                rows++;
                rowWidth = 0;
                rowHeight = 0;
            }
            rowWidth = rowWidth == 0 ? width : rowWidth + gap + width;
            rowHeight = Math.max(rowHeight, height);
        }
        if (rowWidth > 0) {
            totalHeight += rowHeight;
            rows++;
        }
        return totalHeight + Math.max(0, rows - 1) * dp(getWordVerticalGap(density));
    }

    private int estimateWordHeight(int lines, WordDensity density) {
        if (lines <= 0) {
            return 0;
        }
        int rowHeight = dp(getDensityRowHeight(density));
        return lines * rowHeight + Math.max(0, lines - 1) * dp(getWordVerticalGap(density));
    }

    private int getWordHorizontalGap(WordDensity density) {
        switch (density) {
            case NORMAL:
                return tabletMode ? 14 : 10;
            case COMPACT:
                return tabletMode ? 11 : 8;
            case DENSE:
                return tabletMode ? 8 : 6;
            case ULTRA:
                return tabletMode ? 6 : 4;
            case MINI:
                return tabletMode ? 4 : 3;
            case MICRO:
                return 2;
            default:
                throw new IllegalArgumentException("Unknown word density: " + density);
        }
    }

    private int getWordVerticalGap(WordDensity density) {
        switch (density) {
            case NORMAL:
            case COMPACT:
                return tabletMode ? 8 : 6;
            case DENSE:
                return tabletMode ? 6 : 4;
            case ULTRA:
                return tabletMode ? 4 : 3;
            case MINI:
                return tabletMode ? 3 : 2;
            case MICRO:
                return 2;
            default:
                throw new IllegalArgumentException("Unknown word density: " + density);
        }
    }

    private int getDensityRowHeight(WordDensity density) {
        switch (density) {
            case NORMAL:
                return tabletMode ? 48 : 40;
            case COMPACT:
                return tabletMode ? 42 : 34;
            case DENSE:
                return tabletMode ? 38 : 30;
            case ULTRA:
                return tabletMode ? 34 : 28;
            case MINI:
                return tabletMode ? 30 : 24;
            case MICRO:
                return tabletMode ? 24 : 21;
            default:
                throw new IllegalArgumentException("Unknown word density: " + density);
        }
    }

    private static final class WordCellMetrics {
        final int widthDp;
        final int heightDp;
        final int textSp;
        final int spacingDp;

        WordCellMetrics(int widthDp, int heightDp, int textSp, int spacingDp) {
            this.widthDp = widthDp;
            this.heightDp = heightDp;
            this.textSp = textSp;
            this.spacingDp = spacingDp;
        }
    }

    private WordCellMetrics getWordCellMetrics(int length, WordDensity density) {
        // Portrait tablets have enough room for larger answer cells. Width is
        // still bounded by fitWholeWord(), and entire phrases are constrained
        // by the measured word viewport height before choosing a density.
        if (tabletPortraitTypographyMode) {
            switch (density) {
                case NORMAL:
                    if (length > 13) return new WordCellMetrics(29, 46, 20, 2);
                    if (length > 11) return new WordCellMetrics(34, 49, 22, 2);
                    if (length > 9) return new WordCellMetrics(38, 52, 23, 2);
                    return new WordCellMetrics(46, 54, 25, 3);
                case COMPACT:
                    if (length > 13) return new WordCellMetrics(26, 40, 18, 1);
                    if (length > 11) return new WordCellMetrics(29, 42, 19, 1);
                    if (length > 9) return new WordCellMetrics(33, 44, 21, 2);
                    return new WordCellMetrics(38, 46, 22, 2);
                case DENSE:
                    if (length > 13) return new WordCellMetrics(23, 35, 16, 1);
                    if (length > 10) return new WordCellMetrics(26, 37, 18, 1);
                    return new WordCellMetrics(30, 39, 19, 1);
                case ULTRA:
                    if (length > 13) return new WordCellMetrics(19, 30, 15, 1);
                    if (length > 10) return new WordCellMetrics(21, 31, 17, 1);
                    return new WordCellMetrics(23, 32, 18, 1);
                default:
                    break; // Keep existing ULTRA/MINI/MICRO escape hatches.
            }
        }
        if (tabletMode) {
            switch (density) {
                case NORMAL:
                    if (length > 13) {
                        return new WordCellMetrics(27, 42, 18, 2);
                    } else if (length > 11) {
                        return new WordCellMetrics(30, 44, 19, 2);
                    } else if (length > 9) {
                        return new WordCellMetrics(34, 46, 20, 2);
                    }
                    return new WordCellMetrics(38, 48, 21, 3);
                case COMPACT:
                    if (length > 13) {
                        return new WordCellMetrics(24, 36, 16, 1);
                    } else if (length > 11) {
                        return new WordCellMetrics(27, 38, 17, 1);
                    } else if (length > 9) {
                        return new WordCellMetrics(30, 40, 18, 2);
                    }
                    return new WordCellMetrics(33, 40, 19, 2);
                case DENSE:
                    if (length > 13) {
                        return new WordCellMetrics(21, 33, 15, 1);
                    } else if (length > 10) {
                        return new WordCellMetrics(23, 34, 16, 1);
                    }
                    return new WordCellMetrics(26, 35, 17, 1);
                case ULTRA:
                    if (length > 13) {
                        return new WordCellMetrics(19, 30, 14, 1);
                    } else if (length > 10) {
                        return new WordCellMetrics(21, 31, 15, 1);
                    }
                    return new WordCellMetrics(23, 32, 16, 1);
                case MINI:
                    if (length > 13) {
                        return new WordCellMetrics(18, 26, 12, 1);
                    } else if (length > 10) {
                        return new WordCellMetrics(19, 27, 13, 1);
                    }
                    return new WordCellMetrics(22, 29, 14, 1);
                case MICRO:
                    if (length > 13) {
                        return new WordCellMetrics(15, 22, 10, 1);
                    } else if (length > 10) {
                        return new WordCellMetrics(17, 23, 11, 1);
                    }
                    return new WordCellMetrics(19, 24, 12, 1);
                default:
                    throw new IllegalArgumentException("Unknown word density: " + density);
            }
        }

        switch (density) {
            case NORMAL:
                if (length > 13) {
                    return new WordCellMetrics(22, 36, 16, 1);
                } else if (length > 11) {
                    return new WordCellMetrics(25, 38, 17, 1);
                } else if (length > 9) {
                    return new WordCellMetrics(28, 40, 18, 2);
                }
                return new WordCellMetrics(32, 40, 19, 2);
            case COMPACT:
                if (length > 13) {
                    return new WordCellMetrics(20, 30, 14, 1);
                } else if (length > 11) {
                    return new WordCellMetrics(22, 32, 15, 1);
                } else if (length > 9) {
                    return new WordCellMetrics(25, 34, 16, 1);
                }
                return new WordCellMetrics(28, 34, 17, 1);
            case DENSE:
                if (length > 13) {
                    return new WordCellMetrics(18, 28, 13, 1);
                } else if (length > 10) {
                    return new WordCellMetrics(20, 29, 14, 1);
                }
                return new WordCellMetrics(22, 30, 15, 1);
            case ULTRA:
                if (length > 13) {
                    return new WordCellMetrics(16, 25, 12, 1);
                } else if (length > 10) {
                    return new WordCellMetrics(18, 26, 13, 1);
                }
                return new WordCellMetrics(20, 27, 14, 1);
            case MINI:
                if (length > 13) {
                    return new WordCellMetrics(14, 21, 11, 1);
                } else if (length > 10) {
                    return new WordCellMetrics(16, 22, 11, 1);
                }
                return new WordCellMetrics(18, 24, 12, 1);
            case MICRO:
                if (length > 13) {
                    return new WordCellMetrics(12, 18, 10, 1);
                } else if (length > 10) {
                    return new WordCellMetrics(14, 19, 10, 1);
                }
                return new WordCellMetrics(16, 20, 11, 1);
            default:
                throw new IllegalArgumentException("Unknown word density: " + density);
        }
    }

    private View createWordGroup(
            String secret, char[] visible, int start, int end, WordDensity density,
            int availableWidth) {
        int length = end - start;
        WordCellMetrics metrics = fitWholeWord(secret.substring(start, end),
                getWordCellMetrics(length, density), availableWidth);

        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.HORIZONTAL);
        group.setGravity(Gravity.CENTER);

        for (int i = start; i < end; i++) {
            char secretChar = secret.charAt(i);
            TextView cell = new TextView(this);
            cell.setGravity(Gravity.CENTER);
            cell.setTextSize(metrics.textSp);
            cell.setTypeface(cell.getTypeface(), android.graphics.Typeface.BOLD);

            LinearLayout.LayoutParams lp;
            if (Character.isLetterOrDigit(secretChar)) {
                boolean revealCharacter = !Character.isLetter(secretChar)
                        || visible[i] != '_';
                lp = new LinearLayout.LayoutParams(
                        dp(metrics.widthDp), dp(metrics.heightDp));
                cell.setBackgroundResource(revealCharacter
                        ? R.drawable.letter_cell_revealed
                        : R.drawable.letter_cell);
                cell.setTextColor(ContextCompat.getColor(this,
                        revealCharacter
                                ? R.color.letter_revealed_text
                                : R.color.text_primary));
                cell.setText(revealCharacter ? String.valueOf(secretChar) : "");
            } else {
                lp = new LinearLayout.LayoutParams(
                        dp(PUNCTUATION_CELL_WIDTH_DP), dp(metrics.heightDp));
                cell.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
                cell.setText(String.valueOf(secretChar));
            }

            lp.setMargins(dp(metrics.spacingDp), 0, dp(metrics.spacingDp), 0);
            group.addView(cell, lp);
        }

        return group;
    }

    private void clearWordDisplay() {
        wordContainer.removeAllViews();
    }

    private void resetKeyboard() {
        for (MaterialButton button : keyboardButtons.values()) {
            styleKeyDefault(button);
            button.setAlpha(1f);
            button.setEnabled(true);
        }
    }

    private void setKeyboardEnabled(boolean enabled) {
        for (MaterialButton button : keyboardButtons.values()) {
            char letter = button.getText().charAt(0);
            boolean guessed = engine.hasGuessed(letter);

            if (enabled && !guessed) {
                button.setEnabled(true);
                button.setAlpha(1f);
            } else {
                button.setEnabled(false);
                button.setAlpha(guessed ? 1f : 0.48f);
            }
        }
    }

    private void styleKeyDefault(MaterialButton button) {
        button.setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.key_default)));
        button.setStrokeColor(ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.key_border)));
        button.setTextColor(ContextCompat.getColor(this, R.color.key_text));
    }

    private void styleKeyCorrect(MaterialButton button) {
        button.setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.key_correct)));
        button.setStrokeColor(ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.key_correct_border)));
        button.setTextColor(ContextCompat.getColor(this, R.color.key_correct_text));
        button.setAlpha(1f);
    }

    private void styleKeyWrong(MaterialButton button) {
        button.setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.key_wrong)));
        button.setStrokeColor(ColorStateList.valueOf(
                ContextCompat.getColor(this, R.color.key_wrong_border)));
        button.setTextColor(ContextCompat.getColor(this, R.color.key_wrong_text));
        button.setAlpha(1f);
    }

    private void updateGameControls(boolean playing) {
        setControlEnabled(startButton, !playing && corpusLoaded);
        setControlEnabled(stopButton, playing);
        setControlEnabled(guessButton, playing);
        setControlEnabled(preferencesButton, !playing);
    }

    private void setControlEnabled(View button, boolean enabled) {
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : 0.38f);
    }

    private void showOverflowMenu() {
        PopupMenu popup = new PopupMenu(this, overflowButton);
        popup.getMenu().add(0, MENU_HELP, 0, R.string.how_to_play);
        popup.getMenu().add(0, MENU_ABOUT, 1, R.string.about);
        popup.getMenu().add(0, MENU_EXIT, 2, R.string.exit);

        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == MENU_HELP) {
                showHelpOverlay();
                return true;
            }
            if (item.getItemId() == MENU_ABOUT) {
                showAboutOverlay();
                return true;
            }
            if (item.getItemId() == MENU_EXIT) {
                if (engine.isRunning()) {
                    showExitOverlay();
                } else {
                    finishAndRemoveTask();
                }
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void showPreferencesOverlay() {
        if (engine.isRunning()) {
            return;
        }

        View card = showOverlay(R.layout.overlay_preferences, 410, 620, false);
        if (card == null) {
            return;
        }

        RadioGroup categoryGroup = card.findViewById(R.id.categoryGroup);
        RadioGroup timeGroup = card.findViewById(R.id.timeGroup);
        RadioGroup languageGroup = card.findViewById(R.id.languageGroup);
        checkCategoryRadio(card, selectedCategory);
        checkTimeRadio(card, selectedTime);
        checkLanguageRadio(card, currentLanguagePreference());

        card.findViewById(R.id.cancelPreferencesButton)
                .setOnClickListener(v -> hideOverlay());

        card.findViewById(R.id.savePreferencesButton).setOnClickListener(v -> {
            selectedCategory = categoryFromCheckedId(categoryGroup.getCheckedRadioButtonId());
            selectedTime = timeFromCheckedId(timeGroup.getCheckedRadioButtonId());
            String selectedLanguage =
                    languageFromCheckedId(languageGroup.getCheckedRadioButtonId());
            String previousLanguage = currentLanguagePreference();

            preferences.edit()
                    .putString(PREF_CATEGORY, selectedCategory)
                    .putInt(PREF_TIME, selectedTime)
                    .apply();

            gameDuration = selectedTime;
            remainingSeconds = selectedTime;

            if (!selectedLanguage.equals(previousLanguage)) {
                // AppCompat recrea la Activity y vuelve a cargar UI + corpus
                // en el idioma elegido. No hay partida activa en Preferencias.
                applyLanguagePreference(selectedLanguage);
                return;
            }

            updatePreferenceLabels();
            clockImage.setImageResource(CLOCK_IMAGES[0]);

            hideOverlay();
            requestAdaptiveVerticalLayout();
        });
    }

    private void showHelpOverlay() {
        View card = showOverlay(R.layout.overlay_help, 420, 650, true);
        if (card != null) {
            card.findViewById(R.id.closeHelpButton)
                    .setOnClickListener(v -> hideOverlay());
        }
    }

    private void showAboutOverlay() {
        View card = showOverlay(R.layout.overlay_about, 372, 0, true);
        if (card == null) {
            return;
        }

        TextView version = card.findViewById(R.id.aboutVersion);
        version.setText(getString(R.string.about_version, getVersionName()));

        card.findViewById(R.id.privacyPolicyButton).setOnClickListener(v -> {
            View privacy = displayOverlayCard(R.layout.overlay_privacy, 420, 650);
            privacy.findViewById(R.id.closePrivacyButton).setOnClickListener(close -> hideOverlay());
        });

        card.findViewById(R.id.closeAboutButton)
                .setOnClickListener(v -> hideOverlay());
    }

    private void showExitOverlay() {
        View card = showOverlay(R.layout.overlay_exit, 360, 0, true);
        if (card == null) {
            return;
        }

        card.findViewById(R.id.cancelExitButton)
                .setOnClickListener(v -> hideOverlay());

        card.findViewById(R.id.confirmExitButton).setOnClickListener(v -> {
            overlayPaused = false;
            cancelTimer();
            hideGuessOverlay(false);
            finishAndRemoveTask();
        });
    }

    /**
     * Grow dialog typography and controls only in portrait tablets. The guess
     * and result cards are permanent views; their base sizes are remembered
     * so rotating/restoring never compounds font or button scaling.
     */
    private boolean isTabletPortraitOverlayMode() {
        return tabletMode && getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_PORTRAIT;
    }

    private void applyTabletOverlaySizing() {
        if (guessOverlayCard == null || resultCard == null) {
            return;
        }
        boolean largeGuess = guessOverlayVisible ? guessTabletDialogMode : isTabletPortraitOverlayMode();
        boolean largeResult = isTabletPortraitOverlayMode();
        setConstraintMaxWidth(guessOverlayCard, dp(largeGuess ? 480 : 356));
        setConstraintMaxWidth(resultCard, dp(largeResult ? 480 : 356));
        applyOverlayTextAndControls(guessOverlayCard, largeGuess);
        applyOverlayTextAndControls(resultCard, largeResult);

        TextView badge = guessOverlay.findViewById(R.id.guessOverlayBadge);
        setSquareViewSize(badge, dp(largeGuess ? 60 : 48));
    }

    private void applyOverlayTextAndControls(View root, boolean larger) {
        if (root instanceof TextView) {
            TextView text = (TextView) root;
            Float base = overlayBaseTextPx.get(text);
            if (base == null) {
                base = text.getTextSize();
                overlayBaseTextPx.put(text, base);
            }
            float desiredSize = base * (larger ? 1.20f : 1.0f);
            if (Math.abs(text.getTextSize() - desiredSize) > 0.25f) {
                text.setTextSize(TypedValue.COMPLEX_UNIT_PX, desiredSize);
            }

            boolean button = root instanceof MaterialButton;
            boolean radio = root instanceof android.widget.RadioButton;
            if (button || radio) {
                ViewGroup.LayoutParams params = root.getLayoutParams();
                if (params != null && params.height > 0) {
                    Integer oldHeight = overlayBaseHeightsPx.get(root);
                    if (oldHeight == null) {
                        oldHeight = params.height;
                        overlayBaseHeightsPx.put(root, oldHeight);
                    }
                    int targetHeight = larger
                            ? Math.max(oldHeight, dp(radio ? 46 : 52)) : oldHeight;
                    if (params.height != targetHeight) {
                        params.height = targetHeight;
                        root.setLayoutParams(params);
                    }
                }
            }
        }
        if (root instanceof ViewGroup) {
            ViewGroup container = (ViewGroup) root;
            for (int i = 0; i < container.getChildCount(); i++) {
                applyOverlayTextAndControls(container.getChildAt(i), larger);
            }
        }
    }

    private View showOverlay(int layoutRes, int maxWidthDp, int maxHeightDp,
                             boolean pauseGame) {
        if (overlayHost == null || overlayHost.getVisibility() == View.VISIBLE) {
            return null;
        }

        if (pauseGame) {
            pauseForOverlay();
        } else {
            overlayPaused = false;
        }

        return displayOverlayCard(layoutRes, maxWidthDp, maxHeightDp);
    }

    private View displayOverlayCard(int layoutRes, int maxWidthDp, int maxHeightDp) {
        View card = getLayoutInflater().inflate(layoutRes, overlayHost, false);

        int availableWidth = overlayHost.getWidth() > 0
                ? overlayHost.getWidth() - dp(36)
                : getResources().getDisplayMetrics().widthPixels - dp(36);
        boolean tabletDialog = isTabletPortraitOverlayMode();
        int desiredWidthDp = tabletDialog
                ? Math.min(520, Math.round(maxWidthDp * 1.24f)) : maxWidthDp;
        int width = Math.min(dp(desiredWidthDp), availableWidth);

        int height = FrameLayout.LayoutParams.WRAP_CONTENT;
        if (maxHeightDp > 0) {
            int hostHeight = overlayHost.getHeight() > 0
                    ? overlayHost.getHeight()
                    : getResources().getDisplayMetrics().heightPixels;
            int availableHeight = hostHeight - dp(tabletDialog ? 56 : 72);
            int desiredHeight = tabletDialog
                    ? Math.round(maxHeightDp * 1.13f) : maxHeightDp;
            height = Math.min(dp(desiredHeight), availableHeight);
        }

        if (tabletDialog) {
            applyOverlayTextAndControls(card, true);
        }

        FrameLayout.LayoutParams params =
                new FrameLayout.LayoutParams(width, height, Gravity.CENTER);

        overlayHost.removeAllViews();
        overlayHost.addView(card, params);
        activeOverlayCard = card;

        overlayHost.setVisibility(View.VISIBLE);
        overlayHost.bringToFront();
        overlayHost.setAlpha(0f);

        card.setScaleX(0.95f);
        card.setScaleY(0.95f);

        overlayHost.animate()
                .alpha(1f)
                .setDuration(170)
                .start();

        card.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(170)
                .setInterpolator(new DecelerateInterpolator())
                .start();

        return card;
    }

    private void hideOverlay() {
        if (overlayHost == null || overlayHost.getVisibility() != View.VISIBLE) {
            return;
        }

        View card = activeOverlayCard;
        if (card != null) {
            card.animate()
                    .scaleX(0.97f)
                    .scaleY(0.97f)
                    .setDuration(120)
                    .start();
        }

        overlayHost.animate()
                .alpha(0f)
                .setDuration(120)
                .withEndAction(() -> {
                    overlayHost.setVisibility(View.GONE);
                    overlayHost.removeAllViews();
                    overlayHost.setAlpha(1f);
                    activeOverlayCard = null;
                    resumeAfterOverlay();
                })
                .start();
    }

    private void pauseForOverlay() {
        overlayPaused = engine.isRunning() && countDownTimer != null;
        if (overlayPaused) {
            cancelTimer();
        }
    }

    private void resumeAfterOverlay() {
        if (overlayPaused && engine.isRunning() && remainingSeconds > 0) {
            overlayPaused = false;
            startTimer(remainingSeconds);
        } else {
            overlayPaused = false;
        }
    }

    private String getVersionName() {
        try {
            return getPackageManager()
                    .getPackageInfo(getPackageName(), 0)
                    .versionName;
        } catch (Exception ignored) {
            return "1.1.0-rc6.1";
        }
    }

    private String currentLanguagePreference() {
        LocaleListCompat appLocales = AppCompatDelegate.getApplicationLocales();
        if (appLocales.isEmpty()) {
            return LANGUAGE_AUTO;
        }

        Locale locale = appLocales.get(0);
        if (locale != null && LANGUAGE_ES.equals(locale.getLanguage())) {
            return LANGUAGE_ES;
        }
        return LANGUAGE_EN;
    }

    private void applyLanguagePreference(String language) {
        LocaleListCompat locales;
        if (LANGUAGE_AUTO.equals(language)) {
            locales = LocaleListCompat.getEmptyLocaleList();
        } else {
            locales = LocaleListCompat.forLanguageTags(language);
        }
        AppCompatDelegate.setApplicationLocales(locales);
    }

    private void checkLanguageRadio(View root, String language) {
        int id;
        if (LANGUAGE_ES.equals(language)) {
            id = R.id.languageSpanish;
        } else if (LANGUAGE_EN.equals(language)) {
            id = R.id.languageEnglish;
        } else {
            id = R.id.languageAutomatic;
        }
        ((RadioGroup) root.findViewById(R.id.languageGroup)).check(id);
    }

    private String languageFromCheckedId(int id) {
        if (id == R.id.languageSpanish) {
            return LANGUAGE_ES;
        }
        if (id == R.id.languageEnglish) {
            return LANGUAGE_EN;
        }
        return LANGUAGE_AUTO;
    }

    private String getEffectiveGameLocale() {
        LocaleListCompat locales =
                ConfigurationCompat.getLocales(getResources().getConfiguration());
        Locale locale = locales.isEmpty() ? Locale.getDefault() : locales.get(0);

        // Español para cualquier locale es*. El resto usa inglés,
        // que además es el fallback universal del corpus.
        if (locale != null && LANGUAGE_ES.equals(locale.getLanguage())) {
            return LANGUAGE_ES;
        }
        return LANGUAGE_EN;
    }

    private String[] getKeyboardLetters() {
        return LANGUAGE_ES.equals(getEffectiveGameLocale())
                ? LETTERS_ES
                : LETTERS_EN;
    }

    private void checkCategoryRadio(View root, String category) {
        int id;
        switch (category) {
            case "cities": id = R.id.categoryCities; break;
            case "car_brands": id = R.id.categoryCarBrands; break;
            case "rock_bands": id = R.id.categoryRockBands; break;
            case "football_teams": id = R.id.categoryFootballTeams; break;
            case "movies": id = R.id.categoryMovies; break;
            default: id = R.id.categoryCountries;
        }
        ((RadioGroup) root.findViewById(R.id.categoryGroup)).check(id);
    }

    private void checkTimeRadio(View root, int seconds) {
        int id;
        switch (seconds) {
            case 15: id = R.id.time15; break;
            case 45: id = R.id.time45; break;
            case 60: id = R.id.time60; break;
            default: id = R.id.time30;
        }
        ((RadioGroup) root.findViewById(R.id.timeGroup)).check(id);
    }

    private String categoryFromCheckedId(int id) {
        if (id == R.id.categoryCities) return "cities";
        if (id == R.id.categoryCarBrands) return "car_brands";
        if (id == R.id.categoryRockBands) return "rock_bands";
        if (id == R.id.categoryFootballTeams) return "football_teams";
        if (id == R.id.categoryMovies) return "movies";
        return "countries";
    }

    private int timeFromCheckedId(int id) {
        if (id == R.id.time15) return 15;
        if (id == R.id.time45) return 45;
        if (id == R.id.time60) return 60;
        return 30;
    }

    private void updatePreferenceLabels() {
        categoryValue.setText(categoryLabel(selectedCategory));
        timeValue.setText(String.valueOf(engine.isRunning() ? remainingSeconds : selectedTime));
    }

    private String categoryLabel(String category) {
        switch (category) {
            case "cities": return getString(R.string.category_cities);
            case "car_brands": return getString(R.string.category_car_brands);
            case "rock_bands": return getString(R.string.category_rock_bands);
            case "football_teams": return getString(R.string.category_football_teams);
            case "movies": return getString(R.string.category_movies);
            default: return getString(R.string.category_countries);
        }
    }

    private void flashWrongAnswer() {
        handler.removeCallbacksAndMessages(null);
        characterPanel.setBackgroundResource(R.drawable.bg_character_error);

        // Igual que en desktop: durante el efecto corto no se aceptan nuevas letras.
        for (MaterialButton button : keyboardButtons.values()) {
            button.setEnabled(false);
        }

        handler.postDelayed(() -> {
            restoreCharacterPanel();
            if (engine.isRunning()) {
                setKeyboardEnabled(true);
            }
        }, WRONG_FEEDBACK_MS);
    }

    private void restoreCharacterPanel() {
        if (characterPanel != null) {
            characterPanel.setBackgroundResource(R.drawable.bg_character_panel);
        }
    }

    private void playSound(int soundId, float volume) {
        if (soundPool != null && soundId != 0) {
            soundPool.play(soundId, volume, volume, 1, 0, 1f);
        }
    }

    private void requestAdaptiveVerticalLayout() {
        if (gameScroll == null || contentColumn == null) {
            return;
        }
        gameScroll.post(this::applyAdaptiveVerticalLayout);
    }

    /**
     * RC7.6: distribuir el espacio extra de tablets verticales entre la imagen,
     * el reloj y el panel de palabras. El resto permanece como en RC7.5.
     * El tamaño de estos bloques no depende de la respuesta elegida.
     */
    private void applyAdaptiveVerticalLayout() {
        int viewportHeight = gameScroll.getHeight();
        int viewportWidth = gameScroll.getWidth();
        if (viewportHeight <= 0 || viewportWidth <= 0) {
            return;
        }

        boolean wideWindow = viewportWidth >= dp(TABLET_VIEWPORT_DP);
        boolean widePortrait = wideWindow && viewportHeight > viewportWidth;
        boolean shortViewport = viewportHeight < dp(wideWindow ? 540 : COMPACT_VIEWPORT_DP);

        compactHeightMode = shortViewport;
        tabletMode = wideWindow;
        spaciousTabletPortraitMode = widePortrait && viewportHeight >= dp(860);
        tabletPortraitTypographyMode = widePortrait && viewportHeight >= dp(680);

        applyWidePortraitWidth(wideWindow, widePortrait);
        applyPortraitCardWeights(widePortrait);
        applyFlexibleSpaceWeights(spaciousTabletPortraitMode);
        applyResponsiveSideMargins(viewportWidth, wideWindow);
        applyStableHeaderAndActions(wideWindow, shortViewport);
        applyStableWordArea(wideWindow, shortViewport);
        applyStableKeyboard(wideWindow, shortViewport);
        applyStableTopArea(wideWindow, widePortrait, shortViewport,
                viewportWidth, viewportHeight);
        applyKeyboardSizeForCurrentMode();
        applyTabletOverlaySizing();

        // El viewport de palabras se recalcula tras el cambio de altura.
        if (currentWord != null) {
            wordViewport.post(() -> renderWord(wordRevealed));
        }
    }

    /** En pantallas angostas se recuperan algunos dp laterales útiles. */
    private void applyResponsiveSideMargins(int viewportWidth, boolean wideWindow) {
        int sideMargin = wideWindow
                ? getResources().getDimensionPixelSize(R.dimen.screen_side_margin)
                : dp(viewportWidth < dp(380) ? 10 : 14);
        setSideMargins(topBar, sideMargin);
        setSideMargins(contentColumn, sideMargin);
        setSideMargins(actionBar, sideMargin);
    }

    private void setSideMargins(View view, int margin) {
        ViewGroup.MarginLayoutParams params =
                (ViewGroup.MarginLayoutParams) view.getLayoutParams();
        if (params.getMarginStart() == margin && params.getMarginEnd() == margin) {
            return;
        }
        params.setMarginStart(margin);
        params.setMarginEnd(margin);
        view.setLayoutParams(params);
    }

    /**
     * Distribución vertical sin hueco central excesivo, con reserva explícita
     * para teclado y para respuestas largas. El panel tiene un alto fijo para
     * cada tamaño de ventana, y su contenido excepcionalmente largo scrollea.
     * Los espacios flexibles absorben exclusivamente el alto sobrante.
     */
    private void applyStableTopArea(boolean wideWindow, boolean widePortrait,
            boolean shortViewport, int viewportWidth, int viewportHeight) {
        int desiredCard;
        int baseHeight = getResources().getDimensionPixelSize(R.dimen.top_card_height);
        if (wideWindow) {
            if (spaciousTabletPortraitMode) {
                // Recuperar ~23% de altura respecto de RC7.4 sin agrandar
                // la tarjeta más allá de un límite útil en tablets grandes.
                desiredCard = Math.min(dp(430), Math.round(baseHeight * 1.30f));
            } else {
                desiredCard = widePortrait ? baseHeight + dp(18)
                        : (shortViewport ? Math.min(baseHeight, dp(220)) : baseHeight);
            }
        } else {
            // En teléfonos medianos: personaje y reloj protagonistas.
            int idealHeight = Math.min(dp(270), Math.max(dp(180),
                    dp(180) + Math.round(
                            Math.max(0, viewportHeight - dp(530)) * 0.50f)));

            // Si la imagen ya ocupa el ancho posible, no generar alto vacío.
            int side = viewportWidth < dp(380) ? dp(10) : dp(14);
            int contentWidth = Math.min(
                    viewportWidth - 2 * side,
                    getResources().getDimensionPixelSize(R.dimen.content_max_width));
            float characterWidth = (contentWidth - dp(12)) * (1.6875f / 2.6875f);
            int widthLimitedHeight = Math.round(
                    (characterWidth - dp(16)) * 300f / 244f + dp(16));
            desiredCard = Math.min(idealHeight, widthLimitedHeight);
        }

        // Una tablet horizontal suele disponer de mucho ancho pero menos
        // alto: privilegiar la presencia simultánea de todos los controles.
        int desiredWord;
        if (wideWindow) {
            if (widePortrait) {
                desiredWord = dp(210) + Math.max(0,
                        Math.min(dp(34), (viewportHeight - dp(680)) / 8));
            } else {
                desiredWord = viewportHeight < dp(540) ? dp(154) : dp(194);
            }
        } else if (viewportHeight < dp(470)) {
            desiredWord = dp(122);
        } else if (shortViewport) {
            desiredWord = dp(150);
        } else if (viewportHeight < dp(760)) {
            desiredWord = dp(170);
        } else {
            desiredWord = dp(184);
        }

        // Sumar alturas efectivas y márgenes para evitar que la columna se
        // desborde en un teléfono pequeño o una tablet en horizontal.
        int keyboardHeight = 3 * (getKeyboardKeyHeight() + 2 * getKeyboardMargin());
        int columnMargin = shortViewport && !wideWindow ? 6 : 8;
        int wordGap = shortViewport && !wideWindow ? 7 : 10;
        int keyboardGap = shortViewport && !wideWindow ? 6 : 8;
        int availableForCards = viewportHeight - keyboardHeight
                - dp(2 * columnMargin + wordGap + keyboardGap + 4);

        if (widePortrait) {
            // RC7.6: usar el sobrante real, no porcentajes fijos sobre toda
            // la pantalla. Se conserva aire visual arriba y debajo del teclado.
            // Se amplía primero el bloque personaje/reloj y luego el panel de
            // respuestas, para que títulos largos también ganen legibilidad.
            int breathingRoom = Math.max(dp(28),
                    Math.min(dp(70), Math.round(viewportHeight * 0.06f)));
            int extra = Math.max(0, availableForCards - desiredCard
                    - desiredWord - breathingRoom);
            int cardBonus = Math.min(dp(150), Math.round(extra * 0.70f));
            int wordBonus = Math.min(dp(90), extra - cardBonus);
            desiredCard += cardBonus;
            desiredWord += wordBonus;
        }

        // En tablets horizontales, no dejar el reloj reducido a una franja.
        int minCard = dp(wideWindow ? (widePortrait ? 140 : 150) : 105);
        int minWord = dp(108);
        int wordHeight = Math.min(desiredWord,
                Math.max(minWord, availableForCards - minCard));
        int cardHeight = Math.min(desiredCard,
                Math.max(minCard, availableForCards - wordHeight));

        // Para viewports inusualmente bajos, reducir primero el panel antes
        // de comprometer el reloj y el personaje. En el panel queda scroll.
        if (cardHeight + wordHeight > availableForCards) {
            cardHeight = Math.max(dp(95), availableForCards - minWord);
            wordHeight = Math.max(dp(85), availableForCards - cardHeight);
        }
        setTopCardHeight(cardHeight);
        setViewHeight(wordCard, wordHeight);

        int panelMargin = wideWindow ? dp(9) : dp(8);
        ViewGroup.MarginLayoutParams panelParams =
                (ViewGroup.MarginLayoutParams) characterPanel.getLayoutParams();
        if (panelParams.leftMargin != panelMargin || panelParams.topMargin != panelMargin) {
            panelParams.setMargins(panelMargin, panelMargin, panelMargin, panelMargin);
            characterPanel.setLayoutParams(panelParams);
        }

        // En tablet vertical el ancho extra de la tarjeta y estos márgenes
        // permiten que el gráfico del reloj (no sólo su contenedor) crezca.
        clockContent.setPadding(
                dp(widePortrait ? 6 : (wideWindow ? 10 : 8)),
                dp(widePortrait ? 12 : (wideWindow ? 16 : 14)),
                dp(widePortrait ? 6 : (wideWindow ? 10 : 8)),
                dp(widePortrait ? 12 : (wideWindow ? 14 : 12)));
        int clockInset = dp(widePortrait ? 1 : 2);
        clockImage.setPadding(clockInset, clockInset, clockInset, clockInset);
        // RC7.10: less visually dominant clock in tablet portrait.
        // Seconds stay at their successful RC7.9 size.
        float clockScale = widePortrait ? 0.80f : 1.0f;
        clockImage.setScaleX(clockScale);
        clockImage.setScaleY(clockScale);
        // RC7.9: dar más protagonismo al contador (+~14%) sin alterar
        // las tarjetas ni los tamaños en teléfonos o tablets horizontales.
        timeValue.setTextSize(widePortrait ? (spaciousTabletPortraitMode ? 41f : 33f)
                : (wideWindow ? 27f
                : (!shortViewport && cardHeight >= dp(240) ? 27f : 24f)));
    }

    private void applyStableWordArea(boolean wideWindow, boolean shortViewport) {
        ViewGroup.MarginLayoutParams columnParams =
                (ViewGroup.MarginLayoutParams) contentColumn.getLayoutParams();
        columnParams.topMargin = dp(shortViewport && !wideWindow ? 6 : 8);
        columnParams.bottomMargin = dp(shortViewport && !wideWindow ? 6 : 8);
        contentColumn.setLayoutParams(columnParams);

        ViewGroup.MarginLayoutParams wordCardParams =
                (ViewGroup.MarginLayoutParams) wordCard.getLayoutParams();
        wordCardParams.topMargin = dp(shortViewport && !wideWindow ? 7 : 10);
        wordCard.setLayoutParams(wordCardParams);

        wordContent.setPadding(
                dp(wideWindow ? 14 : 12),
                dp(shortViewport && !wideWindow ? 5 : 7),
                dp(wideWindow ? 14 : 12),
                dp(shortViewport && !wideWindow ? 5 : 7));

        // Category/status typography is device-driven, never title-driven.
        categoryLabel.setTextSize(tabletPortraitTypographyMode ? 15f : 10f);
        categoryValue.setTextSize(tabletPortraitTypographyMode ? 27f
                : (wideWindow ? 20f : 18f));
        readyMessage.setTextSize(tabletPortraitTypographyMode ? 18f
                : (wideWindow ? 14f : 13f));

        ViewGroup.MarginLayoutParams readyParams =
                (ViewGroup.MarginLayoutParams) readyMessage.getLayoutParams();
        readyParams.topMargin = dp(4);
        readyMessage.setLayoutParams(readyParams);

        ViewGroup.MarginLayoutParams wordViewportParams =
                (ViewGroup.MarginLayoutParams) wordViewport.getLayoutParams();
        wordViewportParams.topMargin = dp(3);
        wordViewport.setLayoutParams(wordViewportParams);
        wordContainer.setMinimumHeight(0);
        wordContainer.setPadding(0, dp(2), 0, dp(2));
    }

    private void applyStableKeyboard(boolean wideWindow, boolean shortViewport) {
        ViewGroup.MarginLayoutParams keyboardParams =
                (ViewGroup.MarginLayoutParams) keyboardGrid.getLayoutParams();
        keyboardParams.topMargin = dp(shortViewport && !wideWindow ? 6 : 8);
        keyboardGrid.setLayoutParams(keyboardParams);
        applyKeyboardSizeForCurrentMode();
    }

    private void applyStableHeaderAndActions(boolean wideWindow, boolean shortViewport) {
        int headerHeight = wideWindow ? dp(58) : dp(52);
        setViewHeight(topBar, headerHeight);
        titleView.setTextSize(tabletPortraitTypographyMode ? 29f
                : (wideWindow ? 23f : 21f));
        timeLabel.setTextSize(tabletPortraitTypographyMode ? 20f : 11f);

        int headerButtonSize = wideWindow ? dp(50) : dp(48);
        setSquareViewSize(preferencesButton, headerButtonSize);
        setSquareViewSize(overflowButton, headerButtonSize);

        ViewGroup.MarginLayoutParams actionParams =
                (ViewGroup.MarginLayoutParams) actionBar.getLayoutParams();
        actionParams.height = wideWindow ? dp(62) : dp(shortViewport ? 52 : 56);
        actionParams.bottomMargin = dp(6);
        actionBar.setLayoutParams(actionParams);

        int buttonHeight = wideWindow ? dp(50) : dp(shortViewport ? 46 : 48);
        setViewHeight(startButton, buttonHeight);
        setViewHeight(stopButton, buttonHeight);
        setViewHeight(guessButton, buttonHeight);

        // Autosizing depends only on phone width/height class. It is not tied
        // to the current word and therefore cannot cause visible jumps.
        if (!wideWindow) {
            configureCompactActionButton(startButton, 9f, 12f, dp(16), 0.82f);
            configureCompactActionButton(stopButton, 9f, 12f, dp(16), 1.00f);
            configureCompactActionButton(guessButton, 9f, 12f, dp(17), 1.22f);
            setActionButtonMarginsCompact();
        } else {
            float actionTextSp = tabletPortraitTypographyMode ? 17f : 13f;
            resetActionButtonAutoSize(startButton, actionTextSp);
            resetActionButtonAutoSize(stopButton, actionTextSp);
            resetActionButtonAutoSize(guessButton, actionTextSp);
            int actionIcon = dp(tabletPortraitTypographyMode ? 23 : 20);
            startButton.setIconSize(actionIcon);
            stopButton.setIconSize(actionIcon);
            guessButton.setIconSize(actionIcon);
            restoreActionButtonWeightsAndMargins();
        }
    }

    private int getKeyboardKeyHeight() {
        if (tabletMode) {
            int base = getResources().getDimensionPixelSize(R.dimen.keyboard_key_height);
            // Sólo modo tablet vertical amplia: ~18-20% más altura.
            return spaciousTabletPortraitMode ? base + dp(10) : base;
        }
        return compactHeightMode ? dp(36) : dp(42);
    }

    private int getKeyboardMargin() {
        if (tabletMode) {
            return dp(spaciousTabletPortraitMode ? 3 : 2);
        }
        return dp(compactHeightMode ? 1 : 2);
    }

    private float getKeyboardTextSize() {
        if (tabletMode) {
            return tabletPortraitTypographyMode ? 21f
                    : (spaciousTabletPortraitMode ? 19f : 17f);
        }
        return compactHeightMode ? 14f : 15f;
    }

    private void applyKeyboardSizeForCurrentMode() {
        int keyHeight = getKeyboardKeyHeight();
        int margin = getKeyboardMargin();
        float textSize = getKeyboardTextSize();
        int visualColumns = getKeyboardVisualColumns();

        keyboardGrid.setColumnCount(visualColumns * 2);
        String[] letters = getKeyboardLetters();

        for (int i = 0; i < letters.length; i++) {
            MaterialButton button = keyboardButtons.get(letters[i].charAt(0));
            if (button == null) {
                continue;
            }
            GridLayout.LayoutParams params = createKeyboardLayoutParams(
                    i, letters.length, visualColumns, keyHeight, margin);
            button.setLayoutParams(params);
            button.setTextSize(textSize);
        }
    }

    private void configureCompactActionButton(
            MaterialButton button,
            float minSp,
            float maxSp,
            int iconSize,
            float weight) {
        TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                button,
                Math.round(minSp),
                Math.round(maxSp),
                1,
                TypedValue.COMPLEX_UNIT_SP);
        button.setIconSize(iconSize);
        button.setIconPadding(dp(1));
        button.setPadding(dp(2), 0, dp(2), 0);

        LinearLayout.LayoutParams params =
                (LinearLayout.LayoutParams) button.getLayoutParams();
        params.weight = weight;
        button.setLayoutParams(params);
    }

    private void resetActionButtonAutoSize(MaterialButton button, float textSizeSp) {
        TextViewCompat.setAutoSizeTextTypeWithDefaults(
                button, TextViewCompat.AUTO_SIZE_TEXT_TYPE_NONE);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp);
    }

    private void setActionButtonMarginsCompact() {
        LinearLayout.LayoutParams startParams =
                (LinearLayout.LayoutParams) startButton.getLayoutParams();
        startParams.setMarginEnd(dp(2));
        startButton.setLayoutParams(startParams);

        LinearLayout.LayoutParams stopParams =
                (LinearLayout.LayoutParams) stopButton.getLayoutParams();
        stopParams.setMarginStart(dp(2));
        stopParams.setMarginEnd(dp(2));
        stopButton.setLayoutParams(stopParams);

        LinearLayout.LayoutParams guessParams =
                (LinearLayout.LayoutParams) guessButton.getLayoutParams();
        guessParams.setMarginStart(dp(2));
        guessButton.setLayoutParams(guessParams);
    }

    private void restoreActionButtonWeightsAndMargins() {
        LinearLayout.LayoutParams startParams =
                (LinearLayout.LayoutParams) startButton.getLayoutParams();
        startParams.weight = 0.90f;
        startParams.setMarginEnd(dp(4));
        startButton.setLayoutParams(startParams);

        LinearLayout.LayoutParams stopParams =
                (LinearLayout.LayoutParams) stopButton.getLayoutParams();
        stopParams.weight = 1.00f;
        stopParams.setMarginStart(dp(4));
        stopParams.setMarginEnd(dp(4));
        stopButton.setLayoutParams(stopParams);

        LinearLayout.LayoutParams guessParams =
                (LinearLayout.LayoutParams) guessButton.getLayoutParams();
        guessParams.weight = 1.15f;
        guessParams.setMarginStart(dp(4));
        guessButton.setLayoutParams(guessParams);
    }

    private void applyWidePortraitWidth(boolean wideWindow, boolean widePortrait) {
        int resourceMaxWidth =
                getResources().getDimensionPixelSize(R.dimen.content_max_width);
        int targetMaxWidth = resourceMaxWidth;

        if (wideWindow && widePortrait) {
            int viewportWidth = gameScroll.getWidth();
            // RC7.5: aprovechar un poco más el ancho en tablet vertical,
            // sin tocar el ancho de tablets horizontales ni teléfonos.
            float fraction = spaciousTabletPortraitMode ? 0.90f : 0.84f;
            int maxWidth = spaciousTabletPortraitMode ? dp(820) : dp(760);
            int proportionalWidth = Math.round(viewportWidth * fraction);
            targetMaxWidth = Math.min(proportionalWidth, maxWidth);
            targetMaxWidth = Math.max(targetMaxWidth, resourceMaxWidth);
        }

        setConstraintMaxWidth(contentColumn, targetMaxWidth);
        setConstraintMaxWidth(topBar, targetMaxWidth);
        setConstraintMaxWidth(actionBar, targetMaxWidth);
    }

    /**
     * El reloj estaba limitado por el ancho de su tarjeta: hacerlo sólo más
     * alto no agranda la imagen. En tablet vertical se le asigna un poco más
     * de ancho; en el resto se restauran exactamente los pesos de RC7.5.
     */
    private void applyPortraitCardWeights(boolean tabletPortrait) {
        LinearLayout.LayoutParams characterParams =
                (LinearLayout.LayoutParams) characterCard.getLayoutParams();
        LinearLayout.LayoutParams clockParams =
                (LinearLayout.LayoutParams) clockCard.getLayoutParams();
        float characterWeight = tabletPortrait ? 1.50f : 1.6875f;
        float clockWeight = tabletPortrait ? 1.10f : 1.0f;
        if (Math.abs(characterParams.weight - characterWeight) > 0.001f) {
            characterParams.weight = characterWeight;
            characterCard.setLayoutParams(characterParams);
        }
        if (Math.abs(clockParams.weight - clockWeight) > 0.001f) {
            clockParams.weight = clockWeight;
            clockCard.setLayoutParams(clockParams);
        }
    }

    /** Repartir el espacio libre fuera del panel de palabras. */
    private void applyFlexibleSpaceWeights(boolean roomyPortrait) {
        setFlexibleSpaceWeight(topFlexibleSpace, roomyPortrait ? 0.50f : 0.55f);
        setFlexibleSpaceWeight(bottomFlexibleSpace, roomyPortrait ? 0.50f : 0.45f);
    }

    private void setFlexibleSpaceWeight(View space, float weight) {
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) space.getLayoutParams();
        if (Math.abs(params.weight - weight) < 0.001f) {
            return;
        }
        params.weight = weight;
        space.setLayoutParams(params);
    }

    private void setConstraintMaxWidth(View view, int widthPx) {
        ViewGroup.LayoutParams rawParams = view.getLayoutParams();
        if (!(rawParams instanceof ConstraintLayout.LayoutParams)) {
            return;
        }
        ConstraintLayout.LayoutParams params =
                (ConstraintLayout.LayoutParams) rawParams;
        if (params.matchConstraintMaxWidth == widthPx) {
            return;
        }
        params.matchConstraintMaxWidth = widthPx;
        view.setLayoutParams(params);
    }

    private void setViewHeight(View view, int height) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params.height == height) {
            return;
        }
        params.height = height;
        view.setLayoutParams(params);
    }

    private void setSquareViewSize(View view, int size) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params.width == size && params.height == size) {
            return;
        }
        params.width = size;
        params.height = size;
        view.setLayoutParams(params);
    }

    private void setTopCardHeight(int height) {
        setViewHeight(characterCard, height);
        setViewHeight(clockCard, height);
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this,
                new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (overlayHost != null
                        && overlayHost.getVisibility() == View.VISIBLE) {
                    hideOverlay();
                    return;
                }

                if (guessOverlayVisible) {
                    hideGuessOverlay(true);
                    return;
                }

                if (resultOverlay != null
                        && resultOverlay.getVisibility() == View.VISIBLE) {
                    hideResultOverlayImmediate();
                    return;
                }

                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
            }
        });
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (engine.isRunning() && countDownTimer != null) {
            cancelTimer();
            lifecyclePaused = true;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (lifecyclePaused && engine.isRunning()
                && !guessOverlayVisible
                && (overlayHost == null || overlayHost.getVisibility() != View.VISIBLE)
                && remainingSeconds > 0) {
            lifecyclePaused = false;
            startTimer(remainingSeconds);
        }
    }

    @Override
    protected void onDestroy() {
        cancelTimer();
        hideGuessOverlay(false);
        handler.removeCallbacksAndMessages(null);
        if (overlayHost != null) {
            overlayHost.removeAllViews();
        }
        if (soundPool != null) {
            soundPool.release();
            soundPool = null;
        }
        super.onDestroy();
    }

    private enum ResultType {
        VICTORY,
        DEFEAT,
        WRONG_GUESS,
        TIMEOUT
    }
}
