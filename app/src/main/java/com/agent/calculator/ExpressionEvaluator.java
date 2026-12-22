package com.agent.calculator;

/** Small recursive-descent arithmetic parser: +, -, *, /, parentheses and percent. */
final class ExpressionEvaluator {
    private final String input;
    private int pos;

    private ExpressionEvaluator(String input) { this.input = input; }

    static double evaluate(String expression) {
        ExpressionEvaluator parser = new ExpressionEvaluator(expression);
        double value = parser.expression();
        parser.spaces();
        if (parser.pos != parser.input.length()) throw new IllegalArgumentException("Unexpected character");
        if (!Double.isFinite(value)) throw new ArithmeticException("Invalid result");
        return value;
    }

    private double expression() {
        double value = term();
        while (true) {
            spaces();
            if (take('+')) value += term();
            else if (take('-')) value -= term();
            else return value;
        }
    }

    private double term() {
        double value = factor();
        while (true) {
            spaces();
            if (take('*') || take('×')) value *= factor();
            else if (take('/') || take('÷')) {
                double divisor = factor();
                if (divisor == 0.0) throw new ArithmeticException("Division by zero");
                value /= divisor;
            } else return value;
        }
    }

    private double factor() {
        spaces();
        if (take('+')) return factor();
        if (take('-')) return -factor();

        double value;
        if (take('(')) {
            value = expression();
            spaces();
            if (!take(')')) throw new IllegalArgumentException("Missing )");
        } else {
            value = number();
        }

        spaces();
        if (take('%')) value /= 100.0;
        return value;
    }

    private double number() {
        spaces();
        int start = pos;
        boolean dot = false;
        while (pos < input.length()) {
            char c = input.charAt(pos);
            if (Character.isDigit(c)) pos++;
            else if (c == '.' || c == ',') {
                if (dot) break;
                dot = true;
                pos++;
            } else break;
        }
        if (start == pos) throw new IllegalArgumentException("Number expected");
        return Double.parseDouble(input.substring(start, pos).replace(',', '.'));
    }

    private void spaces() {
        while (pos < input.length() && Character.isWhitespace(input.charAt(pos))) pos++;
    }

    private boolean take(char c) {
        if (pos < input.length() && input.charAt(pos) == c) { pos++; return true; }
        return false;
    }
}
