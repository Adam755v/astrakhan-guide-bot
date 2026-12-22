package com.agent.calculator;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.math.BigDecimal;

public final class MainActivity extends Activity {
    private static final int BG = Color.rgb(15, 18, 22);
    private static final int PANEL = Color.rgb(28, 33, 39);
    private static final int ACCENT = Color.rgb(64, 210, 137);
    private static final int TEXT = Color.rgb(241, 245, 248);
    private static final int MUTED = Color.rgb(145, 157, 168);

    private final StringBuilder expression = new StringBuilder();
    private TextView expressionView;
    private TextView resultView;
    private boolean justEvaluated;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(14));
        root.setBackgroundColor(BG);

        TextView title = new TextView(this);
        title.setText("CALCULATOR");
        title.setTextColor(ACCENT);
        title.setTextSize(13);
        title.setLetterSpacing(0.16f);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        root.addView(title, new LinearLayout.LayoutParams(-1, dp(36)));

        LinearLayout display = new LinearLayout(this);
        display.setOrientation(LinearLayout.VERTICAL);
        display.setGravity(Gravity.BOTTOM | Gravity.END);
        display.setPadding(dp(8), dp(12), dp(8), dp(22));
        root.addView(display, new LinearLayout.LayoutParams(-1, 0, 1f));

        expressionView = new TextView(this);
        expressionView.setTextColor(TEXT);
        expressionView.setTextSize(38);
        expressionView.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        expressionView.setSingleLine(true);
        expressionView.setSelected(true);
        display.addView(expressionView, new LinearLayout.LayoutParams(-1, dp(64)));

        resultView = new TextView(this);
        resultView.setTextColor(ACCENT);
        resultView.setTextSize(22);
        resultView.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        display.addView(resultView, new LinearLayout.LayoutParams(-1, dp(42)));

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(4);
        grid.setRowCount(5);
        String[][] keys = {
            {"AC", "DEL", "%", "÷"},
            {"7", "8", "9", "×"},
            {"4", "5", "6", "−"},
            {"1", "2", "3", "+"},
            {"±", "0", ".", "="}
        };
        for (int row = 0; row < keys.length; row++) {
            for (int col = 0; col < keys[row].length; col++) {
                String key = keys[row][col];
                Button button = new Button(this);
                button.setText(key);
                button.setTextSize(21);
                button.setAllCaps(false);
                button.setTypeface(Typeface.DEFAULT, Typeface.MEDIUM);
                button.setTextColor("=".equals(key) ? BG : ("AC".equals(key) || "DEL".equals(key) || isOperator(key) ? ACCENT : TEXT));
                button.setBackground(background("=".equals(key) ? ACCENT : PANEL, dp(18)));
                button.setPadding(0, 0, 0, 0);
                button.setOnClickListener(v -> onKey(key));
                GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(row, 1f), GridLayout.spec(col, 1f));
                lp.width = 0;
                lp.height = 0;
                lp.setMargins(dp(5), dp(5), dp(5), dp(5));
                grid.addView(button, lp);
            }
        }
        root.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1.65f));
        setContentView(root);
        refresh();
    }

    private void onKey(String key) {
        switch (key) {
            case "AC":
                expression.setLength(0);
                justEvaluated = false;
                break;
            case "DEL":
                if (expression.length() > 0) expression.deleteCharAt(expression.length() - 1);
                justEvaluated = false;
                break;
            case "=":
                calculate();
                return;
            case "±":
                toggleSign();
                break;
            case "÷": case "×": case "−": case "+":
                if (justEvaluated) justEvaluated = false;
                appendOperator(key.equals("÷") ? "/" : key.equals("×") ? "*" : key.equals("−") ? "-" : "+");
                break;
            case "%":
                if (expression.length() > 0 && Character.isDigit(expression.charAt(expression.length() - 1)))
                    expression.append('%');
                justEvaluated = false;
                break;
            case ".":
                if (justEvaluated) { expression.setLength(0); justEvaluated = false; }
                if (!hasDecimalInCurrentNumber()) expression.append(expression.length() == 0 || endsWithOperator() ? "0." : ".");
                break;
            default:
                if (justEvaluated) { expression.setLength(0); justEvaluated = false; }
                expression.append(key);
                break;
        }
        refresh();
    }

    private void appendOperator(String op) {
        if (expression.length() == 0) {
            if ("-".equals(op)) expression.append(op);
            return;
        }
        char last = expression.charAt(expression.length() - 1);
        if ("+-*/".indexOf(last) >= 0) expression.setCharAt(expression.length() - 1, op.charAt(0));
        else expression.append(op);
    }

    private void toggleSign() {
        if (expression.length() == 0) return;
        int start = expression.length();
        while (start > 0) {
            char c = expression.charAt(start - 1);
            if (Character.isDigit(c) || c == '.') start--;
            else break;
        }
        if (start == expression.length()) return;
        if (start > 0 && expression.charAt(start - 1) == '-' &&
            (start - 1 == 0 || "+-*/(".indexOf(expression.charAt(start - 2)) >= 0)) {
            expression.deleteCharAt(start - 1);
        } else {
            expression.insert(start, '-');
        }
        justEvaluated = false;
    }

    private boolean hasDecimalInCurrentNumber() {
        for (int i = expression.length() - 1; i >= 0; i--) {
            char c = expression.charAt(i);
            if (c == '.') return true;
            if ("+-*/()%".indexOf(c) >= 0) return false;
        }
        return false;
    }

    private boolean endsWithOperator() {
        char c = expression.charAt(expression.length() - 1);
        return "+-*/(".indexOf(c) >= 0;
    }

    private void calculate() {
        if (expression.length() == 0) return;
        try {
            double value = ExpressionEvaluator.evaluate(expression.toString());
            String formatted = format(value);
            expression.setLength(0);
            expression.append(formatted);
            expressionView.setText(formatted);
            resultView.setText("");
            justEvaluated = true;
        } catch (RuntimeException ex) {
            resultView.setText("Invalid expression");
            justEvaluated = false;
        }
    }

    private void refresh() {
        expressionView.setText(expression.length() == 0 ? "0" : expression.toString().replace('*', '×').replace('/', '÷').replace('-', '−'));
        if (expression.length() == 0) {
            resultView.setText("");
            return;
        }
        try {
            resultView.setText(format(ExpressionEvaluator.evaluate(expression.toString())));
        } catch (RuntimeException ex) {
            resultView.setText("");
        }
    }

    private String format(double value) {
        if (Math.abs(value) < 1e-10) value = 0;
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    private boolean isOperator(String key) {
        return "+−×÷=".contains(key);
    }

    private GradientDrawable background(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        return drawable;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
