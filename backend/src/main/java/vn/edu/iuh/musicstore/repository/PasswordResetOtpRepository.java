package vn.edu.iuh.musicstore.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.edu.iuh.musicstore.model.PasswordResetOtp;

public interface PasswordResetOtpRepository extends JpaRepository<PasswordResetOtp, Long> {}
