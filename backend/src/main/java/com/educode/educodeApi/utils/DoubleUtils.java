package com.educode.educodeApi.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class DoubleUtils {
    private DoubleUtils() {}

    public static String format(double value, int precision) {
        if (precision < 0) throw new IllegalArgumentException("precision must be >= 0");

        BigDecimal bd = new BigDecimal(Double.toString(value))
                .setScale(precision, RoundingMode.HALF_UP)
                .stripTrailingZeros();

        String result = bd.toPlainString();

        if ("-0".equals(result) || "-0.0".equals(result)) return "0";

        return result;
    }
}

