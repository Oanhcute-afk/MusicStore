package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.ai.*;
import vn.edu.iuh.musicstore.service.ErrorUtil;
import java.util.*;
import java.math.BigDecimal;

@RestController
@RequestMapping("/api/ai/bundle")
public class AiBundleController {
    private final AiProductSearchService catalog;
    public AiBundleController(AiProductSearchService catalog) {
        this.catalog = catalog;
    }

    public record Selection(String kind, List<Long> variantIds, BigDecimal max, boolean maxExclusive, BigDecimal min,
        boolean minExclusive, String brand) {}

    @PostMapping("/options")
    public Object options(@RequestBody Selection s) {
        if (s.kind() == null || s.max() == null || s.max().signum() < 0 || s.max().compareTo(new BigDecimal("1000000000000")) > 0
            || s.min() != null && s.min().signum() < 0)
            throw ErrorUtil.bad("Ngân sách bộ nhạc cụ không hợp lệ");
        return AiBundlePlanner.selectionOptions(s.kind(), s.variantIds(), new AiPriceConstraint(s.min(), s.minExclusive(),
            s.max(), s.maxExclusive()), s.brand(), catalog.bundleVariants());
    }
}
