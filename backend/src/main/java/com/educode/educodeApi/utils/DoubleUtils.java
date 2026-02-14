package com.educode.educodeApi.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class DoubleUtils {
    private DoubleUtils() {}

    /**
     * Форматирует число: округляет до precision знаков после запятой (HALF_UP)
     * и возвращает строку без лишних нулей.
     *
     * Примеры:
     * format(5.0, 2) -> "5"
     * format(5.124, 2) -> "5.12"
     * format(5.50004, 2) -> "5.5"
     *
     * @param value число
     * @param precision число знаков после запятой (>= 0)
     * @return строковое представление
     */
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

