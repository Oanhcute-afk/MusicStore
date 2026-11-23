package vn.edu.iuh.musicstore.dto;

import jakarta.validation.constraints.*;

public record RegisterRequest(@NotBlank String username, @Email @NotBlank String email,
                              @Size(min = 8, max = 72) @NotBlank String password,
                              @NotBlank String fullName, @Pattern(regexp = "^(?:|0[35789][0-9]{8}|\\+84[35789][0-9]{8})$", message = "Số điện thoại phải có 10 số hợp lệ hoặc bắt đầu +84") String phone) {}