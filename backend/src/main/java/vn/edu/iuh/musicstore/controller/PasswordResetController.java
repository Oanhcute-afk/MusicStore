package vn.edu.iuh.musicstore.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.iuh.musicstore.service.PasswordResetService;
import java.util.Map;

@RestController
@RequestMapping("/api/auth/password-reset")
public class PasswordResetController {
    private final PasswordResetService service;
    public PasswordResetController(PasswordResetService service) {
        this.service = service;
    }

    public record RequestOtp(@NotBlank @Email @Size(max = 150) String email) {}

    public record VerifyOtp(@NotBlank @Email @Size(max = 150) String email,
    @NotBlank @Pattern(regexp = "[0-9]{6}") String otp) {}

    public record ResetPassword(@NotBlank @Email @Size(max = 150) String email,
    @NotBlank String resetToken,
    @NotBlank @Size(min = 8, max = 72) String newPassword) {}

    @PostMapping("/request")
    public Map<String, String> request(@Valid @RequestBody RequestOtp body) {
        service.request(body.email());
        return Map.of("message", "Nếu email đã đăng ký và được phép sử dụng, MusicStore sẽ gửi mã OTP. Vui lòng kiểm tra cả thư rác.");
    }

    @PostMapping("/verify")
    public Map<String, String> verify(@Valid @RequestBody VerifyOtp body) {
        return Map.of("resetToken", service.verify(body.email(), body.otp()));
    }

    @PostMapping("/confirm")
    public Map<String, String> confirm(@Valid @RequestBody ResetPassword body) {
        service.confirm(body.email(), body.resetToken(), body.newPassword());
        return Map.of("message", "Đặt lại mật khẩu thành công. Vui lòng đăng nhập bằng mật khẩu mới.");
    }
}
