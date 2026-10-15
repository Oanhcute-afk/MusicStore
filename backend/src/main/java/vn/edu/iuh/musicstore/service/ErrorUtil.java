package vn.edu.iuh.musicstore.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class ErrorUtil {
    private ErrorUtil() {}

    public static ResponseStatusException bad(String text) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, text);
    }

    public static ResponseStatusException notFound(String text) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, text);
    }

    public static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Không có quyền");
    }
}
