package vn.edu.iuh.musicstore.dto;

import jakarta.validation.constraints.*;

public record RegisterRequest(@NotBlank @Size(max = 60, message = "tối đa 60 ký tự") String username,
                              @Email @NotBlank @Size(max = 150, message = "tối đa 150 ký tự") String email,
                              @Size(min = 8, max = 72) @NotBlank String password,
                              @NotBlank @Size(max = 150, message = "tối đa 150 ký tự") String fullName, @Pattern(regexp = "^(?:|0[35789][0-9]{8}|\\+84[35789][0-9]{8})$", message = "Số điện thoại phải có 10 số hợp lệ hoặc bắt đầu +84") String phone) {}
