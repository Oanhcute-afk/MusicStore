package vn.edu.iuh.musicstore.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.iuh.musicstore.model.PasswordResetOtp;
import vn.edu.iuh.musicstore.model.User;
import vn.edu.iuh.musicstore.repository.PasswordResetOtpRepository;
import vn.edu.iuh.musicstore.repository.UserRepository;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Ba bước: gửi OTP bằng email -> kiểm tra OTP -> đặt mật khẩu mới.
 * Bảng password_reset_otps lưu HMAC, không lưu OTP/token thật.
 */
@Service
public class PasswordResetService {
    private static final int OTP_LIFETIME_MIN = 10;
    private static final int RESET_TOKEN_LIFETIME_MIN = 5;
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int MAX_REQUESTS_PER_HOUR = 5;
    private static final String INVALID_OTP = "OTP không chính xác, đã hết hạn hoặc đã vượt số lần nhập.";
    private final UserRepository users;
    private final PasswordResetOtpRepository resets;
    private final EntityManager entityManager;
    private final JavaMailSender mail;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom random = new SecureRandom();
    private final String pepper;
    private final String mailFrom;
    private final boolean mailEnabled;
    public PasswordResetService(UserRepository users,
        PasswordResetOtpRepository resets,
        EntityManager entityManager,
        JavaMailSender mail,
        PasswordEncoder passwordEncoder,
    @Value("${app.password-reset.pepper:${app.jwt.secret}}") String pepper,
    @Value("${app.mail.from:${spring.mail.username:}}") String mailFrom,
    @Value("${app.mail-enabled:false}") boolean mailEnabled) {
        this.users = users;
        this.resets = resets;
        this.entityManager = entityManager;
        this.mail = mail;
        this.passwordEncoder = passwordEncoder;
        this.pepper = pepper;
        this.mailFrom = mailFrom;
        this.mailEnabled = mailEnabled;
    }

    @Transactional
    public void request(String email) {
        if (!mailEnabled || mailFrom == null || mailFrom.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Chức năng gửi email chưa được cấu hình. Vui lòng liên hệ quản trị viên.");
        }
        Optional<User> userOpt = users.findByEmail(email.trim());
        if (userOpt.isEmpty() || !Boolean.TRUE.equals(userOpt.get().getIsActive())) {
            return;
            // Không tiết lộ email này có đăng ký hay không.
        }
        User user = userOpt.get();
        entityManager.lock(user, LockModeType.PESSIMISTIC_WRITE);
        LocalDateTime now = LocalDateTime.now();
        PasswordResetOtp reset = resets.findById(user.getId()).orElseGet(() -> {
            PasswordResetOtp created = new PasswordResetOtp();
            created.setUserId(user.getId());
            created.setWindowStartedAt(now);
            created.setSentInWindow(0);
            return created;
        });
        if (reset.getWindowStartedAt() == null || !now.isBefore(reset.getWindowStartedAt().plusHours(1))) {
            reset.setWindowStartedAt(now);
            reset.setSentInWindow(0);
        }
        // Giới hạn gửi theo tài khoản; không tiết lộ lý do bị bỏ qua.
        if (reset.getSentInWindow() >= MAX_REQUESTS_PER_HOUR || (reset.getRequestedAt() != null && now.isBefore(reset.getRequestedAt()
            .plusSeconds(60)))) {
            return;
        }
        String otp = String.format("%06d", random.nextInt(1_000_000));
        reset.setOtpHash(hmac(otp));
        reset.setRequestedAt(now);
        reset.setExpiresAt(now.plusMinutes(OTP_LIFETIME_MIN));
        reset.setFailedAttempts(0);
        reset.setSentInWindow(reset.getSentInWindow() + 1);
        reset.setResetTokenHash(null);
        reset.setResetTokenExpiresAt(null);
        resets.saveAndFlush(reset);
        // Gửi đồng bộ để không thông báo thành công giả khi SMTP bị lỗi.
        try {
            sendEmail(user.getEmail(), otp);
        } catch (MailException | MessagingException ex) {
            // Spring transaction sẽ rollback mã OTP vừa tạo nếu gửi mail thất bại.
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "MusicStore chưa gửi được email. Vui lòng kiểm tra SMTP hoặc thử lại sau.");
        }
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public String verify(String email, String otp) {
        User user = users.findByEmail(email.trim()).orElseThrow(() -> invalidOtp());
        entityManager.lock(user, LockModeType.PESSIMISTIC_WRITE);
        PasswordResetOtp reset = resets.findById(user.getId()).orElseThrow(() -> invalidOtp());
        LocalDateTime now = LocalDateTime.now();
        int attempts = reset.getFailedAttempts() == null ? 0 : reset.getFailedAttempts();
        if (reset.getOtpHash() == null || reset.getExpiresAt() == null || !now.isBefore(reset.getExpiresAt())
            || attempts >= MAX_FAILED_ATTEMPTS) {
            throw invalidOtp();
        }
        if (!sameHash(reset.getOtpHash(), hmac(otp))) {
            reset.setFailedAttempts(attempts + 1);
            resets.save(reset);
            // persisted despite 400, because noRollbackFor.
            throw invalidOtp();
        }
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String resetToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        reset.setOtpHash(null);
        // OTP dùng một lần.
        reset.setResetTokenHash(hmac(resetToken));
        reset.setResetTokenExpiresAt(now.plusMinutes(RESET_TOKEN_LIFETIME_MIN));
        resets.save(reset);
        return resetToken;
    }

    @Transactional
    public void confirm(String email, String resetToken, String newPassword) {
        if (newPassword == null || newPassword.length() < 8 || newPassword.length() > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mật khẩu phải có từ 8 đến 72 ký tự.");
        }
        User user = users.findByEmail(email.trim()).orElseThrow(() -> invalidToken());
        entityManager.lock(user, LockModeType.PESSIMISTIC_WRITE);
        PasswordResetOtp reset = resets.findById(user.getId()).orElseThrow(() -> invalidToken());
        if (reset.getResetTokenHash() == null || reset.getResetTokenExpiresAt() == null || !LocalDateTime.now().isBefore(reset.getResetTokenExpiresAt())
            || !sameHash(reset.getResetTokenHash(), hmac(resetToken))) {
            throw invalidToken();
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setTokenVersion((user.getTokenVersion() == null ? 0 : user.getTokenVersion()) + 1);
        user.setUpdatedAt(LocalDateTime.now());
        users.save(user);
        resets.delete(reset);
        // OTP & reset token không thể dùng lại.
    }

    private void sendEmail(String to, String otp) throws MessagingException {
        MimeMessage message = mail.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
        helper.setFrom(mailFrom);
        helper.setTo(to);
        helper.setSubject("[MusicStore] Mã OTP đặt lại mật khẩu");
        String html = """
            <!DOCTYPE html>
            <html lang="vi"><head><meta charset="UTF-8"></head>
            <body style="margin:0;padding:32px 12px;background:#f5f0e9;font-family:Arial,Helvetica,sans-serif;color:#29231e;">
            <div style="max-width:560px;margin:auto;background:#fffaf5;border:1px solid #e8d6c1;border-radius:16px;overflow:hidden;">
              <div style="background:#1c1916;padding:28px;text-align:center;color:#f8f1e7;">
                <div style="font-size:27px;font-weight:800;letter-spacing:1px;">♫ music<span style="color:#e6b875;">store.</span></div>
                <div style="font-size:12px;margin-top:8px;letter-spacing:2px;color:#d9c4aa;">BẢO MẬT TÀI KHOẢN</div>
              </div>
              <div style="padding:32px 30px;">
                <h1 style="font-size:23px;line-height:1.4;margin:0 0 12px;">Khôi phục mật khẩu MusicStore</h1>
                <p style="line-height:1.75;margin:0;">Chúng tôi đã nhận được yêu cầu đặt lại mật khẩu cho tài khoản của bạn.</p>
                <p style="margin:24px 0 10px;font-size:14px;color:#766859;">Mã xác thực OTP gồm 6 chữ số:</p>
                <div style="border:1px dashed #c49b70;border-radius:12px;background:#f7ede0;padding:21px 12px;text-align:center;font-size:38px;font-weight:bold;letter-spacing:10px;color:#865638;">%s</div>
                <p style="font-size:14px;line-height:1.7;">Mã có hiệu lực trong <strong>10 phút</strong> và chỉ dùng một lần. Không chia sẻ mã này với bất kỳ ai, kể cả người tự xưng là nhân viên MusicStore.</p>
                <p style="font-size:13px;color:#7a726b;line-height:1.7;">Nếu bạn không yêu cầu đổi mật khẩu, hãy bỏ qua email này. Tài khoản của bạn chưa bị thay đổi.</p>
              </div>
              <div style="background:#efe5d8;padding:19px 28px;text-align:center;font-size:12px;line-height:1.7;color:#695b4c;">© MusicStore · Email tự động, vui lòng không trả lời trực tiếp.</div>
            </div></body></html>
            """.formatted(otp);
        helper.setText("Mã OTP MusicStore của bạn: " + otp + ". Hết hạn sau 10 phút. Không chia sẻ mã này.",
            html);
        mail.send(message);
    }

    private String hmac(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(pepper.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể tính mã kiểm tra OTP", ex);
        }
    }

    private boolean sameHash(String left, String right) {
        return MessageDigest.isEqual(HexFormat.of().parseHex(left), HexFormat.of().parseHex(right));
    }

    private ResponseStatusException invalidOtp() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_OTP);
    }

    private ResponseStatusException invalidToken() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,
            "Phiên đổi mật khẩu không hợp lệ hoặc đã hết hạn. Vui lòng yêu cầu mã OTP mới.");
    }
}
