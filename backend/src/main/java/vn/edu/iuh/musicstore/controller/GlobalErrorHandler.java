package vn.edu.iuh.musicstore.controller;

import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;

@RestControllerAdvice
public class GlobalErrorHandler {
    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    ResponseEntity<?> tooLarge() {
        return ResponseEntity.status(413).body(Map.of("error", "Ảnh quá lớn, vui lòng chọn ảnh tối đa 1 MB"));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<?> response(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("error", ex.getReason() == null ? "Lỗi xử lý" : ex.getReason()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<?> validation(MethodArgumentNotValidException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getBindingResult().getFieldErrors().stream().map(e -> e.getField()
            + ": " + e.getDefaultMessage()).findFirst().orElse("Dữ liệu không hợp lệ")));
    }

    @ExceptionHandler({
        ConstraintViolationException.class, DataIntegrityViolationException.class
    })
    ResponseEntity<?> database(Exception ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "Dữ liệu không hợp lệ hoặc đã tồn tại; hãy kiểm tra thông tin."));
    }
}
