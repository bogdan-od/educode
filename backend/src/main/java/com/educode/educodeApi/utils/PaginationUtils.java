package com.educode.educodeApi.utils;

import com.educode.educodeApi.exceptions.BadRequestError;

public class PaginationUtils {
    public static int validatePage(Integer page) {
        if (page == null || page > 500 || page < 0) throw new BadRequestError("Невірне значення сторінки");
        return page <= 0 ? 0 : page - 1;
    }
}
